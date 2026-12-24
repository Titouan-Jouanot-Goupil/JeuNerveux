package com.example.app.music;

import java.io.IOException;

/**
 * The samples to hear, one music at a time: when another is asked for, the one playing fades out first, then the new one starts from
 * its beginning. {@link #play} is called by the game, {@link #fill} by whoever feeds the loudspeaker, on its own thread.
 */
public final class Jukebox {

    private static final int FADE = (int) (0.6 * Tune.RATE);

    /** What the game asks for; null: silence. */
    private volatile Track wanted;

    private Track playing;
    /** Null when nothing plays: silence, or a score that could not be read. */
    private Tune tune;
    private short[] bar = {};
    private int at;
    /** Samples left of the fade of the music on its way out. */
    private int fading;

    /** The music to hear from now on; null: silence. */
    public void play(Track track) {
        wanted = track;
    }

    /** Nothing is asked for. */
    public boolean isOff() {
        return wanted == null;
    }

    /** The next samples; false, and zeros, when there is nothing left to hear until {@link #play} asks for a music. */
    public boolean fill(short[] out) {
        Track next = wanted;
        for (int i = 0; i < out.length; i++) {
            if (playing != null && !playing.equals(next) && fading == 0) {
                fading = FADE;
            }
            if (fading > 0) {
                out[i] = (short) (sample() * --fading / FADE);
                if (fading == 0) {
                    playing = null;
                }
            } else {
                if (playing == null && next != null) {
                    start(next);
                }
                out[i] = sample();
            }
        }
        return playing != null || next != null;
    }

    private void start(Track track) {
        playing = track;
        bar = new short[0];
        at = 0;
        try {
            tune = new Tune(Score.load(track));
            System.out.println("[MUSIC] " + track.name());
        } catch (IOException e) {
            tune = null;
            System.err.println("[MUSIC] " + track.name() + " is not played: " + e.getMessage());
        }
    }

    private short sample() {
        if (tune == null || playing == null) {
            return 0;
        }
        if (at == bar.length) {
            bar = tune.next();
            at = 0;
        }
        return bar[at++];
    }
}
