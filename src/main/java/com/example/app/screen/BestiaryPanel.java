package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.GameCanvas;
import com.example.app.game.AnimalType;
import com.example.app.game.Assets;
import com.example.app.game.HeroRoster;
import com.example.app.game.Progression;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.ui.Gui;
import com.example.app.world.WorldBuilder;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Overlay (key B): the species defeated at least once, one page per zone (regular species, then elites, mini bosses and the
 * boss). 4.20.41 (the user, #43: "in the bestiary keep only killed and tamed and in your army stats and lvl"): each line has its
 * level (the shaman's level it matches, coloured against his), its health and damage once in your army, and how many were
 * killed and tamed. With the debug mode's F10 (4.20.45, the user) everything it had before: the wild stats (the creature you
 * fight), the pack size, and the three states (wild, army, hero) of the hovered line. Strength (debug mode only, 4.20.2, #13) is
 * the power compared with the weakest species of the zone. The game keeps running while it is open.
 */
public final class BestiaryPanel {

    private static final Color ROW = new Color(40, 46, 60, 110);
    private static final Color ROW_HOVER = new Color(70, 80, 104, 170);
    private static final Color WILD_HEAD = new Color(130, 45, 40, 220), WILD_CELL = new Color(160, 60, 50, 45);
    private static final Color WILD_TEXT = new Color(255, 150, 130);
    private static final Color ARMY_HEAD = new Color(40, 110, 60, 220), ARMY_CELL = new Color(60, 160, 80, 45);
    private static final Color ARMY_TEXT = new Color(150, 235, 150);
    private static final Font TINY = new Font("Dialog", Font.PLAIN, 10);
    private static int page = -1;

    private BestiaryPanel() {
    }

    public static void draw(GameCanvas gc, Graphics2D g2, World w) {
        // 4.14.0: no backdrop and a see-through panel, so the game behind stays visible
        boolean full = com.example.app.debug.DevMode.numbers();
        int pw = full ? 748 : 620, ph = full ? 556 : 540, px = (gc.screenWidth - pw) / 2, py = (gc.screenHeight - ph) / 2;
        Gui.panel(g2, px, py, pw, ph, Gui.PANEL_SEE);

        int[] known = new int[Progression.ZONES], total = new int[Progression.ZONES];
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone >= 0 && t.zone < known.length) {
                total[t.zone]++;
                if (w.isDiscovered(t)) {
                    known[t.zone]++;
                }
            }
        }
        if (page < 0 || known[page] == 0) {
            int here = w.mode.creatureTier();
            page = here >= 0 && here < known.length && known[here] > 0 ? here : -1;
            for (int z = 0; z < known.length && page < 0; z++) {
                if (known[z] > 0) {
                    page = z;
                }
            }
            page = Math.max(0, page);
        }
        Gui.textCentered(g2, "Bestiary", gc.screenWidth / 2, py + 34, Gui.H2, Gui.GOLD);

        int tabW = full ? 66 : 54, tabGap = 4, tabX = px + (pw - (10 * tabW + 9 * tabGap)) / 2, tabY = py + 46;
        for (int z = 0; z < Progression.ZONES; z++) {
            String label = known[z] == 0 ? "?" : "Z" + (z + 1);
            if (Gui.button(gc, g2, tabX + z * (tabW + tabGap), tabY, tabW, 24, label, z != page && known[z] > 0)) {
                page = z;
            }
        }
        if (known[page] == 0) {
            Gui.textCentered(g2, "No species found yet: defeat a creature to learn about its kind.",
                    gc.screenWidth / 2, py + 120, Gui.BODY, Gui.MUTED);
            footer(gc, g2, py + ph);
            return;
        }
        Gui.textCentered(g2, WorldBuilder.BIOME_NAMES[page] + "  -  " + known[page] + " / " + total[page] + " species found   (your level: " + w.level + ")",
                gc.screenWidth / 2, py + 88, Gui.BODY_BOLD, Gui.TEXT);

        // Columns: the species, its level, its stats once in your army, how many were killed and tamed; with F10 the wild
        // creature's stats before them, and its pack size
        int x0 = px + 14;
        int[] col = full ? new int[]{x0, x0 + 34, x0 + 172, x0 + 208, x0 + 408, x0 + 468, x0 + 590, x0 + 650}
                : new int[]{x0, x0 + 34, x0 + 206, x0 + 252, x0 + 330, x0 + 410, x0 + 496, x0 + 552};
        int wildHp = x0 + 268, wildDmg = x0 + 328, packX = x0 + 540;
        // Strength (power vs the zone's weakest species) is for debugging only (4.20.2, the user, #13): shown while the debug
        // panel (F12) or the overlays (F10) are on (4.20.24: the debug mode is always available with gradlew run, so it
        // showed all the time). Without it Lv takes its place and the names get the room
        boolean strengthShown = com.example.app.debug.DevMode.inUse();
        if (!strengthShown) {
            col[2] = col[3];
        }
        int hy = py + 136;
        int wildX = wildHp - 8, wildW = col[4] - 22 - wildX, armyX = col[4] - 8, armyW = (full ? packX : col[6]) - 22 - armyX;
        if (full) {
            groupHeader(g2, wildX, hy - 40, wildW, "WILD", "the one you fight", WILD_HEAD, WILD_TEXT);
            Gui.text(g2, "Health", wildHp, hy, Gui.SMALL_BOLD, WILD_TEXT);
            Gui.text(g2, "Damage", wildDmg, hy, Gui.SMALL_BOLD, WILD_TEXT);
            Gui.text(g2, "Pack", packX, hy, Gui.SMALL_BOLD, Gui.GOLD);
        }
        groupHeader(g2, armyX, hy - 40, armyW, "IN YOUR ARMY", "once tamed", ARMY_HEAD, ARMY_TEXT);
        String[] head = {"", "Species", "Lv", "Strength", "Health", "Damage", "Killed", "Tamed"};
        for (int i = 1; i < head.length; i++) {
            if (i == 3 && !strengthShown) {
                continue;
            }
            Gui.text(g2, head[i], col[i], hy, Gui.SMALL_BOLD, i == 4 || i == 5 ? ARMY_TEXT : Gui.GOLD);
        }

        List<AnimalType> list = new ArrayList<>();
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone == page && w.isDiscovered(t)) {
                list.add(t);
            }
        }
        int rowH = Math.min(30, (ph - (full ? 206 : 188)) / Math.max(1, list.size()));
        int y = hy + 8;
        AnimalType hovered = null;
        double base = Progression.baseRung(page);
        for (AnimalType t : list) {
            boolean hover = full && Gui.hover(gc, px + 8, y, pw - 16, rowH - 2);
            if (hover) {
                hovered = t;
            }
            g2.setColor(hover ? ROW_HOVER : ROW);
            g2.fillRoundRect(px + 8, y, pw - 16, rowH - 2, 8, 8);
            if (full) {
                g2.setColor(WILD_CELL);
                g2.fillRect(wildX, y, wildW, rowH - 2);
            }
            g2.setColor(ARMY_CELL);
            g2.fillRect(armyX, y, armyW, rowH - 2);
            int icon = rowH - 4;
            g2.drawImage(Assets.animal(t, false, Assets.V_NORMAL, icon), col[0], y, null);
            int ty = y + rowH / 2 + 4;
            Color kind = HeroPanel.kindColor(t);
            Gui.text(g2, Gui.fit(g2, t.displayName, Gui.SMALL_BOLD, col[2] - col[1] - 6), col[1], ty, Gui.SMALL_BOLD, kind != null ? kind : Gui.TEXT);
            int lv = w.levelOf(t);
            Gui.text(g2, String.valueOf(lv), col[2], ty, Gui.SMALL_BOLD, levelColor(lv, w.level));
            if (strengthShown) {
                double strength = strength(t, base);
                Gui.text(g2, "x" + (strength < 10 ? String.format(java.util.Locale.ROOT, "%.1f", strength) : Gui.num(strength)), col[3], ty, Gui.SMALL_BOLD, strengthColor(Math.log(strength) / Math.log(2), page));
            }
            if (full) {
                Gui.text(g2, Gui.num(t.hp), wildHp, ty, Gui.SMALL_BOLD, WILD_TEXT);
                Gui.text(g2, Gui.num(t.dmg), wildDmg, ty, Gui.SMALL_BOLD, WILD_TEXT);
                Gui.text(g2, t.packMin == t.packMax ? String.valueOf(t.packMin) : t.packMin + "-" + t.packMax, packX, ty, Gui.SMALL, Gui.TEXT);
            }
            Gui.text(g2, Gui.num(t.tamedHp), col[4], ty, Gui.SMALL_BOLD, ARMY_TEXT);
            Gui.text(g2, Gui.num(t.tamedDmg), col[5], ty, Gui.SMALL_BOLD, ARMY_TEXT);
            Gui.text(g2, String.valueOf(w.heroes.kills[t.ordinal()]), col[6], ty, Gui.SMALL, w.heroes.isUnlocked(t) ? Gui.GOLD : Gui.TEXT);
            Gui.text(g2, String.valueOf(w.tamed[t.ordinal()]), col[7], ty, Gui.SMALL, Gui.TEXT);
            y += rowH;
        }

        if (hovered != null) {
            details(g2, w, hovered, px + 16, py + ph - 62);
            footer(gc, g2, py + ph);
            return;
        }
        if (full) {
            Gui.text(g2, "Wild: the creature you meet and fight.  In your army: the same species once you have tamed it.", px + 16, py + ph - 62, Gui.SMALL, Gui.TEXT);
            Gui.text(g2, "Bosses: wild = the gate guard, army = the far weaker copy you get each time you beat it.  Lv: vs yours.", px + 16, py + ph - 44, Gui.SMALL, Gui.MUTED);
        }
        // What the colours of the names mean
        int lx = px + 16, dy = py + ph - 26;
        String s = strengthShown ? "Strength: power vs the zone's weakest species.  Names: " : "Names: ";
        Gui.text(g2, s, lx, dy, Gui.SMALL, Gui.MUTED);
        lx += g2.getFontMetrics(Gui.SMALL).stringWidth(s);
        for (AnimalType.Kind k : new AnimalType.Kind[]{AnimalType.Kind.ELITE, AnimalType.Kind.MINIBOSS, AnimalType.Kind.BOSS}) {
            String label = k == AnimalType.Kind.ELITE ? "elite" : k == AnimalType.Kind.MINIBOSS ? "mini boss" : "boss";
            Color c = k == AnimalType.Kind.ELITE ? HeroPanel.kindColor(AnimalType.elites().getFirst())
                    : k == AnimalType.Kind.MINIBOSS ? HeroPanel.kindColor(AnimalType.miniBossesOf(0).getFirst()) : HeroPanel.kindColor(AnimalType.bossOfZone(0));
            Gui.text(g2, label, lx, dy, Gui.SMALL_BOLD, c);
            lx += g2.getFontMetrics(Gui.SMALL_BOLD).stringWidth(label + "  ");
        }
        footer(gc, g2, py + ph);
    }

    /** Details of the hovered species (F10): its behavior, its three states (wild, in your army, hero), where it lives. */
    private static void details(Graphics2D g2, World w, AnimalType t, int x, int dy) {
        StringBuilder zones = new StringBuilder();
        for (int z : t.zones) {
            zones.append(zones.isEmpty() ? "" : ", ").append(z + 1);
        }
        Gui.text(g2, t.displayName + (t.isRegular() ? "" : " (" + t.kindLabel().toLowerCase(java.util.Locale.ROOT) + ")") + ": " + (t.boss ? "" : t.role + ", ") + t.behavior + (t.has("venom") ? " (venom)" : "")
                + "   attack every " + String.format(java.util.Locale.ROOT, "%.1f s", t.atk) + ", reach " + String.format(java.util.Locale.ROOT, "%.1f", t.reach)
                + " tiles, speed " + String.format(java.util.Locale.ROOT, "%.1f", t.speed), x, dy, Gui.SMALL, Gui.TEXT);
        int lx = state(g2, x, dy + 18, t.boss && !t.isLegend() ? "Wild (gate guard)" : "Wild", t.hp, t.dmg, WILD_TEXT);
        lx = state(g2, lx, dy + 18, t.boss ? "Army copy" : "In your army", t.tamedHp, t.tamedDmg, ARMY_TEXT);
        double mul = w.heroes.statMul(t);
        state(g2, lx, dy + 18, w.heroes.isUnlocked(t) ? "Hero level " + w.heroes.level(t) : "Hero (after " + HeroRoster.killsToUnlock(t) + " kills)",
                t.heroHp * mul, t.heroDmg * mul, Gui.GOLD);
        String where = t.isLegend() ? "Flies between the islets of the sea, rises from its ashes once per fight, always tamed when defeated"
                : t.boss ? (t.isZoneBoss() ? "Guards zone " + zones + "'s gate, always tamed when defeated" : "Guards a side gate of zone " + zones + ", always tamed when defeated")
                : t.isElite() ? "At its spot day and night, roams zone " + zones + " at night, always tamed when defeated"
                : "Lives in zone " + zones;
        Gui.text(g2, where + "   Level " + w.levelOf(t) + "   XP " + Gui.num(t.xp) + (w.levelOf(t) < w.level ? " (x" + String.format(java.util.Locale.ROOT, "%.2f", World.xpLevelMul(w.levelOf(t), w.level)) + ": below your level)" : ""), x, dy + 36, Gui.SMALL, Gui.MUTED);
    }

    /** "Label  health X  damage Y" in the state's color; returns where the next one starts. */
    private static int state(Graphics2D g2, int x, int y, String label, double hp, double dmg, Color c) {
        String s = label + ": " + Gui.num(hp) + " health, " + Gui.num(dmg) + " damage";
        Gui.text(g2, s, x, y, Gui.SMALL_BOLD, c);
        return x + g2.getFontMetrics(Gui.SMALL_BOLD).stringWidth(s) + 18;
    }

    /** A colored box over a group of columns: its title and what it means. */
    private static void groupHeader(Graphics2D g2, int x, int y, int w, String title, String sub, Color back, Color text) {
        g2.setColor(back);
        g2.fillRoundRect(x, y, w, 24, 8, 8);
        Gui.textCentered(g2, title, x + w / 2, y + 11, Gui.SMALL_BOLD, text);
        Gui.textCentered(g2, sub, x + w / 2, y + 22, TINY, Gui.TEXT);
    }

    /** Species level against the shaman's: green below, white at it, orange one above, red further up. */
    private static Color levelColor(int lv, int shaman) {
        return lv < shaman ? new Color(140, 220, 140) : lv == shaman ? Gui.TEXT : lv == shaman + 1 ? new Color(255, 170, 80) : new Color(255, 100, 90);
    }

    /**
     * Power (sqrt(health) x damage per second) of the wild species compared with the zone's weakest one: doubles per rung for
     * regular species (every role has the same power on a rung); elites, mini bosses and bosses from their actual stats.
     */
    private static double strength(AnimalType t, double base) {
        if (t.isRegular()) {
            return Math.pow(2, t.rung - base);
        }
        double m = Progression.rungMul(base);
        double ref = Progression.power(AnimalType.BASE_HP * m, AnimalType.BASE_DMG * m / 0.9);     // a skirmisher on the base rung
        return t.power() / ref;
    }

    /** Colour of a strength: green for the zone's weakest species, red from its strongest one up (4.16.0: by rungs). */
    private static Color strengthColor(double rel, int zone) {
        double r = Math.max(0, Math.min(1, rel / Math.max(1e-6, Progression.topRung(zone) - Progression.baseRung(zone))));
        return new Color((int) (140 + 115 * r), (int) (220 - 120 * r), (int) (140 - 70 * r));
    }

    private static void footer(GameCanvas gc, Graphics2D g2, int bottom) {
        Gui.textCentered(g2, "[" + Keybinds.first(Action.BESTIARY) + "] or [Esc] to close",
                gc.screenWidth / 2, bottom - 10, Gui.SMALL, Gui.MUTED);
    }
}
