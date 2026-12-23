package com.example.app.creature;

import java.awt.image.BufferedImage;

/**
 * Every creature drawn by code, from its body plan, its colours and its look words. A picture is a square of so many squares a
 * side, 32 a tile as in the creature designer; the creature faces right and its feet are near the bottom. It is drawn anew at each
 * size, never stretched, so a boss has more detail than a mouse, not bigger squares.
 */
public final class Creatures {

    private Creatures() {
    }

    public static BufferedImage draw(Look k, int squares) {
        Plate p = new Plate(squares);
        switch (k.body()) {
            case "bird" -> Birds.draw(p, k);
            case "insect" -> Bugs.draw(p, k);
            case "spider" -> Crawlers.spider(p, k);
            case "scorpion" -> Crawlers.scorpion(p, k);
            case "serpent" -> Serpents.draw(p, k);
            case "slime" -> Slimes.slime(p, k);
            case "hopper" -> Slimes.frog(p, k);
            case "biped" -> walker(p, k);
            case "drake" -> Dragons.drake(p, k);
            case "dragon" -> Dragons.dragon(p, k);
            case "phoenix" -> Fabled.phoenix(p, k);
            case "wisp" -> Spirits.draw(p, k);
            default -> Beasts.draw(p, k);
        }
        return p.image();
    }

    /** The phoenix in flight, one of the pictures of a wing beat of so many; the one after the last is its glide. */
    public static BufferedImage phoenixFlying(Look k, int squares, int frame, int frames) {
        Plate p = new Plate(squares);
        Fabled.phoenixFlying(p, k, Beat.at(frame, frames));
        return p.image();
    }

    /** On two legs: which family its look words describe. */
    private static void walker(Plate p, Look k) {
        if (k.has("golem")) {
            Brutes.golem(p, k);
        } else if (k.has("mushroom_cap")) {
            Sprouts.mushroom(p, k);
        } else if (k.has("spikes")) {
            Sprouts.cactus(p, k);
        } else if (k.has("fur") || k.has("club") && !k.any("ears_pointy", "horns")) {
            Brutes.brute(p, k);
        } else {
            Folk.draw(p, k);
        }
    }
}
