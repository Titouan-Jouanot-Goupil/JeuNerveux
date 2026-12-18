package com.example.app.gdx;

import com.example.app.core.Keys;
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
    // -Djn.autopilot.clicks (5.2.1), the Swing autopilot's syntax: t:key=M, t:x,y (a click), t:drag=x1,y1,x2,y2; each one
    // followed by a picture 0.4 s later
    private final java.util.List<String[]> clicks = new java.util.ArrayList<>();
    private int nextClick;
    private int releaseKey;
    private double releaseAt, clickShotAt = -1, dragStart = -1;
    private int[] drag;

    private GdxBench(GdxGame game, double duration, File shots) {
        this.game = game;
        this.duration = duration;
        this.shots = shots;
        if (shots != null) {
            shots.mkdirs();
        }
        for (String part : System.getProperty("jn.autopilot.clicks", "").split(";")) {
            String[] tp = part.trim().split(":");
            if (tp.length == 2) {
                clicks.add(tp);
            }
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
        clicks();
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

    /** Java's code of a key named as in KeyEvent (M, EQUALS, R...), 0 when unknown. */
    private static int keyCode(String name) {
        try {
            return Keys.class.getField("VK_" + name.toUpperCase()).getInt(null);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** AutoPilot.clicks: a key held 0.1 s, a click, or a drag over half a second, then a picture. */
    private void clicks() {
        GdxInput in = game.input;
        if (releaseKey != 0 && t >= releaseAt) {
            in.inject(releaseKey, false);
            releaseKey = 0;
        }
        if (dragStart >= 0) {
            double k = Math.min(1, (t - dragStart) / 0.5);
            in.mouse.injectPosition((int) (drag[0] + (drag[2] - drag[0]) * k), (int) (drag[1] + (drag[3] - drag[1]) * k));
            if (k >= 1) {
                in.mouse.injectHold(false);
                dragStart = -1;
            }
        }
        if (nextClick < clicks.size() && t >= Double.parseDouble(clicks.get(nextClick)[0])) {
            String e = clicks.get(nextClick++)[1];
            if (e.startsWith("key=")) {
                releaseKey = keyCode(e.substring(4));
                if (releaseKey != 0) {
                    in.inject(releaseKey, true);       // a key, by its Java name, as the Swing autopilot does
                    releaseAt = t + 0.1;
                }
                System.out.printf("[AP] key %s (%d) at t=%.1f%n", e.substring(4), releaseKey, t);
            } else if (e.startsWith("drag=")) {
                String[] d = e.substring(5).split(",");
                drag = new int[]{Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2]), Integer.parseInt(d[3])};
                dragStart = t;
                in.mouse.injectPosition(drag[0], drag[1]);
                in.mouse.injectHold(true);
                System.out.printf("[AP] drag %d,%d -> %d,%d at t=%.1f%n", drag[0], drag[1], drag[2], drag[3], t);
            } else {
                String[] xy = e.split(",");
                in.mouse.injectPosition(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
                in.mouse.injectClick();
                System.out.printf("[AP] click %s at t=%.1f%n", e, t);
            }
            clickShotAt = t + 0.4;
        }
        if (clickShotAt > 0 && t >= clickShotAt) {
            clickShotAt = -1;
            captureRequested = shots != null;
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
