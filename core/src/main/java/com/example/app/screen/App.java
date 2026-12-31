package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Host;
import com.example.app.core.Keys;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.debug.AutoPilot;
import com.example.app.debug.LiveFiles;
import com.example.app.game.AdventureMode;
import com.example.app.game.GameMode;
import com.example.app.game.Language;
import com.example.app.game.Minimap;
import com.example.app.game.World;
import com.example.app.handler.Keyboard;
import com.example.app.handler.Mouse;
import com.example.app.music.Soundtrack;
import com.example.app.music.Track;
import com.example.app.tile.TileManager;
import com.example.app.world.WorldStore;

import java.io.File;
import java.io.IOException;
import java.util.Objects;

/**
 * The game as a platform runs it: the screens (title, saves, camp, a run, its end), the step of 1/60 s and the picture. A
 * platform (gdx.GdxGame) makes one, feeds its keyboard and mouse, calls {@link #update()} once per fixed step and {@link
 * #draw(Gfx)} once per frame, and gives what only it can do: music, fullscreen, quitting, saving a picture, its frame times.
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
    /**
     * The debug speed limit, steps per drawn frame. Every speed gives the run of x1, bit for bit (whole steps of 1/60 s;
     * checked up to 4096), and above 64 the game runs no faster (about 53 to 63 times the clock with no frame cap on the 90 s
     * bench, 81 on a zone 1-2 save): the window only answers less often. Also the debug panel's fastest game speed.
     */
    public static final int SPEED_MAX = 64;
    /** Fixed steps per drawn frame: 1, or -Djn.speed=N in development (fast tests), at most {@link #SPEED_MAX}. */
    public static final int SPEED = Boolean.getBoolean("jn.dev") ? Math.max(1, Math.min(SPEED_MAX, Integer.getInteger("jn.speed", 1))) : 1;
    /**
     * Frame cap, frames a second: 60, or -Djn.fps=N in development; 0 = no cap, to measure how many frames the game can draw.
     * Each frame still does SPEED fixed steps of 1/60 s, so with no cap the game time runs faster than the clock: the same
     * simulation, only sooner.
     */
    public static final int FRAME_CAP = Boolean.getBoolean("jn.dev") ? Math.max(0, Integer.getInteger("jn.fps", FPS)) : FPS;

    // CONTROLS (the platform feeds them)
    public final Keyboard keyH;
    public final Mouse mouseH;

    // RULES' HOST (what the rules see of the platform) AND THE MAP
    public final Host host;
    public final TileManager tileM;

    // SCREENS
    private Screen screen;
    private Screen nextScreen;
    private boolean showDebug;
    private boolean musicOn = true;
    /**
     * A window that changes its size can lose the keyboard for a moment, and with it the key that is still held: the next sign of that key is
     * not a second press, and must not switch the window back.
     */
    private static final double SWITCH_SECONDS = 1;
    private double sinceSwitch = SWITCH_SECONDS;
    private final Soundtrack soundtrack = new Soundtrack();
    /** What the platform was last told to play; null: silence. */
    private Track playing;

    /** What the title tells of how the game ended last time, when it could not say it itself; null: nothing. */
    public String news;

    // DEBUG
    private AutoPilot autoPilot;

    protected App(Keyboard keyH, Mouse mouseH) {
        this.keyH = keyH;
        this.mouseH = mouseH;
        // The pointer the shared HUD and menus read: the mouse, its clicks taken as the menus take them
        keyH.pointer = mouseH;
        host = new Host(tileSize, screenWidth, screenHeight, keyH, this);
        tileM = new TileManager(host);
        host.tileM = tileM;
    }

    /** The title screen and the autopilot (-Djn.autopilot): the platform calls it once its own parts are made. */
    protected void begin() {
        Language.load();
        screen = new TitleScreen(this);
        autoPilot = AutoPilot.fromProperties(this);
        if (autoPilot == null) {
            LiveFiles.play(this);     // debug mode: an editor's Play button opens what it edits
        }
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

    // ------------------------------------------------------------------ SCREENS

    /** Screens are switched between two frames, never in the middle of one. */
    public void setScreen(Screen next) {
        nextScreen = next;
    }

    public Screen getScreen() {
        return screen;
    }

    public void showTitle() {
        setScreen(new TitleScreen(this));
    }

    /** Start an adventure: builds the world first when the picture is new (loading screen). */
    public void startAdventure() {
        try {
            if (WorldStore.cachedWorld() != null) {
                setScreen(new PlayScreen(this, new AdventureMode()));
                return;
            }
        } catch (IOException e) {
            System.err.println("Could not read the built world, it is built again: " + e);
        }
        setScreen(new WorldBuildScreen(this));
    }

    public void startRun(GameMode mode) {
        setScreen(new PlayScreen(this, mode));
    }

    // ------------------------------------------------------------------ THE STEP AND THE PICTURE

    /** One fixed step of 1/60 s, after the platform latched its keyboard and mouse. */
    public void update() {
        keyH.runLater();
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
        // The editors' saves show while the game runs: debug mode only
        LiveFiles.step(this, screen != null ? screen.world() : null);
        if (keyH.isPressed(Keys.VK_F3) && !keyH.capturing) {
            showDebug = !showDebug;
        }
        sinceSwitch += STEP;
        if (keyH.isPressed(Action.FULLSCREEN) && !keyH.capturing && sinceSwitch > SWITCH_SECONDS) {
            sinceSwitch = 0;
            toggleFullscreen();
        }
        // Not while a key or a text is being typed (debug panel, controls), like F11
        if (keyH.isPressed(Action.MUSIC) && !keyH.capturing) {
            switchMusic();
        }
        if (autoPilot != null) {
            autoPilot.update(STEP);
        }
        screen.update(STEP);
        playMusic();
    }

    public boolean isMusicOn() {
        return musicOn;
    }

    /** Music on or off, its key or a touch screen's button. */
    void switchMusic() {
        musicOn = !musicOn;
    }

    /** The music one hears now, null: silence. */
    public Track playing() {
        return playing;
    }

    private void playMusic() {
        Track heard = soundtrack.step(screen.music(), STEP), now = musicOn ? heard : null;
        if (!Objects.equals(now, playing)) {
            playing = now;
            music(now);
        }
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

    /**
     * Window closed during a run: an adventure is saved to continue later, other modes keep their rewards. False when there was
     * no run to keep.
     */
    public boolean onWindowClosing() {
        if (!(screen instanceof PlayScreen ps)) {
            return false;
        }
        if (ps.world.mode.canSaveRun() && !ps.world.ending) {
            ps.world.mode.saveRun();
        } else {
            ps.world.commitRun();
        }
        return true;
    }

    /** The player is called away (a phone): the run waits under its pause menu, saved in case the game never comes back. */
    public void setAside() {
        if (screen instanceof PlayScreen run) {
            run.setAside();
        }
    }

    /** An adventure is being played: one that can be gone back to ({@link #goOn}). */
    public boolean inAdventure() {
        return screen instanceof PlayScreen run && run.world.mode.canSaveRun();
    }

    /** Back in the adventure left when the phone ended the game out of sight: it waits under its pause menu, as when it was left. */
    public void goOn() {
        startAdventure();
        if (nextScreen instanceof PlayScreen run) {
            run.waitForPlayer();
        }
    }

    /** The pictures the rules made on the platform are gone: they are made again when next drawn. */
    public void picturesLost() {
        Minimap.picturesLost(screen.world());
    }

    // ------------------------------------------------------------------ THE PLATFORM'S PART

    /** Frames drawn in the last second. */
    public abstract int getFps();

    /** Longest frame (update + picture) of the last second, in milliseconds. */
    public abstract double getWorstFrameMs();

    /** The music to hear from now on; null: silence. */
    protected abstract void music(Track track);

    /** Fullscreen on or off (the Fullscreen key); nothing where the platform has no window to switch. */
    protected abstract void toggleFullscreen();

    /** Ends the game now, with no save of the run (the title's Quit button, the autopilot's end). */
    public abstract void quit();

    /** Close the window like the player would (the autopilot's -Djn.autopilot.close). */
    public abstract void closeWindow();

    /** Writes the picture of the frame just drawn (the autopilot's captures) as a PNG file. */
    public abstract void savePicture(File file) throws IOException;

    /** A world no screen shows any more: its pictures can go (libGDX: the minimap's textures). */
    protected void worldLeft(World w) {
    }

    /** A line about the platform's drawing (libGDX: textures and draw calls), printed by the autopilot at its end. */
    public String drawStats() {
        return "";
    }

}
