package com.example.app.tile;

/** What people built on open ground, tile by tile: who walks goes round it; one sees, shoots and flies over it. */
public final class Barrier {

    private final int col, row, wide;
    private final boolean[] stands;

    /** From that corner of the map, that wide, row after row. */
    public Barrier(int col, int row, int wide, boolean[] stands) {
        this.col = col;
        this.row = row;
        this.wide = wide;
        this.stands = stands;
    }

    public boolean stands(int c, int r) {
        int x = c - col, y = r - row;
        return x >= 0 && y >= 0 && x < wide && y < stands.length / wide && stands[x + y * wide];
    }
}
