package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.game.AnimalType;
import com.example.app.game.Equipment;
import com.example.app.game.SaveData;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;


/**
 * The camp upgrades during a run, at a camp hut (4.20.13, the user, GitHub #12: "upgrade camp essence without dying",
 * answer "at camp without dying"). The same rows as the Shaman Camp; this run's essence is spent first, then the
 * camp's. A rank applies at once (Companions from the next run). The game is paused while it is open.
 * 4.20.62: the armor and staff get their levels here, for gold ({@link Equipment}).
 */
public final class CampPanel {

    private static String flash;
    private static double flashUntil;

    private static final Rgb PIP_ON = Rgb.of(255, 205, 80);
    /** Height of the armor and staff section: a title line and two rows. */
    private static final int EQUIP_H = 22 + 2 * 31;

    private CampPanel() {
    }

    /** The armor and staff rows (4.20.62): the piece worn, its level, what it gives now, and its next level for gold. */
    private static String drawEquipmentRows(App gc, Gfx g, int x, int y, int rw, World world, SaveData save) {
        Ui.text(g, "Armor and staff: levels for gold", x + 4, y + 14, TextStyle.SMALL_BOLD, Ui.GOLD);
        Ui.textRight(g, "Gold  " + (int) save.gold, x + rw - 4, y + 14, TextStyle.SMALL_BOLD, Ui.GOLD);
        y += 22;
        Equipment e = save.equipment;
        String done = null;
        for (Equipment.Kind k : Equipment.Kind.values()) {
            int rowH = 31, z = e.zone(k), lv = e.level(k);
            g.setColor(Ui.ROW_SEE);
            g.fillRoundRect(x, y, rw, rowH - 4, 8, 8);
            int bw = 124, bx = x + rw - bw - 5, pipX = bx - 70;
            String title = z < 0 ? (k == Equipment.Kind.ARMOR ? "Armor" : "Staff") : Equipment.name(k, z);
            Ui.text(g, title, x + 10, y + 20, TextStyle.SMALL_BOLD, Ui.TEXT);
            int tx = x + 18 + g.stringWidth(TextStyle.SMALL_BOLD, title);
            Ui.text(g, Ui.fit(g, describe(k, z, lv), TextStyle.SMALL, pipX - 10 - tx), tx, y + 20, TextStyle.SMALL, Ui.MUTED);
            if (z >= 0) {
                Ui.text(g, "Lv " + lv + "/" + Equipment.MAX_LEVEL, pipX, y + 20, TextStyle.SMALL_BOLD, lv >= Equipment.MAX_LEVEL ? PIP_ON : Ui.TEXT);
            }
            int price = e.nextLevelPrice(k);
            String label = z < 0 ? "Birds sell it" : price < 0 ? "Max" : price + " gold";
            if (Ui.button(g, gc.keyH, bx, y + 3, bw, rowH - 10, label, price > 0 && save.gold >= price) && upgradePiece(world, save, k)) {
                done = Equipment.name(k, z) + " level " + e.level(k) + "!";
            }
            y += rowH;
        }
        return done;
    }

    /** The next level of the piece worn, for gold (false when there is none or not enough gold). */
    public static boolean upgradePiece(World world, SaveData save, Equipment.Kind k) {
        Equipment e = save.equipment;
        int price = e.nextLevelPrice(k);
        if (price < 0 || save.gold < price) {
            return false;
        }
        save.gold -= price;
        e.upgrade(k);
        world.applyGear(save.items);
        save.save();
        System.out.printf("[CAMP] %s %s level %d for %d gold (%d gold left)%n", k, Equipment.name(k, e.zone(k)), e.level(k), price, (int) save.gold);
        return true;
    }

    /** What the piece worn gives now (after its name), without health or damage numbers (UI-10, UI-11). */
    static String describe(Equipment.Kind k, int z, int lv) {
        if (z < 0) {
            return "none yet: the birds sell one in every zone";
        }
        int army = (int) Math.round(100 * Equipment.armyBonus(z, lv));
        if (k == Equipment.Kind.ARMOR) {
            return "shaman +" + Math.round(Equipment.SHAMAN_ARMOR * army) + "%, army +" + army + "% health";
        }
        AnimalType best = AnimalType.strongestOf(z);
        int share = (int) Math.round(100 * Equipment.staffDamage(z, lv) / Math.max(1e-9, Equipment.creatureDamage(z)));
        String name = best == null ? "creature" : best.displayName;
        return "army +" + army + "% damage, shaman hits " + share + "% of " + ("AEIOU".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name;
    }

    /** Draws the panel; returns false when it is closed this frame. */
    public static boolean draw(App gc, Gfx g, World world) {
        SaveData save = SaveData.get();
        int sw = gc.screenWidth, sh = gc.screenHeight;
        int rows = Upgrade.values().length, pw = sw - 24, ph = 96 + rows * 31 + 58 + EQUIP_H;
        int px = (sw - pw) / 2, py = Math.max(10, (sh - ph) / 2);
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        Ui.text(g, "Camp upgrades", px + 20, py + 38, TextStyle.H1, Ui.GOLD);
        int run = (int) world.essenceEarned;
        Ui.textRight(g, "Essence  " + world.essenceAtHut(save), px + pw - 20, py + 38, TextStyle.H2, Ui.ESSENCE);
        Ui.textFit(g, "This run's essence (" + run + ") is spent first, then the camp's (" + save.essence
                + "). Ranks apply at once; Companions from the next run.", px + 22, py + 62, pw - 44, TextStyle.SMALL, Ui.MUTED);

        Upgrade bought = CampScreen.drawUpgradeRows(gc, g, px + 8, py + 76, pw - 16, world);
        String upgraded = drawEquipmentRows(gc, g, px + 8, py + 76 + rows * 31 + 4, pw - 16, world, save);
        double now = System.nanoTime() / 1e9;
        if (bought != null) {
            flash = bought.displayName + " rank " + save.rank(bought) + "!"
                    + (bought == Upgrade.COMPANIONS ? " (from the next run)" : "");
            flashUntil = now + 1.5;
        }
        if (upgraded != null) {
            flash = upgraded;
            flashUntil = now + 1.5;
        }
        int by = py + ph - 48;
        if (flash != null && now < flashUntil) {
            Ui.text(g, flash, px + 22, by + 26, TextStyle.BODY_BOLD, Ui.GOLD);
        }
        int bw = 200;
        return !Ui.button(g, gc.keyH, px + pw - bw - 16, by, bw, 36,
                "Close  [" + Keybinds.first(Action.CAMP) + " / Esc]", true);
    }
}
