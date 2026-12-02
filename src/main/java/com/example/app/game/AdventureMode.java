package com.example.app.game;

import com.example.app.ui.Gui;
import com.example.app.world.WorldInfo;
import com.example.app.world.WorldStore;

import java.awt.*;
import java.io.IOException;
import java.io.UncheckedIOException;

import static com.example.app.game.AnimalType.*;

/**
 * Adventure: a streamed world of zones. Each zone's boss guards the gates to the next one.
 * Only the area around the shaman is alive (see {@link OpenWorldSpawner}).
 * Defeated bosses stay defeated between runs; beating the last boss wins and starts a harder cycle.
 */
public class AdventureMode extends GameMode implements OpenWorldSpawner.Rules {

    private static final AnimalType[][] ZONE_TYPES = {
            {MOUSE, RAT, RABBIT},
            {CAT, FOX, BOAR},
            {DOG, WOLF, DEER, SNAKE},
            {BEAR, WOLF}};
    private static final int[][] ZONE_WEIGHTS = {{4, 3, 3}, {3, 3, 2}, {3, 3, 2, 2}, {2, 1}};
    private static final String[] BIOMES = {"meadow", "forest", "peaks", "den"};
    private static final double BOSS_LEASH_TILES = 7;
    public static final double SHAMAN_HP = 100, SHAMAN_DMG = 12;

    private WorldInfo info;
    private OpenWorldSpawner spawner;
    private int playerZone = -1;
    private double bannerTimer;
    private String bannerTitle, bannerSub;

    public WorldInfo info() {
        return info;
    }

    /** Zone under a world position (-1 = none). */
    public int zoneAt(double x, double y) {
        return w.gc.tileM.zoneAt((int) (x / w.ts), (int) (y / w.ts));
    }

    @Override
    public void start() {
        SaveData save = SaveData.get();
        try {
            info = WorldStore.ensureClassic(AdventureLayout.MAP, BIOMES);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot build the adventure world", e);
        }
        w.gc.tileM.loadWorld(info);
        w.enemyMul = 1 + 0.5 * save.cycle;
        w.rewardMul = 1 + 0.25 * save.cycle;

        double sx = info.startCol * w.ts + w.ts / 2.0;
        double sy = info.startRow * w.ts + w.ts * 0.8;
        w.spawnPlayer(sx, sy, SHAMAN_HP, SHAMAN_DMG);

        // Adventure heroes are permanent
        System.arraycopy(save.heroKills, 0, w.heroes.kills, 0, save.heroKills.length);
        System.arraycopy(save.heroDeployed, 0, w.heroes.deployed, 0, save.heroDeployed.length);
        w.applyUpgrades(save);
        w.heroes.spawnDeployed();

        boolean openAll = Boolean.getBoolean("jn.openGates");
        for (int z = 0; z < info.zones; z++) {
            if (openAll || (z < save.bossDefeated.length && save.bossDefeated[z])) {
                w.gc.tileM.openZoneGates(z);
            }
        }
        spawner = new OpenWorldSpawner(w, info, this, save.bossDefeated);
    }

    // ------------------------------------------------------------------ SPAWN RULES

    @Override
    public int packSize(AnimalType t) {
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

    @Override
    public AnimalType pickType(int zone) {
        int z = Math.min(zone, ZONE_TYPES.length - 1);
        int total = 0;
        for (int wgt : ZONE_WEIGHTS[z]) {
            total += wgt;
        }
        int roll = (int) (Math.random() * total);
        for (int i = 0; i < ZONE_TYPES[z].length; i++) {
            roll -= ZONE_WEIGHTS[z][i];
            if (roll < 0) {
                return ZONE_TYPES[z][i];
            }
        }
        return ZONE_TYPES[z][0];
    }

    @Override
    public Unit spawnBoss(int zone, double x, double y) {
        AnimalType boss = AdventureLayout.BOSSES[Math.min(zone, AdventureLayout.BOSSES.length - 1)];
        WildPack pack = w.spawnPack(boss, x, y, 1, BOSS_LEASH_TILES);
        pack.zone = zone;
        Unit u = pack.members.getFirst();
        // Escorts (normal animals of the same pack, capturable)
        switch (zone) {
            case 0 -> w.addToPack(pack, RAT, 4);
            case 1 -> w.addToPack(pack, FOX, 3);
            case 2 -> w.addToPack(pack, WOLF, 4);
            default -> w.addToPack(pack, BEAR, 2);
        }
        return u;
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
        if (w.player != null && !w.player.dead) {
            int zone = zoneAt(w.player.x, w.player.y);
            if (zone >= 0 && zone != playerZone) {
                playerZone = zone;
                banner(info.names[zone], "Danger " + "*".repeat(Math.min(10, zone + 1)), 3);
            }
        }
        spawner.update(dt);
    }

    @Override
    public void onWildKilled(Unit victim, Unit killer) {
        if (!victim.boss) {
            return;
        }
        int zone = spawner.zoneOfBoss(victim);
        if (zone < 0) {
            zone = victim.pack != null ? victim.pack.zone : -1;
        }
        if (zone < 0) {
            return;
        }
        w.stats.bossesKilled++;
        spawner.bosses[zone] = null;
        SaveData save = SaveData.get();
        if (zone < save.bossDefeated.length) {
            save.bossDefeated[zone] = true;
        }
        save.save();
        w.effects.text(victim.x, victim.y - victim.px, victim.type.displayName + " defeated!", Gui.GOLD, Effects.LARGE, 3);
        if (zone == info.zones - 1) {
            w.addEssence(300);
            w.endRun(true, "Victory!");
        } else {
            w.gc.tileM.openZoneGates(zone);
            banner("The way is open!", "Onward to " + info.names[zone + 1], 4);
            int[] g = info.gate[zone];
            if (g != null) {
                w.effects.ring(g[0] * w.ts, g[1] * w.ts, 10, w.ts * 4, Gui.GOLD, 1.0);
            }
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
        for (Unit b : spawner.bosses) {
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
