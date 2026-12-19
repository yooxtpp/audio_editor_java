package com.audioeditor.client;

import com.audioeditor.adapter.AudioTrack;

import javax.swing.*;
import java.awt.*;

public class WaveformFrame extends JFrame {
    public WaveformFrame(AudioTrack track) {
        setTitle("Waveform");
        setSize(950, 360);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        add(new WaveformPanel(track));
    }

    private static class WaveformPanel extends JPanel {
        private final float[] samples;
        private final int channels;
        private final double durationSec;

        WaveformPanel(AudioTrack track) {
            this.samples = track.getSamples();
            this.channels = track.getChannels();
            this.durationSec = track.getDurationSeconds();
            setBackground(Color.WHITE);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int padLeft = 55;
            int padRight = 25;
            int padTop = 35;
            int padBottom = 45;
            int plotW = Math.max(1, w - padLeft - padRight);
            int plotH = Math.max(1, h - padTop - padBottom);
            int midY = padTop + plotH / 2;

            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font("SansSerif", Font.BOLD, 14));
            g2.drawString("Waveform (" + String.format("%.2f s", durationSec) + ")", padLeft, 22);

            g2.setColor(new Color(235, 240, 245));
            g2.fillRect(padLeft, padTop, plotW, plotH);
            g2.setColor(Color.GRAY);
            g2.drawRect(padLeft, padTop, plotW, plotH);
            g2.drawLine(padLeft, midY, padLeft + plotW, midY);

            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            g2.drawString("1.0", 18, padTop + 10);
            g2.drawString("0.0", 18, midY + 4);
            g2.drawString("-1.0", 14, padTop + plotH);
            g2.drawString("Time (s)", padLeft + plotW / 2 - 20, h - 12);

            if (samples == null || samples.length == 0) {
                return;
            }

            int totalFrames = samples.length / channels;
            int step = Math.max(1, totalFrames / plotW);
            g2.setColor(new Color(31, 119, 180));

            for (int x = 0; x < plotW; x++) {
                int startFrame = (int) ((x / (double) plotW) * totalFrames);
                int endFrame = Math.min(totalFrames, startFrame + step);
                float minVal = 0f;
                float maxVal = 0f;
                for (int f = startFrame; f < endFrame; f++) {
                    float v = samples[f * channels];
                    if (v < minVal) minVal = v;
                    if (v > maxVal) maxVal = v;
                }
                int yTop = midY - Math.round(maxVal * (plotH / 2.0f - 4));
                int yBottom = midY - Math.round(minVal * (plotH / 2.0f - 4));
                g2.drawLine(padLeft + x, yTop, padLeft + x, yBottom);
            }
        }
    }
}
