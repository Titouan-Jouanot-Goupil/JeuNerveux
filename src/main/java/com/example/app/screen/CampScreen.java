package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.AdventureMode;
import com.example.app.game.Progression;
import com.example.app.world.WorldBuilder;
import com.example.app.world.WorldInfo;
import com.example.app.world.WorldStore;
import com.example.app.game.SaveData;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.ui.Gui;

import java.awt.*;

/** The camp of an adventure save: spend Spirit Essence on permanent upgrades, pick the waystone, start a run. */
public class CampScreen implements Screen {

    private static final Color BACKGROUND_TOP = new Color(24, 30, 46);
    private static final Color BACKGROUND_BOTTOM = new Color(46, 34, 30);
    private static final Color ROW = new Color(36, 42, 58, 220);
    private static final Color PIP_ON = new Color(255, 205, 80);
    private static final Color PIP_OFF = new Color(70, 70, 82);

    private final GameCanvas gc;
    private double time;
    private String flash;
    private double flashTimer;
    private WorldInfo world;
    private boolean worldChecked;

    public CampScreen(GameCanvas gc) {
        this.gc = gc;
    }

    @Override
    public void update(double dt) {
        time += dt;
        flashTimer -= dt;
    }

    @Override
    public void draw(Graphics2D g2) {
        SaveData save = SaveData.get();
        int w = gc.screenWidth, h = gc.screenHeight;
        g2.setPaint(new GradientPaint(0, 0, BACKGROUND_TOP, 0, h, BACKGROUND_BOTTOM));
        g2.fillRect(0, 0, w, h);
        drawFire(g2, w - 70, 70);

        Gui.text(g2, "Shaman Camp", 24, 50, Gui.H1, Gui.GOLD);
        Gui.text(g2, save.name, 230, 48, Gui.BODY_BOLD, Gui.MUTED);
        Gui.text(g2, "Spirit Essence is kept even when you fall. Spend it on the shaman, a bigger army and abilities.", 24, 74, Gui.SMALL, Gui.MUTED);
        Gui.text(g2, "Essence  " + save.essence, 24, 100, Gui.H2, Gui.ESSENCE);
        Gui.text(g2, "Gold  " + (int) save.gold, 250, 100, Gui.H2, Gui.GOLD);
        Gui.text(g2, "(spent at the merchant birds)", 250 + g2.getFontMetrics(Gui.H2).stringWidth("Gold  " + (int) save.gold) + 8, 99, Gui.SMALL, Gui.MUTED);

        Upgrade bought = drawUpgradeRows(gc, g2, 20, 108, w - 40, null);
        if (bought != null) {
            flash = bought.displayName + " rank " + save.rank(bought) + "!";
            flashTimer = 1.5;
        }
        if (flashTimer > 0 && flash != null) {
            Gui.textRight(g2, flash, w - 110, 100, Gui.BODY_BOLD, Gui.GOLD);
        }

        drawWaystone(g2, save, w / 2, h - 88);

        int bw = 220, bh = 42, by = h - 54;
        if (Gui.button(gc, g2, w / 2 - bw - 10, by, bw, bh, "Back", true)) {
            gc.setScreen(new SaveSlotsScreen(gc));
        }
        if (Gui.button(gc, g2, w / 2 + 10, by, bw, bh, "Start Adventure", true)) {
            gc.startAdventure();
        }
    }

    /**
     * The upgrade rows (name, description, rank pips, price button) from y, 31 pixels each; returns the upgrade bought
     * this frame, or null. {@code run}: a run in progress at a camp hut (4.20.13, the user, #12 "upgrade camp essence
     * without dying"): its essence is spent first, then the camp's, and the rank applies at once (Companions from the
     * next run); null in the camp between runs.
     */
    static Upgrade drawUpgradeRows(GameCanvas gc, Graphics2D g2, int x, int y, int rw, World run) {
        SaveData save = SaveData.get();
        int rowH = 31, essence = run != null ? run.essenceAtHut(save) : save.essence;
        Upgrade bought = null;
        for (Upgrade u : Upgrade.values()) {
            int rank = save.rank(u);
            boolean maxed = rank >= u.maxRank;
            g2.setColor(run != null ? Gui.ROW_SEE : ROW);
            g2.fillRoundRect(x, y, rw, rowH - 4, 8, 8);
            Gui.text(g2, u.displayName, x + 10, y + 20, Gui.BODY_BOLD, Gui.TEXT);
            Gui.text(g2, u.description, x + 116, y + 20, Gui.SMALL, Gui.MUTED);

            // Rank pips (narrower for upgrades with many ranks)
            int pipX = x + 420, step = Math.min(15, 170 / Math.max(1, u.maxRank)), pip = Math.max(3, step - 3);
            for (int i = 0; i < u.maxRank; i++) {
                g2.setColor(i < rank ? PIP_ON : PIP_OFF);
                g2.fillRoundRect(pipX + i * step, y + 8, pip, 11, 3, 3);
            }

            int bw = 124, bx = x + rw - bw - 5;
            String label = maxed ? "Max" : (u.cost(rank) + " essence");
            if (Gui.button(gc, g2, bx, y + 3, bw, rowH - 10, label, !maxed && essence >= u.cost(rank))) {
                if (run != null) {
                    run.spendRunEssence(save, u.cost(rank));
                }
                if (save.buy(u)) {
                    bought = u;
                    if (run != null) {
                        run.applyBoughtRank(save.upgrades, u, rank);
                        run.mode.saveRun();
                    }
                }
            }
            y += rowH;
        }
        return bought;
    }

    /** Waystone picker: the adventure can start at the entrance of any unlocked zone. */
    private void drawWaystone(Graphics2D g2, SaveData save, int cx, int y) {
        String[] names = WorldBuilder.BIOME_NAMES;
        int zones = names.length;
        if (!worldChecked) {
            worldChecked = true;
            try {
                world = WorldStore.cachedWorld();
            } catch (Exception ignored) {
                // world not built yet: default names
            }
        }
        if (world != null) {
            names = world.names;
            zones = world.zones;
        }
        int furthest = save.furthestZone(zones), z = save.startZone(zones);
        if (Gui.button(gc, g2, cx - 230, y, 36, 28, "<", z > 0)) {
            save.waystone = z - 1;
            save.save();
        }
        if (Gui.button(gc, g2, cx + 194, y, 36, 28, ">", z < furthest)) {
            save.waystone = z + 1;
            save.save();
        }
        // 4.14.0: the run starts at the level kept from the last run, or the waystone's level if higher
        int startLevel = Math.max(save.level, z > 0 ? Progression.entryLevel(Progression.tierOf(z, zones)) : 1);
        String level = startLevel > 1 ? "  (level " + startLevel + ")" : "";
        Gui.textCentered(g2, "Waystone: " + (z + 1) + ". " + (save.zoneSeen[Math.min(z, save.zoneSeen.length - 1)] ? names[Math.min(z, names.length - 1)] : "???") + level, cx, y + 20, Gui.BODY_BOLD, furthest > 0 ? Gui.GOLD : Gui.MUTED);
    }

    private void drawFire(Graphics2D g2, int cx, int cy) {
        g2.setColor(new Color(90, 60, 40));
        g2.fillRoundRect(cx - 26, cy + 14, 52, 10, 6, 6);
        for (int i = 0; i < 5; i++) {
            double t = time * 6 + i * 1.7;
            int fh = 22 + (int) (Math.sin(t) * 6) + (2 - Math.abs(i - 2)) * 8;
            int fx = cx - 20 + i * 9;
            g2.setColor(new Color(255, 120 + i * 20, 40, 200));
            g2.fillOval(fx, cy + 16 - fh, 12, fh);
            g2.setColor(new Color(255, 230, 120, 180));
            g2.fillOval(fx + 3, cy + 16 - fh / 2, 6, fh / 2);
        }
    }
}
