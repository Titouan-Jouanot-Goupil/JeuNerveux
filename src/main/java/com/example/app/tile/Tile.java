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
