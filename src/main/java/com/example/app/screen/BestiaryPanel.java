package com.example.app.screen;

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
 * Overlay (key B): the stats of every species defeated at least once, one page per zone (regular species, then
 * elites, mini bosses and the boss). Strength (debug mode only, 4.20.2, #13) is the power compared with the weakest species of
 * the zone: it doubles from one species to the next. Bosses and mini bosses show their wild state (the guard) and
 * their army copy (always tamed when defeated); the hovered line gives the hero's stats.
 * Wild and army columns are grouped under colored headers; Lv is the level of the wild creature (the shaman's level
 * it matches), colored against the shaman's level.
 * The game keeps running while it is open.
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
        int pw = 748, ph = 556, px = (gc.screenWidth - pw) / 2, py = (gc.screenHeight - ph) / 2;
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

        int tabW = 66, tabGap = 4, tabX = px + (pw - (10 * tabW + 9 * tabGap)) / 2, tabY = py + 46;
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

        // Columns: the wild creature (what you fight) and the same species in your army (once tamed) in two groups
        int x0 = px + 14;
        int[] col = {x0, x0 + 34, x0 + 172, x0 + 208, x0 + 268, x0 + 328, x0 + 408, x0 + 468, x0 + 540, x0 + 590, x0 + 650};
        // Strength (power vs the zone's weakest species) is for debugging only (4.20.2, the user, #13): shown while the debug
        // panel (F12) or the overlays (F10) are on (4.20.24: the debug mode is always available with gradlew run, so it
        // showed all the time). Without it Lv takes its place and the names get the room
        boolean strengthShown = com.example.app.debug.DevMode.inUse();
        if (!strengthShown) {
            col[2] = col[3];
        }
        int hy = py + 136;
        int wildX = col[4] - 8, wildW = col[6] - 22 - wildX, armyX = col[6] - 8, armyW = col[8] - 22 - armyX;
        groupHeader(g2, wildX, hy - 40, wildW, "WILD", "the one you fight", WILD_HEAD, WILD_TEXT);
        groupHeader(g2, armyX, hy - 40, armyW, "IN YOUR ARMY", "once tamed", ARMY_HEAD, ARMY_TEXT);
        String[] head = {"", "Species", "Lv", "Strength", "Health", "Damage", "Health", "Damage", "Pack", "Kills", "Tamed"};
        for (int i = 1; i < head.length; i++) {
            if (i == 3 && !strengthShown) {
                continue;
            }
            Color c = i == 4 || i == 5 ? WILD_TEXT : i == 6 || i == 7 ? ARMY_TEXT : Gui.GOLD;
            Gui.text(g2, head[i], col[i], hy, Gui.SMALL_BOLD, c);
        }

        List<AnimalType> list = new ArrayList<>();
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone == page && w.isDiscovered(t)) {
                list.add(t);
            }
        }
        int rowH = Math.min(30, (ph - 206) / Math.max(1, list.size()));
        int y = hy + 8;
        AnimalType hovered = null;
        double base = Progression.baseRung(page);
        for (AnimalType t : list) {
            boolean hover = Gui.hover(gc, px + 8, y, pw - 16, rowH - 2);
            if (hover) {
                hovered = t;
            }
            g2.setColor(hover ? ROW_HOVER : ROW);
            g2.fillRoundRect(px + 8, y, pw - 16, rowH - 2, 8, 8);
            g2.setColor(WILD_CELL);
            g2.fillRect(wildX, y, wildW, rowH - 2);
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
            Gui.text(g2, Gui.num(t.hp), col[4], ty, Gui.SMALL_BOLD, WILD_TEXT);
            Gui.text(g2, Gui.num(t.dmg), col[5], ty, Gui.SMALL_BOLD, WILD_TEXT);
            Gui.text(g2, Gui.num(t.tamedHp), col[6], ty, Gui.SMALL_BOLD, ARMY_TEXT);
            Gui.text(g2, Gui.num(t.tamedDmg), col[7], ty, Gui.SMALL_BOLD, ARMY_TEXT);
            Gui.text(g2, t.packMin == t.packMax ? String.valueOf(t.packMin) : t.packMin + "-" + t.packMax, col[8], ty, Gui.SMALL, Gui.TEXT);
            int kills = w.heroes.kills[t.ordinal()];
            Gui.text(g2, String.valueOf(kills), col[9], ty, Gui.SMALL, w.heroes.isUnlocked(t) ? Gui.GOLD : Gui.TEXT);
            Gui.text(g2, String.valueOf(w.tamed[t.ordinal()]), col[10], ty, Gui.SMALL, Gui.TEXT);
            y += rowH;
        }

        // Details of the hovered species: its three states (wild, in your army, hero)
        int dy = py + ph - 62;
        if (hovered != null) {
            AnimalType t = hovered;
            StringBuilder zones = new StringBuilder();
            for (int z : t.zones) {
                zones.append(zones.isEmpty() ? "" : ", ").append(z + 1);
            }
            Gui.text(g2, t.displayName + (t.isRegular() ? "" : " (" + t.kindLabel().toLowerCase(java.util.Locale.ROOT) + ")") + ": " + (t.boss ? "" : t.role + ", ") + t.behavior + (t.has("venom") ? " (venom)" : "")
                    + "   attack every " + String.format(java.util.Locale.ROOT, "%.1f s", t.atk) + ", reach " + String.format(java.util.Locale.ROOT, "%.1f", t.reach)
                    + " tiles, speed " + String.format(java.util.Locale.ROOT, "%.1f", t.speed), px + 16, dy, Gui.SMALL, Gui.TEXT);
            int lx = px + 16, ly = dy + 18;
            lx = state(g2, lx, ly, t.isLegend() ? "Wild" : t.boss ? "Wild (gate guard)" : "Wild", t.hp, t.dmg, WILD_TEXT);
            lx = state(g2, lx, ly, t.boss ? "Army copy" : "In your army", t.tamedHp, t.tamedDmg, ARMY_TEXT);
            double hp = w.heroes.statMul(t);
            state(g2, lx, ly, w.heroes.isUnlocked(t) ? "Hero level " + w.heroes.level(t) : "Hero (after " + HeroRoster.killsToUnlock(t) + " kills)",
                    t.heroHp * hp, t.heroDmg * hp, Gui.GOLD);
            String where = t.isLegend() ? "Flies between the islets of the sea, rises from its ashes once per fight, always tamed when defeated"
                    : t.boss ? (t.isZoneBoss() ? "Guards zone " + zones + "'s gate, always tamed when defeated" : "Guards a side gate of zone " + zones + ", always tamed when defeated")
                    : t.isElite() ? "At its spot day and night, roams zone " + zones + " at night, always tamed when defeated"
                    : "Lives in zone " + zones;
            Gui.text(g2, where + "   Level " + w.levelOf(t) + "   XP " + Gui.num(t.xp) + (w.levelOf(t) < w.level ? " (x" + String.format(java.util.Locale.ROOT, "%.2f", World.xpLevelMul(w.levelOf(t), w.level)) + ": below your level)" : ""), px + 16, dy + 36, Gui.SMALL, Gui.MUTED);
        } else {
            Gui.text(g2, "Wild: the creature you meet and fight.  In your army: the same species once you have tamed it.",
                    px + 16, dy, Gui.SMALL, Gui.TEXT);
            Gui.text(g2, "Bosses: wild = the gate guard, army = the far weaker copy you get each time you beat it.  Lv: vs yours.",
                    px + 16, dy + 18, Gui.SMALL, Gui.MUTED);
            int lx = px + 16;
            String s = strengthShown ? "Strength: power vs the zone's weakest species.  Names: " : "Names: ";
            Gui.text(g2, s, lx, dy + 36, Gui.SMALL, Gui.MUTED);
            lx += g2.getFontMetrics(Gui.SMALL).stringWidth(s);
            for (AnimalType.Kind k : new AnimalType.Kind[]{AnimalType.Kind.ELITE, AnimalType.Kind.MINIBOSS, AnimalType.Kind.BOSS}) {
                String label = k == AnimalType.Kind.ELITE ? "elite" : k == AnimalType.Kind.MINIBOSS ? "mini boss" : "boss";
                Color c = k == AnimalType.Kind.ELITE ? HeroPanel.kindColor(AnimalType.elites().getFirst())
                        : k == AnimalType.Kind.MINIBOSS ? HeroPanel.kindColor(AnimalType.miniBossesOf(0).getFirst()) : HeroPanel.kindColor(AnimalType.bossOfZone(0));
                Gui.text(g2, label, lx, dy + 36, Gui.SMALL_BOLD, c);
                lx += g2.getFontMetrics(Gui.SMALL_BOLD).stringWidth(label + "  ");
            }
        }
        footer(gc, g2, py + ph);
    }

    /** A colored box over a group of columns: its title and what it means. */
    private static void groupHeader(Graphics2D g2, int x, int y, int w, String title, String sub, Color back, Color text) {
        g2.setColor(back);
        g2.fillRoundRect(x, y, w, 24, 8, 8);
        Gui.textCentered(g2, title, x + w / 2, y + 11, Gui.SMALL_BOLD, text);
        Gui.textCentered(g2, sub, x + w / 2, y + 22, TINY, Gui.TEXT);
    }

    /** "Label  health X  damage Y" in the state's color; returns where the next one starts. */
    private static int state(Graphics2D g2, int x, int y, String label, double hp, double dmg, Color c) {
        String s = label + ": " + Gui.num(hp) + " health, " + Gui.num(dmg) + " damage";
        Gui.text(g2, s, x, y, Gui.SMALL_BOLD, c);
        return x + g2.getFontMetrics(Gui.SMALL_BOLD).stringWidth(s) + 18;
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
        Gui.textCentered(g2, "[" + Keybinds.first(Keybinds.Action.BESTIARY) + "] or [Esc] to close",
                gc.screenWidth / 2, bottom - 10, Gui.SMALL, Gui.MUTED);
    }
}
