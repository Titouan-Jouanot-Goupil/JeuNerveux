package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AdventureMode;
import com.example.app.world.WorldStore;

import java.util.ArrayList;

/**
 * Shown the first time the adventure starts (or after maps/world.png changed): the world is built from the
 * picture in a background thread, then the adventure begins.
 */
public class WorldBuildScreen implements Screen {

    private final App app;
    private volatile String step = "Preparing";
    private volatile double fraction;
    private volatile boolean done;
    private volatile String error;
    private double time;

    public WorldBuildScreen(App app) {
        this.app = app;
        Thread t = new Thread(() -> {
            try {
                WorldStore.buildWorld((what, f) -> {
                    step = what;
                    fraction = f;
                }, new ArrayList<>());
                done = true;
            } catch (Exception | Error e) {     // too little memory is an error: without it the screen would wait for ever
                e.printStackTrace();
                error = e.getMessage() == null ? e.toString() : e.getMessage();
            }
        }, "world-builder");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void update(double dt) {
        time += dt;
        if (done) {
            done = false;
            app.startRun(new AdventureMode());
        }
    }

    @Override
    public void draw(Gfx g) {
        int w = app.screenWidth, h = app.screenHeight;
        g.setGradient(0, 0, Rgb.of(20, 26, 40), 0, h, Rgb.of(40, 30, 24));
        g.fillRect(0, 0, w, h);
        Ui.textCentered(g, "Building the world", w / 2, h / 2 - 60, TextStyle.H1, Ui.GOLD);
        if (error != null) {
            Ui.textCentered(g, "The world could not be built:", w / 2, h / 2, TextStyle.BODY, Rgb.of(255, 120, 110));
            Ui.textCentered(g, error, w / 2, h / 2 + 24, TextStyle.SMALL, Ui.TEXT);
            if (Ui.button(g, app.keyH, w / 2 - 100, h / 2 + 60, 200, 40, "Back", true)) {
                app.showTitle();
            }
            return;
        }
        Ui.textCentered(g, step + "...", w / 2, h / 2 - 20, TextStyle.BODY, Ui.TEXT);
        Ui.bar(g, w / 2 - 200, h / 2, 400, 18, fraction, Ui.GOLD, Rgb.of(40, 40, 50, 220));
        Ui.textCentered(g, "Only the first time (or when maps/world.png changes).", w / 2, h / 2 + 50, TextStyle.SMALL, Ui.MUTED);
        int dots = (int) (time * 3) % 4;
        Ui.textCentered(g, ".".repeat(dots), w / 2, h / 2 + 80, TextStyle.H2, Ui.MUTED);
    }
}
