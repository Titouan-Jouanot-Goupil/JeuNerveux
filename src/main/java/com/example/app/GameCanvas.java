package com.example.app;

import com.example.app.core.Host;
import com.example.app.debug.AutoPilot;
import com.example.app.event.component.ComponentChangeMap;
import com.example.app.event.Event;
import com.example.app.event.IEvent;
import com.example.app.handler.KeyHandler;
import com.example.app.handler.MouseHandler;
import com.example.app.handler.MouseMotionHandler;
import com.example.app.screen.App;
import com.example.app.screen.PlayScreen;
import com.example.app.tile.LoadMapManager;
import com.example.app.tile.MapCreateManager;
import com.example.app.tile.MapDrawerManager;
import com.example.app.tile.TileManager;
import com.example.app.tile.TileMap;
import com.example.app.ui.AwtGfx;
import com.example.app.ui.UIManager;
import com.example.app.utils.ILinkedList;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * The Swing game's window content. Until 5.2.2 it was the whole game; since 5.2.3 (phone port step 2) it runs the shared
 * {@link App} (screens, step, picture) in its loop, draws it with Java2D and keeps what only the desktop has: the map
 * editor's tools, the music, fullscreen and the window. The editor's tools hold this canvas.
 */
public class GameCanvas extends Canvas implements Runnable {

    // SCREEN SETTINGS (the shared game's)
    public final int tileSize;
    public final int screenWidth;
    public final int screenHeight;

    private int fps;
    private double frameWorst, lastWorstMs;

    // EVENT (used by the UI framework and the map editor)
    public final IEvent eventUIClick = new Event();
    public final IEvent eventChangeMap = new Event();
    public final IEvent eventCreateMap = new Event();

    // HANDLERS
    public final KeyHandler keyH = new KeyHandler();
    public final MouseHandler mouseH = new MouseHandler();
    public final MouseMotionHandler mouseMH = new MouseMotionHandler(mouseH);

    // UTILS
    // Map editor tools on the title screen: launch with -Djn.editor=true
    public final boolean editorMode = Boolean.getBoolean("jn.editor");

    // THE GAME (5.2.3: screens, step and picture, shared with libGDX)
    public final Game app;

    // RULES' HOST (5.0.x: what the rules see of the game)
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

    // THREAD
    private volatile boolean running;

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
        app = new Game();
        tileSize = app.tileSize;
        screenWidth = app.screenWidth;
        screenHeight = app.screenHeight;
        host = app.host;
        tileM = app.tileM;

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

        uiM = new UIManager(this);
        loadMapM = new LoadMapManager(this);
        mapCreateM = new MapCreateManager(this);
        mapDrawerM = new MapDrawerManager(this);

        app.start();
        setFocusable(true);
    }

    public void startGameThread() {
        running = true;
        Thread gameThread = new Thread(this, "game-loop");
        gameThread.start();
        playMusic(Sound.THEME);
    }

    /** Called by the editor once a map is loaded or created. */
    public void startEditorRoam() {
        app.startEditorRoam();
    }

    // ------------------------------------------------------------------ LOOP

    @Override
    public void run() {
        createBufferStrategy(2);
        BufferStrategy bs = getBufferStrategy();

        long stepNs = App.FRAME_CAP > 0 ? 1_000_000_000L / App.FRAME_CAP : 0;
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
                    app.onWindowClosing();
                } catch (RuntimeException e) {
                    e.printStackTrace();
                } finally {
                    close.countDown();
                }
            }
            keyH.beginFrame();
            mouseH.beginFrame();
            long t0 = System.nanoTime();
            app.update();
            // Dev tests (-Djn.speed=N, 4.11.0): N fixed steps per drawn frame, the same simulation only faster
            for (int extra = 1; extra < App.SPEED; extra++) {
                keyH.beginFrame();
                mouseH.beginFrame();
                app.update();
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

                AwtGfx gfx = new AwtGfx(g2);
                app.draw(gfx);
                uiM.draw(g2);
                app.drawFps(gfx);

                if (scaled) {
                    g2.dispose();
                    double k = Math.min(cw / (double) screenWidth, ch / (double) screenHeight);
                    int dw = (int) Math.round(screenWidth * k), dh = (int) Math.round(screenHeight * k);
                    int ox = (cw - dw) / 2, oy = (ch - dh) / 2;
                    MouseMotionHandler.viewScale = k;
                    MouseMotionHandler.viewX = ox;
                    MouseMotionHandler.viewY = oy;
                    out.setColor(Color.BLACK);
                    out.fillRect(0, 0, cw, ch);
                    boolean whole = Math.abs(k - Math.rint(k)) < 1e-6;
                    out.setRenderingHint(RenderingHints.KEY_INTERPOLATION, whole
                            ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    out.drawImage(frameImage, ox, oy, dw, dh, null);
                    frameLost = frameImage.contentsLost();     // the graphics card dropped it meanwhile: draw it again
                } else {
                    MouseMotionHandler.viewScale = 1;
                    MouseMotionHandler.viewX = 0;
                    MouseMotionHandler.viewY = 0;
                }
                out.dispose();
            } while (bs.contentsRestored() || frameLost);
            bs.show();
        } while (bs.contentsLost());
        AutoPilot autoPilot = app.getAutoPilot();
        if (autoPilot != null && autoPilot.consumeCaptureRequest()) {
            autoPilot.saveFrame();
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

    // ------------------------------------------------------------------ SOUND

    public void playMusic(int i){
        music.playLooped(i);
    }

    public void stopMusic(){
        music.close();
    }

    // ------------------------------------------------------------------ THE SHARED GAME ON THE DESKTOP

    /** The shared game with the desktop's part: the map editor, the music, fullscreen, the window, pictures. */
    public final class Game extends App {

        Game() {
            super(GameCanvas.this.keyH, GameCanvas.this.mouseH, GameCanvas.this.editorMode);
        }

        void start() {
            begin();
        }

        @Override
        public void mapLoaded(String mapName, ILinkedList<Integer> spawnableTiles, TileMap tileMap) {
            eventChangeMap.trigger(new ComponentChangeMap(mapName, spawnableTiles));
            uiM.uiMap.initMap(tileMap);
        }

        @Override
        public int getFps() {
            return fps;
        }

        @Override
        public double getWorstFrameMs() {
            return lastWorstMs;
        }

        @Override
        protected void music(boolean on) {
            if (on) {
                playMusic(Sound.THEME);
            } else {
                stopMusic();
            }
        }

        @Override
        protected void toggleFullscreen() {
            Runnable toggle = fullscreenToggle;
            if (toggle != null) {
                javax.swing.SwingUtilities.invokeLater(toggle);
            }
        }

        @Override
        public void quit() {
            System.exit(0);
        }

        @Override
        public void closeWindow() {
            java.awt.EventQueue.invokeLater(() -> {
                Window win = javax.swing.SwingUtilities.getWindowAncestor(GameCanvas.this);
                win.dispatchEvent(new java.awt.event.WindowEvent(win, java.awt.event.WindowEvent.WINDOW_CLOSING));
            });
        }

        /** The screen and the editor's tools drawn again into a picture (the autopilot's captures), as before. */
        @Override
        public void savePicture(File f) throws IOException {
            BufferedImage frame = new BufferedImage(screenWidth, screenHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D fg = frame.createGraphics();
            fg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            draw(new AwtGfx(fg));
            uiM.draw(fg);
            fg.dispose();
            ImageIO.write(frame, "png", f);
            if (Boolean.getBoolean("jn.shots.window") && isShowing()) {
                // Debug: also what the game window really shows (fullscreen scaling), from the screen
                try {
                    Point p = getLocationOnScreen();
                    BufferedImage real = new Robot().createScreenCapture(new Rectangle(p.x, p.y, getWidth(), getHeight()));
                    ImageIO.write(real, "png", new File(f.getParentFile(), f.getName().replace("frame_", "window_")));
                } catch (AWTException e) {
                    e.printStackTrace();
                }
            }
        }

        @Override
        protected void afterUpdate() {
            // Editor tools (only active when shown)
            mapDrawerM.update();
            uiM.update();
        }

        @Override
        protected void hideEditors() {
            mapDrawerM.setShow(false);
            loadMapM.setShow(false);
            mapCreateM.setShow(false);
        }

        @Override
        public void openMapDrawer() {
            hideEditors();
            if (!(getScreen() instanceof PlayScreen)) {
                startEditorRoam();
            }
            mapDrawerM.setShow(true);
        }

        @Override
        public void openMapLoader() {
            hideEditors();
            loadMapM.setShow(true);
        }

        @Override
        public void openMapCreator() {
            hideEditors();
            mapCreateM.setShow(true);
        }
    }
}
