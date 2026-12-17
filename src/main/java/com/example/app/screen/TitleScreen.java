package com.example.app.screen;

import com.example.app.game.WorldRenderer;
import com.example.app.GameCanvas;
import com.example.app.game.AdventureMode;
import com.example.app.game.TitleMode;
import com.example.app.game.World;
import com.example.app.ui.Gui;

import com.example.app.handler.Keybinds;

import java.awt.*;

public class TitleScreen implements Screen {

    private final GameCanvas gc;
    private final World world;
    private final ControlsPanel controls = new ControlsPanel();
    private boolean achievements;

    public TitleScreen(GameCanvas gc) {
        this.gc = gc;
        world = new World(gc, new TitleMode());
        world.start();
    }

    @Override
    public void update(double dt) {
        com.example.app.debug.DevMode.checkSecret(gc);
        com.example.app.debug.DevMode.noticeTimer = Math.max(0, com.example.app.debug.DevMode.noticeTimer - dt);
        world.update(dt);
        if (achievements && gc.keyH.backPressed()) {
            achievements = false;
        }
    }

    @Override
    public void draw(Graphics2D g2) {
        WorldRenderer.draw(world, g2);
        // The controls and the achievements are see-through (4.20.32, #36): the title's texts are not drawn under them
        if (controls.isOpen()) {
            controls.draw(gc, g2);
            return;
        }
        if (achievements) {
            achievements = AchievementsPanel.draw(gc, g2);
            return;
        }
        Gui.dim(g2, gc.screenWidth, gc.screenHeight, 110);

        int cx = gc.screenWidth / 2;
        Gui.textCentered(g2, "JeuNerveux", cx, 120, Gui.TITLE, Gui.GOLD);
        Gui.textCentered(g2, "Tame the wild. Lead the pack.", cx, 158, Gui.BODY, Gui.TEXT);
        if (com.example.app.debug.DevMode.noticeTimer > 0) {
            Gui.textCentered(g2, "Debug mode unlocked: F12 panel, F10 overlays (this session)", cx, 190, Gui.BODY_BOLD, new Color(120, 230, 140));
        }
        if (!gc.editorMode) Gui.textCentered(g2, "Move " + Keybinds.first(Keybinds.Action.UP) + Keybinds.first(Keybinds.Action.LEFT) + Keybinds.first(Keybinds.Action.DOWN) + Keybinds.first(Keybinds.Action.RIGHT) + "   Dash " + Keybinds.first(Keybinds.Action.DASH) + "   Abilities " + Keybinds.first(Keybinds.Action.RALLY) + "-" + Keybinds.first(Keybinds.Action.SPIRIT_BOLT) + "   Heroes " + Keybinds.first(Keybinds.Action.HEROES) + "   Bestiary " + Keybinds.first(Keybinds.Action.BESTIARY) + "   Map " + Keybinds.first(Keybinds.Action.MAP) + "   Music " + Keybinds.first(Keybinds.Action.MUSIC), cx, gc.screenHeight - 44, Gui.SMALL, Gui.MUTED);
        com.example.app.game.Records records = com.example.app.game.Records.get();
        if (records.endlessRuns > 0 || records.endlessBestScore > 0) {
            Gui.text(g2, "Endless best " + records.endlessBestScore + " (wave " + records.endlessBestWave + ")", 16, gc.screenHeight - 16, Gui.SMALL, Gui.MUTED);
        }
        String version = "v" + com.example.app.utils.GameVersion.get();
        Gui.text(g2, version, gc.screenWidth - 16 - g2.getFontMetrics(Gui.SMALL).stringWidth(version), gc.screenHeight - 16, Gui.SMALL, Gui.MUTED);

        int bw = 280, bh = 46, x = cx - bw / 2, y = 200;
        if (Gui.button(gc, g2, x, y, bw, bh, "Adventure", true)) {
            gc.setScreen(new SaveSlotsScreen(gc));
        }
        y += bh + 14;
        if (Gui.button(gc, g2, x, y, bw, bh, "Endless Survival", true)) {
            gc.startRun(new com.example.app.game.EndlessMode());
        }
        y += bh + 14;
        if (gc.editorMode) {
            if (Gui.button(gc, g2, x, y, bw, 36, "Editor : draw the map", true)) {
                gc.openMapDrawer();
            }
            y += 44;
            if (Gui.button(gc, g2, x, y, bw, 36, "Editor : load a map", true)) {
                gc.openMapLoader();
            }
            y += 44;
            if (Gui.button(gc, g2, x, y, bw, 36, "Editor : create a map", true)) {
                gc.openMapCreator();
            }
            y += 50;
        }
        if (Gui.button(gc, g2, x, y, bw, bh, "Controls", true)) {
            controls.open();
        }
        y += bh + 14;
        if (Gui.button(gc, g2, x, y, bw, bh, "Achievements (" + com.example.app.game.Achievements.get().count() + "/" + com.example.app.game.Achievements.Id.values().length + ")", true)) {
            achievements = true;
        }
        y += bh + 14;
        if (Gui.button(gc, g2, x, y, bw, bh, "Quit", true)) {
            System.exit(0);
        }
    }
}
