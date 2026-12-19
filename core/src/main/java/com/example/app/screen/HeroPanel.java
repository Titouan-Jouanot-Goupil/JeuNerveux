package com.example.app.screen;

import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.world.WorldBuilder;


/**
 * Overlay (key H) to deploy or recall hero animals (Adventure: at a camp hut only), one page per zone: its regular species, then its elites, mini
 * bosses and boss. The game keeps running while it is open and shows behind it, darkened only behind the texts (5.2.9).
 */
public final class HeroPanel {

    private static final Rgb LOCKED = Rgb.of(30, 32, 40, 120);
    private static final Rgb READY = Rgb.of(48, 56, 74, 150);
    private static final Rgb DEPLOYED = Rgb.of(70, 62, 30, 170);
    private static final Rgb ELITE = Rgb.of(255, 200, 60);
    private static final Rgb MINI_BOSS = Rgb.of(255, 150, 70);
    private static final Rgb BOSS = Rgb.of(255, 100, 90);
    private static final Rgb LEGEND = Rgb.of(255, 140, 220);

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
        int pw = 700, ph = 520, px = (gc.screenWidth - pw) / 2, py = 50;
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
        // 5.2.9, the user ("the screen is darker everywhere... not good"): the dark only behind the texts and cards (5 a row,
        // 88 high with their gap), and the footer
        Ui.frame(g, px, py, pw, ph);
        Ui.strip(g, px, pw, py + 4, 128 + (known[page] + 4) / 5 * 88);
        Ui.strip(g, px, pw, py + ph - 30, 26);
        Ui.textCentered(g, "Heroes  " + r.deployedCount() + "/" + HeroRoster.MAX_DEPLOYED + " deployed",
                gc.screenWidth / 2, py + 38, TextStyle.H2, Ui.GOLD);
        // Adventure: heroes are deployed and recalled at a camp hut only (the panel still shows them elsewhere)
        boolean canChange = w.mode.canChangeHeroes();
        String hint = w.mode.heroChangeHint();
        if (hint == null) {
            Ui.textCenteredFit(g, HeroRoster.UNLOCK_KILLS + " kills unlock a hero, " + String.format(java.util.Locale.ROOT, "%,d", HeroRoster.MAX_KILLS).replace(',', ' ') + " reach level " + HeroRoster.MAX_LEVEL
                    + " (x" + Math.round(HeroRoster.MAX_STRENGTH) + "), the first levels quicker (elites, bosses: " + HeroRoster.SPECIAL_UNLOCK_KILLS + ", " + String.format(java.util.Locale.ROOT, "%,d", HeroRoster.SPECIAL_MAX_KILLS).replace(',', ' ') + "). Click to deploy.",
                    gc.screenWidth / 2, py + 60, pw - 20, TextStyle.SMALL, Ui.MUTED);
        } else {
            Ui.textCenteredFit(g, hint, gc.screenWidth / 2, py + 60, pw - 20, TextStyle.SMALL_BOLD, canChange ? Rgb.of(140, 220, 140) : Rgb.of(255, 170, 110));
        }

        // Zone tabs
        int tabW = 62, tabGap = 4, tabX = px + (pw - (10 * tabW + 9 * tabGap)) / 2, tabY = py + 72;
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
        Ui.textCentered(g, pageTitle, gc.screenWidth / 2, py + 120, TextStyle.BODY_BOLD, known[page] > 0 ? Ui.TEXT : Ui.MUTED);

        // Up to 16 species per zone (10 regular, 3 elites, 2 mini bosses, the boss): 5 columns of small cards
        int cols = 5, cw = 128, ch = 80, gap = 8;
        int gx = px + (pw - (cols * cw + (cols - 1) * gap)) / 2, gy = py + 132;
        int i = 0;
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone != page || !w.isDiscovered(t)) {
                continue;
            }
            int cx = gx + (i % cols) * (cw + gap);
            int cy = gy + (i / cols) * (ch + gap);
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

            Ui.text(g, Ui.fit(g, t.displayName, TextStyle.SMALL_BOLD, cw - 10), cx + 6, cy + 16, TextStyle.SMALL_BOLD, unlocked ? Ui.TEXT : Ui.MUTED);
            Sprite icon = g.art().animal(t, false, Art.V_NORMAL, 44, 0);
            Object old = g.getComposite();
            if (!unlocked) {
                g.setAlpha(0.3f);
            }
            g.drawImage(icon, cx + 4, cy + 24);
            g.setComposite(old);

            int tx = cx + 50;
            if (kind != null) {
                Ui.text(g, t.kindLabel(), tx, cy + 33, TextStyle.SMALL_BOLD, kind);
            }
            int kills = r.kills[t.ordinal()];
            if (!unlocked) {
                Ui.text(g, "Kills " + kills + "/" + HeroRoster.killsToUnlock(t), tx, cy + 50, TextStyle.SMALL, Ui.MUTED);
                Ui.text(g, "Locked", tx, cy + 66, TextStyle.SMALL, Ui.MUTED);
            } else {
                Ui.text(g, String.format(java.util.Locale.ROOT, "Lv %d  x%.1f", r.level(t), HeroRoster.strength(r.level(t))), tx, cy + 47, TextStyle.SMALL_BOLD, Ui.GOLD);
                int lv = r.level(t);
                String next = kills + "/" + HeroRoster.killsForLevel(t, Math.min(HeroRoster.MAX_LEVEL, lv + 1));
                boolean room = g.stringWidth(TextStyle.SMALL, "Kills " + next) <= cw - 52;      // thousands of kills: the numbers alone
                Ui.text(g, lv >= HeroRoster.MAX_LEVEL ? "Max level" : room ? "Kills " + next : next, tx, cy + 61, TextStyle.SMALL, Ui.TEXT);
                String status;
                if (!deployed) {
                    status = "Ready";
                } else if (r.respawnLeft(t) > 0) {
                    status = "Back in " + (int) Math.ceil(r.respawnLeft(t)) + "s";
                } else {
                    status = "Deployed";
                }
                Ui.text(g, status, tx, cy + 75, TextStyle.SMALL, deployed ? Rgb.of(255, 225, 120) : Ui.MUTED);
            }

            if (hover && gc.mouseH.leftClickClicked && canChange) {
                gc.mouseH.consumeLeftClick();
                if (deployed) {
                    r.recall(t);
                } else {
                    r.deploy(t);
                }
            }
        }
        Ui.textCentered(g, "[" + Keybinds.first(Action.HEROES) + "] or [Esc] to close", gc.screenWidth / 2, py + ph - 14, TextStyle.SMALL, Ui.MUTED);
    }
}
