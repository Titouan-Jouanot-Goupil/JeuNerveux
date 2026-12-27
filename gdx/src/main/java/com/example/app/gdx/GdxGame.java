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
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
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
import com.example.app.music.Player;
import com.example.app.music.Track;
import com.example.app.screen.App;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Path;

/**
 * The libGDX game. It runs the shared {@link App}: every frame does fixed steps of 1/60 s (as many as the clock asks: {@link Pace}; or
 * -Djn.speed=N in development), then one picture drawn with OpenGL.
 */
final class GdxGame extends ApplicationAdapter {
    private static final int WIDTH = GdxView.WIDTH, HEIGHT = GdxView.HEIGHT;

    private PolygonSpriteBatch batch;
    private ShaderProgram shader;
    private OrthographicCamera camera;
    /** Fullscreen, a larger window or a phone: the frame drawn at the game's size, then scaled to fit with black bars. */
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
    private final GdxInput input;
    private final Player music = new Player(GdxMusic::new);
    /** The music asked for last: heard again when a phone's player comes back. */
    private Track heard;
    private Game app;
    private final boolean goOn;
    private final String news;
    /** quit(): the window closes with no save of the run. */
    private boolean quitting;
    /** The window covers the whole screen ({@link #setFullscreen}). */
    private boolean fullscreen;
    /** The lines shown once an error has stopped the game ({@link #stopped}), or null. */
    private String[] crash;

    private int fps, frames;
    private long fpsTimer;
    private double frameWorst, lastWorstMs;

    GdxGame(GdxInput input) {
        this(input, false, null);
    }

    /**
     * @param goOn back to the adventure, paused: the system ended the game while the player was away
     * @param news what the title tells of how the game ended last time, or null
     */
    GdxGame(GdxInput input, boolean goOn, String news) {
        this.input = input;
        this.goOn = goOn;
        this.news = news;
    }

    @Override
    public void create() {
        makePictures();
        app = new Game();
        input.listen(app);
        app.start();
        app.news = news;
        if (goOn) {
            app.goOn();
        }
        if (Boolean.getBoolean("jn.fullscreen")) {
            setFullscreen(true);
        }
        fpsTimer = System.nanoTime();
    }

    /** What the graphics card holds: the pictures, the letters and what draws them. */
    private void makePictures() {
        shader = GdxShader.make();
        batch = new PolygonSpriteBatch(8191, shader);
        frame = null;
        camera = new OrthographicCamera();
        camera.setToOrtho(true, WIDTH, HEIGHT);
        pages = new GdxPages();
        art = new GdxArt(pages);
        LiveArt.platform(art);     // debug mode: a species' new looks swapped in
        fonts = new GdxFonts(pages, input.touch ? 1.5f : 1, detail());
        coarse = new GdxCoarse(batch, this::onFrame);
        gfx = new GdxGfx(batch, pages, art, new GdxTiles(art), fonts, coarse, detail());
    }

    private void dropPictures() {
        pages.dispose();
        art.dispose();
        fonts.dispose();
        coarse.dispose();
        batch.dispose();
        shader.dispose();
        if (frame != null) {
            frame.dispose();
        }
    }

    // ------------------------------------------------------------------ loop

    @Override
    public void render() {
        if (pages.lost()) {
            orStop(() -> {
                dropPictures();
                makePictures();
                app.picturesLost();
            });
        }
        if (crash != null) {
            drawCrash();
            return;
        }
        if (tooSoon(System.nanoTime())) {
            showScaled(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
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

    /** A phone's screen asks for as many pictures as it can show, where a computer's window is held to those the game makes. */
    private boolean tooSoon(long now) {
        return input.touch && frame != null && cap > 0 && pace.tooSoon(now, Gdx.graphics.getDisplayMode().refreshRate, cap);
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
        crash = input.touch ? new String[]{"The game stopped on an error", kept, "A picture of this page helps to mend it:", CrashFile.inShort(e), "",
                "Tap to close the game, then open it again."}
                : new String[]{"The game stopped on an error", kept, file == null ? "" : "Details for the developer:",
                file == null ? "" : file.getParent().toString(), file == null ? "" : file.getFileName().toString(),
                "Close the window, then start the game again."};
        input.closeOnTap();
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
            CrashFile.tellNextTime();       // not even this: the file has the first error
            Gdx.app.exit();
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

    /**
     * How many of the frame's pixels make one of the view's: a phone's screen has about twice as many, which its letters and round shapes
     * can use; a whole number, so the sprites stay sharp.
     */
    private int detail() {
        return input.touch ? 2 : 1;
    }

    private boolean scaled() {
        return detail() > 1 || Gdx.graphics.getBackBufferWidth() != WIDTH || Gdx.graphics.getBackBufferHeight() != HEIGHT;
    }

    /** What follows is drawn on the frame: the window, or the frame buffer that is then scaled. */
    private void onFrame() {
        if (scaled()) {
            if (frame == null) {
                frame = new GdxFrame(WIDTH * detail(), HEIGHT * detail());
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
     * otherwise. The mouse goes back through {@link GdxView}.
     */
    private void showScaled(int bw, int bh) {
        Gdx.gl.glViewport(0, 0, bw, bh);
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        GdxView.Place at = input.view.place(bw, bh);
        double k = at.scale() / detail();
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
        batch.draw(t, (float) at.left(), (float) (bh - at.top() - at.height()), at.width(), at.height(), 0, 0, 1, 1);
        batch.end();
        batch.enableBlending();
        drawBeside(bw, bh);
    }

    /** The buttons of a touch screen, beside the picture: in its pixels, as when nothing is enlarged. */
    private void drawBeside(int bw, int bh) {
        // Nothing beside the page about an error: what failed may be there
        if (!input.touch || crash != null) {
            return;
        }
        GdxView.Place at = input.view.unzoomed(bw, bh);
        float w = (float) (bw / at.scale()), h = (float) (bh / at.scale());
        screenCamera.setToOrtho(true, w, h);
        screenCamera.position.set(WIDTH / 2f, HEIGHT / 2f, 0);
        screenCamera.update();
        batch.setProjectionMatrix(screenCamera.combined);
        batch.begin();
        gfx.reset();
        input.drawBeside(gfx);
        batch.end();
    }

    /**
     * F11 and -Djn.fullscreen: a window without borders over the whole screen it is on, or the game's own window again. Not the system's
     * full screen, which puts the game away in the taskbar as soon as another window takes the keyboard.
     */
    private void setFullscreen(boolean full) {
        com.badlogic.gdx.Graphics.DisplayMode screen = Gdx.graphics.getDisplayMode(Gdx.graphics.getMonitor());
        int w = full ? screen.width : WIDTH, h = full ? screen.height : HEIGHT;
        Gdx.graphics.setUndecorated(full);
        if (Gdx.graphics.setWindowedMode(w, h)) {
            fullscreen = full;
            System.out.println("[WINDOW] " + (full ? "fullscreen " : "windowed ") + w + "x" + h);
        }
    }

    /** A phone's player leaves the game, perhaps for good: the system may end it at any time from now on. */
    @Override
    public void pause() {
        if (input.touch && crash == null) {
            orStop(() -> {
                input.letGo();
                music.play(null);
                app.setAside();
                SaveData.finishWriting();
            });
        }
    }

    /** Out of the frame loop an error would end the program without a word. */
    private void orStop(Runnable does) {
        try {
            does.run();
        } catch (RuntimeException | Error e) {
            stopped(e);
        }
    }

    /** An adventure is being played: where the player finds the game again if the system ends it while it is out of sight. */
    boolean inAdventure() {
        return app != null && crash == null && app.inAdventure();
    }

    /** Back in the game: the music again. */
    @Override
    public void resume() {
        if (!input.touch || crash != null) {
            return;
        }
        lastPicture = 0;
        orStop(() -> music.play(heard));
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
        music.close();
        dropPictures();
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
        protected void music(Track track) {
            heard = track;
            music.play(track);
        }

        @Override
        protected void toggleFullscreen() {
            setFullscreen(!fullscreen);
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
