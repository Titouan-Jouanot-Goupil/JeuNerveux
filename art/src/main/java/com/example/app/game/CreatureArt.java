package com.example.app.game;

import com.example.app.creature.Creatures;
import com.example.app.creature.Look;

import java.awt.image.BufferedImage;

/** The species of creatures.csv drawn by code: their body plan, colours and look words given to {@link Creatures}. */
public final class CreatureArt {

    /** How strongly a species' tint colours the four others. */
    private static final double TINT = 0.45;

    private CreatureArt() {
    }

    /** A species facing right on squares x squares, at rest (frame 0) or in mid-step (1). */
    public static BufferedImage draw(AnimalType t, int squares, int frame) {
        Look look = new Look(t.body, t.main, t.light, t.dark, t.accent, t.features, frame, t.id.hashCode());
        return Creatures.draw(t.tint == null ? look : look.tinted(t.tint.argb & 0xFFFFFF, TINT), squares);
    }
}
