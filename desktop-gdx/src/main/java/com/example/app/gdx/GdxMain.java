package com.example.app.gdx;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.example.app.core.DevSeed;
import com.example.app.core.Pixels;
import com.example.app.debug.CrashFile;
import com.example.app.debug.LogCapture;
import com.example.app.screen.App;
import com.example.app.utils.GameVersion;

import java.nio.file.Path;

/**
 * The game on libGDX for Windows, Linux and macOS: one window of 768 x 576 that runs the core's game, and the seeded autopilot
 * with -Djn.autopilot.
 */
public final class GdxMain {
    /** The window's icon at the sizes of a title bar and a taskbar, drawn by tools.AppIcon. */
    static final String[] ICONS = {"icon/16.png", "icon/32.png", "icon/48.png", "icon/128.png"};

    private GdxMain() {
    }

    public static void main(String[] args) {
        LogCapture.install();     // the debug panel's log
        DevSeed.install();     // -Djn.seed: replayable bench runs
        Pixels.png = new GdxPng();   // the rules' PNG files (libGDX's, no AWT)

        // macOS lets a window live only on the process's first thread: started without -XstartOnFirstThread (java -jar), GLFW's
        // macOS library for other threads, shipped with LWJGL (untested: no Mac here)
        if (System.getProperty("os.name", "").toLowerCase().contains("mac")
                && !"1".equals(System.getenv("JAVA_STARTED_ON_FIRST_THREAD_" + ProcessHandle.current().pid()))) {
            Lwjgl3ApplicationConfiguration.useGlfwAsync();
        }
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle(GameVersion.NAME);
        config.setWindowIcon(ICONS);
        config.setWindowedMode(GdxView.WIDTH, GdxView.HEIGHT);
        config.setResizable(false);
        config.useVsync(false);
        // 60 frames a second, or -Djn.fps=N in development (0: no cap, the fps bench)
        config.setForegroundFPS(App.FRAME_CAP);
        config.setIdleFPS(App.FRAME_CAP);
        config.setPauseWhenLostFocus(false);
        config.setPauseWhenMinimized(false);
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> CrashFile.write(e));     // a background thread's error
        try {
            new Lwjgl3Application(new GdxGame(new DesktopInput()), config);     // returns once the window is closed
        } catch (RuntimeException | Error e) {
            Path details = CrashFile.write(e);       // no window (OpenGL missing) or an error of its own
            if (!Boolean.getBoolean("jn.dev") && System.getProperty("jn.autopilot") == null) {
                NoWindow.tell(details);       // it waits for the player: a scripted run ends at once
            }
            System.exit(1);
        }
        System.exit(0);       // the world's background loader may still be running
    }
}
