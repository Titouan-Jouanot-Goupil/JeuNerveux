package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.RunStats;
import com.example.app.game.SaveData;
import com.example.app.ui.Gui;
import com.example.app.world.WorldBuilder;
import com.example.app.world.WorldInfo;
import com.example.app.world.WorldStore;

import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Adventure saves: play, start or delete one of {@link SaveData#SLOTS} slots. Each slot has its own camp,
 * heroes, bosses, waystones, discovered species, explored map and run in progress.
 */
public class SaveSlotsScreen implements Screen {

    private static final Color BACKGROUND_TOP = new Color(22, 28, 44);
    private static final Color BACKGROUND_BOTTOM = new Color(40, 32, 30);
    private static final Color ROW = new Color(36, 42, 58, 230);
    private static final Color ROW_EMPTY = new Color(28, 32, 42, 200);
    private static final Color DANGER = new Color(235, 95, 80);
    private static final SimpleDateFormat DATE = new SimpleDateFormat("d MMM yyyy  HH:mm", java.util.Locale.ENGLISH);

    private final GameCanvas gc;
    private final SaveData[] slots = new SaveData[SaveData.SLOTS];
    private WorldInfo world;
    private int confirmDelete;      // slot waiting for the delete confirmation (0 = none)

    public SaveSlotsScreen(GameCanvas gc) {
        this.gc = gc;
        try {
            world = WorldStore.cachedWorld();
        } catch (Exception ignored) {
            // world not built yet: default zone names
        }
        reload();
    }

    private void reload() {
        for (int i = 0; i < slots.length; i++) {
            slots[i] = SaveData.peek(i + 1);
        }
    }

    @Override
    public void update(double dt) {
    }

    @Override
    public void draw(Graphics2D g2) {
        int w = gc.screenWidth, h = gc.screenHeight;
        g2.setPaint(new GradientPaint(0, 0, BACKGROUND_TOP, 0, h, BACKGROUND_BOTTOM));
        g2.fillRect(0, 0, w, h);
        Gui.text(g2, "Adventure saves", 24, 50, Gui.H1, Gui.GOLD);
        Gui.text(g2, "Each save keeps its own camp, heroes, bosses, waystones, discovered species and explored map.",
                24, 74, Gui.SMALL, Gui.MUTED);

        boolean modal = confirmDelete > 0;
        int x = 20, rw = w - 40, rowH = 64, gap = 6, y = 90;
        for (int i = 0; i < slots.length; i++) {
            drawSlot(g2, i + 1, slots[i], x, y, rw, rowH, !modal);
            y += rowH + gap;
        }

        if (Gui.button(gc, g2, w / 2 - 110, h - 54, 220, 42, "Back", !modal)) {
            gc.showTitle();
        }
        if (modal) {
            drawConfirm(g2);
        }
    }

    private void drawSlot(Graphics2D g2, int slot, SaveData s, int x, int y, int rw, int rh, boolean active) {
        g2.setColor(s == null ? ROW_EMPTY : ROW);
        g2.fillRoundRect(x, y, rw, rh, 10, 10);
        Gui.text(g2, String.valueOf(slot), x + 14, y + 41, Gui.H1, s == null ? Gui.MUTED : Gui.GOLD);
        int tx = x + 52;
        int bw = 112, bh = 34, by = y + (rh - bh) / 2, bx = x + rw - bw - 12;

        if (s == null) {
            Gui.text(g2, "Empty slot", tx, y + 38, Gui.BODY, Gui.MUTED);
            if (Gui.button(gc, g2, bx, by, bw, bh, "New game", active)) {
                SaveData.create(slot);
                gc.startAdventure();
            }
            return;
        }

        int zones = world != null ? world.zones : WorldBuilder.BIOME_NAMES.length;
        String title = s.name + (s.cycle > 0 ? "   Cycle " + (s.cycle + 1) : "");
        Gui.text(g2, title, tx, y + 22, Gui.BODY_BOLD, Gui.TEXT);
        if (s.run != null) {
            Gui.text(g2, "Run in progress: level " + s.run.level, tx + 190, y + 22, Gui.SMALL_BOLD, Gui.GOLD);
        }
        int furthest = s.furthestZone(zones);
        String line2 = "Zone " + (furthest + 1) + ": " + zoneName(s, furthest)
                + "   Bosses " + s.bossesDefeated() + "/" + zones
                + "   Species " + s.discoveredCount()
                + "   Essence " + s.essence;
        Gui.text(g2, line2, tx, y + 40, Gui.SMALL, Gui.TEXT);
        String line3 = "Played " + RunStats.formatDuration(s.playTime) + "   Runs " + s.runs
                + (s.lastPlayed > 0 ? "   Last played " + DATE.format(new Date(s.lastPlayed)) : "");
        Gui.text(g2, line3, tx, y + 57, Gui.SMALL, Gui.MUTED);

        int dw = 78;
        if (Gui.button(gc, g2, bx - dw - 8, by, dw, bh, "Delete", active)) {
            confirmDelete = slot;
        }
        if (Gui.button(gc, g2, bx, by, bw, bh, s.run != null ? "Continue" : "Play", active)) {
            SaveData.select(slot);
            if (s.run != null) {
                gc.startAdventure();          // back where the run was saved
            } else {
                gc.setScreen(new CampScreen(gc));
            }
        }
    }

    /** Zone name, or "???" while the save has never been there. */
    private String zoneName(SaveData s, int z) {
        if (z < 0 || z >= s.zoneSeen.length || !s.zoneSeen[z]) {
            return "???";
        }
        String[] names = world != null ? world.names : WorldBuilder.BIOME_NAMES;
        return z < names.length ? names[z] : "???";
    }

    private void drawConfirm(Graphics2D g2) {
        int w = gc.screenWidth, h = gc.screenHeight;
        Gui.dim(g2, w, h, 150);
        int pw = 460, ph = 180, px = (w - pw) / 2, py = (h - ph) / 2 - 20;
        Gui.panel(g2, px, py, pw, ph);
        SaveData s = slots[confirmDelete - 1];
        String name = s != null ? s.name : "Save " + confirmDelete;
        Gui.textCentered(g2, "Delete " + name + "?", w / 2, py + 44, Gui.H2, DANGER);
        Gui.textCentered(g2, "Its camp, heroes, bosses, species, map and run are lost.", w / 2, py + 76, Gui.SMALL, Gui.TEXT);
        Gui.textCentered(g2, "This cannot be undone.", w / 2, py + 96, Gui.SMALL_BOLD, Gui.MUTED);
        int bw = 150, bh = 40, by = py + ph - 58;
        if (Gui.button(gc, g2, w / 2 - bw - 10, by, bw, bh, "Cancel", true)) {
            confirmDelete = 0;
        }
        if (Gui.button(gc, g2, w / 2 + 10, by, bw, bh, "Delete", true)) {
            SaveData.delete(confirmDelete);
            confirmDelete = 0;
            reload();
        }
    }
}
