package com.example.app.debug;

import com.example.app.core.DevSeed;
import com.example.app.core.Text;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.screen.App;

import java.util.Locale;

/** The lines a test run prints every 2 seconds: [AP] (state, frame rate), [SHOTS], [SIM] (a checksum of the simulation). */
final class PilotLog {
    /** When the run started (System.nanoTime), for the wall= of the [AP] lines. */
    private final long wallStart = System.nanoTime();

    void print(App app, World w, double t) {
        unitsInWalls(w);
        if (w.player == null) {
            return;
        }
        state(app, w, t);
        System.out.printf("[SHOTS] t=%.0f hits/shots all=%d/%d shamans=%d/%d%n", t, w.behaviors.hits, w.behaviors.shots,
                w.behaviors.shamanHits, w.behaviors.shamanShots);
        if (DevSeed.SEED != null) {
            System.out.printf("[SIM] t=%.0f units=%d hash=%016x%n", t, w.units.size(), checksum(w));
        }
        nearestBoss(w, t);
    }

    private static void unitsInWalls(World w) {
        int army = 0, wild = 0;
        for (Unit u : w.units) {
            if (!u.dead && w.host.tileM.isSolidAt(u.x, u.y - 2)) {
                if (u.team == Unit.TEAM_PLAYER) {
                    army++;
                } else {
                    wild++;
                }
            }
        }
        if (army + wild > 0) {
            System.out.println("[AP] units in solid tiles: army=" + army + " wild=" + wild);
        }
    }

    private void state(App app, World w, double t) {
        Runtime vm = Runtime.getRuntime();
        System.out.printf("[AP] t=%.0f fps=%d worst=%.1fms units=%d regions=%d lv=%d army=%d/%d heroes=%d hp=%.0f/%.0f kills=%d rivalKills=%d zone=%d bosses=%d heapMB=%d wall=%d%n", t, app.getFps(),
                app.getWorstFrameMs(), w.units.size(), w.host.tileM.isStreamed() ? w.host.tileM.regions.loadedRegions() : 0,
                w.level, w.army.size(), w.army.cap, w.heroes.deployedCount(), w.player.hp, w.player.maxHp, Text.whole(w.stats.kills),
                w.rivalKills, Pilot.zoneOf(w, w.player.x, w.player.y), w.stats.bossesKilled,
                (vm.totalMemory() - vm.freeMemory()) / (1024 * 1024),
                (System.nanoTime() - wallStart) / 1_000_000);   // wall: ms since the start (frame rate benches)
    }

    /**
     * -Djn.seed: a fingerprint of the whole simulation, every unit and rival, so two replays can be shown identical, before and
     * after an optimisation.
     */
    static long checksum(World w) {
        long h = 17;
        for (Unit u : w.units) {
            h = h * 31 + Double.doubleToLongBits(u.x);
            h = h * 31 + Double.doubleToLongBits(u.y);
            h = h * 31 + Double.doubleToLongBits(u.hp);
        }
        for (BotShaman b : w.bots) {
            h = h * 31 + Double.doubleToLongBits(b.x);
            h = h * 31 + Double.doubleToLongBits(b.y);
            h = h * 31 + Double.doubleToLongBits(b.xp);
            h = h * 31 + Double.doubleToLongBits(b.essence);
            h = h * 31 + b.level * 100L + b.zone;
        }
        return h;
    }

    /** The nearest wild boss or mini boss within 40 tiles: its health and whether it fights (boss healing). */
    private static void nearestBoss(World w, double t) {
        Unit boss = null;
        for (Unit u : w.units) {
            if (!u.dead && u.boss && u.team == Unit.TEAM_WILD && (boss == null || u.distanceTo(w.player) < boss.distanceTo(w.player))) {
                boss = u;
            }
        }
        if (boss != null && boss.distanceTo(w.player) < w.ts * 40) {
            System.out.printf(Locale.ROOT, "[AP] t=%.0f boss %s %.1f%% health, %s%n", t, boss.type.id, boss.hp / boss.maxHp * 100,
                    boss.target != null ? "fighting" : boss.pack != null && boss.pack.returning ? "walking home" : "not fighting");
        }
    }
}
