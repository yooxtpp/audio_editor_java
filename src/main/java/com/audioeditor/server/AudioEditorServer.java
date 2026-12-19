package com.audioeditor.server;

import com.audioeditor.adapter.AudioTrack;
import com.audioeditor.adapter.IAudioAdapter;
import com.audioeditor.client.WaveformFrame;
import com.audioeditor.observer.AudioEditorObserver;
import com.audioeditor.server.db.CommandDatabase;

import javax.swing.*;
import java.io.File;
import java.util.*;
import java.util.function.Function;

public class AudioEditorServer {
    private static AudioEditorServer instance;

    private AudioTrack audioData;
    private final List<AudioTrack> audioTracks = new ArrayList<>();
    private final Map<AudioTrack, String> originalPaths = new IdentityHashMap<>();
    private final IAudioAdapter adapter;
    private AudioTrack clipboard;
    private AudioTrack currentTrack;
    private final AudioEditorObserver observer;
    private final Map<String, Integer> trackNames = new LinkedHashMap<>();
    private Long segmentStartTime;
    private Long segmentEndTime;
    private final Map<String, Function<String[], String>> commands = new HashMap<>();

    private AudioEditorServer(AudioEditorObserver observer, IAudioAdapter adapter) {
        this.observer = observer;
        this.adapter = adapter;
        initCommands();
    }

    public static synchronized AudioEditorServer getInstance(AudioEditorObserver observer, IAudioAdapter adapter) {
        if (instance == null) {
            instance = new AudioEditorServer(observer, adapter);
        }
        return instance;
    }

    private void initCommands() {
        commands.put("open", args -> openAudio(args));
        commands.put("copy", args -> copyAudio());
        commands.put("paste", args -> pasteAudio());
        commands.put("cut", args -> cutAudio());
        commands.put("encode", args -> encodeAudio(args));
        commands.put("add_track", args -> addAudioTrack(args));
        commands.put("deform", args -> deformAudio(args));
        commands.put("mix", args -> mixAudioTracks(args));
        commands.put("split", args -> splitAudioTrack(args));
        commands.put("copy-segment", args -> copySegment());
        commands.put("paste-segment", args -> pasteSegment(args));
        commands.put("cut-segment", args -> cutSegment());
        commands.put("select_segment", args -> selectSegment(args));
        commands.put("pitch_shift", args -> pitchShift(args));
        commands.put("sat", args -> selectAudioTrack(args));
        commands.put("rat", args -> removeAudioTrackByName(args));
        commands.put("lat", args -> listAudioTracks());
        commands.put("sct", args -> saveCurrentTrack(args));
        commands.put("duration", args -> getAudioTrackDuration(args));
        commands.put("waveform", args -> plotWaveform());
        commands.put("list_logs", args -> listCommands());
    }

    public synchronized String handleCommand(String command) {
        try {
            try (CommandDatabase db = new CommandDatabase()) {
                db.logCommand(command);
            }
            String[] parts = command.trim().split("\\s+");
            if (parts.length == 0 || parts[0].isEmpty()) {
                return "Invalid command";
            }
            Function<String[], String> action = commands.get(parts[0]);
            if (action != null) {
                String[] args = Arrays.copyOfRange(parts, 1, parts.length);
                return action.apply(args);
            }
            return "Invalid command";
        } catch (Exception e) {
            return "Error handling command: " + e.getMessage();
        }
    }

    private String listCommands() {
        try (CommandDatabase db = new CommandDatabase()) {
            String logs = db.listCommands();
            observer.notify("list_commands", logs);
            return "";
        } catch (Exception e) {
            return "Error listing commands: " + e.getMessage();
        }
    }

    private String plotWaveform() {
        if (currentTrack == null) {
            return "No audio track selected to plot waveform";
        }
        AudioTrack trackToPlot = currentTrack;
        SwingUtilities.invokeLater(() -> {
            WaveformFrame frame = new WaveformFrame(trackToPlot);
            frame.setVisible(true);
        });
        observer.notify("Waveform");
        return "";
    }

    private String listAudioTracks() {
        if (trackNames.isEmpty()) {
            return "No active audio tracks";
        }
        String trackListMessage = String.join("\n", trackNames.keySet());
        observer.notify("list_audio_tracks", trackListMessage);
        return trackListMessage;
    }

    private String mixAudioTracks(String[] args) {
        if (args.length < 3) {
            return "Usage: mix <new_track_name> <track1> <track2> ...";
        }
        String newTrackName = args[0];
        List<AudioTrack> tracksToMix = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            AudioTrack track = resolveTrack(args[i]);
            if (track != null) {
                tracksToMix.add(track);
            }
        }
        if (tracksToMix.size() < 2) {
            return "At least two tracks (by name or index) are required for mixing.";
        }
        AudioTrack mixedTrack = AudioTrack.mix(tracksToMix);
        audioTracks.add(mixedTrack);
        trackNames.put(newTrackName, audioTracks.size() - 1);
        observer.notify("TracksMixed", newTrackName);
        return "";
    }

    private String splitAudioTrack(String[] args) {
        if (args.length < 3) {
            return "Usage: split <track_name_or_index> <start_time> <end_time>";
        }
        String trackRef = args[0];
        Integer index = resolveTrackIndex(trackRef);
        if (index == null) {
            return "Track with the specified name or index not found";
        }
        try {
            long startMs = Math.round(Double.parseDouble(args[1]) * 1000.0);
            long endMs = Math.round(Double.parseDouble(args[2]) * 1000.0);
            AudioTrack track = audioTracks.get(index);

            AudioTrack firstPart = track.sliceMillis(startMs, endMs);
            AudioTrack before = track.sliceMillis(0, startMs);
            AudioTrack after = track.sliceMillis(endMs, track.getDurationMillis());
            AudioTrack secondPart = before.concat(after);

            removeTrackAtIndex(index);

            String name1 = trackRef + "_part1";
            String name2 = trackRef + "_part2";
            audioTracks.add(firstPart);
            trackNames.put(name1, audioTracks.size() - 1);
            audioTracks.add(secondPart);
            trackNames.put(name2, audioTracks.size() - 1);

            observer.notify("split_audio_track", name1 + ", " + name2);
            return "Track split into '" + name1 + "' and '" + name2 + "' successfully.";
        } catch (NumberFormatException e) {
            return "Invalid time values for split.";
        }
    }

    private String getAudioTrackDuration(String[] args) {
        if (args.length < 1) {
            return "Usage: duration <track_name_or_index>";
        }
        AudioTrack track = resolveTrack(args[0]);
        if (track == null) {
            return "Track with the specified name or index not found";
        }
        String duration = String.format(Locale.US, "%.3f", track.getDurationSeconds());
        observer.notify("DurationObtained", duration);
        return "";
    }

    private String copySegment() {
        if (audioData != null) {
            clipboard = audioData;
            observer.notify("SegmentCopied");
            return "";
        }
        return "No audio selected for copying";
    }

    private String pasteSegment(String[] args) {
        if (clipboard == null || currentTrack == null) {
            return "No data in clipboard to paste";
        }
        if (args.length < 1) {
            return "Usage: paste-segment <paste_time>";
        }
        try {
            long posMs = Math.round(Double.parseDouble(args[0]) * 1000.0);
            AudioTrack left = currentTrack.sliceMillis(0, posMs);
            AudioTrack right = currentTrack.sliceMillis(posMs, currentTrack.getDurationMillis());
            currentTrack = left.concat(clipboard).concat(right);
            updateCurrentTrackInList();
            observer.notify("SegmentPasted");
            return "";
        } catch (NumberFormatException e) {
            return "Invalid position value.";
        }
    }

    private String cutSegment() {
        if (audioData == null || currentTrack == null) {
            return "No audio selected for cutting or no track loaded.";
        }
        if (segmentStartTime == null || segmentEndTime == null) {
            return "Segment range not selected.";
        }
        clipboard = currentTrack.sliceMillis(segmentStartTime, segmentEndTime);
        AudioTrack left = currentTrack.sliceMillis(0, segmentStartTime);
        AudioTrack right = currentTrack.sliceMillis(segmentEndTime, currentTrack.getDurationMillis());
        currentTrack = left.concat(right);
        updateCurrentTrackInList();
        audioData = null;
        segmentStartTime = null;
        segmentEndTime = null;
        observer.notify("SegmentCut");
        return "";
    }

    private String selectSegment(String[] args) {
        if (currentTrack == null) {
            return "No audio track selected for segment selection.";
        }
        if (args.length < 2) {
            return "Usage: select_segment <start_time> <end_time>";
        }
        try {
            long startMs = Math.round(Double.parseDouble(args[0]) * 1000.0);
            long endMs = Math.round(Double.parseDouble(args[1]) * 1000.0);
            if (startMs < 0 || endMs <= startMs || endMs > currentTrack.getDurationMillis()) {
                return "Invalid segment range.";
            }
            audioData = currentTrack.sliceMillis(startMs, endMs);
            segmentStartTime = startMs;
            segmentEndTime = endMs;
            observer.notify("SegmentSelected");
            return "";
        } catch (NumberFormatException e) {
            return "Invalid segment range.";
        }
    }

    private String addAudioTrack(String[] args) {
        if (args.length < 3) {
            return "Usage: add_track <file_path> <format> <track_name>";
        }
        try {
            AudioTrack track = adapter.loadAudio(args[0], args[1]);
            audioTracks.add(track);
            trackNames.put(args[2], audioTracks.size() - 1);
            originalPaths.put(track, args[0]);
            observer.notify("AudioTrackAdded");
            return "";
        } catch (Exception e) {
            return "Error adding audio track: " + e.getMessage();
        }
    }

    private String deformAudio(String[] args) {
        if (currentTrack == null) {
            return "No audio track selected for deformation";
        }
        if (args.length < 3) {
            return "Usage: deform <start_time> <end_time> <effect_type>";
        }
        try {
            long startMs = Math.round(Double.parseDouble(args[0]) * 1000.0);
            long endMs = Math.round(Double.parseDouble(args[1]) * 1000.0);
            String effectType = args[2];
            AudioTrack segment = currentTrack.sliceMillis(startMs, endMs);

            if ("reverse".equals(effectType)) {
                segment = segment.reverse();
            } else if ("speedup".equals(effectType)) {
                segment = segment.speedup(1.5);
            } else {
                return "Unknown effect: " + effectType;
            }

            AudioTrack left = currentTrack.sliceMillis(0, startMs);
            AudioTrack right = currentTrack.sliceMillis(endMs, currentTrack.getDurationMillis());
            currentTrack = left.concat(segment).concat(right);
            updateCurrentTrackInList();
            observer.notify("AudioDeformed");
            return String.format(Locale.US, "Applied '%s' effect from %.1f to %.1f seconds.",
                    effectType, startMs / 1000.0, endMs / 1000.0);
        } catch (Exception e) {
            return "Error deforming audio: " + e.getMessage();
        }
    }

    private String pitchShift(String[] args) {
        if (currentTrack == null) {
            return "No selected audio track to apply the effect";
        }
        if (args.length < 1) {
            return "Usage: pitch_shift <amount>";
        }
        try {
            double amount = Double.parseDouble(args[0]);
            currentTrack = currentTrack.speedup(amount);
            updateCurrentTrackInList();
            observer.notify("PitchShifted");
            return "";
        } catch (Exception e) {
            return "Error applying pitch shift effect: " + e.getMessage();
        }
    }

    private String encodeAudio(String[] args) {
        if (currentTrack == null) {
            return "No track is currently selected to encode.";
        }
        if (args.length < 1) {
            return "Usage: encode <format>";
        }
        String outputFormat = args[0].toLowerCase();
        if (!Set.of("ogg", "flac", "mp3").contains(outputFormat)) {
            return "Invalid format for encoding";
        }
        try {
            String origPath = originalPaths.get(currentTrack);
            String outputPath;
            if (origPath != null) {
                int dotIdx = origPath.lastIndexOf('.');
                String base = dotIdx > 0 ? origPath.substring(0, dotIdx) : origPath;
                outputPath = base + "." + outputFormat;
            } else {
                outputPath = "./encoded_track." + outputFormat;
            }
            adapter.saveAudio(currentTrack, outputPath, outputFormat);
            observer.notify("AudioEncoded", outputPath);
            return "Encoded file saved to " + outputPath;
        } catch (Exception e) {
            return "Error encoding audio: " + e.getMessage();
        }
    }

    private String saveCurrentTrack(String[] args) {
        if (currentTrack == null) {
            return "No data to save. Select an audio track first.";
        }
        String outputFormat = args.length >= 2 ? args[1].toLowerCase() : "wav";
        String outputPath = args.length >= 1
                ? args[0]
                : "./saved_tracks/track_" + audioTracks.size() + "." + outputFormat;
        try {
            File outFile = new File(outputPath);
            if (outFile.getParentFile() != null) {
                outFile.getParentFile().mkdirs();
            }
            adapter.saveAudio(currentTrack, outputPath, outputFormat);
            observer.notify("AudioSaved", outputPath);
            return "Track saved successfully to " + outputPath;
        } catch (Exception e) {
            return "Error saving audio: " + e.getMessage();
        }
    }

    private String selectAudioTrack(String[] args) {
        if (args.length < 1) {
            return "Usage: sat <track_name_or_index>";
        }
        AudioTrack track = resolveTrack(args[0]);
        if (track == null) {
            return "Track with the specified name or index not found";
        }
        currentTrack = track;
        observer.notify("AudioTrackSelected");
        return "";
    }

    private String removeAudioTrackByName(String[] args) {
        if (args.length < 1) {
            return "Usage: rat <track_name>";
        }
        Integer idx = trackNames.get(args[0]);
        if (idx == null) {
            return "Audio track with the specified name not found";
        }
        removeTrackAtIndex(idx);
        observer.notify("AudioTrackRemoved");
        return "";
    }

    private String openAudio(String[] args) {
        if (args.length < 3) {
            return "Usage: open <file_path> <format> <track_name>";
        }
        try {
            AudioTrack track = adapter.loadAudio(args[0], args[1]);
            audioTracks.add(track);
            trackNames.put(args[2], audioTracks.size() - 1);
            originalPaths.put(track, args[0]);
            observer.notify("AudioTrackOpened", args[2]);
            return "Track '" + args[2] + "' opened successfully.";
        } catch (Exception e) {
            return "Error loading audio: " + e.getMessage();
        }
    }

    private String copyAudio() {
        if (currentTrack != null) {
            clipboard = currentTrack;
            observer.notify("AudioCopied");
            return "";
        }
        return "No audio track selected for copying.";
    }

    private String pasteAudio() {
        if (clipboard != null) {
            audioTracks.add(clipboard);
            String newName = "Pasted_Track_" + audioTracks.size();
            trackNames.put(newName, audioTracks.size() - 1);
            observer.notify("AudioPasted", newName);
            return "";
        }
        return "No audio track in clipboard to paste.";
    }

    private String cutAudio() {
        if (currentTrack == null) {
            return "No audio track selected for cutting.";
        }
        int idx = audioTracks.indexOf(currentTrack);
        clipboard = currentTrack;
        if (idx >= 0) {
            removeTrackAtIndex(idx);
        }
        currentTrack = null;
        observer.notify("AudioCut");
        return "";
    }

    private AudioTrack resolveTrack(String ref) {
        Integer idx = resolveTrackIndex(ref);
        return idx != null ? audioTracks.get(idx) : null;
    }

    private Integer resolveTrackIndex(String ref) {
        if (ref.matches("\\d+")) {
            int idx = Integer.parseInt(ref);
            return (idx >= 0 && idx < audioTracks.size()) ? idx : null;
        }
        Integer idx = trackNames.get(ref);
        return (idx != null && idx >= 0 && idx < audioTracks.size()) ? idx : null;
    }

    private void removeTrackAtIndex(int index) {
        audioTracks.remove(index);
        String keyToRemove = null;
        for (Map.Entry<String, Integer> entry : trackNames.entrySet()) {
            if (entry.getValue() == index) {
                keyToRemove = entry.getKey();
            } else if (entry.getValue() > index) {
                entry.setValue(entry.getValue() - 1);
            }
        }
        if (keyToRemove != null) {
            trackNames.remove(keyToRemove);
        }
    }

    private void updateCurrentTrackInList() {
        for (Map.Entry<String, Integer> entry : trackNames.entrySet()) {
            int idx = entry.getValue();
            if (idx >= 0 && idx < audioTracks.size()) {
                AudioTrack candidate = audioTracks.get(idx);
                if (originalPaths.containsKey(candidate) && currentTrack.getOriginalPath() != null
                        && originalPaths.get(candidate).equals(currentTrack.getOriginalPath())) {
                    audioTracks.set(idx, currentTrack);
                    return;
                }
            }
        }
    }
}
