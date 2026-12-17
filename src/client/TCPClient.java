package client;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/*
* AUTHOR: MATTIA FELICE MARCIANO
* DATE: 12/12/2026
* CLASS: 5Ei
*
* the class TCPClient is the part of the application used by the user, it shows a menu,
* connects to the server on port 1234 and sends the commands written on the keyboard
* every message is a single line of text that ends with \n, so both client and server
* can read it with readLine()
* */

class TCPClient {
    //prints the menu with the options available to the user
    public static void printMenu() {
        System.out.println("----- OLLAMA AI -----");
        System.out.println("1. Change model");
        System.out.println("2. Chat");
        System.out.println("3. Exit");
        System.out.print("Choose an option: ");
    }

    public static void main(String[] args) throws Exception {
        var serverName = "localhost";
        var port = 1234;

        var keyboardInput = new BufferedReader(new InputStreamReader(System.in));

        /*
        * creating the socket opens the tcp connection with the server (three-way handshake),
        * if the server isn't running a ConnectException is thrown before the menu appears
        * */
        var clientSocket = new Socket(serverName, port);

        System.out.println("Remote port: " + clientSocket.getPort());
        System.out.println("Local port: " + clientSocket.getLocalPort());

        // streams used to send data to the server and read its responses, both in UTF-8
        // so accented characters (è, à...) arrive correctly
        var outToServer = new DataOutputStream(clientSocket.getOutputStream());
        var fromServer = new BufferedReader(new InputStreamReader(clientSocket.getInputStream(), StandardCharsets.UTF_8));
        var choice = "";

        do {
            TCPClient.printMenu();
            choice = keyboardInput.readLine();

            // readLine() returns null when the input ends, in that case the loop stops
            if (choice == null)
                break;

            choice = choice.trim();

            switch (choice) {
                case "1" -> {
                    System.out.println("Enter new model (gemma4, llama3.2, qwen3.5): ");
                    String model = keyboardInput.readLine().trim();
                    outToServer.write(("MODEL:" + model + "\n").getBytes(StandardCharsets.UTF_8));

                    String response = fromServer.readLine();
                    System.out.println("Server response: " + response);
                }

                case "2" -> {
                    System.out.print("Enter a phrase: ");
                    String prompt = keyboardInput.readLine();
                    outToServer.write(("CHAT:" + prompt + "\n").getBytes(StandardCharsets.UTF_8));

                    var response = fromServer.readLine();

                    /*
                    * the server sends the whole answer on one line, the line breaks
                    * arrive as the two characters \ and n, so they are turned back
                    * into real line breaks before printing
                    * */
                    if (response != null)
                        System.out.println("Server response:\n" + response.replace("\\n", "\n"));
                }

                case "3" -> {
                    outToServer.write("EXIT\n".getBytes(StandardCharsets.UTF_8));
                    System.out.println("Disconnecting...");
                }

                default ->
                        System.out.println("Invalid option. Enter 1, 2, or 3.");
            }

        } while (!choice.equals("3"));

        // closing the socket ends the tcp connection with the server
        clientSocket.close();
    }
}
