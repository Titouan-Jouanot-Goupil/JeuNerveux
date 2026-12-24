package com.example.app.music;

/**
 * Which music is heard, from the one the game wants at each step. A new one must be wanted for a moment first: walking along the
 * border of two zones does not change the music at every step, and a boss's music does not stop the second its boss falls.
 */
public final class Soundtrack {

    /** Seconds a new music is wanted before it is heard; longer when a boss or the phoenix is left behind. */
    static final double HOLD_S = 2, LEAVE_S = 6;

    private Track heard;
    private double wantedFor;

    /** One step of the game: the music to hear now. */
    public Track step(Track wanted, double dt) {
        if (wanted.equals(heard)) {
            wantedFor = 0;
            return heard;
        }
        wantedFor += dt;
        if (heard == null || wantedFor >= hold(wanted)) {
            heard = wanted;
            wantedFor = 0;
        }
        return heard;
    }

    private double hold(Track wanted) {
        if (heard.equals(Track.MENU) || wanted.equals(Track.MENU)) {
            return 0;       // a run begins or ends
        }
        return heard.isEncounter() ? LEAVE_S : HOLD_S;
    }
}
