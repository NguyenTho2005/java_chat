package com.chatapp.client.ui.components;

import com.chatapp.client.ui.UiTheme;
import com.chatapp.common.util.DateTimeUtils;

import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;

public class VoicePlayerWidget extends JPanel {
    private final File file;
    private final JButton playButton = new JButton("▶");
    private final WaveformBar waveform = new WaveformBar();
    private final JLabel timeLabel = new JLabel();
    private final Timer timer;
    private Clip clip;
    private boolean playing;

    public VoicePlayerWidget(File file, int durationSec) {
        this.file = file;
        setOpaque(false);
        setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));
        playButton.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 12));
        playButton.setForeground(UiTheme.ACCENT);
        playButton.setBackground(UiTheme.panel());
        playButton.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 6, 2, 6));
        playButton.setFocusPainted(false);
        playButton.setContentAreaFilled(false);
        playButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        playButton.setPreferredSize(new Dimension(30, 30));
        add(playButton);
        waveform.setPreferredSize(new Dimension(180, 30));
        add(waveform);
        timeLabel.setFont(UiTheme.FONT_SMALL);
        timeLabel.setForeground(UiTheme.muted());
        timeLabel.setText(DateTimeUtils.duration(durationSec));
        add(timeLabel);
        playButton.addActionListener(e -> toggle());
        waveform.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                seek(e.getX() / (double) Math.max(1, waveform.getWidth()));
            }
        });
        timer = new Timer(80, e -> updateProgress());
        timer.setRepeats(true);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.DISPLAYABILITY_CHANGED) != 0
                    && !isDisplayable()) disposeClip();
        });
    }

    private void toggle() {
        if (playing) {
            pause();
        } else {
            play();
        }
    }

    private void play() {
        try {
            if (clip == null) {
                clip = AudioSystem.getClip();
                clip.open(AudioSystem.getAudioInputStream(file));
            }
            clip.start();
            playing = true;
            playButton.setText("❚❚");
            timer.start();
        } catch (Exception e) {
            playButton.setText("!");
            playButton.setToolTipText("Không thể phát tệp âm thanh: " + e.getMessage());
        }
    }

    private void pause() {
        if (clip != null) clip.stop();
        playing = false;
        playButton.setText("▶");
        timer.stop();
        updateProgress();
    }

    private void seek(double fraction) {
        if (clip == null) {
            try {
                clip = AudioSystem.getClip();
                clip.open(AudioSystem.getAudioInputStream(file));
            } catch (Exception e) {
                return;
            }
        }
        int frame = (int) Math.max(0, Math.min(clip.getFrameLength() - 1,
                clip.getFrameLength() * Math.max(0, Math.min(1, fraction))));
        clip.setFramePosition(frame);
        updateProgress();
    }

    private void updateProgress() {
        if (clip == null) return;
        long length = clip.getMicrosecondLength();
        long position = clip.getMicrosecondPosition();
        waveform.setProgress(length <= 0 ? 0 : Math.min(1, position / (double) length));
        timeLabel.setText(DateTimeUtils.duration((int) (position / 1_000_000)));
        if (playing && position >= length) {
            playing = false;
            clip.stop();
            clip.setFramePosition(0);
            playButton.setText("▶");
            timer.stop();
            waveform.setProgress(0);
            timeLabel.setText(DateTimeUtils.duration((int) (length / 1_000_000)));
        }
    }

    private void disposeClip() {
        timer.stop();
        if (clip != null) {
            clip.stop();
            clip.close();
            clip = null;
        }
    }

    private static class WaveformBar extends JPanel {
        private double progress;

        WaveformBar() {
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Nhấn để tua tin nhắn thoại");
        }

        void setProgress(double progress) {
            this.progress = progress;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int bars = 38;
                int gap = 2;
                double barWidth = Math.max(1.5, (getWidth() - gap * (bars - 1)) / (double) bars);
                for (int i = 0; i < bars; i++) {
                    double phase = Math.sin(i * 0.55) * 0.28 + Math.sin(i * 1.21) * 0.2;
                    int height = (int) (6 + (getHeight() - 8) * (0.35 + Math.abs(phase)));
                    height = Math.max(4, Math.min(getHeight() - 2, height));
                    int x = (int) (i * (barWidth + gap));
                    int y = (getHeight() - height) / 2;
                    boolean passed = x < getWidth() * progress;
                    g.setColor(passed ? UiTheme.ACCENT : UiTheme.alpha(UiTheme.muted(), 120));
                    g.fillRoundRect(x, y, Math.max(1, (int) barWidth), height, 2, 2);
                }
            } finally {
                g.dispose();
            }
        }
    }
}
