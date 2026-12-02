package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.GameMode;
import com.example.app.game.Hud;
import com.example.app.game.World;
import com.example.app.ui.Gui;

import java.awt.*;
import java.awt.event.KeyEvent;

/** A run in progress: the world, its HUD and the pause menu. */
public class PlayScreen implements Screen {

    private final GameCanvas gc;
    public final World world;
    private boolean paused;
    private boolean heroPanel;

    public PlayScreen(GameCanvas gc, GameMode mode) {
        this.gc = gc;
        world = new World(gc, mode);
        world.start();
    }

    @Override
    public void update(double dt) {
        if (gc.keyH.isPressed(KeyEvent.VK_ESCAPE) && !world.ending) {
            if (heroPanel) {
                heroPanel = false;
            } else {
                paused = !paused;
            }
        }
        if (gc.keyH.isPressed(KeyEvent.VK_H) && !paused && !world.ending && world.player != null) {
            heroPanel = !heroPanel;
        }
        if (gc.keyH.isPressed(KeyEvent.VK_M)) {
            world.minimap.cycle();
        }
        world.paused = paused || heroPanel;
        world.update(dt);
    }

    @Override
    public void draw(Graphics2D g2) {
        world.draw(g2);
        if (world.mode.showHud()) {
            Hud.draw(g2, world);
        }
        world.mode.drawHud(g2);

        int cx = gc.screenWidth / 2;
        if (world.ending) {
            Gui.textCentered(g2, world.endTitle, cx, gc.screenHeight / 2 - 40, Gui.TITLE,
                    world.victory ? Gui.GOLD : new Color(235, 90, 80));
        }

        if (heroPanel) {
            HeroPanel.draw(gc, g2, world);
        }

        if (paused) {
            Gui.dim(g2, gc.screenWidth, gc.screenHeight, 140);
            Gui.panel(g2, cx - 170, 130, 340, 300);
            Gui.textCentered(g2, "Paused", cx, 180, Gui.H1, Gui.GOLD);
            if (Gui.button(gc, g2, cx - 130, 210, 260, 44, "Resume", true)) {
                paused = false;
            }
            boolean canSave = world.mode.canSaveRun() && world.player != null && !world.player.dead;
            if (canSave) {
                // Adventure: the run is kept in the save slot and continues from here next time
                if (Gui.button(gc, g2, cx - 130, 266, 260, 44, "Save and quit", true)) {
                    world.mode.saveRun();
                    gc.setScreen(new SaveSlotsScreen(gc));
                }
            } else if (Gui.button(gc, g2, cx - 130, 266, 260, 44, "Quit to title", true)) {
                world.commitRun();
                gc.showTitle();
            }
            if (Gui.button(gc, g2, cx - 130, 322, 260, 44, "Abandon run", world.player != null)) {
                paused = false;
                world.endRun(false, "Run abandoned");
            }
            Gui.textCentered(g2, "Move: ZQSD / WASD / arrows   Dash: Space", cx, 400, Gui.SMALL, Gui.MUTED);
        }
    }
}
