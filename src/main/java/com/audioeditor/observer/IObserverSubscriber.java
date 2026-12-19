package com.audioeditor.observer;

import java.io.IOException;

public interface IObserverSubscriber {
    void sendMessage(String message) throws IOException;
    String getClientName();
}
