package com.audioeditor.server;

import com.audioeditor.mediator.Mediator;
import com.audioeditor.observer.IObserverSubscriber;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ClientHandler implements Runnable, IObserverSubscriber {
    private final Socket clientSocket;
    private final Mediator mediator;
    private final PrintWriter out;
    private final BufferedReader in;
    private final String clientName;

    public ClientHandler(Socket clientSocket, Mediator mediator) throws IOException {
        this.clientSocket = clientSocket;
        this.mediator = mediator;
        this.clientName = clientSocket.getRemoteSocketAddress().toString();
        this.out = new PrintWriter(
                new OutputStreamWriter(clientSocket.getOutputStream(), StandardCharsets.UTF_8), true);
        this.in = new BufferedReader(
                new InputStreamReader(clientSocket.getInputStream(), StandardCharsets.UTF_8));
    }

    @Override
    public void run() {
        try {
            String command;
            while ((command = in.readLine()) != null) {
                String response = mediator.handleCommand(command);
                if (response != null && !response.isEmpty()) {
                    sendMessage(response);
                }
            }
        } catch (IOException e) {
            System.err.println("Error handling client command: " + e.getMessage());
        } finally {
            mediator.unregisterClient(this);
            try {
                clientSocket.close();
            } catch (IOException ignored) {
            }
            System.out.println("Client disconnected: " + clientName);
        }
    }

    @Override
    public synchronized void sendMessage(String message) throws IOException {
        if (clientSocket.isClosed()) {
            throw new IOException("Client socket is closed.");
        }
        out.println(message);
        if (out.checkError()) {
            throw new IOException("Failed to send message to client.");
        }
    }

    @Override
    public String getClientName() {
        return clientName;
    }
}
