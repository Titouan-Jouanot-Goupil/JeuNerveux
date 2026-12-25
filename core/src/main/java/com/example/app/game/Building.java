package com.example.app.game;

/** What stands in the village besides the camp hut: where (tiles from the island's start, the middle of its foot) and how large on screen (dots). */
public enum Building {
    HOUSE(4.9, -4.0, 96, 86),
    COTTAGE(-2.6, 6.6, 96, 86),
    FORGE(-4.0, 2.6, 78, 60),
    DUMMY(7.2, -0.3, 45, 63),
    PEN(3.6, 6.0, 132, 66);

    final double dx, dy;
    /** Its picture's size on screen, in dots, blocks of three. */
    public final int wide, high;

    Building(double dx, double dy, int wide, int high) {
        this.dx = dx;
        this.dy = dy;
        this.wide = wide;
        this.high = high;
    }
}
