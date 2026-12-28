package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.DebugFlags;
import com.example.app.debug.DebugOverlay;
import com.example.app.debug.DevKeys;
import com.example.app.core.DevMode;
import com.example.app.game.AdventureMode;
import com.example.app.game.GameMode;
import com.example.app.game.Hud;
import com.example.app.game.Minimap;
import com.example.app.game.ModeHud;
import com.example.app.game.Shown;
import com.example.app.game.Talk;
import com.example.app.game.Village;
import com.example.app.game.World;
import com.example.app.game.WorldRenderer;
import com.example.app.game.bots.BotShaman;
import com.example.app.music.Track;

import java.util.ArrayList;
import java.util.List;

/** A run in progress: the world, its HUD, and the one menu open over it. */
public class PlayScreen implements Screen {

    /** The menu open over the run: one at a time, they are see-through and two could not be read. */
    private enum Menu {
        NONE(false, null), PAUSE(true, null), HEROES(false, "show.heroes_menu"), BESTIARY(false, "show.bestiary_menu"),
                SHOP(true, null), TALK(true, null), CAMP(true, null), LEADERBOARD(false, "show.leaderboard"),
                ACHIEVEMENTS(true, "show.achievements"), WORDS(true, "show.words"), CLASS(true, "show.class_menu"), PEOPLE(true, null),
                JOURNAL(true, "show.journal");

        /** The game stops under it; under the others the shaman still moves and fights. */
        final boolean stops;
        /** Its rule in ui.properties (Shown); null: the game alone says where it opens (a hut, a merchant, a rival, one of the village). */
        final String rule;

        Menu(boolean stops, String rule) {
            this.stops = stops;
            this.rule = rule;
        }
    }

    private final App app;
    public final World world;
    /** The adventure played, or null in the other modes. */
    private final AdventureMode adventure;
    private final PauseMenu pause;
    private Menu menu = Menu.NONE;
    /** SHOP: the merchant flock; TALK: the rival; PEOPLE: what is said. */
    private int shopFlock;
    private BotShaman talkTo;
    private Talk talk;
    /** World map drag: the pointer at the last step while the left button is held. */
    private boolean dragging;
    private int dragX, dragY;

    public PlayScreen(App app, GameMode mode) {
        this.app = app;
        world = new World(app.host, mode);
        world.start();
        adventure = mode instanceof AdventureMode a ? a : null;
        pause = new PauseMenu(app, this);
    }

    @Override
    public World world() {
        return world;
    }

    @Override
    public Track music() {
        return world.mode.music();
    }

    // ------------------------------------------------------------------ THE STEP

    @Override
    public void update(double dt) {
        DevKeys.handleKeys(app);
        if (DevMode.available()) {
            DebugPanel.update(app, world);
        }
        if (!pause.settingsOpen()) {
            boolean wasOpen = menuOpen();
            menuKeys();
            if (wasOpen && !menuOpen()) {
                app.keyH.clearPressed();        // the key that closed it was for the menu: "1" ends a talk, it calls no Rally
            }
            mapKey();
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

    /** Minimap, world map, no map, by its key while no menu is over them; the world map only while its rule lets it show. */
    private void mapKey() {
        Minimap map = Minimap.of(world);
        boolean may = Shown.is("show.world_map", world);
        if (menu == Menu.NONE && app.keyH.isPressed(Action.MAP)) {
            if (app.keyH.touch && map.isWorldMap()) {
                map.closeWorldMap();     // one button opens it and closes it
            } else {
                map.cycle(may);
            }
        } else if (map.isWorldMap() && !may) {
            map.closeWorldMap();
        }
    }

    private void menuKeys() {
        // Escape or the Pause keys: close the open menu, else pause
        if (app.keyH.touch && menu == Menu.NONE && mapOpen() && app.keyH.backPressed()) {
            Minimap.of(world).closeWorldMap();
        } else if (app.keyH.backPressed() && !world.ending) {
            menu = menu == Menu.NONE ? Menu.PAUSE : Menu.NONE;
        }
        toggle(Action.HEROES, Menu.HEROES, true);
        toggle(Action.BESTIARY, Menu.BESTIARY, true);
        // These do not open over the hero panel and the bestiary, nor the camp and the leaderboard over a shop or a talk
        boolean busy = menu == Menu.HEROES || menu == Menu.BESTIARY, trading = menu == Menu.SHOP || menu == Menu.TALK || menu == Menu.PEOPLE;
        int flock = adventure != null ? adventure.merchants().tradeable() : -1;
        if (toggle(Action.INTERACT, Menu.SHOP, !busy && flock >= 0)) {
            shopFlock = flock;
        }
        toggle(Action.CAMP, Menu.CAMP, !busy && !trading && atCampHut());
        if (toggle(Action.CLASS, Menu.CLASS, !busy && !trading && adventure != null)) {
            ClassPanel.open();
        }
        if (toggle(Action.JOURNAL, Menu.JOURNAL, !busy && !trading && adventure != null)) {
            JournalPanel.open();
        }
        toggle(Action.LEADERBOARD, Menu.LEADERBOARD, !busy && !trading && menu != Menu.CAMP);
        if (canOpen()) {
            orderKeys();
        }
        if (menu == Menu.PEOPLE) {
            PeoplePanel.keys(app, talk, this::closeMenu);
        }
        if (app.keyH.isPressed(Action.TALK)) {
            talkKey(!busy && menu != Menu.SHOP);
        }
    }

    /** What the player's side does, and the quest that is followed: no menu opens. */
    private void orderKeys() {
        if (app.keyH.isPressed(Action.RIVALS) && !world.bots.isEmpty()) {
            world.attackRivals = !world.attackRivals;
        }
        if (adventure == null) {
            return;
        }
        if (app.keyH.isPressed(Action.WILD)) {
            world.spareWild = !world.spareWild;
        }
        if (app.keyH.isPressed(Action.VILLAGE)) {
            adventure.village().order();
        }
        if (app.keyH.isPressed(Action.NEXT_QUEST)) {
            adventure.quests().followNext();
        }
    }

    /** Talks to the nearest, a rival or one of the village, or leaves the talk. */
    private void talkKey(boolean may) {
        BotShaman near = TalkPanel.nearest(world);
        Village.Villager one = adventure != null ? adventure.village().near(world.player) : null;
        boolean closest = one != null && (near == null || world.player.distanceTo(one.x(), one.y()) < world.player.distanceTo(near.unit));
        if (menu == Menu.PEOPLE || menu != Menu.TALK && closest) {
            if (toggle(Action.TALK, Menu.PEOPLE, may && one != null)) {
                talk = adventure.talkTo(one.who());
            }
        } else if (toggle(Action.TALK, Menu.TALK, may && near != null)) {
            talkTo = near;
            TalkPanel.open(world, near);
        }
    }

    /** A menu's key closes it, or opens it in place of the one open now; true when it opened. */
    private boolean toggle(Action key, Menu m, boolean may) {
        if (!app.keyH.isPressed(key)) {
            return false;
        }
        if (menu == m) {
            menu = Menu.NONE;
            return false;
        }
        if (may && mayShow(m) && canOpen()) {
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
        return !world.ending && mayShow(menu) && switch (menu) {
            case CAMP -> atCampHut();
            case TALK -> talkTo.unit != null && !talkTo.dead;
            default -> true;
        };
    }

    private boolean atCampHut() {
        return adventure != null && adventure.atCampHut();
    }

    /**
     * World map zoom: wheel (around the pointer) or the zoom keys (around the view's centre); drag with the left button. Not under
     * an open menu, whose own lists take the wheel and the clicks.
     */
    private void worldMapControls() {
        Minimap map = Minimap.of(world);
        if (!map.isWorldMap() || menu != Menu.NONE) {
            dragging = false;
            return;
        }
        int mx = app.mouseH.getScreenX(), my = app.mouseH.getScreenY();
        if (app.mouseH.wheel != 0) {
            map.zoomBy(Math.pow(1.25, -app.mouseH.wheel), mx, my);
        }
        if (app.keyH.isPressed(Action.MAP_ZOOM_IN)) {
            map.zoomBy(1.5, -1, -1);
        }
        if (app.keyH.isPressed(Action.MAP_ZOOM_OUT)) {
            map.zoomBy(1 / 1.5, -1, -1);
        }
        if (app.mouseH.leftClickPressed && dragging && !DebugPanel.covers(app)) {
            map.panBy(mx - dragX, my - dragY);
        }
        dragging = app.mouseH.leftClickPressed;
        dragX = mx;
        dragY = my;
    }

    private void playWorld(double dt) {
        double speed = DevMode.available() ? DebugFlags.gameSpeed : 1;
        if (speed <= 0) {
            world.whileFrozen();
        } else if (speed <= 1 || world.paused) {     // paused: one step, which leaves the keys to the menu drawn after it
            world.update(dt * Math.min(1, speed));
        } else {
            for (int i = 0; i < (int) speed; i++) {
                world.update(dt);      // whole steps, the same simulation only faster
                app.keyH.clearPressed();
            }
        }
    }

    void closeMenu() {
        menu = Menu.NONE;
    }

    // ------------------------------------------------------------------ WHAT A TOUCH SCREEN'S BUTTONS ARE FOR

    boolean menuOpen() {
        return menu != Menu.NONE;
    }

    boolean mapOpen() {
        return Minimap.of(world).isWorldMap();
    }

    /** What can be done where the shaman stands: talk, trade, what a camp hut is for. */
    List<Action> doableHere() {
        List<Action> all = new ArrayList<>();
        if (world.player.dead || world.ending) {
            return all;
        }
        if (TalkPanel.nearest(world) != null || adventure != null && adventure.village().near(world.player) != null) {
            all.add(Action.TALK);
        }
        if (adventure != null && adventure.merchants().tradeable() >= 0) {
            all.add(Action.INTERACT);
        }
        if (atCampHut()) {
            all.add(Action.CAMP);
            if (mayShow(Menu.CLASS)) {
                all.add(Action.CLASS);
            }
        }
        return all;
    }

    /** The menus that can be opened anywhere. */
    List<Action> menus() {
        List<Action> all = new ArrayList<>();
        if (mayShow(Menu.HEROES)) {
            all.add(Action.HEROES);
        }
        if (mayShow(Menu.BESTIARY)) {
            all.add(Action.BESTIARY);
        }
        if (adventure != null && mayShow(Menu.JOURNAL)) {
            all.add(Action.JOURNAL);
        }
        if (adventure != null && mayShow(Menu.CLASS)) {
            all.add(Action.CLASS);
        }
        if (mayShow(Menu.LEADERBOARD)) {
            all.add(Action.LEADERBOARD);
        }
        all.add(Action.PAUSE);
        return all;
    }

    /** The player is called away: the game waits, and an adventure is saved as it is now. */
    void setAside() {
        if (world.ending || world.player == null || world.player.dead) {
            return;
        }
        waitForPlayer();
        if (world.mode.canSaveRun()) {
            world.mode.saveRun();
        } else {
            world.mode.setAside();
        }
    }

    void waitForPlayer() {
        if (!menu.stops) {
            menu = Menu.PAUSE;
        }
    }

    void showAchievements() {
        menu = Menu.ACHIEVEMENTS;
    }

    void showWords() {
        menu = Menu.WORDS;
    }

    void showLeaderboard() {
        menu = Menu.LEADERBOARD;
    }

    /** Whether the rule of ui.properties lets this menu show now; the leaderboard needs rivals too. */
    private boolean mayShow(Menu m) {
        return (m.rule == null || Shown.is(m.rule, world)) && (m != Menu.LEADERBOARD || !world.bots.isEmpty());
    }

    boolean hasLeaderboard() {
        return mayShow(Menu.LEADERBOARD);
    }

    boolean hasWords() {
        return mayShow(Menu.WORDS);
    }

    boolean hasAchievements() {
        return mayShow(Menu.ACHIEVEMENTS);
    }

    // ------------------------------------------------------------------ THE PICTURE

    @Override
    public void draw(Gfx g) {
        WorldRenderer.draw(world, g);
        if (DevMode.available()) {
            DebugOverlay.draw(g, app, world);
        }
        if (menu == Menu.NONE) {       // a menu hides the HUD behind it, the debug panel only what it covers
            Object clip = g.getClip();
            if (debugPanelOpen() && !Minimap.of(world).isWorldMap()) {
                g.clipRect(0, 0, DebugPanel.x(app), app.screenHeight);
            }
            if (world.mode.showHud()) {
                Hud.draw(g, world);
            }
            ModeHud.drawHud(world.mode, g);
            if (world.mode.showHud()) {
                Hud.drawCard(g, world);
            }
            g.setClip(clip);
        }
        double speed = DebugFlags.gameSpeed;
        if (speed != 1 && DevMode.available() && menu != Menu.PAUSE) {
            Ui.text(g, speed <= 0 ? "Frozen (F12, Cheats)"
                    : "Game speed x" + (speed < 1 ? "0.5" : String.valueOf((int) speed)) + " (F12, Cheats)",
                    14, app.screenHeight - 100, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        if (world.ending) {
            Ui.textCentered(g, world.endTitle, app.screenWidth / 2, app.screenHeight / 2 - 40, TextStyle.TITLE,
                    world.victory ? Ui.GOLD : Rgb.of(235, 90, 80));
        }
        drawMenus(g);
    }

    /** The debug panel shows over every menu, but not while the controls or the graphics are open. */
    private boolean debugPanelOpen() {
        return DevMode.available() && DevMode.panel && !pause.settingsOpen();
    }

    /** The menu open and the debug panel; their buttons answer as they are drawn. */
    public void drawMenus(Gfx g) {
        switch (menu) {
            case HEROES -> HeroPanel.draw(app, g, world);
            case BESTIARY -> BestiaryPanel.draw(app, g, world);
            case SHOP -> ShopPanel.draw(app, g, world, shopFlock);
            case CAMP -> CampPanel.draw(app, g, world, this::closeMenu);
            case CLASS -> ClassPanel.draw(app, g, world, this::closeMenu);
            case TALK -> TalkPanel.draw(app, g, world, talkTo, this::closeMenu);
            case PEOPLE -> PeoplePanel.draw(app, g, world, talk, this::closeMenu);
            case JOURNAL -> JournalPanel.draw(app, g, world, this::closeMenu);
            case LEADERBOARD -> LeaderboardPanel.draw(app, g, world);
            case ACHIEVEMENTS -> AchievementsPanel.draw(app, g, world, this::closeMenu);
            case WORDS -> WordsPanel.draw(app, g, this::closeMenu);
            default -> {
            }
        }
        boolean debugPanel = debugPanelOpen();
        if (debugPanel) {
            DebugPanel.draw(app, g, world);
        }
        if (menu == Menu.PAUSE) {
            pause.draw(g, debugPanel ? DebugPanel.x(app) : app.screenWidth);
        }
    }
}
