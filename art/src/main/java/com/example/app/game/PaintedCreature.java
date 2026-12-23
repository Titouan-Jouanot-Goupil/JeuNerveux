package com.example.app.game;

import com.example.app.core.Motion;
import com.example.app.tile.Painting;

import java.awt.image.BufferedImage;
import java.util.Map;

/**
 * A creature painted by hand ({@code entities/painted/<id>}, a {@link Painting}); its text says how its pictures follow each
 * other ({@link Motion}). Its squares are finer than the makers', so each picture is brought to the creature's size on screen dot
 * by dot, not in blocks of three.
 */
public final class PaintedCreature {

    private final Painting painting;
    public final int pictures;

    private PaintedCreature(Painting painting) {
        pictures = new Motion(painting.text()).pictures;
        this.painting = painting.holding(pictures);
    }

    /** The painting of a species, or null: the makers draw it. */
    public static PaintedCreature of(String id) {
        Painting p = Painting.of("entities/painted", id);
        return p == null ? null : new PaintedCreature(p);
    }

    /** The file's lines, sorted, as the atlas carries them to the game. */
    public Map<String, String> text() {
        return painting.text();
    }

    /** One of its pictures, size x size, facing right. */
    public BufferedImage picture(int index, int size) {
        return Painting.sized(painting.picture(index), size);
    }
}
