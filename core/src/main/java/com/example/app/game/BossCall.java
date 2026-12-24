package com.example.app.game;

import com.example.app.core.Rgb;
import com.example.app.game.bots.BotShaman;
import com.example.app.world.WorldInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Calling a beaten boss or mini boss back: a shaman, the player or a rival, stays inside its ring of stones for SECONDS, without
 * leaving it, and it appears at its spot at once instead of 5 minutes after its death. Same creature, never stronger. Nothing
 * happens while it is alive (also when it is out hunting).
 */
public final class BossCall {

    public static final double SECONDS = 10;

    static final Rgb BOSS = Rgb.of(255, 70, 50), MINI = Rgb.of(255, 150, 60);

    /** A spot: a zone's boss (zone = index) or the mini boss of a side gate or lair (index in OpenWorldSpawner.sideGates). */
    record Spot(boolean boss, int index, double x, double y, double radius) {
    }

    final World w;
    private final AdventureMode adv;
    private final OpenWorldSpawner spawner;
    private final List<Spot> spots = new ArrayList<>();

    /** One shaman: the structure it stands in while its guard is away (null: none), and for how long. */
    private static final class Caller {
        private Spot at;
        private double time;
    }

    private final Caller player = new Caller();
    private final Map<BotShaman, Caller> rivals = new HashMap<>();

    BossCall(World w, AdventureMode adv, WorldInfo info, OpenWorldSpawner spawner) {
        this.w = w;
        this.adv = adv;
        this.spawner = spawner;
        for (int z = 0; z < info.zones; z++) {
            if (info.boss[z] != null) {
                add(true, z, info.boss[z], SpotShrines.BOSS);
            }
        }
        for (int k = 0; k < spawner.sideGates.size(); k++) {
            if (spawner.sideGates.get(k).guard != null) {
                add(false, k, spawner.sideGates.get(k).guard, SpotShrines.MINI);
            }
        }
    }

    private void add(boolean boss, int index, int[] tile, int tier) {
        spots.add(new Spot(boss, index, (tile[0] + 0.5) * w.ts, (tile[1] + 0.5) * w.ts, SpotShrines.radius(tier) * w.ts));
    }

    /** Seconds before the guard of a spot comes back by itself, 0 when it is there or about to appear. */
    private double wait(Spot s) {
        Unit u = s.boss() ? spawner.bosses[s.index()] : spawner.guards[s.index()];
        if (u != null && !u.dead) {
            return 0;
        }
        return s.boss() ? spawner.respawnLeft(s.index()) : spawner.guardRespawnLeft(s.index());
    }

    /** Inside the ring of stones (an ellipse, as it is drawn). */
    private static boolean inside(Spot s, Unit shaman) {
        return Math.hypot(shaman.x - s.x(), (shaman.y - s.y()) / SpotShrines.FLAT) <= s.radius();
    }

    void update(double dt) {
        if (w.ending) {
            player.at = null;
            return;
        }
        update(player, w.player, dt);
        for (BotShaman b : w.bots) {
            update(rivals.computeIfAbsent(b, k -> new Caller()), b.unit, dt);
        }
    }

    /** The empty structure this shaman stands in, or null. */
    private Spot emptyAround(Unit shaman) {
        if (shaman == null || shaman.dead) {
            return null;
        }
        for (Spot s : spots) {
            if (inside(s, shaman) && wait(s) > 0) {
                return s;
            }
        }
        return null;
    }

    private void update(Caller c, Unit shaman, double dt) {
        Spot here = emptyAround(shaman);
        if (here == null || here != c.at) {
            c.at = here;
            c.time = 0;
            return;
        }
        c.time += dt;
        if (c.time >= SECONDS) {
            System.out.printf("[CALL] %s called back by %s after %.0f s in its structure, %.0f s early%n", type(here).id,
                    c == player ? "the player" : shaman.bot.name, c.time, wait(here));
            if (here.boss()) {
                spawner.callBoss(here.index());
            } else {
                spawner.callGuard(here.index());
            }
            w.effects.ring(here.x(), here.y(), 10, here.radius(), here.boss() ? BOSS : MINI, 0.8);
            c.at = null;
            c.time = 0;
        }
    }

    /** The structure the player stands in while its guard is away, or null. */
    Spot at() {
        return player.at;
    }

    AnimalType type(Spot s) {
        return s.boss() ? adv.bossOf(s.index()) : adv.miniOf(spawner.sideGates.get(s.index()));
    }

    /** Seconds left before the player's appears, or -1 when they call nothing. */
    double left() {
        return player.at == null ? -1 : Math.max(0, Math.min(SECONDS - player.time, wait(player.at)));
    }
}
