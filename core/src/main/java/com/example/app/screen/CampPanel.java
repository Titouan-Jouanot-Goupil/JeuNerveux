package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.game.Camp;
import com.example.app.game.Equipment;
import com.example.app.game.Points;
import com.example.app.game.Rank;
import com.example.app.game.SaveData;
import com.example.app.game.Shown;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;


/**
 * The camp upgrades during a run, at a camp hut. The same rows as the Shaman Camp; this run's essence is spent first, then the
 * camp's. A rank applies at once (Companions from the next run). The game is paused while it is open. The armor and staff get
 * their levels here, for gold ({@link Equipment}).
 */
public final class CampPanel {

    private static String flash;
    private static double flashUntil;

    private static final Rgb PIP_ON = Rgb.of(255, 205, 80);
    /** Height of the armor and staff section: a title line and two rows. */
    private static final int EQUIP_H = 22 + 2 * 31;

    private CampPanel() {
    }

    /** The armor and staff rows: the piece worn, its level, what it gives now, and its next level for gold. */
    private static void drawEquipmentRows(App app, Gfx g, int x, int y, int rw, World world, SaveData save) {
        Ui.text(g, "Armor and staff: levels for gold", x + 4, y + 14, TextStyle.SMALL_BOLD, Ui.GOLD);
        if (Shown.is("show.camp_gold", world)) {
            Ui.textRight(g, "Gold  " + (int) save.gold, x + rw - 4, y + 14, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        boolean effects = Shown.is("show.camp_effects", world);
        y += 22;
        Equipment e = save.equipment;
        for (Equipment.Kind k : Equipment.Kind.values()) {
            int rowH = 31, z = e.zone(k), lv = e.level(k);
            g.setColor(Ui.ROW_SEE);
            g.fillRoundRect(x, y, rw, rowH - 4, 8, 8);
            int bw = 124, bx = x + rw - bw - 5, pipX = bx - 70;
            String title = z < 0 ? (k == Equipment.Kind.ARMOR ? "Armor" : "Staff") : Equipment.name(k, z);
            Ui.text(g, title, x + 10, y + 20, TextStyle.SMALL_BOLD, z < 0 ? Ui.TEXT : Rank.ofPiece(z).color());
            if (effects) {
                int tx = x + 18 + g.stringWidth(TextStyle.SMALL_BOLD, title);
                Ui.text(g, Ui.fit(g, describe(k, z, lv), TextStyle.SMALL, pipX - 10 - tx), tx, y + 20, TextStyle.SMALL, Ui.MUTED);
            }
            if (z >= 0) {
                Ui.text(g, "Lv " + lv + "/" + Equipment.MAX_LEVEL, pipX, y + 20, TextStyle.SMALL_BOLD, lv >= Equipment.MAX_LEVEL
                        ? PIP_ON : Ui.TEXT);
            }
            int price = e.nextLevelPrice(k);
            String label = z < 0 ? "Birds sell it" : price < 0 ? "Max" : price + " gold";
            Ui.button(g, app.keyH, bx, y + 3, bw, rowH - 10, label, price > 0 && save.gold >= price, () -> {
                if (Camp.upgradePiece(world, save, k)) {
                    flash(Equipment.name(k, z) + " level " + e.level(k) + "!");
                }
            });
            y += rowH;
        }
    }

    private static void flash(String text) {
        flash = text;
        flashUntil = System.nanoTime() / 1e9 + 1.5;
    }

    /** What the piece worn gives now (after its name). */
    static String describe(Equipment.Kind k, int z, int lv) {
        if (z < 0) {
            return "none yet: the birds sell one in every zone";
        }
        double bonus = Equipment.armyBonus(z, lv);
        if (k == Equipment.Kind.ARMOR) {
            return "army +" + given(bonus, "hp", "def") + ", shaman +" + given(Equipment.SHAMAN_ARMOR * bonus, "hp", "def");
        }
        int share = (int) Math.round(100 * Equipment.staffForce(z, lv) / Math.max(1e-9, Equipment.creatureForce(z)));
        return "army +" + given(bonus, "str", "pen") + ", you hit " + share + "% of " + ShopPanel.strongest(z);
    }

    private static String given(double bonus, String share, String points) {
        return Math.round(100 * Equipment.shareOf(bonus)) + "% " + share + " +" + Points.told(Equipment.pointsOf(bonus)) + " " + points;
    }

    public static void draw(App app, Gfx g, World world, Runnable close) {
        SaveData save = SaveData.get();
        int sw = app.screenWidth, sh = app.screenHeight;
        int rows = Upgrade.values().length, pw = sw - 24, ph = 96 + rows * 31 + 58 + EQUIP_H;
        int px = (sw - pw) / 2, py = Math.max(10, (sh - ph) / 2);
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        Ui.text(g, "Camp upgrades", px + 20, py + 38, TextStyle.H1, Ui.GOLD);
        if (Shown.is("show.camp_essence", world)) {
            Ui.textRight(g, "Essence  " + world.essenceAtHut(save), px + pw - 20, py + 38, TextStyle.H2, Ui.ESSENCE);
        }
        if (Shown.is("show.camp_hint", world)) {
            Ui.textFit(g, "This run's essence (" + (int) world.essenceEarned + ") is spent first, then the camp's (" + save.essence
                    + "). Ranks apply at once; Companions from the next run.", px + 22, py + 62, pw - 44, TextStyle.SMALL, Ui.MUTED);
        }

        CampScreen.drawUpgradeRows(app, g, px + 8, py + 76, pw - 16, world,
                u -> flash(u.displayName + " rank " + save.rank(u) + "!" + (u == Upgrade.COMPANIONS ? " (from the next run)" : "")));
        drawEquipmentRows(app, g, px + 8, py + 76 + rows * 31 + 4, pw - 16, world, save);
        int by = py + ph - 48;
        if (flash != null && System.nanoTime() / 1e9 < flashUntil) {
            Ui.text(g, flash, px + 22, by + 26, TextStyle.BODY_BOLD, Ui.GOLD);
        }
        int bw = 200;
        Ui.button(g, app.keyH, px + pw - bw - 16, by, bw, 36, app.keyH.touch ? "Close" : "Close  [" + Keybinds.first(Action.CAMP) + " / Esc]", true, close);
    }
}
