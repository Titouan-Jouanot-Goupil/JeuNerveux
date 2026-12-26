package com.example.app.gdx;

import android.content.pm.ApplicationInfo;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.view.View;
import android.view.WindowManager;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.example.app.core.Pixels;
import com.example.app.debug.CrashFile;
import com.example.app.debug.LogCapture;

import java.util.List;

/** The game on an Android phone or tablet: the whole screen, on its side, played with the fingers. */
public final class AndroidMain extends AndroidApplication {
    private static final String IN_ADVENTURE = "inAdventure";

    private GdxGame game;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // The saves go in the app's own folder: no permission to ask, and they leave with the app
        System.setProperty("user.home", getFilesDir().getPath());
        takeOptions();
        LogCapture.install();
        keepLastError();
        Pixels.png = new GdxPng();
        wantSixtyPictures();

        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        config.useAccelerometer = false;
        config.useCompass = false;
        config.useImmersiveMode = true;
        config.useWakelock = true;
        // A state: Android ended the game while the player was away, who comes back to where they were
        game = new GdxGame(new GdxTouch(), state != null && state.getBoolean(IN_ADVENTURE), LastEnd.told(this));
        View picture = initializeForView(game, config);
        setContentView(picture);
        keepEdges(picture);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean(IN_ADVENTURE, game.inAdventure());
    }

    /** An error nobody took closes the app without a word, on any thread: the next start tells it. */
    private static void keepLastError() {
        Thread.UncaughtExceptionHandler android = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            CrashFile.write(error);
            CrashFile.tellNextTime();
            android.uncaughtException(thread, error);
        });
    }

    /** The options for tests (-Djn.* on a computer), given by "adb shell am start --es jn.play adventure": in a build for tests only. */
    private void takeOptions() {
        Bundle extras = getIntent().getExtras();
        if (extras == null || (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) == 0) {
            return;
        }
        for (String name : extras.keySet()) {
            if (name.startsWith("jn.")) {
                System.setProperty(name, String.valueOf(extras.getString(name)));
            }
        }
    }

    /** The game makes 60 pictures a second: a screen that can do more is asked for no more, which spares the battery. */
    private void wantSixtyPictures() {
        Display display = getWindowManager().getDefaultDisplay();
        Display.Mode now = display.getMode();
        for (Display.Mode m : display.getSupportedModes()) {
            if (m.getPhysicalWidth() == now.getPhysicalWidth() && m.getPhysicalHeight() == now.getPhysicalHeight()
                    && Math.round(m.getRefreshRate()) == 60) {
                WindowManager.LayoutParams window = getWindow().getAttributes();
                window.preferredDisplayModeId = m.getModeId();
                getWindow().setAttributes(window);
            }
        }
    }

    /** The stick is by the left edge: a finger that slides there moves the shaman, it does not leave the game. */
    private static void keepEdges(View game) {
        if (Build.VERSION.SDK_INT >= 29) {
            game.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                    v.setSystemGestureExclusionRects(List.of(new Rect(0, 0, r - l, b - t))));
        }
    }

    /** Android may keep the program of a closed game and start the next one in it: what the rules remember would still be there. */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        System.exit(0);
    }
}
