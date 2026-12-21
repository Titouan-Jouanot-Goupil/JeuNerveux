package com.example.app.gdx;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.example.app.debug.CrashFile;

/**
 * The game on libGDX for Windows, Linux and macOS (5.2.0, port to every platform, step 2, FEATURE-PHONE.md): one window of
 * 768 x 576 that runs the core's game, drawn by the same renderers as the Swing game: since 5.2.3 the same screens and
 * menus, and the seeded autopilot with -Djn.autopilot (the Swing game's).
 */
public final class GdxMain {
    private GdxMain() {
    }

    public static void main(String[] args) {
        com.example.app.debug.LogCapture.install();     // the debug panel's log (5.2.3)
        com.example.app.debug.DevSeed.install();     // -Djn.seed (development): replayable bench runs
        com.example.app.core.Pixels.png = new GdxPng();   // the rules' PNG files (5.2.4: libGDX's, no AWT)

        // macOS lets a window live only on the process's first thread: started without -XstartOnFirstThread (java -jar,
        // 5.2.6), GLFW's macOS library for other threads, shipped with LWJGL (untested: no Mac here)
        if (System.getProperty("os.name", "").toLowerCase().contains("mac")
                && !"1".equals(System.getenv("JAVA_STARTED_ON_FIRST_THREAD_" + ProcessHandle.current().pid()))) {
            Lwjgl3ApplicationConfiguration.useGlfwAsync();
        }
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("JeuNerveux");
        config.setWindowedMode(GdxGame.WIDTH, GdxGame.HEIGHT);
        config.setResizable(false);
        config.useVsync(false);
        // 60 frames a second, or -Djn.fps=N in development (0: no cap, the fps bench), like the Swing game
        config.setForegroundFPS(com.example.app.screen.App.FRAME_CAP);
        config.setIdleFPS(com.example.app.screen.App.FRAME_CAP);
        config.setPauseWhenLostFocus(false);
        config.setPauseWhenMinimized(false);
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> CrashFile.write(e));     // a background thread's error
        try {
            new Lwjgl3Application(new GdxGame(), config);     // returns once the window is closed
        } catch (RuntimeException | Error e) {
            CrashFile.write(e);       // no window (OpenGL missing) or an error of its own: started by a double-click, nothing else tells
            System.exit(1);
        }
        System.exit(0);       // the world's background loader may still be running
    }
}
