package com.example.app.screen;

import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.Shown;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.world.WorldBuilder;


/**
 * Overlay (key H) to deploy or recall hero animals (Adventure: at a camp hut only), one page per zone: its regular species, then its elites, mini
 * bosses and boss. The game keeps running while it is open and shows behind it, darkened only behind the texts (5.2.9).
 * With F10 (show.hero_stats) each hero's card also shows its health and attack (5.4.11); in the true game neither, as no number
 * shows in play (UI-10).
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

    public static void draw(App gc, Gfx g, World w) {
        HeroRoster r = w.heroes;
        // 5.4.11: wider and taller (the HUD is hidden while it is open) for cards with the hero's health and attack
        int pw = 740, ph = 560, px = (gc.screenWidth - pw) / 2, py = (gc.screenHeight - ph) / 2;
        // Fog of war: only the species already defeated are listed, a zone tab opens with its first one
        int[] known = new int[10];
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone >= 0 && t.zone < known.length && w.isDiscovered(t)) {
                known[t.zone]++;
            }
        }
        if (known[page] == 0) {
            for (int z = 0; z < known.length; z++) {
                if (known[z] > 0) {
                    page = z;
                    break;
                }
            }
        }
        // 5.2.9, the user ("the screen is darker everywhere... not good"): the dark only behind the texts and cards (4 a row
        // since 5.4.11, 102 high with their gap), and the footer
        Ui.frame(g, px, py, pw, ph);
        Ui.strip(g, px, pw, py + 4, 116 + (known[page] + 3) / 4 * (Shown.is("show.hero_stats", w) ? 102 : 90));
        Ui.strip(g, px, pw, py + ph - 30, 26);
        Ui.textCentered(g, "Heroes  " + r.deployedCount() + "/" + HeroRoster.MAX_DEPLOYED + " deployed",
                gc.screenWidth / 2, py + 36, TextStyle.H2, Ui.GOLD);
        // Adventure: heroes are deployed and recalled at a camp hut only (the panel still shows them elsewhere)
        boolean canChange = w.mode.canChangeHeroes();
        String hint = w.mode.heroChangeHint();
        if (hint == null) {
            Ui.textCenteredFit(g, HeroRoster.UNLOCK_KILLS + " kills unlock a hero, " + String.format(java.util.Locale.ROOT, "%,d", HeroRoster.MAX_KILLS).replace(',', ' ') + " reach level " + HeroRoster.MAX_LEVEL
                    + " (x" + Math.round(HeroRoster.MAX_STRENGTH) + "), the first levels quicker (elites, bosses: " + HeroRoster.SPECIAL_UNLOCK_KILLS + ", " + String.format(java.util.Locale.ROOT, "%,d", HeroRoster.SPECIAL_MAX_KILLS).replace(',', ' ') + "). Click to deploy.",
                    gc.screenWidth / 2, py + 58, pw - 20, TextStyle.SMALL, Ui.MUTED);
        } else {
            Ui.textCenteredFit(g, hint, gc.screenWidth / 2, py + 58, pw - 20, TextStyle.SMALL_BOLD, canChange ? Rgb.of(140, 220, 140) : Rgb.of(255, 170, 110));
        }

        // Zone tabs
        int tabW = 62, tabGap = 4, tabX = px + (pw - (10 * tabW + 9 * tabGap)) / 2, tabY = py + 70;
        for (int z = 0; z < 10; z++) {
            int unlocked = 0;
            for (AnimalType t : AnimalType.BY_ZONE) {
                if (t.zone == z && r.isUnlocked(t)) {
                    unlocked++;
                }
            }
            String label = known[z] == 0 ? "?" : "Z" + (z + 1) + (unlocked > 0 ? " (" + unlocked + ")" : "");
            if (Ui.button(g, gc.keyH, tabX + z * (tabW + tabGap), tabY, tabW, 24, label, z != page && known[z] > 0)) {
                page = z;
            }
        }
        String pageTitle = known[page] > 0 ? WorldBuilder.BIOME_NAMES[page] + "  -  " + known[page] + " species found"
                : "No species found yet: defeat a creature to learn about its kind";
        Ui.textCentered(g, pageTitle, gc.screenWidth / 2, py + 114, TextStyle.BODY_BOLD, known[page] > 0 ? Ui.TEXT : Ui.MUTED);

        // Up to 16 species per zone (10 regular, 3 elites, 2 mini bosses, the boss): 4 columns of cards (5 narrower ones until
        // 5.4.11, when the hero's health and attack joined them with F10: the user, "we should see the current pv and attack of
        // heroes"), taller while they show (show.hero_stats)
        boolean numbers = Shown.is("show.hero_stats", w);
        int cols = 4, cw = 172, ch = numbers ? 96 : 84, gap = 8, rowGap = 6, last = ch - 6;
        int gx = px + (pw - (cols * cw + (cols - 1) * gap)) / 2, gy = py + 122;
        int i = 0;
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone != page || !w.isDiscovered(t)) {
                continue;
            }
            int cx = gx + (i % cols) * (cw + gap);
            int cy = gy + (i / cols) * (ch + rowGap);
            i++;
            boolean unlocked = r.isUnlocked(t);
            boolean deployed = r.deployed[t.ordinal()];
            boolean hover = unlocked && Ui.hover(gc.keyH, cx, cy, cw, ch);

            g.setColor(!unlocked ? LOCKED : (deployed ? DEPLOYED : READY));
            g.fillRoundRect(cx, cy, cw, ch, 10, 10);
            Rgb kind = kindColor(t);
            g.setColor(hover ? Ui.GOLD : (deployed ? Rgb.of(200, 170, 70) : kind != null ? kind.darker() : Rgb.of(90, 90, 100)));
            g.setStroke(2f);
            g.drawRoundRect(cx, cy, cw, ch, 10, 10);

            // The name over the whole card; its kind (elite, mini boss, boss, legend) at the right of the last line
            Ui.text(g, Ui.fit(g, t.displayName, TextStyle.SMALL_BOLD, cw - 12), cx + 6, cy + 16, TextStyle.SMALL_BOLD, unlocked ? Ui.TEXT : Ui.MUTED);
            if (kind != null) {
                Ui.textRight(g, t.kindLabel(), cx + cw - 6, cy + last, TextStyle.SMALL_BOLD, kind);
            }
            Sprite icon = g.art().animal(t, false, Art.V_NORMAL, 44, 0);
            Object old = g.getComposite();
            if (!unlocked) {
                g.setAlpha(0.3f);
            }
            g.drawImage(icon, cx + 4, cy + 22);
            g.setComposite(old);

            // Beside the portrait: level, kills (with F10 health and attack); on the last line, in reserve or on the field
            int tx = cx + 54, tw = cw - 60;
            int kills = r.kills[t.ordinal()];
            if (!unlocked) {
                Ui.text(g, "Kills " + kills + "/" + HeroRoster.killsToUnlock(t), tx, cy + 41, TextStyle.SMALL, Ui.MUTED);
                Ui.text(g, "Locked", tx, cy + 57, TextStyle.SMALL, Ui.MUTED);
            } else {
                int lv = r.level(t);
                Ui.text(g, String.format(java.util.Locale.ROOT, "Lv %d  x%.1f", lv, HeroRoster.strength(lv)), tx, cy + 34, TextStyle.SMALL_BOLD, Ui.GOLD);
                String next = kills + "/" + HeroRoster.killsForLevel(t, Math.min(HeroRoster.MAX_LEVEL, lv + 1));
                boolean room = g.stringWidth(TextStyle.SMALL, "Kills " + next) <= tw;      // thousands of kills: the numbers alone
                Ui.text(g, lv >= HeroRoster.MAX_LEVEL ? "Max level" : room ? "Kills " + next : next, tx, cy + 48, TextStyle.SMALL, Ui.TEXT);
                // A fallen hero: the seconds before it comes back. With F10 only (show.hero_stats) its health and attack: on the field
                // as they are now (staff, buffs), in reserve as it would be deployed. No number and no bar in the true game (the user:
                // "in true game never show stats, only bars", UI-10; then "The bars in heroe tab without F10 are useless")
                Unit u = r.unitOf(t);
                boolean onField = deployed && u != null && !u.dead;
                double respawn = r.respawnLeft(t);
                if (deployed && !onField && respawn > 0) {
                    Ui.text(g, "Back in " + (int) Math.ceil(respawn) + "s", tx, cy + 62, TextStyle.SMALL, ON_FIELD);
                } else if (numbers && onField) {
                    double ratio = u.hpRatio();
                    line(g, "HP ", Text.num(Math.max(0, u.hp)) + "/" + Text.num(u.maxHp), tx, cy + 62, tw,
                            ratio > 0.5 ? HP_OK : ratio > 0.25 ? HP_HURT : HP_LOW);
                } else if (numbers) {
                    line(g, "HP ", Text.num(r.heroHp(t)), tx, cy + 62, tw, Ui.TEXT);
                }
                if (numbers) {
                    line(g, "Atk ", Text.num(onField ? u.effectiveDamage() : r.heroDmg(t)), tx, cy + 76, tw, Ui.TEXT);
                }
                // In reserve or on the field (fallen: the seconds before it comes back are on the health line)
                Ui.text(g, deployed ? "Deployed" : "Ready", cx + 6, cy + last, TextStyle.SMALL, deployed ? ON_FIELD : Ui.MUTED);
            }

            if (hover && gc.mouseH.leftClickClicked && canChange) {
                gc.mouseH.consumeLeftClick();
                gc.keyH.later(() -> {
                    if (deployed) {
                        r.recall(t);
                    } else {
                        r.deploy(t);
                    }
                });
            }
        }
        Ui.textCentered(g, "[" + Keybinds.first(Action.HEROES) + "] or [Esc] to close", gc.screenWidth / 2, py + ph - 14, TextStyle.SMALL, Ui.MUTED);
    }

    /** One line of a card: its label and value, the value alone when both do not fit, cut as a last resort (never on two lines). */
    private static void line(Gfx g, String label, String value, int x, int y, int width, Rgb color) {
        String s = g.stringWidth(TextStyle.SMALL, label + value) <= width ? label + value : Ui.fit(g, value, TextStyle.SMALL, width);
        Ui.text(g, s, x, y, TextStyle.SMALL, color);
    }
}
