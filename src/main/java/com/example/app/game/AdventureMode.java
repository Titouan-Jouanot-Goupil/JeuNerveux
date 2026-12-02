package com.example.app.game;

/** Adventure: explore the map, grow an army and defeat the bear. */
public class AdventureMode extends GameMode {

    private static final String MAP = "map2-sav1";

    // Max number of packs alive per type, pack size range
    private static final AnimalType[] TYPES = {AnimalType.MOUSE, AnimalType.RAT, AnimalType.RABBIT,
            AnimalType.CAT, AnimalType.DOG, AnimalType.FOX, AnimalType.WOLF, AnimalType.BEAR};
    private static final int[] MAX_PACKS = {10, 10, 10, 5, 5, 2, 2, 1};

    private final int[] alive = new int[TYPES.length];
    private double respawnTimer;

    @Override
    public void start() {
        w.gc.tileM.loadMap(MAP);
        w.spawnPlayer(w.ts * 7.5, w.ts * 5.8, 120, 14);
        SaveData save = SaveData.get();
        // Adventure heroes are permanent
        System.arraycopy(save.heroKills, 0, w.heroes.kills, 0, save.heroKills.length);
        System.arraycopy(save.heroDeployed, 0, w.heroes.deployed, 0, save.heroDeployed.length);
        w.applyUpgrades(save);
        w.heroes.spawnDeployed();
        for (int i = 0; i < TYPES.length; i++) {
            while (alive[i] < MAX_PACKS[i]) {
                if (!spawn(i)) {
                    break;
                }
            }
        }
    }

    private boolean spawn(int i) {
        int cols = w.gc.tileM.getMaxWorldCol();
        int rows = w.gc.tileM.getMaxWorldRow();
        if (!w.randomSpotIn(1, 1, cols - 2, rows - 2, w.ts * 10, w.tmp)) {
            return false;
        }
        AnimalType type = TYPES[i];
        int count = type == AnimalType.BEAR ? 1 : 3 + (int) (Math.random() * 3);
        w.spawnPack(type, w.tmp[0], w.tmp[1], count, 12);
        alive[i]++;
        return true;
    }

    @Override
    public void update(double dt) {
        // Count packs alive
        java.util.Arrays.fill(alive, 0);
        for (WildPack p : w.packs) {
            for (int i = 0; i < TYPES.length; i++) {
                if (TYPES[i] == p.type) {
                    alive[i]++;
                }
            }
        }
        respawnTimer -= dt;
        if (respawnTimer <= 0) {
            respawnTimer = 3;
            for (int i = 0; i < TYPES.length; i++) {
                if (alive[i] < MAX_PACKS[i]) {
                    spawn(i);
                    break;
                }
            }
        }

    }

    @Override
    public void onWildKilled(Unit victim, Unit killer) {
        if (victim.type == AnimalType.BEAR) {
            w.stats.bossesKilled++;
            w.addEssence(300);
            w.endRun(true, "Victory!");
        }
    }

    @Override
    public void onPlayerDeath() {
        w.endRun(false, "You died");
    }

    @Override
    public void onRunEnd(boolean victory) {
        SaveData save = SaveData.get();
        save.essence += w.stats.essence;
        save.totalEssence += w.stats.essence;
        System.arraycopy(w.heroes.kills, 0, save.heroKills, 0, save.heroKills.length);
        System.arraycopy(w.heroes.deployed, 0, save.heroDeployed, 0, save.heroDeployed.length);
        save.runs++;
        save.totalKills += w.stats.kills;
        if (victory) {
            save.victories++;
        }
        save.save();
    }

    @Override
    public GameMode freshCopy() {
        return new AdventureMode();
    }

    @Override
    public String name() {
        return "Adventure";
    }
}
