package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AdventureMode;
import com.example.app.game.RunStats;
import com.example.app.game.SaveData;
import com.example.app.game.Shown;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;

/** The pause menu of a run: resume, save and quit, controls, achievements, end the run. */
final class PauseMenu {

    private static final int BUTTON_H = 44, STEP = 56, WIDTH = 260;

    private final App app;
    private final PlayScreen run;
    private final World world;
    private final ControlsPanel controls = new ControlsPanel();
    /** "Save and quit" could not write the save: the button now quits without it. */
    private boolean saveFailed;

    PauseMenu(App app, PlayScreen run) {
        this.app = app;
        this.run = run;
        this.world = run.world;
    }

    /** Its keys are the ones being chosen, not the game's. */
    boolean controlsOpen() {
        return controls.isOpen();
    }

    void closed() {
        saveFailed = false;
    }

    /** In the middle of the first `width` pixels of the screen: the debug panel may be open beside it. */
    void draw(Gfx g, int width) {
        if (controls.isOpen()) {
            controls.draw(app, g);
            return;
        }
        boolean rivals = run.hasLeaderboard() && Shown.is("show.pause_leaderboard", world), time = Shown.is("show.pause_time", world);
        AdventureMode adventure = world.mode instanceof AdventureMode a ? a : null;
        int cx = width / 2, x = cx - WIDTH / 2, timeH = adventure != null && time ? 22 : 0;
        boolean keys = Shown.is("show.pause_keys", world);
        Ui.panel(g, cx - 170, 110, 340, (rivals ? 412 : 356) + timeH - (keys ? 0 : 24), Ui.PANEL_SEE);
        Ui.textCentered(g, "Paused", cx, 160, TextStyle.H1, Ui.GOLD);
        int y = 190;
        button(g, x, y, WIDTH, "Resume", true, run::closeMenu);
        y += STEP;
        if (saveFailed) {
            Ui.textCentered(g, "The game could not be saved: is the disk full?", cx, 184, TextStyle.SMALL_BOLD, Rgb.of(235, 90, 80));
        }
        if (world.mode.canSaveRun() && world.player != null && !world.player.dead) {
            button(g, x, y, WIDTH, saveFailed ? "Quit without saving" : "Save and quit", true, this::saveAndQuit);
        } else {
            button(g, x, y, WIDTH, "Quit to title", true, () -> {
                world.commitRun();
                app.showTitle();
            });
        }
        y += STEP;
        boolean achievements = run.hasAchievements();
        button(g, x, y, achievements ? 108 : WIDTH, "Controls", true, controls::open);
        if (achievements) {
            button(g, x + 114, y, 146, "Achievements", true, run::showAchievements);
        }
        y += STEP;
        if (adventure != null && adventure.canEndCycle()) {
            // The Ember Dragon fell during this run: ending it starts the next cycle
            button(g, x, y, WIDTH, "End run (start cycle " + (SaveData.get().cycle + 2) + ")", world.player != null, () -> {
                run.closeMenu();
                adventure.endCycleRun();
            });
        } else {
            button(g, x, y, WIDTH, "Abandon run", world.player != null, () -> {
                run.closeMenu();
                world.endRun(false, "Run abandoned");
            });
        }
        y += STEP;
        if (rivals) {
            button(g, x, y, WIDTH, "Rival shamans [" + Keybinds.first(Action.LEADERBOARD) + "]", true, run::showLeaderboard);
            y += STEP;
        }
        y += 24;
        if (timeH > 0) {
            Ui.textCentered(g, "Time played in this save: " + RunStats.formatDuration(adventure.totalPlayTime()), cx, y,
                    TextStyle.SMALL_BOLD, Ui.TEXT);
            y += timeH;
        }
        if (keys) {
            Ui.textCentered(g, "Resume: Esc / " + Keybinds.describe(Action.PAUSE) + "   Dash: " + Keybinds.describe(Action.DASH), cx,
                    y, TextStyle.SMALL, Ui.MUTED);
        }
    }

    private void button(Gfx g, int x, int y, int w, String label, boolean enabled, Runnable does) {
        Ui.button(g, app.keyH, x, y, w, BUTTON_H, label, enabled, does);
    }

    /** Adventure: the run is kept in the save slot and continues from here next time. */
    private void saveAndQuit() {
        if (!saveFailed) {
            world.mode.saveRun();
        }
        if (saveFailed || !SaveData.writeFailed()) {
            app.setScreen(new SaveSlotsScreen(app));
        }
        saveFailed = SaveData.writeFailed();
    }
}
