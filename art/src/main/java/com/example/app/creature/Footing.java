package com.example.app.creature;

import com.example.app.paint.Plate;

import java.util.List;
import java.util.function.Function;

/**
 * Whether a creature's feet stay where they are put. Each foot is given a landmark as it is painted ({@link Plate#sole}). As the
 * creature goes forward, the landmark of a foot on the ground must go back as much in the picture: it stays on the same spot.
 *
 * @param slip   how far a landmark strays from its spot at most while its foot is down, in shares of the creature's size
 * @param stride the way of a round of steps the landmarks themselves ask for; 0: no foot is down long enough to tell
 */
public record Footing(double slip, double stride) {

    /** Moments of a round looked at, more than there are pictures; squares a side of what is looked at. */
    private static final int MOMENTS = 16;
    static final int SQUARES = 72;

    /** The feet of a creature drawn by code, going this way. */
    static Footing of(Gait gait, Frame frame, Function<Moment, Plate> drawing) {
        double stride = gait.stride() * frame.scale(), slip = 0, way = 0, time = 0;
        double[] landed = null, before = null;
        for (int i = 0; i <= MOMENTS; i++) {
            double t = i / (double) MOMENTS;
            List<Plate.Sole> soles = drawing.apply(new Moment(Moment.Act.GOING, t % 1, gait, -1, frame)).soles();
            double[] put = new double[soles.size()], x = new double[put.length];
            for (int f = 0; f < put.length; f++) {
                // Where on the ground the landmark is, the creature having come this far
                x[f] = soles.get(f).x();
                double spot = x[f] + stride * t;
                int leg = soles.get(f).leg();
                boolean stays = i > 0 && gait.down(leg, t % 1) && gait.down(leg, t - 1.0 / MOMENTS);
                put[f] = stays ? landed[f] : spot;
                slip = Math.max(slip, Math.abs(spot - put[f]));
                if (stays) {
                    way += before[f] - x[f];
                    time += 1.0 / MOMENTS;
                }
            }
            landed = put;
            before = x;
        }
        return new Footing(slip, time == 0 ? 0 : way / time);
    }
}
