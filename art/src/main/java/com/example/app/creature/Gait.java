package com.example.app.creature;

/**
 * How a creature goes, in shares of its size. A foot is put down before it, stays where it is on the ground while the body passes
 * over it, then is lifted and brought forward again: so the way one round of its steps covers follows from how far the foot
 * swings and how long it stays down, and no foot slides, whatever the speed. Legs that swing calmly at a speed they cannot
 * follow on the ground leave it: between two steps the whole creature is in the air.
 *
 * @param reach  how far a foot swings before and behind its hip
 * @param duty   the part of a round a foot is on the ground: long in a walk, short in a run
 * @param stride the way a round covers; 0: it does not go by steps (it flies)
 * @param height for a leap, how high it goes; between two steps, how high for each round it would spend in the air
 */
public record Gait(double reach, double duty, double stride, double height, Pace pace) {

    /** The order of the legs; or no legs: leaps, waves along the body, wings. */
    public enum Pace { WALK, RUN, TROT, GALLOP, HOP, WAVE, FLY }

    /** The legs, near the eye or on the far side. Two legs are a near and a far hind one. */
    public static final int NEAR_HIND = 0, NEAR_FORE = 1, FAR_HIND = 2, FAR_FORE = 3, LEGS = 4;
    public static final Gait FLIGHT = new Gait(0, 1, 0, 0, Pace.FLY);
    /** The part of a round a foot is down: at most in a walk; at least in a run and in a leap. */
    private static final double LONGEST = 0.62, SHORTEST = 0.05, LANDED = 0.45;
    /** A foot down this long always has another one down with it: a walk; shorter, four legs gallop. */
    private static final double WALKS = 0.5, TROTS = 0.22;
    private static final double BOUNCE = 0.14;
    /** When each leg is put down, in parts of a round. */
    private static final double[] WALKING = {0, 0.25, 0.5, 0.75}, TROTTING = {0, 0.5, 0.5, 0}, GALLOPING = {0, 0.55, 0.12, 0.67};

    /** On two legs, or on six and more in turns: feet swinging this far, at a speed in its own size a second, so many rounds a second. */
    static Gait steps(double reach, double speed, double rounds) {
        double duty = duty(reach, speed, rounds, LONGEST);
        return new Gait(reach, duty, 2 * reach / duty, BOUNCE, duty < WALKS ? Pace.RUN : Pace.WALK);
    }

    /** The same on four legs. */
    static Gait paces(double reach, double speed, double rounds) {
        double duty = duty(reach, speed, rounds, LONGEST);
        return new Gait(reach, duty, 2 * reach / duty, BOUNCE, duty < TROTS ? Pace.GALLOP : duty < WALKS ? Pace.TROT : Pace.WALK);
    }

    /** The same without a leap between two steps: someone who jogs, small legs in turns under a body that stays level. */
    static Gait level(double reach, double speed, double rounds) {
        double duty = duty(reach, speed, rounds, LONGEST);
        return new Gait(reach, duty, 2 * reach / duty, 0, Pace.RUN);
    }

    /** By leaps this high, its feet passing this far under it while they are on the ground. */
    static Gait leaps(double reach, double height, double speed, double rounds) {
        double duty = duty(reach, speed, rounds, LANDED);
        return new Gait(reach, duty, 2 * reach / duty, height, Pace.HOP);
    }

    /** By waves at least this long that run along its body and push on the ground. */
    static Gait waves(double length, double speed, double rounds) {
        return new Gait(0, 1, Math.max(length, speed / rounds), 0, Pace.WAVE);
    }

    /** How long a foot stays down for so many rounds a second at this speed. */
    private static double duty(double reach, double speed, double rounds, double most) {
        return Math.max(SHORTEST, Math.min(most, 2 * reach * rounds / speed));
    }

    /** A leg's own moment of the round. */
    private double own(int leg, double turn) {
        double t = turn - switch (pace) {
            case TROT -> TROTTING[leg];
            case GALLOP -> GALLOPING[leg];
            case HOP -> 0;
            default -> WALKING[leg];
        };
        return t - Math.floor(t);
    }

    private boolean feet() {
        return pace != Pace.WAVE && pace != Pace.FLY;
    }

    /** Whether this foot carries the body at this moment. */
    public boolean down(int leg, double turn) {
        return feet() && own(leg, turn) < duty;
    }

    /** How far before its hip a foot is (behind it: below 0). */
    public double foot(int leg, double turn) {
        double t = own(leg, turn);
        return !feet() ? 0 : t < duty ? reach * (1 - 2 * t / duty) : -reach * Math.cos(Math.PI * (t - duty) / (1 - duty));
    }

    /** How high a foot is on its way forward; 0 on the ground, and in a leap: the whole body goes up. */
    public double lift(int leg, double turn) {
        return !feet() || pace == Pace.HOP || down(leg, turn) ? 0 : (0.035 + 0.22 * reach) * Math.sin(Math.PI * (own(leg, turn) - duty) / (1 - duty));
    }

    /** How far a leap has gone, from 0 as it leaves the ground to 1 as it lands; 0 on the ground. */
    double flight(double turn) {
        return pace != Pace.HOP || turn < duty ? 0 : (turn - duty) / (1 - duty);
    }

    /** How high the whole creature is, in shares of its size: in a leap, or between two steps, all its feet in the air. */
    double air(double turn) {
        if (pace == Pace.HOP) {
            return height * Math.sin(Math.PI * flight(turn));
        }
        if (pace != Pace.RUN && pace != Pace.TROT && pace != Pace.GALLOP) {
            return 0;
        }
        double since = 1, until = 1;
        for (int leg = 0; leg < LEGS; leg += pace == Pace.RUN ? 2 : 1) {
            double t = own(leg, turn);
            if (t < duty) {
                return 0;
            }
            since = Math.min(since, t - duty);
            until = Math.min(until, 1 - t);
        }
        return height * (since + until) * Math.sin(Math.PI * since / (since + until));
    }

    /** Between two leaps, how flat it is: it lands, gathers itself, and pushes off. */
    double squash(double turn) {
        return pace != Pace.HOP || turn >= duty ? 0 : Math.sin(Math.PI * (0.2 + 0.7 * turn / duty));
    }
}
