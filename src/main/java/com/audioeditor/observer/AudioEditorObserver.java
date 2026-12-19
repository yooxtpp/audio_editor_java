package com.audioeditor.observer;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class AudioEditorObserver {
    private final List<IObserverSubscriber> subscribers = new CopyOnWriteArrayList<>();

    public void subscribe(IObserverSubscriber subscriber) {
        if (!subscribers.contains(subscriber)) {
            subscribers.add(subscriber);
        }
    }

    public void unsubscribe(IObserverSubscriber subscriber) {
        subscribers.remove(subscriber);
    }

    public void notify(String event, Object... args) {
        String message = getEventMessage(event, args);
        if (message == null || message.isEmpty()) {
            return;
        }
        for (IObserverSubscriber subscriber : subscribers) {
            try {
                subscriber.sendMessage(message);
            } catch (IOException e) {
                System.err.println("Error sending message to subscriber: " + e.getMessage());
                unsubscribe(subscriber);
            }
        }
    }

    private static String getEventMessage(String event, Object... args) {
        String firstArg = (args != null && args.length > 0 && args[0] != null) ? args[0].toString() : "";
        return switch (event) {
            case "AudioOpened", "AudioTrackOpened" -> "Audio data successfully loaded";
            case "AudioPasted" -> "Audio pasted from clipboard";
            case "TracksMixed" -> !firstArg.isEmpty() ? "Tracks successfully mixed: " + firstArg : "Tracks not mixed";
            case "split_audio_track" -> "Track successfully split into two";
            case "SegmentCopied" -> "Audio segment copied to clipboard";
            case "SegmentPasted" -> "Audio segment successfully pasted";
            case "SegmentCut" -> "Audio segment successfully cut";
            case "SegmentSelected" -> "Audio segment successfully selected";
            case "AudioTrackAdded" -> "Audio track successfully added";
            case "AudioDeformed" -> "Audio successfully deformed";
            case "PitchShifted" -> "Pitch shift effect applied successfully";
            case "AudioEncoded" -> "Audio successfully encoded";
            case "AudioTrackSelected" -> "Audio track selected";
            case "AudioTrackRemoved" -> "Audio track removed";
            case "AudioCopied" -> "Audio copied to clipboard";
            case "AudioCut" -> "Audio cut successfully";
            case "Waveform" -> "The WAVE graph has been successfully built";
            case "list_audio_tracks" -> "List of audio tracks:";
            case "AudioSaved" -> "Audio track saved";
            case "DurationObtained" -> !firstArg.isEmpty() ? "Duration of audio track: " + firstArg + "s" : "Duration not available";
            case "list_commands" -> !firstArg.isEmpty() ? firstArg : "No commands available";
            default -> "";
        };
    }
}
