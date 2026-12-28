package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Equipment;
import com.example.app.game.Item;
import com.example.app.game.Merchants;
import com.example.app.game.Points;
import com.example.app.game.Rank;
import com.example.app.game.SaveData;
import com.example.app.game.Shop;
import com.example.app.game.Shown;
import com.example.app.game.Stats;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;

import java.util.ArrayList;
import java.util.List;

/**
 * A merchant flock's shop (Adventure): its items, their price in gold, what is carried or the rank owned, and Buy buttons, then
 * the armor and staff of the zone it roosts in ({@link Equipment}). The game is paused while it is open. Gear applies at once
 * (the army and heroes are rescaled).
 */
public final class ShopPanel {

    private static final Rgb PIP_ON = Rgb.of(255, 205, 80);
    private static final Rgb PIP_OFF = Rgb.of(70, 70, 82);
    private static String flash;
    private static double flashUntil;

    private ShopPanel() {
    }

    public static void draw(App app, Gfx g, World world, int flock) {
        SaveData save = SaveData.get();
        int sw = app.screenWidth, sh = app.screenHeight;
        List<Item> items = new ArrayList<>();
        for (Item it : Item.values()) {
            if (it.flock == flock) {
                items.add(it);
            }
        }
        int zone = world.mode instanceof AdventureMode adv ? adv.merchants().zone(flock) : -1;
        int pieces = zone >= 0 && zone < Equipment.ZONES ? 2 : 0;
        int rowH = 58, pw = 720, ph = 128 + (items.size() + pieces) * rowH + 44;
        int px = (sw - pw) / 2, py = Math.max(10, (sh - ph) / 2);
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        String gold = Shown.is("show.shop_gold", world) ? "Gold  " + (int) save.gold : "", name = "The " + Merchants.NAMES[flock];
        TextStyle large = Ui.fitting(g, name, pw - 60 - g.stringWidth(TextStyle.H2, gold), TextStyle.H1, TextStyle.H2);
        Ui.text(g, name, px + 20, py + 38, large, Merchants.COLORS[flock]);
        if (Shown.is("show.shop_hint", world)) {
            String wares = items.isEmpty() ? "They sell" : "They sell " + Merchants.WARES[flock] + " and";
            Ui.textFit(g, wares + " the armor and staff of the zone they roost in, for gold. Gear is kept for good.", px + 22, py + 62,
                    pw - 44, TextStyle.SMALL, Ui.MUTED);
        }
        Ui.textRight(g, gold, px + pw - 20, py + 38, TextStyle.H2, Ui.GOLD);
        boolean effects = Shown.is("show.shop_effects", world), owned = Shown.is("show.shop_owned", world);

        int y = py + 78;
        for (Item it : items) {
            int x = px + 16, rw = pw - 32;
            g.setColor(Ui.ROW_SEE);
            g.fillRoundRect(x, y, rw, rowH - 6, 8, 8);
            Ui.text(g, it.displayName, x + 10, y + 22, TextStyle.BODY_BOLD, Rank.of(it).color());
            if (effects) {
                Ui.text(g, it.description, x + 10, y + 42, TextStyle.SMALL, Ui.MUTED);
            }
            int have = save.count(it);
            if (owned) {
                drawOwned(app, g, it, have, x + 250, y);
            }
            boolean full = it.kind == Item.Kind.INSTANT ? save.roostSeen == Merchants.ALL_SEEN : have >= it.max;
            int bw = 130, bx = x + rw - bw - 8;
            String label = full ? (it.isGear() ? "Max" : "Full") : save.price(it) + " gold";
            Ui.button(g, app.keyH, bx, y + 9, bw, rowH - 24, label, !full && save.canBuy(it), () -> {
                if (Shop.buy(world, save, it)) {
                    flash(it == Item.ROOST_CHART ? "This season's roosts are on your world map"
                            : it.displayName + (it.isGear() ? " rank " + save.count(it) + "!" : " x" + save.count(it)), 2);
                }
            });
            y += rowH;
        }
        if (pieces > 0) {
            for (Equipment.Kind k : Equipment.Kind.values()) {
                pieceRow(app, g, world, save, k, zone, px + 16, y, pw - 32, rowH);
                y += rowH;
            }
        }
        if (flash != null && System.nanoTime() / 1e9 < flashUntil) {
            Ui.textCentered(g, flash, sw / 2, y + 18, TextStyle.BODY_BOLD, Ui.GOLD);
        }
        Ui.keysHint(g, app.keyH, "Esc / " + Keybinds.first(Action.INTERACT) + ": leave", sw / 2, py + ph - 14);
    }

    /** What you have of an item: a gear's ranks, how many are carried, the roosts known. */
    private static void drawOwned(App app, Gfx g, Item it, int have, int x, int y) {
        if (it.isGear()) {
            for (int i = 0; i < it.max; i++) {
                g.setColor(i < have ? PIP_ON : PIP_OFF);
                g.fillRoundRect(x + i * 14, y + 10, 11, 11, 3, 3);
            }
            return;
        }
        String state = it.kind == Item.Kind.CONSUMABLE ? "Carried " + have + "/" + it.max + (app.keyH.touch ? "" : "   key " + Keybinds.first(slotAction(it.slot)))
                : SaveData.get().roostSeen == Merchants.ALL_SEEN ? "All roosts known" : "Once a season";
        Ui.text(g, state, x, y + 21, TextStyle.SMALL_BOLD, Ui.TEXT);
    }

    /** What zone z's piece does from level 0 to 20. */
    public static String pieceEffect(Equipment.Kind k, int z) {
        double lo = Equipment.armyBonus(z, 0), hi = Equipment.armyBonus(z, Equipment.MAX_LEVEL);
        if (k == Equipment.Kind.ARMOR) {
            return "Army: +" + range(lo, hi, "hp", "def") + ". Shaman: +" + range(Equipment.SHAMAN_ARMOR * lo, Equipment.SHAMAN_ARMOR * hi, "hp", "def");
        }
        Stats best = Equipment.staffStats(z, Equipment.MAX_LEVEL);
        return "Army: +" + range(lo, hi, "str", "pen") + ". Shaman, level " + Equipment.MAX_LEVEL + ": like "
                + strongest(z) + (Shown.is("show.shop_staff_damage", null) ? " (" + Stats.told(best.strength()) + ", pen " + Points.told(best.penetration()) + ")" : "");
    }

    /** "35-41% hp +4.3-5 def": what bonuses from lo to hi give. */
    private static String range(double lo, double hi, String share, String points) {
        return Math.round(100 * Equipment.shareOf(lo)) + "-" + Math.round(100 * Equipment.shareOf(hi)) + "% " + share + " +"
                + Points.told(Equipment.pointsOf(lo)) + "-" + Points.told(Equipment.pointsOf(hi)) + " " + points;
    }

    /** "a Mole": zone z's strongest species, whose tamed ones hit as hard as its staff at its last level. */
    static String strongest(int z) {
        AnimalType best = AnimalType.strongestOf(z);
        String name = best == null ? "creature" : best.displayName;
        return ("AEIOU".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name;
    }

    private static void pieceRow(App app, Gfx g, World world, SaveData save, Equipment.Kind k, int z, int x, int y, int rw, int rowH) {
        Equipment e = save.equipment;
        g.setColor(Ui.ROW_SEE);
        g.fillRoundRect(x, y, rw, rowH - 6, 8, 8);
        Ui.text(g, Equipment.name(k, z), x + 10, y + 22, TextStyle.BODY_BOLD, Rank.ofPiece(z).color());
        if (Shown.is("show.shop_effects", world)) {
            Ui.textFit(g, pieceEffect(k, z), x + 10, y + 41, rw - 146, TextStyle.SMALL, Ui.MUTED);
        }
        String state;
        if (e.zone(k) == z) {
            state = "Worn, level " + e.level(k) + "/" + Equipment.MAX_LEVEL;
        } else if (e.zone(k) > z) {
            state = "Yours is better (zone " + (e.zone(k) + 1) + ")";
        } else {
            state = e.has(k) ? "Wearing zone " + (e.zone(k) + 1) + "'s" : (k == Equipment.Kind.ARMOR ? "No armor yet" : "No staff yet");
        }
        if (Shown.is("show.shop_owned", world)) {
            Ui.text(g, state, x + 250, y + 21, TextStyle.SMALL_BOLD, Ui.TEXT);
        }
        int bw = 130, bx = x + rw - bw - 8, price = Equipment.buyPrice(z);
        boolean can = e.canBuy(k, z);
        Ui.button(g, app.keyH, bx, y + 9, bw, rowH - 24, can ? price + " gold" : "Owned", can && save.gold >= price, () -> {
            if (Shop.buyPiece(world, save, k, z)) {
                flash(Equipment.name(k, z) + "! Upgrade it at a camp hut", 2.5);
            }
        });
    }

    private static void flash(String text, double seconds) {
        flash = text;
        flashUntil = System.nanoTime() / 1e9 + seconds;
    }

    private static Action slotAction(int slot) {
        return switch (slot) {
            case 0 -> Action.ITEM_1;
            case 1 -> Action.ITEM_2;
            default -> Action.ITEM_3;
        };
    }
}
