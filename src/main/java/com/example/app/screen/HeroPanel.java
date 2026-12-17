package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.GameCanvas;
import com.example.app.game.AnimalType;
import com.example.app.game.Assets;
import com.example.app.game.HeroRoster;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.ui.Gui;
import com.example.app.world.WorldBuilder;

import java.awt.*;

/**
 * Overlay (key H) to deploy or recall hero animals (Adventure: at a camp hut only), one page per zone: its regular species, then its elites, mini
 * bosses and boss. The game keeps running while it is open and shows behind it.
 */
public final class HeroPanel {

    private static final Color LOCKED = new Color(30, 32, 40, 120);
    private static final Color READY = new Color(48, 56, 74, 150);
    private static final Color DEPLOYED = new Color(70, 62, 30, 170);
    private static final Color ELITE = new Color(255, 200, 60);
    private static final Color MINI_BOSS = new Color(255, 150, 70);
    private static final Color BOSS = new Color(255, 100, 90);
    private static final Color LEGEND = new Color(255, 140, 220);

    /** Page shown: the zone the creatures come from. */
    private static int page;

    private HeroPanel() {
    }

    /** Colour of a species' kind label (elite gold, mini boss orange, boss red), null for regular species. */
    public static Color kindColor(AnimalType t) {
        return switch (t.kind) {
            case ELITE -> ELITE;
            case MINIBOSS -> MINI_BOSS;
            case BOSS -> BOSS;
            case LEGEND -> LEGEND;
            default -> null;
        };
    }

    public static void draw(GameCanvas gc, Graphics2D g2, World w) {
        HeroRoster r = w.heroes;
        int pw = 700, ph = 520, px = (gc.screenWidth - pw) / 2, py = 50;
        Gui.panel(g2, px, py, pw, ph, Gui.PANEL_SEE);
        Gui.textCentered(g2, "Heroes  " + r.deployedCount() + "/" + HeroRoster.MAX_DEPLOYED + " deployed",
                gc.screenWidth / 2, py + 38, Gui.H2, Gui.GOLD);
        // Adventure: heroes are deployed and recalled at a camp hut only (the panel still shows them elsewhere)
        boolean canChange = w.mode.canChangeHeroes();
        String hint = w.mode.heroChangeHint();
        if (hint == null) {
            Gui.textCentered(g2, HeroRoster.UNLOCK_KILLS + " kills unlock a hero, " + String.format(java.util.Locale.ROOT, "%,d", HeroRoster.MAX_KILLS).replace(',', ' ') + " reach level " + HeroRoster.MAX_LEVEL
                    + " (x" + Math.round(HeroRoster.MAX_STRENGTH) + "), the first levels quicker (elites, bosses: " + HeroRoster.SPECIAL_UNLOCK_KILLS + ", " + String.format(java.util.Locale.ROOT, "%,d", HeroRoster.SPECIAL_MAX_KILLS).replace(',', ' ') + "). Click to deploy.",
                    gc.screenWidth / 2, py + 60, Gui.SMALL, Gui.MUTED);
        } else {
            Gui.textCentered(g2, hint, gc.screenWidth / 2, py + 60, Gui.SMALL_BOLD, canChange ? new Color(140, 220, 140) : new Color(255, 170, 110));
        }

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
            if (Gui.button(gc, g2, tabX + z * (tabW + tabGap), tabY, tabW, 24, label, z != page && known[z] > 0)) {
                page = z;
            }
        }
        String pageTitle = known[page] > 0 ? WorldBuilder.BIOME_NAMES[page] + "  -  " + known[page] + " species found"
                : "No species found yet: defeat a creature to learn about its kind";
        Gui.textCentered(g2, pageTitle, gc.screenWidth / 2, py + 120, Gui.BODY_BOLD, known[page] > 0 ? Gui.TEXT : Gui.MUTED);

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
            boolean hover = unlocked && Gui.hover(gc, cx, cy, cw, ch);

            g2.setColor(!unlocked ? LOCKED : (deployed ? DEPLOYED : READY));
            g2.fillRoundRect(cx, cy, cw, ch, 10, 10);
            Color kind = kindColor(t);
            g2.setColor(hover ? Gui.GOLD : (deployed ? new Color(200, 170, 70) : kind != null ? kind.darker() : new Color(90, 90, 100)));
            g2.setStroke(new BasicStroke(2f));
            g2.drawRoundRect(cx, cy, cw, ch, 10, 10);

            Gui.text(g2, Gui.fit(g2, t.displayName, Gui.SMALL_BOLD, cw - 10), cx + 6, cy + 16, Gui.SMALL_BOLD, unlocked ? Gui.TEXT : Gui.MUTED);
            Image icon = Assets.animal(t, false, Assets.V_NORMAL, 44);
            Composite old = g2.getComposite();
            if (!unlocked) {
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f));
            }
            g2.drawImage(icon, cx + 4, cy + 24, null);
            g2.setComposite(old);

            int tx = cx + 50;
            if (kind != null) {
                Gui.text(g2, t.kindLabel(), tx, cy + 33, Gui.SMALL_BOLD, kind);
            }
            int kills = r.kills[t.ordinal()];
            if (!unlocked) {
                Gui.text(g2, "Kills " + kills + "/" + HeroRoster.killsToUnlock(t), tx, cy + 50, Gui.SMALL, Gui.MUTED);
                Gui.text(g2, "Locked", tx, cy + 66, Gui.SMALL, Gui.MUTED);
            } else {
                Gui.text(g2, String.format(java.util.Locale.ROOT, "Lv %d  x%.1f", r.level(t), HeroRoster.strength(r.level(t))), tx, cy + 47, Gui.SMALL_BOLD, Gui.GOLD);
                int lv = r.level(t);
                String next = kills + "/" + HeroRoster.killsForLevel(t, Math.min(HeroRoster.MAX_LEVEL, lv + 1));
                boolean room = g2.getFontMetrics(Gui.SMALL).stringWidth("Kills " + next) <= cw - 52;      // thousands of kills: the numbers alone
                Gui.text(g2, lv >= HeroRoster.MAX_LEVEL ? "Max level" : room ? "Kills " + next : next, tx, cy + 61, Gui.SMALL, Gui.TEXT);
                String status;
                if (!deployed) {
                    status = "Ready";
                } else if (r.respawnLeft(t) > 0) {
                    status = "Back in " + (int) Math.ceil(r.respawnLeft(t)) + "s";
                } else {
                    status = "Deployed";
                }
                Gui.text(g2, status, tx, cy + 75, Gui.SMALL, deployed ? new Color(255, 225, 120) : Gui.MUTED);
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
        Gui.textCentered(g2, "[" + Keybinds.first(Action.HEROES) + "] or [Esc] to close", gc.screenWidth / 2, py + ph - 14, Gui.SMALL, Gui.MUTED);
    }
}
