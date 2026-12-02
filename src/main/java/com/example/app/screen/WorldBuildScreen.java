package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.AdventureMode;
import com.example.app.ui.Gui;
import com.example.app.world.WorldStore;

import java.awt.*;
import java.util.ArrayList;

/**
 * Shown the first time the adventure starts (or after maps/world.png changed): the world is built from the
 * picture in a background thread, then the adventure begins.
 */
public class WorldBuildScreen implements Screen {

    private final GameCanvas gc;
    private volatile String step = "Preparing";
    private volatile double fraction;
    private volatile boolean done;
    private volatile String error;
    private double time;

    public WorldBuildScreen(GameCanvas gc) {
        this.gc = gc;
        Thread t = new Thread(() -> {
            try {
                WorldStore.buildWorld((what, f) -> {
                    step = what;
                    fraction = f;
                }, new ArrayList<>());
                done = true;
            } catch (Exception e) {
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
            gc.startRun(new AdventureMode());
        }
    }

    @Override
    public void draw(Graphics2D g2) {
        int w = gc.screenWidth, h = gc.screenHeight;
        g2.setPaint(new GradientPaint(0, 0, new Color(20, 26, 40), 0, h, new Color(40, 30, 24)));
        g2.fillRect(0, 0, w, h);
        Gui.textCentered(g2, "Building the world", w / 2, h / 2 - 60, Gui.H1, Gui.GOLD);
        if (error != null) {
            Gui.textCentered(g2, "The world could not be built:", w / 2, h / 2, Gui.BODY, new Color(255, 120, 110));
            Gui.textCentered(g2, error, w / 2, h / 2 + 24, Gui.SMALL, Gui.TEXT);
            if (Gui.button(gc, g2, w / 2 - 100, h / 2 + 60, 200, 40, "Back", true)) {
                gc.showTitle();
            }
            return;
        }
        Gui.textCentered(g2, step + "...", w / 2, h / 2 - 20, Gui.BODY, Gui.TEXT);
        Gui.bar(g2, w / 2 - 200, h / 2, 400, 18, fraction, Gui.GOLD, new Color(40, 40, 50, 220));
        Gui.textCentered(g2, "Only the first time (or when maps/world.png changes).", w / 2, h / 2 + 50, Gui.SMALL, Gui.MUTED);
        int dots = (int) (time * 3) % 4;
        Gui.textCentered(g2, ".".repeat(dots), w / 2, h / 2 + 80, Gui.H2, Gui.MUTED);
    }
}
