package com.example.app.gdx;

import com.example.app.debug.DevSeed;
import com.example.app.debug.DevTools;
import com.example.app.game.AdventureMode;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.io.File;

/**
 * The seeded bench run on libGDX (5.2.0): the Swing game's autopilot (debug.AutoPilot) in its idle mode, step for step: the
 * run starts after 0.8 s, -Djn.autopilot.zone=N sends the shaman to zone N after 5 s, -Djn.autopilot.spot next to a spot
 * after 3 s, a picture every 6 s (-Djn.shots), the same [AP] and [SIM] lines every 2 s, the end after -Djn.autopilot
 * seconds. The same seed gives the same [SIM] fingerprints as the Swing game: the "same game" check of the port.
 */
final class GdxBench {
    private final GdxGame game;
    private final double duration;
    private final File shots;
    private final long wallStart = System.nanoTime();
    private double t;
    private double nextLog = 2;
    private double nextShot = 0.5;
    private boolean started, sentAway, captureRequested, done;

    private GdxBench(GdxGame game, double duration, File shots) {
        this.game = game;
        this.duration = duration;
        this.shots = shots;
        if (shots != null) {
            shots.mkdirs();
        }
        String mode = System.getProperty("jn.autopilot.mode", "");
        if (!mode.equals("idle")) {
            System.out.println("[GDX] the libGDX bench plays the idle mode only, not '" + mode + "'");
        }
    }

    static GdxBench fromProperties(GdxGame game) {
        String d = System.getProperty("jn.autopilot");
        if (d == null) {
            return null;
        }
        String dir = System.getProperty("jn.shots");
        return new GdxBench(game, Double.parseDouble(d), dir == null ? null : new File(dir));
    }

    File shotsDir() {
        return shots;
    }

    boolean consumeCapture() {
        boolean r = captureRequested;
        captureRequested = false;
        return r;
    }

    /** Called every step, before the world's update (AutoPilot.update). */
    void update(double dt) {
        t += dt;
        if (!started && t > 0.8) {
            started = true;
            game.startRun("endless".equals(System.getProperty("jn.mode")) ? new com.example.app.game.EndlessMode() : new AdventureMode());
        }
        World run = game.run();
        if (!sentAway && t > 5 && Integer.getInteger("jn.autopilot.zone", 0) > 0 && run != null && run.mode instanceof AdventureMode adv0) {
            sentAway = true;
            DevTools.teleportToZone(run, adv0, Integer.getInteger("jn.autopilot.zone") - 1);
        }
        String spot = System.getProperty("jn.autopilot.spot");
        if (!sentAway && t > 3 && spot != null && run != null && run.mode instanceof AdventureMode adv1) {
            sentAway = true;
            DevTools.teleportToSpot(run, adv1, spot);
        }
        if (t >= nextShot) {
            nextShot += 6;
            captureRequested = shots != null;
        }
        if (t >= nextLog) {
            nextLog += 2;
            log(run);
        }
        if (t > duration && !done) {
            done = true;
            System.out.println("[AP] done " + game.drawStats());
            game.stop();      // the window closes after this frame; GdxMain then ends the program
        }
    }

    private void log(World w) {
        if (w != null) {
            int inside = 0, insideWild = 0;
            for (Unit u : w.units) {
                if (!u.dead && w.gc.tileM.isSolidAt(u.x, u.y - 2)) {
                    if (u.team == Unit.TEAM_PLAYER) inside++; else insideWild++;
                }
            }
            if (inside + insideWild > 0) System.out.println("[AP] units in solid tiles: army=" + inside + " wild=" + insideWild);
        }
        if (w == null || w.player == null) {
            return;
        }
        System.out.printf("[AP] t=%.0f fps=%d worst=%.1fms units=%d regions=%d lv=%d army=%d/%d heroes=%d hp=%.0f/%.0f kills=%d rivalKills=%d zone=%d bosses=%d heapMB=%d wall=%d%n", t, game.getFps(),
                game.getWorstFrameMs(), w.units.size(), w.gc.tileM.isStreamed() ? w.gc.tileM.regions.loadedRegions() : 0,
                w.level, w.army.size(), w.army.cap, w.heroes.deployedCount(), w.player.hp, w.player.maxHp, w.stats.kills,
                w.rivalKills, w.mode instanceof AdventureMode am ? am.zoneAt(w.player.x, w.player.y) : 0, w.stats.bossesKilled,
                (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024),
                (System.nanoTime() - wallStart) / 1_000_000);
        System.out.printf("[SHOTS] t=%.0f hits/shots all=%d/%d shamans=%d/%d%n", t, w.behaviors.hits, w.behaviors.shots, w.behaviors.shamanHits, w.behaviors.shamanShots);
        if (DevSeed.SEED != null) {
            long h = 17;
            for (Unit u : w.units) {
                h = h * 31 + Double.doubleToLongBits(u.x);
                h = h * 31 + Double.doubleToLongBits(u.y);
                h = h * 31 + Double.doubleToLongBits(u.hp);
            }
            for (com.example.app.game.bots.BotShaman b : w.bots) {
                h = h * 31 + Double.doubleToLongBits(b.x);
                h = h * 31 + Double.doubleToLongBits(b.y);
                h = h * 31 + Double.doubleToLongBits(b.xp);
                h = h * 31 + Double.doubleToLongBits(b.essence);
                h = h * 31 + b.level * 100L + b.zone;
            }
            System.out.printf("[SIM] t=%.0f units=%d hash=%016x%n", t, w.units.size(), h);
        }
        Unit nb = null;
        for (Unit u : w.units) {
            if (!u.dead && u.boss && u.team == Unit.TEAM_WILD && (nb == null || u.distanceTo(w.player) < nb.distanceTo(w.player))) {
                nb = u;
            }
        }
        if (nb != null && nb.distanceTo(w.player) < w.ts * 40) {
            System.out.printf(java.util.Locale.ROOT, "[AP] t=%.0f boss %s %.1f%% health, %s%n", t, nb.type.id, nb.hp / nb.maxHp * 100,
                    nb.target != null ? "fighting" : nb.pack != null && nb.pack.returning ? "walking home" : "not fighting");
        }
    }
}
