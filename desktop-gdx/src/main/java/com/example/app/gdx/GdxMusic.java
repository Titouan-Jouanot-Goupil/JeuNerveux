package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.AudioDevice;
import com.example.app.music.Jukebox;
import com.example.app.music.Track;
import com.example.app.music.Tune;

/**
 * The music on libGDX: what the core's jukebox plays, given to an AudioDevice by a thread of its own: the device takes the samples as
 * fast as it plays them. The thread and the device are there only while there is something to hear.
 */
final class GdxMusic {
    /** Samples given to the device at once (about 46 ms). */
    private static final int CHUNK = 1024;
    /** Seconds of music a real device can hold at most, with room to spare. */
    private static final double MAX_AHEAD_S = 2;

    private final Jukebox jukebox = new Jukebox();
    private Thread thread;
    private volatile boolean closing;

    /** The music to hear from now on, once the one playing has faded out; null: silence. */
    synchronized void play(Track track) {
        jukebox.play(track);
        if (track == null || thread != null) {
            return;
        }
        AudioDevice device;
        try {
            device = Gdx.audio.newAudioDevice(Tune.RATE, true);
        } catch (RuntimeException e) {
            System.err.println("[MUSIC] no music: " + e);
            return;
        }
        thread = new Thread(() -> feed(device), "music");
        thread.setDaemon(true);
        thread.start();
    }

    private void feed(AudioDevice device) {
        short[] chunk = new short[CHUNK];
        long written = 0, start = System.nanoTime();
        while (!closing && (jukebox.fill(chunk) || !finished())) {
            device.writeSamples(chunk, 0, CHUNK);
            written += CHUNK;
            waitForDevice(written, start);
        }
        device.dispose();
        System.out.printf("[MUSIC] stopped after %.1f s of music%n", written / (double) Tune.RATE);
    }

    /** Silence: this thread ends, unless a music was asked for at this very moment. The next one gets a new thread. */
    private synchronized boolean finished() {
        if (jukebox.isOff()) {
            thread = null;
            return true;
        }
        return false;
    }

    /**
     * A real device blocks until it has room, so the music never runs far ahead of the clock. Without any sound output
     * libGDX's device returns at once: the thread then waits here instead of keeping a processor core busy.
     */
    private void waitForDevice(long written, long start) {
        double ahead = written / (double) Tune.RATE - (System.nanoTime() - start) / 1e9;
        if (ahead > MAX_AHEAD_S) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                closing = true;
            }
        }
    }

    /** The game closes: the music stops at once and lets the device go. */
    void close() {
        closing = true;
        Thread last;
        synchronized (this) {
            last = thread;
        }
        if (last != null) {
            try {
                last.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
