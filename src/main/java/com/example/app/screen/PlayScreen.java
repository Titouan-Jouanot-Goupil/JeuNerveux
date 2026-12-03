package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.AdventureMode;
import com.example.app.game.GameMode;
import com.example.app.game.Hud;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.handler.Keybinds.Action;
import com.example.app.ui.Gui;

import java.awt.*;

/** A run in progress: the world, its HUD, the hero panel, the bestiary and the pause menu. */
public class PlayScreen implements Screen {

    private final GameCanvas gc;
    public final World world;
    private boolean paused;
    private boolean heroPanel;
    private boolean bestiary;
    private final ControlsPanel controls = new ControlsPanel();

    public PlayScreen(GameCanvas gc, GameMode mode) {
        this.gc = gc;
        world = new World(gc, mode);
        world.start();
    }

    @Override
    public void update(double dt) {
        if (!controls.isOpen()) {
            // Escape or the Pause keys: close the open panel, else pause / resume
            if (gc.keyH.backPressed() && !world.ending) {
                if (heroPanel || bestiary) {
                    heroPanel = false;
                    bestiary = false;
                } else {
                    paused = !paused;
                }
            }
            boolean canOpen = !paused && !world.ending && world.player != null;
            if (gc.keyH.isPressed(Action.HEROES) && (canOpen || heroPanel)) {
                heroPanel = !heroPanel;
                bestiary = false;
            }
            if (gc.keyH.isPressed(Action.BESTIARY) && (canOpen || bestiary)) {
                bestiary = !bestiary;
                heroPanel = false;
            }
            if (gc.keyH.isPressed(Action.MAP)) {
                world.minimap.cycle();
            }
        }
        world.paused = paused || heroPanel || bestiary;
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
        if (bestiary) {
            BestiaryPanel.draw(gc, g2, world);
        }

        if (paused && controls.isOpen()) {
            controls.draw(gc, g2);
        } else if (paused) {
            Gui.dim(g2, gc.screenWidth, gc.screenHeight, 140);
            Gui.panel(g2, cx - 170, 110, 340, 356);
            Gui.textCentered(g2, "Paused", cx, 160, Gui.H1, Gui.GOLD);
            if (Gui.button(gc, g2, cx - 130, 190, 260, 44, "Resume", true)) {
                paused = false;
            }
            boolean canSave = world.mode.canSaveRun() && world.player != null && !world.player.dead;
            if (canSave) {
                // Adventure: the run is kept in the save slot and continues from here next time
                if (Gui.button(gc, g2, cx - 130, 246, 260, 44, "Save and quit", true)) {
                    world.mode.saveRun();
                    gc.setScreen(new SaveSlotsScreen(gc));
                }
            } else if (Gui.button(gc, g2, cx - 130, 246, 260, 44, "Quit to title", true)) {
                world.commitRun();
                gc.showTitle();
            }
            if (Gui.button(gc, g2, cx - 130, 302, 260, 44, "Controls", true)) {
                controls.open();
            }
            if (world.mode instanceof AdventureMode adv && adv.canEndCycle()) {
                // The Ember Dragon fell during this run: ending it starts the next cycle
                int next = SaveData.get().cycle + 2;
                if (Gui.button(gc, g2, cx - 130, 358, 260, 44, "End run (start cycle " + next + ")", world.player != null)) {
                    paused = false;
                    adv.endCycleRun();
                }
            } else if (Gui.button(gc, g2, cx - 130, 358, 260, 44, "Abandon run", world.player != null)) {
                paused = false;
                world.endRun(false, "Run abandoned");
            }
            Gui.textCentered(g2, "Resume: Esc / " + Keybinds.describe(Action.PAUSE) + "   Dash: " + Keybinds.describe(Action.DASH),
                    cx, 438, Gui.SMALL, Gui.MUTED);
        }
    }
}
