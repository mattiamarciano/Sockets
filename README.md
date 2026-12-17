# Sockets: chatting with a local AI over TCP sockets

TPSIT project by Mattia Felice Marciano, class 5Ei.

## The assignment

Professor Boccadoro asked us to build a custom Java application that uses sockets to let a client and a server communicate, after studying the different architectures an application can be built on.

I really enjoy using AI, so I decided to build an application that simulates the way modern AI systems work. I don't have a whole datacenter to replicate what big companies do, but after experimenting with Ollama I was able to generate answers locally, without depending on external services. Ollama is a service that lets you download and run different AI models directly on your own machine. With it I wanted to replicate what happens when a user sends a request to a cloud-hosted AI.

Besides my curiosity about modern AI systems, I chose this project because it helps me review several topics studied in TPSIT:

- APIs
- HTTP requests and responses, and the different status codes
- Sockets, TCP in particular, since I chose connection-oriented communication
- Ports
- URIs and URLs
- Data formats such as JSON, used to make different systems communicate
- Client-server architecture and how to make different systems communicate

## How it works

### Request flow

```
CLIENT ---> SERVER ---> LOCAL AI (OLLAMA)
```

The client and the server communicate through a TCP socket. The server and the AI exchange data through the Ollama API, which listens on port 11434 of the machine running the process and receives HTTP POST requests.

```
CLIENT --> TCP SOCKET --> SERVER --> HTTP POST --> OLLAMA API
```

The data exchanged at every step of the communication is:

```
CLIENT --> PROMPT --> SERVER --> PROMPT --> OLLAMA
CLIENT -> TCP SOCKET -> PROMPT -> TCP SOCKET -> SERVER -> PROMPT (HTTP POST on port 11434, JSON format) -> OLLAMA
```

### Why TCP and not UDP

I chose TCP because for this project I prefer the reliability of the messages over speed. TCP is connection-oriented:

- **Reliability:** every segment that is lost is sent again, so the prompt reaches the server and the answer reaches the client complete. UDP is faster because it skips these checks, but a lost datagram is simply gone.
- **Order:** TCP delivers the data in the same order it was sent. I care about this because Ollama's answer is text: if its parts arrived out of order, the answer would make no sense. With UDP, datagrams can arrive in any order and the application would have to put them back together itself.

The cost of TCP is a little more time: the connection has to be opened first (the three-way handshake), and every segment has to be acknowledged. Compared with the seconds the AI takes to generate an answer, this delay doesn't matter.

### Response flow

```
LOCAL AI ---> SERVER ---> CLIENT
LOCAL AI --> HTTP RESPONSE to the server's POST request --> SERVER --> TCP SOCKET --> CLIENT
```

Ollama replies to the POST request with a JSON object containing several fields, such as:

- the model used
- the actual response
- the creation timestamp
- the time taken to generate the answer

The response is structured like this (key: value format):

```json
{
  "model": "llama3.2",
  "created_at": "2026-11-29T19:40:32.123456Z",
  "response": "lorem ipsum...",
  "done": true,
  "done_reason": "stop",
  "context": [128006, 9125, 128009],
  "total_duration": 2456789012,
  "load_duration": 345678000,
  "prompt_eval_count": 24,
  "prompt_eval_duration": 567890000,
  "eval_count": 42,
  "eval_duration": 1543210000
}
```

## Project structure

| File | What it does |
|------|--------------|
| `src/client/TCPClient.java` | Shows a menu, connects to the server on port 1234 and sends the commands |
| `src/server/TCPServer.java` | Listens on port 1234 and accepts every connection it receives |
| `src/server/RequestHandler.java` | Processes the requests of a single client and sends the responses |
| `src/ollama/Ollama.java` | Sends a prompt to Ollama (running on this computer, port 11434) and returns the model's answer |
| `src/ollama/ModelNotFoundException.java` | Custom exception thrown when a model is not available |
| `gitdiagram.svg` | Diagram of the repository structure |

## The client and the server

The server always listens on port 1234 and accepts every connection it receives. To handle several clients at the same time, it starts a new thread for every client that connects. The thread passes the socket to `RequestHandler`, which reads the client's requests and sends back the responses.

Every message is one line of UTF-8 text that ends with `\n`:

| The client sends | The server replies |
|------------------|--------------------|
| `MODEL:<name>` | `Model changed to: <name>` or `Error: model '<name>' not supported.` |
| `CHAT:<prompt>` | the AI's answer on one line (line breaks arrive as `\n` and the client turns them back into real line breaks) |
| `EXIT` | closes the connection |
| anything else | `Unknown command.` |

From the client's menu: `1` changes the model, `2` sends a prompt, `3` exits.

## The `Ollama` class

### Constructors

The class offers different constructors, using Java method overloading to create objects from the information given:

- `Ollama()` uses `gemma4` as the default model, with a 5-minute request timeout and a 5-second connection timeout.
- `Ollama(String model)` uses the model requested, with the same timeouts.
- `Ollama(String model, int timeoutInMinutes, int connectTimeoutInSeconds)` is the complete constructor: it takes the model and both timeouts, one for the HTTP request and one for building the client.

The first two call the complete one. If the model selected isn't right, or isn't in the list of available models, a `ModelNotFoundException` is thrown. That's why every constructor must declare it.

### Models

For now the available models (`gemma4`, `llama3.2`, `qwen3.5`) are hard-coded in an array. In the future, a function that detects which models are installed on the machine could be interesting. The model setter checks the list too.

### HTTP client and timeouts

`buildHttpClient()` creates the HTTP client needed for Java and Ollama to communicate. The connection timeout makes it give up if the connection can't be opened, for example when Ollama is off. When the connection timeout changes, a new HTTP client is built with the new value.

The request timeout is there because some models can take a long time to answer, so a 5-minute timeout helps with complex prompts.

### The request

`generateAnswer()` sends a POST request to the `generate` endpoint, `http://localhost:11434/api/generate`. The `Content-Type: application/json` header tells Ollama the format of the data being sent. The call blocks until the answer arrives.

The JSON body is built with `String.formatted()`, inserting the model and the prompt:

```json
{
    "model": "<model>",
    "prompt": "<prompt>",
    "stream": false,
    "think": false
}
```

- `"stream": false` means the whole answer is returned at once instead of word by word.
- `"think": false` means Ollama replies only with the answer, not with the whole reasoning behind it.

With `think` set to its default, `true`:

```json
{
  "thinking": "The user asks what a TCP socket is. I should explain it simply, mentioning the IP address and the port, without going into API details.",
  "response": "A TCP socket is a two-way communication channel between two programs, identified by an IP address and a port."
}
```

With `think` set to `false`:

```json
{
  "response": "A TCP socket is a two-way communication channel between two programs, identified by an IP address and a port."
}
```

### HTTP status codes

If the status code is not in the 2xx family (success), the error is printed and `null` is returned. HTTP status codes are grouped into families by their first digit:

- 1xx: informational
- 2xx: success
- 3xx: redirection
- 4xx: client error
- 5xx: server error

### Reading the answer

The body of the response is a JSON object with fields such as `model`, `response`, `done` and `created_at`, for example `{"model":"...","response":"Hello!","done":true,...}`.

The answer is the text between `"response":"` and `","done"`. It is extracted with plain string manipulation:

1. `indexOf()` returns the index of the first character of the key `"response":"`, or -1 if the key is not found. If it's missing, an error is printed and `null` is returned.
2. The length of the key is added to the start index, so only the answer is read.
3. The answer ends where the next field, `done`, begins. If `done` is not found, the JSON format is not the expected one.

This could be done more reliably with an external JSON library such as Jackson.

### Errors

Each error that can occur while using the service prints a message:

| Exception | Cause |
|-----------|-------|
| `ConnectException` | Ollama is not running or is not reachable |
| `InterruptedException` | the thread was interrupted while waiting |
| `IOException` | other network errors |
| `IllegalArgumentException` | invalid URL, only possible if the address is changed |

## `ModelNotFoundException`

This custom exception is thrown when a specific Ollama model is not available. It uses inheritance to be treated as an exception: it extends `Exception` and keeps all its basic properties. Its message is: *"Requested model is not available, please change selected model and retry"*.

## Known limitations

- The JSON for Ollama is built without a JSON library, so the prompt is cleaned before it is sent: double quotes become single quotes, so the meaning of the sentence stays almost the same, while backslashes and control characters (tab, `\r`, `\n`) are removed because they would break the JSON and Ollama would answer with HTTP 400. The only loss is that a prompt with a backslash (like `C:\Users`) arrives changed.
- The answer is extracted with string manipulation, so it still contains JSON escape sequences such as `\"` or `\\`. The client only converts `\n`.
- The available models are hard-coded instead of being read from the machine.
