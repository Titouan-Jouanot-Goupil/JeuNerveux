package com.example.app.music;

import java.util.function.Supplier;

/**
 * Gives what the jukebox plays to a loudspeaker, on a thread of its own: the loudspeaker takes the samples as fast as it plays them.
 * The thread and the loudspeaker are there only while there is something to hear.
 */
public final class Player {

    /** What a platform plays samples with. */
    public interface Loudspeaker {
        void play(short[] samples);

        void dispose();
    }

    /** Samples given at once (about 46 ms). */
    private static final int CHUNK = 1024;
    /** Seconds of music a real loudspeaker can hold at most, with room to spare. */
    private static final double MAX_AHEAD_S = 2;

    private final Jukebox jukebox = new Jukebox();
    private final Supplier<Loudspeaker> loudspeakers;
    private Thread thread;
    private volatile boolean closing;

    /** @param loudspeakers gives a new one each time there is something to hear again, or fails when there is none */
    public Player(Supplier<Loudspeaker> loudspeakers) {
        this.loudspeakers = loudspeakers;
    }

    /** The music to hear from now on, once the one playing has faded out; null: silence. */
    public synchronized void play(Track track) {
        jukebox.play(track);
        if (track == null || thread != null) {
            return;
        }
        Loudspeaker loudspeaker;
        try {
            loudspeaker = loudspeakers.get();
        } catch (RuntimeException e) {
            System.err.println("[MUSIC] no music: " + e);
            return;
        }
        thread = new Thread(() -> feed(loudspeaker), "music");
        thread.setDaemon(true);
        thread.start();
    }

    private void feed(Loudspeaker loudspeaker) {
        short[] chunk = new short[CHUNK];
        long written = 0, start = System.nanoTime();
        try {
            while (!closing && (jukebox.fill(chunk) || !finished())) {
                loudspeaker.play(chunk);
                written += CHUNK;
                waitForLoudspeaker(written, start);
            }
        } catch (RuntimeException e) {
            System.err.println("[MUSIC] the loudspeaker failed, silence until another music is asked for: " + e);
        } finally {
            gone();
            letGo(loudspeaker);
        }
        System.out.printf("[MUSIC] stopped after %.1f s of music%n", written / (double) Tune.RATE);
    }

    /** One that failed may fail once more as it is let go: on a phone, an error nobody takes on any thread ends the whole game. */
    private static void letGo(Loudspeaker loudspeaker) {
        try {
            loudspeaker.dispose();
        } catch (RuntimeException e) {
            System.err.println("[MUSIC] the loudspeaker could not be let go: " + e);
        }
    }

    /** Silence: this thread ends, unless a music was asked for at this very moment. The next one gets a new thread. */
    private synchronized boolean finished() {
        if (jukebox.isOff()) {
            thread = null;
            return true;
        }
        return false;
    }

    /** This thread ends, whatever the reason: the next music gets a new one, if it has not got it already. */
    private synchronized void gone() {
        if (thread == Thread.currentThread()) {
            thread = null;
        }
    }

    /**
     * A real loudspeaker blocks until it has room, so the music never runs far ahead of the clock. Without any sound output
     * libGDX's returns at once: the thread then waits here instead of keeping a processor core busy.
     */
    private void waitForLoudspeaker(long written, long start) {
        double ahead = written / (double) Tune.RATE - (System.nanoTime() - start) / 1e9;
        if (ahead > MAX_AHEAD_S) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                closing = true;
            }
        }
    }

    /** The game closes: the music stops at once and lets the loudspeaker go. */
    public void close() {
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
