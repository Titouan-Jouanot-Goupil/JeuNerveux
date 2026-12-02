package com.example.app.game;

import com.example.app.tile.Tiles;
import com.example.app.ui.Gui;

import java.awt.*;

import static com.example.app.game.AnimalType.*;

/**
 * Adventure: four zones from the meadow to the bear den. Each zone's boss guards the gate to the next one.
 * Defeated bosses stay defeated between runs; beating the Great Bear wins and starts a harder cycle.
 */
public class AdventureMode extends GameMode {

    private static final AnimalType[][] ZONE_TYPES = {
            {MOUSE, RAT, RABBIT},
            {CAT, FOX, BOAR},
            {DOG, WOLF, DEER, SNAKE},
            {BEAR, WOLF}};
    private static final int[][] ZONE_WEIGHTS = {{4, 3, 3}, {3, 3, 2}, {3, 3, 2, 2}, {2, 1}};
    private static final int[] MAX_PACKS = {16, 14, 14, 9};
    private static final double LEASH_TILES = 10;
    private static final double BOSS_LEASH_TILES = 7;
    private static final int[] DANGER = {1, 2, 3, 4};

    private final Unit[] bosses = new Unit[AdventureLayout.ZONES];
    private final int[] packCount = new int[AdventureLayout.ZONES];
    private double spawnTimer;
    private int playerZone = -1;
    private double bannerTimer;
    private String bannerTitle, bannerSub;

    @Override
    public void start() {
        SaveData save = SaveData.get();
        w.gc.tileM.loadMap(AdventureLayout.MAP);
        w.enemyMul = 1 + 0.5 * save.cycle;
        w.rewardMul = 1 + 0.25 * save.cycle;

        double sx = AdventureLayout.START_COL * w.ts + w.ts / 2.0;
        double sy = AdventureLayout.START_ROW * w.ts + w.ts * 0.8;
        w.spawnPlayer(sx, sy, 120, 14);

        // Adventure heroes are permanent
        System.arraycopy(save.heroKills, 0, w.heroes.kills, 0, save.heroKills.length);
        System.arraycopy(save.heroDeployed, 0, w.heroes.deployed, 0, save.heroDeployed.length);
        w.applyUpgrades(save);
        w.heroes.spawnDeployed();

        for (int z = 0; z < AdventureLayout.ZONES; z++) {
            if (save.bossDefeated[z]) {
                openGate(z, false);
            } else {
                spawnBoss(z);
            }
            for (int i = 0; i < MAX_PACKS[z]; i++) {
                spawnPack(z);
            }
        }
    }

    // ------------------------------------------------------------------ SPAWNING

    private static int packSize(AnimalType t) {
        int min, max;
        switch (t) {
            case MOUSE, RAT, WOLF -> { min = 3; max = 5; }
            case RABBIT, CAT, FOX -> { min = 2; max = 4; }
            case DOG -> { min = 3; max = 4; }
            case BOAR, DEER -> { min = 2; max = 3; }
            case SNAKE -> { min = 1; max = 3; }
            case BEAR -> { min = 1; max = 2; }
            default -> { min = 1; max = 1; }
        }
        return min + (int) (Math.random() * (max - min + 1));
    }

    private AnimalType pickType(int zone) {
        int total = 0;
        for (int wgt : ZONE_WEIGHTS[zone]) {
            total += wgt;
        }
        int roll = (int) (Math.random() * total);
        for (int i = 0; i < ZONE_TYPES[zone].length; i++) {
            roll -= ZONE_WEIGHTS[zone][i];
            if (roll < 0) {
                return ZONE_TYPES[zone][i];
            }
        }
        return ZONE_TYPES[zone][0];
    }

    private void spawnPack(int zone) {
        int c0 = AdventureLayout.ZONE_START[zone] + 1;
        int c1 = AdventureLayout.ZONE_END[zone] - 1;
        for (int attempt = 0; attempt < 6; attempt++) {
            if (!w.randomSpotIn(c0, 1, c1, AdventureLayout.ROWS - 2, w.ts * 12, w.tmp)) {
                return;
            }
            // Keep the boss arena and the starting clearing free
            int[] b = AdventureLayout.BOSS_TILE[zone];
            double bx = b[0] * w.ts, by = b[1] * w.ts;
            double startX = AdventureLayout.START_COL * w.ts, startY = AdventureLayout.START_ROW * w.ts;
            if (Math.hypot(w.tmp[0] - bx, w.tmp[1] - by) < w.ts * 9 || Math.hypot(w.tmp[0] - startX, w.tmp[1] - startY) < w.ts * 8) {
                continue;
            }
            if (w.isOnScreen(w.tmp[0], w.tmp[1], w.ts * 2)) {
                continue;
            }
            AnimalType type = pickType(zone);
            WildPack pack = w.spawnPack(type, w.tmp[0], w.tmp[1], packSize(type), LEASH_TILES);
            pack.zone = zone;
            return;
        }
    }

    private void spawnBoss(int zone) {
        int[] b = AdventureLayout.BOSS_TILE[zone];
        AnimalType boss = AdventureLayout.BOSSES[zone];
        double x = b[0] * w.ts + w.ts / 2.0, y = b[1] * w.ts + w.ts * 0.8;
        WildPack pack = w.spawnPack(boss, x, y, 1, BOSS_LEASH_TILES);
        pack.zone = zone;
        bosses[zone] = pack.members.getFirst();
        // Escorts (normal animals of the same pack, capturable)
        switch (zone) {
            case 0 -> w.addToPack(pack, RAT, 4);
            case 1 -> w.addToPack(pack, FOX, 3);
            case 2 -> w.addToPack(pack, WOLF, 4);
            default -> w.addToPack(pack, BEAR, 2);
        }
    }

    /** Remove the gate east of a zone (boss defeated). */
    private void openGate(int zone, boolean announce) {
        if (zone >= AdventureLayout.ZONES - 1) {
            return;
        }
        int col = AdventureLayout.DIVIDER[zone];
        for (int r = AdventureLayout.GATE_ROW0; r <= AdventureLayout.GATE_ROW1; r++) {
            w.gc.tileM.setTile(col, r, 2, Tiles.EMPTY);
        }
        if (announce) {
            banner("The way is open!", "Onward to " + AdventureLayout.ZONE_NAMES[zone + 1], 4);
            double gx = col * w.ts, gy = (AdventureLayout.GATE_ROW0 + AdventureLayout.GATE_ROW1) / 2.0 * w.ts;
            w.effects.ring(gx, gy, 10, w.ts * 4, Gui.GOLD, 1.0);
        }
    }

    private void banner(String title, String sub, double seconds) {
        bannerTitle = title;
        bannerSub = sub;
        bannerTimer = seconds;
    }

    // ------------------------------------------------------------------ UPDATE

    @Override
    public void update(double dt) {
        bannerTimer -= dt;

        // Zone banner when entering a new zone
        if (w.player != null && !w.player.dead) {
            int zone = AdventureLayout.zoneOfCol((int) (w.player.x / w.ts));
            if (zone != playerZone) {
                playerZone = zone;
                String stars = "*".repeat(DANGER[zone]);
                banner(AdventureLayout.ZONE_NAMES[zone], "Danger " + stars, 3);
            }
        }

        // Refill zones (one pack per second, never on screen)
        spawnTimer -= dt;
        if (spawnTimer <= 0) {
            spawnTimer = 1.0;
            java.util.Arrays.fill(packCount, 0);
            for (WildPack p : w.packs) {
                if (!p.type.boss && p.zone >= 0 && p.zone < packCount.length) {
                    packCount[p.zone]++;
                }
            }
            for (int z = 0; z < AdventureLayout.ZONES; z++) {
                if (packCount[z] < MAX_PACKS[z]) {
                    spawnPack(z);
                    break;
                }
            }
        }
    }

    @Override
    public void onWildKilled(Unit victim, Unit killer) {
        if (!victim.boss) {
            return;
        }
        w.stats.bossesKilled++;
        int zone = victim.type.zone;
        bosses[zone] = null;
        SaveData save = SaveData.get();
        save.bossDefeated[zone] = true;
        save.save();
        w.effects.text(victim.x, victim.y - victim.px, victim.type.displayName + " defeated!", Gui.GOLD, Effects.LARGE, 3);
        if (zone == AdventureLayout.ZONES - 1) {
            w.addEssence(300);
            w.endRun(true, "Victory!");
        } else {
            openGate(zone, true);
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
            save.cycle++;
            java.util.Arrays.fill(save.bossDefeated, false);
        }
        save.save();
    }

    // ------------------------------------------------------------------ HUD

    @Override
    public void drawHud(Graphics2D g2) {
        int cx = w.gc.screenWidth / 2;

        // Boss health bar when a boss is close or fighting
        for (Unit b : bosses) {
            if (b != null && !b.dead && w.player != null
                    && (b.distanceTo(w.player) < w.ts * 11 || (b.pack != null && b.pack.aggro))) {
                int bx = 274, bw = w.gc.screenWidth - bx - 22, by = 18;
                Gui.panel(g2, bx - 10, by - 6, bw + 20, 44);
                Gui.textCentered(g2, b.type.displayName, bx + bw / 2, by + 12, Gui.BODY_BOLD, new Color(255, 140, 120));
                Gui.bar(g2, bx, by + 18, bw, 12, b.hpRatio(), new Color(200, 40, 40), new Color(50, 15, 15, 220));
                break;
            }
        }

        if (bannerTimer > 0 && bannerTitle != null) {
            float alpha = (float) Math.min(1, bannerTimer);
            Composite old = g2.getComposite();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            Gui.textCentered(g2, bannerTitle, cx, 130, Gui.H1, Gui.GOLD);
            Gui.textCentered(g2, bannerSub, cx, 158, Gui.BODY_BOLD, Gui.TEXT);
            g2.setComposite(old);
        }

        SaveData save = SaveData.get();
        if (save.cycle > 0) {
            Gui.text(g2, "Cycle " + (save.cycle + 1) + "  (enemies +" + (int) Math.round((w.enemyMul - 1) * 100) + "%)", 16, 134, Gui.SMALL_BOLD, new Color(255, 120, 90));
        }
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
