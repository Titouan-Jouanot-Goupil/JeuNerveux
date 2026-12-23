package com.example.app.creature;

import com.example.app.creature.Gait.Pace;
import com.example.app.paint.Warp;

/**
 * How the whole body gives with what it does: it rises with each breath, rides its steps, rocks in a gallop, stretches in a leap,
 * throws itself forward to strike. Feet on the ground stay where they are: the lower a part, the less it moves.
 */
final class Bend implements Warp {

    private static final double GROUND = 0.965;

    /** Upwards; forward; the nose down (its tail up); all of it, feet too; how much flatter it is. */
    private final double rise, lean, nose, leap, flat;
    private final boolean flying;

    private Bend(double rise, double lean, double nose, double leap, double flat, boolean flying) {
        this.rise = rise;
        this.lean = lean;
        this.nose = nose;
        this.leap = leap;
        this.flat = flat;
        this.flying = flying;
    }

    static Bend of(Look k, int squares) {
        Moment at = k.at();
        Gait g = at.gait();
        boolean flying = g.pace() == Pace.FLY;
        double turn = at.turn(), one = 1.0 / squares;
        return switch (at.act()) {
            case REST -> new Bend(flying || k.body().equals("slime") ? 0 : Math.max(0.010, one) * at.swing(), 0, 0, 0, 0, flying);
            case GOING -> switch (g.pace()) {
                // Highest when it stands on one foot, twice a round
                case WALK, TROT -> new Bend(Math.max(g.pace() == Pace.TROT ? 0.016 : 0.010, 0.55 * one) * Math.cos(4 * Math.PI * (turn - g.duty() / 2)), 0, 0, 0, 0, false);
                // Highest between two steps, both feet in the air, and leaning into it
                case RUN -> new Bend(-0.022 * Math.cos(4 * Math.PI * (turn - g.duty() / 2)), 0.030, 0, 0, 0, false);
                case GALLOP -> new Bend(0.020 * Math.sin(2 * Math.PI * (turn - 0.2)), 0, 0.085 * Math.cos(2 * Math.PI * (turn - 0.05)), 0, 0, false);
                // Nose up as it leaves the ground, down as it comes back
                case HOP -> new Bend(0, 0, at.air() == 0 ? 0 : -0.16 * Math.cos(Math.PI * (turn - g.duty()) / (1 - g.duty())), g.reach() * at.air(), 0.17 * at.squash() - 0.05 * at.air(), false);
                default -> new Bend(0, 0, 0, 0, 0, flying);
            };
            // What stings strikes with its tail: its nose goes up instead of down
            case STRIKE -> new Bend(0, 0.095 * at.blow(), (k.has("stinger") ? -0.20 : k.body().equals("biped") ? 0 : 0.11) * at.blow(), 0, 0, flying);
        };
    }

    @Override
    public void move(double[] xy, int i) {
        double x = xy[i], y = xy[i + 1];
        double held = flying ? 1 : Math.max(0, Math.min(1, (0.93 - y) / 0.33));
        // Nothing is pushed out of the picture
        double room = Math.max(0, Math.min(1, lean > 0 ? (0.975 - x) / 0.30 : (x - 0.01) / 0.20));
        double up = rise * held * Math.max(0, Math.min(1, y / 0.10)) - nose * held * (x - 0.48) + leap;
        xy[i] = 0.5 + (x - 0.5) * (1 + flat * 0.7) + lean * held * room;
        xy[i + 1] = GROUND - (GROUND - y) * (1 - flat) - up;
    }
}
