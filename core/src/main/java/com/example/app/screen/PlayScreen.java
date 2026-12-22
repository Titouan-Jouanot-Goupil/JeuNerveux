package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.debug.DebugFlags;
import com.example.app.debug.DebugOverlay;
import com.example.app.debug.DevKeys;
import com.example.app.debug.DevMode;
import com.example.app.game.AdventureMode;
import com.example.app.game.GameMode;
import com.example.app.game.Hud;
import com.example.app.game.Minimap;
import com.example.app.game.ModeHud;
import com.example.app.game.Shown;
import com.example.app.game.World;
import com.example.app.game.WorldRenderer;
import com.example.app.game.bots.BotShaman;

/** A run in progress: the world, its HUD, and the one menu open over it. */
public class PlayScreen implements Screen {

    /** The menu open over the run: one at a time, they are see-through and two could not be read. */
    private enum Menu {
        NONE(false), PAUSE(true), HEROES(false), BESTIARY(false), SHOP(true), TALK(true), CAMP(true), LEADERBOARD(false), ACHIEVEMENTS(true);

        /** The game stops under it; under the others the shaman still moves and fights. */
        final boolean stops;

        Menu(boolean stops) {
            this.stops = stops;
        }
    }

    private final App gc;
    public final World world;
    /** The adventure played, or null in the other modes. */
    private final AdventureMode adventure;
    private final PauseMenu pause;
    private Menu menu = Menu.NONE;
    /** SHOP: the merchant flock; TALK: the rival. */
    private int shopFlock;
    private BotShaman talkTo;
    /** World map drag: the pointer at the last step while the left button is held. */
    private boolean dragging;
    private int dragX, dragY;

    public PlayScreen(App gc, GameMode mode) {
        this.gc = gc;
        world = new World(gc.host, mode);
        world.start();
        adventure = mode instanceof AdventureMode a ? a : null;
        pause = new PauseMenu(gc, this);
    }

    @Override
    public World world() {
        return world;
    }

    // ------------------------------------------------------------------ THE STEP

    @Override
    public void update(double dt) {
        DevKeys.handleKeys(gc);
        if (DevMode.available()) {
            DebugPanel.update(gc, world);
        }
        if (!pause.controlsOpen()) {
            menuKeys();
            if (gc.keyH.isPressed(Action.MAP)) {
                Minimap.of(world).cycle();
            }
            worldMapControls();
        }
        if (!stillHolds()) {
            menu = Menu.NONE;
        }
        if (menu != Menu.PAUSE) {
            pause.closed();
        }
        world.paused = menu.stops;
        playWorld(dt);
    }

    private void menuKeys() {
        // Escape or the Pause keys: close the open menu, else pause
        if (gc.keyH.backPressed() && !world.ending) {
            menu = menu == Menu.NONE ? Menu.PAUSE : Menu.NONE;
        }
        toggle(Action.HEROES, Menu.HEROES, true);
        toggle(Action.BESTIARY, Menu.BESTIARY, true);
        // These do not open over the hero panel and the bestiary, nor the camp and the leaderboard over a shop or a talk
        boolean busy = menu == Menu.HEROES || menu == Menu.BESTIARY, trading = menu == Menu.SHOP || menu == Menu.TALK;
        int flock = adventure != null ? adventure.merchants().tradeable() : -1;
        if (toggle(Action.INTERACT, Menu.SHOP, !busy && flock >= 0)) {
            shopFlock = flock;
        }
        toggle(Action.CAMP, Menu.CAMP, !busy && !trading && atCampHut());
        toggle(Action.LEADERBOARD, Menu.LEADERBOARD, !busy && !trading && menu != Menu.CAMP && hasLeaderboard());
        if (gc.keyH.isPressed(Action.RIVALS) && canOpen() && !world.bots.isEmpty()) {
            world.attackRivals = !world.attackRivals;
        }
        if (gc.keyH.isPressed(Action.TALK)) {
            BotShaman near = TalkPanel.nearest(world);
            if (toggle(Action.TALK, Menu.TALK, !busy && menu != Menu.SHOP && near != null)) {
                talkTo = near;
                TalkPanel.open(near);
            }
        }
    }

    /** A menu's key closes it, or opens it in place of the one open now; true when it opened. */
    private boolean toggle(Action key, Menu m, boolean may) {
        if (!gc.keyH.isPressed(key)) {
            return false;
        }
        if (menu == m) {
            menu = Menu.NONE;
            return false;
        }
        if (may && canOpen()) {
            menu = m;
            return true;
        }
        return false;
    }

    private boolean canOpen() {
        return menu != Menu.PAUSE && !world.ending && world.player != null;
    }

    /** What the open menu needs is still there; no menu stays open over the end of a run. */
    private boolean stillHolds() {
        return !world.ending && switch (menu) {
            case CAMP -> atCampHut();
            case TALK -> talkTo.unit != null && !talkTo.dead;
            case LEADERBOARD -> hasLeaderboard();
            default -> true;
        };
    }

    private boolean atCampHut() {
        return adventure != null && adventure.atCampHut();
    }

    /** World map zoom: wheel (around the pointer) or the zoom keys (around the view's centre); drag with the left button. */
    private void worldMapControls() {
        Minimap map = Minimap.of(world);
        if (!map.isWorldMap()) {
            dragging = false;
            return;
        }
        int mx = gc.mouseH.getScreenX(), my = gc.mouseH.getScreenY();
        if (gc.mouseH.wheel != 0) {
            map.zoomBy(Math.pow(1.25, -gc.mouseH.wheel), mx, my);
        }
        if (gc.keyH.isPressed(Action.MAP_ZOOM_IN)) {
            map.zoomBy(1.5, -1, -1);
        }
        if (gc.keyH.isPressed(Action.MAP_ZOOM_OUT)) {
            map.zoomBy(1 / 1.5, -1, -1);
        }
        if (gc.mouseH.leftClickPressed && dragging && !DebugPanel.covers(gc)) {
            map.panBy(mx - dragX, my - dragY);
        }
        dragging = gc.mouseH.leftClickPressed;
        dragX = mx;
        dragY = my;
    }

    private void playWorld(double dt) {
        double speed = DevMode.available() ? DebugFlags.gameSpeed : 1;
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

    void closeMenu() {
        menu = Menu.NONE;
    }

    void showAchievements() {
        menu = Menu.ACHIEVEMENTS;
    }

    void showLeaderboard() {
        menu = Menu.LEADERBOARD;
    }

    /**
     * The rival shamans' leaderboard, only with rivals in the world: at a camp hut (the user, #47: "It can be seen at the hut
     * even not in debug mode"), elsewhere while the debug mode's panel (F12) or overlays (F10) are in use.
     */
    boolean hasLeaderboard() {
        return !world.bots.isEmpty() && Shown.is("show.leaderboard", world);
    }

    // ------------------------------------------------------------------ THE PICTURE

    @Override
    public void draw(Gfx g) {
        WorldRenderer.draw(world, g);
        if (DevMode.available()) {
            DebugOverlay.draw(g, gc, world);
        }
        boolean debugPanel = DevMode.available() && DevMode.panel && menu != Menu.PAUSE;
        if (menu == Menu.NONE) {       // a menu hides the HUD behind it, the debug panel only what it covers
            Object clip = g.getClip();
            if (debugPanel && !Minimap.of(world).isWorldMap()) {
                g.clipRect(0, 0, DebugPanel.x(gc), gc.screenHeight);
            }
            if (world.mode.showHud()) {
                Hud.draw(g, world);
            }
            ModeHud.drawHud(world.mode, g);
            g.setClip(clip);
        }
        double speed = DebugFlags.gameSpeed;
        if (speed != 1 && DevMode.available() && menu != Menu.PAUSE) {
            Ui.text(g, speed <= 0 ? "Frozen (F12, Cheats)" : "Game speed x" + (speed < 1 ? "0.5" : String.valueOf((int) speed)) + " (F12, Cheats)",
                    14, gc.screenHeight - 100, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        if (world.ending) {
            Ui.textCentered(g, world.endTitle, gc.screenWidth / 2, gc.screenHeight / 2 - 40, TextStyle.TITLE,
                    world.victory ? Ui.GOLD : Rgb.of(235, 90, 80));
        }
        switch (menu) {
            case HEROES -> HeroPanel.draw(gc, g, world);
            case BESTIARY -> BestiaryPanel.draw(gc, g, world);
            case SHOP -> ShopPanel.draw(gc, g, world, shopFlock);
            case CAMP -> CampPanel.draw(gc, g, world, this::closeMenu);
            case TALK -> TalkPanel.draw(gc, g, world, talkTo, this::closeMenu);
            case LEADERBOARD -> LeaderboardPanel.draw(gc, g, world);
            case ACHIEVEMENTS -> AchievementsPanel.draw(gc, g, this::closeMenu);
            default -> {
            }
        }
        if (debugPanel) {
            DebugPanel.draw(gc, g, world);
        }
        if (menu == Menu.PAUSE) {
            pause.draw(g);
        }
    }
}
