package com.example.app.core;

import com.example.app.ITrackable;
import com.example.app.game.World;
import com.example.app.tile.TileMap;
import com.example.app.tile.TileManager;
import com.example.app.utils.ILinkedList;

/**
 * What the rules need from the program that runs them (5.0.x, phone port step 1c: the rules held the desktop's window,
 * GameCanvas, before): the map, the tile and view sizes, the player's controls and the display's hooks. The desktop's
 * GameCanvas makes one; a phone build makes its own.
 */
public final class Host {
    /** Size of a tile on screen, and of the view the camera shows (pixels). */
    public final int tileSize, screenWidth, screenHeight;
    /** The map editor tools are on (-Djn.editor=true). */
    public final boolean editorMode;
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

        /** A classic map was loaded (the map editor's panels follow it). */
        void mapLoaded(String mapName, ILinkedList<Integer> spawnableTiles, TileMap tileMap);
    }

    public Host(int tileSize, int screenWidth, int screenHeight, boolean editorMode, Input input, Display display) {
        this.tileSize = tileSize;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.editorMode = editorMode;
        this.input = input;
        this.display = display;
    }
}
