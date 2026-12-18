package com.example.app.gdx;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;

/**
 * The game on libGDX for Windows, Linux and macOS (5.2.0, port to every platform, step 2, FEATURE-PHONE.md): one window of
 * 768 x 576 that runs the core's world, drawn by the same renderers as the Swing game. No menus yet: the title world,
 * then an Adventure run of the current save slot (Enter), or the seeded bench run with -Djn.autopilot (like the Swing game).
 */
public final class GdxMain {
    private GdxMain() {
    }

    public static void main(String[] args) {
        // The desktop's sprite makers (Java2D, until the sprite atlas) work without a window: no AWT window system next
        // to OpenGL's (needed on macOS, harmless elsewhere)
        System.setProperty("java.awt.headless", "true");
        com.example.app.debug.DevSeed.install();     // -Djn.seed (development): replayable bench runs
        com.example.app.core.Pixels.png = new com.example.app.ui.AwtPng();   // the rules' PNG files

        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("JeuNerveux");
        config.setWindowedMode(GdxGame.WIDTH, GdxGame.HEIGHT);
        config.setResizable(false);
        config.useVsync(false);
        // 60 frames a second, or -Djn.fps=N in development (0: no cap, the fps bench), like the Swing game
        config.setForegroundFPS(GdxGame.FRAME_CAP);
        config.setIdleFPS(GdxGame.FRAME_CAP);
        config.setPauseWhenLostFocus(false);
        config.setPauseWhenMinimized(false);
        new Lwjgl3Application(new GdxGame(), config);     // returns once the window is closed
        System.exit(0);       // the world's background loader may still be running
    }
}
