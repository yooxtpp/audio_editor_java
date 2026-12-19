package com.audioeditor.mediator;

import com.audioeditor.observer.AudioEditorObserver;
import com.audioeditor.observer.IObserverSubscriber;
import com.audioeditor.server.AudioEditorServer;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class Mediator {
    private final AudioEditorServer server;
    private final AudioEditorObserver observer;
    private final List<IObserverSubscriber> clients = new CopyOnWriteArrayList<>();

    public Mediator(AudioEditorServer server, AudioEditorObserver observer) {
        this.server = server;
        this.observer = observer;
    }

    public void registerClient(IObserverSubscriber client) {
        if (!clients.contains(client)) {
            clients.add(client);
            observer.subscribe(client);
        }
    }

    public void unregisterClient(IObserverSubscriber client) {
        if (clients.remove(client)) {
            observer.unsubscribe(client);
        }
    }

    public void notifyClients(String message) {
        for (IObserverSubscriber client : clients) {
            try {
                client.sendMessage(message);
            } catch (IOException e) {
                System.err.println("Error notifying client: " + e.getMessage());
                unregisterClient(client);
            }
        }
    }

    public String handleCommand(String command) {
        String trimmed = command.trim();
        String[] parts = trimmed.split(" ", 2);
        String commandName = parts[0];
        String commandArgs = parts.length > 1 ? parts[1] : "";

        if ("broadcast".equals(commandName)) {
            notifyClients("Broadcast message: " + commandArgs);
            return "Message broadcasted to all clients.";
        } else if ("disconnect_client".equals(commandName)) {
            IObserverSubscriber targetClient = findClientByName(commandArgs);
            if (targetClient != null) {
                unregisterClient(targetClient);
                return "Client '" + commandArgs + "' disconnected.";
            } else {
                return "Client '" + commandArgs + "' not found.";
            }
        } else {
            return server.handleCommand(trimmed);
        }
    }

    public IObserverSubscriber findClientByName(String clientName) {
        for (IObserverSubscriber client : clients) {
            if (clientName.equals(client.getClientName())) {
                return client;
            }
        }
        return null;
    }
}
