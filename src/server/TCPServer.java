package server;

/*
* AUTHOR: MATTIA FELICE MARCIANO
* DATE: 12/12/2026
* CLASS: 5Ei
*
* the class TCPServer is used to communicate with the clients and send them a response
* the server is always listening on port 1234 and accepts every connection it receives,
* to handle multiple clients at the same time it starts a new thread for every client,
* while the logic to elaborate the requests is in the RequestHandler class
* */

import java.net.*;

class TCPServer {
    public static void main(String[] args) throws Exception {
        var port = 1234;

        try (var listeningSocket = new ServerSocket(port)) {
            System.out.println("Server listening on port " + port);

            while (true) {
                // accept() blocks until a client connects, then returns the socket for that client
                var connectionSocket = listeningSocket.accept();
                System.out.println("Client connected.");

                /*
                * every client is handled in a new thread, this way the server can go back
                * to accept() immediately and other clients don't have to wait while
                * ollama generates an answer for someone else
                * */
                new Thread(() -> {
                    try {
                        RequestHandler.handle(connectionSocket);
                    } catch (Exception e) {
                        System.out.println("Error while handling client: " + e.getMessage());
                    }
                }).start();
            }
        }
    }
}
