package com.example.app.game;

import com.example.app.core.DebugFlags;
import com.example.app.core.Palette;
import com.example.app.game.bots.BotShaman;
import com.example.app.world.WorldInfo;

import java.util.List;

/**
 * The bosses and mini bosses that fall, on the island or on paper: when they stand again, and what that brings the shamans who beat them
 * together, whoever of them struck last. The keys of their gates: {@link GateKeys}.
 */
public final class Guards {

    private final World w;
    private final AdventureMode adv;
    private final OpenWorldSpawner spawner;

    Guards(World w, AdventureMode adv, OpenWorldSpawner spawner) {
        this.w = w;
        this.adv = adv;
        this.spawner = spawner;
    }

    /**
     * Defeated bosses and side gate guards come back 5 minutes into a new run, or when the saved run's timer ends. Elite spots:
     * their elites stand there at the start of every run; a saved run keeps the timers.
     */
    void startTimers(SaveData save, SaveData.RunState run) {
        double now = w.stats.time, wait = DebugFlags.bossRespawn;
        for (int z = 0; z < spawner.respawnAt.length; z++) {
            spawner.respawnAt[z] = now + (run != null ? timer(run.respawn, z) : has(save.bossDefeated, z) ? wait : 0);
        }
        for (int k = 0; k < spawner.sideGates.size(); k++) {
            int id = spawner.sideGates.get(k).id;
            boolean beaten = has(save.gateOpen, id) || id < save.keys.length && save.keys[id] > 0;
            spawner.guardRespawnAt[k] = now + (run != null ? timer(run.guardRespawn, id) : beaten ? wait : 0);
        }
        for (int s = 0; s < spawner.eliteSpots.size(); s++) {
            spawner.spotEliteRespawnAt[s] = now + (run != null ? timer(run.eliteRespawn, s) : 0);
        }
    }

    /** False past the end: a save of an older version knows fewer zones. */
    private static boolean has(boolean[] done, int i) {
        return i < done.length && done[i];
    }

    private static double timer(double[] left, int i) {
        return i < left.length ? left[i] : 0;
    }

    /** A boss or a mini boss died on the island, whoever killed it: another stands at its place after a while. */
    void onDeath(Unit victim) {
        int k = spawner.guardIndexOf(victim), zone = spawner.zoneOfBoss(victim);
        if (k >= 0) {
            spawner.onGuardKilled(k);
        } else if (zone >= 0) {
            spawner.onBossKilled(zone);
        }
    }

    /** It fell to that side. */
    void onKilled(Unit victim, int team) {
        int k = spawner.guardIndexOf(victim);
        boolean guard = k >= 0 || spawner.zoneOfBoss(victim) >= 0;
        onDeath(victim);
        if (guard) {
            beaten(team, victim.type, k, victim.x, victim.y - victim.px, w.near(w.player, victim.x, victim.y));
        }
    }

    /**
     * A rival beat one far from the player, on paper. It stands on for the others, as each rival on paper has its own; but the player who
     * is that rival's ally there beat it too, without being there, and it is gone from his island. One that is gone already is not away for
     * longer: an ally who calls it back again and again would keep it from him.
     */
    public void onPaper(AnimalType foe, BotShaman rival) {
        int k = placeOf(foe);
        if (k < 0 && !foe.isZoneBoss()) {
            return;
        }
        if (withPlayer(rival.team)) {
            if (k < 0 && spawner.respawnAt[foe.zone] <= w.stats.time) {
                spawner.onBossKilled(foe.zone);
            } else if (k >= 0 && spawner.guardRespawnLeft(k) <= 0) {
                spawner.onGuardKilled(k);
            }
        }
        beaten(rival.team, foe, k, rival.x, rival.y, false);
    }

    /** The same for the elite of a spot, which brings no key. */
    public void eliteOnPaper(AnimalType elite, BotShaman rival) {
        adv.quests().riddle.beatenBy(rival, elite);
        int[] spot = adv.spotOfElite(elite.zone, elite);
        if (spot != null && withPlayer(rival.team) && spawner.spotEliteRespawnLeft(spot[0]) <= 0) {
            spawner.onSpotEliteKilled(spot[0]);
        }
    }

    /** The player beats what that side beats: it is his, or his ally's in the same zone. */
    private boolean withPlayer(int team) {
        return w.allies.group(team).contains(Unit.TEAM_PLAYER);
    }

    /** The side gate or lair where that mini boss stands (index in the spawner's), -1 for any other creature. */
    private int placeOf(AnimalType foe) {
        int[] spot = foe.isMiniBoss() ? adv.guardSpot(foe.zone, foe) : null;
        return spot == null ? -1 : spot[0];
    }

    /**
     * It stands on the island now, so the player or a live rival is close by. On paper a rival leaves an elite alone then, and the boss or
     * mini boss it would beat for its ally the player too.
     */
    public boolean takenFrom(BotShaman rival, AnimalType foe) {
        if (foe.isElite()) {
            int[] spot = adv.spotOfElite(foe.zone, foe);
            return spot != null && adv.spotEliteUnit(spot[0]) != null;
        }
        int k = placeOf(foe);
        Unit there = k >= 0 ? adv.guardUnit(k) : foe.isZoneBoss() ? spawner.bosses[foe.zone] : null;
        return there != null && !there.dead && withPlayer(rival.team);
    }

    /**
     * That side beat a boss, or the mini boss of place k, at (x, y): so did each of its group. The player comes first: an ally who strikes
     * last was not there before him. `near`: the player was at the fight. As the end of a won cycle shows, the save is that of the next one:
     * nothing goes into it.
     */
    private void beaten(int team, AnimalType foe, int k, double x, double y, boolean near) {
        boolean saved = !adv.nextCycleBegun();
        if (saved && withPlayer(team)) {
            double textX = near ? x : w.player.x, textY = near ? y : w.player.y - w.ts * 2;
            if (k < 0) {
                playerBeatBoss(foe, textX, textY, near);
            } else {
                playerBeatMiniBoss(spawner.sideGates.get(k), foe, textX, textY);
            }
        }
        if (k < 0) {
            List<Integer> group = w.allies.group(team);
            w.bots.stream().filter(b -> group.contains(b.team)).forEach(b -> b.onBossDefeated(foe.zone));
        }
        if (saved && k < 0) {
            adv.keys().onBossFell(team, foe.zone);
        } else if (saved) {
            adv.keys().onGuardFell(team, spawner.sideGates.get(k));
        }
    }

    /** The boss of a zone fell to the player's side, or to an ally's; the news shows at x, y. `near`: he was at the fight. */
    private void playerBeatBoss(AnimalType boss, double x, double y, boolean near) {
        w.stats.bossesKilled++;
        int zone = boss.zone;
        SaveData save = SaveData.get();
        boolean first = zone < save.bossDefeated.length && !save.bossDefeated[zone];
        Achievements.onPlayerBoss(w, adv, zone, near);
        System.out.printf("[BOSS] zone %d: %s defeated (%s), back in %.0f s, hero kills %.1f%n", zone, boss.id,
                first ? "first time" : "again", DebugFlags.bossRespawn, w.heroes.kills[boss.ordinal()]);
        // Fought again for its hero: rewards, hero kill and tamed copy, nothing else changes
        w.effects.text(x, y, boss.displayName + (first ? " defeated!" : " defeated again!"), Palette.GOLD, Effects.LARGE, 3);
        if (first) {
            save.bossDefeated[zone] = true;
            adv.onZoneWon(zone);
            save.saveSoon();
        }
        if (near) {
            adv.learnFrom(boss);
        }
    }

    /** A mini boss fell to the player's side: a lair keeps no gate, its first defeat is only kept. */
    private void playerBeatMiniBoss(WorldInfo.Gate gate, AnimalType mini, double x, double y) {
        SaveData save = SaveData.get();
        boolean first = gate.lair ? !save.gateOpen[gate.id] : w.heroes.kills[mini.ordinal()] <= 1 && save.keys[gate.id] == 0;
        System.out.printf("[GUARD] gate %d (zones %d-%d): %s defeated (%s), back in %.0f s%n", gate.id, gate.a, gate.b, mini.id,
                first ? "first time" : "again", DebugFlags.bossRespawn);
        w.effects.text(x, y, mini.displayName + (first ? " defeated!" : " defeated again!"), Palette.GOLD, Effects.LARGE, 3);
        if (gate.lair && first) {
            save.gateOpen[gate.id] = true;
            w.host.tileM.openGate(gate.id);
            save.saveSoon();
        }
    }
}
