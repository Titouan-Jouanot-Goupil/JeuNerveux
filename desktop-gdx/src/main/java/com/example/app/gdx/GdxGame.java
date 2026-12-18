package com.example.app.gdx;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.example.app.debug.AutoPilot;
import com.example.app.game.Minimap;
import com.example.app.game.World;
import com.example.app.screen.App;

import java.io.File;

/**
 * The libGDX game (5.2.0, port step 2, FEATURE-PHONE.md). Since 5.2.3 it runs the shared {@link App}, the same screens,
 * menus and loop as the Swing game: every frame does fixed steps of 1/60 s (1, or -Djn.speed=N in development), the
 * controls read once a step, then one picture drawn with OpenGL. The seeded autopilot (-Djn.autopilot) is the Swing game's.
 */
final class GdxGame extends ApplicationAdapter {
    static final int TILE = 48, WIDTH = TILE * 16, HEIGHT = TILE * 12;

    private PolygonSpriteBatch batch;
    private OrthographicCamera camera;
    private GdxPages pages;
    private GdxArt art;
    private GdxFonts fonts;
    private GdxGfx gfx;
    final GdxInput input = new GdxInput();
    private final GdxMusic music = new GdxMusic();
    private Game app;
    /** quit(): the window closes with no save of the run. */
    private boolean quitting;

    private int fps, frames;
    private long fpsTimer;
    private double frameWorst, lastWorstMs;

    @Override
    public void create() {
        batch = new PolygonSpriteBatch(8191);
        camera = new OrthographicCamera();
        camera.setToOrtho(true, WIDTH, HEIGHT);
        pages = new GdxPages();
        art = new GdxArt(pages);
        fonts = new GdxFonts(pages);
        gfx = new GdxGfx(batch, pages, art, new GdxTiles(art), fonts, WIDTH, HEIGHT);
        Gdx.input.setInputProcessor(input.processor);
        input.listen();

        app = new Game();
        app.start();
        music.play();     // as Swing's game starts it (GameCanvas.startGameThread)
        fpsTimer = System.nanoTime();
    }

    // ------------------------------------------------------------------ loop

    @Override
    public void render() {
        long t0 = System.nanoTime();
        for (int s = 0; s < App.SPEED; s++) {
            input.beginStep();
            app.update();
        }
        draw();
        AutoPilot autoPilot = app.getAutoPilot();
        if (autoPilot != null && autoPilot.consumeCaptureRequest()) {
            autoPilot.saveFrame();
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

    private void draw() {
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        camera.update();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        gfx.reset();
        app.draw(gfx);
        gfx.reset();
        app.drawFps(gfx);
        batch.end();
    }

    @Override
    public void dispose() {
        input.dispose();
        music.stop();
        // Window closed: during a run, an adventure is saved to continue later, other modes keep their rewards
        if (!quitting) {
            app.onWindowClosing();
        }
        batch.dispose();
        fonts.dispose();
        art.dispose();
        pages.dispose();
    }

    // ------------------------------------------------------------------ the shared game on libGDX

    /** The shared game with libGDX's part: the window, its frame times and pictures. */
    private final class Game extends App {

        Game() {
            super(GdxGame.this.input, GdxGame.this.input.mouse, false);
        }

        void start() {
            begin();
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
                music.play();
            } else {
                music.stop();
            }
        }

        @Override
        protected void toggleFullscreen() {
            // Windowed only for now (5.2.6)
        }

        @Override
        public void quit() {
            quitting = true;
            Gdx.app.exit();
        }

        @Override
        public void closeWindow() {
            Gdx.app.exit();
        }

        /** The picture just drawn (the back buffer, before it is shown), as PNG. */
        @Override
        public void savePicture(File f) {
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
            PixmapIO.writePNG(new FileHandle(f), flipped);
            pm.dispose();
            flipped.dispose();
        }

        @Override
        protected void worldLeft(World w) {
            if (w.view instanceof Minimap m) {
                m.dispose(art);     // its terrain pictures
            }
        }

        @Override
        public String drawStats() {
            return "pages=" + pages.count() + " sprites=" + art.count() + " ownTextures=" + art.ownTextures() + " calls=" + batch.renderCalls;
        }
    }
}
