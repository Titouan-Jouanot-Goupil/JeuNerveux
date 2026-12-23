package com.example.app.creature;

import com.example.app.creature.Gait.Pace;
import com.example.app.paint.Warp;

/**
 * How the whole body gives with what it does: it rises with each breath, rides its steps, rocks in a gallop, stretches in a leap,
 * throws itself forward to strike. Feet on the ground stay where they are: the lower a part, the less it moves.
 */
final class Bend implements Warp {

    /** Upwards; forward; the nose down (its tail up); all of it, feet too; how much flatter it is; its feet before or behind it. */
    private final double rise, lean, nose, leap, flat, swept;
    private final boolean flying;
    private final Frame frame;

    private Bend(Frame frame, double rise, double lean, double nose, double leap, double flat, double swept, boolean flying) {
        this.frame = frame;
        this.rise = rise;
        this.lean = lean;
        this.nose = nose;
        this.leap = leap;
        this.flat = flat;
        this.swept = swept;
        this.flying = flying;
    }

    static Bend of(Look k, int squares) {
        Moment at = k.at();
        boolean flying = at.gait().pace() == Pace.FLY;
        double one = 1.0 / squares;
        return switch (at.act()) {
            case REST -> new Bend(at.frame(), flying || k.body().equals("slime") ? 0 : Math.max(0.010, one) * at.swing(), 0, 0, 0, 0, 0, flying);
            case GOING -> going(k, one, flying);
            // What stings strikes with its tail: its nose goes up instead of down
            case STRIKE -> new Bend(at.frame(), 0, 0.095 * at.blow(), (k.has("stinger") ? -0.20 : k.body().equals("biped") ? 0 : 0.11) * at.blow(), 0, 0, 0, flying);
        };
    }

    private static Bend going(Look k, double one, boolean flying) {
        Moment at = k.at();
        Gait g = at.gait();
        double turn = at.turn(), leap = at.air(), twice = Math.cos(4 * Math.PI * (turn - g.duty() / 2));
        return switch (g.pace()) {
            // Highest when it stands on one foot, twice a round
            case WALK -> new Bend(at.frame(), Math.max(0.010, 0.55 * one) * twice, 0, 0, 0, 0, 0, false);
            // Lowest on the foot that carries it, both feet in the air between two steps, and leaning into it
            case RUN -> new Bend(at.frame(), -0.022 * twice, 0.030, 0, leap, 0, 0, false);
            case TROT -> new Bend(at.frame(), -Math.max(0.012, 0.55 * one) * twice, 0, 0, leap, 0, 0, false);
            case GALLOP -> new Bend(at.frame(), 0.020 * Math.sin(2 * Math.PI * (turn - 0.2)), 0, 0.085 * Math.cos(2 * Math.PI * (turn - 0.05)), leap, 0, 0, false);
            // Nose up as it leaves the ground, down as it comes back; its feet stay where they landed while it passes over them
            case HOP -> new Bend(at.frame(), 0, 0, leap == 0 ? 0 : -0.16 * Math.cos(Math.PI * at.flight()), leap, 0.17 * at.squash() - 0.5 * leap, g.foot(0, turn), false);
            default -> new Bend(at.frame(), 0, 0, 0, 0, 0, 0, flying);
        };
    }

    @Override
    public void move(double[] xy, int i) {
        double x = xy[i], y = xy[i + 1];
        double held = flying ? 1 : Math.max(0, Math.min(1, (0.93 - y) / 0.33));
        // Nothing is pushed out of the picture
        double room = Math.max(0, Math.min(1, lean > 0 ? (0.975 - x) / 0.30 : (x - 0.01) / 0.20));
        double up = rise * held * Math.max(0, Math.min(1, y / 0.10)) - nose * held * (x - 0.48) + leap;
        double low = Math.max(0, Math.min(1, (y - 0.40) / 0.50));
        xy[i] = 0.5 + (x - 0.5) * (1 + flat * 0.7 * (1 - low)) + lean * held * room + swept * low;
        xy[i + 1] = Frame.GROUND - (Frame.GROUND - y) * (1 - flat) - up;
        frame.fit(xy, i);
    }
}
