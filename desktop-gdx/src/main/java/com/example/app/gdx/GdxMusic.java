package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.AudioDevice;
import com.example.app.Chiptune;

/**
 * The music on libGDX (5.2.5): the game's chiptune (the core renders it, as for Swing's Clip) looped through an
 * AudioDevice, fed by a thread of its own: the device takes the samples as fast as it plays them. One track at a time, as
 * on Swing (Sound); the music key stops and starts it.
 */
final class GdxMusic {
    /** Samples given to the device at once (about 46 ms). */
    private static final int CHUNK = 1024;
    /** Seconds of music a real device can hold at most, with room to spare. */
    private static final double MAX_AHEAD_S = 2;
    private static short[] samples;

    private AudioDevice device;
    private Thread thread;
    private volatile boolean playing;
    private volatile long written;

    /** The chiptune as 16-bit samples (rendered once). */
    private static synchronized short[] samples() {
        if (samples == null) {
            byte[] pcm = Chiptune.pcm();
            samples = new short[pcm.length / 2];
            for (int i = 0; i < samples.length; i++) {
                samples[i] = (short) ((pcm[2 * i] & 255) | pcm[2 * i + 1] << 8);
            }
        }
        return samples;
    }

    /** Plays the theme looped; nothing if it is already playing. */
    synchronized void play() {
        if (playing) {
            return;
        }
        short[] all = samples();
        AudioDevice d;
        try {
            d = Gdx.audio.newAudioDevice((int) Chiptune.RATE, true);
        } catch (RuntimeException e) {
            System.out.println("[MUSIC] theme not played: " + e);
            return;
        }
        device = d;
        written = 0;
        playing = true;
        thread = new Thread(() -> {
            int i = 0;
            long start = System.nanoTime();
            while (playing) {
                int n = Math.min(CHUNK, all.length - i);
                d.writeSamples(all, i, n);
                written += n;
                i = (i + n) % all.length;
                waitForDevice(start);
            }
        }, "music");
        thread.setDaemon(true);
        thread.start();
        System.out.println("[MUSIC] theme playing (libGDX)");
    }

    /**
     * A real device blocks until it has room, so the music never runs far ahead of the clock. Without any sound output
     * libGDX's device returns at once: the thread then waits here instead of keeping a processor core busy.
     */
    private void waitForDevice(long start) {
        double ahead = written / (double) Chiptune.RATE - (System.nanoTime() - start) / 1e9;
        if (ahead > MAX_AHEAD_S) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                playing = false;
            }
        }
    }

    /** Stops the music and lets the device go. */
    synchronized void stop() {
        if (!playing) {
            return;
        }
        playing = false;
        try {
            thread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        device.dispose();
        device = null;
        System.out.printf("[MUSIC] stopped after %.1f s of music%n", written / Chiptune.RATE);
    }
}
