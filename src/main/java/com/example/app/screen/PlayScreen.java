package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.GameMode;
import com.example.app.game.World;
import com.example.app.ui.Gui;

import java.awt.*;
import java.awt.event.KeyEvent;

/** A run in progress: the world, its HUD and the pause menu. */
public class PlayScreen implements Screen {

    private final GameCanvas gc;
    public final World world;
    private boolean paused;

    public PlayScreen(GameCanvas gc, GameMode mode) {
        this.gc = gc;
        world = new World(gc, mode);
        world.start();
    }

    @Override
    public void update(double dt) {
        if (gc.keyH.isPressed(KeyEvent.VK_ESCAPE)) {
            paused = !paused;
        }
        world.paused = paused;
        world.update(dt);
    }

    @Override
    public void draw(Graphics2D g2) {
        world.draw(g2);
        world.mode.drawHud(g2);

        if (paused) {
            Gui.dim(g2, gc.screenWidth, gc.screenHeight, 140);
            int cx = gc.screenWidth / 2;
            Gui.panel(g2, cx - 170, 150, 340, 230);
            Gui.textCentered(g2, "Paused", cx, 200, Gui.H1, Gui.GOLD);
            if (Gui.button(gc, g2, cx - 130, 230, 260, 44, "Resume", true)) {
                paused = false;
            }
            if (Gui.button(gc, g2, cx - 130, 290, 260, 44, "Back to title", true)) {
                gc.showTitle();
            }
        }
    }
}
