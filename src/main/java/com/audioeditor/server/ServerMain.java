package com.audioeditor.server;

import com.audioeditor.adapter.AudioAdapter;
import com.audioeditor.adapter.IAudioAdapter;
import com.audioeditor.mediator.Mediator;
import com.audioeditor.observer.AudioEditorObserver;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

public class ServerMain {
    private static final String HOST = "localhost";
    private static final int PORT = 5514;

    public static void main(String[] args) {
        AudioEditorObserver observer = new AudioEditorObserver();
        IAudioAdapter adapter = new AudioAdapter();
        AudioEditorServer server = AudioEditorServer.getInstance(observer, adapter);
        Mediator mediator = new Mediator(server, observer);

        try (ServerSocket serverSocket = new ServerSocket(PORT, 50, InetAddress.getByName(HOST))) {
            System.out.println("Waiting for connection on " + HOST + ":" + PORT);
            while (true) {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(clientSocket, mediator);
                mediator.registerClient(handler);
                new Thread(handler).start();
            }
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
        }
    }
}
