package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.game.Minimap;
import com.example.app.game.WorldRenderer;
import com.example.app.game.ModeHud;
import com.example.app.game.AdventureMode;
import com.example.app.game.GameMode;
import com.example.app.game.Hud;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;


/** A run in progress: the world, its HUD, the hero panel, the bestiary and the pause menu. */
public class PlayScreen implements Screen {

    private final App gc;
    public final World world;

    @Override
    public World world() {
        return world;
    }

    private boolean paused;
    /** "Save and quit" could not write the save: the button now quits without it. */
    private boolean saveFailed;
    private boolean heroPanel;
    private boolean bestiary;
    /** Merchant flock whose shop is open, or -1. */
    private int shop = -1;
    /** Rival shaman being talked to (Adventure), or null. */
    private com.example.app.game.bots.BotShaman talk;
    private boolean leaderboard;
    private boolean achievements;
    /** Camp upgrades at a camp hut (4.20.13, the user, #12). */
    private boolean camp;
    /** World map drag: the pointer at the last frame while the left button is held. */
    private boolean dragging;
    private int dragX, dragY;
    private final ControlsPanel controls = new ControlsPanel();

    public PlayScreen(App gc, GameMode mode) {
        this.gc = gc;
        world = new World(gc.host, mode);
        world.start();
    }

    @Override
    public void update(double dt) {
        com.example.app.debug.DevKeys.handleKeys(gc);
        if (com.example.app.debug.DevMode.available()) {
            DebugPanel.update(gc, world);
        }
        if (!controls.isOpen()) {
            // Escape or the Pause keys: close the open panel, else pause / resume
            if (gc.keyH.backPressed() && !world.ending) {
                if (heroPanel || bestiary || shop >= 0 || talk != null || leaderboard || achievements || camp) {
                    camp = false;
                    achievements = false;
                    leaderboard = false;
                    heroPanel = false;
                    bestiary = false;
                    shop = -1;
                    talk = null;
                } else {
                    paused = !paused;
                }
            }
            saveFailed &= paused;
            boolean canOpen = !paused && !world.ending && world.player != null;
            if (gc.keyH.isPressed(Action.HEROES) && (canOpen || heroPanel)) {
                heroPanel = !heroPanel;
                bestiary = false;
            }
            if (gc.keyH.isPressed(Action.BESTIARY) && (canOpen || bestiary)) {
                bestiary = !bestiary;
                heroPanel = false;
            }
            if (gc.keyH.isPressed(Action.INTERACT)) {
                if (shop >= 0) {
                    shop = -1;
                } else if (canOpen && !heroPanel && !bestiary && world.mode instanceof AdventureMode adv
                        && adv.merchants().tradeable() >= 0) {
                    shop = adv.merchants().tradeable();
                }
            }
            if (shop >= 0 && (heroPanel || bestiary || paused || world.ending)) {
                shop = -1;
            }
            if (gc.keyH.isPressed(Action.CAMP)) {
                if (camp) {
                    camp = false;
                } else if (canOpen && !heroPanel && !bestiary && shop < 0 && talk == null
                        && world.mode instanceof AdventureMode adv && adv.atCampHut()) {
                    camp = true;
                }
            }
            if (camp && (heroPanel || bestiary || talk != null || paused || world.ending || !(world.mode instanceof AdventureMode adv && adv.atCampHut()))) {
                camp = false;
            }
            if (gc.keyH.isPressed(Action.LEADERBOARD) && hasLeaderboard() && (canOpen || leaderboard)) {
                leaderboard = !leaderboard;
            }
            if (leaderboard && (heroPanel || bestiary || shop >= 0 || talk != null || camp || world.ending || !hasLeaderboard())) {
                leaderboard = false;
            }
            if (gc.keyH.isPressed(Action.RIVALS) && canOpen && !world.bots.isEmpty()) {
                world.attackRivals = !world.attackRivals;
            }
            if (gc.keyH.isPressed(Action.TALK)) {
                if (talk != null) {
                    talk = null;
                } else if (canOpen && !heroPanel && !bestiary && shop < 0) {
                    talk = TalkPanel.nearest(world);
                    if (talk != null) {
                        TalkPanel.open(talk);
                    }
                }
            }
            if (talk != null && (heroPanel || bestiary || paused || world.ending || talk.unit == null || talk.dead)) {
                talk = null;
            }
            // One menu at a time: they are see-through, two of them could not be read (4.20.32)
            if (achievements && (heroPanel || bestiary || shop >= 0 || talk != null || camp || leaderboard || world.ending)) {
                achievements = false;
            }
            if (gc.keyH.isPressed(Action.MAP)) {
                Minimap.of(world).cycle();
            }
            if (Minimap.of(world).isWorldMap()) {
                // World map zoom: wheel (around the pointer) or the zoom keys (around the view centre)
                if (gc.mouseH.wheel != 0) {
                    Minimap.of(world).zoomBy(Math.pow(1.25, -gc.mouseH.wheel), gc.mouseH.getScreenX(), gc.mouseH.getScreenY());
                }
                if (gc.keyH.isPressed(Action.MAP_ZOOM_IN)) {
                    Minimap.of(world).zoomBy(1.5, -1, -1);
                }
                if (gc.keyH.isPressed(Action.MAP_ZOOM_OUT)) {
                    Minimap.of(world).zoomBy(1 / 1.5, -1, -1);
                }
                // Drag with the left button to move the zoomed map
                int mx = gc.mouseH.getScreenX(), my = gc.mouseH.getScreenY();
                if (gc.mouseH.leftClickPressed && dragging && !DebugPanel.covers(gc)) {
                    Minimap.of(world).panBy(mx - dragX, my - dragY);
                }
                dragging = gc.mouseH.leftClickPressed;
                dragX = mx;
                dragY = my;
            } else {
                dragging = false;
            }
        }
        if (world.ending) {
            // The run ends: no panel stays open over the end title
            heroPanel = false;
            bestiary = false;
        }
        // The hero panel, the bestiary, the leaderboard and the world map keep the game running (the shaman still
        // moves and fights); the pause menu, a shop, a talk, the camp upgrades and the achievements pause it
        world.paused = paused || shop >= 0 || talk != null || achievements || camp;
        double speed = com.example.app.debug.DevMode.available() ? com.example.app.debug.DebugFlags.gameSpeed : 1;
        if (speed <= 0) {
            world.whileFrozen();
        } else if (speed <= 1) {
            world.update(dt * speed);
        } else {
            for (int i = 0; i < (int) speed; i++) {
                world.update(dt);      // whole steps, the same simulation only faster
                gc.keyH.clearPressed();
            }
        }
    }

    @Override
    public void draw(Gfx g) {
        WorldRenderer.draw(world, g);
        if (com.example.app.debug.DevMode.available()) {
            com.example.app.debug.DebugOverlay.draw(g, gc, world);
        }
        // The hero panel (H) and the bestiary (B) hide the HUD behind them: stats, minimap, news, abilities, boss bar
        // (4.20.3, the user, #23). Every other menu too since they are all see-through (4.20.32, #36), but the debug panel
        boolean hudHidden = heroPanel || bestiary || camp || shop >= 0 || talk != null || achievements || leaderboard || paused;
        boolean debugPanel = com.example.app.debug.DevMode.available() && com.example.app.debug.DevMode.panel && !paused;
        Object clip = g.getClip();
        if (debugPanel && !Minimap.of(world).isWorldMap()) {
            g.clipRect(0, 0, DebugPanel.x(gc), gc.screenHeight);     // no HUD under the see-through debug panel
        }
        if (world.mode.showHud() && !hudHidden) {
            Hud.draw(g, world);
        }
        if (!hudHidden) {
            ModeHud.drawHud(world.mode, g);
        }
        g.setClip(clip);

        int cx = gc.screenWidth / 2;
        double speed = com.example.app.debug.DebugFlags.gameSpeed;
        if (speed != 1 && com.example.app.debug.DevMode.available() && !paused) {
            Ui.text(g, speed <= 0 ? "Frozen (F12, Cheats)" : "Game speed x" + (speed < 1 ? "0.5" : String.valueOf((int) speed)) + " (F12, Cheats)",
                    14, gc.screenHeight - 100, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        if (world.ending) {
            Ui.textCentered(g, world.endTitle, cx, gc.screenHeight / 2 - 40, TextStyle.TITLE,
                    world.victory ? Ui.GOLD : Rgb.of(235, 90, 80));
        }

        if (heroPanel) {
            HeroPanel.draw(gc, g, world);
        }
        if (bestiary) {
            BestiaryPanel.draw(gc, g, world);
        }
        if (shop >= 0) {
            ShopPanel.draw(gc, g, world, shop);
        }
        if (camp && !paused && !CampPanel.draw(gc, g, world)) {
            camp = false;
        }
        if (talk != null && !TalkPanel.draw(gc, g, world, talk)) {
            talk = null;
        }
        if (leaderboard && !paused) {
            LeaderboardPanel.draw(gc, g, world);
        }
        if (achievements && !paused) {
            achievements = AchievementsPanel.draw(gc, g);
        }

        if (debugPanel) {
            DebugPanel.draw(gc, g, world);
        }

        if (paused && controls.isOpen()) {
            controls.draw(gc, g);
        } else if (paused) {
            boolean board = hasLeaderboard();
            // 4.20.49, the user (#44: "I want the total time played in this save shown in the pause menu"): Adventure only (Endless keeps no save)
            AdventureMode save = world.mode instanceof AdventureMode a ? a : null;
            int timeH = save != null ? 22 : 0;
            Ui.panel(g, cx - 170, 110, 340, (board ? 412 : 356) + timeH, Ui.PANEL_SEE);
            Ui.textCentered(g, "Paused", cx, 160, TextStyle.H1, Ui.GOLD);
            if (Ui.button(g, gc.keyH, cx - 130, 190, 260, 44, "Resume", true)) {
                paused = false;
            }
            boolean canSave = world.mode.canSaveRun() && world.player != null && !world.player.dead;
            if (canSave) {
                // Adventure: the run is kept in the save slot and continues from here next time
                if (Ui.button(g, gc.keyH, cx - 130, 246, 260, 44, saveFailed ? "Quit without saving" : "Save and quit", true)) {
                    if (!saveFailed) {
                        world.mode.saveRun();
                    }
                    if (saveFailed || !SaveData.writeFailed()) {
                        gc.setScreen(new SaveSlotsScreen(gc));
                    }
                    saveFailed = SaveData.writeFailed();
                }
                if (saveFailed) {
                    Ui.textCentered(g, "The game could not be saved: is the disk full?", cx, 184, TextStyle.SMALL_BOLD, Rgb.of(235, 90, 80));
                }
            } else if (Ui.button(g, gc.keyH, cx - 130, 246, 260, 44, "Quit to title", true)) {
                world.commitRun();
                gc.showTitle();
            }
            if (Ui.button(g, gc.keyH, cx - 130, 302, 108, 44, "Controls", true)) {
                controls.open();
            }
            if (Ui.button(g, gc.keyH, cx - 16, 302, 146, 44, "Achievements", true)) {
                paused = false;
                achievements = true;
            }
            if (world.mode instanceof AdventureMode adv && adv.canEndCycle()) {
                // The Ember Dragon fell during this run: ending it starts the next cycle
                int next = SaveData.get().cycle + 2;
                if (Ui.button(g, gc.keyH, cx - 130, 358, 260, 44, "End run (start cycle " + next + ")", world.player != null)) {
                    paused = false;
                    adv.endCycleRun();
                }
            } else if (Ui.button(g, gc.keyH, cx - 130, 358, 260, 44, "Abandon run", world.player != null)) {
                paused = false;
                world.endRun(false, "Run abandoned");
            }
            if (board && Ui.button(g, gc.keyH, cx - 130, 414, 260, 44, "Rival shamans [" + Keybinds.first(Action.LEADERBOARD) + "]", true)) {
                paused = false;
                leaderboard = true;
            }
            if (save != null) {
                Ui.textCentered(g, "Time played in this save: " + com.example.app.game.RunStats.formatDuration(save.totalPlayTime()), cx, board ? 494 : 438, TextStyle.SMALL_BOLD, Ui.TEXT);
            }
            Ui.textCentered(g, "Resume: Esc / " + Keybinds.describe(Action.PAUSE) + "   Dash: " + Keybinds.describe(Action.DASH),
                    cx, (board ? 494 : 438) + timeH, TextStyle.SMALL, Ui.MUTED);
        }
    }

    /**
     * The rival shamans' leaderboard, only with rivals in the world: at a camp hut (5.2.7, the user, #47: "It can be seen at the
     * hut even not in debug mode"), elsewhere while the debug mode is in use, its panel (F12) or its overlays (F10). It was the
     * debug mode only (4.20.1, #22), which gradlew run always unlocks, so it showed everywhere there.
     */
    private boolean hasLeaderboard() {
        return !world.bots.isEmpty() && com.example.app.game.Shown.is("show.leaderboard", world);
    }
}
