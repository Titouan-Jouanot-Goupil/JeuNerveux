package com.example.app.core;

/**
 * How far a creature is in its steps, for its pictures: the ground it covers brings them on, at a walk or at a run. The rules only
 * tell it the way covered; {@link Motion} reads it when the creature is drawn.
 */
public final class Steps {

    /** How quickly its pace follows what it does: a stop of an instant does not turn a run into a walk. */
    private static final double SETTLES = 6;

    /** The way covered, in its own sizes; how much of it its pictures have shown; how many sizes a second it covers. */
    private double way, shown, pace;
    /** The part of a round of steps done, and whether it runs. */
    private double turn;
    private boolean runs;

    /** @param begun where in its steps it starts: no two of a pack in step */
    public Steps(double begun) {
        turn = begun - Math.floor(begun);
    }

    /** It covered some more ground, in its own sizes, in so many seconds. */
    public void cover(double sizes, double seconds) {
        way += sizes;
        pace += (sizes / seconds - pace) * Math.min(1, SETTLES * seconds);
    }

    /** The way covered in all, in its own sizes. */
    public double way() {
        return way;
    }

    /** Whether it runs, from this pace on; it does not change its mind at each little difference. */
    boolean runs(double from) {
        runs = pace > from * (runs ? 0.88 : 1.12);
        return runs;
    }

    /** The part of a round it is at, a round covering so many of its sizes. */
    double turn(double stride) {
        turn = (turn + (way - shown) / stride) % 1;
        shown = way;
        return turn;
    }
}
