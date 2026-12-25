package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.Camp;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Shown;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.world.WorldBuilder;
import com.example.app.world.WorldInfo;
import com.example.app.world.WorldStore;

import java.io.IOException;
import java.util.function.Consumer;

/** The camp of an adventure save: spend Spirit Essence on permanent upgrades, pick the waystone, start a run. */
public class CampScreen implements Screen {

    private static final Rgb BACKGROUND_TOP = Rgb.of(24, 30, 46);
    private static final Rgb BACKGROUND_BOTTOM = Rgb.of(46, 34, 30);
    private static final Rgb ROW = Rgb.of(36, 42, 58, 220);
    private static final Rgb PIP_ON = Rgb.of(255, 205, 80);
    private static final Rgb PIP_OFF = Rgb.of(70, 70, 82);

    private final App app;
    private double time;
    private String flash;
    private double flashTimer;
    private WorldInfo world;
    private boolean worldChecked;

    public CampScreen(App app) {
        this.app = app;
    }

    @Override
    public void update(double dt) {
        time += dt;
        flashTimer -= dt;
        if (app.keyH.backPressed()) {
            back();
        }
    }

    private void back() {
        app.setScreen(new SaveSlotsScreen(app));
    }

    @Override
    public void draw(Gfx g) {
        SaveData save = SaveData.get();
        int w = app.screenWidth, h = app.screenHeight;
        g.setGradient(0, 0, BACKGROUND_TOP, 0, h, BACKGROUND_BOTTOM);
        g.fillRect(0, 0, w, h);
        drawFire(g, w - 70, 70);

        Ui.text(g, "Shaman Camp", 24, 50, TextStyle.H1, Ui.GOLD);
        // At 230, or after the title where it would cover the name's first letter (libGDX's pixel font)
        int titleEnd = 24 + g.stringWidth(TextStyle.H1, "Shaman Camp");
        Ui.text(g, save.name, titleEnd > 230 + 8 ? titleEnd + 12 : 230, 48, TextStyle.BODY_BOLD, Ui.MUTED);
        Ui.textFit(g, "Spirit Essence is kept even when you fall. Spend it on the shaman, a bigger army and abilities.", 24, 74, w - 130,
                TextStyle.SMALL, Ui.MUTED);     // left of the fire
        Ui.text(g, "Essence  " + save.essence, 24, 100, TextStyle.H2, Ui.ESSENCE);
        Ui.text(g, "Gold  " + (int) save.gold, 250, 100, TextStyle.H2, Ui.GOLD);
        Ui.text(g, "(spent at the merchant birds)", 250 + g.stringWidth(TextStyle.H2, "Gold  " + (int) save.gold) + 8, 99,
                TextStyle.SMALL, Ui.MUTED);

        drawUpgradeRows(app, g, 20, 108, w - 40, null, u -> {
            flash = u.displayName + " rank " + save.rank(u) + "!";
            flashTimer = 1.5;
        });
        if (flashTimer > 0 && flash != null) {
            Ui.textRight(g, flash, w - 110, 100, TextStyle.BODY_BOLD, Ui.GOLD);
        }

        drawWaystone(g, save, w / 2, h - 88);

        int bw = 220, bh = 42, by = h - 54;
        Ui.button(g, app.keyH, w / 2 - bw - 10, by, bw, bh, "Back", true, this::back);
        Ui.button(g, app.keyH, w / 2 + 10, by, bw, bh, "Start Adventure", true, app::startAdventure);
    }

    /**
     * The upgrade rows (name, description, rank pips, price button) from y, 31 pixels each. {@code run}: a run in progress at a
     * camp hut, or null in the camp between runs ({@link Camp#buyRank}); {@code bought} is told of the upgrade bought.
     */
    static void drawUpgradeRows(App app, Gfx g, int x, int y, int rw, World run, Consumer<Upgrade> bought) {
        SaveData save = SaveData.get();
        int rowH = 31;
        boolean effects = run == null || Shown.is("show.camp_effects", run);
        for (Upgrade u : Upgrade.values()) {
            int rank = save.rank(u);
            boolean maxed = rank >= u.maxRank;
            g.setColor(run != null ? Ui.ROW_SEE : ROW);
            g.fillRoundRect(x, y, rw, rowH - 4, 8, 8);
            Ui.text(g, u.displayName, x + 10, y + 20, TextStyle.BODY_BOLD, Ui.TEXT);
            // Rank pips (narrower for upgrades with many ranks)
            int pipX = x + 420;
            if (effects) {
                Ui.text(g, Ui.fit(g, u.description, TextStyle.SMALL, pipX - 6 - (x + 116)), x + 116, y + 20, TextStyle.SMALL, Ui.MUTED);
            }
            int step = Math.min(15, 170 / Math.max(1, u.maxRank)), pip = Math.max(3, step - 3);
            for (int i = 0; i < u.maxRank; i++) {
                g.setColor(i < rank ? PIP_ON : PIP_OFF);
                g.fillRoundRect(pipX + i * step, y + 8, pip, 11, 3, 3);
            }

            int bw = 124, bx = x + rw - bw - 5;
            String label = maxed ? "Max" : (u.cost(rank) + " essence");
            Ui.button(g, app.keyH, bx, y + 3, bw, rowH - 10, label, Camp.canBuyRank(save, u, run), () -> {
                if (Camp.buyRank(save, u, run)) {
                    bought.accept(u);
                }
            });
            y += rowH;
        }
    }

    /** Waystone picker: the adventure can start at the entrance of any unlocked zone. */
    private void drawWaystone(Gfx g, SaveData save, int cx, int y) {
        String[] names = WorldBuilder.BIOME_NAMES;
        int zones = names.length;
        if (!worldChecked) {
            worldChecked = true;
            try {
                world = WorldStore.cachedWorld();
            } catch (IOException e) {
                System.err.println("Could not read the built world, default zone names: " + e);
            }
        }
        if (world != null) {
            names = world.names;
            zones = world.zones;
        }
        int furthest = save.furthestZone(zones), z = save.startZone(zones);
        Ui.button(g, app.keyH, cx - 230, y, 36, 28, "<", z > 0, () -> {
            save.waystone = z - 1;
            save.save();
        });
        Ui.button(g, app.keyH, cx + 194, y, 36, 28, ">", z < furthest, () -> {
            save.waystone = z + 1;
            save.save();
        });
        // The run starts at the level kept from the last run, or the waystone's level if higher
        int startLevel = Math.max(save.level, z > 0 ? Progression.entryLevel(Progression.tierOf(z, zones)) : 1);
        String level = startLevel > 1 ? "  (level " + startLevel + ")" : "";
        Ui.textCentered(g, "Waystone: " + (z + 1) + ". "
                + (save.zoneSeen[Math.min(z, save.zoneSeen.length - 1)] ? names[Math.min(z, names.length - 1)] : "???") + level,
                cx, y + 20, TextStyle.BODY_BOLD, furthest > 0 ? Ui.GOLD : Ui.MUTED);
    }

    private void drawFire(Gfx g, int cx, int cy) {
        g.setColor(90, 60, 40);
        g.fillRoundRect(cx - 26, cy + 14, 52, 10, 6, 6);
        for (int i = 0; i < 5; i++) {
            double t = time * 6 + i * 1.7;
            int fh = 22 + (int) (Math.sin(t) * 6) + (2 - Math.abs(i - 2)) * 8;
            int fx = cx - 20 + i * 9;
            g.setColor(255, 120 + i * 20, 40, 200);
            g.fillOval(fx, cy + 16 - fh, 12, fh);
            g.setColor(255, 230, 120, 180);
            g.fillOval(fx + 3, cy + 16 - fh / 2, 6, fh / 2);
        }
    }
}
