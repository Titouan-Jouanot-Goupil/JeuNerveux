package com.example.app.gdx;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.example.app.core.Pace;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.debug.AutoPilot;
import com.example.app.debug.CrashFile;
import com.example.app.debug.LiveArt;
import com.example.app.game.GraphicsOptions;
import com.example.app.game.Minimap;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.screen.App;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Path;

/**
 * The libGDX game. It runs the shared {@link App}: every frame does fixed steps of 1/60 s (as many as the clock asks: {@link Pace}; or
 * -Djn.speed=N in development), then one picture drawn with OpenGL.
 */
final class GdxGame extends ApplicationAdapter {
    static final int TILE = 48, WIDTH = TILE * 16, HEIGHT = TILE * 12;

    private PolygonSpriteBatch batch;
    private OrthographicCamera camera;
    /** Fullscreen or a larger window: the frame drawn at the game's size, then scaled to fit with black bars. */
    private FrameBuffer frame;
    private OrthographicCamera screenCamera;
    private GdxPages pages;
    private GdxArt art;
    private GdxFonts fonts;
    private GdxGfx gfx;
    private GdxCoarse coarse;
    private final Pace pace = new Pace();
    private long lastPicture;
    private int cap = App.FRAME_CAP;
    final GdxInput input = new GdxInput();
    private final GdxMusic music = new GdxMusic();
    private Game app;
    /** quit(): the window closes with no save of the run. */
    private boolean quitting;
    /** The lines shown once an error has stopped the game ({@link #stopped}), or null. */
    private String[] crash;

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
        LiveArt.platform(art);     // debug mode: a species' new looks swapped in
        fonts = new GdxFonts(pages);
        coarse = new GdxCoarse(batch, this::onFrame);
        gfx = new GdxGfx(batch, pages, art, new GdxTiles(art), fonts, coarse, WIDTH, HEIGHT);
        Gdx.input.setInputProcessor(input.processor);
        input.listen();

        app = new Game();
        app.start();
        if (Boolean.getBoolean("jn.fullscreen")) {
            setFullscreen(true);
        }
        music.play();
        fpsTimer = System.nanoTime();
    }

    // ------------------------------------------------------------------ loop

    @Override
    public void render() {
        if (crash != null) {
            drawCrash();
            return;
        }
        try {
            playFrame();
        } catch (RuntimeException | Error e) {
            if (app.getAutoPilot() != null) {
                throw e;      // a scripted run fails at once
            }
            stopped(e);
        }
    }

    /**
     * An error in the rules or the drawing: the details go to a file and the run is saved like when the window is closed,
     * then the window says so until it is closed. The save before this one stays as its backup (SaveData).
     */
    private void stopped(Throwable e) {
        Path file = CrashFile.write(e);
        String kept = "";
        try {
            if (app.onWindowClosing()) {
                kept = SaveData.writeFailed() ? "The last automatic save is kept." : "Your progress was saved.";
            }
        } catch (RuntimeException | Error again) {
            again.printStackTrace();
            kept = "The last automatic save is kept.";
        }
        quitting = true;       // closing the window saves nothing more
        crash = new String[]{"The game stopped on an error", kept, file == null ? "" : "Details for the developer:",
                file == null ? "" : file.getParent().toString(), file == null ? ""
                        : file.getFileName().toString(), "Close the window, then start the game again."};
        if (batch.isDrawing()) {
            batch.end();
        }
        FrameBuffer.unbind();
        batch.setShader(null);
        batch.enableBlending();
    }

    private void drawCrash() {
        try {
            drawFrame(() -> {
                Ui.textCentered(gfx, crash[0], WIDTH / 2, 200, TextStyle.H1, Ui.GOLD);
                for (int i = 1; i < crash.length; i++) {
                    Ui.textCenteredFit(gfx, crash[i], WIDTH / 2, 220 + i * 28, WIDTH - 40, TextStyle.SMALL, Ui.TEXT);
                }
            });
        } catch (RuntimeException | Error e) {
            Gdx.app.exit();       // not even this: the file has the first error
        }
    }

    /** The steps before the next picture: what the clock asks, or in development -Djn.speed's with no regard for the clock. */
    private int steps(long now) {
        double elapsed = lastPicture == 0 ? 0 : (now - lastPicture) / 1e9;
        lastPicture = now;
        if (App.SPEED > 1 || App.FRAME_CAP == 0) {
            return App.SPEED;
        }
        boolean half = GraphicsOptions.light(GraphicsOptions.Option.PICTURES);
        int wanted = half ? App.FRAME_CAP / 2 : App.FRAME_CAP;
        if (cap != wanted) {
            cap = wanted;
            Gdx.graphics.setForegroundFPS(cap);
        }
        return pace.steps(elapsed, half ? 2 : 1);
    }

    private void playFrame() {
        long t0 = System.nanoTime();
        int steps = steps(t0);
        for (int s = 1; s <= steps; s++) {
            input.beginStep(s == steps || App.SPEED > 1);
            app.update();
        }
        drawFrame(() -> {
            app.draw(gfx);
            gfx.reset();
            app.drawFps(gfx);
        });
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

    private static boolean scaled() {
        return Gdx.graphics.getBackBufferWidth() != WIDTH || Gdx.graphics.getBackBufferHeight() != HEIGHT;
    }

    /** What follows is drawn on the frame: the window, or the frame buffer that is then scaled. */
    private void onFrame() {
        if (scaled()) {
            if (frame == null) {
                frame = new FrameBuffer(Pixmap.Format.RGB888, WIDTH, HEIGHT, false);
                screenCamera = new OrthographicCamera();
            }
            frame.begin();
        } else {
            FrameBuffer.unbind();
            Gdx.gl.glViewport(0, 0, WIDTH, HEIGHT);
        }
    }

    private void drawFrame(Runnable picture) {
        boolean scaled = scaled();
        onFrame();
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        camera.update();
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        gfx.reset();
        picture.run();
        batch.end();
        if (scaled) {
            frame.end();
            showScaled(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        }
    }

    /**
     * The frame on the whole window: as large as it fits, centred, black bars; nearest pixels at a whole scale, smoothed
     * otherwise. The mouse goes back through {@link #view}.
     */
    private void showScaled(int bw, int bh) {
        Gdx.gl.glViewport(0, 0, bw, bh);
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        double k = Math.min(bw / (double) WIDTH, bh / (double) HEIGHT);
        int dw = (int) Math.round(WIDTH * k), dh = (int) Math.round(HEIGHT * k);
        Texture t = frame.getColorBufferTexture();
        Texture.TextureFilter f = Math.abs(k - Math.rint(k)) < 1e-6 ? Texture.TextureFilter.Nearest : Texture.TextureFilter.Linear;
        t.setFilter(f, f);
        screenCamera.setToOrtho(false, bw, bh);
        batch.setProjectionMatrix(screenCamera.combined);
        batch.begin();
        // ("fullscreen there is a shadow over the whole screen: bad"): the frame copied as it is, whatever colour or
        // see-through the frame's last picture left on the batch (a locked hero's card at 30% darkened it all)
        batch.setPackedColor(Color.WHITE_FLOAT_BITS);
        batch.disableBlending();
        // The frame buffer's first row is the frame's bottom: v from 0 at the bottom to 1 at the top
        batch.draw(t, (bw - dw) / 2f, (bh - dh) / 2f, dw, dh, 0, 0, 1, 1);
        batch.end();
        batch.enableBlending();
    }

    /**
     * The view's pixel under a point of the window (the window's own units, as the mouse gives them): the frame's scale and
     * black bars taken out.
     */
    static int[] view(int x, int y) {
        int w = Math.max(1, Gdx.graphics.getWidth()), h = Math.max(1, Gdx.graphics.getHeight());
        double k = Math.min(w / (double) WIDTH, h / (double) HEIGHT);
        double ox = (w - WIDTH * k) / 2, oy = (h - HEIGHT * k) / 2;
        return new int[]{(int) Math.round((x - ox) / k), (int) Math.round((y - oy) / k)};
    }

    /** F11 and -Djn.fullscreen: the whole screen the window is on, at its own mode (no mode change), or back to the window. */
    private void setFullscreen(boolean full) {
        if (full) {
            com.badlogic.gdx.Graphics.DisplayMode m = Gdx.graphics.getDisplayMode(Gdx.graphics.getMonitor());
            if (Gdx.graphics.setFullscreenMode(m)) {
                System.out.println("[WINDOW] fullscreen " + m.width + "x" + m.height);
            }
        } else if (Gdx.graphics.setWindowedMode(WIDTH, HEIGHT)) {
            System.out.println("[WINDOW] windowed " + WIDTH + "x" + HEIGHT);
        }
    }

    @Override
    public void dispose() {
        // Window closed: during a run, an adventure is saved to continue later, other modes keep their rewards. First, so
        // that nothing below can lose it
        if (!quitting) {
            app.onWindowClosing();
        }
        SaveData.finishWriting();
        input.dispose();
        music.stop();
        batch.dispose();
        fonts.dispose();
        art.dispose();
        pages.dispose();
        coarse.dispose();
        if (frame != null) {
            frame.dispose();
        }
    }

    // ------------------------------------------------------------------ the shared game on libGDX

    /** The shared game with libGDX's part: the window, its frame times and pictures. */
    private final class Game extends App {

        Game() {
            super(GdxGame.this.input, GdxGame.this.input.mouse);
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
            setFullscreen(!Gdx.graphics.isFullscreen());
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
            ByteBuffer px = flipped.getPixels();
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
            return "pages=" + pages.count() + " sprites=" + art.count() + " ownTextures=" + art.ownTextures() + " calls="
                    + batch.renderCalls;
        }
    }
}
