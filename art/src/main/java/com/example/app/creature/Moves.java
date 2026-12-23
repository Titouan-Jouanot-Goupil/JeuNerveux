package com.example.app.creature;

import com.example.app.paint.Plate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The pictures of a creature, in order, and how they follow each other: it breathes, it walks, it strikes, it runs. What flies
 * beats its wings at rest as well, with the same pictures.
 */
public final class Moves {

    private static final int BREATH = 4, ROUND = 8, BLOW = 4;
    /** Pictures of a blow a second: over in a quarter of a second, about as long as the game holds one. */
    private static final int BLOWS = 16;
    /** Rounds of steps a second of a creature of one tile: calm to look at. The bigger, the slower, as with pendulums. */
    private static final double WALKING = 1.5, RUNNING = 2.0, TILE = 48;
    /** Many short legs in turns, or a wave along a body, stay readable a little quicker. */
    private static final double SMALL_STEPS = 1.2;

    private final Gait walk, run;
    /** Pictures a second: of its breath, and of its steps at each of its speeds or of its wings. */
    private final double calm, brisk, hasty;
    /** Whether it strikes without standing still. */
    private final boolean charges;
    private final Frame frame;
    private final IntFunction<Function<Moment, Plate>> drawing;

    private Moves(Gait walk, Gait run, double calm, double brisk, double hasty, boolean charges, IntFunction<Function<Moment, Plate>> drawing) {
        this.walk = walk;
        this.run = run;
        this.calm = calm;
        this.brisk = brisk;
        this.hasty = hasty;
        this.charges = charges;
        this.drawing = drawing;
        frame = Frame.around(pictures(Frame.WHOLE), drawing.apply(Frame.SQUARES));
    }

    /**
     * The movements of a creature.
     *
     * @param stroll the way it covers in a second when nothing hurries it, in its own size on screen
     * @param sprint the same when it hurries
     */
    public static Moves of(Look k, double stroll, double sprint, int px) {
        IntFunction<Function<Moment, Plate>> drawing = squares -> at -> Creatures.plate(k.at(at), squares);
        Gait walk = gait(k, stroll, rounds(WALKING, px));
        if (walk.pace() == Gait.Pace.FLY) {
            double beat = ROUND * beats(k, px);
            return new Moves(walk, null, beat * 0.75, beat, 0, false, drawing);
        }
        Gait run = gait(k, sprint, rounds(RUNNING, px));
        return new Moves(walk, run, breath(px), ROUND * stroll / walk.stride(), ROUND * sprint / run.stride(), false, drawing);
    }

    /** Someone who has one way to go, and strikes on it. */
    static Moves jogging(Gait gait, double speed, int px, IntFunction<Function<Moment, Plate>> drawing) {
        return new Moves(gait, null, breath(px), ROUND * speed / gait.stride(), 0, true, drawing);
    }

    private static double breath(int px) {
        return BREATH / (1.0 + px / 120.0);
    }

    private static double rounds(double ofOneTile, int px) {
        return ofOneTile * Math.max(0.6, Math.min(1.25, Math.sqrt(TILE / px)));
    }

    private static Gait gait(Look k, double speed, double rounds) {
        double small = rounds * SMALL_STEPS;
        return switch (k.body()) {
            case "bird" -> k.has("griffin") ? Gait.paces(0.150, speed, rounds) : k.has("penguin") ? Gait.steps(0.120, speed, small) : Gait.FLIGHT;
            case "wisp", "phoenix" -> Gait.FLIGHT;
            case "insect" -> k.has("wings_bug") ? Gait.FLIGHT : Gait.level(0.100, speed, small);
            case "spider", "scorpion" -> Gait.level(0.100, speed, small);
            case "serpent" -> k.has("multi") ? Gait.level(0.090, speed, rounds) : Gait.waves(k.has("worm") ? 0.50 : 0.60, speed, small);
            case "slime" -> Gait.leaps(0.120, 0.12, speed, rounds);
            case "hopper" -> Gait.leaps(0.110, 0.10, speed, rounds);
            case "biped" -> Gait.steps(Creatures.reach(k), speed, rounds);
            case "drake" -> Gait.steps(0.140, speed, rounds);
            case "dragon" -> Gait.paces(0.140, speed, rounds);
            default -> Beasts.gait(k, speed, rounds);
        };
    }

    /** Rounds a second of what flies: the bigger the wings, the slower. */
    private static double beats(Look k, int px) {
        return switch (k.body()) {
            case "wisp" -> k.any("fire", "dust") ? 1.6 : 1.1;
            // The wings of a bee are a blur: its round is that of its body, up and down
            case "insect" -> k.has("stinger") ? 2.5 : 3.2;
            default -> 3.6 * Math.sqrt(26.0 / px);
        };
    }

    private boolean flies() {
        return walk.pace() == Gait.Pace.FLY;
    }

    /** What each picture shows; the first one is the creature at rest. */
    public List<Moment> pictures() {
        return pictures(frame);
    }

    private List<Moment> pictures(Frame frame) {
        List<Moment> all = new ArrayList<>();
        for (int i = 0; i < BREATH && !flies(); i++) {
            all.add(new Moment(Moment.Act.REST, i / (double) BREATH, walk, -1, frame));
        }
        round(all, walk, -1, frame);
        for (int i = 0; i < BLOW; i++) {
            all.add(new Moment(Moment.Act.STRIKE, i / (double) BLOW, walk, i / (double) BLOW, frame));
        }
        if (run != null) {
            round(all, run, -1, frame);
        }
        for (int i = 0; i < BLOW && charges; i++) {
            round(all, walk, i / (double) BLOW, frame);
        }
        return all;
    }

    private static void round(List<Moment> all, Gait gait, double hit, Frame frame) {
        for (int i = 0; i < ROUND; i++) {
            all.add(new Moment(Moment.Act.GOING, i / (double) ROUND, gait, hit, frame));
        }
    }

    /** The creature standing still, for a picture that never moves. */
    public Moment still() {
        return new Moment(Moment.Act.REST, 0, Gait.FLIGHT, -1, frame);
    }

    /** The same as the game reads it (core.Motion). */
    public Map<String, String> text() {
        Map<String, String> text = new TreeMap<>();
        int going = flies() ? 0 : BREATH, after = going + ROUND + BLOW;
        text.put("idle", "0 " + (flies() ? ROUND : BREATH) + " " + number(calm));
        text.put("walk", going + " " + ROUND + " " + number(brisk));
        text.put("attack", going + ROUND + " " + BLOW + " " + BLOWS);
        // The steps carry the body: the game need not make it hop
        text.put("hop", "false");
        if (!flies()) {
            text.put("stride", stride(walk));
        }
        if (run != null) {
            text.put("run", after + " " + ROUND + " " + number(hasty));
            text.put("stride.run", stride(run));
        }
        if (charges) {
            text.put("charge", "" + after);
        }
        return text;
    }

    /**
     * The landmarks on its feet as the creature designer writes them: for the walk and the run, picture by picture between bars, the
     * number of each foot on the ground with how far across and down its landmark is.
     */
    public Map<String, String> landmarks() {
        Map<String, String> text = new TreeMap<>();
        for (Gait gait : gaits()) {
            String marks = String.join(" | ", IntStream.range(0, ROUND).mapToObj(i -> landmarks(gait, i / (double) ROUND)).toList());
            if (marks.matches(".*\\d.*")) {
                text.put(gait == walk ? "marks.walk" : "marks.run", marks);
            }
        }
        return text;
    }

    private String landmarks(Gait gait, double turn) {
        List<Plate.Sole> soles = drawing.apply(Footing.SQUARES).apply(new Moment(Moment.Act.GOING, turn, gait, -1, frame)).soles();
        return IntStream.range(0, soles.size()).filter(i -> gait.down(soles.get(i).leg(), turn))
                .mapToObj(i -> String.format(Locale.ROOT, "%d %.4f %.4f", i + 1, soles.get(i).x(), soles.get(i).y())).collect(Collectors.joining(", "));
    }

    private String stride(Gait gait) {
        return String.format(Locale.ROOT, "%.3f", gait.stride() * frame.scale());
    }

    /** How it walks, then how it runs if it does. */
    public List<Gait> gaits() {
        return run == null ? List.of(walk) : List.of(walk, run);
    }

    /** Whether its feet stay where they are put: how it walks, then how it runs if it does. */
    public List<Footing> footings() {
        return gaits().stream().map(g -> Footing.of(g, frame, drawing.apply(Footing.SQUARES))).toList();
    }

    /** Rounds of steps a second, at the speed each of its {@link #gaits} is made for. */
    public double rounds(int gait) {
        return (gait == 0 ? brisk : hasty) / ROUND;
    }

    /** How much smaller than its square it is drawn, so that no edge cuts it. */
    public double scale() {
        return frame.scale();
    }

    private static String number(double d) {
        return String.format(Locale.ROOT, "%.1f", d);
    }
}
