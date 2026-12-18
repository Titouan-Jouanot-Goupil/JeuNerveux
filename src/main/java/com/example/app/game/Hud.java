package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.handler.Keybinds;
import com.example.app.ui.Gui;

import java.awt.*;

/** Heads-up display shared by every mode: health, level, army, heroes, time, dash. */
public final class Hud {

    private static final Color HP = new Color(210, 50, 50);
    private static final Color HP_BACK = new Color(60, 20, 20, 220);
    private static final Color XP = new Color(110, 170, 255);
    private static final Color XP_BACK = new Color(20, 30, 60, 220);
    private static final Color DASH = new Color(170, 210, 255);
    private static final Color ARMY = new Color(140, 255, 150);
    private static final Color NIGHT_TEXT = new Color(150, 170, 255);
    private static final Color SUN = new Color(255, 210, 80);
    private static final Color MOON = new Color(215, 225, 255);
    private static final Color MOON_SHADOW = new Color(26, 30, 40);
    private static final Color HERO_OK = new Color(90, 190, 90);
    private static final Color HERO_HURT = new Color(230, 160, 50);

    private static final Color[] ABILITY_COLORS = {new Color(110, 230, 140), new Color(255, 130, 60), new Color(140, 190, 255)};
    private static final Color SLOT = new Color(25, 30, 42, 220);
    private static final Color COOLDOWN = new Color(0, 0, 0, 170);

    private Hud() {
    }

    /** Top of the HUD panel, its height, and the height of one hero row under it. */
    private static final int PANEL_Y = 10, PANEL_H = 124, ECONOMY_ROW = 18, HERO_ROW = 22;

    /** Height of the HUD panel: one more row (season and gold) in modes with an economy. */
    private static int panelH(World w) {
        return PANEL_H + (w.mode.hasEconomy() ? ECONOMY_ROW : 0);
    }

    /** First free y on the left under the HUD panel and the deployed heroes (for the mode's own lines). */
    public static int belowPanel(World w) {
        int n = w.heroes.deployedCount();
        return PANEL_Y + panelH(w) + (n > 0 ? 6 + n * HERO_ROW + 8 : 0);
    }

    /** Deployed heroes under the panel: portrait, name and health bar, or the seconds before they come back. */
    private static void drawHeroes(Graphics2D g2, World w, int x, int width) {
        HeroRoster roster = w.heroes;
        int n = roster.deployedCount();
        if (n == 0) {
            return;
        }
        int y = PANEL_Y + panelH(w) + 6;
        Gui.panel(g2, x, y, width, n * HERO_ROW + 8);
        int ry = y + 4;
        int bx = x + 112, bw = width - 122;
        for (AnimalType t : AnimalType.values()) {
            if (!roster.deployed[t.ordinal()]) {
                continue;
            }
            Unit u = roster.unitOf(t);
            boolean alive = u != null && !u.dead;
            g2.drawImage(Assets.animal(t, false, Assets.V_NORMAL, HERO_ROW - 4), x + 8, ry + 2, null);
            Gui.text(g2, Gui.fit(g2, t.displayName, Gui.SMALL_BOLD, bx - x - 36), x + 32, ry + 16, Gui.SMALL_BOLD, alive ? Gui.GOLD : Gui.MUTED);
            if (alive) {
                double r = u.hpRatio();
                Gui.bar(g2, bx, ry + 4, bw, 14, r, r > 0.5 ? HERO_OK : r > 0.25 ? HERO_HURT : HP, HP_BACK);
                if (com.example.app.debug.DevMode.numbers()) {
                    Gui.textCentered(g2, Gui.num(Math.max(0, u.hp)) + " / " + Gui.num(u.maxHp), bx + bw / 2, ry + 16, Gui.SMALL, Color.WHITE);
                }
            } else {
                double left = roster.respawnLeft(t);
                Gui.text(g2, left > 0 ? "back in " + (int) Math.ceil(left) + " s" : "-", bx, ry + 16, Gui.SMALL, Gui.MUTED);
            }
            ry += HERO_ROW;
        }
    }

    private static void drawAbilities(Graphics2D g2, World w) {
        int size = 52, gap = 10;
        int total = Abilities.COUNT * size + (Abilities.COUNT - 1) * gap;
        int x0 = (w.gc.screenWidth - total) / 2;
        int y0 = w.gc.screenHeight - size - 14;
        Abilities a = w.abilities;
        for (int i = 0; i < Abilities.COUNT; i++) {
            int x = x0 + i * (size + gap);
            g2.setColor(SLOT);
            g2.fillRoundRect(x, y0, size, size, 10, 10);
            boolean unlocked = a.unlocked[i];
            Color c = unlocked ? ABILITY_COLORS[i] : new Color(90, 90, 100);
            drawIcon(g2, i, x + size / 2, y0 + size / 2, c);
            if (!unlocked) {
                g2.setColor(new Color(0, 0, 0, 120));
                g2.fillRoundRect(x, y0, size, size, 10, 10);
                Gui.textCentered(g2, "Camp", x + size / 2, y0 + size - 6, Gui.SMALL, Gui.MUTED);
            } else if (a.cooldown[i] > 0) {
                int hCd = (int) (size * a.cooldown[i] / Abilities.COOLDOWN[i]);
                g2.setColor(COOLDOWN);
                g2.fillRect(x, y0, size, hCd);
                Gui.textCentered(g2, String.valueOf((int) Math.ceil(a.cooldown[i])), x + size / 2, y0 + size / 2 + 6, Gui.BODY_BOLD, Color.WHITE);
            }
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(unlocked && a.cooldown[i] <= 0 ? c : new Color(80, 80, 90));
            g2.drawRoundRect(x, y0, size, size, 10, 10);
            Gui.text(g2, String.valueOf(i + 1), x + 4, y0 + 14, Gui.SMALL_BOLD, Color.WHITE);
        }
    }

    private static final Color GOLD_DARK = new Color(150, 110, 20);
    private static final Color[] ITEM_COLORS = {new Color(255, 110, 140), new Color(255, 210, 110), new Color(190, 160, 255)};

    /** Consumable slots (keys 4, 5, 6) left of the abilities: count carried, and what is running. */
    private static void drawItems(Graphics2D g2, World w, SaveData save) {
        int size = 40, gap = 6;
        int abilitiesLeft = (w.gc.screenWidth - (Abilities.COUNT * 52 + (Abilities.COUNT - 1) * 10)) / 2;
        int x0 = abilitiesLeft - 16 - Item.SLOTS * size - (Item.SLOTS - 1) * gap;
        int y0 = w.gc.screenHeight - size - 14;
        Action[] keys = {Action.ITEM_1, Action.ITEM_2, Action.ITEM_3};
        for (int i = 0; i < Item.SLOTS; i++) {
            Item it = Item.ofSlot(i);
            int x = x0 + i * (size + gap), n = save.count(it);
            g2.setColor(SLOT);
            g2.fillRoundRect(x, y0, size, size, 8, 8);
            Color c = n > 0 ? ITEM_COLORS[i] : new Color(85, 85, 95);
            drawItemIcon(g2, i, x + size / 2, y0 + size / 2 + 1, c);
            g2.setStroke(new BasicStroke(1.5f));
            g2.setColor(n > 0 ? c : new Color(70, 70, 80));
            g2.drawRoundRect(x, y0, size, size, 8, 8);
            Gui.text(g2, Keybinds.first(keys[i]), x + 3, y0 + 12, Gui.SMALL_BOLD, Color.WHITE);
            Gui.textRight(g2, String.valueOf(n), x + size - 3, y0 + size - 3, Gui.SMALL_BOLD, n > 0 ? Color.WHITE : Gui.MUTED);
            String running = i == 1 && w.sureTames > 0 ? "x" + w.sureTames : i == 2 && w.calmTimer > 0 ? (int) Math.ceil(w.calmTimer) + "s" : null;
            if (running != null) {
                Gui.textCentered(g2, running, x + size / 2, y0 - 4, Gui.SMALL_BOLD, ITEM_COLORS[i]);
            }
        }
    }

    /** Healing Draught (a flask), Taming Bell, Calming Incense (a smoking bowl). */
    private static void drawItemIcon(Graphics2D g2, int slot, int cx, int cy, Color c) {
        g2.setColor(c);
        switch (slot) {
            case 0 -> {
                g2.fillOval(cx - 8, cy - 4, 16, 14);
                g2.fillRect(cx - 3, cy - 11, 6, 8);
                g2.setColor(new Color(255, 255, 255, 150));
                g2.fillOval(cx - 5, cy - 1, 4, 4);
            }
            case 1 -> {
                g2.fillArc(cx - 9, cy - 10, 18, 22, 0, 180);
                g2.fillRect(cx - 9, cy, 18, 5);
                g2.fillOval(cx - 3, cy + 4, 6, 6);
            }
            default -> {
                g2.fillArc(cx - 9, cy - 4, 18, 14, 180, 180);
                g2.setStroke(new BasicStroke(2f));
                for (int k = -1; k <= 1; k++) {
                    g2.drawArc(cx + k * 5 - 2, cy - 12, 5, 9, 90, 180);
                }
            }
        }
    }

    /** A sun by day, a crescent moon at night. */
    private static void drawSky(Graphics2D g2, int cx, int cy, boolean night) {
        if (night) {
            g2.setColor(MOON);
            g2.fillOval(cx - 6, cy - 6, 12, 12);
            g2.setColor(MOON_SHADOW);
            g2.fillOval(cx - 2, cy - 8, 12, 12);
        } else {
            g2.setColor(SUN);
            g2.fillOval(cx - 4, cy - 4, 9, 9);
            g2.setStroke(new BasicStroke(1.5f));
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                g2.drawLine(cx + (int) Math.round(Math.cos(a) * 6), cy + (int) Math.round(Math.sin(a) * 6),
                        cx + (int) Math.round(Math.cos(a) * 8), cy + (int) Math.round(Math.sin(a) * 8));
            }
        }
    }

    private static void drawIcon(Graphics2D g2, int ability, int cx, int cy, Color c) {
        g2.setColor(c);
        switch (ability) {
            case Abilities.RALLY -> {
                g2.fillRoundRect(cx - 5, cy - 15, 10, 30, 4, 4);
                g2.fillRoundRect(cx - 15, cy - 5, 30, 10, 4, 4);
            }
            case Abilities.WAR_CRY -> {
                g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                for (int k = 0; k < 3; k++) {
                    int yy = cy - 12 + k * 9;
                    g2.drawPolyline(new int[]{cx - 12, cx, cx + 12}, new int[]{yy + 8, yy, yy + 8}, 3);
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
                g2.fillPolygon(xs, ys, n * 2);
            }
        }
    }

    /** News of the rival shamans: the last lines, bottom right above the minimap, fading after 8 s. */
    private static void drawEvents(Graphics2D g2, World w) {
        int y = Minimap.of(w).isWorldMap() ? 120 : w.gc.screenHeight - 232;
        java.util.List<World.Event> list = new java.util.ArrayList<>(w.events);
        for (int i = list.size() - 1; i >= 0; i--) {
            World.Event e = list.get(i);
            double age = w.time - e.time();
            if (age > 10) {
                continue;
            }
            int a = (int) (255 * Math.min(1, (10 - age) / 2));
            Color c = new Color(e.color().red(), e.color().green(), e.color().blue(), a);
            Gui.textRight(g2, e.text(), w.gc.screenWidth - 13, y + 1, Gui.SMALL_BOLD, new Color(0, 0, 0, a * 2 / 3));
            Gui.textRight(g2, e.text(), w.gc.screenWidth - 14, y, Gui.SMALL_BOLD, c);
            y -= 17;
        }
    }

    public static void draw(Graphics2D g2, World w, com.example.app.GameCanvas gc) {
        Unit p = w.player;
        if (p == null) {
            return;
        }
        int x = 10, y = PANEL_Y, width = 240;
        Gui.panel(g2, x, y, width, panelH(w));

        // Health: the bar only (4.20.41, the user, #43), its numbers with the debug mode's F10 (4.20.45)
        Gui.bar(g2, x + 10, y + 10, width - 20, 16, p.hpRatio(), HP, HP_BACK);
        if (com.example.app.debug.DevMode.numbers()) {
            Gui.textCentered(g2, Gui.num(Math.max(0, p.hp)) + " / " + Gui.num(p.maxHp), x + width / 2, y + 23, Gui.SMALL_BOLD, Color.WHITE);
        }

        // Level and experience
        Gui.text(g2, "Lv " + w.level, x + 10, y + 46, Gui.BODY_BOLD, Gui.GOLD);
        double need = w.xpForNext();
        Gui.bar(g2, x + 62, y + 35, width - 72, 12, w.xp / need, XP, XP_BACK);

        // Army, heroes and time
        Gui.text(g2, "Army " + w.army.size() + "/" + w.army.cap, x + 10, y + 70, Gui.BODY_BOLD, ARMY);
        Gui.text(g2, "Heroes " + w.heroes.deployedCount() + "/" + HeroRoster.MAX_DEPLOYED, x + 120, y + 70, Gui.BODY_BOLD, Gui.GOLD);
        Gui.text(g2, "Kills " + w.stats.kills, x + 10, y + 92, Gui.SMALL, Gui.MUTED);
        Gui.textRight(g2, RunStats.formatTime(w.stats.time), x + width - 10, y + 92, Gui.SMALL_BOLD, Gui.TEXT);

        // Time of day (a day lasts 24 minutes; roaming elites come out at night only, Adventure)
        if (w.mode.hasDayNight()) {
            double h = w.clockHours();
            boolean night = w.isNight();
            drawSky(g2, x + 18, y + 108, night);
            Gui.text(g2, String.format(java.util.Locale.ROOT, "Day %d  %02d:%02d", w.day(), (int) h, (int) ((h % 1) * 60)), x + 32, y + 113, Gui.SMALL_BOLD, Gui.TEXT);
            Gui.textRight(g2, night ? w.mode.nightLabel() : "Day", x + width - 10, y + 113, Gui.SMALL, night ? NIGHT_TEXT : Gui.MUTED);
        }

        // Season and gold (Adventure)
        if (w.mode.hasEconomy()) {
            SaveData save = SaveData.get();
            int season = Weather.seasonOf(save.calendar);
            Gui.text(g2, Weather.NAMES[season] + ", year " + Weather.yearOf(save.calendar), x + 10, y + 131, Gui.SMALL_BOLD, com.example.app.ui.AwtColor.of(WeatherRenderer.TEXT[season]));
            String gold = "Gold " + (int) save.gold;
            int coinX = x + width - 10 - g2.getFontMetrics(Gui.SMALL_BOLD).stringWidth(gold) - 15;
            g2.setColor(Gui.GOLD);
            g2.fillOval(coinX, y + 121, 10, 10);
            g2.setColor(GOLD_DARK);
            g2.drawOval(coinX, y + 121, 10, 10);
            Gui.textRight(g2, gold, x + width - 10, y + 131, Gui.SMALL_BOLD, Gui.GOLD);
            drawItems(g2, w, save);
        }

        drawHeroes(g2, w, x, width);

        // Dash cooldown (bottom left)
        int dx = 14, dy = w.gc.screenHeight - 30;
        double ready = 1 - Math.max(0, w.dashCooldown) / w.dashCooldownMax;
        Gui.bar(g2, dx, dy, 90, 10, ready, DASH, new Color(30, 40, 60, 200));
        Gui.text(g2, ready >= 1 ? "Dash [Space]" : "Dash", dx, dy - 4, Gui.SMALL, ready >= 1 ? Color.WHITE : Gui.MUTED);
        // The order about rival shamans (Adventure with bots): a button and its key
        if (!w.bots.isEmpty() && w.player != null && !w.player.dead) {
            String k = Keybinds.first(Action.RIVALS);
            String label = w.attackRivals ? "Attack rivals [" + k + "]" : "Ignore rivals [" + k + "]";
            if (Gui.button(gc, g2, dx, dy - 52, 150, 28, label, true)) {
                w.attackRivals = !w.attackRivals;
            }
            if (w.attackRivals) {
                g2.setColor(new Color(235, 90, 80));
                g2.drawRoundRect(dx - 1, dy - 53, 151, 29, 8, 8);
            }
        }
        drawAbilities(g2, w);
        Minimap.of(w).draw(g2, w);
        drawEvents(g2, w);
        Gui.textRight(g2, "[" + Keybinds.first(Action.HEROES) + "] Heroes   [" + Keybinds.first(Action.BESTIARY) + "] Bestiary   [" + Keybinds.first(Action.MAP) + "] Map   [" + Keybinds.first(Action.PAUSE) + "] Pause", w.gc.screenWidth - 12, w.gc.screenHeight - 12, Gui.SMALL, Gui.MUTED);
    }
}
