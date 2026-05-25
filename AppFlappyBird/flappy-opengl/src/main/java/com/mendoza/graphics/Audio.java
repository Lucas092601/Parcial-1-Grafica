package com.mendoza.graphics;

import javax.sound.sampled.*;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Audio {
    private final Clip scoreClip;
    private final Clip gameOverClip;

    public Audio() {
        scoreClip = loadClip(new String[]{
            "/com/mendoza/graphics/sfx_point.wav",
            "src/main/java/com/mendoza/graphics/sfx_point.wav",
            "target/classes/com/mendoza/graphics/sfx_point.wav"
        });
        gameOverClip = loadClip(new String[]{
            "/com/mendoza/graphics/sfx_die.wav",
            "/com/mendoza/graphics/m.wav",
            "src/main/java/com/mendoza/graphics/sfx_die.wav",
            "src/main/java/com/mendoza/graphics/m.wav",
            "target/classes/com/mendoza/graphics/sfx_die.wav",
            "target/classes/com/mendoza/graphics/m.wav"
        });
    }

    public void reproducirSonidoSalto() {
        playToneAsync(880, 100);
    }

    public void reproducirSonidoPunto() {
        playClip(scoreClip);
    }

    public void reproducirSonidoGameOver() {
        playClip(gameOverClip);
    }

    public void detener() {
        stopClip(scoreClip);
        stopClip(gameOverClip);
    }

    private Clip loadClip(String[] resourceNames) {
        for (String name : resourceNames) {
            Clip clip = loadClipFromResource(name);
            if (clip != null) {
                return clip;
            }
            clip = loadClipFromPath(name.startsWith("/") ? name.substring(1) : name);
            if (clip != null) {
                return clip;
            }
        }
        return null;
    }

    private Clip loadClipFromResource(String resourceName) {
        try (InputStream raw = Audio.class.getResourceAsStream(resourceName)) {
            if (raw == null) {
                return null;
            }
            return loadClipFromStream(raw);
        } catch (UnsupportedAudioFileException | IOException | LineUnavailableException e) {
            return null;
        }
    }

    private Clip loadClipFromPath(String fileName) {
        Path path = Paths.get(fileName);
        if (!Files.exists(path)) {
            path = Paths.get("audio", fileName);
            if (!Files.exists(path)) {
                return null;
            }
        }
        try (InputStream raw = Files.newInputStream(path)) {
            return loadClipFromStream(raw);
        } catch (UnsupportedAudioFileException | IOException | LineUnavailableException e) {
            return null;
        }
    }

    private Clip loadClipFromStream(InputStream raw) throws UnsupportedAudioFileException, IOException, LineUnavailableException {
        try (BufferedInputStream buffered = new BufferedInputStream(raw);
             AudioInputStream ais = AudioSystem.getAudioInputStream(buffered)) {
            Clip clip = AudioSystem.getClip();
            clip.open(ais);
            return clip;
        }
    }

    private void playClip(Clip clip) {
        if (clip == null) {
            return;
        }
        if (clip.isRunning()) {
            clip.stop();
        }
        clip.setFramePosition(0);
        clip.start();
    }

    private void stopClip(Clip clip) {
        if (clip == null) {
            return;
        }
        if (clip.isRunning()) {
            clip.stop();
        }
        clip.setFramePosition(0);
    }

    private void playToneAsync(int frequency, int durationMs) {
        new Thread(() -> {
            try {
                int sampleRate = 44100;
                byte[] buffer = new byte[sampleRate * durationMs / 1000 * 2];
                for (int i = 0; i < buffer.length / 2; i++) {
                    double t = i / (double) sampleRate;
                    double value = Math.sin(2 * Math.PI * frequency * t);
                    short sample = (short) (value * 0.6 * Short.MAX_VALUE);
                    buffer[i * 2] = (byte) (sample & 0xFF);
                    buffer[i * 2 + 1] = (byte) ((sample >> 8) & 0xFF);
                }
                AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, false);
                try (SourceDataLine line = (SourceDataLine) AudioSystem.getLine(new DataLine.Info(SourceDataLine.class, format))) {
                    line.open(format);
                    line.start();
                    line.write(buffer, 0, buffer.length);
                    line.drain();
                }
            } catch (Throwable ignored) {
            }
        }).start();
    }
}

