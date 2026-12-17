package com.example.app.game;

import com.example.app.ui.AwtColor;
import com.example.app.core.Palette;
import com.example.app.core.Rgb;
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
    private BossCall bossCall;
    private int playerZone = -1;
    private int startZone;
    /** Spawn choice: species within this many species of the road target, gaussian weight of this spread (x the zone's mean step in rungs, 4.16.0). */
    public static final double SPAWN_RUNG_RANGE = 2.5, SPAWN_RUNG_SPREAD = 0.7;
    private RoadProgress road;
    private double bannerTimer;
    private String bannerTitle, bannerSub;
    /** Seconds between automatic saves of the run in progress (a crash or a closed window keeps it). */
    public static final double AUTOSAVE = 60;
    private double autosaveTimer = AUTOSAVE;
    private double unsavedPlayTime;
    private int fogCellX = Integer.MIN_VALUE, fogCellY;
    private Merchants merchants;
    private Phoenix phoenix;
    /** Debug: -Djn.feathers gives Wind Feathers and starts on the coast next to an islet (autopilot mode fly). */
    /** Debug: -Djn.phoenix=near starts on the phoenix's islet; =fly on the coast, the phoenix taking off soon. */
    private static final String PHOENIX_DEBUG = System.getProperty("jn.phoenix", "");
    private int debugIslet = -1;
    /** Islet the autopilot flies to (-Djn.feathers). */
    public int flyIslet = -1;
    private final Weather weather = new Weather();
    private long seasonShown = -1;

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
        merchants = new Merchants(w, info);
        merchants.update(0, save.calendar);      // the flocks start at their roosts
        phoenix = new Phoenix(w, info);
        w.mistral = new Mistral(w, info.cols / 2.0, info.rows / 2.0);
        seasonShown = Weather.seasonIndex(save.calendar);
        int debugGold = Integer.getInteger("jn.gold", 0);
        if (save.gold < debugGold) {
            save.gold = debugGold;     // debug: -Djn.gold=<n> fills the wallet up to n
        }
        w.enemyMul = 1 + 0.5 * save.cycle;
        w.rewardMul = 1 + 0.25 * save.cycle;
        // Fog of war of this save: known species and explored map
        w.discovered = save.discovered;
        w.tamed = save.tamed;
        w.fog = save.fog(info);
        save.lastPlayed = System.currentTimeMillis();

        // Side gates belong to one world: a new world picture closes them (and moves a saved run to its waystone)
        boolean worldChanged = !info.layoutHash.equals(save.gatesWorld);
        if (worldChanged) {
            java.util.Arrays.fill(save.sideGateOpen, false);
            save.gatesWorld = info.layoutHash;
            if (save.run != null) {
                double[] spot = waystoneSpot(save.startZone(info.zones));
                save.run.x = spot[0];
                save.run.y = spot[1];
                java.util.Arrays.fill(save.run.guardRespawn, 0);
                java.util.Arrays.fill(save.run.eliteRespawn, 0);
                System.out.println("[RESUME] the world changed: the run goes on from its waystone");
            }
            save.save();
        }
        boolean resumed = save.run != null;
        if (resumed) {
            resume(save, save.run);
        } else {
            startFresh(save);
        }

        w.equipment = save.equipment;      // 4.20.62: the shop and the hut change the save's armor and staff
        w.applyGear(save.items);
        if (com.example.app.debug.DebugFlags.feathers) {
            int[] ranks = save.items.clone();
            ranks[Item.WIND_FEATHERS.ordinal()] = 1;
            w.applyGear(ranks);
        }
        if (save.gearRefund > 0) {
            w.event("The army gear left the shop: " + save.gearRefund + " gold given back", Palette.GOLD);
            save.gearRefund = 0;
        }
        if (resumed) {
            phoenix.start(save.run.phoenixRespawn, save.run.phoenixIslet);
        } else {
            phoenix.start(0, debugIslet);
            if (PHOENIX_DEBUG.equals("fly") && debugIslet >= 0) {
                phoenix.perchNow(debugIslet, 6);
            }
        }

        boolean openAll = com.example.app.debug.DebugFlags.openGates;
        for (int z = 0; z < info.zones; z++) {
            if (openAll || (z < save.bossDefeated.length && save.bossDefeated[z])) {
                w.gc.tileM.openZoneGates(z);
            }
        }
        for (WorldInfo.Gate g : info.sideGates()) {
            if (openAll || (g.id < save.sideGateOpen.length && save.sideGateOpen[g.id])) {
                w.gc.tileM.openGate(g.id);
            }
        }
        refreshHuts();
        spawner = new OpenWorldSpawner(w, info, this);
        // Defeated bosses come back 5 minutes into a new run (or when the saved run's timer ends)
        for (int z = 0; z < info.zones; z++) {
            boolean beaten = z < save.bossDefeated.length && save.bossDefeated[z];
            double left = resumed ? (z < save.run.respawn.length ? save.run.respawn[z] : 0)
                    : (beaten ? com.example.app.debug.DebugFlags.bossRespawn : 0);
            spawner.respawnAt[z] = w.stats.time + left;
        }
        for (int k = 0; k < spawner.sideGates.size(); k++) {
            int id = spawner.sideGates.get(k).id;
            boolean open = id < save.sideGateOpen.length && save.sideGateOpen[id];
            double left = resumed ? (id < save.run.guardRespawn.length ? save.run.guardRespawn[id] : 0)
                    : (open ? com.example.app.debug.DebugFlags.bossRespawn : 0);
            spawner.guardRespawnAt[k] = w.stats.time + left;
        }
        // Elite spots (4.17.0): their elites stand there at the start of every run; a saved run keeps the timers
        for (int s = 0; s < spawner.eliteSpots.size(); s++) {
            spawner.spotEliteRespawnAt[s] = w.stats.time + (resumed && s < save.run.eliteRespawn.length ? save.run.eliteRespawn[s] : 0);
        }
        bossCall = new BossCall(w, this, info, spawner);
        initBots(save);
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
        List<SaveData.Minion> back = r.minions;
        if (back.size() > w.army.cap) { // a save from before the limit of 20 (4.20.47): the strongest stay
            back = back.stream().sorted(java.util.Comparator.comparingDouble(
                    (SaveData.Minion m) -> -Progression.power(m.baseHp(), m.baseDmg() / m.atkInterval()))).limit(w.army.cap).toList();
            System.out.println("[RESUME] army of " + r.minions.size() + " cut to its " + back.size() + " strongest");
        }
        for (SaveData.Minion m : back) {
            w.restoreMinion(m);
        }
        w.player.hp = Math.max(1, w.player.maxHp * Math.min(1, r.hpRatio));
        w.heroes.spawnDeployed();
        playerZone = startZone;
        save.zoneSeen[startZone] = true;
        banner("Welcome back", info.names[startZone], 3);
        System.out.println("[RESUME] level " + r.level + ", " + back.size() + " creatures, zone " + startZone + ", tile "
                + (int) (r.x / w.ts) + "," + (int) (r.y / w.ts) + ", explored cells " + w.fog.exploredCells());
    }

    /** A new run, at the start or at the chosen waystone. */
    private void startFresh(SaveData save) {
        // Waystones: a run can start at the entrance of any zone whose previous boss is defeated
        startZone = save.startZone(info.zones);
        double[] spot = waystoneSpot(startZone);
        double sx = spot[0], sy = spot[1];
        WorldInfo.Gate debugGate = info.gateById(Integer.getInteger("jn.startGuard", -1));
        if (debugGate != null && debugGate.guard != null) {
            // Debug: -Djn.startGuard=<gate id> starts the run a few tiles from that side gate's mini boss
            int[] t = walkableNear(debugGate.guard[0], debugGate.guard[1], debugGate.a, 6);
            if (t != null) {
                sx = t[0] * w.ts + w.ts / 2.0;
                sy = t[1] * w.ts + w.ts * 0.8;
            }
        }
        int debugRoost = Integer.getInteger("jn.startRoost", -1);
        if (debugRoost >= 0 && debugRoost < Merchants.FLOCKS) {
            // Debug: -Djn.startRoost=<flock> starts the run a few tiles from that flock's roost of this season
            int[] r = merchants.roostOf(debugRoost, Weather.seasonIndex(save.calendar));
            int[] t = r == null ? null : walkableNear(r[2], r[3], r[0], 5);
            if (t != null) {
                sx = t[0] * w.ts + w.ts / 2.0;
                sy = t[1] * w.ts + w.ts * 0.8;
                System.out.printf("[MERCHANT] debug start near the %s (zone %d, roost %d,%d)%n", Merchants.NAMES[debugRoost], r[0] + 1, r[2], r[3]);
            }
        }
        if ((com.example.app.debug.DebugFlags.feathers || !PHOENIX_DEBUG.isEmpty()) && !info.islands.isEmpty()) {
            // Debug: the islet closest to the start; on it (phoenix near) or on the coast facing it
            int best = 0;
            for (int i = 1; i < info.islands.size(); i++) {
                int[] a = info.islands.get(i), b = info.islands.get(best);
                if (Math.hypot(a[0] - sx / w.ts, a[1] - sy / w.ts) < Math.hypot(b[0] - sx / w.ts, b[1] - sy / w.ts)) {
                    best = i;
                }
            }
            debugIslet = best;
            flyIslet = best;
            int[] s = info.islands.get(best);
            int[] t = PHOENIX_DEBUG.equals("near") ? walkableNear(s[0], s[1], -1, 5) : coastFacing(s);
            if (t != null) {
                sx = t[0] * w.ts + w.ts / 2.0;
                sy = t[1] * w.ts + w.ts * 0.8;
                System.out.printf("[DEBUG] start at tile %d,%d by islet %d (%d,%d r %d)%n", t[0], t[1], best, s[0], s[1], s[2]);
            }
        }
        runStartX = sx;
        runStartY = sy;
        w.spawnPlayer(sx, sy, SHAMAN_HP, SHAMAN_DMG);
        // Start at the level the shaman had (4.14.0: a death keeps it), or the one expected when entering that zone
        int entry = startZone > 0 ? Progression.entryLevel(tier(startZone)) : 1;
        w.level = Math.max(save.level, entry);
        w.xp = save.level >= entry ? save.xp : 0;
        w.stats.level = w.level;
        if (w.level > 1) {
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
            // 4.20.57 (the user, #20 "don't make shaman start with full army when zone > 1", decision 3 of 2026-12-07): only
            // the Companions (above: the zone before's strongest species); walk back to the zone before to farm a full army.
            // A full army of them, the one expected at that zone's entrance, from 4.13.1 to 4.20.55.
            banner("Waystone", info.names[startZone], 3);
            playerZone = startZone;
            save.zoneSeen[startZone] = true;
        }
    }

    /** Where a run starts at the waystone of zone z (the world's start for zone 0). */
    private double[] waystoneSpot(int z) {
        int[] entrance = z > 0 ? entrance(z) : null;
        if (entrance != null) {
            System.out.println("[WAYSTONE] zone " + z + " (" + info.names[z] + ") gate " + java.util.Arrays.toString(info.gate[z - 1]) + " -> tile " + entrance[0] + "," + entrance[1] + " zoneAt=" + w.gc.tileM.zoneAt(entrance[0], entrance[1]));
            return new double[]{entrance[0] * w.ts + w.ts / 2.0, entrance[1] * w.ts + w.ts * 0.8};
        }
        return new double[]{info.startCol * w.ts + w.ts / 2.0, info.startRow * w.ts + w.ts * 0.8};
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
            w.fog.glimpse(tx, ty, FogMap.GLIMPSE);     // the see-through fog (4.20.15, #25)
        }
    }

    // ------------------------------------------------------------------ CAMP HUTS

    /** Camp huts (pixels, the door's spot): the world's start and every waystone opened. */
    private final List<double[]> huts = new java.util.ArrayList<>();

    public List<double[]> huts() {
        return huts;
    }

    /** A hut beside the world's start and beside each opened waystone (a zone whose previous boss is defeated). */
    private void refreshHuts() {
        huts.clear();
        SaveData save = SaveData.get();
        addHut(info.startCol, info.startRow, w.gc.tileM.zoneAt(info.startCol, info.startRow));
        for (int z = 1; z < info.zones; z++) {
            if (z - 1 < save.bossDefeated.length && save.bossDefeated[z - 1]) {
                int[] e = entrance(z);
                if (e != null) {
                    addHut(e[0], e[1], z);
                }
            }
        }
    }

    /** The hut stands a few tiles up and left of where the shaman arrives, on open ground of the same zone. */
    private void addHut(int col, int row, int zone) {
        int[] t = walkableNear(col - 2, row - 2, zone, 0);
        if (t == null) {
            t = new int[]{col, row};
        }
        huts.add(new double[]{t[0] * w.ts + w.ts / 2.0, t[1] * w.ts + w.ts * 0.9});
    }

    /** Distance in tiles from the shaman to the nearest hut (infinite with no shaman or hut). */
    public double nearestHutTiles() {
        double best = Double.POSITIVE_INFINITY;
        if (w.player != null) {
            for (double[] h : huts) {
                best = Math.min(best, Math.hypot(w.player.x - h[0], w.player.y - h[1]) / w.ts);
            }
        }
        return best;
    }

    /** The shaman stands at a camp hut: heroes are changed and camp upgrades bought there (4.20.13, #12). */
    public boolean atCampHut() {
        return nearestHutTiles() <= CampHut.REACH_TILES;
    }

    /** Heroes are deployed and recalled at a camp hut only. */
    @Override
    public boolean canChangeHeroes() {
        return atCampHut();
    }

    @Override
    public String heroChangeHint() {
        double d = nearestHutTiles();
        return canChangeHeroes() ? "At the camp hut: click to deploy / recall."
                : "Heroes are changed at a camp hut (the start or an opened waystone)" + (Double.isInfinite(d) ? "." : ": the nearest is " + (int) Math.round(d) + " tiles away.");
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

    @Override
    public boolean hasEconomy() {
        return true;
    }

    /** Gold goes straight to the save's wallet (kept when the shaman falls; written by the autosave). */
    @Override
    public void onGold(double amount) {
        SaveData save = SaveData.get();
        save.gold += amount;
        save.totalGold += amount;
    }

    public Merchants merchants() {
        return merchants;
    }

    public Phoenix phoenix() {
        return phoenix;
    }

    @Override
    public void addEndLines(List<String[]> lines) {
        lines.add(new String[]{"Gold earned", String.valueOf((int) w.stats.gold)});
    }

    private SpotShrines shrines;

    @Override
    public void drawGround(Graphics2D g2, int camX, int camY) {
        // Little structures around the elite spots, mini bosses and bosses (4.20.16, #27)
        if (shrines == null && w.gc.tileM.isStreamed()) {
            shrines = new SpotShrines(w.gc.tileM.regions.info, w.ts);
        }
        if (shrines != null) {
            bossCall.drawGround(g2, camX, camY);
            shrines.draw(g2, w, camX, camY);
        }
        for (double[] h : huts) {
            if (w.isOnScreen(h[0], h[1] - w.ts, w.ts * 3)) {
                CampHut.draw(g2, (int) h[0] - camX, (int) h[1] - camY, w.time);
            }
        }
        merchants.drawGround(g2, camX, camY);
        phoenix.drawGround(g2, camX, camY);
    }

    @Override
    public void drawWeather(Graphics2D g2, int camX, int camY) {
        weather.drawUnder(g2, w.gc.screenWidth, w.gc.screenHeight);
    }

    @Override
    public void drawSky(Graphics2D g2, int camX, int camY) {
        w.mistral.draw(g2, camX, camY, w.darkness());
        weather.drawOver(g2, w.darkness());
        merchants.drawSky(g2, camX, camY);
        phoenix.drawSky(g2, camX, camY);
    }

    // ------------------------------------------------------------------ BOT SHAMANS (4.3.0)

    /** Loads the 3 bot shamans of the save, or creates them (level 1 at the start); gates they opened stay open. */
    /** Full reality (4.11.0, chosen at new game): rival shamans are always live units, never played on paper. */
    public boolean botsAlwaysReal;

    private void initBots(SaveData save) {
        w.bots.clear();
        botsAlwaysReal = Boolean.parseBoolean(save.bots.getProperty("bots.alwaysReal", "false").trim());
        if (!com.example.app.debug.DebugFlags.bots) {
            return;
        }
        java.util.Random rnd = com.example.app.debug.DevSeed.random();     // new Random(), or seeded with -Djn.seed (4.20.58)
        List<com.example.app.game.bots.Personality> pick = new java.util.ArrayList<>();
        String forced = System.getProperty("jn.botPersonalities");
        for (String s : (forced != null ? forced : save.bots.getProperty("bots.personalities", "")).toUpperCase().split(",")) {
            com.example.app.game.bots.Personality p = com.example.app.game.bots.Personality.byName(s, null);
            if (p != null && !pick.contains(p)) {
                pick.add(p);
            }
        }
        // How many rivals: chosen at new game (0 to 5, one per personality, 4.7.0); older saves have 3
        int count;
        if (forced != null) {
            count = pick.size();
        } else {
            try {
                count = Integer.parseInt(save.bots.getProperty("bots.count", String.valueOf(com.example.app.game.bots.BotShaman.DEFAULT_COUNT)).trim());
            } catch (NumberFormatException e) {
                count = com.example.app.game.bots.BotShaman.DEFAULT_COUNT;
            }
        }
        count = Math.max(0, Math.min(com.example.app.game.bots.BotShaman.MAX, count));
        List<com.example.app.game.bots.Personality> rest = new java.util.ArrayList<>(List.of(com.example.app.game.bots.Personality.values()));
        rest.removeAll(pick);
        java.util.Collections.shuffle(rest, rnd);
        pick.addAll(rest);
        // How far a new rival may first appear: chosen at new game (1 to 9, 4.10.0); older saves zone 5
        int maxStart = com.example.app.game.bots.BotShaman.DEFAULT_MAX_START_ZONE;
        try {
            maxStart = Integer.parseInt(save.bots.getProperty("bots.maxStartZone", String.valueOf(maxStart)).trim());
        } catch (NumberFormatException e) {
            // keep the default
        }
        maxStart = Math.max(1, Math.min(com.example.app.game.bots.BotShaman.MAX_START_ZONE, maxStart));
        String[] names = com.example.app.game.bots.BotShaman.pickNames(rnd, count);
        for (int i = 0; i < count; i++) {
            com.example.app.game.bots.BotShaman b = com.example.app.game.bots.BotShaman.load(w, this, i, save.bots);
            if (b == null) {
                b = com.example.app.game.bots.BotShaman.create(w, this, i, pick.get(i), rnd, maxStart);
                b.name = names[i];
                System.out.printf("[BOT] %s (%s) first appears in zone %d at tile %d,%d (start %d,%d), level %d, %d heroes, army %d%n", b.name, b.personality.displayName,
                        b.zone + 1, (int) (b.x / w.ts), (int) (b.y / w.ts), info.startCol, info.startRow, b.level, b.deployed.size(), b.stored.size());
                b.save(save.bots);
            }
            w.bots.add(b);
            for (int z = 0; z < info.zones - 1; z++) {
                if (b.bossBeaten[z]) {
                    w.gc.tileM.openZoneGates(z);
                }
            }
            System.out.println("[BOT] " + b.summary());
        }
    }

    private void saveBots(SaveData save) {
        for (com.example.app.game.bots.BotShaman b : w.bots) {
            b.save(save.bots);
        }
    }

    /** A bot beat the boss of zone z for the first time: its gates open for everyone (the world is shared). */
    public void openZoneGatesShared(int z, String who) {
        if (z >= info.zones - 1) {
            return;
        }
        SaveData save = SaveData.get();
        if (z < save.bossDefeated.length && save.bossDefeated[z]) {
            return;
        }
        w.gc.tileM.openZoneGates(z);
        banner(who + " opened the way", "The gates to " + info.names[z + 1] + " are open", 4);
    }

    /**
     * A bot beat the mini boss of a side gate: it opens for everyone and stays open (side gates are shared). 4.20.40 (the user,
     * #41: "after i died the door was closed again"): kept in the save, it was open for the run only.
     */
    private void openSideGateShared(WorldInfo.Gate gate) {
        w.gc.tileM.openGate(gate.id);
        SaveData save = SaveData.get();
        if (!gate.lair && gate.id < save.sideGateOpen.length && !save.sideGateOpen[gate.id]) {
            save.sideGateOpen[gate.id] = true;
            save.save();
            System.out.printf("[GUARD] gate %d (zones %d-%d) opened by a rival: it stays open%n", gate.id, gate.a, gate.b);
        }
    }

    @Override
    public void onWildKilledByBot(Unit victim, com.example.app.game.bots.BotShaman bot) {
        if (phoenix.isUnit(victim)) {
            phoenix.onKilled(victim);
            Achievements.unlock(w, Achievements.Id.PHOENIX);
            banner(bot.name + " felled the Ashborn Phoenix", "It will rise again on another islet", 4);
            return;
        }
        if (onSpotEliteKilled(victim, bot.name)) {
            bot.spotEliteLater(victim.type, OpenWorldSpawner.respawnSeconds());
            return;
        }
        if (!victim.boss) {
            return;
        }
        int guard = spawner.guardIndexOf(victim);
        if (guard >= 0) {
            spawner.onGuardKilled(guard);
            openSideGateShared(spawner.sideGates.get(guard));
            bot.onMiniDefeated();
            return;
        }
        int zone = spawner.zoneOfBoss(victim);
        if (zone >= 0) {
            spawner.onBossKilled(zone);
            bot.onBossDefeated(zone);
        }
    }

    /** A guard that hunger led to its death: nobody beat it, it comes back at its spot like any other (5 minutes). */
    @Override
    public void onWildKilledByWild(Unit victim) {
        if (phoenix.isUnit(victim)) {
            phoenix.onKilled(victim);
        } else if (!onSpotEliteKilled(victim, "another species") && victim.boss) {
            int guard = spawner.guardIndexOf(victim), zone = spawner.zoneOfBoss(victim);
            if (guard >= 0) {
                spawner.onGuardKilled(guard);
            } else if (zone >= 0) {
                spawner.onBossKilled(zone);
            }
        }
    }

    // ------------------------------------------------------------------ DEBUG PANEL (F12)

    /** Every beaten boss and side gate mini boss comes back now. */
    public void debugRespawnAll() {
        java.util.Arrays.fill(spawner.respawnAt, Math.min(w.stats.time, 0));
        java.util.Arrays.fill(spawner.guardRespawnAt, Math.min(w.stats.time, 0));
        java.util.Arrays.fill(spawner.spotEliteRespawnAt, Math.min(w.stats.time, 0));
        System.out.println("[DEBUG] bosses, mini bosses and spot elites respawn now");
    }

    /** Opens every zone and side gate for this run (the save is not changed). */
    public void debugOpenGates() {
        for (int z = 0; z < info.zones; z++) {
            w.gc.tileM.openZoneGates(z);
        }
        for (WorldInfo.Gate g : info.sideGates()) {
            w.gc.tileM.openGate(g.id);
        }
        System.out.println("[DEBUG] every gate open for this run");
    }

    /** Jumps the calendar to the start of the next season. */
    public void debugNextSeason() {
        SaveData save = SaveData.get();
        save.calendar += Weather.leftInSeason(save.calendar) + 1;
        System.out.println("[DEBUG] season: " + Weather.NAMES[season()]);
    }

    /** Spawns the boss of a zone a few tiles from the shaman. */
    public Unit debugSpawnBoss(int zone) {
        return spawnBoss(zone, w.player.x + w.ts * 6, w.player.y);
    }

    /** Spawns the first side gate mini boss whose zone is that of the type (or any) next to the shaman. */
    public Unit debugSpawnGuard(int zone) {
        for (WorldInfo.Gate g : info.sideGates()) {
            if (g.a == zone || zone < 0) {
                return spawnGuard(g, w.player.x + w.ts * 6, w.player.y);
            }
        }
        return null;
    }

    /** Season of the calendar (0 spring .. 3 winter). */
    public int season() {
        return Weather.seasonOf(SaveData.get().calendar);
    }

    /** Keep the run in progress in the save slot ("Save and quit", autosave, window closed). */
    @Override
    public void saveRun() {
        if (w.player == null || w.player.dead || w.ending) {
            return;
        }
        SaveData save = SaveData.get();
        saveBots(save);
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
        for (int k = 0; k < spawner.sideGates.size(); k++) {
            int id = spawner.sideGates.get(k).id;
            if (id < r.guardRespawn.length) {
                r.guardRespawn[id] = spawner.guardRespawnLeft(k);
            }
        }
        for (int s = 0; s < spawner.eliteSpots.size() && s < r.eliteRespawn.length; s++) {
            r.eliteRespawn[s] = spawner.spotEliteRespawnLeft(s);
        }
        r.phoenixRespawn = phoenix.respawnLeft();
        r.phoenixIslet = phoenix.islet();
        save.run = r;
        System.arraycopy(w.heroes.kills, 0, save.heroKills, 0, save.heroKills.length);
        System.arraycopy(w.heroes.deployed, 0, save.heroDeployed, 0, save.heroDeployed.length);
        flushPlayTime(save);
        save.save();
    }

    /** Time played in this save, this run included (seconds; 4.20.49, the user, #44: shown in the pause menu). */
    public double totalPlayTime() {
        return SaveData.get().playTime + unsavedPlayTime;
    }

    private void flushPlayTime(SaveData save) {
        save.playTime += unsavedPlayTime;
        unsavedPlayTime = 0;
        save.lastPlayed = System.currentTimeMillis();
    }

    /** A walkable tile of zone z at least minR tiles from (col, row), the closest found, or null. */
    private int[] walkableNear(int col, int row, int z, int minR) {
        var tm = w.gc.tileM;
        for (int r = minR; r <= minR + 20; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != r) {
                        continue;
                    }
                    int c = col + dx, rr = row + dy;
                    if (tm.zoneAt(c, rr) == z && !tm.isSolidTile(c, rr) && !tm.isSolidTile(c, rr - 1)
                            && !tm.isSolidTile(c + 1, rr) && !tm.isSolidTile(c - 1, rr)) {
                        return new int[]{c, rr};
                    }
                }
            }
        }
        return null;
    }

    /** The first walkable tile of a zone going from an islet towards the island's centre (a few tiles inland). */
    private int[] coastFacing(int[] islet) {
        var tm = w.gc.tileM;
        double dx = info.cols / 2.0 - islet[0], dy = info.rows / 2.0 - islet[1], d = Math.hypot(dx, dy);
        for (int k = islet[2]; k < d; k++) {
            int c = (int) Math.round(islet[0] + dx / d * k), r = (int) Math.round(islet[1] + dy / d * k);
            if (tm.zoneAt(c, r) >= 0 && !tm.isSolidTile(c, r)) {
                int[] t = walkableNear((int) Math.round(islet[0] + dx / d * (k + 3)), (int) Math.round(islet[1] + dy / d * (k + 3)), tm.zoneAt(c, r), 0);
                return t != null ? t : new int[]{c, r};
            }
        }
        return null;
    }

    /** Walkable tile of zone z close to the gate it is entered from (the previous zone's gate). */
    public int[] entrance(int z) {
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
    /**
     * Where species s lives along the road of zone z: the progress whose spawn target is its rung (4.11.0, for the
     * bots that walk to their prey's grounds), and the road tile {col, row} there (null without a road).
     */
    public int[] groundsOf(AnimalType s, int z) {
        int t = tier(z);
        double p = Progression.shareOfRung(t, s.rung);
        return road != null ? road.point(z, p) : null;
    }

    /**
     * Next point (world pixels) on the way from (x, y) to (tx, ty) along the road (4.14.1: bots walking far follow it,
     * since a straight line got stuck where a zone bends), or null to walk straight: no road, or both ends at about
     * the same place on it.
     */
    public double[] roadVia(double x, double y, double tx, double ty, double aheadTiles) {
        if (road == null) {
            return null;
        }
        int ts = w.ts, c = (int) (x / ts), r = (int) (y / ts), tc = (int) (tx / ts), tr = (int) (ty / ts);
        int i = road.index(zoneAt(x, y), c, r), j = road.index(zoneAt(tx, ty), tc, tr);
        if (Math.abs(i - j) <= 2) {
            return null;
        }
        int[] p = road.toward(i, j, c, r, aheadTiles);
        return new double[]{(p[0] + 0.5) * ts, (p[1] + 0.8) * ts};
    }

    /** Tiles walked from (x, y) to (tx, ty) along the road (4.14.1), never less than the straight line. */
    public double roadTiles(double x, double y, double tx, double ty) {
        int ts = w.ts;
        double straight = Math.hypot(tx - x, ty - y) / ts;
        if (road == null) {
            return straight;
        }
        int c = (int) (x / ts), r = (int) (y / ts), tc = (int) (tx / ts), tr = (int) (ty / ts);
        int i = road.index(zoneAt(x, y), c, r), j = road.index(zoneAt(tx, ty), tc, tr);
        if (Math.abs(i - j) <= 2) {
            return straight;
        }
        int[] a = road.waypoint(i), b = road.waypoint(j);
        return Math.max(straight, Math.hypot(a[0] - c, a[1] - r) + road.length(i, j) + Math.hypot(b[0] - tc, b[1] - tr));
    }

    /** How far along its zone's road a tile is (0 = the entrance, where the weakest species live; 1 = the boss). */
    public double roadProgress(int zone, int col, int row) {
        return road != null ? road.progress(zone, col, row) : 0.5;
    }

    @Override
    public AnimalType pickType(int zone, int col, int row) {
        int t = tier(zone);
        // Roaming elites: 1 pack in 25 at night only (4.20.11, #27; 4.20.34, #38), anywhere in the zone but near its entrance
        double p = road != null ? road.progress(zone, col, row) : 0.5;
        if (p >= ELITE_MIN_PROGRESS && Math.random() < w.naturalEliteChance()) {
            AnimalType elite = AnimalType.pickWeighted(AnimalType.elitesOf(t));
            if (elite != null) {
                System.out.printf("[ELITE] zone %d: a pack of %s at tile %d,%d%n", zone, elite.id, col, row);
                return elite;
            }
        }
        double target = Progression.rungAtShare(t, p), step = Progression.meanStep(t);
        return AnimalType.pickNear(ZONE_POOLS[t], target, SPAWN_RUNG_RANGE * step, SPAWN_RUNG_SPREAD * step);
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

    /**
     * The mini boss of a side gate or lair: one of its zone's (each side gate of a zone gets the next one of that
     * zone's list, then each lair), or null.
     */
    AnimalType miniOf(WorldInfo.Gate gate) {
        List<AnimalType> minis = AnimalType.miniBossesOf(tier(gate.a));
        if (minis.isEmpty()) {
            return null;
        }
        int nth = 0;
        for (WorldInfo.Gate g : info.sideGates()) {
            if (g == gate) {
                break;
            }
            if (g.a == gate.a) {
                nth++;
            }
        }
        return minis.get(nth % minis.size());
    }

    /**
     * For a bot (4.16.0): the side gate or lair of zone z where that mini boss stands (else the zone's first one):
     * {guard index, col, row}, or null.
     */
    public int[] guardSpot(int z, AnimalType mini) {
        int[] first = null;
        for (int k = 0; k < spawner.sideGates.size(); k++) {
            WorldInfo.Gate g = spawner.sideGates.get(k);
            if (g.guard == null || tier(g.a) != z) {
                continue;
            }
            int[] spot = {k, g.guard[0], g.guard[1]};
            if (miniOf(g) == mini) {
                return spot;
            }
            if (first == null) {
                first = spot;
            }
        }
        return first;
    }

    /** The mini boss standing at guard index k now, or null. */
    public Unit guardUnit(int k) {
        Unit u = spawner.guards[k];
        return u == null || u.dead ? null : u;
    }

    /** Seconds before the boss of zone z is back (0: it is there or can appear; 4.20.63). */
    public double bossRespawnLeft(int z) {
        return spawner.respawnLeft(z);
    }

    /** Seconds before the mini boss of guard index k is back (0: it is there or can appear). */
    public double guardRespawnLeft(int k) {
        return spawner.guardRespawnLeft(k);
    }

    /**
     * Mini boss of a side gate or lair (see {@link #miniOf}), with 2 escorts.
     */
    @Override
    public Unit spawnGuard(WorldInfo.Gate gate, double x, double y) {
        AnimalType mini = miniOf(gate);
        if (mini == null) {
            return null;
        }
        WildPack pack = w.spawnPack(mini, x, y, 1, BOSS_LEASH_TILES);
        pack.zone = gate.a;
        Unit u = pack.members.getFirst();
        if (com.example.app.debug.DebugFlags.weakGuards) {
            u.rescale(0.02, 0.02);     // debug: -Djn.weakGuards makes side gate mini bosses easy to beat
            u.hp = u.maxHp;
        }
        AnimalType escort = mini.summonType() != null ? mini.summonType() : mini.baseType();
        if (escort != null && !escort.boss) {
            w.addToPack(pack, escort, 2);
        }
        return u;
    }

    /**
     * The elite of elite spot k of a zone (4.17.0, the user): the zone's elites weakest first, spot 0 the nearest the
     * entrance, or null.
     */
    public AnimalType spotEliteOf(int zone, int k) {
        List<AnimalType> elites = new java.util.ArrayList<>(AnimalType.elitesOf(tier(zone)));
        if (elites.isEmpty()) {
            return null;
        }
        elites.sort(java.util.Comparator.comparingDouble(AnimalType::power));
        return elites.get(k % elites.size());
    }

    /**
     * The elite of elite spot k, alone like any elite pack, kept home by the bosses' leash (4.17.0). 4.20.25 (the user, #27:
     * "they don't spawn at their spots too while day"): it roamed off like any pack, died to other wild packs and left its
     * stones empty; now it stays around them day and night and other wild species leave it alone, like a boss.
     */
    @Override
    public Unit spawnSpotElite(int zone, int k, double x, double y) {
        AnimalType elite = spotEliteOf(zone, k);
        if (elite == null) {
            return null;
        }
        WildPack pack = w.spawnPack(elite, x, y, 1, BOSS_LEASH_TILES);
        pack.roams = false;
        pack.zone = zone;
        return pack.members.getFirst();
    }

    /** An elite fell at its spot (by the player's side or a bot's): it is back after 5 minutes. False: not a spot elite. */
    private boolean onSpotEliteKilled(Unit victim, String by) {
        int s = spawner.spotEliteIndexOf(victim);
        if (s < 0) {
            return false;
        }
        spawner.onSpotEliteKilled(s);
        int[] e = spawner.eliteSpots.get(s);
        System.out.printf("[ELITE] zone %d spot %d: %s defeated by %s, back in %.0f s%n", e[0], e[1], victim.type.id, by,
                OpenWorldSpawner.respawnSeconds());
        return true;
    }

    /** For a bot (4.17.0): the elite spot of zone z where that elite stands: {spot index, col, row}, or null. */
    public int[] spotOfElite(int z, AnimalType elite) {
        for (int s = 0; s < spawner.eliteSpots.size(); s++) {
            int[] e = spawner.eliteSpots.get(s);
            if (tier(e[0]) == z && spotEliteOf(e[0], e[1]) == elite) {
                return new int[]{s, e[2], e[3]};
            }
        }
        return null;
    }

    /** The elite standing at elite spot s now, or null. */
    public Unit spotEliteUnit(int s) {
        Unit u = spawner.spotElites[s];
        return u == null || u.dead ? null : u;
    }

    /** Seconds before the elite of elite spot s is back (0: it is there or can appear). */
    public double spotEliteRespawnLeft(int s) {
        return spawner.spotEliteRespawnLeft(s);
    }

    @Override
    public String nightLabel() {
        return "Elites roam";     // none by day (4.20.34, the user, #38: the text was not up to date)
    }

    @Override
    public void onNightChange(boolean night) {
        if (night) {
            banner("Night falls", "Elites roam until dawn", 4);
        } else {
            banner("Day breaks", "Elites stay at their spots until night", 3);
        }
    }


    /** Wild species fight each other's roaming packs (-Djn.infight=false to test without). */
    @Override
    public boolean wildInfighting() {
        return com.example.app.debug.DebugFlags.infighting;
    }

    /** Roaming packs do not walk into the area around the world's start and the run's waystone. */
    @Override
    public boolean isSafeArea(double x, double y) {
        double r = SAFE_TILES * w.ts;
        if (Math.hypot(x - (info.startCol * w.ts + w.ts / 2.0), y - (info.startRow * w.ts + w.ts * 0.8)) < r
                || (runStartX != 0 && Math.hypot(x - runStartX, y - runStartY) < r)) {
            return true;
        }
        double col = x / w.ts, row = y / w.ts;
        for (int[][] zoneRoosts : info.roosts) {
            for (int[] k : zoneRoosts == null ? new int[0][] : zoneRoosts) {
                if (Math.hypot(col - k[0], row - k[1]) < OpenWorldSpawner.ROOST_CLEAR_TILES) {
                    return true;
                }
            }
        }
        return false;
    }

    public void banner(String title, String sub, double seconds) {
        bannerTitle = title;
        bannerSub = sub;
        bannerTimer = seconds;
    }

    // ------------------------------------------------------------------ UPDATE

    @Override
    public void update(double dt) {
        bannerTimer -= dt;
        Achievements.check(w, this, dt);
        if (w.player != null && !w.player.dead) {
            int zone = zoneAt(w.player.x, w.player.y);
            if (zone >= 0 && zone != playerZone) {
                playerZone = zone;
                SaveData.get().zoneSeen[Math.min(zone, 15)] = true;
                banner(info.names[zone], "Danger " + "*".repeat(Math.min(10, zone + 1)), 3);
            }
            revealAround();
            if (!w.ending) {
                updateSeason(dt);
            }
            unsavedPlayTime += dt;
            autosaveTimer -= dt;
            if (autosaveTimer <= 0 && !w.ending) {
                autosaveTimer = AUTOSAVE;
                saveRun();
            }
        }
        bossCall.update(dt);
        spawner.update(dt);
        phoenix.update(dt);
        merchants.update(dt, SaveData.get().calendar);
        weather.update(dt, season(), w.isNight(), w.camera.getCameraWorldX(), w.camera.getCameraWorldY(), w.gc.screenWidth, w.gc.screenHeight);
    }

    /** 4.14.0: the day clock follows the season calendar of the save, so it goes on across runs and deaths. */
    @Override
    public double clockTime() {
        return SaveData.get().calendar;
    }

    /** The season calendar runs with Adventure play (across runs); a new season sends the flocks on their way. */
    private void updateSeason(double dt) {
        SaveData save = SaveData.get();
        save.calendar += dt;
        long s = Weather.seasonIndex(save.calendar);
        if (s != seasonShown) {
            seasonShown = s;
            int season = (int) (s % 4);
            System.out.printf("[SEASON] %s of year %d (calendar %.0f s)%n", Weather.NAMES[season], Weather.yearOf(save.calendar), save.calendar);
            banner(Weather.NAMES[season], "The merchant birds are migrating", 5);
        }
    }

    @Override
    public void onWildKilled(Unit victim, Unit killer) {
        if (phoenix.isUnit(victim)) {
            phoenix.onKilled(victim);
            w.stats.bossesKilled++;
            banner("The Ashborn Phoenix falls", "It will rise again on another islet", 4);
            return;
        }
        if (onSpotEliteKilled(victim, "the player")) {
            return;
        }
        if (!victim.boss) {
            return;
        }
        int guard = spawner.guardIndexOf(victim);
        if (guard >= 0) {
            onGuardKilled(victim, guard);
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
        Achievements.onPlayerBoss(w, this, zone);
        System.out.printf("[BOSS] zone %d: %s defeated (%s), back in %.0f s, hero kills %d%n", zone, victim.type.id,
                first ? "first time" : "again", com.example.app.debug.DebugFlags.bossRespawn, w.heroes.kills[victim.type.ordinal()]);
        if (!first) {
            // Fought again for its hero: rewards, hero kill and tamed copy, nothing else changes
            w.effects.text(victim.x, victim.y - victim.px, victim.type.displayName + " defeated again!", Palette.GOLD, Effects.LARGE, 3);
            return;
        }
        save.bossDefeated[zone] = true;
        // The next run starts at the new waystone (the camp can pick an earlier one)
        save.waystone = Math.min(info.zones - 1, zone + 1);
        refreshHuts();     // a camp hut at the new waystone
        w.effects.text(victim.x, victim.y - victim.px, victim.type.displayName + " defeated!", Palette.GOLD, Effects.LARGE, 3);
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
                w.effects.ring(g[0] * w.ts, g[1] * w.ts, 10, w.ts * 4, Palette.GOLD, 1.0);
            }
        }
        save.save();
    }

    /**
     * A side gate's mini boss fell: the first defeat opens that gate for good (a lair opens nothing); it comes back
     * after 5 minutes.
     */
    private void onGuardKilled(Unit victim, int k) {
        WorldInfo.Gate gate = spawner.sideGates.get(k);
        spawner.onGuardKilled(k);
        SaveData save = SaveData.get();
        boolean first = gate.id < save.sideGateOpen.length && !save.sideGateOpen[gate.id];
        System.out.printf("[GUARD] gate %d (zones %d-%d): %s defeated (%s), back in %.0f s%n", gate.id, gate.a, gate.b, victim.type.id,
                first ? "first time" : "again", com.example.app.debug.DebugFlags.bossRespawn);
        w.effects.text(victim.x, victim.y - victim.px, victim.type.displayName + (w.heroes.kills[victim.type.ordinal()] > 1 ? " defeated again!" : " defeated!"), Palette.GOLD, Effects.LARGE, 3);
        if (!first) {
            return;
        }
        save.sideGateOpen[gate.id] = true;
        w.gc.tileM.openGate(gate.id);
        if (gate.lair) {
            save.save();        // a lair opens nothing: its first defeat is only kept (the mini boss is back 5 min later)
            return;
        }
        int other = playerZone == gate.b ? gate.a : gate.b;
        banner("A side gate opens!", "Way to " + info.names[other], 4);
        if (gate.center != null) {
            w.effects.ring(gate.center[0] * w.ts, gate.center[1] * w.ts, 10, w.ts * 4, Rgb.of(80, 230, 255), 1.0);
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
        saveBots(save);
        save.run = null;          // the run is over: nothing to resume
        flushPlayTime(save);
        save.essence += w.stats.essence;
        save.totalEssence += w.stats.essence;
        System.arraycopy(w.heroes.kills, 0, save.heroKills, 0, save.heroKills.length);
        System.arraycopy(w.heroes.deployed, 0, save.heroDeployed, 0, save.heroDeployed.length);
        save.runs++;
        save.totalKills += w.stats.kills;
        // 4.14.0: a death keeps the shaman's level (the next run starts at it, or at the waystone's level if higher)
        save.level = Math.max(1, w.level);
        save.xp = w.xp;
        if (save.cycleWon) {
            // The Ember Dragon fell during this run: the next cycle is harder and starts from the meadow
            save.cycleWon = false;
            save.victories++;
            save.cycle++;
            save.level = 1;
            save.xp = 0;
            java.util.Arrays.fill(save.bossDefeated, false);
            java.util.Arrays.fill(save.sideGateOpen, false);
            save.waystone = 0;
        }
        save.save();
    }

    // ------------------------------------------------------------------ HUD

    @Override
    public void drawHud(Graphics2D g2) {
        int cx = w.gc.screenWidth / 2;

        // Boss health bar when a boss or a side gate's mini boss is close or fighting
        Unit[] big = java.util.Arrays.copyOf(spawner.bosses, spawner.bosses.length + spawner.guards.length + 1);
        System.arraycopy(spawner.guards, 0, big, spawner.bosses.length, spawner.guards.length);
        big[big.length - 1] = phoenix.unit();
        boolean bar = false;
        for (Unit b : big) {
            if (b != null && !b.dead && w.player != null
                    && (b.distanceTo(w.player) < w.ts * 11 || (b.pack != null && b.pack.angryAtPlayer))) {
                int bx = 274, bw = w.gc.screenWidth - bx - 22, by = 18;
                Gui.panel(g2, bx - 10, by - 6, bw + 20, 44);
                Gui.textCentered(g2, w.nameOf(b.type), bx + bw / 2, by + 12, Gui.BODY_BOLD, new Color(255, 140, 120));
                Gui.bar(g2, bx, by + 18, bw, 12, b.hpRatio(), new Color(200, 40, 40), new Color(50, 15, 15, 220));
                bar = true;
                break;
            }
        }
        if (!bar) {
            bossCall.drawHud(g2);     // the timer of a boss being called back (4.20.42)
        }

        if (bannerTimer > 0 && bannerTitle != null) {
            float alpha = (float) Math.min(1, bannerTimer);
            Composite old = g2.getComposite();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            Gui.textCentered(g2, bannerTitle, cx, 130, Gui.H1, Gui.GOLD);
            Gui.textCentered(g2, bannerSub, cx, 158, Gui.BODY_BOLD, Gui.TEXT);
            g2.setComposite(old);
        }

        // Merchants: the trade prompt
        int flock = merchants.tradeable();
        if (flock >= 0 && !w.ending && !w.minimap.isWorldMap()) {
            String prompt = "[" + com.example.app.handler.Keybinds.first(com.example.app.handler.Keybinds.Action.INTERACT) + "] Trade with the " + Merchants.NAMES[flock];
            Gui.panel(g2, cx - 170, w.gc.screenHeight - 118, 340, 30);
            Gui.textCentered(g2, prompt, cx, w.gc.screenHeight - 98, Gui.BODY_BOLD, AwtColor.of(Merchants.COLORS[flock]));
        }

        // Camp hut: heroes are changed and camp upgrades bought here (4.20.13, #12)
        if (flock < 0 && !w.ending && !w.minimap.isWorldMap() && atCampHut()) {
            String camp = "[" + com.example.app.handler.Keybinds.first(com.example.app.handler.Keybinds.Action.CAMP) + "] Camp upgrades";
            String prompt = w.heroes.unlockedCount() > 0
                    ? "[" + com.example.app.handler.Keybinds.first(com.example.app.handler.Keybinds.Action.HEROES) + "] Heroes   " + camp
                    : camp + " at the camp hut";
            Gui.panel(g2, cx - 170, w.gc.screenHeight - 118, 340, 30);
            Gui.textCentered(g2, prompt, cx, w.gc.screenHeight - 98, Gui.BODY_BOLD, new Color(140, 220, 140));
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
