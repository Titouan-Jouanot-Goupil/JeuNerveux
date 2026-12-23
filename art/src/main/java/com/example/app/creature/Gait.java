package com.example.app.creature;

/**
 * How a creature goes, in shares of its size. A foot is put down before it, stays where it is on the ground while the body passes
 * over it, then is lifted and brought forward again: so the way one round of its steps covers follows from how far the foot
 * swings and how long it stays down, and no foot slides, whatever the speed.
 *
 * @param reach  how far a foot swings before and behind its hip; for a leap, how high it goes
 * @param duty   the part of a round a foot is on the ground: long in a walk, short in a run
 * @param stride the way a round covers; 0: it does not go by steps (it flies)
 */
public record Gait(double reach, double duty, double stride, Pace pace) {

    /** The order of the legs; or no legs: leaps, waves along the body, wings. */
    public enum Pace { WALK, RUN, TROT, GALLOP, HOP, WAVE, FLY }

    /** The legs, near the eye or on the far side. Two legs are a near and a far hind one. */
    public static final int NEAR_HIND = 0, NEAR_FORE = 1, FAR_HIND = 2, FAR_FORE = 3;
    public static final Gait FLIGHT = new Gait(0, 1, 0, Pace.FLY);
    /** More rounds a second than this and the eye loses the legs: a faster creature runs, its feet longer in the air. */
    private static final double MOST = 4.2, LEAPS = 3;
    /** From these speeds, in its own size a second, a beast on four legs trots, then gallops. */
    private static final double TROT = 1.45, GALLOP = 2.9;
    /** When each leg is put down, in parts of a round. */
    private static final double[] WALKING = {0, 0.25, 0.5, 0.75}, TROTTING = {0, 0.5, 0.5, 0}, GALLOPING = {0, 0.55, 0.12, 0.67};

    /** On two legs, or on six and more in turns, feet swinging this far, at a speed in its own size a second. */
    static Gait steps(double reach, double speed) {
        return steps(reach, speed, Pace.WALK);
    }

    /** On four legs. */
    static Gait paces(double reach, double speed) {
        return steps(reach, speed, speed < TROT ? Pace.WALK : speed < GALLOP ? Pace.TROT : Pace.GALLOP);
    }

    private static Gait steps(double reach, double speed, Pace pace) {
        double duty = Math.max(0.12, Math.min(0.62, Math.min(0.68 - 0.10 * speed, 2 * reach * MOST / speed)));
        return new Gait(reach, duty, 2 * reach / duty, pace);
    }

    /** On two legs at a run, this many rounds a second at this speed: the slower the feet, the longer both are in the air. */
    static Gait run(double reach, double speed, double rounds) {
        return new Gait(reach, 2 * reach * rounds / speed, speed / rounds, Pace.RUN);
    }

    /** By leaps at least this long, this high. */
    static Gait leaps(double length, double height, double speed) {
        return new Gait(height, 0.38, Math.max(length, speed / LEAPS), Pace.HOP);
    }

    /** By waves this long that run along its body and push on the ground. */
    static Gait waves(double length, double speed) {
        return new Gait(0, 1, Math.max(length, speed / MOST), Pace.WAVE);
    }

    /** A leg's own moment of the round. */
    private double own(int leg, double turn) {
        double t = turn - switch (pace) {
            case TROT -> TROTTING[leg];
            case GALLOP -> GALLOPING[leg];
            default -> WALKING[leg];
        };
        return t - Math.floor(t);
    }

    /** Whether this foot carries the body at this moment. */
    public boolean down(int leg, double turn) {
        return pace.compareTo(Pace.HOP) < 0 && own(leg, turn) < duty;
    }

    /** How far before its hip a foot is (behind it: below 0). */
    public double foot(int leg, double turn) {
        double t = own(leg, turn);
        return pace.compareTo(Pace.HOP) >= 0 ? 0 : t < duty ? reach * (1 - 2 * t / duty) : -reach * Math.cos(Math.PI * (t - duty) / (1 - duty));
    }

    /** How high a foot is on its way forward; 0 on the ground. */
    public double lift(int leg, double turn) {
        return pace.compareTo(Pace.HOP) >= 0 || down(leg, turn) ? 0 : (0.035 + 0.22 * reach) * Math.sin(Math.PI * (own(leg, turn) - duty) / (1 - duty));
    }

    /** In a leap, how high it is: 0 on the ground, 1 at the top. */
    double air(double turn) {
        return pace != Pace.HOP || turn < duty ? 0 : Math.sin(Math.PI * (turn - duty) / (1 - duty));
    }

    /** Between two leaps, how much it gathers itself, the most just before the next one: 1 at most. */
    double squash(double turn) {
        return pace != Pace.HOP || turn >= duty ? 0 : Math.sin(Math.PI * Math.pow(turn / duty, 1.4));
    }
}
