package com.example.app.core;

/**
 * How many steps of the rules the next picture takes. The rules move by steps of 1/60 s: a computer too slow for its pictures takes
 * more steps between two of them, so that the game keeps the clock's time instead of playing in slow motion.
 */
public final class Pace {
    private static final double STEP = 1.0 / 60;
    /** The clock's time is kept down to 15 pictures a second; below, or after a long stop, the game slows down rather than leap. */
    public static final int MOST = 4;
    /** The part of its lateness forgotten at each picture: a frame cap off by a hair never adds up to a step. */
    private static final double FORGOTTEN = 0.02;

    /** How far the game is behind the clock, in seconds; below 0 ahead of it. */
    private double late;

    /** When the next picture is due on a screen faster than the game, in nanoseconds. */
    private double due = Double.NEGATIVE_INFINITY;

    /**
     * Whether a screen that asks for `asked` pictures a second wants this one too early for a game that makes `made` of them: it then
     * gets the last one again, or the game would run too fast. A picture may be half a turn of the screen early, never one late.
     */
    public boolean tooSoon(long now, double asked, int made) {
        double between = 1e9 / made;
        if (asked < made * 1.1) {
            return false;
        }
        if (now < due - 0.5e9 / asked) {
            return true;
        }
        due = Math.max(due + between, now - between);
        return false;
    }

    /** The steps for a picture that starts `elapsed` seconds after the one before; `usual`: those of a picture on time. */
    public int steps(double elapsed, int usual) {
        late = Math.max(-STEP, late * (1 - FORGOTTEN) + elapsed - usual * STEP);
        int more = Math.max(0, Math.min((int) (late / STEP), MOST - usual));
        // What cannot be caught up now is let go
        late = Math.min(late - more * STEP, STEP);
        return usual + more;
    }
}
