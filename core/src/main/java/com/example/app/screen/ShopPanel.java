package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Equipment;
import com.example.app.game.Shown;
import com.example.app.game.Item;
import com.example.app.game.Merchants;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;


/**
 * A merchant flock's shop (Adventure): its items, their price in gold, what is carried or the rank owned, and Buy
 * buttons, then the armor and staff of the zone it roosts in (4.20.62, {@link Equipment}). The game is paused while it is
 * open. Gear applies at once (the army and heroes are rescaled).
 */
public final class ShopPanel {

    private static final Rgb PIP_ON = Rgb.of(255, 205, 80);
    private static final Rgb PIP_OFF = Rgb.of(70, 70, 82);
    private static String flash;
    private static double flashUntil;

    private ShopPanel() {
    }

    public static void draw(App gc, Gfx g, World world, int flock) {
        SaveData save = SaveData.get();
        int sw = gc.screenWidth, sh = gc.screenHeight;
        java.util.List<Item> items = new java.util.ArrayList<>();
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
        Ui.text(g, "The " + Merchants.NAMES[flock], px + 20, py + 38, TextStyle.H1, Merchants.COLORS[flock]);
        String wares = items.isEmpty() ? "They sell" : "They sell " + Merchants.WARES[flock] + " and";
        Ui.textFit(g, wares + " the armor and staff of the zone they roost in, for gold. Gear is kept for good.", px + 22, py + 62,
                pw - 44, TextStyle.SMALL, Ui.MUTED);
        Ui.textRight(g, "Gold  " + (int) save.gold, px + pw - 20, py + 38, TextStyle.H2, Ui.GOLD);

        int y = py + 78;
        for (Item it : items) {
            int x = px + 16, rw = pw - 32;
            g.setColor(Ui.ROW_SEE);
            g.fillRoundRect(x, y, rw, rowH - 6, 8, 8);
            Ui.text(g, it.displayName, x + 10, y + 22, TextStyle.BODY_BOLD, Ui.TEXT);
            Ui.text(g, it.description, x + 10, y + 42, TextStyle.SMALL, Ui.MUTED);
            int have = save.count(it);
            String state;
            if (it.isGear()) {
                int pipX = x + 250, step = 14;
                for (int i = 0; i < it.max; i++) {
                    g.setColor(i < have ? PIP_ON : PIP_OFF);
                    g.fillRoundRect(pipX + i * step, y + 10, 11, 11, 3, 3);
                }
                state = null;
            } else if (it.kind == Item.Kind.CONSUMABLE) {
                state = "Carried " + have + "/" + it.max + "   key " + Keybinds.first(slotAction(it.slot));
            } else {
                state = save.roostSeen == Merchants.ALL_SEEN ? "All roosts known" : "Once a season";
            }
            if (state != null) {
                Ui.text(g, state, x + 250, y + 21, TextStyle.SMALL_BOLD, Ui.TEXT);
            }
            boolean full = it.kind == Item.Kind.INSTANT ? save.roostSeen == Merchants.ALL_SEEN : have >= it.max;
            int bw = 130, bx = x + rw - bw - 8;
            String label = full ? (it.isGear() ? "Max" : "Full") : save.price(it) + " gold";
            if (Ui.button(g, gc.keyH, bx, y + 9, bw, rowH - 24, label, !full && save.canBuy(it))) {
                buy(world, save, it);
            }
            y += rowH;
        }
        if (pieces > 0) {
            for (Equipment.Kind k : Equipment.Kind.values()) {
                pieceRow(gc, g, world, save, k, zone, px + 16, y, pw - 32, rowH);
                y += rowH;
            }
        }
        if (flash != null && System.nanoTime() / 1e9 < flashUntil) {
            Ui.textCentered(g, flash, sw / 2, y + 18, TextStyle.BODY_BOLD, Ui.GOLD);
        }
        Ui.textCentered(g, "Esc / " + Keybinds.first(Action.INTERACT) + ": leave", sw / 2, py + ph - 14, TextStyle.SMALL, Ui.MUTED);
    }

    /** What zone z's piece does from level 0 to 20, without any health or damage number (UI-10, UI-11; F10 shows them). */
    public static String pieceEffect(Equipment.Kind k, int z) {
        int lo = (int) Math.round(100 * Equipment.armyBonus(z, 0)), hi = (int) Math.round(100 * Equipment.armyBonus(z, Equipment.MAX_LEVEL));
        if (k == Equipment.Kind.ARMOR) {
            return "Shaman +" + Math.round(Equipment.SHAMAN_ARMOR * lo) + "-" + Math.round(Equipment.SHAMAN_ARMOR * hi)
                    + "% health, army and heroes +" + lo + "-" + hi + "%";
        }
        AnimalType best = AnimalType.strongestOf(z);
        String name = best == null ? "creature" : best.displayName;
        String hit = "at level " + Equipment.MAX_LEVEL + " the shaman hits like " + ("AEIOU".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name
                + (Shown.is("show.shop_staff_damage", null) ? " (" + Text.num(Equipment.staffDamage(z, Equipment.MAX_LEVEL)) + ")" : "");
        return "Army and heroes +" + lo + "-" + hi + "% damage; " + hit;
    }

    private static void pieceRow(App gc, Gfx g, World world, SaveData save, Equipment.Kind k, int z, int x, int y, int rw, int rowH) {
        Equipment e = save.equipment;
        g.setColor(Ui.ROW_SEE);
        g.fillRoundRect(x, y, rw, rowH - 6, 8, 8);
        Ui.text(g, Equipment.name(k, z), x + 10, y + 22, TextStyle.BODY_BOLD, Ui.TEXT);
        Ui.text(g, Ui.fit(g, pieceEffect(k, z), TextStyle.SMALL, rw - 146), x + 10, y + 42, TextStyle.SMALL, Ui.MUTED);
        String state;
        if (e.zone(k) == z) {
            state = "Worn, level " + e.level(k) + "/" + Equipment.MAX_LEVEL;
        } else if (e.zone(k) > z) {
            state = "Yours is better (zone " + (e.zone(k) + 1) + ")";
        } else {
            state = e.has(k) ? "Wearing zone " + (e.zone(k) + 1) + "'s" : (k == Equipment.Kind.ARMOR ? "No armor yet" : "No staff yet");
        }
        Ui.text(g, state, x + 250, y + 21, TextStyle.SMALL_BOLD, Ui.TEXT);
        int bw = 130, bx = x + rw - bw - 8, price = Equipment.buyPrice(z);
        boolean can = e.canBuy(k, z);
        if (Ui.button(g, gc.keyH, bx, y + 9, bw, rowH - 24, can ? price + " gold" : "Owned", can && save.gold >= price) && buyPiece(world, save, k, z)) {
            flash = Equipment.name(k, z) + "! Upgrade it at a camp hut";
            flashUntil = System.nanoTime() / 1e9 + 2.5;
        }
    }

    /** Buys zone z's piece of this kind for gold (false when it cannot): worn at once, level 0. */
    public static boolean buyPiece(World world, SaveData save, Equipment.Kind k, int z) {
        int price = Equipment.buyPrice(z);
        if (!save.equipment.canBuy(k, z) || save.gold < price) {
            return false;
        }
        save.gold -= price;
        save.equipment.buy(k, z);
        world.applyGear(save.items);
        save.save();
        System.out.printf("[SHOP] bought %s %s (zone %d) for %d gold (%d gold left)%n", k, Equipment.name(k, z), z + 1, price, (int) save.gold);
        return true;
    }

    private static Action slotAction(int slot) {
        return switch (slot) {
            case 0 -> Action.ITEM_1;
            case 1 -> Action.ITEM_2;
            default -> Action.ITEM_3;
        };
    }

    private static void buy(World world, SaveData save, Item it) {
        int price = save.price(it);
        if (!save.buy(it)) {
            return;
        }
        if (it == Item.ROOST_CHART) {
            save.roostSeen = Merchants.ALL_SEEN;
            flash = "This season's roosts are on your world map";
        } else if (it.isGear()) {
            world.applyGear(save.items);
            flash = it.displayName + " rank " + save.count(it) + "!";
        } else {
            flash = it.displayName + " x" + save.count(it);
        }
        flashUntil = System.nanoTime() / 1e9 + 2;
        save.save();
        System.out.printf("[SHOP] bought %s for %d gold (now %d, %d gold left)%n", it.name(), price, save.count(it), (int) save.gold);
    }
}
