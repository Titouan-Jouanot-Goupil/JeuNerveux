package com.example.app.tile;

public class Tile {

    public final static int TRANSPARENT = 0;
    public final static int GREEN = 1;
    public final static int DARK_GREEN = 2;
    public final static int GRAY = 3;
    public final static int BROWN = 4;
    public final static int YELLOW = 5;
    public final static int ORANGE = 6;
    public final static int BLUE = 7;
    public final static int FOREST = 8;
    public final static int ROCK = 9;
    public final static int DEN = 10;
    public final static int GATE = 11;

    /**
     * The colour (0xRRGGBB) of a tile colour code: the map editor's colours and the overview of a classic map (5.2.4, moved
     * from TileRenderer so the libGDX build draws the same overview).
     */
    public static int overviewRgb(int colorNum) {
        return switch (colorNum) {
            case TRANSPARENT -> 0x000000;
            case GREEN -> 0x00FF00;
            case DARK_GREEN -> 0x0D4E00;     // 13, 78, 0
            case GRAY -> 0x808080;
            case BROWN -> 0x68261B;     // 104, 38, 27
            case YELLOW -> 0xFFFF00;
            case ORANGE -> 0xFFC800;
            case BLUE -> 0x0000FF;
            case FOREST -> 0x1E6B2A;     // 30, 107, 42
            case ROCK -> 0x7A7468;     // 122, 116, 104
            case DEN -> 0x3E2A22;     // 62, 42, 34
            case GATE -> 0xC87828;     // 200, 120, 40
            default -> throw new IllegalStateException("Unexpected value: " + colorNum);
        };
    }

    // CLASS VARIABLES
    private final int colorNum;
    private final boolean collision;

    // Match with the numbers in the map
    private int ID;

    public Tile(int colorNum){
        this.colorNum = colorNum;
        collision = false;
    }

    public Tile(int colorNum, boolean collision){
        this.colorNum = colorNum;
        this.collision = collision;
    }

    public int getColorNum() {
        return colorNum;
    }

    public boolean isCollision() {
        return collision;
    }

    public int getID() {
        return ID;
    }

    public void setID(int ID) {
        this.ID = ID;
    }
}
