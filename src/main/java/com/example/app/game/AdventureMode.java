package com.example.app.game;

import com.example.app.ui.Gui;
import com.example.app.world.WorldInfo;
import com.example.app.world.WorldStore;

import java.awt.*;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * Adventure: a streamed world of zones. Each zone's boss guards the gates to the next one.
 * Only the area around the shaman is alive (see {@link OpenWorldSpawner}).
 * A boss's first defeat opens its gates for good (and its waystone); the boss itself comes back 5 minutes after each
 * defeat, so it can be fought again for its hero. Beating the Ember Dragon wins the cycle: the run goes on, and the
 * next (harder) cycle starts when the run ends.
 */
public class AdventureMode extends GameMode implements OpenWorldSpawner.Rules {

    /** Spawn table of each zone (creatures.csv, weighted). */
    private static final List<AnimalType>[] ZONE_POOLS = zonePools();
    private static final double BOSS_LEASH_TILES = 7;
    public static final double SHAMAN_HP = 100, SHAMAN_DMG = 12;
    /** No elite pack in the first quarter of a zone's road (its entrance), where the shaman arrives. */
    public static final double ELITE_MIN_PROGRESS = 0.25;
    /** Roaming packs keep out of this radius around the start and the run's waystone. */
    public static final double SAFE_TILES = 12;
    private double runStartX, runStartY;

    private WorldInfo info;
    private OpenWorldSpawner spawner;
    private int playerZone = -1;
    private int startZone;
    /** Spawn choice: species within this many rungs of the road target, gaussian weight of this spread. */
    public static final double SPAWN_RUNG_RANGE = 2.5, SPAWN_RUNG_SPREAD = 0.7;
    private RoadProgress road;
    private double bannerTimer;
    private String bannerTitle, bannerSub;
    /** Seconds between automatic saves of the run in progress (a crash or a closed window keeps it). */
    public static final double AUTOSAVE = 60;
    private double autosaveTimer = AUTOSAVE;
    private double unsavedPlayTime;
    private int fogCellX = Integer.MIN_VALUE, fogCellY;

    @SuppressWarnings("unchecked")
    private static List<AnimalType>[] zonePools() {
        List<AnimalType>[] pools = new List[10];
        for (int z = 0; z < pools.length; z++) {
            pools[z] = AnimalType.ofZone(z);
        }
        return pools;
    }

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
            info = WorldStore.ensureWorld();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot build the adventure world", e);
        }
        w.gc.tileM.loadWorld(info);
        road = RoadProgress.load(info);
        w.enemyMul = 1 + 0.5 * save.cycle;
        w.rewardMul = 1 + 0.25 * save.cycle;
        // Fog of war of this save: known species and explored map
        w.discovered = save.discovered;
        w.tamed = save.tamed;
        w.fog = save.fog(info);
        save.lastPlayed = System.currentTimeMillis();

        boolean resumed = save.run != null;
        if (resumed) {
            resume(save, save.run);
        } else {
            startFresh(save);
        }

        boolean openAll = Boolean.getBoolean("jn.openGates");
        for (int z = 0; z < info.zones; z++) {
            if (openAll || (z < save.bossDefeated.length && save.bossDefeated[z])) {
                w.gc.tileM.openZoneGates(z);
            }
        }
        spawner = new OpenWorldSpawner(w, info, this);
        // Defeated bosses come back 5 minutes into a new run (or when the saved run's timer ends)
        for (int z = 0; z < info.zones; z++) {
            boolean beaten = z < save.bossDefeated.length && save.bossDefeated[z];
            double left = resumed ? (z < save.run.respawn.length ? save.run.respawn[z] : 0)
                    : (beaten ? OpenWorldSpawner.BOSS_RESPAWN : 0);
            spawner.respawnAt[z] = w.stats.time + left;
        }
        revealAround();
    }

    /** Continue a run kept by "Save and quit" (or by the autosave). */
    private void resume(SaveData save, SaveData.RunState r) {
        w.spawnPlayer(r.x, r.y, SHAMAN_HP, SHAMAN_DMG);
        startZone = Math.max(0, zoneAt(r.x, r.y));
        w.level = r.level;
        w.xp = r.xp;
        w.stats.level = r.level;
        w.essenceEarned = r.essence;
        w.stats.essence = (int) r.essence;
        w.stats.time = r.time;
        w.stats.kills = r.kills;
        w.stats.captures = r.captures;
        w.stats.maxArmy = r.maxArmy;
        w.stats.bossesKilled = r.bossesKilled;
        w.stats.heroesUnlocked = r.heroesUnlocked;
        System.arraycopy(save.heroKills, 0, w.heroes.kills, 0, save.heroKills.length);
        System.arraycopy(save.heroDeployed, 0, w.heroes.deployed, 0, save.heroDeployed.length);
        // Upgrades as bought, but the saved army replaces the starting companions
        int[] ranks = save.upgrades.clone();
        ranks[Upgrade.COMPANIONS.ordinal()] = 0;
        w.applyUpgrades(ranks);
        for (SaveData.Minion m : r.minions) {
            w.restoreMinion(m);
        }
        w.player.hp = Math.max(1, w.player.maxHp * Math.min(1, r.hpRatio));
        w.heroes.spawnDeployed();
        playerZone = startZone;
        save.zoneSeen[startZone] = true;
        banner("Welcome back", info.names[startZone], 3);
        System.out.println("[RESUME] level " + r.level + ", " + r.minions.size() + " creatures, zone " + startZone + ", tile "
                + (int) (r.x / w.ts) + "," + (int) (r.y / w.ts) + ", explored cells " + w.fog.exploredCells());
    }

    /** A new run, at the start or at the chosen waystone. */
    private void startFresh(SaveData save) {
        // Waystones: a run can start at the entrance of any zone whose previous boss is defeated
        startZone = save.startZone(info.zones);
        double sx = info.startCol * w.ts + w.ts / 2.0;
        double sy = info.startRow * w.ts + w.ts * 0.8;
        int[] entrance = startZone > 0 ? entrance(startZone) : null;
        if (entrance != null) {
            System.out.println("[WAYSTONE] zone " + startZone + " (" + info.names[startZone] + ") gate " + java.util.Arrays.toString(info.gate[startZone - 1]) + " -> tile " + entrance[0] + "," + entrance[1] + " zoneAt=" + w.gc.tileM.zoneAt(entrance[0], entrance[1]));
            sx = entrance[0] * w.ts + w.ts / 2.0;
            sy = entrance[1] * w.ts + w.ts * 0.8;
        }
        runStartX = sx;
        runStartY = sy;
        w.spawnPlayer(sx, sy, SHAMAN_HP, SHAMAN_DMG);
        if (startZone > 0) {
            // Start at the level expected when entering that zone
            w.level = Progression.entryLevel(tier(startZone));
            w.refreshPlayerStats();
            w.updateArmyCap();
            w.player.hp = w.player.maxHp;
        }

        // Adventure heroes are permanent
        System.arraycopy(save.heroKills, 0, w.heroes.kills, 0, save.heroKills.length);
        System.arraycopy(save.heroDeployed, 0, w.heroes.deployed, 0, save.heroDeployed.length);
        w.companionZone = startZone > 0 ? tier(startZone) : 0;
        w.applyUpgrades(save);
        w.heroes.spawnDeployed();
        if (startZone > 0) {
            // The army expected at that zone's entrance: full, with the strongest species of the zone before
            for (int i = 0; i < World.MAX_ARMY && !w.army.isFull(); i++) {
                w.addStartingMinion(w.companionType());
            }
            banner("Waystone", info.names[startZone], 3);
            playerZone = startZone;
            save.zoneSeen[startZone] = true;
        }
    }

    /** Fog of war: the map around the shaman becomes known. */
    private void revealAround() {
        if (w.fog == null || w.player == null) {
            return;
        }
        double tx = w.player.x / w.ts, ty = w.player.y / w.ts;
        int cx = (int) Math.floor(tx / 2), cy = (int) Math.floor(ty / 2);
        if (cx != fogCellX || cy != fogCellY) {
            fogCellX = cx;
            fogCellY = cy;
            w.fog.reveal(tx, ty, FogMap.VISION);
        }
    }

    // ------------------------------------------------------------------ SAVE

    @Override
    public boolean canSaveRun() {
        return true;
    }

    @Override
    public boolean banksEssence() {
        return true;
    }

    @Override
    public boolean announcesDiscoveries() {
        return true;
    }

    /** Keep the run in progress in the save slot ("Save and quit", autosave, window closed). */
    @Override
    public void saveRun() {
        if (w.player == null || w.player.dead || w.ending) {
            return;
        }
        SaveData save = SaveData.get();
        SaveData.RunState r = new SaveData.RunState();
        r.x = w.player.x;
        r.y = w.player.y;
        r.hpRatio = w.player.hp / w.player.maxHp;
        r.level = w.level;
        r.xp = w.xp;
        r.essence = w.essenceEarned;
        r.time = w.stats.time;
        r.kills = w.stats.kills;
        r.captures = w.stats.captures;
        r.maxArmy = w.stats.maxArmy;
        r.bossesKilled = w.stats.bossesKilled;
        r.heroesUnlocked = w.stats.heroesUnlocked;
        for (Unit m : w.army.minions) {
            if (!m.dead && m.type != null) {
                r.minions.add(new SaveData.Minion(m.type, false, m.px / (double) w.ts, m.baseMaxHp, m.baseDmg,
                        m.atkInterval, m.speed, m.hp / m.maxHp));
            }
        }
        for (int z = 0; z < info.zones && z < r.respawn.length; z++) {
            r.respawn[z] = spawner.respawnLeft(z);
        }
        save.run = r;
        System.arraycopy(w.heroes.kills, 0, save.heroKills, 0, save.heroKills.length);
        System.arraycopy(w.heroes.deployed, 0, save.heroDeployed, 0, save.heroDeployed.length);
        flushPlayTime(save);
        save.save();
    }

    private void flushPlayTime(SaveData save) {
        save.playTime += unsavedPlayTime;
        unsavedPlayTime = 0;
        save.lastPlayed = System.currentTimeMillis();
    }

    /** Walkable tile of zone z close to the gate it is entered from (the previous zone's gate). */
    private int[] entrance(int z) {
        int[] g = info.gate[z - 1];
        if (g == null) {
            return null;
        }
        var tm = w.gc.tileM;
        for (int r = 6; r <= 20; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != r) {
                        continue;
                    }
                    int c = g[0] + dx, row = g[1] + dy;
                    if (tm.zoneAt(c, row) == z && !tm.isSolidTile(c, row) && !tm.isSolidTile(c, row - 1)
                            && !tm.isSolidTile(c + 1, row) && !tm.isSolidTile(c - 1, row)) {
                        return new int[]{c, row};
                    }
                }
            }
        }
        return null;
    }

    /** Creature tier (creatures.csv zone 0..9) of a world zone: worlds with more or fewer zones are stretched. */
    @Override
    public int creatureTier() {
        return playerZone >= 0 ? tier(playerZone) : 0;
    }

    public int tier(int zone) {
        return Progression.tierOf(zone, info.zones);
    }

    /** Boss of a world zone: the Ember Dragon always guards the last zone. */
    public AnimalType bossOf(int zone) {
        int last = AdventureLayout.BOSSES.length - 1;
        return zone >= info.zones - 1 ? AdventureLayout.BOSSES[last] : AdventureLayout.BOSSES[Math.min(last - 1, tier(zone))];
    }

    public int startZone() {
        return startZone;
    }

    // ------------------------------------------------------------------ SPAWN RULES

    @Override
    public int packSize(AnimalType t) {
        return t.packSize();
    }

    /**
     * Species of a new pack: the zone gets harder along its road. The target rung goes from the zone's weakest
     * species (where the road enters) to its strongest (at the boss); species near that rung are picked with a
     * gaussian weight (times their spawn weight), so neighbouring rungs show up too.
     */
    @Override
    public AnimalType pickType(int zone, int col, int row) {
        int t = tier(zone);
        // Elites: about 1 pack in 25 by day, 1 in 12.5 at night, anywhere in the zone but near its entrance
        double p = road != null ? road.progress(zone, col, row) : 0.5;
        if (p >= ELITE_MIN_PROGRESS && Math.random() < w.eliteChance()) {
            AnimalType elite = AnimalType.pickWeighted(AnimalType.elitesOf(t));
            if (elite != null) {
                System.out.printf("[ELITE] zone %d: a pack of %s at tile %d,%d%n", zone, elite.id, col, row);
                return elite;
            }
        }
        double target = Progression.baseRung(t) + p * (Progression.zoneSize(t) - 1);
        return AnimalType.pickNear(ZONE_POOLS[t], target, SPAWN_RUNG_RANGE, SPAWN_RUNG_SPREAD);
    }

    @Override
    public Unit spawnBoss(int zone, double x, double y) {
        AnimalType boss = bossOf(zone);
        WildPack pack = w.spawnPack(boss, x, y, 1, BOSS_LEASH_TILES);
        pack.zone = zone;
        Unit u = pack.members.getFirst();
        // Escorts: creatures the boss commands (capturable)
        AnimalType escort = boss.summonType() != null ? boss.summonType() : boss.baseType();
        if (escort != null && !escort.boss) {
            w.addToPack(pack, escort, 3);
        }
        return u;
    }

    @Override
    public void onNightChange(boolean night) {
        if (night) {
            banner("Night falls", "Elites roam twice as often until dawn", 4);
        } else {
            banner("Day breaks", "Elites back to 1 pack in 25", 3);
        }
    }

    private static final boolean INFIGHTING = !"false".equals(System.getProperty("jn.infight"));

    /** Wild species fight each other's roaming packs (-Djn.infight=false to test without). */
    @Override
    public boolean wildInfighting() {
        return INFIGHTING;
    }

    /** Roaming packs do not walk into the area around the world's start and the run's waystone. */
    @Override
    public boolean isSafeArea(double x, double y) {
        double r = SAFE_TILES * w.ts;
        return Math.hypot(x - (info.startCol * w.ts + w.ts / 2.0), y - (info.startRow * w.ts + w.ts * 0.8)) < r
                || (runStartX != 0 && Math.hypot(x - runStartX, y - runStartY) < r);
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
                SaveData.get().zoneSeen[Math.min(zone, 15)] = true;
                banner(info.names[zone], "Danger " + "*".repeat(Math.min(10, zone + 1)), 3);
            }
            revealAround();
            unsavedPlayTime += dt;
            autosaveTimer -= dt;
            if (autosaveTimer <= 0 && !w.ending) {
                autosaveTimer = AUTOSAVE;
                saveRun();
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
            return;      // not a guard of this world (should not happen)
        }
        w.stats.bossesKilled++;
        spawner.onBossKilled(zone);
        SaveData save = SaveData.get();
        boolean first = zone < save.bossDefeated.length && !save.bossDefeated[zone];
        System.out.printf("[BOSS] zone %d: %s defeated (%s), back in %.0f s, hero kills %d%n", zone, victim.type.id,
                first ? "first time" : "again", OpenWorldSpawner.BOSS_RESPAWN, w.heroes.kills[victim.type.ordinal()]);
        if (!first) {
            // Fought again for its hero: rewards, hero kill and tamed copy, nothing else changes
            w.effects.text(victim.x, victim.y - victim.px, victim.type.displayName + " defeated again!", Gui.GOLD, Effects.LARGE, 3);
            return;
        }
        save.bossDefeated[zone] = true;
        // The next run starts at the new waystone (the camp can pick an earlier one)
        save.waystone = Math.min(info.zones - 1, zone + 1);
        w.effects.text(victim.x, victim.y - victim.px, victim.type.displayName + " defeated!", Gui.GOLD, Effects.LARGE, 3);
        if (zone == info.zones - 1) {
            // The cycle is won; the run goes on and the next cycle starts when it ends
            w.addEssence(300);
            save.cycleWon = true;
            banner("Victory!", "Cycle " + (save.cycle + 2) + " starts when this run ends (pause menu)", 6);
        } else {
            w.gc.tileM.openZoneGates(zone);
            banner("The way is open!", "Onward to " + info.names[zone + 1], 4);
            int[] g = info.gate[zone];
            if (g != null) {
                w.effects.ring(g[0] * w.ts, g[1] * w.ts, 10, w.ts * 4, Gui.GOLD, 1.0);
            }
        }
        save.save();
    }

    /** After a victory over the Ember Dragon: end this run now (the next cycle starts). */
    public boolean canEndCycle() {
        return SaveData.get().cycleWon && !w.ending;
    }

    public void endCycleRun() {
        w.endRun(true, "Victory!");
    }

    @Override
    public void onPlayerDeath() {
        w.endRun(false, "You died");
    }

    @Override
    public void onRunEnd(boolean victory) {
        SaveData save = SaveData.get();
        save.run = null;          // the run is over: nothing to resume
        flushPlayTime(save);
        save.essence += w.stats.essence;
        save.totalEssence += w.stats.essence;
        System.arraycopy(w.heroes.kills, 0, save.heroKills, 0, save.heroKills.length);
        System.arraycopy(w.heroes.deployed, 0, save.heroDeployed, 0, save.heroDeployed.length);
        save.runs++;
        save.totalKills += w.stats.kills;
        if (save.cycleWon) {
            // The Ember Dragon fell during this run: the next cycle is harder and starts from the meadow
            save.cycleWon = false;
            save.victories++;
            save.cycle++;
            java.util.Arrays.fill(save.bossDefeated, false);
            save.waystone = 0;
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
                Gui.textCentered(g2, w.nameOf(b.type), bx + bw / 2, by + 12, Gui.BODY_BOLD, new Color(255, 140, 120));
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
        int ly = Hud.belowPanel(w);
        if (save.cycleWon) {
            Gui.text(g2, "Victory! Cycle " + (save.cycle + 2) + " starts when this run ends", 16, ly + 38, Gui.SMALL_BOLD, Gui.GOLD);
        }
        if (save.cycle > 0) {
            Gui.text(g2, "Cycle " + (save.cycle + 1) + "  (enemies +" + (int) Math.round((w.enemyMul - 1) * 100) + "%)", 16, ly + 20, Gui.SMALL_BOLD, new Color(255, 120, 90));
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
