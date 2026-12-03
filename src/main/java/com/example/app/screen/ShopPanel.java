package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.Item;
import com.example.app.game.Merchants;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.ui.Gui;

import java.awt.*;

/**
 * A merchant flock's shop (Adventure): its items, their price in gold, what is carried or the rank owned, and Buy
 * buttons. The game is paused while it is open. Gear applies at once (the army and heroes are rescaled).
 */
public final class ShopPanel {

    private static final Color ROW = new Color(36, 42, 58, 220);
    private static final Color PIP_ON = new Color(255, 205, 80);
    private static final Color PIP_OFF = new Color(70, 70, 82);
    private static String flash;
    private static double flashUntil;

    private ShopPanel() {
    }

    public static void draw(GameCanvas gc, Graphics2D g2, World world, int flock) {
        SaveData save = SaveData.get();
        int sw = gc.screenWidth, sh = gc.screenHeight;
        Gui.dim(g2, sw, sh, 150);
        java.util.List<Item> items = new java.util.ArrayList<>();
        for (Item it : Item.values()) {
            if (it.flock == flock) {
                items.add(it);
            }
        }
        int rowH = 58, pw = 640, ph = 128 + items.size() * rowH + 44;
        int px = (sw - pw) / 2, py = Math.max(10, (sh - ph) / 2);
        Gui.panel(g2, px, py, pw, ph);
        Gui.text(g2, "The " + Merchants.NAMES[flock], px + 20, py + 38, Gui.H1, Merchants.COLORS[flock]);
        Gui.text(g2, "They sell " + Merchants.WARES[flock] + " for gold. Gear is kept for good.", px + 22, py + 62, Gui.SMALL, Gui.MUTED);
        Gui.textRight(g2, "Gold  " + (int) save.gold, px + pw - 20, py + 38, Gui.H2, Gui.GOLD);

        int y = py + 78;
        for (Item it : items) {
            int x = px + 16, rw = pw - 32;
            g2.setColor(ROW);
            g2.fillRoundRect(x, y, rw, rowH - 6, 8, 8);
            Gui.text(g2, it.displayName, x + 10, y + 22, Gui.BODY_BOLD, Gui.TEXT);
            Gui.text(g2, it.description, x + 10, y + 42, Gui.SMALL, Gui.MUTED);
            int have = save.count(it);
            String state;
            if (it.isGear()) {
                int pipX = x + 250, step = 14;
                for (int i = 0; i < it.max; i++) {
                    g2.setColor(i < have ? PIP_ON : PIP_OFF);
                    g2.fillRoundRect(pipX + i * step, y + 10, 11, 11, 3, 3);
                }
                state = null;
            } else if (it.kind == Item.Kind.CONSUMABLE) {
                state = "Carried " + have + "/" + it.max + "   key " + Keybinds.first(slotAction(it.slot));
            } else {
                state = save.roostSeen == 7 ? "All roosts known" : "Once a season";
            }
            if (state != null) {
                Gui.text(g2, state, x + 250, y + 21, Gui.SMALL_BOLD, Gui.TEXT);
            }
            boolean full = it.kind == Item.Kind.INSTANT ? save.roostSeen == 7 : have >= it.max;
            int bw = 130, bx = x + rw - bw - 8;
            String label = full ? (it.isGear() ? "Max" : "Full") : save.price(it) + " gold";
            if (Gui.button(gc, g2, bx, y + 9, bw, rowH - 24, label, !full && save.canBuy(it))) {
                buy(world, save, it);
            }
            y += rowH;
        }
        if (flash != null && System.nanoTime() / 1e9 < flashUntil) {
            Gui.textCentered(g2, flash, sw / 2, y + 18, Gui.BODY_BOLD, Gui.GOLD);
        }
        Gui.textCentered(g2, "Esc / " + Keybinds.first(Keybinds.Action.INTERACT) + ": leave", sw / 2, py + ph - 14, Gui.SMALL, Gui.MUTED);
    }

    private static Keybinds.Action slotAction(int slot) {
        return switch (slot) {
            case 0 -> Keybinds.Action.ITEM_1;
            case 1 -> Keybinds.Action.ITEM_2;
            default -> Keybinds.Action.ITEM_3;
        };
    }

    private static void buy(World world, SaveData save, Item it) {
        int price = save.price(it);
        if (!save.buy(it)) {
            return;
        }
        if (it == Item.ROOST_CHART) {
            save.roostSeen = 7;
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
