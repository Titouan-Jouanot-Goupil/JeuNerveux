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
 * elites, mini bosses and the boss). Strength is the power (health x damage) compared with the weakest species of
 * the zone: it doubles from one species to the next. Bosses and mini bosses show their wild state (the guard) and
 * their army copy (always tamed when defeated); the hovered line gives the hero's stats.
 */
public final class BestiaryPanel {

    private static final Color ROW = new Color(40, 46, 60, 200);
    private static final Color ROW_HOVER = new Color(70, 80, 104, 230);
    private static int page = -1;

    private BestiaryPanel() {
    }

    public static void draw(GameCanvas gc, Graphics2D g2, World w) {
        Gui.dim(g2, gc.screenWidth, gc.screenHeight, 150);
        int pw = 748, ph = 556, px = (gc.screenWidth - pw) / 2, py = (gc.screenHeight - ph) / 2;
        Gui.panel(g2, px, py, pw, ph);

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
        Gui.textCentered(g2, WorldBuilder.BIOME_NAMES[page] + "  -  " + known[page] + " / " + total[page] + " species found",
                gc.screenWidth / 2, py + 92, Gui.BODY_BOLD, Gui.TEXT);

        // Columns
        int x0 = px + 14;
        int[] col = {x0, x0 + 34, x0 + 190, x0 + 262, x0 + 340, x0 + 410, x0 + 488, x0 + 558, x0 + 624, x0 + 676};
        int hy = py + 130;
        String[] head = {"", "Species", "Strength", "Health", "Damage", "Health", "Damage", "Pack", "Kills", "Tamed"};
        Gui.text(g2, "wild", col[3] + 30, hy - 15, Gui.SMALL, Gui.MUTED);
        Gui.text(g2, "in your army", col[5] + 14, hy - 15, Gui.SMALL, Gui.MUTED);
        for (int i = 1; i < head.length; i++) {
            Gui.text(g2, head[i], col[i], hy, Gui.SMALL_BOLD, Gui.GOLD);
        }

        List<AnimalType> list = new ArrayList<>();
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone == page && w.isDiscovered(t)) {
                list.add(t);
            }
        }
        int rowH = Math.min(30, (ph - 190) / Math.max(1, list.size()));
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
            int icon = rowH - 4;
            g2.drawImage(Assets.animal(t, false, Assets.V_NORMAL, icon), col[0], y, null);
            int ty = y + rowH / 2 + 4;
            Color kind = HeroPanel.kindColor(t);
            Gui.text(g2, Gui.fit(g2, t.displayName, Gui.SMALL_BOLD, col[2] - col[1] - 8), col[1], ty, Gui.SMALL_BOLD, kind != null ? kind : Gui.TEXT);
            double strength = strength(t, base);
            Gui.text(g2, "x" + (strength < 10 ? String.format(java.util.Locale.ROOT, "%.1f", strength) : Gui.num(strength)), col[2], ty, Gui.SMALL_BOLD, strengthColor(Math.log(strength) / Math.log(2), Progression.zoneSize(page)));
            Gui.text(g2, Gui.num(t.hp), col[3], ty, Gui.SMALL, Gui.TEXT);
            Gui.text(g2, Gui.num(t.dmg), col[4], ty, Gui.SMALL, Gui.TEXT);
            Gui.text(g2, Gui.num(t.tamedHp), col[5], ty, Gui.SMALL, Gui.TEXT);
            Gui.text(g2, Gui.num(t.tamedDmg), col[6], ty, Gui.SMALL, Gui.TEXT);
            Gui.text(g2, t.packMin == t.packMax ? String.valueOf(t.packMin) : t.packMin + "-" + t.packMax, col[7], ty, Gui.SMALL, Gui.TEXT);
            int kills = w.heroes.kills[t.ordinal()];
            Gui.text(g2, String.valueOf(kills), col[8], ty, Gui.SMALL, w.heroes.isUnlocked(t) ? Gui.GOLD : Gui.TEXT);
            Gui.text(g2, String.valueOf(w.tamed[t.ordinal()]), col[9], ty, Gui.SMALL, Gui.TEXT);
            y += rowH;
        }

        // Details of the hovered species
        int dy = py + ph - 46;
        if (hovered != null) {
            AnimalType t = hovered;
            StringBuilder zones = new StringBuilder();
            for (int z : t.zones) {
                zones.append(zones.isEmpty() ? "" : ", ").append(z + 1);
            }
            Gui.text(g2, t.displayName + (t.isRegular() ? "" : " (" + t.kindLabel().toLowerCase(java.util.Locale.ROOT) + ")") + ": " + (t.boss ? "" : t.role + ", ") + t.behavior + (t.has("venom") ? " (venom)" : "")
                    + "   attack every " + String.format(java.util.Locale.ROOT, "%.1f s", t.atk) + ", reach " + String.format(java.util.Locale.ROOT, "%.1f", t.reach)
                    + " tiles, speed " + String.format(java.util.Locale.ROOT, "%.1f", t.speed), px + 16, dy, Gui.SMALL, Gui.TEXT);
            double hp = w.heroes.power(t);
            String hero = (w.heroes.isUnlocked(t) ? "Hero unlocked" : "Hero after " + HeroRoster.killsToUnlock(t) + " kills")
                    + ": health " + Gui.num(t.tamedHp * HeroRoster.HP_MUL * hp) + ", damage " + Gui.num(t.tamedDmg * HeroRoster.DMG_MUL * hp);
            String where = t.boss ? (t.isZoneBoss() ? "Guards zone " + zones + "'s gate, always tamed" : "Guards a side gate of zone " + zones + ", always tamed")
                    : (t.isElite() ? "Rare, anywhere in zone " : "Lives in zone ") + zones;
            Gui.text(g2, where + "   XP " + Gui.num(t.xp) + "   " + hero, px + 16, dy + 16, Gui.SMALL, Gui.MUTED);
        } else {
            Gui.text(g2, "Strength: power (health x damage) vs the zone's weakest species. Names: ", px + 16, dy + 8, Gui.SMALL, Gui.MUTED);
            int lx = px + 16 + g2.getFontMetrics(Gui.SMALL).stringWidth("Strength: power (health x damage) vs the zone's weakest species. Names: ");
            for (AnimalType.Kind k : new AnimalType.Kind[]{AnimalType.Kind.ELITE, AnimalType.Kind.MINIBOSS, AnimalType.Kind.BOSS}) {
                String label = k == AnimalType.Kind.ELITE ? "elite" : k == AnimalType.Kind.MINIBOSS ? "mini boss" : "boss";
                Color c = k == AnimalType.Kind.ELITE ? HeroPanel.kindColor(AnimalType.elites().getFirst())
                        : k == AnimalType.Kind.MINIBOSS ? HeroPanel.kindColor(AnimalType.miniBossesOf(0).getFirst()) : HeroPanel.kindColor(AnimalType.bossOfZone(0));
                Gui.text(g2, label, lx, dy + 8, Gui.SMALL_BOLD, c);
                lx += g2.getFontMetrics(Gui.SMALL_BOLD).stringWidth(label + "  ");
            }
        }
        footer(gc, g2, py + ph);
    }

    /**
     * Power (health x damage per second) of the wild species compared with the zone's weakest one: doubles per rung for
     * regular species and elites (every role has the same power on a rung); bosses from their actual stats.
     */
    private static double strength(AnimalType t, double base) {
        if (!t.boss) {
            return Math.pow(2, t.rung - base);
        }
        double m = Progression.rungMul(base);
        double ref = AnimalType.BASE_HP * m * AnimalType.BASE_DMG * m / 0.9;     // a skirmisher on the base rung
        return t.hp * t.dmg / t.atk / ref;
    }

    private static Color strengthColor(double rel, int zoneSize) {
        double r = Math.max(0, Math.min(1, rel / Math.max(1, zoneSize - 1)));
        return new Color((int) (140 + 115 * r), (int) (220 - 120 * r), (int) (140 - 70 * r));
    }

    private static void footer(GameCanvas gc, Graphics2D g2, int bottom) {
        Gui.textCentered(g2, "[" + Keybinds.first(Keybinds.Action.BESTIARY) + "] or [Esc] to close",
                gc.screenWidth / 2, bottom - 10, Gui.SMALL, Gui.MUTED);
    }
}
