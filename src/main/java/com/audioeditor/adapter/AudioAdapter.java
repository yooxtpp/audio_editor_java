package com.audioeditor.adapter;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class AudioAdapter implements IAudioAdapter {
    private static final Set<String> SUPPORTED_FORMATS = Set.of("mp3", "wav", "ogg", "flac");
    private final Map<String, AudioTrack> cache = new ConcurrentHashMap<>();

    @Override
    public AudioTrack loadAudio(String filePath, String format) throws IOException {
        String normalizedFormat = format.toLowerCase();
        if (!SUPPORTED_FORMATS.contains(normalizedFormat)) {
            throw new IllegalArgumentException("Unsupported format: " + format);
        }

        if (cache.containsKey(filePath)) {
            return cache.get(filePath);
        }

        File sourceFile = new File(filePath);
        if (!sourceFile.exists()) {
            throw new IOException("Audio file not found: " + filePath);
        }

        File wavFile = sourceFile;
        File tempWav = null;
        try {
            if (!"wav".equals(normalizedFormat)) {
                tempWav = Files.createTempFile("audio_editor_in_", ".wav").toFile();
                convertWithFfmpeg(sourceFile.getAbsolutePath(), tempWav.getAbsolutePath());
                wavFile = tempWav;
            }

            AudioTrack track = readWavFile(wavFile, normalizedFormat, filePath);
            cache.put(filePath, track);
            return track;
        } catch (UnsupportedAudioFileException e) {
            throw new IOException("Error loading audio file: " + e.getMessage(), e);
        } finally {
            if (tempWav != null && tempWav.exists()) {
                tempWav.delete();
            }
        }
    }

    @Override
    public void saveAudio(AudioTrack audio, String outputPath, String format) throws IOException {
        String normalizedFormat = format.toLowerCase();
        if (!SUPPORTED_FORMATS.contains(normalizedFormat)) {
            throw new IllegalArgumentException("Unsupported format: " + format);
        }

        Path outPath = Path.of(outputPath).toAbsolutePath();
        if (outPath.getParent() != null) {
            Files.createDirectories(outPath.getParent());
        }

        if ("wav".equals(normalizedFormat)) {
            writeWavFile(audio, outPath.toFile());
        } else {
            File tempWav = Files.createTempFile("audio_editor_out_", ".wav").toFile();
            try {
                writeWavFile(audio, tempWav);
                convertWithFfmpeg(tempWav.getAbsolutePath(), outPath.toString());
            } finally {
                if (tempWav.exists()) {
                    tempWav.delete();
                }
            }
        }
    }

    private AudioTrack readWavFile(File wavFile, String originalFormat, String originalPath)
            throws UnsupportedAudioFileException, IOException {
        try (AudioInputStream rawStream = AudioSystem.getAudioInputStream(wavFile)) {
            AudioFormat baseFormat = rawStream.getFormat();
            AudioFormat targetFormat = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    baseFormat.getSampleRate(),
                    16,
                    baseFormat.getChannels(),
                    baseFormat.getChannels() * 2,
                    baseFormat.getSampleRate(),
                    false
            );

            try (AudioInputStream pcmStream = AudioSystem.getAudioInputStream(targetFormat, rawStream)) {
                byte[] bytes = pcmStream.readAllBytes();
                int numSamples = bytes.length / 2;
                float[] samples = new float[numSamples];
                ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
                for (int i = 0; i < numSamples; i++) {
                    samples[i] = buffer.getShort() / 32768.0f;
                }
                return new AudioTrack(
                        samples,
                        targetFormat.getSampleRate(),
                        targetFormat.getChannels(),
                        originalFormat,
                        originalPath
                );
            }
        }
    }

    private void writeWavFile(AudioTrack track, File outputFile) throws IOException {
        float[] samples = track.getSamples();
        byte[] bytes = new byte[samples.length * 2];
        ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        for (float sample : samples) {
            float clamped = Math.max(-1.0f, Math.min(1.0f, sample));
            buffer.putShort((short) Math.round(clamped * 32767.0f));
        }

        AudioFormat format = new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                track.getSampleRate(),
                16,
                track.getChannels(),
                track.getChannels() * 2,
                track.getSampleRate(),
                false
        );

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
             AudioInputStream ais = new AudioInputStream(bais, format, samples.length / track.getChannels())) {
            AudioSystem.write(ais, AudioFileFormat.Type.WAVE, outputFile);
        }
    }

    private void convertWithFfmpeg(String inputPath, String outputPath) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(
                "ffmpeg", "-y", "-i", inputPath, outputPath
        );
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes());
        try {
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new IOException("FFmpeg conversion failed (exit " + exitCode + "): " + output);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("FFmpeg conversion interrupted", e);
        }
    }
}
