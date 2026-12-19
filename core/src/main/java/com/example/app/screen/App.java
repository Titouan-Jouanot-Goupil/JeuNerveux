package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Host;
import com.example.app.core.Keys;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.debug.AutoPilot;
import com.example.app.game.FreeRoamMode;
import com.example.app.game.GameMode;
import com.example.app.game.World;
import com.example.app.handler.Keyboard;
import com.example.app.handler.Mouse;
import com.example.app.tile.TileManager;
import com.example.app.tile.TileMap;
import com.example.app.utils.ILinkedList;

import java.io.File;

/**
 * The game as a platform runs it (5.2.3, phone port step 2): the screens (title, saves, camp, a run, its end), the step of
 * 1/60 s and the picture, as the Swing game's GameCanvas did them. A platform (the desktop's GameCanvas, libGDX's GdxGame)
 * makes one, feeds its keyboard and mouse, calls {@link #update()} once per fixed step and {@link #draw(Gfx)} once per
 * frame, and gives what only it can do: music, fullscreen, quitting, saving a picture, its frame times, the map editor.
 * The screens and the autopilot hold it under the name {@code gc}, the name of the desktop's window they held before.
 */
public abstract class App implements Host.Display {

    // SCREEN SETTINGS
    private final int originalTileSize = 16;
    private final int scale = 3;

    public final int tileSize = originalTileSize * scale;
    public final int maxScreenCol = 16;
    public final int maxScreenRow = 12;
    public final int screenWidth = tileSize * maxScreenCol;
    public final int screenHeight = tileSize * maxScreenRow;

    // TIMING (fixed step: every update simulates exactly 1/60 s)
    public static final int FPS = 60;
    public static final double STEP = 1.0 / FPS;
    /** Fixed steps per drawn frame: 1, or -Djn.speed=N in development (fast tests, 4.11.0). */
    public static final int SPEED = Boolean.getBoolean("jn.dev") ? Math.max(1, Math.min(16, Integer.getInteger("jn.speed", 1))) : 1;
    /**
     * Frame cap, frames a second: 60, or -Djn.fps=N in development; 0 = no cap, to measure how many frames the game
     * can draw (4.20.58, the user's #15 "try to reach the more frames possible"). Each frame still does SPEED fixed
     * steps of 1/60 s, so with no cap the game time runs faster than the clock: the same simulation, only sooner.
     */
    public static final int FRAME_CAP = Boolean.getBoolean("jn.dev") ? Math.max(0, Integer.getInteger("jn.fps", FPS)) : FPS;

    // CONTROLS (the platform feeds them)
    public final Keyboard keyH;
    public final Mouse mouseH;

    // RULES' HOST (what the rules see of the platform) AND THE MAP
    public final Host host;
    public final TileManager tileM;
    /** Map editor tools on the title screen (desktop: -Djn.editor=true). */
    public final boolean editorMode;

    // SCREENS
    private Screen screen;
    private Screen nextScreen;
    private boolean showDebug;
    private boolean musicOn = true;

    // DEBUG
    private AutoPilot autoPilot;

    protected App(Keyboard keyH, Mouse mouseH, boolean editorMode) {
        this.keyH = keyH;
        this.mouseH = mouseH;
        this.editorMode = editorMode;
        // The pointer the shared HUD and menus read (5.2.1): the mouse, its clicks taken as the menus take them
        keyH.pointer = mouseH;
        host = new Host(tileSize, screenWidth, screenHeight, editorMode, keyH, this);
        tileM = new TileManager(host);
        host.tileM = tileM;
    }

    /** The title screen and the autopilot (-Djn.autopilot): the platform calls it once its own parts are made. */
    protected void begin() {
        screen = new TitleScreen(this);
        autoPilot = AutoPilot.fromProperties(this);
    }

    public AutoPilot getAutoPilot() {
        return autoPilot;
    }

    /** Debug panel: start (or with null stop) an autopilot during the session. */
    public void setAutoPilot(AutoPilot ap) {
        if (autoPilot != null && ap != autoPilot) {
            autoPilot.stop();
        }
        autoPilot = ap;
    }

    @Override
    public void runEnded(World w) {
        setScreen(new RunEndScreen(this, w));
    }

    @Override
    public void mapLoaded(String mapName, ILinkedList<Integer> spawnableTiles, TileMap tileMap) {
        // The map editor's panels follow the map: desktop only
    }

    // ------------------------------------------------------------------ SCREENS

    /** Screens are switched between two frames, never in the middle of one. */
    public void setScreen(Screen next) {
        nextScreen = next;
    }

    public Screen getScreen() {
        return screen;
    }

    public void showTitle() {
        hideEditors();
        setScreen(new TitleScreen(this));
    }

    /** Start an adventure: builds the world first when the picture is new (loading screen). */
    public void startAdventure() {
        hideEditors();
        try {
            if (com.example.app.world.WorldStore.cachedWorld() != null) {
                setScreen(new PlayScreen(this, new com.example.app.game.AdventureMode()));
                return;
            }
        } catch (java.io.IOException e) {
            e.printStackTrace();
        }
        setScreen(new WorldBuildScreen(this));
    }

    public void startRun(GameMode mode) {
        hideEditors();
        setScreen(new PlayScreen(this, mode));
    }

    /** Called by the editor once a map is loaded or created. */
    public void startEditorRoam() {
        // FreeRoamMode keeps the map the editor just loaded
        setScreen(new PlayScreen(this, new FreeRoamMode()));
    }

    // ------------------------------------------------------------------ THE STEP AND THE PICTURE

    /** One fixed step of 1/60 s, after the platform latched its keyboard and mouse. */
    public void update() {
        if (nextScreen != null) {
            Screen old = screen;
            screen = nextScreen;
            nextScreen = null;
            World gone = old != null ? old.world() : null;
            if (gone != null && gone != screen.world()) {
                worldLeft(gone);
            }
            screen.onEnter();
        }
        // The UI editor's saves show while the game runs (5.3.1): ui.properties read again within a second, debug mode only
        if (com.example.app.debug.DevMode.available()) {
            com.example.app.core.UiFile.poll(1.0 / 60);
        }
        if (keyH.isPressed(Keys.VK_F3) && !keyH.capturing) {
            showDebug = !showDebug;
        }
        if (keyH.isPressed(Action.FULLSCREEN) && !keyH.capturing) {
            toggleFullscreen();
        }
        // Not while a key or a text is being typed (debug panel, controls), like F11 (4.20.5, #26)
        if (keyH.isPressed(Action.MUSIC) && !keyH.capturing) {
            musicOn = !musicOn;
            music(musicOn);
        }
        if (autoPilot != null) {
            autoPilot.update(STEP);
        }
        screen.update(STEP);
        afterUpdate();
    }

    /** The screen's picture (the platform cleared the view to black). */
    public void draw(Gfx g) {
        screen.draw(g);
    }

    /** The frame rate line (F3), over everything. */
    public void drawFps(Gfx g) {
        if (showDebug) {
            Ui.text(g, "FPS: " + getFps(), screenWidth - 90, screenHeight - 12, TextStyle.SMALL_BOLD, Ui.WHITE);
        }
    }

    /** Window closed during a run: an adventure is saved to continue later, other modes keep their rewards. */
    public void onWindowClosing() {
        Screen s = screen;
        if (s instanceof PlayScreen ps) {
            if (ps.world.mode.canSaveRun() && !ps.world.ending) {
                ps.world.mode.saveRun();
            } else {
                ps.world.commitRun();
            }
        }
    }

    public boolean isDebug() {
        return showDebug;
    }

    // ------------------------------------------------------------------ THE PLATFORM'S PART

    /** Frames drawn in the last second. */
    public abstract int getFps();

    /** Longest frame (update + picture) of the last second, in milliseconds. */
    public abstract double getWorstFrameMs();

    /** The music on or off (the Music key). */
    protected abstract void music(boolean on);

    /** Fullscreen on or off (the Fullscreen key); nothing where the platform has no window to switch. */
    protected abstract void toggleFullscreen();

    /** Ends the game now, with no save of the run (the title's Quit button, the autopilot's end). */
    public abstract void quit();

    /** Close the window like the player would (the autopilot's -Djn.autopilot.close). */
    public abstract void closeWindow();

    /** Writes the picture of the frame just drawn (the autopilot's captures) as a PNG file. */
    public abstract void savePicture(File file) throws java.io.IOException;

    /** A world no screen shows any more: its pictures can go (libGDX: the minimap's textures). */
    protected void worldLeft(World w) {
    }

    /** A line about the platform's drawing (libGDX: textures and draw calls), printed by the autopilot at its end. */
    public String drawStats() {
        return "";
    }

    /** After the screen's step: the map editor's tools (desktop). */
    protected void afterUpdate() {
    }

    /** The map editor's tools are hidden when a screen opens (desktop). */
    protected void hideEditors() {
    }

    public void openMapDrawer() {
    }

    public void openMapLoader() {
    }

    public void openMapCreator() {
    }
}
