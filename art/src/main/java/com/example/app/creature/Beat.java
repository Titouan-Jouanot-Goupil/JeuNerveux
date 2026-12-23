package com.example.app.creature;

/**
 * A moment of a wing beat.
 *
 * @param lift how high the wing is: 1 all the way up, -1 all the way down
 * @param lag  how far the feathers' ends stay behind the arm: over it on the way down, under it on the way up
 * @param open how much of its length shows: on its way up a wing folds
 * @param turn where the beat is, from 0 to 1, for what ripples along with it
 */
record Beat(double lift, double lag, double open, double turn) {

    /** Seen a little from above, a wing held level shows under the body on the near side and over it on the far one. */
    private static final double TILT = 0.40;
    /** A bird raises its wings higher than it lowers them. */
    private static final double LOWEST = -0.84;

    /** One of the pictures of a beat, the wings up at the first; the one after the last is a glide. */
    static Beat at(int frame, int frames) {
        return frame == frames ? new Beat(0.12, 0.14, 1, 0.12) : at(frame / (double) frames);
    }

    private static Beat at(double turn) {
        double a = 2 * Math.PI * turn;
        return new Beat(0.08 + 0.92 * Math.cos(a), Math.sin(a) * 0.30, 1 - 0.16 * Math.max(0, -Math.sin(a)), turn);
    }

    /** The wings of a creature: a beat a round; hardly moving when it rests on the ground; thrown down when it strikes. */
    static Beat of(Moment at) {
        return switch (at.act()) {
            case GOING -> at(at.turn());
            case REST -> new Beat(1 - 0.45 * at.swing(), 0.12 * Math.sin(2 * Math.PI * at.turn()), 1, at.turn());
            case STRIKE -> new Beat(1 - 1.8 * at.bite(), 0, 1, at.turn());
        };
    }

    Beat near() {
        return seen(-TILT);
    }

    Beat far() {
        return seen(TILT);
    }

    private Beat seen(double tilt) {
        return new Beat(Math.max(LOWEST, lift + tilt * Math.sqrt(Math.max(0, 1 - lift * lift))), lag, open, turn);
    }

    /** How high the feathers' ends are. */
    double ends() {
        return Math.max(-1, Math.min(1, lift + lag));
    }

    /** From 0 with the wings up to 1 with them down: the arm. */
    double lowered() {
        return (1 - lift) / 2;
    }

    /** How far the body is lifted by the stroke, 1 at most: the wings push it up on their way down. */
    double heave() {
        return -Math.sin(2 * Math.PI * turn);
    }

    /** A wave that runs along a tail or a pair of legs, `behind` a share of a beat later. */
    double wave(double behind) {
        return Math.sin(2 * Math.PI * (turn - behind));
    }
}
