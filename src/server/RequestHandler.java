package server;

/*
* AUTHOR: MATTIA FELICE MARCIANO
* DATE: 12/12/2026
* CLASS: 5Ei
*
* this class is responsible for reading the requests of a single client and sending back the responses
*
*
*
*
*
*
* */

import ollama.ModelNotFoundException;
import ollama.Ollama;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class RequestHandler {
    public static void handle(Socket s) throws Exception {
        /*
        * try-with-resources closes the socket automatically when the client
        * disconnects or an error occurs, every client has its own Ollama object
        * so changing the model doesn't change it for the other clients
        * */
        try (s) {
            var ollama = new Ollama();
            var fromClient = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            var toClient = new DataOutputStream(s.getOutputStream());

            String request;

            /*
            * the server reads one request (one line) at a time until the client sends EXIT
            * or closes the connection (readLine() returns null), the command is
            * recognised by the prefix at the start of the line: MODEL: or CHAT:
            * */
            while ((request = fromClient.readLine()) != null) {
                if (request.equals("EXIT"))
                    break;

                else if (request.startsWith("MODEL:")) {
                    var newModel = request.substring(6).trim();

                    try {
                        ollama.setModel(newModel);
                        toClient.write(("Model changed to: " + newModel + "\n").getBytes(StandardCharsets.UTF_8));
                    } catch (ModelNotFoundException e) {
                        toClient.write(("Error: model '" + newModel + "' not supported.\n").getBytes(StandardCharsets.UTF_8));
                    }

                } else if (request.startsWith("CHAT:")) {
                    var prompt = request.substring(5);
                    var response = ollama.generateAnswer(prompt);

                    if (response == null)
                        response = "Error: unable to get an answer from Ollama.";

                    toClient.write((response + "\n").getBytes(StandardCharsets.UTF_8));

                } else
                    toClient.write("Unknown command.\n".getBytes(StandardCharsets.UTF_8));
            }
        }
    }
}
