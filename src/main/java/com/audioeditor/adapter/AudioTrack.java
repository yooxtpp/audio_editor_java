package com.audioeditor.adapter;

import java.util.Arrays;
import java.util.List;

public class AudioTrack {
    private final float[] samples;
    private final float sampleRate;
    private final int channels;
    private final String format;
    private String originalPath;

    public AudioTrack(float[] samples, float sampleRate, int channels, String format, String originalPath) {
        this.samples = samples;
        this.sampleRate = sampleRate;
        this.channels = channels;
        this.format = format;
        this.originalPath = originalPath;
    }

    public float[] getSamples() {
        return samples;
    }

    public float getSampleRate() {
        return sampleRate;
    }

    public int getChannels() {
        return channels;
    }

    public String getFormat() {
        return format;
    }

    public String getOriginalPath() {
        return originalPath;
    }

    public void setOriginalPath(String originalPath) {
        this.originalPath = originalPath;
    }

    public double getDurationSeconds() {
        if (sampleRate <= 0 || channels <= 0) {
            return 0.0;
        }
        return samples.length / (double) (sampleRate * channels);
    }

    public long getDurationMillis() {
        return Math.round(getDurationSeconds() * 1000.0);
    }

    private int millisToSampleIndex(long millis) {
        int frames = (int) Math.round((millis / 1000.0) * sampleRate);
        int idx = frames * channels;
        return Math.max(0, Math.min(idx, samples.length));
    }

    public AudioTrack sliceMillis(long startMs, long endMs) {
        int startIdx = millisToSampleIndex(startMs);
        int endIdx = millisToSampleIndex(endMs);
        if (endIdx < startIdx) {
            endIdx = startIdx;
        }
        float[] sliced = Arrays.copyOfRange(samples, startIdx, endIdx);
        return new AudioTrack(sliced, sampleRate, channels, format, originalPath);
    }

    public AudioTrack concat(AudioTrack other) {
        float[] combined = new float[this.samples.length + other.samples.length];
        System.arraycopy(this.samples, 0, combined, 0, this.samples.length);
        System.arraycopy(other.samples, 0, combined, this.samples.length, other.samples.length);
        return new AudioTrack(combined, sampleRate, channels, format, originalPath);
    }

    public AudioTrack reverse() {
        float[] reversed = new float[samples.length];
        int totalFrames = samples.length / channels;
        for (int f = 0; f < totalFrames; f++) {
            int srcOffset = f * channels;
            int dstOffset = (totalFrames - 1 - f) * channels;
            for (int c = 0; c < channels; c++) {
                reversed[dstOffset + c] = samples[srcOffset + c];
            }
        }
        return new AudioTrack(reversed, sampleRate, channels, format, originalPath);
    }

    public AudioTrack speedup(double factor) {
        if (factor <= 0) {
            throw new IllegalArgumentException("Speedup factor must be positive.");
        }
        int inputFrames = samples.length / channels;
        int outputFrames = Math.max(1, (int) Math.floor(inputFrames / factor));
        float[] resampled = new float[outputFrames * channels];

        for (int f = 0; f < outputFrames; f++) {
            double srcPos = f * factor;
            int idx0 = Math.min((int) Math.floor(srcPos), inputFrames - 1);
            int idx1 = Math.min(idx0 + 1, inputFrames - 1);
            double frac = srcPos - idx0;

            for (int c = 0; c < channels; c++) {
                float s0 = samples[idx0 * channels + c];
                float s1 = samples[idx1 * channels + c];
                resampled[f * channels + c] = (float) (s0 + frac * (s1 - s0));
            }
        }
        return new AudioTrack(resampled, sampleRate, channels, format, originalPath);
    }

    public static AudioTrack mix(List<AudioTrack> tracks) {
        if (tracks == null || tracks.isEmpty()) {
            throw new IllegalArgumentException("At least one track is required for mixing.");
        }
        AudioTrack base = tracks.get(0);
        int maxLen = 0;
        for (AudioTrack t : tracks) {
            if (t.samples.length > maxLen) {
                maxLen = t.samples.length;
            }
        }

        float[] mixed = new float[maxLen];
        float maxAmp = 0.0f;
        for (AudioTrack t : tracks) {
            for (int i = 0; i < t.samples.length; i++) {
                mixed[i] += t.samples[i];
            }
        }

        for (float v : mixed) {
            float abs = Math.abs(v);
            if (abs > maxAmp) {
                maxAmp = abs;
            }
        }

        if (maxAmp > 1.0f) {
            for (int i = 0; i < mixed.length; i++) {
                mixed[i] /= maxAmp;
            }
        }

        return new AudioTrack(mixed, base.sampleRate, base.channels, base.format, null);
    }
}
