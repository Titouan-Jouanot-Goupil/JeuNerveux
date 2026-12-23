package com.example.app.creature;

import com.example.app.paint.Plate;

import java.awt.image.BufferedImage;
import java.util.function.BiConsumer;

/**
 * Every creature drawn by code, from its body plan, its colours and its look words. A picture is a square of so many squares a
 * side, 32 a tile as in the creature designer; the creature faces right and its feet are near the bottom. It is drawn anew at each
 * size, never stretched, so a boss has more detail than a mouse, not bigger squares.
 */
public final class Creatures {

    private Creatures() {
    }

    public static BufferedImage draw(Look k, int squares) {
        return plate(k, squares).image();
    }

    /** The creature painted, with the places of its feet. */
    static Plate plate(Look k, int squares) {
        Plate p = new Plate(squares, Bend.of(k, squares));
        switch (k.body()) {
            case "bird" -> Birds.draw(p, k);
            case "insect" -> Bugs.draw(p, k);
            case "spider" -> Crawlers.spider(p, k);
            case "scorpion" -> Crawlers.scorpion(p, k);
            case "serpent" -> Serpents.draw(p, k);
            case "slime" -> Slimes.slime(p, k);
            case "hopper" -> Slimes.frog(p, k);
            case "biped" -> Walker.of(k).drawing.accept(p, k);
            case "drake" -> Dragons.drake(p, k);
            case "dragon" -> Dragons.dragon(p, k);
            case "phoenix" -> Fabled.phoenix(p, k);
            case "wisp" -> Spirits.draw(p, k);
            default -> Beasts.draw(p, k);
        }
        return p;
    }

    /** The phoenix in flight, one of the pictures of a wing beat of so many; the one after the last is its glide. */
    public static BufferedImage phoenixFlying(Look k, int squares, int frame, int frames) {
        Plate p = new Plate(squares, null);
        Fabled.phoenixFlying(p, k, Beat.at(frame, frames));
        return p.image();
    }

    /** On two legs, how far a foot swings and who draws it, by family. */
    private enum Walker {
        GOLEM(0.150, Brutes::golem), MUSHROOM(0.105, Sprouts::mushroom), CACTUS(0.095, Sprouts::cactus), BRUTE(0.165, Brutes::brute), FOLK(0.150, Folk::draw);

        final double reach;
        final BiConsumer<Plate, Look> drawing;

        Walker(double reach, BiConsumer<Plate, Look> drawing) {
            this.reach = reach;
            this.drawing = drawing;
        }

        /** Which family its look words describe. */
        static Walker of(Look k) {
            if (k.has("golem")) {
                return GOLEM;
            }
            if (k.has("mushroom_cap")) {
                return MUSHROOM;
            }
            if (k.has("spikes")) {
                return CACTUS;
            }
            return k.has("fur") || k.has("club") && !k.any("ears_pointy", "horns") ? BRUTE : FOLK;
        }
    }

    static double reach(Look k) {
        return Walker.of(k).reach;
    }
}
