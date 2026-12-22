package com.example.app.game;

/** What the shaman camp and a camp hut sell: ranks for Spirit Essence, levels of the armor and staff worn for gold. */
public final class Camp {

    private Camp() {
    }

    /**
     * Buys the next rank of u; false when it cannot be paid. {@code run}: the run in progress, at a camp hut (its essence is
     * spent first and the rank applies at once, Companions from the next run); null in the camp between runs.
     */
    public static boolean buyRank(SaveData save, Upgrade u, World run) {
        int rank = save.rank(u);
        if (!canBuyRank(save, u, run)) {
            return false;
        }
        if (run != null) {
            run.spendRunEssence(save, u.cost(rank));
        }
        save.buy(u);
        if (run != null) {
            run.applyBoughtRank(save.upgrades, u, rank);
            run.mode.saveRun();
        }
        return true;
    }

    public static boolean canBuyRank(SaveData save, Upgrade u, World run) {
        int rank = save.rank(u), essence = run != null ? run.essenceAtHut(save) : save.essence;
        return rank < u.maxRank && essence >= u.cost(rank);
    }

    /** The next level of the piece worn; false when there is none or not enough gold. */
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
        System.out.printf("[CAMP] %s %s level %d for %d gold (%d gold left)%n", k, Equipment.name(k, e.zone(k)), e.level(k),
                price, (int) save.gold);
        return true;
    }
}
