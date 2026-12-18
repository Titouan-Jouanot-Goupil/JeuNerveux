package com.example.app;

import com.example.app.core.Host;
import com.example.app.event.component.ComponentChangeMap;
import com.example.app.event.Event;
import com.example.app.event.IEvent;
import com.example.app.game.FreeRoamMode;
import com.example.app.game.GameMode;
import com.example.app.game.World;
import com.example.app.handler.KeyHandler;
import com.example.app.handler.MouseHandler;
import com.example.app.handler.MouseMotionHandler;
import com.example.app.screen.PlayScreen;
import com.example.app.screen.RunEndScreen;
import com.example.app.screen.Screen;
import com.example.app.screen.TitleScreen;
import com.example.app.tile.LoadMapManager;
import com.example.app.tile.MapCreateManager;
import com.example.app.tile.MapDrawerManager;
import com.example.app.tile.TileManager;
import com.example.app.tile.TileMap;
import com.example.app.ui.Gui;
import com.example.app.ui.UIManager;
import com.example.app.utils.ILinkedList;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferStrategy;

public class GameCanvas extends Canvas implements Runnable, Host.Display {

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
    public final double dt = STEP;
    /** Fixed steps per drawn frame: 1, or -Djn.speed=N in development (fast tests, 4.11.0). */
    public static final int SPEED = Boolean.getBoolean("jn.dev") ? Math.max(1, Math.min(16, Integer.getInteger("jn.speed", 1))) : 1;
    /**
     * Frame cap, frames a second: 60, or -Djn.fps=N in development; 0 = no cap, to measure how many frames the game
     * can draw (4.20.58, the user's #15 "try to reach the more frames possible"). Each frame still does SPEED fixed
     * steps of 1/60 s, so with no cap the game time runs faster than the clock: the same simulation, only sooner.
     */
    public static final int FRAME_CAP = Boolean.getBoolean("jn.dev") ? Math.max(0, Integer.getInteger("jn.fps", FPS)) : FPS;
    private int fps;
    private double frameWorst, lastWorstMs;
    private boolean showDebug;

    // EVENT (used by the UI framework and the map editor)
    public final IEvent eventUIClick = new Event();
    public final IEvent eventChangeMap = new Event();
    public final IEvent eventCreateMap = new Event();

    // HANDLERS
    public final KeyHandler keyH = new KeyHandler();
    public final MouseHandler mouseH = new MouseHandler();
    public final MouseMotionHandler mouseMH = new MouseMotionHandler();

    // RULES' HOST (5.0.x: what the rules see of this window)
    public final Host host;

    // MAP
    public final TileManager tileM;
    public final MapDrawerManager mapDrawerM;
    public final LoadMapManager loadMapM;
    public final MapCreateManager mapCreateM;

    // UI (retained-mode framework, used by the editor tools)
    public final UIManager uiM;

    // SOUND
    private final Sound music = new Sound();

    // SCREENS
    private Screen screen;
    private Screen nextScreen;

    // DEBUG
    private com.example.app.debug.AutoPilot autoPilot;

    public com.example.app.debug.AutoPilot getAutoPilot() {
        return autoPilot;
    }

    /** Debug panel: start (or with null stop) an autopilot during the session. */
    public void setAutoPilot(com.example.app.debug.AutoPilot ap) {
        if (autoPilot != null && ap != autoPilot) {
            autoPilot.stop();
        }
        autoPilot = ap;
    }

    // THREAD
    private volatile boolean running;

    // UTILS
    // Map editor tools on the title screen: launch with -Djn.editor=true
    public final boolean editorMode = Boolean.getBoolean("jn.editor");
    private boolean musicOn = true;
    /** Fullscreen: the window switches mode on the AWT thread (set by GameWindow); the buffer strategy is then rebuilt. */
    private volatile Runnable fullscreenToggle;
    private volatile boolean strategyDirty;
    private java.awt.image.VolatileImage frameImage;
    private boolean frameLost;

    public void setFullscreenToggle(Runnable toggle) {
        fullscreenToggle = toggle;
    }

    /** Called by the window after it changed mode: the next frame makes a new buffer strategy. */
    public void markStrategyDirty() {
        strategyDirty = true;
    }

    public GameCanvas() {
        // WINDOW SETTINGS
        setPreferredSize(new Dimension(screenWidth, screenHeight));
        setBackground(Color.BLACK);
        setIgnoreRepaint(true); // IMPORTANT: no auto-Swing repaint

        // Handler init
        addKeyListener(keyH);
        addMouseListener(mouseH);
        addMouseMotionListener(mouseMH);
        addMouseWheelListener(mouseH);
        setFocusTraversalKeysEnabled(false);

        // The pointer the shared HUD reads (5.2.1): the mouse, its clicks taken as the menus take them
        keyH.pointer = new com.example.app.core.Input.Pointer() {
            @Override
            public int x() {
                return mouseMH.getScreenX();
            }

            @Override
            public int y() {
                return mouseMH.getScreenY();
            }

            @Override
            public boolean clicked() {
                return mouseH.leftClickClicked;
            }

            @Override
            public void consumeClick() {
                mouseH.consumeLeftClick();
            }
        };
        host = new Host(tileSize, screenWidth, screenHeight, editorMode, keyH, this);
        uiM = new UIManager(this);
        tileM = new TileManager(host);
        host.tileM = tileM;
        loadMapM = new LoadMapManager(this);
        mapCreateM = new MapCreateManager(this);
        mapDrawerM = new MapDrawerManager(this);

        screen = new TitleScreen(this);
        autoPilot = com.example.app.debug.AutoPilot.fromProperties(this);
        setFocusable(true);
    }

    public void startGameThread() {
        running = true;
        Thread gameThread = new Thread(this, "game-loop");
        gameThread.start();
        playMusic(Sound.THEME);
    }

    @Override
    public void runEnded(World w) {
        setScreen(new RunEndScreen(this, w));
    }

    @Override
    public void mapLoaded(String mapName, ILinkedList<Integer> spawnableTiles, TileMap tileMap) {
        eventChangeMap.trigger(new ComponentChangeMap(mapName, spawnableTiles));
        uiM.uiMap.initMap(tileMap);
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
        setScreen(new com.example.app.screen.WorldBuildScreen(this));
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

    private void hideEditors() {
        mapDrawerM.setShow(false);
        loadMapM.setShow(false);
        mapCreateM.setShow(false);
    }

    public void openMapDrawer() {
        hideEditors();
        if (!(screen instanceof PlayScreen)) {
            startEditorRoam();
        }
        mapDrawerM.setShow(true);
    }

    public void openMapLoader() {
        hideEditors();
        loadMapM.setShow(true);
    }

    public void openMapCreator() {
        hideEditors();
        mapCreateM.setShow(true);
    }

    // ------------------------------------------------------------------ LOOP

    @Override
    public void run() {
        createBufferStrategy(2);
        BufferStrategy bs = getBufferStrategy();

        long stepNs = FRAME_CAP > 0 ? 1_000_000_000L / FRAME_CAP : 0;
        long next = System.nanoTime();
        long fpsTimer = System.nanoTime();
        int frames = 0;

        while (running) {
            long now = System.nanoTime();
            if (stepNs > 0 && now < next) {
                long wait = next - now;
                if (wait > 2_000_000) {
                    try {
                        Thread.sleep((wait - 1_000_000) / 1_000_000);
                    } catch (InterruptedException e) {
                        return;
                    }
                } else {
                    Thread.onSpinWait();
                }
                continue;
            }
            next += stepNs;
            if (now - next > stepNs * 15) {
                next = now + stepNs; // too far behind (debugger, window drag...): don't try to catch up
            }

            java.util.concurrent.CountDownLatch close = closeLatch;
            if (close != null) {
                // The window is closing: keep the run on the game thread, then let the window exit
                closeLatch = null;
                try {
                    onWindowClosing();
                } catch (RuntimeException e) {
                    e.printStackTrace();
                } finally {
                    close.countDown();
                }
            }
            keyH.beginFrame();
            mouseH.beginFrame();
            long t0 = System.nanoTime();
            update();
            // Dev tests (-Djn.speed=N, 4.11.0): N fixed steps per drawn frame, the same simulation only faster
            for (int extra = 1; extra < SPEED; extra++) {
                keyH.beginFrame();
                mouseH.beginFrame();
                update();
            }
            if (strategyDirty && isDisplayable()) {
                strategyDirty = false;
                createBufferStrategy(2);
                bs = getBufferStrategy();
            }
            try {
                render(bs);
            } catch (IllegalStateException e) {
                strategyDirty = true;      // the window is changing mode: draw again once it is back
            }
            frameWorst = Math.max(frameWorst, (System.nanoTime() - t0) / 1_000_000.0);

            frames++;
            if (now - fpsTimer >= 1_000_000_000L) {
                fps = frames;
                lastWorstMs = frameWorst;
                frameWorst = 0;
                frames = 0;
                fpsTimer = now;
            }
        }
    }

    private void update() {
        if (nextScreen != null) {
            screen = nextScreen;
            nextScreen = null;
            screen.onEnter();
        }
        if (keyH.isPressed(KeyEvent.VK_F3) && !keyH.capturing) {
            showDebug = !showDebug;
        }
        Runnable toggle = fullscreenToggle;
        if (toggle != null && keyH.isPressed(com.example.app.core.Action.FULLSCREEN) && !keyH.capturing) {
            javax.swing.SwingUtilities.invokeLater(toggle);
        }
        // Not while a key or a text is being typed (debug panel, controls), like F11 (4.20.5, #26)
        if (keyH.isPressed(com.example.app.core.Action.MUSIC) && !keyH.capturing) {
            musicOn = !musicOn;
            if (musicOn) {
                playMusic(Sound.THEME);
            } else {
                stopMusic();
            }
        }
        if (autoPilot != null) {
            autoPilot.update(STEP);
        }
        screen.update(STEP);

        // Editor tools (only active when shown)
        mapDrawerM.update();
        uiM.update();
    }

    private void render(BufferStrategy bs) {
        do {
            do {
                frameLost = false;
                Graphics2D out = (Graphics2D) bs.getDrawGraphics();
                int cw = getWidth(), ch = getHeight();
                boolean scaled = cw != screenWidth || ch != screenHeight;
                Graphics2D g2 = out;
                if (scaled) {
                    // Fullscreen: the game is drawn at its own size, then scaled to fit the screen (black bars). 4.20.58 (#15):
                    // into an image on the graphics card (drawn with Direct3D, see Main), an image in memory before
                    GraphicsConfiguration gcfg = getGraphicsConfiguration();
                    if (frameImage == null || frameImage.validate(gcfg) == java.awt.image.VolatileImage.IMAGE_INCOMPATIBLE) {
                        frameImage = gcfg.createCompatibleVolatileImage(screenWidth, screenHeight);
                    }
                    g2 = frameImage.createGraphics();
                }
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(Color.BLACK);
                g2.fillRect(0, 0, screenWidth, screenHeight);

                screen.draw(g2);
                uiM.draw(g2);

                if (showDebug) {
                    Gui.text(g2, "FPS: " + fps, screenWidth - 90, screenHeight - 12, Gui.SMALL_BOLD, Color.WHITE);
                }
                if (scaled) {
                    g2.dispose();
                    double k = Math.min(cw / (double) screenWidth, ch / (double) screenHeight);
                    int dw = (int) Math.round(screenWidth * k), dh = (int) Math.round(screenHeight * k);
                    int ox = (cw - dw) / 2, oy = (ch - dh) / 2;
                    com.example.app.handler.MouseMotionHandler.viewScale = k;
                    com.example.app.handler.MouseMotionHandler.viewX = ox;
                    com.example.app.handler.MouseMotionHandler.viewY = oy;
                    out.setColor(Color.BLACK);
                    out.fillRect(0, 0, cw, ch);
                    boolean whole = Math.abs(k - Math.rint(k)) < 1e-6;
                    out.setRenderingHint(RenderingHints.KEY_INTERPOLATION, whole
                            ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    out.drawImage(frameImage, ox, oy, dw, dh, null);
                    frameLost = frameImage.contentsLost();     // the graphics card dropped it meanwhile: draw it again
                } else {
                    com.example.app.handler.MouseMotionHandler.viewScale = 1;
                    com.example.app.handler.MouseMotionHandler.viewX = 0;
                    com.example.app.handler.MouseMotionHandler.viewY = 0;
                }
                out.dispose();
            } while (bs.contentsRestored() || frameLost);
            bs.show();
        } while (bs.contentsLost());
        if (autoPilot != null && autoPilot.consumeCaptureRequest()) {
            java.awt.image.BufferedImage frame = new java.awt.image.BufferedImage(screenWidth, screenHeight, java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D fg = frame.createGraphics();
            fg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            screen.draw(fg);
            uiM.draw(fg);
            fg.dispose();
            autoPilot.saveFrame(frame);
        }
        Toolkit.getDefaultToolkit().sync();
    }

    private volatile java.util.concurrent.CountDownLatch closeLatch;

    /** Called by the window (AWT thread) before it exits: waits up to 1 s for the game thread to keep the run. */
    public void requestClose() {
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        closeLatch = latch;
        try {
            latch.await(1, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Window closed during a run: an adventure is saved to continue later, other modes keep their rewards. */
    private void onWindowClosing() {
        Screen s = screen;
        if (s instanceof PlayScreen ps) {
            if (ps.world.mode.canSaveRun() && !ps.world.ending) {
                ps.world.mode.saveRun();
            } else {
                ps.world.commitRun();
            }
        }
    }

    /** Longest frame (update + render) of the last second, in milliseconds. */
    public double getWorstFrameMs() {
        return lastWorstMs;
    }

    public int getFps() {
        return fps;
    }

    public boolean isDebug() {
        return showDebug;
    }

    // ------------------------------------------------------------------ SOUND

    public void playMusic(int i){
        music.playLooped(i);
    }

    public void stopMusic(){
        music.close();
    }
}
