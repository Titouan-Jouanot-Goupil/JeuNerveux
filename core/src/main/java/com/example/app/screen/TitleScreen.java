package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.game.WorldRenderer;
import com.example.app.game.AdventureMode;
import com.example.app.game.TitleMode;
import com.example.app.game.World;

import com.example.app.handler.Keybinds;


public class TitleScreen implements Screen {

    private final App gc;
    private final World world;

    @Override
    public World world() {
        return world;
    }

    private final ControlsPanel controls = new ControlsPanel();
    private boolean achievements;

    public TitleScreen(App gc) {
        this.gc = gc;
        world = new World(gc.host, new TitleMode());
        world.start();
    }

    @Override
    public void update(double dt) {
        com.example.app.debug.DevKeys.checkSecret(gc);
        com.example.app.debug.DevMode.noticeTimer = Math.max(0, com.example.app.debug.DevMode.noticeTimer - dt);
        world.update(dt);
        if (achievements && gc.keyH.backPressed()) {
            achievements = false;
        }
    }

    @Override
    public void draw(Gfx g) {
        WorldRenderer.draw(world, g);
        // The controls and the achievements are see-through (4.20.32, #36): the title's texts are not drawn under them
        if (controls.isOpen()) {
            controls.draw(gc, g);
            return;
        }
        if (achievements) {
            achievements = AchievementsPanel.draw(gc, g);
            return;
        }
        Ui.dim(g, gc.screenWidth, gc.screenHeight, 110);

        int cx = gc.screenWidth / 2;
        Ui.textCentered(g, "JeuNerveux", cx, 120, TextStyle.TITLE, Ui.GOLD);
        Ui.textCentered(g, "Tame the wild. Lead the pack.", cx, 158, TextStyle.BODY, Ui.TEXT);
        if (com.example.app.debug.DevMode.noticeTimer > 0) {
            Ui.textCentered(g, "Debug mode unlocked: F12 panel, F10 overlays (this session)", cx, 190, TextStyle.BODY_BOLD, Rgb.of(120, 230, 140));
        }
        if (!gc.editorMode) Ui.textCentered(g, "Move " + Keybinds.first(Action.UP) + Keybinds.first(Action.LEFT) + Keybinds.first(Action.DOWN) + Keybinds.first(Action.RIGHT) + "   Dash " + Keybinds.first(Action.DASH) + "   Abilities " + Keybinds.first(Action.RALLY) + "-" + Keybinds.first(Action.SPIRIT_BOLT) + "   Heroes " + Keybinds.first(Action.HEROES) + "   Bestiary " + Keybinds.first(Action.BESTIARY) + "   Map " + Keybinds.first(Action.MAP) + "   Music " + Keybinds.first(Action.MUSIC), cx, gc.screenHeight - 44, TextStyle.SMALL, Ui.MUTED);
        com.example.app.game.Records records = com.example.app.game.Records.get();
        if (records.endlessRuns > 0 || records.endlessBestScore > 0) {
            Ui.text(g, "Endless best " + records.endlessBestScore + " (wave " + records.endlessBestWave + ")", 16, gc.screenHeight - 16, TextStyle.SMALL, Ui.MUTED);
        }
        String version = "v" + com.example.app.utils.GameVersion.get();
        Ui.text(g, version, gc.screenWidth - 16 - g.stringWidth(TextStyle.SMALL, version), gc.screenHeight - 16, TextStyle.SMALL, Ui.MUTED);

        // Every button in the same font (5.2.8, the user, #50: "The font size used in the main menu should be the same everywhere"):
        // wide enough for the widest label in Ui.button's font for a button 40 high or more. 280 fits them all on the desktop;
        // libGDX's pixel font is wider, where a label that did not fit got a smaller font. The achievements' label is measured
        // full, so the buttons keep their width as the count grows
        int total = com.example.app.game.Achievements.Id.values().length, widest = 0;
        for (String label : new String[]{"Adventure", "Endless Survival", "Controls", "Achievements (" + total + "/" + total + ")", "Quit"}) {
            widest = Math.max(widest, g.stringWidth(TextStyle.H2, label));
        }
        int bw = Math.max(280, widest + 24), bh = 46, x = cx - bw / 2, y = 200;
        if (Ui.button(g, gc.keyH, x, y, bw, bh, "Adventure", true)) {
            gc.setScreen(new SaveSlotsScreen(gc));
        }
        y += bh + 14;
        if (Ui.button(g, gc.keyH, x, y, bw, bh, "Endless Survival", true)) {
            gc.startRun(new com.example.app.game.EndlessMode());
        }
        y += bh + 14;
        if (gc.editorMode) {
            if (Ui.button(g, gc.keyH, x, y, bw, 36, "Editor : draw the map", true)) {
                gc.openMapDrawer();
            }
            y += 44;
            if (Ui.button(g, gc.keyH, x, y, bw, 36, "Editor : load a map", true)) {
                gc.openMapLoader();
            }
            y += 44;
            if (Ui.button(g, gc.keyH, x, y, bw, 36, "Editor : create a map", true)) {
                gc.openMapCreator();
            }
            y += 50;
        }
        if (Ui.button(g, gc.keyH, x, y, bw, bh, "Controls", true)) {
            controls.open();
        }
        y += bh + 14;
        if (Ui.button(g, gc.keyH, x, y, bw, bh, "Achievements (" + com.example.app.game.Achievements.get().count() + "/" + com.example.app.game.Achievements.Id.values().length + ")", true)) {
            achievements = true;
        }
        y += bh + 14;
        if (Ui.button(g, gc.keyH, x, y, bw, bh, "Quit", true)) {
            gc.quit();
        }
    }
}
