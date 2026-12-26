package com.example.app.game;

/** What stands in the village besides the camp hut: where (tiles from the island's start, the middle of its foot), or nowhere of its own for what its {@link Fence} and the army's camp ({@link ArmyCamp}) are made of; and how large on screen (dots). */
public enum Building {
    HOUSE(4.9, -4.0, 96, 86),
    COTTAGE(-2.6, 6.6, 96, 86),
    FORGE(-4.0, 2.6, 78, 60),
    DUMMY(7.2, -0.3, 45, 63),
    PEN(3.6, 6.0, 132, 66),
    LODGE(8.6, 3.4, 96, 86),
    WELL(-0.4, 3.3, 60, 66),
    GARDEN(8.7, -3.8, 96, 54),
    POST(15, 42),
    RAIL(48, 33),
    RAIL_DOWN(12, 72),
    GATEPOST(24, 72),
    TENT(84, 69),
    BANNER(36, 84);

    final double dx, dy;
    /** It has a place of its own. */
    final boolean stands;
    /** Its picture's size on screen, in dots, blocks of three. */
    public final int wide, high;

    Building(double dx, double dy, int wide, int high) {
        this.dx = dx;
        this.dy = dy;
        stands = true;
        this.wide = wide;
        this.high = high;
    }

    /** A piece of the fence or of the camp. */
    Building(int wide, int high) {
        dx = dy = 0;
        stands = false;
        this.wide = wide;
        this.high = high;
    }
}
