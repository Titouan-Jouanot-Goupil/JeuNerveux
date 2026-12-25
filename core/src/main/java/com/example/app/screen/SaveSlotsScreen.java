package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.RunStats;
import com.example.app.game.SaveData;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Difficulty;
import com.example.app.game.bots.Personality;
import com.example.app.world.WorldBuilder;
import com.example.app.world.WorldInfo;
import com.example.app.world.WorldStore;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Adventure saves: play, start or delete one of {@link SaveData#SLOTS} slots. Each slot has its own camp,
 * heroes, bosses, waystones, discovered species, explored map and run in progress.
 */
public class SaveSlotsScreen implements Screen {

    private static final Rgb BACKGROUND_TOP = Rgb.of(22, 28, 44);
    private static final Rgb BACKGROUND_BOTTOM = Rgb.of(40, 32, 30);
    private static final Rgb ROW = Rgb.of(36, 42, 58, 230);
    private static final Rgb ROW_EMPTY = Rgb.of(28, 32, 42, 200);
    private static final Rgb DANGER = Rgb.of(235, 95, 80);
    private static final SimpleDateFormat DATE = new SimpleDateFormat("d MMM yyyy  HH:mm", Locale.ENGLISH);

    private final App app;
    private final SaveData[] slots = new SaveData[SaveData.SLOTS];
    private WorldInfo world;
    private int confirmDelete;      // slot waiting for the delete confirmation (0 = none)
    /** Slot of the new game whose rival personalities are being chosen (0 = none), and the choice. */
    private int picking;
    private final boolean[] chosen = new boolean[Personality.values().length];
    /** The difficulty of the new game, chosen first; then its rivals. */
    private Difficulty difficulty = Difficulty.NORMAL;
    private boolean difficultyChosen;
    /** Furthest zone a rival may first appear in (1 = all start with you, up to 9). */
    private int maxStartZone = BotShaman.DEFAULT_MAX_START_ZONE;
    /** Full reality: rivals are always live units, even far from you (heavier for the PC). */
    private boolean alwaysReal;

    public SaveSlotsScreen(App app) {
        this.app = app;
        try {
            world = WorldStore.cachedWorld();
        } catch (IOException e) {
            System.err.println("Could not read the built world, default zone names: " + e);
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
        if (app.keyH.backPressed()) {
            back();
        }
    }

    /** One step back: from the question or the choice open, else to the title. */
    private void back() {
        if (confirmDelete > 0) {
            confirmDelete = 0;
        } else if (picking > 0 && difficultyChosen) {
            difficultyChosen = false;
        } else if (picking > 0) {
            picking = 0;
        } else {
            app.showTitle();
        }
    }

    @Override
    public void draw(Gfx g) {
        int w = app.screenWidth, h = app.screenHeight;
        g.setGradient(0, 0, BACKGROUND_TOP, 0, h, BACKGROUND_BOTTOM);
        g.fillRect(0, 0, w, h);
        Ui.text(g, "Adventure saves", 24, 50, TextStyle.H1, Ui.GOLD);
        Ui.textFit(g, "Each save keeps its own camp, heroes, bosses, waystones, discovered species and explored map.",
                24, 74, w - 48, TextStyle.SMALL, Ui.MUTED);

        boolean modal = confirmDelete > 0 || picking > 0;
        int x = 20, rw = w - 40, rowH = 64, gap = 6, y = 90;
        for (int i = 0; i < slots.length; i++) {
            drawSlot(g, i + 1, slots[i], x, y, rw, rowH, !modal);
            y += rowH + gap;
        }

        Ui.button(g, app.keyH, w / 2 - 110, h - 54, 220, 42, "Back", !modal, this::back);
        if (confirmDelete > 0) {
            drawConfirm(g);
        }
        if (picking > 0 && !difficultyChosen) {
            drawDifficulties(g);
        } else if (picking > 0) {
            drawPicker(g);
        }
    }

    private void drawSlot(Gfx g, int slot, SaveData s, int x, int y, int rw, int rh, boolean active) {
        g.setColor(s == null ? ROW_EMPTY : ROW);
        g.fillRoundRect(x, y, rw, rh, 10, 10);
        Ui.text(g, String.valueOf(slot), x + 14, y + 41, TextStyle.H1, s == null ? Ui.MUTED : Ui.GOLD);
        int tx = x + 52;
        int bw = 112, bh = 34, by = y + (rh - bh) / 2, bx = x + rw - bw - 12;

        if (s == null && SaveData.damaged(slot)) {
            Ui.text(g, "Damaged save", tx, y + 28, TextStyle.BODY_BOLD, DANGER);
            Ui.text(g, "Its file and its backup cannot be read.", tx, y + 48, TextStyle.SMALL, Ui.MUTED);
            Ui.button(g, app.keyH, bx, by, bw, bh, "Delete", active, () -> confirmDelete = slot);
            return;
        }
        if (s == null) {
            Ui.text(g, "Empty slot", tx, y + 38, TextStyle.BODY, Ui.MUTED);
            Ui.button(g, app.keyH, bx, by, bw, bh, "New game", active, () -> pickRivals(slot));
            return;
        }

        int zones = world != null ? world.zones : WorldBuilder.BIOME_NAMES.length;
        int dw = 78, textW = bx - dw - 16 - tx;     // the lines stop before the Delete button
        String title = s.name + "   " + Difficulty.of(s.bots).displayName + (s.cycle > 0 ? "   Cycle " + (s.cycle + 1) : "");
        Ui.text(g, title, tx, y + 22, TextStyle.BODY_BOLD, Ui.TEXT);
        if (s.run != null) {
            int after = Math.max(190, g.stringWidth(TextStyle.BODY_BOLD, title) + 16);
            Ui.text(g, Ui.fit(g, "Run in progress: level " + s.run.level, TextStyle.SMALL_BOLD, textW - after), tx + after, y + 22,
                    TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        int furthest = s.furthestZone(zones);
        String line2 = "Zone " + (furthest + 1) + ": " + zoneName(s, furthest)
                + "   Bosses " + s.bossesDefeated() + "/" + zones
                + "   Species " + s.discoveredCount()
                + "   Essence " + s.essence;
        Ui.text(g, Ui.fit(g, line2, TextStyle.SMALL, textW), tx, y + 40, TextStyle.SMALL, Ui.TEXT);
        String line3 = "Played " + RunStats.formatDuration(s.playTime) + "   Runs " + s.runs
                + (s.lastPlayed > 0 ? "   Last played " + DATE.format(new Date(s.lastPlayed)) : "");
        Ui.text(g, Ui.fit(g, line3, TextStyle.SMALL, textW), tx, y + 57, TextStyle.SMALL, Ui.MUTED);

        Ui.button(g, app.keyH, bx - dw - 8, by, dw, bh, "Delete", active, () -> confirmDelete = slot);
        Ui.button(g, app.keyH, bx, by, bw, bh, s.run != null ? "Continue" : "Play", active, () -> {
            if (SaveData.select(slot) == null) {
                reload();                      // it can no longer be read: shown as it is now
            } else if (s.run != null) {
                app.startAdventure();          // back where the run was saved
            } else {
                app.setScreen(new CampScreen(app));
            }
        });
    }

    /** Zone name, or "???" while the save has never been there. */
    private String zoneName(SaveData s, int z) {
        if (z < 0 || z >= s.zoneSeen.length || !s.zoneSeen[z]) {
            return "???";
        }
        String[] names = world != null ? world.names : WorldBuilder.BIOME_NAMES;
        return z < names.length ? names[z] : "???";
    }

    private static final int CHOICE_W = 640, CHOICE_H = 62;

    /** New game, first step: the goal, and how its rivals behave. */
    private void drawDifficulties(Gfx g) {
        var all = Difficulty.values();
        int w = app.screenWidth, h = app.screenHeight;
        Ui.dim(g, w, h, 150);
        int ph = 112 + all.length * CHOICE_H + 72, px = (w - CHOICE_W) / 2, py = (h - ph) / 2;
        Ui.panel(g, px, py, CHOICE_W, ph);
        Ui.textCentered(g, "Difficulty", w / 2, py + 36, TextStyle.H2, Ui.GOLD);
        Ui.textCenteredFit(g, "The goal: beat the Ember Dragon, at the end of the last zone, before your rivals do.", w / 2, py + 66,
                CHOICE_W - 24, TextStyle.SMALL, Ui.TEXT);
        int y = py + 96;
        for (Difficulty d : all) {
            drawChoice(g, px, y, d.displayName, d.description, d.color, d == difficulty, () -> difficulty = d);
            y += CHOICE_H;
        }
        int bw = 150, bh = 38, by = py + ph - 52;
        Ui.button(g, app.keyH, w / 2 - bw - 10, by, bw, bh, "Cancel", true, this::back);
        Ui.button(g, app.keyH, w / 2 + 10, by, bw, bh, "Next", true, () -> difficultyChosen = true);
    }

    /** A line to choose: its name, what it means on up to two lines, and its button. */
    private void drawChoice(Gfx g, int px, int y, String name, String description, Rgb color, boolean on, Runnable choose) {
        g.setColor(on ? Rgb.of(54, 62, 84, 240) : ROW_EMPTY);
        g.fillRoundRect(px + 16, y, CHOICE_W - 32, CHOICE_H - 6, 8, 8);
        g.setColor(color);
        g.fillRoundRect(px + 24, y + 10, 8, CHOICE_H - 26, 4, 4);
        Ui.text(g, name, px + 42, y + 20, TextStyle.BODY_BOLD, on ? color : Ui.MUTED);
        List<String> lines = Ui.wrap(g, description, TextStyle.SMALL, CHOICE_W - 190);
        String rest = String.join(" ", lines.subList(1, lines.size()));
        Ui.text(g, lines.get(0), px + 42, y + 37, TextStyle.SMALL, on ? Ui.TEXT : Ui.MUTED);
        Ui.text(g, Ui.fit(g, rest, TextStyle.SMALL, CHOICE_W - 190), px + 42, y + 51, TextStyle.SMALL, on ? Ui.TEXT : Ui.MUTED);
        Ui.button(g, app.keyH, px + CHOICE_W - 128, y + 12, 100, CHOICE_H - 30, on ? "Chosen" : "Choose", true, choose);
    }

    /** New game, second step: pick the rival shamans (bot shamans) of this save, 0 to 5, one per personality. */
    private void drawPicker(Gfx g) {
        var all = Personality.values();
        int w = app.screenWidth, h = app.screenHeight;
        Ui.dim(g, w, h, 150);
        int pw = CHOICE_W, ph = 120 + all.length * CHOICE_H + 144, px = (w - pw) / 2, py = Math.max(8, (h - ph) / 2);
        Ui.panel(g, px, py, pw, ph);
        Ui.textCentered(g, "Your rivals", w / 2, py + 36, TextStyle.H2, Ui.GOLD);
        Ui.textCenteredFit(g, "Rival shamans share this world: choose as many as you like, one per personality.", w / 2, py + 60,
                pw - 24, TextStyle.SMALL, Ui.TEXT);
        int count = 0;
        for (boolean c : chosen) {
            count += c ? 1 : 0;
        }
        int y = py + 78;
        for (int i = 0; i < all.length; i++) {
            var p = all[i];
            boolean on = chosen[i];
            int rival = i;
            drawChoice(g, px, y, p.displayName, p.described(difficulty), p.color, on, () -> chosen[rival] = !on);
            y += CHOICE_H;
        }
        Ui.textCentered(g, count == 0 ? "No rivals: you play alone"
                : count + (count == 1 ? " rival" : " rivals"), w / 2, y + 16, TextStyle.SMALL_BOLD, count > 0 ? Ui.GOLD : Ui.MUTED);
        // Where they may first appear: some rivals (not a Traitor, half of them) start further on, geared for their zone
        int ry = y + 30, minus = w / 2 - 250, plus = w / 2 + 214;
        Ui.button(g, app.keyH, minus, ry, 36, 30, "<", maxStartZone > 1, () -> maxStartZone--);
        Ui.button(g, app.keyH, plus, ry, 36, 30, ">", maxStartZone < BotShaman.MAX_START_ZONE, () -> maxStartZone++);
        Ui.textCentered(g, maxStartZone == 1 ? "Every rival starts in zone 1, with you"
                : "Some rivals may start further on: up to zone " + maxStartZone, w / 2, ry + 20, TextStyle.SMALL_BOLD,
                        maxStartZone > 1 ? Ui.GOLD : Ui.MUTED);
        // Far from you: played on paper, or really (full reality)
        Ui.button(g, app.keyH, w / 2 - 250, ry + 38, 500, 30, alwaysReal ? "Rivals far from you: full reality (heavier for the PC)"
                : "Rivals far from you: played on paper (light)", true, () -> alwaysReal = !alwaysReal);
        int bw = 150, bh = 38, by = py + ph - 52;
        Ui.button(g, app.keyH, w / 2 - bw - 10, by, bw, bh, "Back", true, this::back);
        Ui.button(g, app.keyH, w / 2 + 10, by, bw, bh, "Start", true, this::startGame);
    }

    /** A new game, first its difficulty and its rivals: Normal, 3 random personalities preselected (0 to 5 can be chosen). */
    private void pickRivals(int slot) {
        picking = slot;
        difficulty = Difficulty.NORMAL;
        difficultyChosen = false;
        Arrays.fill(chosen, false);
        maxStartZone = BotShaman.DEFAULT_MAX_START_ZONE;
        alwaysReal = false;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < chosen.length; i++) {
            order.add(i);
        }
        Collections.shuffle(order);
        for (int i = 0; i < BotShaman.DEFAULT_COUNT; i++) {
            chosen[order.get(i)] = true;
        }
    }

    /** The new save with the difficulty and the rivals chosen, then its first run. */
    private void startGame() {
        Personality[] all = Personality.values();
        StringBuilder names = new StringBuilder();
        int count = 0;
        for (int i = 0; i < all.length; i++) {
            if (chosen[i]) {
                names.append(all[i].name()).append(',');
                count++;
            }
        }
        SaveData s = SaveData.create(picking);
        s.bots.setProperty("bots.personalities", names.toString());
        s.bots.setProperty("bots.count", String.valueOf(count));
        s.bots.setProperty("bots.maxStartZone", String.valueOf(maxStartZone));
        s.bots.setProperty("bots.alwaysReal", String.valueOf(alwaysReal));
        difficulty.choose(s.bots);
        s.save();
        picking = 0;
        app.startAdventure();
    }

    private void drawConfirm(Gfx g) {
        int w = app.screenWidth, h = app.screenHeight;
        Ui.dim(g, w, h, 150);
        int pw = 460, ph = 180, px = (w - pw) / 2, py = (h - ph) / 2 - 20;
        Ui.panel(g, px, py, pw, ph);
        SaveData s = slots[confirmDelete - 1];
        String name = s != null ? s.name : "Save " + confirmDelete;
        Ui.textCentered(g, "Delete " + name + "?", w / 2, py + 44, TextStyle.H2, DANGER);
        Ui.textCenteredFit(g, "Its camp, heroes, bosses, species, map and run are lost.", w / 2, py + 76, pw - 20,
                TextStyle.SMALL, Ui.TEXT);
        Ui.textCentered(g, "This cannot be undone.", w / 2, py + 96, TextStyle.SMALL_BOLD, Ui.MUTED);
        int bw = 150, bh = 40, by = py + ph - 58;
        Ui.button(g, app.keyH, w / 2 - bw - 10, by, bw, bh, "Cancel", true, this::back);
        Ui.button(g, app.keyH, w / 2 + 10, by, bw, bh, "Delete", true, () -> {
            SaveData.delete(confirmDelete);
            confirmDelete = 0;
            reload();
        });
    }
}
