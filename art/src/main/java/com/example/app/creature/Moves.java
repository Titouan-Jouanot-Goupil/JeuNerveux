package com.example.app.creature;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The pictures of a creature, in order, and how they follow each other: it breathes, it goes, it strikes. What flies beats its
 * wings at rest as well, with the same pictures.
 */
public final class Moves {

    private static final int BREATH = 4, ROUND = 8, BLOW = 4;
    /** Pictures of a blow a second: over in a quarter of a second, about as long as the game holds one. */
    private static final int BLOWS = 16;

    private final Gait gait;
    /** Pictures a second: of its breath, and of its steps at its usual speed or of its wings. */
    private final double calm, brisk;

    private Moves(Gait gait, double calm, double brisk) {
        this.gait = gait;
        this.calm = calm;
        this.brisk = brisk;
    }

    /** A creature of a size on screen that covers so many times its own size in a second. */
    public static Moves of(Look k, double speed, int px) {
        Gait gait = gait(k, speed);
        if (gait.pace() == Gait.Pace.FLY) {
            double beat = ROUND * beats(k, px);
            return new Moves(gait, beat * 0.75, beat);
        }
        return walking(gait, speed, px);
    }

    /** Someone on two legs, a foot swinging this far. */
    static Moves steps(double reach, double speed, int px) {
        return walking(Gait.steps(reach, speed), speed, px);
    }

    private static Moves walking(Gait gait, double speed, int px) {
        return new Moves(gait, BREATH / (1.0 + px / 120.0), ROUND * speed / gait.stride());
    }

    private static Gait gait(Look k, double speed) {
        return switch (k.body()) {
            case "bird" -> k.has("griffin") ? Gait.paces(0.11, speed) : k.has("penguin") ? Gait.steps(0.09, speed) : Gait.FLIGHT;
            case "wisp", "phoenix" -> Gait.FLIGHT;
            case "insect" -> k.has("wings_bug") ? Gait.FLIGHT : Gait.steps(0.055, speed);
            case "spider", "scorpion" -> Gait.steps(0.060, speed);
            case "serpent" -> k.has("multi") ? Gait.steps(0.055, speed) : Gait.waves(k.has("worm") ? 0.50 : 0.60, speed);
            case "slime" -> Gait.leaps(0.75, 0.10, speed);
            case "hopper" -> Gait.leaps(1.10, 0.08, speed);
            case "biped" -> Gait.steps(Creatures.reach(k), speed);
            case "drake" -> Gait.steps(0.10, speed);
            case "dragon" -> Gait.paces(0.10, speed);
            default -> Beasts.gait(k, speed);
        };
    }

    /** Rounds a second of what flies: the bigger the wings, the slower. */
    private static double beats(Look k, int px) {
        return switch (k.body()) {
            case "wisp" -> k.any("fire", "dust") ? 1.6 : 1.1;
            // The wings of a bee are a blur: its round is that of its body, up and down
            case "insect" -> k.has("stinger") ? 2.5 : 3.2;
            default -> 5 * Math.sqrt(26.0 / px);
        };
    }

    private boolean flies() {
        return gait.pace() == Gait.Pace.FLY;
    }

    /** What each picture shows; the first one is the creature at rest. */
    public List<Moment> pictures() {
        List<Moment> all = new ArrayList<>();
        if (!flies()) {
            add(all, Moment.Act.REST, BREATH);
        }
        add(all, Moment.Act.GOING, ROUND);
        add(all, Moment.Act.STRIKE, BLOW);
        return all;
    }

    private void add(List<Moment> all, Moment.Act act, int many) {
        for (int i = 0; i < many; i++) {
            all.add(new Moment(act, i / (double) many, gait));
        }
    }

    /** The same as the game reads it (core.Motion). */
    public Map<String, String> text() {
        Map<String, String> text = new TreeMap<>();
        int going = flies() ? 0 : BREATH;
        text.put("idle", "0 " + (flies() ? ROUND : BREATH) + " " + number(calm));
        text.put("walk", going + " " + ROUND + " " + number(brisk));
        text.put("attack", going + ROUND + " " + BLOW + " " + BLOWS);
        // The steps carry the body: the game need not make it hop
        text.put("hop", "false");
        if (!flies()) {
            text.put("stride", String.format(Locale.ROOT, "%.3f", gait.stride()));
        }
        return text;
    }

    public Gait gait() {
        return gait;
    }

    private static String number(double d) {
        return String.format(Locale.ROOT, "%.1f", d);
    }
}
