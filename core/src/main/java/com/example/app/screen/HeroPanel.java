package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.ShamanClass;
import com.example.app.game.Shown;
import com.example.app.game.Stats;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.world.WorldBuilder;

import java.util.List;
import java.util.Locale;

/**
 * Overlay (key H) to deploy or recall hero animals (Adventure: at a camp hut only), one page per zone: its regular species,
 * then its elites, mini bosses and boss. The game keeps running while it is open and shows behind it, darkened only behind the
 * texts. Each hero's card also shows its health and attack (show.hero_stats).
 */
public final class HeroPanel {

    private static final Rgb LOCKED = Rgb.of(30, 32, 40, 120);
    private static final Rgb READY = Rgb.of(48, 56, 74, 150);
    private static final Rgb DEPLOYED = Rgb.of(70, 62, 30, 170);
    private static final Rgb ELITE = Rgb.of(255, 200, 60);
    private static final Rgb MINI_BOSS = Rgb.of(255, 150, 70);
    private static final Rgb BOSS = Rgb.of(255, 100, 90);
    private static final Rgb LEGEND = Rgb.of(255, 140, 220);
    /** Health of a hero on the field: as the HUD's hero bars (healthy, hurt, near death). */
    private static final Rgb HP_OK = Rgb.of(120, 215, 120), HP_HURT = Rgb.of(240, 175, 70), HP_LOW = Rgb.of(240, 90, 80);
    private static final Rgb ON_FIELD = Rgb.of(255, 225, 120);

    /** Cards a row, and in a zone with more species than four rows of them hold. */
    private static final int A_ROW = 4, A_LONG_ROW = 5, ROWS = 4, GAP = 8;

    /** The size of a card. */
    private record Size(int w, int h) {
    }

    /** Page shown: the zone the creatures come from. */
    private static int page;

    private HeroPanel() {
    }

    /** Colour of a species' kind label (elite gold, mini boss orange, boss red), null for regular species. */
    public static Rgb kindColor(AnimalType t) {
        return switch (t.kind) {
            case ELITE -> ELITE;
            case MINIBOSS -> MINI_BOSS;
            case BOSS -> BOSS;
            case LEGEND -> LEGEND;
            default -> null;
        };
    }

    public static void draw(App app, Gfx g, World w) {
        HeroRoster r = w.heroes;
        // Wider and taller (the HUD is hidden while it is open) for cards with the hero's health and attack
        int pw = 740, ph = 560, px = (app.screenWidth - pw) / 2, py = (app.screenHeight - ph) / 2;
        ZoneTabs tabs = new ZoneTabs(w);
        if (tabs.known[page] == 0) {
            page = tabs.first(page);
        }
        CardRules show = CardRules.of(w);
        // ("the screen is darker everywhere... not good"): the dark only behind the texts and cards (4 a row, 102 high with
        // their gap), and the footer
        List<AnimalType> cards = cards(w, show);
        int cols = cards.size() > A_ROW * ROWS ? A_LONG_ROW : A_ROW, rowGap = 6;
        Size size = new Size((pw - 28 - (cols - 1) * GAP) / cols, show.numbers ? 96 : 84);
        Ui.frame(g, px, py, pw, ph);
        Ui.strip(g, px, pw, py + 4, 116 + (cards.size() + cols - 1) / cols * (size.h + rowGap));
        Ui.strip(g, px, pw, py + ph - 30, 26);
        ShamanClass mine = w.bonus.build().shamanClass();
        Ui.textCentered(g, (mine == null ? "" : mine.displayName + "  -  ") + "Heroes  " + r.deployedCount() + "/" + HeroRoster.MAX_DEPLOYED + " deployed",
                app.screenWidth / 2, py + 36, TextStyle.H2, Ui.GOLD);
        if (Shown.is("show.hero_hint", w)) {
            hint(g, w, app.screenWidth / 2, py + 58, pw - 20);
        }
        page = tabs.draw(app, g, px, pw, py + 70, 68, page, z -> "Z" + (z + 1) + unlockedIn(r, z));
        int known = tabs.known[page];
        Ui.textCentered(g, known > 0 ? WorldBuilder.BIOME_NAMES[page] + "  -  " + known + " species found" + (show.numbers ? "    D defense  S strength  P penetration" : "")
                : "No species found yet: defeat a creature to learn about its kind", app.screenWidth / 2, py + 114,
                        TextStyle.BODY_BOLD, known > 0 ? Ui.TEXT : Ui.MUTED);

        // Cards taller while the heroes' health and attack show (show.hero_stats)
        int gx = px + (pw - (cols * size.w + (cols - 1) * GAP)) / 2, gy = py + 122, i = 0;
        for (AnimalType t : cards) {
            card(app, g, w, t, gx + (i % cols) * (size.w + GAP), gy + (i / cols) * (size.h + rowGap), size, show);
            i++;
        }
        Ui.keysHint(g, app.keyH, "[" + Keybinds.first(Action.HEROES) + "] or [Esc] to close", app.screenWidth / 2, py + ph - 14);
    }

    /** What the cards show, by the rules of ui.properties (Shown); locked: the species found that are no hero yet. */
    private record CardRules(boolean level, boolean kills, boolean numbers, boolean state, boolean kind, boolean locked, boolean ofClass) {
        static CardRules of(World w) {
            return new CardRules(Shown.is("show.hero_level", w), Shown.is("show.hero_kills", w), Shown.is("show.hero_stats", w),
                    Shown.is("show.hero_state", w), Shown.is("show.hero_kind", w), Shown.is("show.hero_locked", w),
                    w.mode.hasEconomy() && Shown.is("show.hero_class", w));
        }
    }

    /** The species of the page shown that have a card. */
    private static List<AnimalType> cards(World w, CardRules show) {
        return AnimalType.BY_ZONE.stream().filter(t -> t.zone == page && w.isDiscovered(t) && (show.locked || w.heroes.isUnlocked(t))).toList();
    }

    /** How heroes are earned; Adventure: they are deployed and recalled at a camp hut only (the panel still shows them elsewhere). */
    private static void hint(Gfx g, World w, int x, int y, int width) {
        String hint = w.mode.heroChangeHint();
        if (hint != null) {
            Ui.textCenteredFit(g, hint, x, y, width, TextStyle.SMALL_BOLD, w.mode.canChangeHeroes() ? Rgb.of(140, 220, 140)
                    : Rgb.of(255, 170, 110));
            return;
        }
        Ui.textCenteredFit(g, HeroRoster.UNLOCK_KILLS + " kills unlock a hero, " + HeroRoster.MAX_KILLS + " reach level "
                + HeroRoster.MAX_LEVEL + " (elites: " + HeroRoster.SPECIAL_UNLOCK_KILLS + " and " + HeroRoster.ELITE_MAX_KILLS
                + ", bosses: " + HeroRoster.SPECIAL_UNLOCK_KILLS + " and " + HeroRoster.BOSS_MAX_KILLS + "). To deploy: " + w.host.input.click() + ".",
                x, y, width, TextStyle.SMALL, Ui.MUTED);
    }

    /** " (n)" heroes unlocked in a zone, nothing when none. */
    private static String unlockedIn(HeroRoster r, int zone) {
        int n = 0;
        for (AnimalType t : AnimalType.BY_ZONE) {
            n += t.zone == zone && r.isUnlocked(t) ? 1 : 0;
        }
        return n > 0 ? " (" + n + ")" : "";
    }

    private static void card(App app, Gfx g, World w, AnimalType t, int cx, int cy, Size size, CardRules show) {
        HeroRoster r = w.heroes;
        boolean unlocked = r.isUnlocked(t), deployed = r.deployed[t.ordinal()], hover = unlocked && Ui.hover(app.keyH, cx, cy, size.w, size.h);
        Rgb kind = kindColor(t);
        int last = cy + size.h - 6;
        g.setColor(!unlocked ? LOCKED : (deployed ? DEPLOYED : READY));
        g.fillRoundRect(cx, cy, size.w, size.h, 10, 10);
        g.setColor(hover ? Ui.GOLD : (deployed ? Rgb.of(200, 170, 70) : kind != null ? kind.darker() : Rgb.of(90, 90, 100)));
        g.setStroke(2f);
        g.drawRoundRect(cx, cy, size.w, size.h, 10, 10);

        // The name over the whole card; its kind (elite, mini boss, boss, legend) at the right of the last line
        Ui.text(g, Ui.fit(g, t.displayName, TextStyle.SMALL_BOLD, size.w - 12), cx + 6, cy + 16, TextStyle.SMALL_BOLD, unlocked
                ? Ui.TEXT : Ui.MUTED);
        if (kind != null && show.kind) {
            Ui.textRight(g, t.kindLabel(), cx + size.w - 6, last, TextStyle.SMALL_BOLD, kind);
        }
        Sprite icon = g.art().animal(t, false, Art.V_NORMAL, 44, 0);
        Object old = g.getComposite();
        if (!unlocked) {
            g.setAlpha(0.3f);
        }
        g.drawImage(icon, cx + 4, cy + 22);
        g.setComposite(old);

        // Beside the portrait: level, kills (with F10 health and attack); on the last line, in reserve or on the field
        if (unlocked) {
            levelLines(g, r, t, cx + 54, cy, size.w - 60, show);
            healthLines(g, r, t, cx + 54, cy, size.w - 60, show);
        } else if (show.kills) {
            Ui.text(g, "Kills " + Text.whole(r.kills[t.ordinal()]) + "/" + HeroRoster.killsToUnlock(t), cx + 54, cy + 41, TextStyle.SMALL, Ui.MUTED);
        }
        // Locked, in reserve or on the field (fallen: the seconds before it comes back are on the health line)
        if (show.state) {
            Ui.text(g, !unlocked ? "Locked" : deployed ? "Deployed" : "Ready", unlocked ? cx + 6 : cx + 54, unlocked ? last : cy + 57,
                    TextStyle.SMALL, deployed && unlocked ? ON_FIELD : Ui.MUTED);
        }
        if (hover && app.mouseH.leftClickClicked && w.mode.canChangeHeroes()) {
            app.mouseH.consumeLeftClick();
            app.keyH.later(() -> {
                if (deployed) {
                    r.recall(t);
                } else {
                    r.deploy(t);
                }
            });
        }
    }

    private static void levelLines(Gfx g, HeroRoster r, AnimalType t, int x, int cy, int width, CardRules show) {
        int lv = r.level(t);
        if (show.level) {
            Ui.text(g, String.format(Locale.ROOT, "Lv %d  x%.1f", lv, HeroRoster.strength(lv)), x, cy + 34, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        if (!show.kills) {
            return;
        }
        String next = Text.whole(r.kills[t.ordinal()]) + "/" + HeroRoster.killsForLevel(t, Math.min(HeroRoster.MAX_LEVEL, lv + 1));
        boolean room = g.stringWidth(TextStyle.SMALL, "Kills " + next) <= width;      // thousands of kills: the numbers alone
        Ui.text(g, lv >= HeroRoster.MAX_LEVEL ? "Max level" : room ? "Kills " + next : next, x, cy + 48, TextStyle.SMALL, Ui.TEXT);
    }

    /**
     * A fallen hero: the seconds before it comes back; the others: the class they follow best. With show.hero_stats its health and other stats: on the field
     * as they are now (gear, buffs), in reserve as it would be deployed.
     */
    private static void healthLines(Gfx g, HeroRoster r, AnimalType t, int x, int cy, int width, CardRules show) {
        Unit u = r.unitOf(t);
        boolean deployed = r.deployed[t.ordinal()], onField = deployed && u != null && !u.dead;
        double respawn = r.respawnLeft(t);
        if (deployed && !onField && respawn > 0) {
            if (show.state) {
                Ui.text(g, "Back in " + (int) Math.ceil(respawn) + "s", x, cy + 62, TextStyle.SMALL, ON_FIELD);
            }
        } else if (show.numbers && onField) {
            double ratio = u.hpRatio();
            line(g, "HP ", Text.num(Math.max(0, u.hp)) + "/" + Text.num(u.maxHp), x, cy + 62, width,
                    ratio > 0.5 ? HP_OK : ratio > 0.25 ? HP_HURT : HP_LOW);
        } else if (show.numbers) {
            line(g, "HP ", Text.num(r.stats(t).health()), x, cy + 62, width, Ui.TEXT);
        } else if (show.ofClass && ShamanClass.of(t) != null) {
            Ui.text(g, ShamanClass.of(t).displayName, x, cy + 62, TextStyle.SMALL, ShamanClass.of(t).color);
        }
        if (show.numbers) {
            // Under the portrait, over the whole card
            Stats stats = onField ? Stats.of(u) : r.stats(t);
            String letters = g.stringWidth(TextStyle.SMALL, stats.letters()) <= width + 50 ? stats.letters() : stats.tight();
            Ui.text(g, Ui.fit(g, letters, TextStyle.SMALL, width + 50), x - 48, cy + 77, TextStyle.SMALL, Ui.TEXT);
        }
    }

    /** One line of a card: its label and value, the value alone when both do not fit, cut as a last resort (never on two lines). */
    private static void line(Gfx g, String label, String value, int x, int y, int width, Rgb color) {
        String s = g.stringWidth(TextStyle.SMALL, label + value) <= width ? label + value : Ui.fit(g, value, TextStyle.SMALL, width);
        Ui.text(g, s, x, y, TextStyle.SMALL, color);
    }
}
