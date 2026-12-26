package com.example.app.scenery;

import java.awt.image.BufferedImage;

/**
 * The grounds drawn by code, 32 squares a tile like the creatures. A tile is calm and comes in a few looks, mixed by place; what one
 * notices on it, tufts, cracks, stones, is in larger patches laid off the tiles' grid ({@link com.example.app.tile.Strewn}). All of it is
 * quieter than what walks there. The liquids move, and come back to where they began.
 */
public enum Ground {

    GRASS(0x23892F, 55, Grounds::meadow, Grounds::tufts), FOREST_GRASS(0x216A2C, 60, Grounds::meadow, Grounds::undergrowth),
    EARTH(0x6A2E20, 45, Grounds::soil, Grounds::clods), SAND(0xD2BC58, 40, Grounds::soil, Grounds::shells), ROAD(0xC08646, 50, Grounds::soil, Grounds::gravel),
    DEN_FLOOR(0x40302A, 45, Grounds::soil, Grounds::den), ASH(0x56535C, 45, Grounds::ash, Grounds::cinders),
    ROCK_FLOOR(0x7C766B, 28, Grounds::soil, Grounds::cracked), RED_ROCK(0xB8663E, 32, Grounds::layers, Grounds::cracked),
    SCORCHED(0x3C2722, 40, Grounds::soil, Grounds::embers), SWAMP_MUD(0x515C2E, 60, Grounds::meadow, Grounds::wet),
    DUNE_SAND(0xE0C07C, 55, Grounds::powder, Grounds::ripples), SNOW(0xE8F0F6, 50, Grounds::powder, Grounds::drifts),
    ICE_FLOOR(0xA6D4E6, 26, Grounds::ice, Grounds::fissures), MOSS(0x412F56, 55, Grounds::moss, Grounds::cushions),
    WATER(0x3F6CC4, 0, Grounds::water, null), BOG(0x3E4E2C, 40, Grounds::bog, Grounds::lilies), LAVA(0xE25A1C, 30, Grounds::lava, Grounds::crust),
    GRAVEL(0x958D80, 35, Grounds::stones, Grounds::cobbles);

    interface Still {
        void draw(Soil s);
    }

    interface Moving {
        /** @param turn from 0 to 1: how far it is in its round */
        void draw(Soil s, double turn);
    }

    /** How many different tiles, and patches, there are of each; how many squares a side of a patch is. */
    public static final int LOOKS = 4, PATCHES = 6, PATCH = 2 * Soil.TILE;
    private static final int MOVES = 8;

    /** On how many tiles out of 100 a patch lies. */
    public final int share;
    private final int colour;
    private final Moving tile;
    private final Still patch;

    Ground(int colour, int share, Still tile, Still patch) {
        this(colour, share, (s, turn) -> tile.draw(s), patch);
    }

    Ground(int colour, int share, Moving tile, Still patch) {
        this.colour = colour;
        this.share = share;
        this.tile = tile;
        this.patch = patch;
    }

    /** The ground of a tile by its name, or null. */
    public static Ground of(String tile) {
        for (Ground g : values()) {
            if (g.name().equalsIgnoreCase(tile)) {
                return g;
            }
        }
        return null;
    }

    /** How many pictures a round of it takes: one when it stands still. */
    public int pictures() {
        return this == WATER || this == BOG || this == LAVA ? MOVES : 1;
    }

    /** How many of them a second: lava and mud are slow. */
    public double speed() {
        return pictures() == 1 ? 1 : this == WATER ? 6 : 3;
    }

    public BufferedImage tile(int look, int number) {
        Soil s = Soil.tile(ordinal(), look, colour);
        tile.draw(s, number / (double) pictures());
        return s.image();
    }

    public BufferedImage patch(int look) {
        Soil s = Soil.patch(PATCH, ordinal(), look, colour);
        patch.draw(s);
        return s.image();
    }
}
