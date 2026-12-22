package com.example.app.core;

import com.example.app.ITrackable;
import com.example.app.game.World;
import com.example.app.tile.TileManager;

/**
 * What the rules need from the program that runs them: the map, the tile and view sizes, the player's controls and the
 * display's hooks. The running game ({@link com.example.app.screen.App}) makes one.
 */
public final class Host {
    /** Size of a tile on screen, and of the view the camera shows (pixels). */
    public final int tileSize, screenWidth, screenHeight;
    /** The player's controls. */
    public final Input input;
    /** The display's hooks. */
    public final Display display;
    /** The map (made right after the host, since it needs it). */
    public TileManager tileM;
    /** What the view follows (a run's camera). */
    public ITrackable tracked;

    /** What the rules tell the display. */
    public interface Display {
        /** A run is over (its end delay passed): show its summary. */
        void runEnded(World w);
    }

    public Host(int tileSize, int screenWidth, int screenHeight, Input input, Display display) {
        this.tileSize = tileSize;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.input = input;
        this.display = display;
    }
}
