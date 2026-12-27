package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Input;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Heads-up display shared by every mode: health, level, army, heroes, time, dash. Drawn through {@code core.Gfx}, so every
 * platform shows the same HUD; the desktop the same pixels as before.
 */
public final class Hud {

    private static final Rgb NIGHT_TEXT = Rgb.of(150, 170, 255);
    private static final Rgb SUN = Rgb.of(255, 210, 80);
    private static final Rgb MOON = Rgb.of(215, 225, 255);
    private static final Rgb MOON_SHADOW = Rgb.of(26, 30, 40);

    private static final Rgb COOLDOWN = Rgb.of(0, 0, 0, 170);

    private Hud() {
    }

    /** Top of the HUD panel, its height with the health bar alone, and the height of one hero row under it. */
    private static final int PANEL_Y = 10, PANEL_H = 39, HERO_ROW = 22;

    /** The lines of the stats panel under the health bar: its rule (Shown), the pixels it takes. */
    private enum Line {
        STATS("show.hud_points", 18), LEVEL("show.hud_level", 24), CLASS("show.hud_class", 21), ARMY("show.hud_army", 22), KILLS("show.hud_kills", 21), DAY("show.hud_day", 18), GOLD("show.hud_gold", 18);

        private final String rule;
        private final int height;

        Line(String rule, int height) {
            this.rule = rule;
            this.height = height;
        }

        /** The class, the season and the gold: only in modes with an economy. */
        private boolean shows(World w) {
            return (this != GOLD && this != CLASS || w.mode.hasEconomy()) && Shown.is(rule, w);
        }
    }

    private static int panelH(World w) {
        int h = PANEL_H;
        for (Line l : Line.values()) {
            h += l.shows(w) ? l.height : 0;
        }
        return h;
    }

    /** Top of the deployed heroes: under the stats panel, or in its place when it does not show. */
    private static int heroesY(World w) {
        return PANEL_Y + (Shown.is("show.hud_stats", w) ? panelH(w) + 6 : 0);
    }

    /** First free y on the left under the HUD panel and the deployed heroes (for the mode's own lines). */
    public static int belowPanel(World w) {
        int n = Shown.is("show.hud_heroes", w) ? w.heroes.deployedCount() : 0;
        return heroesY(w) + (n > 0 ? n * HERO_ROW + 8 : -6);
    }

    /** Deployed heroes under the panel: portrait, name and health bar, or the seconds before they come back. */
    private static void drawHeroes(Gfx g, World w, int x, int width) {
        HeroRoster roster = w.heroes;
        int n = roster.deployedCount();
        if (n == 0) {
            return;
        }
        int y = heroesY(w);
        Ui.panel(g, x, y, width, n * HERO_ROW + 8);
        int ry = y + 4;
        int bx = x + 112, bw = width - 122;
        for (AnimalType t : AnimalType.values()) {
            if (!roster.deployed[t.ordinal()]) {
                continue;
            }
            Unit u = roster.unitOf(t);
            boolean alive = u != null && !u.dead;
            g.drawImage(g.art().animal(t, false, Art.V_NORMAL, HERO_ROW - 4, 0), x + 8, ry + 2);
            Ui.text(g, Ui.fit(g, t.displayName, TextStyle.SMALL_BOLD, bx - x - 36), x + 32, ry + 16, TextStyle.SMALL_BOLD, alive
                    ? Ui.GOLD : Ui.MUTED);
            if (alive) {
                double r = u.hpRatio();
                Ui.bar(g, bx, ry + 4, bw, 14, r, r > 0.5 ? Ui.HERO_OK : r > 0.25 ? Ui.HERO_HURT : Ui.HEALTH, Ui.HEALTH_BACK);
                if (Shown.is("show.health_numbers", w)) {
                    Ui.textCentered(g, Text.num(Math.max(0, u.hp)) + " / " + Text.num(u.maxHp), bx + bw / 2, ry + 16,
                            TextStyle.SMALL, Ui.WHITE);
                }
            } else {
                double left = roster.respawnLeft(t);
                Ui.text(g, left > 0 ? "back in " + (int) Math.ceil(left) + " s" : "-", bx, ry + 16, TextStyle.SMALL, Ui.MUTED);
            }
            ry += HERO_ROW;
        }
    }

    private static final int SLOT = 52, SLOT_GAP = 10;

    /** The abilities, then the power once the class has one. */
    private static int slots(World w) {
        return Abilities.COUNT + (hasPower(w) ? 1 : 0);
    }

    private static boolean hasPower(World w) {
        return w.bonus.build().power() != null && Shown.is("show.hud_power", w);
    }

    /** The width of all of them, in the middle of the screen. */
    private static int slotsWidth(World w) {
        return slots(w) * SLOT + (slots(w) - 1) * SLOT_GAP;
    }

    /** What stands over the icon of a slot: its shade while it recharges and the seconds left, its edge, its key. */
    private static void drawSlot(Gfx g, World w, int x, int y, Rgb edge, double wait, double of, Action key) {
        if (wait > 0) {
            g.setColor(COOLDOWN);
            g.fillRect(x, y, SLOT, (int) (SLOT * Math.min(1, wait / Math.max(1e-9, of))));
            Ui.textCentered(g, String.valueOf((int) Math.ceil(wait)), x + SLOT / 2, y + SLOT / 2 + 6, TextStyle.BODY_BOLD, Ui.WHITE);
        }
        g.setStroke(2f);
        g.setColor(edge);
        g.drawRoundRect(x, y, SLOT, SLOT, 10, 10);
        Ui.text(g, Ui.fit(g, w.host.input.name(key), TextStyle.SMALL_BOLD, SLOT - 6), x + 4, y + 14, TextStyle.SMALL_BOLD, Ui.WHITE);
    }

    /** The class's power: lit up while it works, with the seconds it lasts, then as an ability that recharges. */
    private static void drawPower(Gfx g, World w, int x, int y) {
        Power p = w.bonus.build().power();
        PowerUse use = w.bonus.power;
        boolean on = use.left() > 0;
        g.setColor(on ? p.color.darker() : Ui.SLOT);
        g.fillRoundRect(x, y, SLOT, SLOT, 10, 10);
        PowerIcon.draw(g, p, x + SLOT / 2, y + SLOT / 2, on ? Ui.WHITE : p.color);
        drawSlot(g, w, x, y, on || use.recharge() <= 0 ? p.color : IDLE, on ? 0 : use.recharge(), p.recharge() - p.seconds(), Action.POWER);
        if (on) {
            Ui.bar(g, x + 5, y + SLOT - 9, SLOT - 10, 5, use.left() / p.seconds(), p.color, Ui.SLOT);
        }
    }

    private static final Rgb IDLE = Rgb.of(80, 80, 90);

    private static void drawAbilities(Gfx g, World w) {
        int size = SLOT, x0 = (w.host.screenWidth - slotsWidth(w)) / 2, y0 = w.host.screenHeight - size - 14;
        Abilities a = w.abilities;
        if (hasPower(w)) {
            drawPower(g, w, x0 + Abilities.COUNT * (SLOT + SLOT_GAP), y0);
        }
        for (int i = 0; i < Abilities.COUNT; i++) {
            int x = x0 + i * (SLOT + SLOT_GAP);
            g.setColor(Ui.SLOT);
            g.fillRoundRect(x, y0, size, size, 10, 10);
            boolean unlocked = a.unlocked[i];
            Rgb c = unlocked ? Ui.ABILITIES[i] : Rgb.of(90, 90, 100);
            abilityIcon(g, i, x + size / 2, y0 + size / 2, c);
            if (!unlocked) {
                g.setColor(0, 0, 0, 120);
                g.fillRoundRect(x, y0, size, size, 10, 10);
                Ui.textCentered(g, "Camp", x + size / 2, y0 + size - 6, TextStyle.SMALL, Ui.MUTED);
            }
            drawSlot(g, w, x, y0, unlocked && a.cooldown[i] <= 0 ? c : IDLE, unlocked ? a.cooldown[i] : 0, Abilities.COOLDOWN[i], KEYS[i]);
        }
    }

    /** What the item, the ability or the power under the mouse does, over all the rest. A finger points at nothing. */
    public static void drawCard(Gfx g, World w) {
        Input in = w.host.input;
        if (in.touch || !Shown.is("show.hud_explain", w)) {
            return;
        }
        int bottom = w.host.screenHeight - 14, first = (w.host.screenWidth - slotsWidth(w)) / 2;
        for (int i = 0; i < slots(w) && Shown.is("show.hud_abilities", w); i++) {
            int x = first + i * (SLOT + SLOT_GAP);
            if (Ui.hover(in, x, bottom - SLOT, SLOT, SLOT)) {
                Uses.card(g, w, i < Abilities.COUNT ? Uses.ability(in, i) : Uses.power(in, w.bonus.build().power()), x + SLOT / 2, bottom - SLOT);
            }
        }
        for (int i = 0; i < Item.SLOTS && w.mode.hasEconomy() && Shown.is("show.hud_items", w); i++) {
            int x = itemsX(w) + i * (ITEM + ITEM_GAP);
            if (Ui.hover(in, x, bottom - ITEM, ITEM, ITEM)) {
                Uses.card(g, w, Uses.item(in, i), x + ITEM / 2, bottom - ITEM);
            }
        }
    }

    private static final int ITEM = 40, ITEM_GAP = 6;

    /** Left of the first item, whose slots stand left of the abilities. */
    private static int itemsX(World w) {
        return (w.host.screenWidth - slotsWidth(w)) / 2 - 16 - Item.SLOTS * ITEM - (Item.SLOTS - 1) * ITEM_GAP;
    }

    private static final Action[] KEYS = {Action.RALLY, Action.WAR_CRY, Action.SPIRIT_BOLT};
    private static final Rgb GOLD_DARK = Rgb.of(150, 110, 20);
    public static final Rgb[] ITEM_COLORS = {Rgb.of(255, 110, 140), Rgb.of(255, 210, 110), Rgb.of(190, 160, 255)};

    /** Consumable slots (keys 4, 5, 6) left of the abilities: count carried, and what is running. */
    private static void drawItems(Gfx g, World w, SaveData save) {
        int size = ITEM, gap = ITEM_GAP, x0 = itemsX(w);
        int y0 = w.host.screenHeight - size - 14;
        Action[] keys = {Action.ITEM_1, Action.ITEM_2, Action.ITEM_3};
        for (int i = 0; i < Item.SLOTS; i++) {
            Item it = Item.ofSlot(i);
            int x = x0 + i * (size + gap), n = save.count(it);
            g.setColor(Ui.SLOT);
            g.fillRoundRect(x, y0, size, size, 8, 8);
            Rgb c = n > 0 ? ITEM_COLORS[i] : Rgb.of(85, 85, 95);
            itemIcon(g, i, x + size / 2, y0 + size / 2 + 1, c);
            g.setStroke(1.5f);
            g.setColor(n > 0 ? c : Rgb.of(70, 70, 80));
            g.drawRoundRect(x, y0, size, size, 8, 8);
            Ui.text(g, w.host.input.name(keys[i]), x + 3, y0 + 12, TextStyle.SMALL_BOLD, Ui.WHITE);
            Ui.textRight(g, String.valueOf(n), x + size - 3, y0 + size - 3, TextStyle.SMALL_BOLD, n > 0 ? Ui.WHITE : Ui.MUTED);
            String running = running(w, i);
            if (running != null) {
                Ui.textCentered(g, running, x + size / 2, y0 - 4, TextStyle.SMALL_BOLD, ITEM_COLORS[i]);
            }
        }
    }

    /** What an item called out still does: the tames left to the bell, the seconds left to the incense; or null. */
    public static String running(World w, int slot) {
        return slot == 1 && w.sureTames > 0 ? "x" + w.sureTames : slot == 2 && w.calmTimer > 0 ? (int) Math.ceil(w.calmTimer) + "s" : null;
    }

    /** Healing Draught (a flask), Taming Bell, Calming Incense (a smoking bowl). */
    public static void itemIcon(Gfx g, int slot, int cx, int cy, Rgb c) {
        g.setColor(c);
        switch (slot) {
            case 0 -> {
                g.fillOval(cx - 8, cy - 4, 16, 14);
                g.fillRect(cx - 3, cy - 11, 6, 8);
                g.setColor(255, 255, 255, 150);
                g.fillOval(cx - 5, cy - 1, 4, 4);
            }
            case 1 -> {
                g.fillArc(cx - 9, cy - 10, 18, 22, 0, 180);
                g.fillRect(cx - 9, cy, 18, 5);
                g.fillOval(cx - 3, cy + 4, 6, 6);
            }
            default -> {
                g.fillArc(cx - 9, cy - 4, 18, 14, 180, 180);
                g.setStroke(2f);
                for (int k = -1; k <= 1; k++) {
                    g.drawArc(cx + k * 5 - 2, cy - 12, 5, 9, 90, 180);
                }
            }
        }
    }

    /** A sun by day, a crescent moon at night. */
    private static void drawSky(Gfx g, int cx, int cy, boolean night) {
        if (night) {
            g.setColor(MOON);
            g.fillOval(cx - 6, cy - 6, 12, 12);
            g.setColor(MOON_SHADOW);
            g.fillOval(cx - 2, cy - 8, 12, 12);
        } else {
            g.setColor(SUN);
            g.fillOval(cx - 4, cy - 4, 9, 9);
            g.setStroke(1.5f);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                g.drawLine(cx + (int) Math.round(Math.cos(a) * 6), cy + (int) Math.round(Math.sin(a) * 6),
                        cx + (int) Math.round(Math.cos(a) * 8), cy + (int) Math.round(Math.sin(a) * 8));
            }
        }
    }

    public static void abilityIcon(Gfx g, int ability, int cx, int cy, Rgb c) {
        g.setColor(c);
        switch (ability) {
            case Abilities.RALLY -> {
                g.fillRoundRect(cx - 5, cy - 15, 10, 30, 4, 4);
                g.fillRoundRect(cx - 15, cy - 5, 30, 10, 4, 4);
            }
            case Abilities.WAR_CRY -> {
                g.setStrokeRound(4f);
                for (int k = 0; k < 3; k++) {
                    int yy = cy - 12 + k * 9;
                    g.drawPolyline(new int[]{cx - 12, cx, cx + 12}, new int[]{yy + 8, yy, yy + 8}, 3);
                }
            }
            default -> {
                int n = 8;
                int[] xs = new int[n * 2], ys = new int[n * 2];
                for (int k = 0; k < n * 2; k++) {
                    double ang = Math.PI * k / n;
                    double r = (k % 2 == 0) ? 17 : 7;
                    xs[k] = cx + (int) (Math.cos(ang) * r);
                    ys[k] = cy + (int) (Math.sin(ang) * r);
                }
                g.fillPolygon(xs, ys, n * 2);
            }
        }
    }

    /** News of the rival shamans: the last lines, bottom right above the minimap, fading after 8 s. */
    private static void drawEvents(Gfx g, World w) {
        int y = Minimap.of(w).isWorldMap() ? 120 : w.host.screenHeight - 52 - Minimap.of(w).side(w);
        List<World.Event> list = new ArrayList<>(w.events);
        for (int i = list.size() - 1; i >= 0; i--) {
            World.Event e = list.get(i);
            double age = w.time - e.time();
            if (age > 10) {
                continue;
            }
            int a = (int) (255 * Math.min(1, (10 - age) / 2));
            Rgb c = Rgb.of(e.color().red(), e.color().green(), e.color().blue(), a);
            Ui.textRight(g, e.text(), w.host.screenWidth - 13, y + 1, TextStyle.SMALL_BOLD, Rgb.of(0, 0, 0, a * 2 / 3));
            Ui.textRight(g, e.text(), w.host.screenWidth - 14, y, TextStyle.SMALL_BOLD, c);
            y -= 17;
        }
    }

    /** The keys of the panels, bottom right right of the abilities; two lines in a wider font (libGDX's pixel font). */
    private static void drawKeys(Gfx g, World w) {
        String panels = keyHint(w, "show.heroes_menu", Action.HEROES, "Heroes") + keyHint(w, "show.bestiary_menu", Action.BESTIARY, "Bestiary");
        String others = (w.mode.hasEconomy() ? keyHint(w, "show.journal", Action.JOURNAL, "Journal") + keyHint(w, "show.class_menu", Action.CLASS, "Class") : "") + keyHint(w, "show.world_map", Action.MAP, "Map") + w.host.input.before(Action.PAUSE) + "Pause";
        String keys = panels + others;
        panels = panels.stripTrailing();
        int right = w.host.screenWidth - 12, abilitiesRight = (w.host.screenWidth + slotsWidth(w)) / 2;
        if (g.stringWidth(TextStyle.SMALL, keys) <= right - abilitiesRight - 8) {
            Ui.textRight(g, keys, right, w.host.screenHeight - 12, TextStyle.SMALL, Ui.MUTED);
            return;
        }
        int line = g.ascent(TextStyle.SMALL) + g.descent(TextStyle.SMALL) + 4;
        Ui.textRight(g, panels, right, w.host.screenHeight - 8 - line, TextStyle.SMALL, Ui.MUTED);
        Ui.textRight(g, others, right, w.host.screenHeight - 8, TextStyle.SMALL, Ui.MUTED);
    }

    /** The key of a menu, nothing while its rule keeps it shut. */
    private static String keyHint(World w, String rule, Action key, String menu) {
        return Shown.is(rule, w) ? w.host.input.before(key) + menu + "   " : "";
    }

    public static void draw(Gfx g, World w) {
        Unit p = w.player;
        if (p == null) {
            return;
        }
        int x = 10, y = PANEL_Y, width = 240;
        boolean keys = !w.host.input.touch;     // a touch screen has its buttons beside the picture
        // Each part of the HUD shows by its rule in ui.properties (Shown; all always by default)
        if (Shown.is("show.hud_stats", w)) {
            drawStats(g, w, p, x, y, width);
        }
        if (keys && w.mode.hasEconomy() && Shown.is("show.hud_items", w)) {
            drawItems(g, w, SaveData.get());
        }
        if (Shown.is("show.hud_heroes", w)) {
            drawHeroes(g, w, x, width);
        }
        if (keys && Shown.is("show.hud_dash", w)) {
            drawDash(g, w);
        }
        Minimap map = Minimap.of(w);
        if (!map.isWorldMap()) {
            drawOrders(g, w, p);
        }
        if (keys && Shown.is("show.hud_abilities", w)) {
            drawAbilities(g, w);
        }
        if (map.isWorldMap() || Shown.is("show.hud_minimap", w)) {
            map.draw(g, w);
        }
        if (Shown.is("show.hud_news", w)) {
            drawEvents(g, w);
        }
        if (keys && Shown.is("show.hud_keys", w)) {
            drawKeys(g, w);
        }
    }

    /** What the player's side is told about rival shamans, the wild and the village: buttons, one over the other from the bottom left. */
    private static void drawOrders(Gfx g, World w, Unit p) {
        int row = 0;
        if (!w.bots.isEmpty()) {
            if (!p.dead && Shown.is("show.hud_rivals_button", w)) {
                drawOrder(g, w, row);
            }
            row++;
        }
        if (!(w.mode instanceof AdventureMode a)) {
            return;
        }
        if (!p.dead && Shown.is("show.hud_wild_button", w)) {
            order(g, w, row, 170, (w.spareWild ? "Ignore the wild" : "Attack the wild") + w.host.input.after(Action.WILD),
                    w.spareWild ? SPARED : null, () -> w.spareWild = !w.spareWild);
        }
        if (Shown.is("show.hud_village_button", w)) {
            drawVillageOrder(g, w, a.village(), row + 1);
        }
    }

    private static final Rgb SPARED = Rgb.of(120, 220, 130), ATTACKED = Rgb.of(235, 90, 80);

    /** One of them, with a coloured frame or none: over the dash's bar on a computer, larger and lower on a touch screen, for a finger. */
    private static void order(Gfx g, World w, int row, int width, String label, Rgb frame, Runnable does) {
        boolean touch = w.host.input.touch;
        int x = 14, high = touch ? 42 : 28, y = w.host.screenHeight - (touch ? 56 + row * 50 : 82 + row * 34);
        width = Math.max(width, g.stringWidth(TextStyle.BODY_BOLD, label) + 16);
        Ui.button(g, w.host.input, x, y, width, high, label, true, does);
        if (frame != null) {
            g.setColor(frame);
            g.drawRoundRect(x - 1, y - 1, width + 1, high + 1, 8, 8);
        }
    }

    /** The order about the village, while somebody of it is near: a red frame while they are attacked. */
    private static void drawVillageOrder(Gfx g, World w, Village village, int row) {
        if (village.isAttacked() || village.mayBeAttacked()) {
            order(g, w, row, 190, (village.isAttacked() ? "Attack the village" : "Ignore the village") + w.host.input.after(Action.VILLAGE),
                    village.isAttacked() ? ATTACKED : null, village::order);
        }
    }

    /** The order about rival shamans; challenged and without it, the seconds left to give it. */
    private static void drawOrder(Gfx g, World w, int row) {
        String key = w.host.input.after(Action.RIVALS);
        double left = w.attackRivals ? -1 : w.diplomacy.challengeLeft();
        String label = left >= 0 ? "Fight" + key + ": " + (int) Math.ceil(left) + " s" : (w.attackRivals ? "Attack rivals" : "Ignore rivals") + key;
        order(g, w, row, 150, label, w.attackRivals || left >= 0 ? ATTACKED : null, () -> w.attackRivals = !w.attackRivals);
    }

    /** The stats panel (top left): health, level, army, heroes, kills, time of day, season and gold. */
    private static void drawStats(Gfx g, World w, Unit p, int x, int y, int width) {
        Ui.panel(g, x, y, width, panelH(w));

        // Health: the bar only, its numbers with the debug mode's F10
        Ui.bar(g, x + 10, y + 10, width - 20, 16, p.hpRatio(), Ui.HEALTH, Ui.HEALTH_BACK);
        if (Shown.is("show.health_numbers", w)) {
            Ui.textCentered(g, Text.num(Math.max(0, p.hp)) + " / " + Text.num(p.maxHp), x + width / 2, y + 23,
                    TextStyle.SMALL_BOLD, Ui.WHITE);
        }
        int base = y + 46;
        for (Line l : Line.values()) {
            if (l.shows(w)) {
                drawLine(g, w, l, x, base, x + width - 10);
                base += l.height;
            }
        }
    }

    /** A line of the stats panel, from x + 10 to right, its text standing on y. */
    private static void drawLine(Gfx g, World w, Line line, int x, int y, int right) {
        switch (line) {
            // The first line's text is a small one: nearer the health bar than the level would stand
            case STATS -> Ui.text(g, Stats.of(w.player).line("   "), x + 10, y - 4, TextStyle.SMALL_BOLD, Ui.TEXT);
            case LEVEL -> {
                Ui.text(g, "Lv " + w.level, x + 10, y, TextStyle.BODY_BOLD, Ui.GOLD);
                Ui.bar(g, x + 62, y - 11, right - x - 62, 12, w.xp / w.xpForNext(), Ui.XP, Ui.XP_BACK);
            }
            case CLASS -> drawClass(g, w, x, y, right);
            case ARMY -> {
                Ui.text(g, "Army " + w.army.size() + "/" + w.army.cap, x + 10, y, TextStyle.BODY_BOLD, Ui.ARMY);
                Ui.text(g, "Heroes " + w.heroes.deployedCount() + "/" + HeroRoster.MAX_DEPLOYED, x + 120, y, TextStyle.BODY_BOLD, Ui.GOLD);
            }
            case KILLS -> {
                Ui.text(g, "Kills " + Text.whole(w.stats.kills), x + 10, y, TextStyle.SMALL, Ui.MUTED);
                Ui.textRight(g, RunStats.formatTime(w.stats.time), right, y, TextStyle.SMALL_BOLD, Ui.TEXT);
            }
            case DAY -> drawDay(g, w, x, y, right);
            case GOLD -> drawGold(g, x, y, right);
        }
    }

    /** The shaman's class and how many of its family are with it, in its colour from the number that changes how they fight. */
    private static void drawClass(Gfx g, World w, int x, int y, int right) {
        ShamanClass c = w.bonus.build().shamanClass();
        if (c == null) {
            Ui.text(g, "No class yet", x + 10, y, TextStyle.SMALL_BOLD, Ui.MUTED);
            Ui.textRight(g, w.host.input.after(Action.CLASS).strip(), right, y, TextStyle.SMALL, Ui.MUTED);
            return;
        }
        int n = w.bonus.family();
        Ui.text(g, c.displayName, x + 10, y, TextStyle.BODY_BOLD, c.color);
        Ui.textRight(g, c.count(n), right, y, TextStyle.SMALL_BOLD, n >= ClassBonus.FIRST_WAY ? c.color : Ui.MUTED);
    }

    /** Time of day (a day lasts 24 minutes;
 roaming elites come out at night only, Adventure). */
    private static void drawDay(Gfx g, World w, int x, int y, int right) {
        if (!w.mode.hasDayNight()) {
            return;
        }
        double h = w.clockHours();
        boolean night = w.isNight();
        drawSky(g, x + 18, y - 5, night);
        Ui.text(g, String.format(Locale.ROOT, "Day %d  %02d:%02d", w.day(), (int) h, (int) ((h % 1) * 60)), x + 32, y,
                TextStyle.SMALL_BOLD, Ui.TEXT);
        Ui.textRight(g, night ? w.mode.nightLabel() : "Day", right, y, TextStyle.SMALL, night ? NIGHT_TEXT : Ui.MUTED);
    }

    /** Season and gold (Adventure). */
    private static void drawGold(Gfx g, int x, int y, int right) {
        SaveData save = SaveData.get();
        int season = Weather.seasonOf(save.calendar);
        Ui.text(g, Weather.NAMES[season] + ", year " + Weather.yearOf(save.calendar), x + 10, y, TextStyle.SMALL_BOLD,
                WeatherRenderer.TEXT[season]);
        String gold = "Gold " + (int) save.gold;
        int coinX = right - g.stringWidth(TextStyle.SMALL_BOLD, gold) - 15;
        g.setColor(Ui.GOLD);
        g.fillOval(coinX, y - 10, 10, 10);
        g.setColor(GOLD_DARK);
        g.drawOval(coinX, y - 10, 10, 10);
        Ui.textRight(g, gold, right, y, TextStyle.SMALL_BOLD, Ui.GOLD);
    }

    /** Dash cooldown (bottom left). */
    private static void drawDash(Gfx g, World w) {
        int dx = 14, dy = w.host.screenHeight - 30;
        double ready = 1 - Math.max(0, w.dashCooldown) / w.dashCooldownMax;
        Ui.bar(g, dx, dy, 90, 10, ready, Ui.DASH, Rgb.of(30, 40, 60, 200));
        Ui.text(g, ready >= 1 ? "Dash" + w.host.input.after(Action.DASH) : "Dash", dx, dy - 4, TextStyle.SMALL, ready >= 1
                ? Ui.WHITE : Ui.MUTED);
    }
}
