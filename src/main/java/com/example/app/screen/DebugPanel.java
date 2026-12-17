package com.example.app.screen;

import com.example.app.ui.AwtColor;
import com.example.app.GameCanvas;
import com.example.app.debug.AutoPilot;
import com.example.app.debug.DebugFlags;
import com.example.app.debug.DebugOverlay;
import com.example.app.debug.DevMode;
import com.example.app.debug.DevTools;
import com.example.app.debug.LogCapture;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Tuning;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.handler.KeyHandler;
import com.example.app.ui.Gui;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Debug panel (F12, development only, see {@link DevMode}): every tool used to build and test the game, at run time.
 * Tabs: cheats, the army and its heroes, spawning, the world (clock, seasons, bosses, teleport), overlays, the autopilot, the dev tools
 * (balance simulator, world picture) and the console log. Immediate-mode UI like the other panels.
 */
public final class DebugPanel {

    public static final String[] TABS = {"Cheats", "Army", "Spawn", "World", "Overlays", "Autopilot", "Tools", "Log", "Bots", "Tune"};
    private static int tab;
    /** Spawn tab: species filter, scroll, selection and pack size. */
    private static final StringBuilder search = new StringBuilder();
    private static boolean typing;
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
    private static final String[] AP_MODES = {"hunt", "travel", "boss", "merchant", "fly", "phoenix", "idle"};

    public static final int W = 372;

    private DebugPanel() {
    }

    public static int x(GameCanvas gc) {
        return gc.screenWidth - W - 8;
    }

    /** Pointer over the panel: the game ignores the wheel and clicks there. */
    public static boolean covers(GameCanvas gc) {
        return DevMode.panel && gc.mouseMH.getScreenX() >= x(gc);
    }

    /** Before the world update: wheel, typing, teleport clicks in the game view. */
    public static void update(GameCanvas gc, World w) {
        if (!DevMode.panel) {
            if (typing) {
                typing = false;
                gc.keyH.capturing = false;
            }
            return;
        }
        if (covers(gc)) {
            wheel += gc.mouseH.wheel;
            gc.mouseH.wheel = 0;
        }
        if (typing) {
            int c = gc.keyH.getLastKeyCode();
            if (c == KeyHandler.ERASE && search.length() > 0) {
                search.setLength(search.length() - 1);
            } else if (c == '\n' || c == KeyHandler.ESCAPE) {
                typing = false;
            } else if (c >= 32 && c < 127 && search.length() < 20) {
                search.append((char) c);
                scroll = 0;
            }
            gc.keyH.capturing = typing;
        }
        if (teleportArmed && !covers(gc) && gc.mouseH.leftClickClicked && w.player != null) {
            gc.mouseH.consumeLeftClick();
            teleportArmed = false;
            double tx = w.camera.getCameraWorldX() + gc.mouseMH.getScreenX();
            double ty = w.camera.getCameraWorldY() + gc.mouseMH.getScreenY();
            DevTools.teleport(w, tx, ty);
        }
    }

    public static void draw(GameCanvas gc, Graphics2D g, World w) {
        int x = x(gc), y = 8, h = gc.screenHeight - 16;
        // 4.20.32 (the user, #36): see-through like the other menus; the HUD is not drawn under it (PlayScreen)
        Gui.panel(g, x, y, W, h, Gui.PANEL_SEE);
        Gui.text(g, "Debug (F12)   overlays F10", x + 14, y + 24, Gui.BODY_BOLD, new Color(120, 230, 140));
        Gui.textRight(g, gc.getFps() + " FPS", x + W - 14, y + 24, Gui.SMALL_BOLD, Gui.TEXT);
        int bw = (W - 28 - 3 * 6) / 4;
        for (int i = 0; i < TABS.length; i++) {
            int bx = x + 14 + (i % 4) * (bw + 6), by = y + 36 + (i / 4) * 30;
            String label = TABS[i];
            if (btn(gc, g, bx, by, bw, label, true)) {
                tab = i;
                logScroll = 0;
            }
        }
        int cy = y + 44 + ((TABS.length + 3) / 4) * 30;
        Rect r = new Rect(x + 14, cy, W - 28, h - (cy - y) - 10);
        switch (tab) {
            case 0 -> cheats(gc, g, w, r);
            case 1 -> army(gc, g, w, r);
            case 2 -> spawn(gc, g, w, r);
            case 3 -> world(gc, g, w, r);
            case 4 -> overlays(gc, g, w, r);
            case 5 -> autopilot(gc, g, w, r);
            case 6 -> tools(gc, g, r);
            case 7 -> lines(g, r, LogCapture.last(400), "Console (last 400 lines, wheel to scroll)");
            case 8 -> bots(gc, g, w, r);
            default -> tune(gc, g, w, r);
        }
        wheel = 0;
    }

    private record Rect(int x, int y, int w, int h) {
    }

    // ------------------------------------------------------------------ widgets

    /** A compact button (small bold font); the current tab and on switches are drawn gold. */
    private static boolean btn(GameCanvas gc, Graphics2D g, int x, int y, int w, String label, boolean enabled) {
        return btn(gc, g, x, y, w, label, enabled, label.startsWith("[x]") || label.equals(TABS[tab]));
    }

    private static boolean btn(GameCanvas gc, Graphics2D g, int x, int y, int w, String label, boolean enabled, boolean gold) {
        boolean hover = enabled && Gui.hover(gc, x, y, w, 24);
        g.setColor(!enabled ? Gui.BUTTON_DISABLED : (hover ? Gui.BUTTON_HOVER : Gui.BUTTON));
        g.fillRoundRect(x, y, w, 24, 8, 8);
        g.setColor(hover ? Gui.GOLD : new Color(110, 110, 120));
        g.drawRoundRect(x, y, w, 24, 8, 8);
        Font f = Gui.SMALL_BOLD;
        g.setFont(f);
        String s = Gui.fit(g, label, f, w - 8);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(enabled ? (gold ? Gui.GOLD : Gui.TEXT) : Gui.MUTED);
        g.drawString(s, x + (w - fm.stringWidth(s)) / 2, y + 17);
        if (hover && gc.mouseH.leftClickClicked) {
            gc.mouseH.consumeLeftClick();
            return true;
        }
        return false;
    }

    private static boolean toggle(GameCanvas gc, Graphics2D g, int x, int y, int w, String label, boolean value) {
        boolean click = btn(gc, g, x, y, w, (value ? "[x] " : "[ ] ") + label, true);
        return click != value;
    }

    private static boolean button(GameCanvas gc, Graphics2D g, int x, int y, int w, String label) {
        return btn(gc, g, x, y, w, label, true);
    }

    private static void label(Graphics2D g, String s, int x, int y) {
        g.setFont(Gui.SMALL);
        Gui.text(g, Gui.fit(g, s, Gui.SMALL, W - 28), x, y, Gui.SMALL, Gui.MUTED);
    }

    // ------------------------------------------------------------------ tabs

    private static void cheats(GameCanvas gc, Graphics2D g, World w, Rect r) {
        int half = (r.w - 8) / 2, x2 = r.x + half + 8, y = r.y;
        DebugFlags.god = toggle(gc, g, r.x, y, half, "God mode", DebugFlags.god);
        DebugFlags.fastMove = toggle(gc, g, x2, y, half, "Hold C: run x4", DebugFlags.fastMove);
        y += 32;
        boolean alive = w.player != null && !w.player.dead;
        if (button(gc, g, r.x, y, half, "Heal shaman and army") && alive) {
            DevTools.healAll(w);
        }
        if (button(gc, g, x2, y, half, "Kill wild within 12 tiles") && alive) {
            DevTools.killNearby(w, 12);
        }
        y += 32;
        // 4.20.44 (the user, #39): the shaman's level goes up and down, and the game's speed
        Gui.text(g, "Your level " + w.level, r.x, y + 17, Gui.SMALL_BOLD, Gui.TEXT);
        int lw = (r.w - 92 - 5 * 4) / 6;
        for (int i = 0; i < LEVEL_STEPS.length; i++) {
            if (button(gc, g, r.x + 92 + i * (lw + 4), y, lw, (LEVEL_STEPS[i] > 0 ? "+" : "") + LEVEL_STEPS[i]) && alive) {
                DevTools.changeLevel(w, LEVEL_STEPS[i]);
            }
        }
        y += 32;
        Gui.text(g, "Game speed", r.x, y + 17, Gui.SMALL_BOLD, DebugFlags.gameSpeed != 1 ? Gui.GOLD : Gui.TEXT);
        int first = 64, sw = (r.w - 92 - first - 4 * 4) / 4;
        for (int i = 0; i < SPEEDS.length; i++) {
            if (btn(gc, g, i == 0 ? r.x + 92 : r.x + 96 + first + (i - 1) * (sw + 4), y, i == 0 ? first : sw, SPEED_NAMES[i], true, DebugFlags.gameSpeed == SPEEDS[i])) {
                DebugFlags.gameSpeed = SPEEDS[i];
                System.out.println("[DEBUG] game speed " + SPEED_NAMES[i]);
            }
        }
        // The shaman's damage per hit (4.20.20)
        y += 32;
        double atk = DebugFlags.shamanAttack;
        Gui.text(g, "Shaman attack" + (alive ? ": " + stat(w.player.dmg) + " per hit" : "")
                + (atk != 1 ? "  (x" + (atk < 100 ? String.format(Locale.ROOT, "%.2f", atk) : Gui.num(atk)) + ")" : ""), r.x, y + 10,
                Gui.SMALL_BOLD, atk != 1 ? Gui.GOLD : Gui.TEXT);
        y += 18;
        int aw = (r.w - 5 * 4) / 6;
        for (int i = 0; i < ATTACK_FACTORS.length; i++) {
            double f = ATTACK_FACTORS[i];
            if (button(gc, g, r.x + i * (aw + 4), y, aw, f == 0 ? "Reset" : "x" + (f == (int) f ? String.valueOf((int) f) : String.valueOf(f))) && alive) {
                DevTools.shamanAttack(w, f);
            }
        }
        y += 32;
        SaveData save = SaveData.get();
        if (button(gc, g, r.x, y, half, "+1 000 essence (camp)")) {
            save.essence += 1000;
            save.save();
        }
        if (button(gc, g, x2, y, half, "+100 000 essence (camp)")) {
            save.essence = (int) Math.min(Integer.MAX_VALUE, save.essence + 100_000L);
            save.save();
        }
        y += 32;
        if (button(gc, g, r.x, y, half, "+1 000 gold") && alive) {
            w.addGold(1000);
        }
        if (button(gc, g, x2, y, half, "Unlock every hero")) {
            DevTools.unlockHeroes(w);
        }
        y += 32;
        if (button(gc, g, r.x, y, half, "Camp ranks: all max")) {
            for (Upgrade u : Upgrade.values()) {
                save.upgrades[u.ordinal()] = u.maxRank;
            }
            save.save();
        }
        if (button(gc, g, x2, y, half, "Camp ranks: all 0")) {
            java.util.Arrays.fill(save.upgrades, 0);
            save.save();
        }
        y += 32;
        if (button(gc, g, r.x, y, half, "Reveal the whole map") && w.fog != null) {
            DevTools.revealFog(w);
        }
        if (button(gc, g, x2, y, half, "Fill army (zone's best)") && alive) {
            DevTools.fillArmy(w);
        }
        y += 40;
        label(g, String.format(Locale.ROOT, "xp %s / %s   army %d / %d   essence (camp) %s",
                Gui.num(w.xp), Gui.num(w.xpForNext()), w.army.size(), w.army.cap, Gui.num(save.essence)), r.x, y);
        y += 18;
        label(g, "Camp ranks apply when the next run starts.", r.x, y);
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
     * Army tab (4.20.44, the user, #39): "add possibility to kill our army and fill our army with what we want, also add
     * which specie we want to our army", and the level of its heroes.
     */
    private static void army(GameCanvas gc, Graphics2D g, World w, Rect r) {
        int y = speciesList(gc, g, r, r.y, Math.max(4, (r.h - 250) / 20), false);
        AnimalType t = selected >= 0 ? AnimalType.values()[selected] : null;
        boolean alive = w.player != null && !w.player.dead, can = t != null && alive;
        long same = t == null ? 0 : w.army.minions.stream().filter(u -> u.type == t).count();
        label(g, (t == null ? "Click a species." : t.displayName + ": " + same + " in your army.") + "   Army " + w.army.size() + " / " + w.army.cap, r.x, y + 4);
        y += 14;
        int third = (r.w - 16) / 3, half = (r.w - 8) / 2;
        if (btn(gc, g, r.x, y, third, "Add one", can)) {
            DevTools.addToArmy(w, t, 1);
        }
        if (btn(gc, g, r.x + third + 8, y, third, "Fill the army", can)) {
            DevTools.addToArmy(w, t, Integer.MAX_VALUE);
        }
        if (btn(gc, g, r.x + 2 * (third + 8), y, third, "Replace it all", can)) {
            DevTools.replaceArmy(w, t);
        }
        y += 30;
        if (btn(gc, g, r.x, y, half, "Kill my army", alive)) {
            DevTools.killArmy(w, false);
        }
        if (btn(gc, g, r.x + half + 8, y, half, "Kill my heroes", alive)) {
            DevTools.killArmy(w, true);
        }
        y += 34;
        boolean unlocked = t != null && w.heroes.isUnlocked(t);
        int level = unlocked ? w.heroes.level(t) : 0;
        Gui.text(g, t == null ? "Hero level" : "Hero " + t.displayName + (unlocked ? String.format(Locale.ROOT, ": level %d, strength x%.1f",
                level, com.example.app.game.HeroRoster.strength(level)) : ": locked"), r.x, y + 12, Gui.SMALL_BOLD, unlocked ? Gui.GOLD : Gui.TEXT);
        y += 18;
        int hw = (r.w - 5 * 4) / 6, max = com.example.app.game.HeroRoster.MAX_LEVEL;
        int[] to = {0, level - 10, level - 1, level + 1, level + 10, max};
        String[] names = {"0", "-10", "-1", "+1", "+10", String.valueOf(max)};
        for (int i = 0; i < to.length; i++) {
            if (btn(gc, g, r.x + i * (hw + 4), y, hw, names[i], can)) {
                DevTools.heroLevel(w, t, to[i]);
            }
        }
        y += 30;
        boolean out = t != null && w.heroes.deployed[t.ordinal()];
        if (btn(gc, g, r.x, y, half, out ? "Call this hero back" : "Deploy this hero", can)) {
            DevTools.toggleHero(w, t);
        }
        Gui.textRight(g, "Heroes " + w.heroes.deployedCount() + " / " + com.example.app.game.HeroRoster.MAX_DEPLOYED, r.x + r.w - 4, y + 17, Gui.SMALL, Gui.MUTED);
        y += 34;
        label(g, DevTools.armyNote.isEmpty() ? "Hero levels are kept in your save." : DevTools.armyNote, r.x, y + 8);
    }

    private static void spawn(GameCanvas gc, Graphics2D g, World w, Rect r) {
        int y = speciesList(gc, g, r, r.y, Math.max(4, (r.h - 200) / 20), false);
        AnimalType t = selected >= 0 ? AnimalType.values()[selected] : null;
        label(g, t == null ? "Click a species." : "Selected: " + t.displayName + String.format(Locale.ROOT,
                "  (wild %s hp, %s dmg)", Gui.num(t.hp), Gui.num(t.dmg)), r.x, y + 4);
        y += 14;
        int third = (r.w - 16) / 3;
        if (button(gc, g, r.x, y, 40, "-")) {
            packCount = Math.max(1, packCount - 1);
        }
        Gui.textCentered(g, "x" + packCount, r.x + 60, y + 18, Gui.BODY_BOLD, Gui.TEXT);
        if (button(gc, g, r.x + 80, y, 40, "+")) {
            packCount = Math.min(40, packCount + 1);
        }
        angry = toggle(gc, g, r.x + 130, y, r.w - 130, "Angry (charges the shaman)", angry);
        y += 32;
        boolean alive = w.player != null && !w.player.dead;
        if (button(gc, g, r.x, y, third, "Spawn pack") && t != null && alive) {
            DevTools.spawn(w, t, packCount, angry);
        }
        if (button(gc, g, r.x + third + 8, y, third, "Zone boss") && t != null && alive && w.mode instanceof AdventureMode adv) {
            adv.debugSpawnBoss(t.zone);
        }
        if (button(gc, g, r.x + 2 * (third + 8), y, third, "Gate mini boss") && t != null && alive && w.mode instanceof AdventureMode adv) {
            adv.debugSpawnGuard(t.zone);
        }
        // 4.20.44 (the user, #39): the simulator's odds, without fighting
        y += 32;
        if (btn(gc, g, r.x, y, r.w, t == null ? "Win chance (click a species)" : "Win chance: my army against " + packCount + " " + t.displayName,
                t != null && alive && !DevTools.oddsRunning())) {
            DevTools.winChance(w, t, packCount);
        }
        y += 42;
        if (!DevTools.oddsTitle.isEmpty()) {
            Gui.text(g, DevTools.oddsText, r.x, y, Gui.SMALL_BOLD, Gui.GOLD);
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
    private static int speciesList(GameCanvas gc, Graphics2D g, Rect r, int y, int rows, boolean tunedOnly) {
        // Search box
        g.setColor(typing ? new Color(60, 70, 95) : Gui.BUTTON);
        g.fillRoundRect(r.x, y, r.w, 26, 8, 8);
        Gui.text(g, "Search: " + search + (typing && (System.currentTimeMillis() / 400) % 2 == 0 ? "_" : ""), r.x + 8, y + 18,
                Gui.SMALL_BOLD, Gui.TEXT);
        if (Gui.hover(gc, r.x, y, r.w, 26) && gc.mouseH.leftClickClicked) {
            gc.mouseH.consumeLeftClick();
            typing = !typing;
            gc.keyH.capturing = typing;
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
            if (sel || Gui.hover(gc, r.x, ry, r.w, rowH)) {
                g.setColor(sel ? new Color(90, 110, 150) : new Color(50, 58, 75));
                g.fillRect(r.x, ry, r.w, rowH);
                if (!sel && gc.mouseH.leftClickClicked) {
                    gc.mouseH.consumeLeftClick();
                    selected = t.ordinal();
                }
            }
            String kind = t.boss ? (AnimalType.bossOfZone(t.zone) == t ? "boss" : "mini boss") : (t.isElite() ? "elite" : "");
            Gui.text(g, String.format(Locale.ROOT, "z%d  %s", t.zone + 1, t.displayName), r.x + 6, ry + 15, Gui.SMALL, Gui.TEXT);
            Gui.textRight(g, kind + "  " + t.id, r.x + r.w - 6, ry + 15, Gui.SMALL, Gui.MUTED);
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
    /** Tune tab: the attack speed, speed, reach and size are shown instead of health and damage (4.20.44). */
    private static boolean tuneBody;
    private static final String[] BODY_NAMES = {"Attack speed", "Movement speed", "Reach", "Size"};
    private static final String[] VARIANTS = {"Wild", "Army copy", "Hero"};

    /**
     * Tune tab (4.19.0, the user): health, damage and wild pack size of the selected species, for its wild state, its
     * army copy and its hero, by hand. Changes apply at once to the creatures in the world; Save writes tuning.csv.
     */
    private static void tune(GameCanvas gc, Graphics2D g, World w, Rect r) {
        int y = speciesList(gc, g, r, r.y, Math.max(4, Math.min(8, (r.h - 330) / 20)), tunedOnly);
        AnimalType t = selected >= 0 ? AnimalType.values()[selected] : null;
        if (t == null) {
            label(g, "Click a species to tune it.", r.x, y + 4);
            y += 14;
        } else {
            String kind = t.boss ? (AnimalType.bossOfZone(t.zone) == t ? "boss" : "mini boss") : (t.isElite() ? "elite" : "regular");
            String where = t.zone < Tuning.SANDBOX_ZONES ? ", sandbox" : ", auto tuned";
            Gui.text(g, Gui.fit(g, t.displayName + "  (zone " + (t.zone + 1) + " " + kind + where + ")", Gui.SMALL_BOLD, r.w), r.x, y + 6,
                    Gui.SMALL_BOLD, Gui.GOLD);
            y += 14;
            int table = y;
            if (tuneBody) {
                bodyCells(gc, g, w, t, r, y);
            }
            // Wild / army copy / hero rows: health and damage cells (click to pick), power against the zone's strongest
            AnimalType top = AnimalType.strongestOf(Math.min(t.zone, 9));
            double ref = Progression.power(top.tamedHp, top.tamedDmg / top.atk);
            double[] hps = {t.hp, t.tamedHp, t.heroHp}, dmgs = {t.dmg, t.tamedDmg, t.heroDmg};
            int c0 = r.x + 74, cw = 104;
            if (!tuneBody) {
                Gui.text(g, "Health", c0 + 4, y + 8, Gui.SMALL, Gui.MUTED);
                Gui.text(g, "Damage", c0 + cw + 8, y + 8, Gui.SMALL, Gui.MUTED);
                Gui.textRight(g, "Power", r.x + r.w - 4, y + 8, Gui.SMALL, Gui.MUTED);
            }
            y += 12;
            for (int v = 0; v < 3 && !tuneBody; v++) {
                Gui.text(g, VARIANTS[v], r.x, y + 16, Gui.SMALL_BOLD, Gui.TEXT);
                for (int c = 0; c < 2; c++) {
                    int cell = v * 2 + c, cx = c0 + c * (cw + 4);
                    boolean on = cell == tuneCell || (tuneBoth && cell / 2 == tuneCell / 2);
                    g.setColor(on ? new Color(90, 110, 150) : Gui.BUTTON);
                    g.fillRoundRect(cx, y, cw, 22, 6, 6);
                    double m = t.tune[cell];
                    String s = stat(c == 0 ? hps[v] : dmgs[v]) + String.format(Locale.ROOT, "  x%.2f", m);
                    Gui.text(g, Gui.fit(g, s, Gui.SMALL, cw - 8), cx + 5, y + 15, Gui.SMALL, m != 1 ? Gui.GOLD : Gui.TEXT);
                    if (Gui.hover(gc, cx, y, cw, 22) && gc.mouseH.leftClickClicked) {
                        gc.mouseH.consumeLeftClick();
                        tuneCell = cell;
                    }
                }
                double p = Progression.power(hps[v], dmgs[v] / t.atk) / ref;
                Gui.textRight(g, p >= 100 ? String.format(Locale.ROOT, "x%.0f", p) : String.format(Locale.ROOT, "x%.2f", p),
                        r.x + r.w - 4, y + 15, Gui.SMALL, Gui.TEXT);
                y += 26;
            }
            int half = (r.w - 8) / 2;
            y = table + 90;
            label(g, tuneBody ? "The same for the wild one, the army copy and the hero." : "Power vs the army copy of " + top.displayName + ", the zone's strongest", r.x, y + 6);
            y += 14;
            if (!tuneBody) {
                tuneBoth = toggle(gc, g, r.x, y, half, "Both together", tuneBoth);
            }
            if (button(gc, g, tuneBody ? r.x : r.x + half + 8, y, tuneBody ? r.w : half, tuneBody ? "Back to health and damage" : "Speeds, reach, size...")) {
                tuneBody = !tuneBody;
                tuneCell = tuneBody ? Tuning.ATTACK_SPEED : Tuning.WILD_HP;
            }
            boolean pair = tuneBoth && !tuneBody;
            y += 30;
            // Multiply the picked cell (or row)
            int fw = (r.w - 5 * 4) / 6;
            for (int i = 0; i < FACTORS.length; i++) {
                if (button(gc, g, r.x + i * (fw + 4), y, fw, "x" + (FACTORS[i] == (int) FACTORS[i] ? String.valueOf((int) FACTORS[i]) : String.valueOf(FACTORS[i])))) {
                    Tuning.change(w, t, tuneCell, FACTORS[i]);
                    if (pair) {
                        Tuning.change(w, t, tuneCell ^ 1, FACTORS[i]);
                    }
                    tuneDirty = true;
                }
            }
            y += 30;
            if (button(gc, g, r.x, y, half, pair ? "Reset row" : "Reset cell")) {
                Tuning.change(w, t, tuneCell, 0);
                if (pair) {
                    Tuning.change(w, t, tuneCell ^ 1, 0);
                }
                tuneDirty = true;
            }
            if (button(gc, g, r.x + half + 8, y, half, "Reset species")) {
                Tuning.reset(w, t);
                tuneDirty = true;
            }
            y += 30;
            // Wild pack size (new packs)
            boolean packTuned = t.tunePackMin > 0;
            Gui.text(g, String.format(Locale.ROOT, "Wild pack %d-%d", t.packMin, t.packMax), r.x, y + 16, Gui.SMALL_BOLD,
                    packTuned ? Gui.GOLD : Gui.TEXT);
            int bx = r.x + 118;
            String[] pl = {"min -", "min +", "max -", "max +"};
            for (int i = 0; i < 4; i++) {
                if (button(gc, g, bx + i * 56, y, 52, pl[i])) {
                    int min = t.packMin + (i == 0 ? -1 : i == 1 ? 1 : 0), max = t.packMax + (i == 2 ? -1 : i == 3 ? 1 : 0);
                    Tuning.setPack(t, min, Math.max(min, max));
                    tuneDirty = true;
                }
            }
            y += 28;
            label(g, String.format(Locale.ROOT, "creatures.csv %d-%d; new packs only. Hero: when unlocked.",
                    t.csvPackMin, t.csvPackMax), r.x, y + 6);
            y += 16;
        }
        int third = (r.w - 16) / 3;
        if (button(gc, g, r.x, y, third, tuneDirty ? "Save *" : "Save")) {
            Tuning.save();
            tuneDirty = false;
        }
        tunedOnly = toggle(gc, g, r.x + third + 8, y, third, "Tuned only", tunedOnly);
        int tuned = 0;
        for (AnimalType s : AnimalType.values()) {
            tuned += Tuning.tuned(s) ? 1 : 0;
        }
        Gui.textRight(g, tuned + " species tuned", r.x + r.w - 4, y + 17, Gui.SMALL, Gui.MUTED);
        y += 30;
        label(g, Tuning.lastSave.isEmpty() ? "Zones 1-2 = your sandbox: Save, then Tools > tune." : Tuning.lastSave, r.x, y + 6);
    }

    /** Tune tab, second page (4.20.44, the user, #39): attack speed, movement speed, reach and size, one row each (click to pick). */
    private static void bodyCells(GameCanvas gc, Graphics2D g, World w, AnimalType t, Rect r, int y) {
        String[] values = {String.format(Locale.ROOT, "a hit every %.2f s", t.atk), String.format(Locale.ROOT, "%.1f tiles a second", t.speed / w.ts),
                String.format(Locale.ROOT, "%.2f tiles", t.reach), String.format(Locale.ROOT, "%.2f tiles", t.size)};
        for (int i = 0; i < BODY_NAMES.length; i++) {
            int cell = Tuning.ATTACK_SPEED + i, ry = y + i * 22;
            double m = t.tune[cell];
            g.setColor(cell == tuneCell ? new Color(90, 110, 150) : Gui.BUTTON);
            g.fillRoundRect(r.x, ry, r.w, 20, 6, 6);
            Gui.text(g, BODY_NAMES[i], r.x + 6, ry + 14, Gui.SMALL_BOLD, Gui.TEXT);
            Gui.text(g, values[i], r.x + 126, ry + 14, Gui.SMALL, Gui.TEXT);
            Gui.textRight(g, String.format(Locale.ROOT, "x%.2f", m), r.x + r.w - 6, ry + 14, Gui.SMALL, m != 1 ? Gui.GOLD : Gui.TEXT);
            if (Gui.hover(gc, r.x, ry, r.w, 20) && gc.mouseH.leftClickClicked) {
                gc.mouseH.consumeLeftClick();
                tuneCell = cell;
            }
        }
    }

    /** A stat with a decimal under 100 (a mouse hits for 5.2), else the game's short form (1.09K). */
    private static String stat(double v) {
        return v < 100 ? String.format(Locale.ROOT, "%.1f", v) : Gui.num(v);
    }

    private static void world(GameCanvas gc, Graphics2D g, World w, Rect r) {
        int half = (r.w - 8) / 2, x2 = r.x + half + 8, y = r.y;
        label(g, String.format(Locale.ROOT, "Clock %02d:%02d, day %d", (int) w.clockHours(), (int) (w.clockHours() * 60) % 60, w.day()), r.x, y + 12);
        y += 20;
        int[] hours = {6, 9, 12, 18, 20, 0};
        int hw = (r.w - 5 * 6) / 6;
        for (int i = 0; i < hours.length; i++) {
            if (button(gc, g, r.x + i * (hw + 6), y, hw, hours[i] + "h")) {
                DevTools.setClock(w, hours[i]);
            }
        }
        y += 34;
        AdventureMode adv = w.mode instanceof AdventureMode a ? a : null;
        if (button(gc, g, r.x, y, half, "Next season") && adv != null) {
            adv.debugNextSeason();
        }
        if (button(gc, g, x2, y, half, "Respawn every boss now") && adv != null) {
            adv.debugRespawnAll();
        }
        y += 32;
        if (button(gc, g, r.x, y, half, "Open every gate (run)") && adv != null) {
            adv.debugOpenGates();
        }
        DebugFlags.openGates = toggle(gc, g, x2, y, half, "Open gates at run start", DebugFlags.openGates);
        y += 32;
        DebugFlags.infighting = toggle(gc, g, r.x, y, half, "Wild infighting", DebugFlags.infighting);
        DebugFlags.weakGuards = toggle(gc, g, x2, y, half, "Weak gate mini bosses", DebugFlags.weakGuards);
        y += 32;
        DebugFlags.weakPhoenix = toggle(gc, g, r.x, y, half, "Weak phoenix", DebugFlags.weakPhoenix);
        DebugFlags.feathers = toggle(gc, g, x2, y, half, "Wind Feathers at start", DebugFlags.feathers);
        y += 32;
        label(g, "Boss respawn " + (int) DebugFlags.bossRespawn + " s", r.x, y + 18);
        if (button(gc, g, r.x + 150, y, 60, "10 s")) {
            DebugFlags.bossRespawn = 10;
        }
        if (button(gc, g, r.x + 216, y, 60, "300 s")) {
            DebugFlags.bossRespawn = 300;
        }
        y += 30;
        label(g, "Phoenix respawn " + (int) DebugFlags.phoenixRespawn + " s", r.x, y + 18);
        if (button(gc, g, r.x + 150, y, 60, "10 s")) {
            DebugFlags.phoenixRespawn = 10;
        }
        if (button(gc, g, r.x + 216, y, 60, "300 s")) {
            DebugFlags.phoenixRespawn = 300;
        }
        y += 38;
        Gui.text(g, "Teleport", r.x, y + 12, Gui.SMALL_BOLD, Gui.GOLD);
        y += 18;
        if (button(gc, g, r.x, y, r.w, teleportArmed ? "Click in the game view..." : "Teleport: next click in the game view")) {
            teleportArmed = !teleportArmed;
        }
        y += 32;
        if (adv != null) {
            int zones = adv.info().zones, zw = (r.w - 4 * 6) / 5;
            for (int z = 0; z < zones; z++) {
                int bx = r.x + (z % 5) * (zw + 6), by = y + (z / 5) * 30;
                if (button(gc, g, bx, by, zw, "Zone " + (z + 1))) {
                    DevTools.teleportToZone(w, adv, z);
                }
            }
            y += ((zones + 4) / 5) * 30 + 4;
            for (int z = 0; z < zones; z++) {
                int bx = r.x + (z % 5) * (zw + 6), by = y + (z / 5) * 30;
                if (button(gc, g, bx, by, zw, "Lair " + (z + 1))) {
                    DevTools.teleportToLair(w, adv, z);
                }
            }
        }
    }

    private static void overlays(GameCanvas gc, Graphics2D g, World w, Rect r) {
        int y = r.y;
        DevMode.overlays = toggle(gc, g, r.x, y, r.w, "Overlays and every number (F10)", DevMode.overlays);
        y += 36;
        String[] names = DebugOverlay.NAMES;
        int half = (r.w - 8) / 2;
        for (int i = 0; i < names.length; i++) {
            int bx = r.x + (i % 2) * (half + 8), by = y + (i / 2) * 32;
            DebugOverlay.on[i] = toggle(gc, g, bx, by, half, names[i], DebugOverlay.on[i]);
        }
        y += ((names.length + 1) / 2) * 32 + 10;
        for (String line : DebugOverlay.statsLines(gc, w)) {
            label(g, line, r.x, y);
            y += 16;
        }
    }

    private static void autopilot(GameCanvas gc, Graphics2D g, World w, Rect r) {
        int y = r.y;
        AutoPilot ap = gc.getAutoPilot();
        label(g, ap == null ? "Autopilot: off" : "Autopilot: " + ap.mode() + (ap.isLive() ? " (started here)" : " (from the launch flags)"), r.x, y + 12);
        y += 22;
        int bw = (r.w - 3 * 6) / 4;
        for (int i = 0; i < AP_MODES.length; i++) {
            int bx = r.x + (i % 4) * (bw + 6), by = y + (i / 4) * 30;
            boolean current = ap != null && ap.mode().equals(AP_MODES[i]);
            if (button(gc, g, bx, by, bw, (current ? "> " : "") + AP_MODES[i])) {
                if (ap != null && ap.isLive()) {
                    ap.setMode(AP_MODES[i].equals("hunt") ? "" : AP_MODES[i]);
                } else {
                    gc.setAutoPilot(AutoPilot.live(gc, AP_MODES[i].equals("hunt") ? "" : AP_MODES[i], DevTools.shotsDir()));
                }
            }
        }
        y += 66;
        int half = (r.w - 8) / 2;
        if (button(gc, g, r.x, y, half, "Stop the autopilot") && ap != null) {
            gc.setAutoPilot(null);
        }
        if (button(gc, g, r.x + half + 8, y, half, "Screenshot now")) {
            DevTools.screenshot(gc);
        }
        y += 32;
        if (ap != null) {
            ap.periodicShots = toggle(gc, g, r.x, y, half, "Capture every 6 s", ap.periodicShots);
        }
        String script = System.getProperty("jn.autopilot.clicks", "");
        if (button(gc, g, r.x + half + 8, y, half, "Replay the click script") && !script.isEmpty()) {
            if (ap == null) {
                ap = AutoPilot.live(gc, "idle", DevTools.shotsDir());
                gc.setAutoPilot(ap);
            }
            ap.runClicks(script);
        }
        y += 40;
        label(g, "hunt: fights packs its army can beat, retreats when hurt, goes to the next zone's boss.", r.x, y);
        y += 16;
        label(g, "travel: follows the road through every zone (god mode).  boss: waits at the zone boss.", r.x, y);
        y += 16;
        label(g, "Screenshots: " + DevTools.shotsDir().getAbsolutePath(), r.x, y);
        y += 16;
        label(g, "Click script (-Djn.autopilot.clicks): " + (script.isEmpty() ? "none" : script), r.x, y);
    }

    private static void tools(GameCanvas gc, Graphics2D g, Rect r) {
        int y = r.y;
        label(g, "Balance simulator (separate process, the game keeps running):", r.x, y + 12);
        y += 20;
        String[] modes = {"report", "camp", "cost", "solo", "phoenix", "gold"};
        int bw = (r.w - 2 * 6) / 3;
        boolean busy = DevTools.toolRunning();
        for (int i = 0; i < modes.length; i++) {
            int bx = r.x + (i % 3) * (bw + 6), by = y + (i / 3) * 30;
            if (btn(gc, g, bx, by, bw, modes[i], !busy)) {
                DevTools.runBalanceSim(modes[i].equals("report") ? "" : modes[i], null);
            }
        }
        y += 64;
        AnimalType t = selected >= 0 ? AnimalType.values()[selected] : null;
        int half = (r.w - 8) / 2;
        if (btn(gc, g, r.x, y, half, t == null ? "probe (pick in Spawn)" : "probe " + t.id, !busy && t != null)) {
            DevTools.runBalanceSim("probe", t.id);
        }
        if (btn(gc, g, r.x + half + 8, y, half, "tune (~25 min, writes csv)", !busy)) {
            DevTools.runBalanceSim("tune", null);
        }
        y += 32;
        if (btn(gc, g, r.x, y, half, "World picture (PNG)", !busy)) {
            DevTools.runWorldPicture();
        }
        if (btn(gc, g, r.x + half + 8, y, half, "Stop the tool", busy)) {
            DevTools.stopTool();
        }
        y += 34;
        lines(g, new Rect(r.x, y, r.w, r.h - (y - r.y)), DevTools.toolOutput(), DevTools.toolStatus());
    }

    private static void bots(GameCanvas gc, Graphics2D g, World w, Rect r) {
        int y = r.y;
        boolean pages = w.bots.size() > 3;
        int pw = pages ? 96 : 0;
        DebugFlags.bots = toggle(gc, g, r.x, y, r.w - (pages ? pw + 6 : 0), "Bot shamans (applies when a run starts)", DebugFlags.bots);
        if (botPage >= w.bots.size()) {
            botPage = 0;
        }
        if (pages && button(gc, g, r.x + r.w - pw, y, pw, "Bots " + (botPage + 1) + "-" + Math.min(w.bots.size(), botPage + 3) + " >")) {
            botPage = botPage + 3 < w.bots.size() ? botPage + 3 : 0;
        }
        y += 32;
        if (w.bots.isEmpty()) {
            label(g, "No bot shamans in this run (Adventure only).", r.x, y + 12);
            return;
        }
        int bw = (r.w - 4 * 6) / 5;
        for (com.example.app.game.bots.BotShaman b : w.bots.subList(botPage, Math.min(w.bots.size(), botPage + 3))) {
            g.setColor(AwtColor.of(b.color));
            g.fillRect(r.x, y + 2, 6, 30);
            label(g, "   " + b.name + " (" + b.personality.displayName + ") " + (b.unit != null ? "here" : b.dead ? "fallen" : "far") + ", lv " + b.level + ", zone " + (b.zone + 1) + ", army " + b.armySize() + "/" + b.armyCap(), r.x, y + 12);
            label(g, "   power " + Gui.num(b.power()) + ", essence " + Gui.num(b.essence) + ", kills " + b.kills + ", deaths " + b.deaths + ": " + (b.dead ? "back in " + (int) b.respawnTimer + " s" : b.goal), r.x, y + 28);
            y += 36;
            boolean hostile = w.diplomacy.hostile(b.team, com.example.app.game.Unit.TEAM_PLAYER);
            if (button(gc, g, r.x, y, bw, "Go to")) {
                DevTools.teleport(w, b.x, b.y);
            }
            if (button(gc, g, r.x + (bw + 6), y, bw, "Bring")) {
                DevTools.bringBot(w, b);
            }
            if (button(gc, g, r.x + 2 * (bw + 6), y, bw, "+5 lv")) {
                DevTools.botLevels(b, 5);
            }
            if (button(gc, g, r.x + 3 * (bw + 6), y, bw, hostile ? "Peace" : "Hostile")) {
                if (hostile) {
                    w.diplomacy.makePeace(b.team, com.example.app.game.Unit.TEAM_PLAYER);
                } else {
                    w.diplomacy.setHostile(b.team, com.example.app.game.Unit.TEAM_PLAYER, 600);
                }
            }
            if (button(gc, g, r.x + 4 * (bw + 6), y, bw, "Kill") && !b.dead) {
                b.die("the debug panel");
            }
            y += 34;
            int hw = (r.w - 6) / 2;
            if (button(gc, g, r.x, y, hw, "Personality: " + b.personality.displayName)) {
                var all = com.example.app.game.bots.Personality.values();
                b.personality = all[(b.personality.ordinal() + 1) % all.length];
            }
            boolean ally = w.diplomacy.allied(b.team, com.example.app.game.Unit.TEAM_PLAYER);
            if (button(gc, g, r.x + hw + 6, y, hw, ally ? "End alliance" : "Ally (" + w.diplomacy.relationWithPlayer(b.team) + ")")) {
                if (ally) {
                    w.diplomacy.breakAlliance(b.team, com.example.app.game.Unit.TEAM_PLAYER);
                } else {
                    w.diplomacy.ally(b.team, com.example.app.game.Unit.TEAM_PLAYER, 300);
                }
            }
            y += 34;
        }
        label(g, "Bring: the bot comes next to you.", r.x, y + 12);
        label(g, "Hostile: you and it fight for 10 min.", r.x, y + 28);
    }

    /** Scrolling text lines (newest at the bottom; the wheel scrolls back). */
    private static void lines(Graphics2D g, Rect r, List<String> lines, String title) {
        Gui.text(g, title, r.x, r.y + 12, Gui.SMALL_BOLD, Gui.GOLD);
        int rowH = 15, rows = (r.h - 24) / rowH;
        logScroll = Math.max(0, Math.min(Math.max(0, lines.size() - rows), logScroll - wheel * 3));
        int end = lines.size() - logScroll, start = Math.max(0, end - rows);
        Font f = new Font(Font.MONOSPACED, Font.PLAIN, 12);
        g.setFont(f);
        for (int i = start; i < end; i++) {
            String s = lines.get(i);
            Gui.text(g, Gui.fit(g, s, f, r.w), r.x, r.y + 30 + (i - start) * rowH, f, Gui.TEXT);
        }
    }

    /** True while the debug panel types into its search box (game keys are off). */
    public static boolean typing() {
        return typing;
    }
}
