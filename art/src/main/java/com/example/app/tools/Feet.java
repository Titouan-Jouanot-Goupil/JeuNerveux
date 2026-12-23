package com.example.app.tools;

import com.example.app.creature.Footing;
import com.example.app.creature.Gait;
import com.example.app.creature.Moves;
import com.example.app.game.AnimalType;
import com.example.app.game.CreatureArt;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * How the creatures step: {@code Feet [ids]} lists, for each species drawn by code (all of them without ids), its walk and its
 * run: rounds of steps a second, how far a round takes it, how much of it a foot is down, and how far the landmark on a foot
 * strays from its spot on the ground. The bake of the sprites holds every one of them to the same limits ({@link #wrong}).
 */
public final class Feet {

    /** Rounds of steps a second beyond which the eye no longer follows the legs; the way a foot may slide, in shares of the size. */
    private static final double QUICKEST = 3.1, SLIDE = 0.025;

    private Feet() {
    }

    public static void main(String[] ids) {
        System.setProperty("java.awt.headless", "true");
        List<String> only = List.of(ids);
        System.out.printf("%-22s %-5s %-6s %8s %7s %6s %6s %6s%n", "species", "", "", "rounds/s", "stride", "down", "slip", "drawn");
        Arrays.stream(AnimalType.values()).filter(t -> only.isEmpty() || only.contains(t.id)).parallel().map(t -> lines(t.id, CreatureArt.moves(t))).forEachOrdered(System.out::print);
        if (only.isEmpty()) {
            System.out.print(lines("shaman", CreatureArt.shamanMoves(AtlasBake.shamanPx())));
        }
    }

    private static String lines(String id, Moves moves) {
        StringBuilder out = new StringBuilder();
        List<Footing> feet = moves.footings();
        for (int i = 0; i < feet.size(); i++) {
            Gait g = moves.gaits().get(i);
            out.append(String.format(Locale.ROOT, "%-22s %-5s %-6s %8.2f %7.2f %5.0f%% %6.3f %5.0f%%%n", id, i == 0 ? "walk" : "run", g.pace(), moves.rounds(i),
                    g.stride() * moves.scale(), 100 * g.duty(), feet.get(i).slip(), 100 * moves.scale()));
        }
        return out.toString();
    }

    /** What is wrong with how a creature steps: legs too quick, or a foot that does not stay where it was put; null: nothing. */
    static String wrong(Moves moves) {
        List<Footing> feet = moves.footings();
        for (int i = 0; i < feet.size() && moves.gaits().get(i).pace() != Gait.Pace.FLY; i++) {
            String way = i == 0 ? "walk" : "run";
            if (moves.rounds(i) > QUICKEST) {
                return String.format(Locale.ROOT, "its %s takes %.1f rounds of steps a second, at most %.1f", way, moves.rounds(i), QUICKEST);
            }
            if (feet.get(i).slip() > SLIDE) {
                return String.format(Locale.ROOT, "a foot slides by %.3f of its size as it %ss; its landmarks ask for a stride of %.3f", feet.get(i).slip(), way, feet.get(i).stride());
            }
        }
        return null;
    }
}
