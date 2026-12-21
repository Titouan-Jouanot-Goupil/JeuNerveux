package com.example.app.game;

import com.example.app.world.WorldInfo;

import java.util.ArrayList;

/**
 * Keeps a huge world alive only around the shaman: packs spawn in a ring around him (from the spawn table
 * of the zone under the chosen point) and calm packs far behind are removed. Bosses appear when the shaman
 * comes near their arena and leave (fully healed) when he goes far away without fighting them. A defeated boss
 * comes back {@link #respawnSeconds()} seconds (run time) after its death, so it can be fought again for its hero.
 * Side gates are guarded the same way by a mini boss standing a few tiles inside the gate's lower zone.
 */
public final class OpenWorldSpawner {

    /** Spawn rules of the mode (which animal lives where, pack sizes, boss creation). */
    public interface Rules {
        /** Species of a new pack spawned on tile (col, row) of a zone. */
        AnimalType pickType(int zone, int col, int row);

        int packSize(AnimalType type);

        /** Create the boss pack of a zone at (x, y) and return the boss unit. */
        Unit spawnBoss(int zone, double x, double y);

        /** Create the mini boss pack guarding a side gate at (x, y) and return the mini boss (null = no guard). */
        default Unit spawnGuard(WorldInfo.Gate gate, double x, double y) {
            return null;
        }

        /** Create the elite of elite spot k of a zone at (x, y) and return it (null = none, 4.17.0). */
        default Unit spawnSpotElite(int zone, int k, double x, double y) {
            return null;
        }
    }

    // From balance.properties since 5.3.2 ({@link #balance()}; the defaults there)
    public static double SPAWN_MIN_TILES, SPAWN_MAX_TILES, DESPAWN_TILES;
    public static final double BOSS_SPAWN_TILES = 45, BOSS_DESPAWN_TILES = 70;
    /** Packs kept around the shaman (18 since 3.5.1: you meet packs 1.5x as often as before; -Djn.packs=<n> to test). */
    public static int TARGET_PACKS;
    /** Wild creatures kept around the shaman at most (late zones have big packs). */
    public static int TARGET_UNITS;

    static {
        balance();
    }

    /**
     * The spawn numbers of balance.properties: at the start, and again at a live save of the balance editor (debug mode,
     * 5.4.3): the next spawn and despawn checks use them.
     */
    static void balance() {
        SPAWN_MIN_TILES = Balance.number("spawn.min_tiles", 24, 1, 200);
        SPAWN_MAX_TILES = Math.max(SPAWN_MIN_TILES + 1, Balance.number("spawn.max_tiles", 42, 2, 200));
        DESPAWN_TILES = Math.max(SPAWN_MAX_TILES + 1, Balance.number("spawn.despawn_tiles", 55, 3, 300));
        TARGET_PACKS = Integer.getInteger("jn.packs", Balance.whole("spawn.packs_around", 18, 1, 100));
        TARGET_UNITS = TARGET_PACKS * 25 / 2;
    }
    public static final double LEASH_TILES = 10;
    /** No pack spawns or roams this close to a merchant roost. */
    public static final double ROOST_CLEAR_TILES = 10;
    /** Seconds before a defeated boss comes back (-Djn.respawn=<seconds> to test). */
    /** Seconds before a beaten boss comes back (-Djn.respawn, changeable in the debug panel). */
    public static double respawnSeconds() {
        return com.example.app.debug.DebugFlags.bossRespawn;
    }

    private final World w;
    private final WorldInfo info;
    private final Rules rules;
    public final Unit[] bosses;
    /** Run time (World.stats.time) from which each zone's boss may appear again. */
    public final double[] respawnAt;
    /** Side gates of the world, their mini boss (null = not there) and when it may appear again (run time). */
    public final java.util.List<WorldInfo.Gate> sideGates;
    public final Unit[] guards;
    public final double[] guardRespawnAt;
    /**
     * Elite spots of the world (4.17.0, the user): {zone, k, col, row} each (spot k of its zone), the elite standing
     * there (null = not there) and when it may appear again (run time).
     */
    public final java.util.List<int[]> eliteSpots = new java.util.ArrayList<>();
    public final Unit[] spotElites;
    public final double[] spotEliteRespawnAt;
    private double timer;
    private final ArrayList<WildPack> scratch = new ArrayList<>();

    public OpenWorldSpawner(World w, WorldInfo info, Rules rules) {
        this.w = w;
        this.info = info;
        this.rules = rules;
        this.bosses = new Unit[info.zones];
        this.respawnAt = new double[info.zones];
        this.sideGates = info.sideGates();
        this.guards = new Unit[sideGates.size()];
        this.guardRespawnAt = new double[sideGates.size()];
        for (int z = 0; z < info.zones; z++) {
            int[][] spots = info.eliteSpotsOf(z);
            for (int k = 0; k < spots.length; k++) {
                eliteSpots.add(new int[]{z, k, spots[k][0], spots[k][1]});
            }
        }
        this.spotElites = new Unit[eliteSpots.size()];
        this.spotEliteRespawnAt = new double[eliteSpots.size()];
    }

    /** The elite of elite spot s (index in {@link #eliteSpots}) died: it comes back after respawnSeconds() seconds. */
    public void onSpotEliteKilled(int s) {
        spotElites[s] = null;
        spotEliteRespawnAt[s] = w.stats.time + respawnSeconds();
    }

    /** Seconds before the elite of elite spot s may appear again. */
    public double spotEliteRespawnLeft(int s) {
        return Math.max(0, spotEliteRespawnAt[s] - w.stats.time);
    }

    /** Index in {@link #eliteSpots} of an elite standing at its spot, or -1. */
    public int spotEliteIndexOf(Unit u) {
        for (int s = 0; s < spotElites.length; s++) {
            if (spotElites[s] == u) {
                return s;
            }
        }
        return -1;
    }

    /** A boss of zone z died: it comes back after respawnSeconds() seconds. */
    public void onBossKilled(int z) {
        bosses[z] = null;
        respawnAt[z] = w.stats.time + respawnSeconds();
    }

    /** The mini boss of side gate k (index in {@link #sideGates}) died: it comes back after respawnSeconds() seconds. */
    public void onGuardKilled(int k) {
        guards[k] = null;
        guardRespawnAt[k] = w.stats.time + respawnSeconds();
    }

    /** The boss of zone z appears now (4.20.42, {@link BossCall}). */
    void callBoss(int z) {
        respawnAt[z] = w.stats.time;
        timer = 0;
    }

    /** The mini boss of side gate k appears now. */
    void callGuard(int k) {
        guardRespawnAt[k] = w.stats.time;
        timer = 0;
    }

    /** Seconds before the mini boss of side gate k may appear again. */
    public double guardRespawnLeft(int k) {
        return Math.max(0, guardRespawnAt[k] - w.stats.time);
    }

    /** Index in {@link #sideGates} of a mini boss unit guarding a side gate, or -1. */
    public int guardIndexOf(Unit u) {
        for (int k = 0; k < guards.length; k++) {
            if (guards[k] == u) {
                return k;
            }
        }
        return -1;
    }

    /** Seconds before the boss of zone z may appear again (0 = it can). */
    public double respawnLeft(int z) {
        return Math.max(0, respawnAt[z] - w.stats.time);
    }

    private static boolean hasLivingBoss(WildPack pack) {
        for (Unit m : pack.members) {
            if (m.boss && !m.dead) {
                return true;
            }
        }
        return false;
    }

    /** Distance (pixels) from (x, y) to the nearest simulation centre (the player and live bots, 4.11.0). */
    private double nearestCentre(double x, double y) {
        double best = Double.MAX_VALUE;
        for (double[] c : w.centres) {
            best = Math.min(best, Math.hypot(c[0] - x, c[1] - y));
        }
        return best;
    }

    public void update(double dt) {
        timer -= dt;
        Unit p = w.player;
        if (timer > 0 || p == null || p.dead || w.centres.isEmpty()) {
            return;
        }
        timer = 0.5;
        int ts = w.ts;

        // Despawn packs left far behind by every centre (the player and the live bots)
        scratch.clear();
        scratch.addAll(w.packs);
        for (WildPack pack : scratch) {
            if (pack.type.boss && hasLivingBoss(pack)) {
                continue;     // the boss's pack is handled below; once it is dead its escorts leave like any pack
            }
            double d = nearestCentre(pack.homeX, pack.homeY);
            // Angry ones too: so far away nobody moves or calms down, and it stayed in the world for good
            if (d > DESPAWN_TILES * ts) {
                boolean allFar = true;
                for (Unit m : pack.members) {
                    if (nearestCentre(m.x, m.y) < DESPAWN_TILES * ts) {
                        allFar = false;
                        break;
                    }
                }
                if (allFar) {
                    w.removePack(pack);
                }
            }
        }

        // Spawn new packs in the ring around each centre, the same ring and density for everyone. A centre close to
        // one already served (a bot next to the player) shares its packs instead of adding a second ring.
        for (int ci = 0; ci < w.centres.size(); ci++) {
            double[] c = w.centres.get(ci);
            boolean served = false;
            for (int cj = 0; cj < ci; cj++) {
                double[] o = w.centres.get(cj);
                served |= Math.hypot(o[0] - c[0], o[1] - c[1]) < SPAWN_MIN_TILES * ts;
            }
            if (served) {
                continue;
            }
            int near = 0, nearUnits = 0;
            for (WildPack pack : w.packs) {
                if (Math.hypot(pack.homeX - c[0], pack.homeY - c[1]) < (SPAWN_MAX_TILES + 6) * ts) {
                    near++;
                    nearUnits += pack.members.size();
                }
            }
            for (int attempt = 0; attempt < 8 && near < TARGET_PACKS && nearUnits < TARGET_UNITS; attempt++) {
                double angle = Math.random() * Math.PI * 2;
                double radius = (SPAWN_MIN_TILES + Math.random() * (SPAWN_MAX_TILES - SPAWN_MIN_TILES)) * ts;
                int col = (int) ((c[0] + Math.cos(angle) * radius) / ts);
                int row = (int) ((c[1] + Math.sin(angle) * radius) / ts);
                var tm = w.gc.tileM;
                int zone = tm.zoneAt(col, row);
                if (zone < 0 || tm.isSolidTile(col, row) || tm.isSolidTile(col + 1, row)
                        || tm.isSolidTile(col - 1, row) || tm.isSolidTile(col, row - 1)) {
                    continue;
                }
                double x = col * ts + ts / 2.0, y = row * ts + ts * 0.8;
                // Never inside a ring of another centre's view either (nothing pops up in front of anyone)
                if (w.isOnScreen(x, y, ts * 2) || nearestCentre(x, y) < SPAWN_MIN_TILES * ts * 0.9 || nearSpecialPlace(col, row)) {
                    continue;
                }
                AnimalType type = rules.pickType(zone, col, row);
                WildPack pack = w.spawnPack(type, x, y, rules.packSize(type), LEASH_TILES);
                pack.zone = zone;
                near++;
                nearUnits += pack.members.size();
            }
        }

        // Bosses: they appear when any centre comes close, and leave once every centre is far
        for (int z = 0; z < info.zones; z++) {
            int[] b = info.boss[z];
            if (b == null) {
                continue;
            }
            double bx = b[0] * ts + ts / 2.0, by = b[1] * ts + ts * 0.8;
            double d = nearestCentre(bx, by);
            Unit boss = bosses[z];
            if ((boss == null || boss.dead) && d < BOSS_SPAWN_TILES * ts && w.stats.time >= respawnAt[z]) {
                bosses[z] = rules.spawnBoss(z, bx, by);
                System.out.printf("[BOSS] zone %d: %s appears (t=%.0f s)%n", z, bosses[z].type.id, w.stats.time);
            } else if (boss != null && !boss.dead && d > BOSS_DESPAWN_TILES * ts
                    && (boss.pack == null || !boss.pack.aggro)) {
                if (boss.pack != null) {
                    w.removePack(boss.pack);
                }
                bosses[z] = null;
            }
        }
        // Mini bosses of the side gates
        for (int k = 0; k < sideGates.size(); k++) {
            int[] g = sideGates.get(k).guard;
            if (g == null) {
                continue;
            }
            double gx = g[0] * ts + ts / 2.0, gy = g[1] * ts + ts * 0.8;
            double d = nearestCentre(gx, gy);
            Unit guard = guards[k];
            if ((guard == null || guard.dead) && d < BOSS_SPAWN_TILES * ts && w.stats.time >= guardRespawnAt[k]) {
                guards[k] = rules.spawnGuard(sideGates.get(k), gx, gy);
                if (guards[k] != null) {
                    System.out.printf("[GUARD] gate %d (zones %d-%d): %s appears (t=%.0f s)%n", sideGates.get(k).id, sideGates.get(k).a,
                            sideGates.get(k).b, guards[k].type.id, w.stats.time);
                }
            } else if (guard != null && !guard.dead && d > BOSS_DESPAWN_TILES * ts && (guard.pack == null || !guard.pack.aggro)) {
                if (guard.pack != null) {
                    w.removePack(guard.pack);
                }
                guards[k] = null;
            }
        }
        // Elites of the elite spots (4.17.0): the same, each at its own spot
        for (int s = 0; s < eliteSpots.size(); s++) {
            int[] e = eliteSpots.get(s);
            double ex = e[2] * ts + ts / 2.0, ey = e[3] * ts + ts * 0.8;
            double d = nearestCentre(ex, ey);
            Unit elite = spotElites[s];
            if ((elite == null || elite.dead) && d < BOSS_SPAWN_TILES * ts && w.stats.time >= spotEliteRespawnAt[s]) {
                spotElites[s] = rules.spawnSpotElite(e[0], e[1], ex, ey);
                if (spotElites[s] != null) {
                    System.out.printf("[ELITE] zone %d spot %d: %s appears (t=%.0f s)%n", e[0], e[1], spotElites[s].type.id, w.stats.time);
                }
            } else if (elite != null && !elite.dead && d > BOSS_DESPAWN_TILES * ts && (elite.pack == null || !elite.pack.aggro)) {
                if (elite.pack != null) {
                    w.removePack(elite.pack);
                }
                spotElites[s] = null;
            }
        }
    }

    private boolean nearSpecialPlace(int col, int row) {
        if (Math.hypot(col - info.startCol, row - info.startRow) < 8) {
            return true;
        }
        for (int[] b : info.boss) {
            if (b != null && Math.hypot(col - b[0], row - b[1]) < 9) {
                return true;
            }
        }
        for (WorldInfo.Gate g : sideGates) {
            if (g.guard != null && Math.hypot(col - g.guard[0], row - g.guard[1]) < 9) {
                return true;
            }
        }
        for (int[] e : eliteSpots) {
            if (Math.hypot(col - e[2], row - e[3]) < 9) {
                return true;
            }
        }
        // Merchant roosts: no pack within ROOST_CLEAR_TILES
        for (int[][] zoneRoosts : info.roosts) {
            for (int[] r : zoneRoosts == null ? new int[0][] : zoneRoosts) {
                if (Math.hypot(col - r[0], row - r[1]) < ROOST_CLEAR_TILES) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Zone of a boss unit, or -1. */
    public int zoneOfBoss(Unit u) {
        for (int z = 0; z < bosses.length; z++) {
            if (bosses[z] == u) {
                return z;
            }
        }
        return -1;
    }
}
