package com.chatapp.common.util;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;
import java.io.File;
import java.nio.file.Files;

/**
 * Records a mono 16-bit PCM WAV file. All failures are surfaced as
 * IOException so the UI can show a friendly Vietnamese message when no
 * microphone is available.
 */
public class AudioRecorderUtil {
    public static final AudioFormat FORMAT = new AudioFormat(16_000f, 16, 1, true, false);

    private TargetDataLine line;
    private Thread writer;
    private File target;
    private volatile boolean recording;
    private long startedAt;

    public static boolean isMicrophoneAvailable() {
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        if (!AudioSystem.isLineSupported(info)) return false;
        try {
            TargetDataLine probe = (TargetDataLine) AudioSystem.getLine(info);
            probe.open(FORMAT);
            probe.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public synchronized void start(File target) throws Exception {
        if (recording) throw new IllegalStateException("Đang ghi âm");
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        if (!AudioSystem.isLineSupported(info)) {
            throw new IllegalStateException("Không tìm thấy micro trên thiết bị");
        }
        this.target = target;
        line = (TargetDataLine) AudioSystem.getLine(info);
        line.open(FORMAT);
        line.start();
        recording = true;
        startedAt = System.currentTimeMillis();
        writer = new Thread(() -> {
            try (AudioInputStream stream = new AudioInputStream(line)) {
                AudioSystem.write(stream, AudioFileFormat.Type.WAVE, target);
            } catch (Exception ignored) {
                // The line is closed by stop(); a partially written file is discarded.
            }
        }, "voice-recorder");
        writer.setDaemon(true);
        writer.start();
    }

    public synchronized RecordingResult stop() throws Exception {
        if (!recording) throw new IllegalStateException("Chưa bắt đầu ghi âm");
        recording = false;
        int elapsed = Math.max(1, (int) Math.round((System.currentTimeMillis() - startedAt) / 1000.0));
        line.stop();
        line.close();
        if (writer != null) writer.join(1500);
        if (target == null || !target.exists() || Files.size(target.toPath()) <= 44) {
            throw new IllegalStateException("Bản ghi âm rỗng, vui lòng thử lại");
        }
        return new RecordingResult(target, elapsed, Files.size(target.toPath()));
    }

    public synchronized void cancel() {
        recording = false;
        if (line != null) {
            line.stop();
            line.close();
        }
        if (target != null) {
            try {
                Files.deleteIfExists(target.toPath());
            } catch (Exception ignored) {
            }
        }
    }

    public boolean isRecording() {
        return recording;
    }

    public int elapsedSeconds() {
        return recording ? (int) ((System.currentTimeMillis() - startedAt) / 1000) : 0;
    }

    public record RecordingResult(File file, int durationSec, long size) {
    }
}
