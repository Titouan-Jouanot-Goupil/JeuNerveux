package com.example.app.tile;

/** Some tiles of a piece of the map, which people built something on: the posts of a fence, the gravel of their roads. */
public final class Plot {

    private final int col, row, wide;
    private final boolean[] built;

    /** From that corner of the map, that wide, row after row. */
    public Plot(int col, int row, int wide, boolean[] built) {
        this.col = col;
        this.row = row;
        this.wide = wide;
        this.built = built;
    }

    public boolean has(int c, int r) {
        int x = c - col, y = r - row;
        return x >= 0 && y >= 0 && x < wide && y < built.length / wide && built[x + y * wide];
    }
}
