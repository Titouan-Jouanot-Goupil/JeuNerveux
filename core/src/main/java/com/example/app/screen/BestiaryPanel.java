package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.Points;
import com.example.app.game.Progression;
import com.example.app.game.ShamanClass;
import com.example.app.game.Shown;
import com.example.app.game.Stats;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.world.WorldBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Overlay (key B): the species defeated at least once, one page per zone (regular species, then elites, mini bosses and the
 * boss). Each line has its level (the shaman's level it matches, coloured against his) and how many were killed and tamed; its
 * stats once in your army. With the debug mode's F10 everything it had before: the
 * wild stats (the creature you fight), the pack size, and the three states (wild, army, hero) of the hovered line. Power
 * (debug mode only) is set against compared with the weakest species of the zone. When each column shows is a rule of
 * ui.properties (Shown). The game keeps running while it is open.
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

    /** The columns: a creature's picture, name, level, power, its stats in your army, killed, tamed, the class it follows best. */
    private static final int ICON = 0, NAME = 1, LEVEL = 2, POWER = 3, HEALTH = 4, STRENGTH = 5, KILLED = 6, TAMED = 7, CLASS = 8, DEFENSE = 9, PENETRATION = 10;
    private static final String[] HEADS = {"", "Species", "Lv", "Power", "Health", "Strength", "Killed", "Tamed", "Class", "Defense", "Penetr."};
    /** The same with F10, where the wild creature's stats stand beside them. */
    private static final String[] SHORT_HEADS = {"", "Species", "Lv", "Power", "Health", "Str.", "Killed", "Tamed", "Class", "Def.", "Pen."};

    private final App app;
    private final Gfx g;
    private final World w;
    private final ZoneTabs tabs;
    /** Its rules (Shown): full shows the wild stats and the pack size, and brings the army stats; details, the hovered species'. */
    private final boolean full, army, powerShown, levelShown, killedShown, tamedShown, detailsShown, classShown;
    private final int px, py, pw, ph;
    private final List<AnimalType> list = new ArrayList<>();
    private int rowH;
    private int[] col;
    private int wildHp, wildStrength, packX, wildX, wildW, armyX, armyW;

    private BestiaryPanel(App app, Gfx g, World w) {
        this.app = app;
        this.g = g;
        this.w = w;
        tabs = new ZoneTabs(w);
        // No backdrop and a see-through panel, so the game behind stays visible The wild stats with F10; the army stats (health
        // and damage once tamed) with F10 too; their rules in ui.properties (Shown), the wild columns bring the
        // army ones
        full = Shown.is("show.bestiary_wild", w);
        army = full || Shown.is("show.bestiary_army", w);
        // Strength (power vs the zone's weakest species) is for debugging only: shown while the debug panel (F12) or the
        // overlays (F10) are on (the debug mode is always available with gradlew run, so it showed all the time). Without it Lv
        // takes its place and the names get the room
        powerShown = Shown.is("show.bestiary_strength", w);
        levelShown = Shown.is("show.bestiary_level", w);
        killedShown = Shown.is("show.bestiary_killed", w);
        tamedShown = Shown.is("show.bestiary_tamed", w);
        detailsShown = Shown.is("show.bestiary_details", w);
        // The debug columns need its room
        classShown = !full && !powerShown && w.mode.hasEconomy() && Shown.is("show.bestiary_class", w);
        pw = army ? 748 : 620;
        ph = tall() ? 556 : 540;
        px = (app.screenWidth - pw) / 2;
        py = (app.screenHeight - ph) / 2;
    }

    /** Two more lines at the bottom: what the states mean, or the hovered species. */
    private boolean tall() {
        return full || detailsShown;
    }

    public static void draw(App app, Gfx g, World w) {
        new BestiaryPanel(app, g, w).draw();
    }

    private void draw() {
        if (page < 0 || tabs.known[page] == 0) {
            int here = w.mode.creatureTier();
            page = here >= 0 && here < tabs.known.length && tabs.known[here] > 0 ? here : tabs.first(0);
        }
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone == page && w.isDiscovered(t)) {
                list.add(t);
            }
        }
        rowH = Math.min(30, (ph - (tall() ? 206 : 188)) / Math.max(1, list.size()));
        frame();
        page = tabs.draw(app, g, px, pw, py + 46, full ? 66 : 54, page, z -> "Z" + (z + 1));
        if (tabs.known[page] == 0) {
            Ui.textCentered(g, "No species found yet: defeat a creature to learn about its kind.",
                    app.screenWidth / 2, py + 120, TextStyle.BODY, Ui.MUTED);
            footer();
            return;
        }
        Ui.textCentered(g, WorldBuilder.BIOME_NAMES[page] + "  -  " + tabs.known[page] + " / " + tabs.total[page]
                + " species found   (your level: " + w.level + ")",
                app.screenWidth / 2, py + 88, TextStyle.BODY_BOLD, Ui.TEXT);
        columns();
        heads(py + 136);
        AnimalType hovered = null;
        int y = py + 144;
        for (AnimalType t : list) {
            if (row(t, y)) {
                hovered = t;
            }
            y += rowH;
        }
        if (hovered != null) {
            details(g, w, hovered, px + 16, py + ph - 62);
        } else {
            legend();
        }
        footer();
    }

    private void frame() {
        // ("the screen is darker everywhere... not good"): the dark only behind the title, tabs, headers and rows (they end 2
        // below the last one), and the footer lines (with F10 three of them)
        Ui.frame(g, px, py, pw, ph);
        int top = tabs.known[page] == 0 ? 126 : 142 + list.size() * rowH;
        Ui.strip(g, px, pw, py + 4, top);
        int foot = Math.max(py + ph - (tall() ? 76 : 40), py + 6 + top);
        Ui.strip(g, px, pw, foot, py + ph - 4 - foot);
        Ui.textCentered(g, "Bestiary", app.screenWidth / 2, py + 34, TextStyle.H2, Ui.GOLD);
    }

    /**
     * Where the columns stand: the species, its level, its stats once in your army (at a hut), how many were killed and tamed;
     * with F10 the wild creature's stats before them, and its pack size.
     */
    private void columns() {
        int x0 = px + 14;
        col = full ? new int[]{x0, x0 + 34, x0 + 160, x0 + 186, x0 + 352, x0 + 408, x0 + 550, x0 + 606, 0, x0 + 462, x0 + 500}
                : army ? new int[]{x0, x0 + 34, x0 + 196, x0 + (classShown ? 286 : 240), x0 + 336, x0 + 456, x0 + 600, x0 + 664, x0 + 216, x0 + 392, x0 + 526}
                : new int[]{x0, x0 + 34, x0 + 284, x0 + 330, 0, 0, x0 + 420, x0 + 510, x0 + 250, 0, 0};
        if (!powerShown) {
            col[LEVEL] = col[POWER];
        }
        if (!killedShown) {
            col[TAMED] = col[KILLED];
        }
        wildHp = x0 + 240;
        wildStrength = x0 + 296;
        packX = x0 + 660;
        wildX = wildHp - 8;
        wildW = col[HEALTH] - 14 - wildX;
        armyX = col[HEALTH] - 8;
        armyW = (full ? col[DEFENSE] : col[KILLED]) - 14 - armyX;
    }

    private void heads(int y) {
        if (full) {
            groupHeader(g, wildX, y - 40, wildW, "WILD", "you fight it", WILD_HEAD, WILD_TEXT);
            Ui.text(g, "Health", wildHp, y, TextStyle.SMALL_BOLD, WILD_TEXT);
            Ui.text(g, "Str.", wildStrength, y, TextStyle.SMALL_BOLD, WILD_TEXT);
            Ui.text(g, "Pack", packX, y, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        if (army) {
            groupHeader(g, armyX, y - 40, armyW, "IN YOUR ARMY", "once tamed", ARMY_HEAD, ARMY_TEXT);
        }
        for (int i = NAME; i < HEADS.length; i++) {
            if (shows(i)) {
                Ui.text(g, (full ? SHORT_HEADS : HEADS)[i], col[i], y, TextStyle.SMALL_BOLD, statColor(i));
            }
        }
    }

    /** Of a heading and what stands under it: the army's stats in green, but the two that are the wild ones' too. */
    private Rgb statColor(int column) {
        return switch (column) {
            case HEALTH, STRENGTH -> ARMY_TEXT;
            case DEFENSE, PENETRATION -> full ? Ui.TEXT : ARMY_TEXT;
            default -> Ui.GOLD;
        };
    }

    private boolean shows(int column) {
        return switch (column) {
            case LEVEL -> levelShown;
            case POWER -> powerShown;
            case HEALTH, DEFENSE, STRENGTH, PENETRATION -> army;
            case KILLED -> killedShown;
            case TAMED -> tamedShown;
            case CLASS -> classShown;
            default -> true;
        };
    }

    /** One species; true when the pointer is on it and its details may show. */
    private boolean row(AnimalType t, int y) {
        boolean hover = detailsShown && Ui.hover(app.keyH, px + 8, y, pw - 16, rowH - 2);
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
        g.drawImage(g.art().animal(t, false, Art.V_NORMAL, rowH - 4, 0), col[ICON], y);
        int ty = y + rowH / 2 + 4;
        Rgb kind = HeroPanel.kindColor(t);
        Ui.text(g, Ui.fit(g, t.displayName, TextStyle.SMALL_BOLD, col[classShown ? CLASS : LEVEL] - col[NAME] - 6), col[NAME], ty,
                TextStyle.SMALL_BOLD, kind != null ? kind : Ui.TEXT);
        ShamanClass of = ShamanClass.of(t);
        if (classShown && of != null) {
            Ui.text(g, of.displayName, col[CLASS], ty, TextStyle.SMALL, of.color);
        }
        if (levelShown) {
            int lv = w.levelOf(t);
            Ui.text(g, String.valueOf(lv), col[LEVEL], ty, TextStyle.SMALL_BOLD, levelColor(lv, w.level));
        }
        if (powerShown) {
            double power = power(t, Progression.baseRung(page));
            Ui.text(g, "x" + (power < 10 ? String.format(Locale.ROOT, "%.1f", power) : Text.num(power)), col[POWER],
                    ty, TextStyle.SMALL_BOLD, powerColor(Math.log(power) / Math.log(2), page));
        }
        if (full) {
            Stats wild = t.wildStats();
            Ui.text(g, Text.num(wild.health()), wildHp, ty, TextStyle.SMALL_BOLD, WILD_TEXT);
            Ui.text(g, Stats.told(wild.strength()), wildStrength, ty, TextStyle.SMALL_BOLD, WILD_TEXT);
            Ui.text(g, t.packMin == t.packMax ? String.valueOf(t.packMin)
                    : t.packMin + "-" + t.packMax, packX, ty, TextStyle.SMALL, Ui.TEXT);
        }
        if (army) {
            Stats tamed = t.tamedStats();
            stat(HEALTH, Text.num(tamed.health()), ty);
            stat(DEFENSE, Points.told(tamed.defense()), ty);
            stat(STRENGTH, Stats.told(tamed.strength()), ty);
            stat(PENETRATION, Points.told(tamed.penetration()), ty);
        }
        if (killedShown) {
            Ui.text(g, String.valueOf(Text.whole(w.heroes.kills[t.ordinal()])), col[KILLED], ty, TextStyle.SMALL, w.heroes.isUnlocked(t)
                    ? Ui.GOLD : Ui.TEXT);
        }
        if (tamedShown) {
            Ui.text(g, String.valueOf(w.tamed[t.ordinal()]), col[TAMED], ty, TextStyle.SMALL, Ui.TEXT);
        }
        return hover;
    }

    private void stat(int column, String value, int ty) {
        Ui.text(g, value, col[column], ty, TextStyle.SMALL_BOLD, statColor(column));
    }

    /** What the states (with F10) and the colours of the names mean. */
    private void legend() {
        int x = px + 16, bottom = py + ph;
        if (full) {
            Ui.text(g, Ui.fit(g, "Wild: the creature you meet and fight.  In your army: the same species once you have tamed it.", TextStyle.SMALL, pw - 32), x, bottom - 62, TextStyle.SMALL, Ui.TEXT);
            Ui.text(g, Ui.fit(g, "Bosses: wild = the gate guard, army = the far weaker copy you get each time you beat it.  Lv: vs yours.", TextStyle.SMALL, pw - 32), x, bottom - 44, TextStyle.SMALL, Ui.MUTED);
        }
        String s = powerShown ? "Power: against the zone's weakest species.  Names: " : "Names: ";
        Ui.text(g, s, x, bottom - 26, TextStyle.SMALL, Ui.MUTED);
        x += g.stringWidth(TextStyle.SMALL, s);
        x = name(x, bottom - 26, "elite", AnimalType.elites().get(0));
        x = name(x, bottom - 26, "mini boss", AnimalType.miniBossesOf(0).get(0));
        name(x, bottom - 26, "boss", AnimalType.bossOfZone(0));
    }

    /** A kind's name in its colour (the one of `t`); returns where the next one starts. */
    private int name(int x, int y, String label, AnimalType t) {
        Ui.text(g, label, x, y, TextStyle.SMALL_BOLD, HeroPanel.kindColor(t));
        return x + g.stringWidth(TextStyle.SMALL_BOLD, label + "  ");
    }

    /** Details of the hovered species (F10): its behavior, its three states (wild, in your army, hero), where it lives. */
    private static void details(Gfx g, World w, AnimalType t, int x, int dy) {
        StringBuilder zones = new StringBuilder();
        for (int z : t.zones) {
            zones.append(zones.length() == 0 ? "" : ", ").append(z + 1);
        }
        Ui.text(g, t.displayName + (t.isRegular() ? "" : " (" + t.kindLabel().toLowerCase(Locale.ROOT) + ")") + ": "
                + (t.boss ? "" : t.role + ", ") + t.behavior + (t.has("venom") ? " (venom)" : "")
                + "   attack every " + String.format(Locale.ROOT, "%.1f s", t.atk) + ", reach "
                        + String.format(Locale.ROOT, "%.1f", t.reach)
                + " tiles, speed " + String.format(Locale.ROOT, "%.1f", t.speed), x, dy, TextStyle.SMALL, Ui.TEXT);
        int lx = state(g, x, dy + 18, "Wild", t.wildStats(), WILD_TEXT);
        state(g, lx, dy + 18, t.boss ? "Army (a lone wolf)" : "Army", t.tamedStats(), ARMY_TEXT);
        lx = state(g, x, dy + 36, w.heroes.isUnlocked(t) ? "Hero level " + w.heroes.level(t)
                : "Hero (after " + HeroRoster.killsToUnlock(t) + " kills)", w.heroes.stats(t), Ui.GOLD);
        String where = t.isLegend() ? "Flies between the islets of the sea, rises from its ashes once per fight and again after its death, always tamed when defeated"
                : t.boss ? (t.isZoneBoss() ? "Guards zone " + zones + "'s gate, always tamed when defeated"
                        : "Guards a side gate of zone " + zones + ", always tamed when defeated")
                : t.isElite() ? "At its spot day and night, roams zone " + zones + " at night, always tamed when defeated"
                : "Lives in zone " + zones;
        Ui.text(g, where + "   Level " + w.levelOf(t) + "   XP " + Text.num(t.xp)
                + (w.levelOf(t) < w.level
                ? " (x" + String.format(Locale.ROOT, "%.2f", World.xpLevelMul(w.levelOf(t), w.level)) + ": below your level)"
                : ""), lx, dy + 36, TextStyle.SMALL, Ui.MUTED);
    }

    /** "Label: 1159 hp  D 597  S 128  P 597" in the state's color; returns where the next one starts. */
    private static int state(Gfx g, int x, int y, String label, Stats stats, Rgb c) {
        String s = label + ": " + Text.num(stats.health()) + " hp  " + stats.letters();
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
        return lv < shaman ? Rgb.of(140, 220, 140) : lv == shaman ? Ui.TEXT : lv == shaman + 1 ? Rgb.of(255, 170, 80)
                : Rgb.of(255, 100, 90);
    }

    /**
     * Power (sqrt(toughness) x force per second) of the wild species compared with the zone's weakest one: doubles per rung for
     * regular species (every role has the same power on a rung); elites, mini bosses and bosses from their actual stats.
     */
    private static double power(AnimalType t, double base) {
        if (t.isRegular()) {
            return Math.pow(2, t.rung - base);
        }
        double m = Progression.rungMul(base);
        double ref = Progression.power(AnimalType.BASE_HP * m, AnimalType.BASE_DMG * m / 0.9);     // a skirmisher on the base rung
        return t.power() / ref;
    }

    /** Colour of a strength: green for the zone's weakest species, red from its strongest one up (by rungs). */
    private static Rgb powerColor(double rel, int zone) {
        double r = Math.max(0, Math.min(1, rel / Math.max(1e-6, Progression.topRung(zone) - Progression.baseRung(zone))));
        return Rgb.of((int) (140 + 115 * r), (int) (220 - 120 * r), (int) (140 - 70 * r));
    }

    private void footer() {
        Ui.keysHint(g, app.keyH, "[" + Keybinds.first(Action.BESTIARY) + "] or [Esc] to close", app.screenWidth / 2, py + ph - 10);
    }
}
