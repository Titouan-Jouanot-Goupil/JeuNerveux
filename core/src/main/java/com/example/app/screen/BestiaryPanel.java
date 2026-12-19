package com.example.app.screen;

import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.game.Shown;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.Progression;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.world.WorldBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Overlay (key B): the species defeated at least once, one page per zone (regular species, then elites, mini bosses and the
 * boss). 4.20.41 (the user, #43: "in the bestiary keep only killed and tamed and in your army stats and lvl"): each line has its
 * level (the shaman's level it matches, coloured against his) and how many were killed and tamed; its health and damage once in
 * your army only at a camp hut or with F10 (5.2.7, the user, #48: "I don't want the your army stats in the species tab. But F10
 * should still show it", #49: "You can only see the army stats at the hut while not in debug mode"). With the debug mode's F10
 * (4.20.45, the user) everything it had before: the wild stats (the creature you fight), the pack size, and the three states
 * (wild, army, hero) of the hovered line. Strength (debug mode only, 4.20.2, #13) is
 * the power compared with the weakest species of the zone. The game keeps running while it is open.
 */
public final class BestiaryPanel {

    private static final Rgb ROW = Rgb.of(40, 46, 60, 110);
    private static final Rgb ROW_HOVER = Rgb.of(70, 80, 104, 170);
    private static final Rgb WILD_HEAD = Rgb.of(130, 45, 40, 220), WILD_CELL = Rgb.of(160, 60, 50, 45);
    private static final Rgb WILD_TEXT = Rgb.of(255, 150, 130);
    private static final Rgb ARMY_HEAD = Rgb.of(40, 110, 60, 220), ARMY_CELL = Rgb.of(60, 160, 80, 45);
    private static final Rgb ARMY_TEXT = Rgb.of(150, 235, 150);
    private static final TextStyle TINY = TextStyle.plain(10);
    private static int page = -1;

    private BestiaryPanel() {
    }

    public static void draw(App gc, Gfx g, World w) {
        // 4.14.0: no backdrop and a see-through panel, so the game behind stays visible
        // The wild stats with F10; the army stats (health and damage once tamed) with F10, or at a camp hut (5.2.7, the user, #48
        // and #49); their rules in ui.properties since 5.3.1 (Shown), the wild columns bring the army ones
        boolean full = Shown.is("show.bestiary_wild", w);
        boolean army = full || Shown.is("show.bestiary_army", w);
        int pw = full ? 748 : 620, ph = full ? 556 : 540, px = (gc.screenWidth - pw) / 2, py = (gc.screenHeight - ph) / 2;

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
        List<AnimalType> list = new ArrayList<>();
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone == page && w.isDiscovered(t)) {
                list.add(t);
            }
        }
        int rowH = Math.min(30, (ph - (full ? 206 : 188)) / Math.max(1, list.size()));
        // 5.2.9, the user ("the screen is darker everywhere... not good"): the dark only behind the title, tabs, headers and rows
        // (they end 2 below the last one), and the footer lines (with F10 three of them)
        Ui.frame(g, px, py, pw, ph);
        int top = known[page] == 0 ? 126 : 142 + list.size() * rowH;
        Ui.strip(g, px, pw, py + 4, top);
        int foot = Math.max(py + ph - (full ? 76 : 40), py + 6 + top);
        Ui.strip(g, px, pw, foot, py + ph - 4 - foot);
        Ui.textCentered(g, "Bestiary", gc.screenWidth / 2, py + 34, TextStyle.H2, Ui.GOLD);

        int tabW = full ? 66 : 54, tabGap = 4, tabX = px + (pw - (10 * tabW + 9 * tabGap)) / 2, tabY = py + 46;
        for (int z = 0; z < Progression.ZONES; z++) {
            String label = known[z] == 0 ? "?" : "Z" + (z + 1);
            if (Ui.button(g, gc.keyH, tabX + z * (tabW + tabGap), tabY, tabW, 24, label, z != page && known[z] > 0)) {
                page = z;
            }
        }
        if (known[page] == 0) {
            Ui.textCentered(g, "No species found yet: defeat a creature to learn about its kind.",
                    gc.screenWidth / 2, py + 120, TextStyle.BODY, Ui.MUTED);
            footer(gc, g, py + ph);
            return;
        }
        Ui.textCentered(g, WorldBuilder.BIOME_NAMES[page] + "  -  " + known[page] + " / " + total[page] + " species found   (your level: " + w.level + ")",
                gc.screenWidth / 2, py + 88, TextStyle.BODY_BOLD, Ui.TEXT);

        // Columns: the species, its level, its stats once in your army (at a hut), how many were killed and tamed; with F10 the wild
        // creature's stats before them, and its pack size
        int x0 = px + 14;
        int[] col = full ? new int[]{x0, x0 + 34, x0 + 172, x0 + 208, x0 + 408, x0 + 468, x0 + 590, x0 + 650}
                : army ?new int[]{x0, x0 + 34, x0 + 206, x0 + 252, x0 + 330, x0 + 410, x0 + 496, x0 + 552}
                : new int[]{x0, x0 + 34, x0 + 284, x0 + 330, 0, 0, x0 + 420, x0 + 510};
        int wildHp = x0 + 268, wildDmg = x0 + 328, packX = x0 + 540;
        // Strength (power vs the zone's weakest species) is for debugging only (4.20.2, the user, #13): shown while the debug
        // panel (F12) or the overlays (F10) are on (4.20.24: the debug mode is always available with gradlew run, so it
        // showed all the time). Without it Lv takes its place and the names get the room
        boolean strengthShown = Shown.is("show.bestiary_strength", w);
        if (!strengthShown) {
            col[2] = col[3];
        }
        int hy = py + 136;
        int wildX = wildHp - 8, wildW = col[4] - 22 - wildX, armyX = col[4] - 8, armyW = (full ? packX : col[6]) - 22 - armyX;
        if (full) {
            groupHeader(g, wildX, hy - 40, wildW, "WILD", "the one you fight", WILD_HEAD, WILD_TEXT);
            Ui.text(g, "Health", wildHp, hy, TextStyle.SMALL_BOLD, WILD_TEXT);
            Ui.text(g, "Damage", wildDmg, hy, TextStyle.SMALL_BOLD, WILD_TEXT);
            Ui.text(g, "Pack", packX, hy, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        if (army) {
            groupHeader(g, armyX, hy - 40, armyW, "IN YOUR ARMY", "once tamed", ARMY_HEAD, ARMY_TEXT);
        }
        String[] head = {"", "Species", "Lv", "Strength", "Health", "Damage", "Killed", "Tamed"};
        for (int i = 1; i < head.length; i++) {
            if (i == 3 && !strengthShown || (i == 4 || i == 5) && !army) {
                continue;
            }
            Ui.text(g, head[i], col[i], hy, TextStyle.SMALL_BOLD, i == 4 || i == 5 ? ARMY_TEXT : Ui.GOLD);
        }

        int y = hy + 8;
        AnimalType hovered = null;
        double base = Progression.baseRung(page);
        for (AnimalType t : list) {
            boolean hover = full && Ui.hover(gc.keyH, px + 8, y, pw - 16, rowH - 2);
            if (hover) {
                hovered = t;
            }
            g.setColor(hover ? ROW_HOVER : ROW);
            g.fillRoundRect(px + 8, y, pw - 16, rowH - 2, 8, 8);
            if (full) {
                g.setColor(WILD_CELL);
                g.fillRect(wildX, y, wildW, rowH - 2);
            }
            if (army) {
                g.setColor(ARMY_CELL);
                g.fillRect(armyX, y, armyW, rowH - 2);
            }
            int icon = rowH - 4;
            g.drawImage(g.art().animal(t, false, Art.V_NORMAL, icon, 0), col[0], y);
            int ty = y + rowH / 2 + 4;
            Rgb kind = HeroPanel.kindColor(t);
            Ui.text(g, Ui.fit(g, t.displayName, TextStyle.SMALL_BOLD, col[2] - col[1] - 6), col[1], ty, TextStyle.SMALL_BOLD, kind != null ? kind : Ui.TEXT);
            int lv = w.levelOf(t);
            Ui.text(g, String.valueOf(lv), col[2], ty, TextStyle.SMALL_BOLD, levelColor(lv, w.level));
            if (strengthShown) {
                double strength = strength(t, base);
                Ui.text(g, "x" + (strength < 10 ? String.format(java.util.Locale.ROOT, "%.1f", strength) : Text.num(strength)), col[3], ty, TextStyle.SMALL_BOLD, strengthColor(Math.log(strength) / Math.log(2), page));
            }
            if (full) {
                Ui.text(g, Text.num(t.hp), wildHp, ty, TextStyle.SMALL_BOLD, WILD_TEXT);
                Ui.text(g, Text.num(t.dmg), wildDmg, ty, TextStyle.SMALL_BOLD, WILD_TEXT);
                Ui.text(g, t.packMin == t.packMax ? String.valueOf(t.packMin) : t.packMin + "-" + t.packMax, packX, ty, TextStyle.SMALL, Ui.TEXT);
            }
            if (army) {
                Ui.text(g, Text.num(t.tamedHp), col[4], ty, TextStyle.SMALL_BOLD, ARMY_TEXT);
                Ui.text(g, Text.num(t.tamedDmg), col[5], ty, TextStyle.SMALL_BOLD, ARMY_TEXT);
            }
            Ui.text(g, String.valueOf(w.heroes.kills[t.ordinal()]), col[6], ty, TextStyle.SMALL, w.heroes.isUnlocked(t) ? Ui.GOLD : Ui.TEXT);
            Ui.text(g, String.valueOf(w.tamed[t.ordinal()]), col[7], ty, TextStyle.SMALL, Ui.TEXT);
            y += rowH;
        }

        if (hovered != null) {
            details(g, w, hovered, px + 16, py + ph - 62);
            footer(gc, g, py + ph);
            return;
        }
        if (full) {
            Ui.text(g, Ui.fit(g, "Wild: the creature you meet and fight.  In your army: the same species once you have tamed it.", TextStyle.SMALL, pw - 32), px + 16, py + ph - 62, TextStyle.SMALL, Ui.TEXT);
            Ui.text(g, Ui.fit(g, "Bosses: wild = the gate guard, army = the far weaker copy you get each time you beat it.  Lv: vs yours.", TextStyle.SMALL, pw - 32), px + 16, py + ph - 44, TextStyle.SMALL, Ui.MUTED);
        }
        // What the colours of the names mean
        int lx = px + 16, dy = py + ph - 26;
        String s = strengthShown ? "Strength: power vs the zone's weakest species.  Names: " : "Names: ";
        Ui.text(g, s, lx, dy, TextStyle.SMALL, Ui.MUTED);
        lx += g.stringWidth(TextStyle.SMALL, s);
        for (AnimalType.Kind k : new AnimalType.Kind[]{AnimalType.Kind.ELITE, AnimalType.Kind.MINIBOSS, AnimalType.Kind.BOSS}) {
            String label = k == AnimalType.Kind.ELITE ? "elite" : k == AnimalType.Kind.MINIBOSS ? "mini boss" : "boss";
            Rgb c = k == AnimalType.Kind.ELITE ? HeroPanel.kindColor(AnimalType.elites().getFirst())
                    : k == AnimalType.Kind.MINIBOSS ? HeroPanel.kindColor(AnimalType.miniBossesOf(0).getFirst()) : HeroPanel.kindColor(AnimalType.bossOfZone(0));
            Ui.text(g, label, lx, dy, TextStyle.SMALL_BOLD, c);
            lx += g.stringWidth(TextStyle.SMALL_BOLD, label + "  ");
        }
        footer(gc, g, py + ph);
    }

    /** Details of the hovered species (F10): its behavior, its three states (wild, in your army, hero), where it lives. */
    private static void details(Gfx g, World w, AnimalType t, int x, int dy) {
        StringBuilder zones = new StringBuilder();
        for (int z : t.zones) {
            zones.append(zones.isEmpty() ? "" : ", ").append(z + 1);
        }
        Ui.text(g, t.displayName + (t.isRegular() ? "" : " (" + t.kindLabel().toLowerCase(java.util.Locale.ROOT) + ")") + ": " + (t.boss ? "" : t.role + ", ") + t.behavior + (t.has("venom") ? " (venom)" : "")
                + "   attack every " + String.format(java.util.Locale.ROOT, "%.1f s", t.atk) + ", reach " + String.format(java.util.Locale.ROOT, "%.1f", t.reach)
                + " tiles, speed " + String.format(java.util.Locale.ROOT, "%.1f", t.speed), x, dy, TextStyle.SMALL, Ui.TEXT);
        int lx = state(g, x, dy + 18, t.boss && !t.isLegend() ? "Wild (gate guard)" : "Wild", t.hp, t.dmg, WILD_TEXT);
        lx = state(g, lx, dy + 18, t.boss ? "Army copy" : "In your army", t.tamedHp, t.tamedDmg, ARMY_TEXT);
        double mul = w.heroes.statMul(t);
        state(g, lx, dy + 18, w.heroes.isUnlocked(t) ? "Hero level " + w.heroes.level(t) : "Hero (after " + HeroRoster.killsToUnlock(t) + " kills)",
                t.heroHp * mul, t.heroDmg * mul, Ui.GOLD);
        String where = t.isLegend() ? "Flies between the islets of the sea, rises from its ashes once per fight, always tamed when defeated"
                : t.boss ? (t.isZoneBoss() ? "Guards zone " + zones + "'s gate, always tamed when defeated" : "Guards a side gate of zone " + zones + ", always tamed when defeated")
                : t.isElite() ? "At its spot day and night, roams zone " + zones + " at night, always tamed when defeated"
                : "Lives in zone " + zones;
        Ui.text(g, where + "   Level " + w.levelOf(t) + "   XP " + Text.num(t.xp) + (w.levelOf(t) < w.level ? " (x" + String.format(java.util.Locale.ROOT, "%.2f", World.xpLevelMul(w.levelOf(t), w.level)) + ": below your level)" : ""), x, dy + 36, TextStyle.SMALL, Ui.MUTED);
    }

    /** "Label  health X  damage Y" in the state's color; returns where the next one starts. */
    private static int state(Gfx g, int x, int y, String label, double hp, double dmg, Rgb c) {
        String s = label + ": " + Text.num(hp) + " health, " + Text.num(dmg) + " damage";
        Ui.text(g, s, x, y, TextStyle.SMALL_BOLD, c);
        return x + g.stringWidth(TextStyle.SMALL_BOLD, s) + 18;
    }

    /** A colored box over a group of columns: its title and what it means. */
    private static void groupHeader(Gfx g, int x, int y, int w, String title, String sub, Rgb back, Rgb text) {
        g.setColor(back);
        g.fillRoundRect(x, y, w, 24, 8, 8);
        Ui.textCentered(g, title, x + w / 2, y + 11, TextStyle.SMALL_BOLD, text);
        Ui.textCentered(g, sub, x + w / 2, y + 22, TINY, Ui.TEXT);
    }

    /** Species level against the shaman's: green below, white at it, orange one above, red further up. */
    private static Rgb levelColor(int lv, int shaman) {
        return lv < shaman ? Rgb.of(140, 220, 140) : lv == shaman ? Ui.TEXT : lv == shaman + 1 ? Rgb.of(255, 170, 80) : Rgb.of(255, 100, 90);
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
    private static Rgb strengthColor(double rel, int zone) {
        double r = Math.max(0, Math.min(1, rel / Math.max(1e-6, Progression.topRung(zone) - Progression.baseRung(zone))));
        return Rgb.of((int) (140 + 115 * r), (int) (220 - 120 * r), (int) (140 - 70 * r));
    }

    private static void footer(App gc, Gfx g, int bottom) {
        Ui.textCentered(g, "[" + Keybinds.first(Action.BESTIARY) + "] or [Esc] to close",
                gc.screenWidth / 2, bottom - 10, TextStyle.SMALL, Ui.MUTED);
    }
}
