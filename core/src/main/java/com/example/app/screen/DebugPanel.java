package com.example.app.screen;

import com.example.app.core.DebugFlags;
import com.example.app.core.DevMode;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.debug.AutoPilot;
import com.example.app.debug.DebugOverlay;
import com.example.app.debug.DevTools;
import com.example.app.debug.LogCapture;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Stats;
import com.example.app.game.Tuning;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Personality;
import com.example.app.handler.Keyboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Debug panel (F12, development only, see {@link DevMode}): every tool used to build and test the game, at run time.
 * Tabs: cheats, the army and its heroes, spawning, the world (clock, seasons, bosses, teleport), overlays, the autopilot, the dev tools
 * (balance simulator, world picture) and the console log. Immediate-mode UI like the other panels.
 */
public final class DebugPanel {

    public static final String[] TABS = {"Cheats", "Army", "Spawn", "World", "Overlays", "Autopilot", "Tools", "Log", "Bots", "Tune"};
    /** The logs' font. */
    private static final TextStyle MONO = TextStyle.mono(12);
    private static int tab;
    /** Spawn tab: species filter, scroll, selection and pack size. */
    private static final StringBuilder search = new StringBuilder();
    private static boolean typing;
    /** The search box still holds the keys, one step longer than it is typed in. */
    private static boolean holdsKeys;
    private static int scroll, selected = -1, packCount = 4;
    private static boolean angry = true;
    /** Log / tools output scroll (lines from the end). */
    private static int logScroll;
    /** First bot shown in the Bots tab (3 a page when there are more than 3). */
    private static int botPage;
    /** Teleport: the next click in the game view moves the shaman there. */
    private static boolean teleportArmed;
    /** Tab-specific scroll from the mouse wheel, read in update. */
    private static int wheel;
    private static final String[] AP_MODES = {"play", "hunt", "travel", "boss", "merchant", "fly", "phoenix", "idle"};
    private static final String[] AP_HELP = {"play: a bot plays you as the rivals play", "hunt: a simple hunter, for the tests",
            "travel: the whole road (god mode)", "boss: waits at the zone's boss"};

    public static final int W = 372;

    private DebugPanel() {
    }

    public static int x(App app) {
        return app.screenWidth - W - 8;
    }

    /** Pointer over the panel: the game ignores the wheel and clicks there. */
    public static boolean covers(App app) {
        return DevMode.panel && app.mouseH.getScreenX() >= x(app);
    }

    /** Before the world update: wheel, typing, teleport clicks in the game view. */
    public static void update(App app, World w) {
        if (!DevMode.panel) {
            if (typing) {
                typing = false;
                app.keyH.capturing = false;
            }
            return;
        }
        if (covers(app)) {
            wheel += app.mouseH.wheel;
            app.mouseH.wheel = 0;
        }
        if (typing) {
            holdsKeys = true;       // also for the key that ends the typing: Escape must not close the pause menu
            app.keyH.capturing = true;
            int c = app.keyH.getLastKeyCode();
            if (c == Keyboard.ERASE && search.length() > 0) {
                search.setLength(search.length() - 1);
            } else if (c == '\n' || c == Keyboard.ESCAPE) {
                typing = false;
            } else if (c >= 32 && c < 127 && search.length() < 20) {
                search.append((char) c);
                scroll = 0;
            }
        } else if (holdsKeys) {
            holdsKeys = false;
            app.keyH.capturing = false;
        }
        if (teleportArmed && !covers(app) && app.mouseH.leftClickClicked && w.player != null) {
            app.mouseH.consumeLeftClick();
            teleportArmed = false;
            double tx = w.camera.getCameraWorldX() + app.mouseH.getScreenX();
            double ty = w.camera.getCameraWorldY() + app.mouseH.getScreenY();
            DevTools.teleport(w, tx, ty);
        }
    }

    public static void draw(App app, Gfx g, World w) {
        int x = x(app), y = 8, h = app.screenHeight - 16;
        // see-through like the other menus; the HUD is not drawn under it (PlayScreen)
        Ui.panel(g, x, y, W, h, Ui.PANEL_SEE);
        Ui.text(g, "Debug (F12)   overlays F10", x + 14, y + 24, TextStyle.BODY_BOLD, Rgb.of(120, 230, 140));
        Ui.textRight(g, app.getFps() + " FPS", x + W - 14, y + 24, TextStyle.SMALL_BOLD, Ui.TEXT);
        int bw = (W - 28 - 3 * 6) / 4;
        for (int i = 0; i < TABS.length; i++) {
            int bx = x + 14 + (i % 4) * (bw + 6), by = y + 36 + (i / 4) * 30;
            String label = TABS[i];
            if (btn(app, g, bx, by, bw, label, true)) {
                tab = i;
                logScroll = 0;
            }
        }
        int cy = y + 44 + ((TABS.length + 3) / 4) * 30;
        Rect r = new Rect(x + 14, cy, W - 28, h - (cy - y) - 10);
        switch (tab) {
            case 0 -> cheats(app, g, w, r);
            case 1 -> army(app, g, w, r);
            case 2 -> spawn(app, g, w, r);
            case 3 -> world(app, g, w, r);
            case 4 -> overlays(app, g, w, r);
            case 5 -> autopilot(app, g, w, r);
            case 6 -> tools(app, g, r);
            case 7 -> lines(g, r, LogCapture.last(400), "Console (last 400 lines, wheel to scroll)");
            case 8 -> bots(app, g, w, r);
            default -> tune(app, g, w, r);
        }
        wheel = 0;
    }

    private record Rect(int x, int y, int w, int h) {
    }

    // ------------------------------------------------------------------ widgets

    /** A compact button (small bold font); the current tab and on switches are drawn gold. */
    private static boolean btn(App app, Gfx g, int x, int y, int w, String label, boolean enabled) {
        return btn(app, g, x, y, w, label, enabled, label.startsWith("[x]") || label.equals(TABS[tab]));
    }

    private static boolean btn(App app, Gfx g, int x, int y, int w, String label, boolean enabled, boolean gold) {
        boolean hover = enabled && Ui.hover(app.keyH, x, y, w, 24);
        g.setColor(!enabled ? Ui.BUTTON_DISABLED : (hover ? Ui.BUTTON_HOVER : Ui.BUTTON));
        g.fillRoundRect(x, y, w, 24, 8, 8);
        g.setColor(hover ? Ui.GOLD : Rgb.of(110, 110, 120));
        g.drawRoundRect(x, y, w, 24, 8, 8);
        TextStyle f = TextStyle.SMALL_BOLD;
        g.setFont(f);
        String s = Ui.fit(g, label, f, w - 8);
        g.setColor(enabled ? (gold ? Ui.GOLD : Ui.TEXT) : Ui.MUTED);
        g.drawString(s, x + (w - g.stringWidth(s)) / 2, y + 17);
        if (hover && app.mouseH.leftClickClicked) {
            app.mouseH.consumeLeftClick();
            return true;
        }
        return false;
    }

    private static boolean toggle(App app, Gfx g, int x, int y, int w, String label, boolean value) {
        boolean click = btn(app, g, x, y, w, (value ? "[x] " : "[ ] ") + label, true);
        return click != value;
    }

    private static boolean button(App app, Gfx g, int x, int y, int w, String label) {
        return btn(app, g, x, y, w, label, true);
    }

    private static void label(Gfx g, String s, int x, int y) {
        g.setFont(TextStyle.SMALL);
        Ui.text(g, Ui.fit(g, s, TextStyle.SMALL, W - 28), x, y, TextStyle.SMALL, Ui.MUTED);
    }

    // ------------------------------------------------------------------ tabs

    private static void cheats(App app, Gfx g, World w, Rect r) {
        int half = (r.w - 8) / 2, x2 = r.x + half + 8, y = r.y;
        DebugFlags.god = toggle(app, g, r.x, y, half, "God mode", DebugFlags.god);
        DebugFlags.fastMove = toggle(app, g, x2, y, half, "Hold C: run x4", DebugFlags.fastMove);
        y += 32;
        boolean alive = w.player != null && !w.player.dead;
        if (button(app, g, r.x, y, half, "Heal shaman and army") && alive) {
            DevTools.healAll(w);
        }
        if (button(app, g, x2, y, half, "Kill wild within 12 tiles") && alive) {
            DevTools.killNearby(w, 12);
        }
        levelButtons(app, g, w, r, y + 32, alive);
        speedButtons(app, g, r, y + 64);
        attackButtons(app, g, w, r, y + 128, alive);
        y += 178;
        SaveData save = SaveData.get();
        if (button(app, g, r.x, y, half, "+1 000 essence (camp)")) {
            addEssence(save, 1000);
        }
        if (button(app, g, x2, y, half, "+100 000 essence (camp)")) {
            addEssence(save, 100_000);
        }
        y += 32;
        if (button(app, g, r.x, y, half, "+1 000 gold") && alive) {
            w.addGold(1000);
        }
        if (button(app, g, x2, y, half, "Unlock every hero")) {
            DevTools.unlockHeroes(w);
        }
        y += 32;
        if (button(app, g, r.x, y, half, "Camp ranks: all max")) {
            for (Upgrade u : Upgrade.values()) {
                save.upgrades[u.ordinal()] = u.maxRank;
            }
            save.save();
        }
        if (button(app, g, x2, y, half, "Camp ranks: all 0")) {
            Arrays.fill(save.upgrades, 0);
            save.save();
        }
        y += 32;
        if (button(app, g, r.x, y, half, "Reveal the whole map") && w.fog != null) {
            DevTools.revealFog(w);
        }
        if (button(app, g, x2, y, half, "Fill army (zone's best)") && alive) {
            DevTools.fillArmy(w);
        }
        y += 40;
        label(g, String.format(Locale.ROOT, "xp %s / %s   army %d / %d   essence (camp) %s",
                Text.num(w.xp), Text.num(w.xpForNext()), w.army.size(), w.army.cap, Text.num(save.essence)), r.x, y);
        y += 18;
        label(g, "Camp ranks apply when the next run starts.", r.x, y);
    }

    private static void addEssence(SaveData save, int more) {
        save.essence = (int) Math.min(Integer.MAX_VALUE, (long) save.essence + more);
        save.save();
    }

    /** The shaman's level goes up and down. */
    private static void levelButtons(App app, Gfx g, World w, Rect r, int y, boolean alive) {
        Ui.text(g, "Your level " + w.level, r.x, y + 17, TextStyle.SMALL_BOLD, Ui.TEXT);
        int lw = (r.w - 92 - 5 * 4) / 6;
        for (int i = 0; i < LEVEL_STEPS.length; i++) {
            if (button(app, g, r.x + 92 + i * (lw + 4), y, lw, (LEVEL_STEPS[i] > 0 ? "+" : "") + LEVEL_STEPS[i]) && alive) {
                DevTools.changeLevel(w, LEVEL_STEPS[i]);
            }
        }
    }

    /**
     * The game's speed and a second row, faster, up to the debug limit: whole steps like x2 and x4, so the run stays the one of
     * x1, only sooner.
     */
    private static void speedButtons(App app, Gfx g, Rect r, int y) {
        Ui.text(g, "Game speed", r.x, y + 17, TextStyle.SMALL_BOLD, DebugFlags.gameSpeed != 1 ? Ui.GOLD : Ui.TEXT);
        int first = 64, sw = (r.w - 92 - first - 4 * 4) / 4;
        for (int i = 0; i < SPEEDS.length; i++) {
            speedButton(app, g, i == 0 ? r.x + 92 : r.x + 96 + first + (i - 1) * (sw + 4), y, i == 0 ? first
                    : sw, SPEED_NAMES[i], SPEEDS[i]);
        }
        y += 32;
        Ui.text(g, "Faster", r.x, y + 17, TextStyle.SMALL_BOLD, DebugFlags.gameSpeed > 4 ? Ui.GOLD : Ui.TEXT);
        for (int i = 0; i < FAST_SPEEDS.length; i++) {
            speedButton(app, g, r.x + 96 + first + i * (sw + 4), y, sw, "x" + FAST_SPEEDS[i], FAST_SPEEDS[i]);
        }
    }

    private static void speedButton(App app, Gfx g, int x, int y, int bw, String name, double speed) {
        if (btn(app, g, x, y, bw, name, true, DebugFlags.gameSpeed == speed)) {
            DebugFlags.gameSpeed = speed;
            System.out.println("[DEBUG] game speed " + name);
        }
    }

    /** The shaman's damage per hit. */
    private static void attackButtons(App app, Gfx g, World w, Rect r, int y, boolean alive) {
        double atk = DebugFlags.shamanAttack;
        Ui.text(g, "Shaman attack" + (alive ? ": " + stat(w.player.dmg) + " per hit" : "")
                + (atk != 1 ? "  (x" + (atk < 100 ? String.format(Locale.ROOT, "%.2f", atk) : Text.num(atk)) + ")" : ""), r.x, y + 10,
                TextStyle.SMALL_BOLD, atk != 1 ? Ui.GOLD : Ui.TEXT);
        int aw = (r.w - 5 * 4) / 6;
        for (int i = 0; i < ATTACK_FACTORS.length; i++) {
            double f = ATTACK_FACTORS[i];
            if (button(app, g, r.x + i * (aw + 4), y + 18, aw, f == 0 ? "Reset" : "x" + factor(f)) && alive) {
                DevTools.shamanAttack(w, f);
            }
        }
    }

    private static List<AnimalType> filtered() {
        List<AnimalType> out = new ArrayList<>();
        String s = search.toString().toLowerCase(Locale.ROOT);
        for (AnimalType t : AnimalType.values()) {
            if (s.isEmpty() || t.id.contains(s) || t.displayName.toLowerCase(Locale.ROOT).contains(s)) {
                out.add(t);
            }
        }
        return out;
    }

    /**
     * Army tab: "add possibility to kill our army and fill our army with what we want, also add which specie we want to our
     * army", and the level of its heroes.
     */
    private static void army(App app, Gfx g, World w, Rect r) {
        int y = speciesList(app, g, r, r.y, Math.max(4, (r.h - 250) / 20), false);
        AnimalType t = selected >= 0 ? AnimalType.values()[selected] : null;
        boolean alive = w.player != null && !w.player.dead, can = t != null && alive;
        long same = t == null ? 0 : w.army.minions.stream().filter(u -> u.type == t).count();
        label(g, (t == null ? "Click a species." : t.displayName + ": " + same + " in your army.") + "   Army " + w.army.size()
                + " / " + w.army.cap, r.x, y + 4);
        y += 14;
        int third = (r.w - 16) / 3, half = (r.w - 8) / 2;
        if (btn(app, g, r.x, y, third, "Add one", can)) {
            DevTools.addToArmy(w, t, 1);
        }
        if (btn(app, g, r.x + third + 8, y, third, "Fill the army", can)) {
            DevTools.addToArmy(w, t, Integer.MAX_VALUE);
        }
        if (btn(app, g, r.x + 2 * (third + 8), y, third, "Replace it all", can)) {
            DevTools.replaceArmy(w, t);
        }
        y += 30;
        if (btn(app, g, r.x, y, half, "Kill my army", alive)) {
            DevTools.killArmy(w, false);
        }
        if (btn(app, g, r.x + half + 8, y, half, "Kill my heroes", alive)) {
            DevTools.killArmy(w, true);
        }
        y += 34;
        boolean unlocked = t != null && w.heroes.isUnlocked(t);
        int level = unlocked ? w.heroes.level(t) : 0;
        Ui.text(g, t == null ? "Hero level" : "Hero " + t.displayName + (unlocked ? String.format(Locale.ROOT, ": level %d, power x%.1f",
                level, HeroRoster.strength(level)) : ": locked"), r.x, y + 12, TextStyle.SMALL_BOLD, unlocked ? Ui.GOLD : Ui.TEXT);
        y += 18;
        int hw = (r.w - 5 * 4) / 6, max = HeroRoster.MAX_LEVEL;
        int[] to = {0, level - 5, level - 1, level + 1, level + 5, max};
        String[] names = {"0", "-5", "-1", "+1", "+5", String.valueOf(max)};
        for (int i = 0; i < to.length; i++) {
            if (btn(app, g, r.x + i * (hw + 4), y, hw, names[i], can)) {
                DevTools.heroLevel(w, t, to[i]);
            }
        }
        y += 30;
        boolean out = t != null && w.heroes.deployed[t.ordinal()];
        if (btn(app, g, r.x, y, half, out ? "Call this hero back" : "Deploy this hero", can)) {
            DevTools.toggleHero(w, t);
        }
        Ui.textRight(g, "Heroes " + w.heroes.deployedCount() + " / " + HeroRoster.MAX_DEPLOYED, r.x + r.w - 4, y + 17,
                TextStyle.SMALL, Ui.MUTED);
        y += 34;
        label(g, DevTools.armyNote.isEmpty() ? "Hero levels are kept in your save." : DevTools.armyNote, r.x, y + 8);
    }

    private static void spawn(App app, Gfx g, World w, Rect r) {
        int y = speciesList(app, g, r, r.y, Math.max(4, (r.h - 200) / 20), false);
        AnimalType t = selected >= 0 ? AnimalType.values()[selected] : null;
        label(g, t == null ? "Click a species." : "Selected: " + t.displayName + String.format(Locale.ROOT,
                "  (wild %s hp, %s)", Text.num(t.wildStats().health()), t.wildStats().line("  ").toLowerCase(Locale.ROOT)), r.x, y + 4);
        y += 14;
        int third = (r.w - 16) / 3;
        if (button(app, g, r.x, y, 40, "-")) {
            packCount = Math.max(1, packCount - 1);
        }
        Ui.textCentered(g, "x" + packCount, r.x + 60, y + 18, TextStyle.BODY_BOLD, Ui.TEXT);
        if (button(app, g, r.x + 80, y, 40, "+")) {
            packCount = Math.min(40, packCount + 1);
        }
        angry = toggle(app, g, r.x + 130, y, r.w - 130, "Angry (charges the shaman)", angry);
        y += 32;
        boolean alive = w.player != null && !w.player.dead;
        if (button(app, g, r.x, y, third, "Spawn pack") && t != null && alive) {
            DevTools.spawn(w, t, packCount, angry);
        }
        if (button(app, g, r.x + third + 8, y, third, "Zone boss") && t != null && alive && w.mode instanceof AdventureMode adv) {
            adv.debugSpawnBoss(t.zone);
        }
        if (button(app, g, r.x + 2 * (third + 8), y, third, "Gate mini boss") && t != null && alive
                && w.mode instanceof AdventureMode adv) {
            adv.debugSpawnGuard(t.zone);
        }
        // The simulator's odds, without fighting
        y += 32;
        if (btn(app, g, r.x, y, r.w, t == null ? "Win chance (click a species)"
                : "Win chance: my army against " + packCount + " " + t.displayName,
                t != null && alive && !DevTools.oddsRunning())) {
            DevTools.winChance(w, t, packCount);
        }
        y += 42;
        if (!DevTools.oddsTitle.isEmpty()) {
            Ui.text(g, DevTools.oddsText, r.x, y, TextStyle.SMALL_BOLD, Ui.GOLD);
            label(g, DevTools.oddsTitle, r.x, y + 16);
            label(g, DevTools.oddsSide, r.x, y + 32);
        } else {
            label(g, "400 simulated fights, everyone at full health.", r.x, y);
            label(g, "They do not count the movement speed.", r.x, y + 16);
        }
    }

    /**
     * Search box and species list (Spawn and Tune tabs share the search and the selection): `rows` rows from y, only
     * the hand-tuned species when tunedOnly. Returns the y below it.
     */
    private static int speciesList(App app, Gfx g, Rect r, int y, int rows, boolean tunedOnly) {
        // Search box
        g.setColor(typing ? Rgb.of(60, 70, 95) : Ui.BUTTON);
        g.fillRoundRect(r.x, y, r.w, 26, 8, 8);
        Ui.text(g, "Search: " + search + (typing && (System.currentTimeMillis() / 400) % 2 == 0 ? "_" : ""), r.x + 8, y + 18,
                TextStyle.SMALL_BOLD, Ui.TEXT);
        if (Ui.hover(app.keyH, r.x, y, r.w, 26) && app.mouseH.leftClickClicked) {
            app.mouseH.consumeLeftClick();
            typing = !typing;
            app.keyH.capturing = typing;
        }
        y += 32;
        List<AnimalType> list = filtered();
        if (tunedOnly) {
            list.removeIf(t -> !Tuning.tuned(t));
        }
        int rowH = 20;
        scroll = Math.max(0, Math.min(Math.max(0, list.size() - rows), scroll + wheel * 3));
        for (int i = 0; i < rows && scroll + i < list.size(); i++) {
            AnimalType t = list.get(scroll + i);
            int ry = y + i * rowH;
            boolean sel = t.ordinal() == selected;
            if (sel || Ui.hover(app.keyH, r.x, ry, r.w, rowH)) {
                g.setColor(sel ? Rgb.of(90, 110, 150) : Rgb.of(50, 58, 75));
                g.fillRect(r.x, ry, r.w, rowH);
                if (!sel && app.mouseH.leftClickClicked) {
                    app.mouseH.consumeLeftClick();
                    selected = t.ordinal();
                }
            }
            String kind = t.boss ? (AnimalType.bossOfZone(t.zone) == t ? "boss" : "mini boss") : (t.isElite() ? "elite" : "");
            Ui.text(g, String.format(Locale.ROOT, "z%d  %s", t.zone + 1, t.displayName), r.x + 6, ry + 15, TextStyle.SMALL, Ui.TEXT);
            Ui.textRight(g, kind + "  " + t.id, r.x + r.w - 6, ry + 15, TextStyle.SMALL, Ui.MUTED);
        }
        y += rows * rowH + 8;
        return y;
    }

    /** Tune tab: selected stat (Tuning.WILD_HP...), health and damage together, only tuned species, unsaved changes. */
    private static int tuneCell = Tuning.WILD_HP;
    private static boolean tuneBoth = true, tunedOnly, tuneDirty;
    private static final double[] FACTORS = {0.5, 0.8, 0.95, 1.05, 1.25, 2};
    /** Cheats tab, shaman attack buttons (0: reset). */
    private static final double[] ATTACK_FACTORS = {0.5, 0.8, 1.25, 2, 10, 0};
    private static final int[] LEVEL_STEPS = {-10, -5, -1, 1, 5, 10};
    private static final double[] SPEEDS = {0, 0.5, 1, 2, 4};
    private static final String[] SPEED_NAMES = {"Freeze", "x0.5", "x1", "x2", "x4"};
    /** Cheats tab, the "Faster" row: up to the debug speed limit. */
    private static final int[] FAST_SPEEDS = {8, 16, 32, App.SPEED_MAX};
    /** Tune tab: the attack speed, speed, reach and size are shown instead of health and damage. */
    private static boolean tuneBody;
    private static final String[] BODY_NAMES = {"Attack speed", "Movement speed", "Reach", "Size"};
    private static final String[] VARIANTS = {"Wild", "Army copy", "Hero"};

    /**
     * Tune tab: health, damage and wild pack size of the selected species, for its wild state, its army copy and its hero, by
     * hand. Changes apply at once to the creatures in the world; Save writes tuning.csv.
     */
    private static void tune(App app, Gfx g, World w, Rect r) {
        int y = speciesList(app, g, r, r.y, Math.max(4, Math.min(8, (r.h - 330) / 20)), tunedOnly);
        AnimalType t = selected >= 0 ? AnimalType.values()[selected] : null;
        if (t == null) {
            label(g, "Click a species to tune it.", r.x, y + 4);
            y += 14;
        } else {
            String kind = t.boss ? (AnimalType.bossOfZone(t.zone) == t ? "boss" : "mini boss") : (t.isElite() ? "elite" : "regular");
            String where = t.zone < Tuning.SANDBOX_ZONES ? ", sandbox" : ", auto tuned";
            Ui.text(g, Ui.fit(g, t.displayName + "  (zone " + (t.zone + 1) + " " + kind + where + ")", TextStyle.SMALL_BOLD,
                    r.w), r.x, y + 6,
                    TextStyle.SMALL_BOLD, Ui.GOLD);
            y += 14;
            AnimalType top = AnimalType.strongestOf(Math.min(t.zone, 9));
            if (tuneBody) {
                bodyCells(app, g, w, t, r, y);
            } else {
                statCells(app, g, t, top, r, y + 12);
            }
            y = tuneButtons(app, g, w, t, top, r, y + 90);
            y = packButtons(app, g, t, r, y);
        }
        int third = (r.w - 16) / 3;
        if (button(app, g, r.x, y, third, tuneDirty ? "Save *" : "Save")) {
            Tuning.save();
            tuneDirty = false;
        }
        tunedOnly = toggle(app, g, r.x + third + 8, y, third, "Tuned only", tunedOnly);
        int tuned = 0;
        for (AnimalType s : AnimalType.values()) {
            tuned += Tuning.tuned(s) ? 1 : 0;
        }
        Ui.textRight(g, tuned + " species tuned", r.x + r.w - 4, y + 17, TextStyle.SMALL, Ui.MUTED);
        y += 30;
        label(g, Tuning.lastSave.isEmpty() ? "Zones 1-2 = your sandbox: Save, then Tools > tune." : Tuning.lastSave, r.x, y + 6);
    }

    /** Wild, army copy and hero rows: health and damage cells (click to pick), power against `top`, the zone's strongest species. */
    private static void statCells(App app, Gfx g, AnimalType t, AnimalType top, Rect r, int y) {
        double ref = Progression.power(top.tamedToughness, top.tamedForce / top.atk);
        Stats[] states = {t.wildStats(), t.tamedStats(), t.heroStats()};
        int c0 = r.x + 74, cw = 104;
        Ui.text(g, "Health", c0 + 4, y - 4, TextStyle.SMALL, Ui.MUTED);
        Ui.text(g, "Strength", c0 + cw + 8, y - 4, TextStyle.SMALL, Ui.MUTED);
        Ui.textRight(g, "Power", r.x + r.w - 4, y - 4, TextStyle.SMALL, Ui.MUTED);
        for (int v = 0; v < 3; v++) {
            Ui.text(g, VARIANTS[v], r.x, y + 16, TextStyle.SMALL_BOLD, Ui.TEXT);
            statCell(app, g, t, v * 2, states[v].health(), c0, y, cw);
            statCell(app, g, t, v * 2 + 1, states[v].strength(), c0 + cw + 4, y, cw);
            double p = states[v].power(t.atk) / ref;
            Ui.textRight(g, String.format(Locale.ROOT, p >= 100 ? "x%.0f" : "x%.2f", p), r.x + r.w - 4, y + 15, TextStyle.SMALL, Ui.TEXT);
            y += 26;
        }
    }

    private static void statCell(App app, Gfx g, AnimalType t, int cell, double value, int x, int y, int cw) {
        boolean on = cell == tuneCell || (tuneBoth && cell / 2 == tuneCell / 2);
        g.setColor(on ? Rgb.of(90, 110, 150) : Ui.BUTTON);
        g.fillRoundRect(x, y, cw, 22, 6, 6);
        double m = t.tune[cell];
        String s = stat(value) + String.format(Locale.ROOT, "  x%.2f", m);
        Ui.text(g, Ui.fit(g, s, TextStyle.SMALL, cw - 8), x + 5, y + 15, TextStyle.SMALL, m != 1 ? Ui.GOLD : Ui.TEXT);
        if (Ui.hover(app.keyH, x, y, cw, 22) && app.mouseH.leftClickClicked) {
            app.mouseH.consumeLeftClick();
            tuneCell = cell;
        }
    }

    /** Which page of cells, then the picked cell (or both of its row): multiplied, reset. Returns where the next line starts. */
    private static int tuneButtons(App app, Gfx g, World w, AnimalType t, AnimalType top, Rect r, int y) {
        int half = (r.w - 8) / 2;
        label(g, tuneBody ? "The same for the wild one, the army copy and the hero."
                : "Power against the army copy of " + top.displayName + ", the zone's strongest", r.x, y + 6);
        y += 14;
        if (!tuneBody) {
            tuneBoth = toggle(app, g, r.x, y, half, "Both together", tuneBoth);
        }
        if (button(app, g, tuneBody ? r.x : r.x + half + 8, y, tuneBody ? r.w : half, tuneBody ? "Back to health and strength"
                : "Speeds, reach, size...")) {
            tuneBody = !tuneBody;
            tuneCell = tuneBody ? Tuning.ATTACK_SPEED : Tuning.WILD_HP;
        }
        y += 30;
        int fw = (r.w - 5 * 4) / 6;
        for (int i = 0; i < FACTORS.length; i++) {
            if (button(app, g, r.x + i * (fw + 4), y, fw, "x" + factor(FACTORS[i]))) {
                changePicked(w, t, FACTORS[i]);
            }
        }
        y += 30;
        if (button(app, g, r.x, y, half, tuneBoth && !tuneBody ? "Reset row" : "Reset cell")) {
            changePicked(w, t, 0);
        }
        if (button(app, g, r.x + half + 8, y, half, "Reset species")) {
            Tuning.reset(w, t);
            tuneDirty = true;
        }
        return y + 30;
    }

    /** "2" or "0.95". */
    private static String factor(double f) {
        return f == (int) f ? String.valueOf((int) f) : String.valueOf(f);
    }

    /** Multiplies the picked cell, and the other one of its row with "Both together" (0: back to 1). */
    private static void changePicked(World w, AnimalType t, double factor) {
        Tuning.change(w, t, tuneCell, factor);
        if (tuneBoth && !tuneBody) {
            Tuning.change(w, t, tuneCell ^ 1, factor);
        }
        tuneDirty = true;
    }

    /** Wild pack size (new packs). */
    private static int packButtons(App app, Gfx g, AnimalType t, Rect r, int y) {
        Ui.text(g, String.format(Locale.ROOT, "Wild pack %d-%d", t.packMin, t.packMax), r.x, y + 16, TextStyle.SMALL_BOLD,
                t.tunePackMin > 0 ? Ui.GOLD : Ui.TEXT);
        String[] names = {"min -", "min +", "max -", "max +"};
        int[] min = {-1, 1, 0, 0}, max = {0, 0, -1, 1};
        for (int i = 0; i < names.length; i++) {
            if (button(app, g, r.x + 118 + i * 56, y, 52, names[i])) {
                int least = t.packMin + min[i];
                Tuning.setPack(t, least, Math.max(least, t.packMax + max[i]));
                tuneDirty = true;
            }
        }
        label(g, String.format(Locale.ROOT, "creatures.csv %d-%d; new packs only. Hero: when unlocked.",
                t.csvPackMin, t.csvPackMax), r.x, y + 34);
        return y + 44;
    }

    /** Tune tab, second page: attack speed, movement speed, reach and size, one row each (click to pick). */
    private static void bodyCells(App app, Gfx g, World w, AnimalType t, Rect r, int y) {
        String[] values = {String.format(Locale.ROOT, "a hit every %.2f s", t.atk),
                String.format(Locale.ROOT, "%.1f tiles a second", t.speed / w.ts),
                String.format(Locale.ROOT, "%.2f tiles", t.reach), String.format(Locale.ROOT, "%.2f tiles", t.size)};
        for (int i = 0; i < BODY_NAMES.length; i++) {
            int cell = Tuning.ATTACK_SPEED + i, ry = y + i * 22;
            double m = t.tune[cell];
            g.setColor(cell == tuneCell ? Rgb.of(90, 110, 150) : Ui.BUTTON);
            g.fillRoundRect(r.x, ry, r.w, 20, 6, 6);
            Ui.text(g, BODY_NAMES[i], r.x + 6, ry + 14, TextStyle.SMALL_BOLD, Ui.TEXT);
            Ui.text(g, values[i], r.x + 126, ry + 14, TextStyle.SMALL, Ui.TEXT);
            Ui.textRight(g, String.format(Locale.ROOT, "x%.2f", m), r.x + r.w - 6, ry + 14, TextStyle.SMALL, m != 1 ? Ui.GOLD : Ui.TEXT);
            if (Ui.hover(app.keyH, r.x, ry, r.w, 20) && app.mouseH.leftClickClicked) {
                app.mouseH.consumeLeftClick();
                tuneCell = cell;
            }
        }
    }

    /** A stat with a decimal under 100 (a mouse hits for 5.2), else the game's short form (1.09K). */
    private static String stat(double v) {
        return v < 100 ? String.format(Locale.ROOT, "%.1f", v) : Text.num(v);
    }

    private static void world(App app, Gfx g, World w, Rect r) {
        int half = (r.w - 8) / 2, x2 = r.x + half + 8, y = r.y;
        label(g, String.format(Locale.ROOT, "Clock %02d:%02d, day %d", (int) w.clockHours(), (int) (w.clockHours() * 60) % 60,
                w.day()), r.x, y + 12);
        y += 20;
        int[] hours = {6, 9, 12, 18, 20, 0};
        int hw = (r.w - 5 * 6) / 6;
        for (int i = 0; i < hours.length; i++) {
            if (button(app, g, r.x + i * (hw + 6), y, hw, hours[i] + "h")) {
                DevTools.setClock(w, hours[i]);
            }
        }
        y += 34;
        AdventureMode adv = w.mode instanceof AdventureMode a ? a : null;
        if (button(app, g, r.x, y, half, "Next season") && adv != null) {
            adv.debugNextSeason();
        }
        if (button(app, g, x2, y, half, "Respawn every boss now") && adv != null) {
            adv.debugRespawnAll();
        }
        y += 32;
        if (button(app, g, r.x, y, half, "Open every gate (run)") && adv != null) {
            adv.debugOpenGates();
        }
        DebugFlags.openGates = toggle(app, g, x2, y, half, "Open gates at run start", DebugFlags.openGates);
        y += 32;
        DebugFlags.infighting = toggle(app, g, r.x, y, half, "Wild infighting", DebugFlags.infighting);
        DebugFlags.weakGuards = toggle(app, g, x2, y, half, "Weak gate mini bosses", DebugFlags.weakGuards);
        y += 32;
        DebugFlags.weakPhoenix = toggle(app, g, r.x, y, half, "Weak phoenix", DebugFlags.weakPhoenix);
        DebugFlags.feathers = toggle(app, g, x2, y, half, "Wind Feathers at start", DebugFlags.feathers);
        y += 32;
        label(g, "Boss respawn " + (int) DebugFlags.bossRespawn + " s", r.x, y + 18);
        if (button(app, g, r.x + 150, y, 60, "10 s")) {
            DebugFlags.bossRespawn = 10;
        }
        if (button(app, g, r.x + 216, y, 60, "300 s")) {
            DebugFlags.bossRespawn = 300;
        }
        y += 30;
        label(g, "Phoenix respawn " + (int) DebugFlags.phoenixRespawn + " s", r.x, y + 18);
        if (button(app, g, r.x + 150, y, 60, "3 s")) {
            DebugFlags.phoenixRespawn = 3;
        }
        if (button(app, g, r.x + 216, y, 60, "300 s")) {
            DebugFlags.phoenixRespawn = 300;
        }
        y += 38;
        Ui.text(g, "Teleport", r.x, y + 12, TextStyle.SMALL_BOLD, Ui.GOLD);
        y += 18;
        if (button(app, g, r.x, y, r.w, teleportArmed ? "Click in the game view..." : "Teleport: next click in the game view")) {
            teleportArmed = !teleportArmed;
        }
        y += 32;
        if (adv != null) {
            int zones = adv.info().zones, zw = (r.w - 4 * 6) / 5;
            for (int z = 0; z < zones; z++) {
                int bx = r.x + (z % 5) * (zw + 6), by = y + (z / 5) * 30;
                if (button(app, g, bx, by, zw, "Zone " + (z + 1))) {
                    DevTools.teleportToZone(w, adv, z);
                }
            }
            y += ((zones + 4) / 5) * 30 + 4;
            for (int z = 0; z < zones; z++) {
                int bx = r.x + (z % 5) * (zw + 6), by = y + (z / 5) * 30;
                if (button(app, g, bx, by, zw, "Lair " + (z + 1))) {
                    DevTools.teleportToLair(w, adv, z);
                }
            }
        }
    }

    private static void overlays(App app, Gfx g, World w, Rect r) {
        int y = r.y;
        DevMode.overlays = toggle(app, g, r.x, y, r.w, "Overlays and every number (F10)", DevMode.overlays);
        y += 36;
        String[] names = DebugOverlay.NAMES;
        int half = (r.w - 8) / 2;
        for (int i = 0; i < names.length; i++) {
            int bx = r.x + (i % 2) * (half + 8), by = y + (i / 2) * 32;
            DebugOverlay.on[i] = toggle(app, g, bx, by, half, names[i], DebugOverlay.on[i]);
        }
        y += ((names.length + 1) / 2) * 32 + 10;
        for (String line : DebugOverlay.statsLines(app, w)) {
            label(g, line, r.x, y);
            y += 16;
        }
    }

    private static void autopilot(App app, Gfx g, World w, Rect r) {
        int y = r.y;
        AutoPilot ap = app.getAutoPilot();
        label(g, ap == null ? "Autopilot: off"
                : "Autopilot: " + ap.mode() + (ap.isLive() ? " (started here)" : " (from the launch flags)"), r.x, y + 12);
        y += 22;
        int bw = (r.w - 3 * 6) / 4;
        for (int i = 0; i < AP_MODES.length; i++) {
            int bx = r.x + (i % 4) * (bw + 6), by = y + (i / 4) * 30;
            boolean current = ap != null && ap.mode().equals(AP_MODES[i]);
            if (button(app, g, bx, by, bw, (current ? "> " : "") + AP_MODES[i])) {
                if (ap != null && ap.isLive()) {
                    ap.setMode(AP_MODES[i].equals("hunt") ? "" : AP_MODES[i]);
                } else {
                    app.setAutoPilot(AutoPilot.live(app, AP_MODES[i].equals("hunt") ? "" : AP_MODES[i], DevTools.shotsDir()));
                }
            }
        }
        y += 66;
        int half = (r.w - 8) / 2;
        if (button(app, g, r.x, y, half, "Stop the autopilot") && ap != null) {
            app.setAutoPilot(null);
        }
        if (button(app, g, r.x + half + 8, y, half, "Screenshot now")) {
            DevTools.screenshot(app);
        }
        y += 32;
        if (ap != null) {
            ap.periodicShots = toggle(app, g, r.x, y, half, "Capture every 6 s", ap.periodicShots);
        }
        String script = System.getProperty("jn.autopilot.clicks", "");
        if (button(app, g, r.x + half + 8, y, half, "Replay the click script") && !script.isEmpty()) {
            if (ap == null) {
                ap = AutoPilot.live(app, "idle", DevTools.shotsDir());
                app.setAutoPilot(ap);
            }
            ap.runClicks(script);
        }
        y += 40;
        if (ap != null && !ap.doing().isEmpty()) {
            label(g, "Now: " + ap.doing(), r.x, y);
            y += 24;
        }
        for (String line : AP_HELP) {
            label(g, line, r.x, y);
            y += 16;
        }
        label(g, "Screenshots: " + DevTools.shotsDir().getAbsolutePath(), r.x, y);
        y += 16;
        label(g, "Click script (-Djn.autopilot.clicks): " + (script.isEmpty() ? "none" : script), r.x, y);
    }

    private static void tools(App app, Gfx g, Rect r) {
        int y = r.y;
        label(g, "Balance simulator (separate process, the game keeps running):", r.x, y + 12);
        y += 20;
        String[] modes = {"report", "camp", "cost", "solo", "phoenix", "gold"};
        int bw = (r.w - 2 * 6) / 3;
        boolean busy = DevTools.toolRunning();
        for (int i = 0; i < modes.length; i++) {
            int bx = r.x + (i % 3) * (bw + 6), by = y + (i / 3) * 30;
            if (btn(app, g, bx, by, bw, modes[i], !busy)) {
                DevTools.runBalanceSim(modes[i].equals("report") ? "" : modes[i], null);
            }
        }
        y += 64;
        AnimalType t = selected >= 0 ? AnimalType.values()[selected] : null;
        int half = (r.w - 8) / 2;
        if (btn(app, g, r.x, y, half, t == null ? "probe (pick in Spawn)" : "probe " + t.id, !busy && t != null)) {
            DevTools.runBalanceSim("probe", t.id);
        }
        if (btn(app, g, r.x + half + 8, y, half, "tune (~25 min, writes csv)", !busy)) {
            DevTools.runBalanceSim("tune", null);
        }
        y += 32;
        if (btn(app, g, r.x, y, half, "World picture (PNG)", !busy)) {
            DevTools.runWorldPicture();
        }
        if (btn(app, g, r.x + half + 8, y, half, "Stop the tool", busy)) {
            DevTools.stopTool();
        }
        y += 34;
        lines(g, new Rect(r.x, y, r.w, r.h - (y - r.y)), DevTools.toolOutput(), DevTools.toolStatus());
    }

    private static void bots(App app, Gfx g, World w, Rect r) {
        int y = r.y;
        boolean pages = w.bots.size() > 3;
        int pw = pages ? 96 : 0;
        DebugFlags.bots = toggle(app, g, r.x, y, r.w - (pages ? pw + 6 : 0), "Bot shamans (applies when a run starts)", DebugFlags.bots);
        if (botPage >= w.bots.size()) {
            botPage = 0;
        }
        if (pages && button(app, g, r.x + r.w - pw, y, pw, "Bots " + (botPage + 1) + "-" + Math.min(w.bots.size(), botPage + 3) + " >")) {
            botPage = botPage + 3 < w.bots.size() ? botPage + 3 : 0;
        }
        y += 32;
        if (w.bots.isEmpty()) {
            label(g, "No bot shamans in this run (Adventure only).", r.x, y + 12);
            return;
        }
        int bw = (r.w - 4 * 6) / 5;
        for (BotShaman b : w.bots.subList(botPage, Math.min(w.bots.size(), botPage + 3))) {
            g.setColor(b.color);
            g.fillRect(r.x, y + 2, 6, 30);
            label(g, "   " + b.name + " (" + b.personality.displayName + ") "
                    + (b.unit != null ? "here" : b.dead ? "fallen" : "far") + ", lv " + b.level + ", zone " + (b.zone + 1)
                    + ", army " + b.armySize() + "/" + b.armyCap(), r.x, y + 12);
            label(g, "   power " + Text.num(b.power()) + ", essence " + Text.num(b.essence) + ", kills " + Text.whole(b.kills) + ", deaths "
                    + b.deaths + ": " + (b.dead ? "back in " + (int) b.respawnTimer + " s" : b.goal), r.x, y + 28);
            y += 36;
            boolean hostile = w.diplomacy.hostile(b.team, Unit.TEAM_PLAYER);
            if (button(app, g, r.x, y, bw, "Go to")) {
                DevTools.teleport(w, b.x, b.y);
            }
            if (button(app, g, r.x + (bw + 6), y, bw, "Bring")) {
                DevTools.bringBot(w, b);
            }
            if (button(app, g, r.x + 2 * (bw + 6), y, bw, "+5 lv")) {
                DevTools.botLevels(b, 5);
            }
            if (button(app, g, r.x + 3 * (bw + 6), y, bw, hostile ? "Peace" : "Hostile")) {
                if (hostile) {
                    w.diplomacy.makePeace(b.team, Unit.TEAM_PLAYER);
                } else {
                    w.diplomacy.setHostile(b.team, Unit.TEAM_PLAYER, 600);
                }
            }
            if (button(app, g, r.x + 4 * (bw + 6), y, bw, "Kill") && !b.dead) {
                b.die("the debug panel");
            }
            y += 34;
            int hw = (r.w - 6) / 2;
            if (button(app, g, r.x, y, hw, "Personality: " + b.personality.displayName)) {
                var all = Personality.values();
                b.personality = all[(b.personality.ordinal() + 1) % all.length];
            }
            boolean ally = w.diplomacy.allied(b.team, Unit.TEAM_PLAYER);
            if (button(app, g, r.x + hw + 6, y, hw, ally ? "End alliance" : "Ally (" + w.diplomacy.relationWithPlayer(b.team) + ")")) {
                if (ally) {
                    w.diplomacy.breakAlliance(b.team, Unit.TEAM_PLAYER);
                } else {
                    w.diplomacy.ally(b.team, Unit.TEAM_PLAYER, 300);
                }
            }
            y += 34;
        }
        label(g, "Bring: the bot comes next to you.", r.x, y + 12);
        label(g, "Hostile: you and it fight for 10 min.", r.x, y + 28);
    }

    /** Scrolling text lines (newest at the bottom; the wheel scrolls back). */
    private static void lines(Gfx g, Rect r, List<String> lines, String title) {
        Ui.text(g, title, r.x, r.y + 12, TextStyle.SMALL_BOLD, Ui.GOLD);
        int rowH = 15, rows = (r.h - 24) / rowH;
        logScroll = Math.max(0, Math.min(Math.max(0, lines.size() - rows), logScroll - wheel * 3));
        int end = lines.size() - logScroll, start = Math.max(0, end - rows);
        TextStyle f = MONO;
        g.setFont(f);
        for (int i = start; i < end; i++) {
            String s = lines.get(i);
            Ui.text(g, Ui.fit(g, s, f, r.w), r.x, r.y + 30 + (i - start) * rowH, f, Ui.TEXT);
        }
    }
}
