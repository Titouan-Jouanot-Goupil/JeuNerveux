package com.example.app.game;

/** What the merchant birds sell for gold: items, and the armor and staff of the zone they roost in. */
public final class Shop {

    private Shop() {
    }

    /** Buys one of this item; false when there is no room for it or not enough gold. */
    public static boolean buy(World world, SaveData save, Item it) {
        int price = save.price(it);
        if (!save.buy(it)) {
            return false;
        }
        if (it == Item.ROOST_CHART) {
            save.roostSeen = Merchants.ALL_SEEN;
        } else if (it.isGear()) {
            world.applyGear(save.items);
        }
        save.save();
        System.out.printf("[SHOP] bought %s for %d gold (now %d, %d gold left)%n", it.name(), price, save.count(it), (int) save.gold);
        return true;
    }

    /** Buys zone z's piece of this kind, worn at once at level 0; false when it cannot. */
    public static boolean buyPiece(World world, SaveData save, Equipment.Kind k, int z) {
        int price = Equipment.buyPrice(z);
        if (!save.equipment.canBuy(k, z) || save.gold < price) {
            return false;
        }
        save.gold -= price;
        save.equipment.buy(k, z);
        world.applyGear(save.items);
        save.save();
        System.out.printf("[SHOP] bought %s %s (zone %d) for %d gold (%d gold left)%n", k, Equipment.name(k, z), z + 1, price,
                (int) save.gold);
        return true;
    }
}
