package com.audioeditor.adapter;

import java.io.IOException;

public interface IAudioAdapter {
    AudioTrack loadAudio(String filePath, String format) throws IOException;
    void saveAudio(AudioTrack audio, String outputPath, String format) throws IOException;
}
