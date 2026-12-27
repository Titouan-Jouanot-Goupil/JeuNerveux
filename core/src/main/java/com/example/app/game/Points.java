package com.example.app.game;

import java.util.Locale;

/**
 * Defense and penetration, in points. Each {@link #DOUBLE} points of penetration above the defense it meets double what a blow takes, each as
 * many below halve it: health lost = strength x 2^((penetration - defense) / 10). So health and strength stay small numbers from the first
 * species to the dragon, though each is up to four times as strong as the one before.
 * <p>
 * To weigh one against another, the rules use what the points come to: the <b>toughness</b> of a body, the health it would need without its
 * defense, and the <b>force</b> of its blows, the strength it would need without its penetration.
 */
public final class Points {

    /** This many points double a blow, or halve it. */
    public static final double DOUBLE = 10;
    /** Of what makes a creature stronger than the weakest one, the share its points hold; the rest is health and strength. */
    private static final double SHARE = 0.9255;
    public static final Points NONE = new Points(0, 0);

    public final double defense, penetration;
    /** What they multiply: its health into toughness, its strength into force. */
    public final double hard, sharp;

    public Points(double defense, double penetration) {
        this.defense = defense;
        this.penetration = penetration;
        hard = factor(defense);
        sharp = factor(penetration);
    }

    /** What that many points multiply by. */
    public static double factor(double points) {
        return Math.pow(2, points / DOUBLE);
    }

    /** The points that multiply by that much: the other way round of {@link #factor}. */
    public static double of(double factor) {
        return DOUBLE * Math.log(factor) / Math.log(2);
    }

    /** The points of something this many times as strong as the weakest there is; health and strength hold the rest. */
    public static double in(double times) {
        return SHARE * of(times);
    }

    /** What grew that many times, in health and in blows alike, got these. */
    public static Points grown(double times) {
        return times == 1 ? NONE : new Points(in(times), in(times));
    }

    /** Points as the screens tell them: 38, and 2.4 where a tenth still counts. */
    public static String told(double points) {
        return points > 0 && points < 10 && Math.abs(points - Math.rint(points)) > 0.05 ? String.format(Locale.ROOT, "%.1f", points) : String.valueOf(Math.round(points));
    }

    public Points plus(Points more) {
        return more == NONE ? this : new Points(defense + more.defense, penetration + more.penetration);
    }
}
