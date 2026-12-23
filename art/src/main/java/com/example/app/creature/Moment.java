package com.example.app.creature;

/**
 * What a creature does in one of its pictures, and how far it is into it.
 *
 * @param turn  from 0 to 1: of a breath, of a round of its steps or its wings, or of a blow
 * @param hit   how far it is into a blow it strikes as it goes, from 0 to 1; below 0: none
 * @param frame how it is fitted into its picture
 */
public record Moment(Act act, double turn, Gait gait, double hit, Frame frame) {

    public enum Act { REST, GOING, STRIKE }

    /** Where a foot is from its place at rest: forward, and up; which leg it is on, or none of them. */
    record Step(double x, double up, int leg) {
        /** A foot thrown by a blow. */
        Step(double x, double up) {
            this(x, up, NO_LEG);
        }
    }

    static final int NO_LEG = -1;
    public static final Moment STILL = new Moment(Act.REST, 0, Gait.FLIGHT, -1, Frame.WHOLE);
    /** How much of a movement shows in a creature that only breathes. */
    private static final double QUIET = 0.5;
    /** Pictures a round, for what flickers. */
    private static final int FLICKERS = 8;
    /** A blow at each quarter: gathered, thrown, held, drawn back. */
    private static final double[] BLOW = {-0.75, 1, 0.75, 0.25, 0};

    boolean going() {
        return act == Act.GOING;
    }

    /** From 0 to 1 and back to 0 over the round. */
    double swing() {
        return (1 - Math.cos(2 * Math.PI * turn)) / 2;
    }

    /** How far a movement has gone from its place at rest: 0 there, 1 at its end. */
    double part() {
        return switch (act) {
            case REST -> QUIET * swing();
            case GOING -> swing();
            case STRIKE -> bite();
        };
    }

    /** A blow: below 0 while the creature draws back, 1 when it hits; 0 when it does not strike. */
    double blow() {
        if (hit < 0) {
            return 0;
        }
        double t = hit * (BLOW.length - 1);
        int i = Math.min(BLOW.length - 2, (int) t);
        return BLOW[i] + (BLOW[i + 1] - BLOW[i]) * (t - i);
    }

    /** The blow without its beginning: how wide the mouth opens. */
    double bite() {
        return Math.max(0, blow());
    }

    /** A wave that runs along a body as it goes, `behind` a share of a round later. */
    double wave(double behind) {
        return going() ? Math.sin(2 * Math.PI * (turn - behind)) : 0;
    }

    Step foot(int leg) {
        return going() ? new Step(gait.foot(leg, turn), gait.lift(leg, turn), leg) : new Step(0, 0, leg);
    }

    /** How high the whole creature is off the ground. */
    double air() {
        return going() ? gait.air(turn) : 0;
    }

    /** How far a leap has gone: 0 on the ground, then up to 1 as it lands. */
    double flight() {
        return going() ? gait.flight(turn) : 0;
    }

    double squash() {
        return going() ? gait.squash(turn) : 0;
    }

    /** Its number, for what is never twice the same: sparks, embers. */
    int flicker() {
        return (int) Math.round(turn * FLICKERS) + 2 * act.ordinal();
    }
}
