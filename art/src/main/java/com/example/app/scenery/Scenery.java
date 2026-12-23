package com.example.app.scenery;

import com.example.app.paint.Plate;

import java.awt.image.BufferedImage;

/**
 * Trees and rocks drawn by code, each in several looks, 32 squares a tile like the creatures. A picture is a square of a tile and a
 * half ({@link com.example.app.tile.Groves} says where the tile is in it): what stands there is a little larger than its tile, so that
 * neighbours cover each other and grow into one forest, one ridge.
 */
public enum Scenery {

    TREE(0, 0x123A1C, Trees::leafy), PINE(0, 0x0C3020, Trees::pine), SNOW_PINE(0, 0x40607C, Trees::snowPine), DEAD_TREE(0, 0x241E16, Trees::dead),
    CACTUS(1, 0x7A5A2C, Growths::cactus), MUSHROOM(2, 0x1E1230, Growths::mushroom),
    BOULDER(3, 0x2A2C30, Rocks::boulder), MESA(3, 0x4E2414, Rocks::sandstone), WALL(3, 0x2C3038, Rocks::crag), ICE_ROCK(3, 0x3E6A8C, Rocks::ice),
    OBSIDIAN(3, 0x0E0A14, Rocks::glass), BASALT(3, 0x141418, Rocks::basalt), CRYSTAL(3, 0x2A1A50, Rocks::crystal);

    private interface Drawing {
        void draw(Plate p, Dice dice, boolean amid);
    }

    /** Squares a side of a picture; how many different ones there are of each part. */
    public static final int SQUARES = 48, LOOKS = 6;
    /** How dark the ground is under one alone; where many stand together it adds up. */
    private static final double SHADE = 0.42;

    /** What grows together. */
    public final int family;
    private final int shade;
    private final Drawing drawing;

    Scenery(int family, int shade, Drawing drawing) {
        this.family = family;
        this.shade = shade;
        this.drawing = drawing;
    }

    /** The scenery of a tile by its name, or null. */
    public static Scenery of(String tile) {
        for (Scenery s : values()) {
            if (s.name().equalsIgnoreCase(tile)) {
                return s;
            }
        }
        return null;
    }

    /** One alone, `squares` a side, for a list or a map of small squares. */
    public BufferedImage icon(int squares) {
        return picture(squares, 0, false);
    }

    /** One that stands alone or at the edge of many, or a piece of what is amid them, which melts into the others. */
    public BufferedImage picture(int look, boolean amid) {
        return picture(SQUARES, look, amid);
    }

    private BufferedImage picture(int squares, int look, boolean amid) {
        Plate p = new Plate(squares, null);
        drawing.draw(p, new Dice(ordinal() * 2 + (amid ? 1 : 0), look), amid);
        if (amid) {
            p.melt(shade);
        }
        return p.image();
    }

    /** The soft shade under it, away from the light, `size` dots a side. */
    public BufferedImage shade(int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double far = Math.hypot(((x + 0.5) / size - 0.52) / 0.48, ((y + 0.5) / size - 0.68) / 0.32);
                double strong = far >= 1 ? 0 : SHADE * Math.min(1, (1 - far) * 2.2);
                out.setRGB(x, y, (int) Math.round(strong * 255) << 24 | shade);
            }
        }
        return out;
    }
}
