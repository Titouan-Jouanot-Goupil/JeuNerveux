package com.example.app.gdx;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.example.app.core.Host;
import com.example.app.core.Palette;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.debug.DebugFlags;
import com.example.app.debug.DevMode;
import com.example.app.game.AdventureMode;
import com.example.app.game.GameMode;
import com.example.app.game.TitleMode;
import com.example.app.game.World;
import com.example.app.game.WorldRenderer;
import com.example.app.tile.TileManager;
import com.example.app.tile.TileMap;
import com.example.app.utils.ILinkedList;

import java.io.File;

/**
 * The libGDX game (5.2.0, port step 2, FEATURE-PHONE.md): the same loop as the Swing game's GameCanvas, so a seeded run
 * plays the same game on both: every frame does fixed steps of 1/60 s (1, or -Djn.speed=N in development), the controls
 * read once a step, then one picture. The title world runs behind the title; Enter starts an Adventure run of the
 * current save slot; closing the window keeps the run, like the desktop game. No menus or HUD yet.
 */
final class GdxGame extends ApplicationAdapter implements Host.Display {
    static final int TILE = 48, WIDTH = TILE * 16, HEIGHT = TILE * 12;
    static final double STEP = 1.0 / 60;
    static final int SPEED = Boolean.getBoolean("jn.dev") ? Math.max(1, Math.min(16, Integer.getInteger("jn.speed", 1))) : 1;
    static final int FRAME_CAP = Boolean.getBoolean("jn.dev") ? Math.max(0, Integer.getInteger("jn.fps", 60)) : 60;

    private PolygonSpriteBatch batch;
    private OrthographicCamera camera;
    private GdxPages pages;
    private GdxArt art;
    private GdxFonts fonts;
    private GdxGfx gfx;
    final GdxInput input = new GdxInput();
    Host host;
    private TileManager tileM;

    /** The world shown: the title's, or a run's. */
    private World world;
    private boolean playing;
    /** A run made this step, shown from the next one (screens switch between steps, as in GameCanvas). */
    private World next;
    private GdxBench bench;

    private int fps, frames;
    private long fpsTimer;
    private double frameWorst, lastWorstMs;
    private boolean showFps;
    private int shotIndex;

    @Override
    public void create() {
        batch = new PolygonSpriteBatch(8191);
        camera = new OrthographicCamera();
        camera.setToOrtho(true, WIDTH, HEIGHT);
        pages = new GdxPages();
        art = new GdxArt(pages);
        fonts = new GdxFonts();
        gfx = new GdxGfx(batch, pages, art, new GdxTiles(pages), fonts, WIDTH, HEIGHT);

        host = new Host(TILE, WIDTH, HEIGHT, false, input, this);
        tileM = new TileManager(host);
        host.tileM = tileM;
        world = new World(host, new TitleMode());
        world.start();
        bench = GdxBench.fromProperties(this);
        fpsTimer = System.nanoTime();
    }

    // ------------------------------------------------------------------ worlds

    /** Starts a run (the Swing game's startRun): made now, shown from the next step. */
    void startRun(GameMode mode) {
        World w = new World(host, mode);
        w.start();
        next = w;
    }

    /** The run being played, or null on the title. */
    World run() {
        return playing ? world : null;
    }

    @Override
    public void runEnded(World w) {
        // No end screen yet: back to the title
        System.out.printf("[GDX] run ended: %s (%.0f s, level %d, %d kills)%n", w.endTitle, w.stats.time, w.level, w.stats.kills);
        World title = new World(host, new TitleMode());
        title.start();
        next = title;
    }

    @Override
    public void mapLoaded(String mapName, ILinkedList<Integer> spawnableTiles, TileMap tileMap) {
        // The map editor is desktop only
    }

    // ------------------------------------------------------------------ loop

    @Override
    public void render() {
        long t0 = System.nanoTime();
        for (int s = 0; s < SPEED; s++) {
            input.beginFrame();
            step();
        }
        draw();
        if (bench != null && bench.consumeCapture()) {
            capture(bench.shotsDir());
        }
        frameWorst = Math.max(frameWorst, (System.nanoTime() - t0) / 1_000_000.0);
        frames++;
        long now = System.nanoTime();
        if (now - fpsTimer >= 1_000_000_000L) {
            fps = frames;
            lastWorstMs = frameWorst;
            frameWorst = 0;
            frames = 0;
            fpsTimer = now;
        }
    }

    /** One fixed step of 1/60 s, in the order of GameCanvas.update: screen switch, bench, then the screen's update. */
    private void step() {
        if (next != null) {
            world = next;
            playing = !(world.mode instanceof TitleMode);
            next = null;
        }
        if (Gdx.input.isKeyJustPressed(Keys.F3)) {
            showFps = !showFps;
        }
        if (bench != null) {
            bench.update(STEP);
        }
        if (!playing) {
            // TitleScreen.update
            DevMode.noticeTimer = Math.max(0, DevMode.noticeTimer - STEP);
            world.update(STEP);
            if (bench == null && next == null && Gdx.input.isKeyJustPressed(Keys.ENTER)) {
                startRun(new AdventureMode());
            }
            return;
        }
        // PlayScreen.update (no panels yet)
        world.paused = false;
        double speed = DevMode.available() ? DebugFlags.gameSpeed : 1;
        if (speed <= 0) {
            world.whileFrozen();
        } else if (speed <= 1) {
            world.update(STEP * speed);
        } else {
            for (int i = 0; i < (int) speed; i++) {
                world.update(STEP);
            }
        }
    }

    private void draw() {
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        camera.update();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        gfx.reset();
        WorldRenderer.draw(world, gfx);
        gfx.reset();
        if (!playing && bench == null) {
            gfx.setColor(0, 0, 0, 110);
            gfx.fillRect(0, 0, WIDTH, HEIGHT);
            Ui.textCentered(gfx, "JeuNerveux", WIDTH / 2, 120, TextStyle.TITLE, Palette.GOLD);
            Ui.textCentered(gfx, "libGDX build: no menus yet", WIDTH / 2, 170, TextStyle.BODY, Palette.WHITE);
            Ui.textCentered(gfx, "Enter: play the current save slot", WIDTH / 2, 200, TextStyle.BODY, Palette.WHITE);
        }
        if (showFps) {
            Ui.text(gfx, "FPS: " + fps, WIDTH - 90, HEIGHT - 12, TextStyle.SMALL_BOLD, Palette.WHITE);
        }
        batch.end();
    }

    /** The picture just drawn, as PNG (the bench's frames). */
    private void capture(File dir) {
        int w = Gdx.graphics.getBackBufferWidth(), h = Gdx.graphics.getBackBufferHeight();
        Pixmap pm = Pixmap.createFromFrameBuffer(0, 0, w, h);
        Pixmap flipped = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        flipped.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < h; y++) {
            flipped.drawPixmap(pm, 0, h - 1 - y, w, 1, 0, y, w, 1);
        }
        java.nio.ByteBuffer px = flipped.getPixels();
        for (int i = 3; i < px.limit(); i += 4) {
            px.put(i, (byte) 255);
        }
        File f = new File(dir, String.format("frame_%02d.png", shotIndex++));
        PixmapIO.writePNG(new FileHandle(f), flipped);
        pm.dispose();
        flipped.dispose();
        System.out.println("[AP] saved " + f.getAbsolutePath());
    }

    /** Closes the window after this frame (the bench's end). */
    void stop() {
        Gdx.app.exit();
    }

    int getFps() {
        return fps;
    }

    double getWorstFrameMs() {
        return lastWorstMs;
    }

    String drawStats() {
        return "pages=" + pages.count() + " sprites=" + art.count() + " calls=" + batch.renderCalls;
    }

    @Override
    public void dispose() {
        // Window closed during a run: an adventure is saved to continue later, other modes keep their rewards (GameCanvas)
        if (playing && bench == null) {
            if (world.mode.canSaveRun() && !world.ending) {
                world.mode.saveRun();
            } else {
                world.commitRun();
            }
        }
        batch.dispose();
        fonts.dispose();
        pages.dispose();
    }
}
