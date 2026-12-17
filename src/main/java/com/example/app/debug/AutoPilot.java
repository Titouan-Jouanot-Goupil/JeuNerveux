package com.example.app.debug;

import com.example.app.GameCanvas;
import com.example.app.game.AdventureMode;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.screen.PlayScreen;

import javax.imageio.ImageIO;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Debug-only scripted player, enabled with -Djn.autopilot=seconds (and -Djn.shots=folder for frame captures).
 * It starts an adventure, hunts the nearest weak animals, retreats when hurt, logs stats every 2 seconds,
 * captures frames and quits at the end. Used to test the game without a human at the keyboard.
 */
public class AutoPilot {

    private final GameCanvas gc;
    private final double duration;
    /** Started from the debug panel during a run: only drives the shaman (no run start, camp loop, scripted panels or quit). */
    private final boolean live;
    private String mode = System.getProperty("jn.autopilot.mode", "");
    /** When it was created (System.nanoTime), for the wall= of the [AP] lines (4.20.58). */
    private final long wallStart = System.nanoTime();
    /** Periodic captures every 6 s (the debug panel can turn them off). */
    public boolean periodicShots = true;
    private final File shots;
    private double t;
    private double nextLog = 2;
    private double nextShot = 0.5;
    private double thinkTimer;
    private boolean started;
    private boolean captureRequested;
    private int shotIndex;
    private int dx, dy;
    private double endScreenTimer;
    private double campTimer;
    private double campShotAt = -1;
    private boolean sentAway;
    // -Djn.autopilot.clicks=t:x,y;t:key=B;t:drag=x1,y1,x2,y2  clicks, key presses or drags at given times (seconds), each followed by a capture
    private double[][] clicks = parseClicks(System.getProperty("jn.autopilot.clicks", ""));
    private int nextClick;

    private static double[][] parseClicks(String spec) {
        try {
            return parseClicksOrFail(spec);
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("jn.autopilot.clicks: unknown key in " + spec, e);
        }
    }

    private static double[][] parseClicksOrFail(String spec) throws ReflectiveOperationException {
        java.util.List<double[]> out = new java.util.ArrayList<>();
        for (String part : spec.split(";")) {
            String[] tp = part.trim().split(":");
            if (tp.length != 2) {
                continue;
            }
            if (tp[1].startsWith("key=") && tp[1].contains("+")) {
                // t:key=ctrl+alt+shift+d  a key combination (held together for 0.1 s)
                String[] ks = tp[1].substring(4).split("[+]");
                double[] e = new double[2 + ks.length];
                e[0] = Double.parseDouble(tp[0]);
                e[1] = -3;
                for (int i = 0; i < ks.length; i++) {
                    String k = ks[i].toUpperCase();
                    e[2 + i] = java.awt.event.KeyEvent.class.getField("VK_" + (k.equals("CTRL") ? "CONTROL" : k)).getInt(null);
                }
                out.add(e);
                continue;
            }
            if (tp[1].startsWith("key=")) {
                int code = java.awt.event.KeyEvent.class.getField("VK_" + tp[1].substring(4).toUpperCase()).getInt(null);
                out.add(new double[]{Double.parseDouble(tp[0]), -1, code});
                continue;
            }
            if (tp[1].startsWith("drag=")) {
                // t:drag=x1,y1,x2,y2  hold the left button and move the pointer over half a second
                String[] d = tp[1].substring(5).split(",");
                out.add(new double[]{Double.parseDouble(tp[0]), -2, Double.parseDouble(d[0]), Double.parseDouble(d[1]),
                        Double.parseDouble(d[2]), Double.parseDouble(d[3])});
                continue;
            }
            String[] xy = tp[1].split(",");
            out.add(new double[]{Double.parseDouble(tp[0]), Double.parseDouble(xy[0]), Double.parseDouble(xy[1])});
        }
        return out.toArray(new double[0][]);
    }

    private double clickShotAt = -1;
    private double[] comboKeys;
    private int releaseKey = -1;
    private double releaseAt;
    /** Drag in progress: start time and x1, y1, x2, y2 (-1 when none). */
    private double dragStart = -1;
    private double[] drag;

    private void clicks() {
        if (comboKeys != null && t >= releaseAt) {
            for (double k : comboKeys) {
                gc.keyH.inject((int) k, false);
            }
            comboKeys = null;
        }
        if (releaseKey >= 0 && t >= releaseAt) {
            gc.keyH.inject(releaseKey, false);
            releaseKey = -1;
        }
        if (dragStart >= 0) {
            double k = Math.min(1, (t - dragStart) / 0.5);
            gc.mouseMH.injectPosition((int) (drag[2] + (drag[4] - drag[2]) * k), (int) (drag[3] + (drag[5] - drag[3]) * k));
            if (k >= 1) {
                gc.mouseH.injectHold(false);
                dragStart = -1;
            }
        }
        if (nextClick < clicks.length && t >= clicks[nextClick][0]) {
            double[] c = clicks[nextClick++];
            if (c[1] == -3) {
                for (int i = 2; i < c.length; i++) {
                    gc.keyH.inject((int) c[i], true);
                }
                comboKeys = java.util.Arrays.copyOfRange(c, 2, c.length);
                releaseAt = t + 0.1;
                System.out.printf("[AP] key combination at t=%.1f%n", t);
            } else if (c[1] == -2) {
                drag = c;
                dragStart = t;
                gc.mouseMH.injectPosition((int) c[2], (int) c[3]);
                gc.mouseH.injectHold(true);
                System.out.printf("[AP] drag %d,%d -> %d,%d at t=%.1f%n", (int) c[2], (int) c[3], (int) c[4], (int) c[5], t);
            } else if (c[1] < 0) {
                releaseKey = (int) c[2];
                gc.keyH.inject(releaseKey, true);
                releaseAt = t + 0.1;
                System.out.printf("[AP] key %s at t=%.1f%n", java.awt.event.KeyEvent.getKeyText(releaseKey), t);
            } else {
                gc.mouseMH.injectPosition((int) c[1], (int) c[2]);
                gc.mouseH.injectClick();
                System.out.printf("[AP] click %d,%d at t=%.1f%n", (int) c[1], (int) c[2], t);
            }
            clickShotAt = t + 0.4;
        }
        if (clickShotAt > 0 && t >= clickShotAt) {
            clickShotAt = -1;
            captureRequested = shots != null;
        }
    }

    public static AutoPilot fromProperties(GameCanvas gc) {
        String d = System.getProperty("jn.autopilot");
        if (d == null) {
            return null;
        }
        String dir = System.getProperty("jn.shots");
        return new AutoPilot(gc, Double.parseDouble(d), dir == null ? null : new File(dir));
    }

    private AutoPilot(GameCanvas gc, double duration, File shots) {
        this(gc, duration, shots, false);
    }

    private AutoPilot(GameCanvas gc, double duration, File shots, boolean live) {
        this.gc = gc;
        this.live = live;
        this.duration = duration;
        this.shots = shots;
        if (shots != null) {
            shots.mkdirs();
        }
    }

    /** Debug panel: an autopilot that drives the shaman of the current run in the given mode (hunt, travel, boss, merchant, fly, phoenix, idle). */
    public static AutoPilot live(GameCanvas gc, String mode, File shots) {
        AutoPilot ap = new AutoPilot(gc, Double.MAX_VALUE, shots, true);
        ap.setMode(mode);
        ap.periodicShots = false;
        return ap;
    }

    public void setMode(String m) {
        mode = m;
        TRAVEL = m.equals("travel");
        BOSS_MODE = m.equals("boss");
        IDLE = m.equals("idle");
        MERCHANT = m.equals("merchant");
        FLY = m.equals("fly");
        PHOENIX_HUNT = m.equals("phoenix");
        waypoints = null;
    }

    public String mode() {
        return mode.isEmpty() ? "hunt" : mode;
    }

    public boolean isLive() {
        return live;
    }

    /** Capture the next frame (when a shots folder is set). */
    public void requestShot() {
        captureRequested = shots != null;
    }

    public File shotsDir() {
        return shots;
    }

    /** Called every frame, before the screen update. */
    public void update(double dt) {
        t += dt;
        if (live) {
            liveUpdate(dt);
            return;
        }
        if (!started && t > 0.8) {
            started = true;
            String screenMode = System.getProperty("jn.autopilot.mode", "");
            if (screenMode.equals("camp") || screenMode.equals("slots")) {
                // -Djn.autopilot.mode=camp | slots: capture the Shaman Camp or the adventure saves screen
                gc.setScreen(screenMode.equals("camp") ? new com.example.app.screen.CampScreen(gc)
                        : new com.example.app.screen.SaveSlotsScreen(gc));
                campShotAt = t + 0.5;
                return;
            }
            if (screenMode.equals("title")) {
                return;     // -Djn.autopilot.mode=title: stay on the title screen (clicks, captures)
            }
            if (gc.editorMode) {
                gc.openMapDrawer();
            } else {
                gc.startRun(newMode());
            }
        }
        clicks();
        if (!sentAway && t > 5 && Integer.getInteger("jn.autopilot.zone", 0) > 0
                && gc.getScreen() instanceof PlayScreen ps0 && ps0.world.mode instanceof AdventureMode adv0) {
            // -Djn.autopilot.zone=N: send the player to zone N after 5 s (bot pace tests, away from the bots)
            sentAway = true;
            DevTools.teleportToZone(ps0.world, adv0, Integer.getInteger("jn.autopilot.zone") - 1);
        }
        String spot = System.getProperty("jn.autopilot.spot");
        if (!sentAway && t > 3 && spot != null
                && gc.getScreen() instanceof PlayScreen ps1 && ps1.world.mode instanceof AdventureMode adv1) {
            // -Djn.autopilot.spot=elite|mini|boss[:zone]: send the player next to that spot after 3 s (shrines, 4.20.16)
            sentAway = true;
            DevTools.teleportToSpot(ps1.world, adv1, spot);
        }
        if (campShotAt > 0 && t >= campShotAt) {
            // The camp screen is shown from the next frame on
            campShotAt = -1;
            captureRequested = shots != null;
        }
        if (t >= nextShot) {
            nextShot += 6;
            captureRequested = shots != null && periodicShots;
        }
        if (gc.getScreen() instanceof com.example.app.screen.RunEndScreen) {
            endScreenTimer += dt;
            if (endScreenTimer > 0.5 && endScreenTimer - dt <= 0.5) {
                captureRequested = shots != null;
                var ended = ((com.example.app.screen.RunEndScreen) gc.getScreen()).world;
                System.out.printf("[AP] run ended: %s (%.0f s, level %d, %d kills)%n", ended.endTitle, ended.stats.time, ended.level, ended.stats.kills);
            }
            if (endScreenTimer > 1.5) {
                gc.setScreen(new com.example.app.screen.CampScreen(gc));
                endScreenTimer = 0;
                campTimer = 0.001;
            }
        }
        if (campTimer > 0) {
            campTimer += dt;
            if (campTimer > 0.6 && campTimer - dt <= 0.6) {
                // Buy the cheapest upgrades we can afford
                var save = com.example.app.game.SaveData.get();
                boolean bought = true;
                while (bought) {
                    bought = false;
                    com.example.app.game.Upgrade best = null;
                    for (var u : com.example.app.game.Upgrade.values()) {
                        if (save.canBuy(u) && (best == null || u.cost(save.rank(u)) < best.cost(save.rank(best)))) {
                            best = u;
                        }
                    }
                    if (best != null) {
                        save.buy(best);
                        System.out.println("[AP] bought " + best + " -> rank " + save.rank(best) + ", essence left " + save.essence);
                        bought = true;
                    }
                }
                captureRequested = shots != null;
            }
            if (campTimer > 1.5) {
                campTimer = 0;
                gc.startRun(newMode());
            }
        }
        World w = gc.getScreen() instanceof PlayScreen ps ? ps.world : null;
        if (w != null && w.player != null && !w.player.dead) {
            if (TRAVEL) {
                travel(w, dt);
            } else if (FLY) {
                fly(w);
            } else if (PHOENIX_HUNT) {
                huntPhoenix(w, dt);
            } else if (MERCHANT) {
                toMerchant(w);
            } else if (!IDLE) {
                drive(w, dt);
            }
        }
        // Open the hero panel once to capture it
        if (t > 60 && t - dt <= 60) {
            gc.keyH.inject(KeyEvent.VK_H, true);
        }
        if (t > 60.2 && t - dt <= 60.2) {
            gc.keyH.inject(KeyEvent.VK_H, false);
        }
        if (t > 60.5 && t - dt <= 60.5) {
            captureRequested = shots != null;
        }
        if (t > 61 && t - dt <= 61) {
            gc.keyH.inject(KeyEvent.VK_H, true);
        }
        if (t > 61.2 && t - dt <= 61.2) {
            gc.keyH.inject(KeyEvent.VK_H, false);
        }
        // World map (M cycles minimap, world map, hidden): capture it, then back to the minimap
        for (double at : new double[]{64, 65.5, 66.5}) {
            if (t > at && t - dt <= at) {
                gc.keyH.inject(KeyEvent.VK_M, true);
            }
            if (t > at + 0.2 && t - dt <= at + 0.2) {
                gc.keyH.inject(KeyEvent.VK_M, false);
            }
        }
        if (t > 65 && t - dt <= 65) {
            captureRequested = shots != null;
        }
        if (t >= nextLog) {
            nextLog += 2;
            if (w != null) {
                int inside = 0, insideWild = 0;
                for (Unit u : w.units) {
                    if (!u.dead && w.gc.tileM.isSolidAt(u.x, u.y - 2)) {
                        if (u.team == Unit.TEAM_PLAYER) inside++; else insideWild++;
                    }
                }
                if (inside + insideWild > 0) System.out.println("[AP] units in solid tiles: army=" + inside + " wild=" + insideWild);
            }
            if (w != null && w.player != null) {
                System.out.printf("[AP] t=%.0f fps=%d worst=%.1fms units=%d regions=%d lv=%d army=%d/%d heroes=%d hp=%.0f/%.0f kills=%d rivalKills=%d zone=%d bosses=%d heapMB=%d wall=%d%n", t, gc.getFps(),
                        gc.getWorstFrameMs(), w.units.size(), w.gc.tileM.isStreamed() ? w.gc.tileM.regions.loadedRegions() : 0,
                        w.level, w.army.size(), w.army.cap, w.heroes.deployedCount(), w.player.hp, w.player.maxHp, w.stats.kills,
                        w.rivalKills, zoneOf(w, w.player.x, w.player.y), w.stats.bossesKilled,
                        (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024),
                        (System.nanoTime() - wallStart) / 1_000_000);   // wall: ms since the start (4.20.58, frame rate benches)
                System.out.printf("[SHOTS] t=%.0f hits/shots all=%d/%d shamans=%d/%d%n", t, w.behaviors.hits, w.behaviors.shots, w.behaviors.shamanHits, w.behaviors.shamanShots);
                if (DevSeed.SEED != null) {
                    // -Djn.seed: a fingerprint of the whole simulation, every unit and rival, so two replays can be shown
                    // identical, before and after an optimisation (4.20.58, #15)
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
                // The nearest wild boss or mini boss within 40 tiles: its health and whether it fights (boss healing, 4.20.19)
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
                if (TRAVEL) {
                    System.out.printf("[AP] pos=%d,%d wp=%d/%d%n", (int) (w.player.x / w.ts), (int) (w.player.y / w.ts), wpIndex, waypoints == null ? 0 : waypoints.size());
                }
            }
        }
        double closeAt = Double.parseDouble(System.getProperty("jn.autopilot.close", "-1"));
        if (closeAt > 0 && t > closeAt && t - dt <= closeAt) {
            // -Djn.autopilot.close=<seconds>: close the window like the player would
            System.out.println("[AP] closing the window");
            java.awt.EventQueue.invokeLater(() -> {
                java.awt.Window win = javax.swing.SwingUtilities.getWindowAncestor(gc);
                win.dispatchEvent(new java.awt.event.WindowEvent(win, java.awt.event.WindowEvent.WINDOW_CLOSING));
            });
        }
        if (t > duration) {
            System.out.println("[AP] done");
            System.exit(0);
        }
    }

    private double lastX, lastY, stuckTimer, escapeTimer;
    private double roamTimer, roamX, roamY;

    // Short-range path finding (breadth-first search on tiles around the shaman)
    private static final int NAV_R = 40, NAV_N = NAV_R * 2 + 1;
    private final int[] navPrev = new int[NAV_N * NAV_N];
    private final int[] navQueue = new int[NAV_N * NAV_N];

    /** Next waypoint (world pixels) on a walkable path toward (tx, ty), or the closest reachable point. */
    private double[] navStep(World w, double tx, double ty) {
        int ts = w.ts;
        var tm = w.gc.tileM;
        int pc = (int) (w.player.x / ts), pr = (int) ((w.player.y - 2) / ts);
        int gx = Math.max(0, Math.min(NAV_N - 1, (int) (tx / ts) - pc + NAV_R));
        int gy = Math.max(0, Math.min(NAV_N - 1, (int) ((ty - 2) / ts) - pr + NAV_R));
        java.util.Arrays.fill(navPrev, -2);
        int start = NAV_R + NAV_R * NAV_N, goal = gx + gy * NAV_N;
        navPrev[start] = -1;
        int head = 0, tail = 0, best = start, bestD = Math.abs(gx - NAV_R) + Math.abs(gy - NAV_R);
        navQueue[tail++] = start;
        int[] ddx = {1, -1, 0, 0}, ddy = {0, 0, 1, -1};
        while (head < tail) {
            int cur = navQueue[head++];
            if (cur == goal) {
                best = goal;
                break;
            }
            int cx = cur % NAV_N, cy = cur / NAV_N;
            for (int k = 0; k < 4; k++) {
                int nx = cx + ddx[k], ny = cy + ddy[k];
                if (nx < 0 || ny < 0 || nx >= NAV_N || ny >= NAV_N) {
                    continue;
                }
                int idx = nx + ny * NAV_N;
                if (navPrev[idx] != -2 || tm.isSolidTile(pc + nx - NAV_R, pr + ny - NAV_R)) {
                    continue;
                }
                navPrev[idx] = cur;
                navQueue[tail++] = idx;
                int d = Math.abs(nx - gx) + Math.abs(ny - gy);
                if (d < bestD) {
                    bestD = d;
                    best = idx;
                }
            }
        }
        // Walk back from the end to the cell 3 steps after the start
        java.util.ArrayList<Integer> path = new java.util.ArrayList<>();
        for (int c = best; c >= 0; c = navPrev[c]) {
            path.add(c);
        }
        int pick = path.get(Math.max(0, path.size() - 4));
        return new double[]{(pc + pick % NAV_N - NAV_R + 0.5) * ts, (pr + pick / NAV_N - NAV_R + 0.8) * ts};
    }
    private Unit ignored, lastBest;
    private double ignoreTimer;

    /** Live autopilot (debug panel): click script, optional captures, and the shaman driven in its mode. */
    private void liveUpdate(double dt) {
        clicks();
        if (periodicShots && t >= nextShot) {
            nextShot = t + 6;
            captureRequested = shots != null;
        }
        World w = gc.getScreen() instanceof PlayScreen ps ? ps.world : null;
        if (w == null || w.player == null || w.player.dead || w.paused) {
            return;
        }
        if (t >= nextLog) {
            nextLog = t + 10;
            System.out.printf("[AP] live %s: lv=%d army=%d/%d hp=%.0f/%.0f kills=%d bosses=%d%n", mode(), w.level, w.army.size(), w.army.cap,
                    w.player.hp, w.player.maxHp, w.stats.kills, w.stats.bossesKilled);
        }
        if (TRAVEL) {
            travel(w, dt);
        } else if (FLY) {
            fly(w);
        } else if (PHOENIX_HUNT) {
            huntPhoenix(w, dt);
        } else if (MERCHANT) {
            toMerchant(w);
        } else if (!IDLE) {
            drive(w, dt);
        }
    }

    /** Run a click script (jn.autopilot.clicks syntax), its times counted from now. */
    public void runClicks(String spec) {
        double[][] c = parseClicks(spec);
        for (double[] e : c) {
            e[0] += t;
        }
        clicks = c;
        nextClick = 0;
    }

    /** Release every key the autopilot may hold (when it is stopped). */
    public void stop() {
        release();
        gc.keyH.inject(KeyEvent.VK_SPACE, false);
    }

    private void drive(World w, double dt) {
        thinkTimer -= dt;
        Unit pl = w.player;
        ignoreTimer -= dt;
        if (escapeTimer > 0) {
            escapeTimer -= dt;
        } else if (thinkTimer <= 0 && (dx != 0 || dy != 0)) {
            if (Math.hypot(pl.x - lastX, pl.y - lastY) < w.ts * 0.2) {
                stuckTimer += 0.3;
            } else {
                stuckTimer = 0;
            }
            lastX = pl.x;
            lastY = pl.y;
            if (stuckTimer > 0.6) {
                // Walk sideways for a while to get around the obstacle
                stuckTimer = 0;
                escapeTimer = 1.2;
                ignored = lastBest;
                ignoreTimer = 10;
                int ndx = dy != 0 ? (Math.random() < 0.5 ? 1 : -1) : 0;
                int ndy = dx != 0 ? (Math.random() < 0.5 ? 1 : -1) : 0;
                dx = ndx;
                dy = ndy;
            }
        }
        if (escapeTimer <= 0 && thinkTimer <= 0) {
            thinkTimer = 0.3;
            Unit p = w.player;
            Unit best = null;
            double bestScore = Double.MAX_VALUE;
            int myZone = zoneOf(w, p.x, p.y);
            var zm = zones(w);
            int[] gate = zm != null && myZone >= 0 && myZone < zm.zones ? zm.gate[myZone] : null;
            // -Djn.autopilot.mode=boss: stay at the zone boss's lair and fight it every time it comes back
            boolean gateOpen = !BOSS_MODE && gate != null && !w.gc.tileM.isSolidTile(gate[0], gate[1]);
            boolean strong = BOSS_MODE || w.army.size() >= w.army.cap - 1 && w.level >= 5 + myZone * 5;
            Unit boss = null;
            // Strength of the army (total health x total damage), to stay away from packs that would wipe it
            double armyHp = p.maxHp * 0.25, armyDmg = p.dmg;      // the shaman stays behind his army
            for (Unit m : w.army.minions) {
                armyHp += m.maxHp;
                armyDmg += m.dmg;
            }
            for (Unit h : w.army.heroes) {
                armyHp += h.maxHp;
                armyDmg += h.dmg;
            }
            double armyPower = armyHp * armyDmg;
            for (Unit u : w.units) {
                if (u.team != Unit.TEAM_WILD || u.dead) {
                    continue;
                }
                if (zoneOf(w, u.x, u.y) != myZone) {
                    continue;
                }
                if (u.boss) {
                    boss = u;
                    continue;
                }
                if (u == ignored && ignoreTimer > 0) {
                    continue;
                }
                double d = p.distanceTo(u);
                // Prefer packs much weaker than the army (a pack of the next species is a coin flip)
                int n = u.pack != null ? Math.max(1, u.pack.members.size()) : 1;
                double packPower = u.maxHp * u.dmg * n * n;
                double danger = 4 * packPower / Math.max(1, armyPower);
                double score = d * (1 + danger);
                if (score < bestScore) {
                    bestScore = score;
                    best = u;
                }
            }
            if (strong && boss != null) {
                best = boss;
            }
            int[] lair = zm != null && myZone >= 0 && myZone < zm.zones ? zm.boss[myZone] : null;
            if (BOSS_MODE && boss == null && lair != null && Math.hypot(lair[0] * w.ts - p.x, lair[1] * w.ts - p.y) > w.ts * 6) {
                best = null;        // wait at the lair (the boss appears when its timer is over)
                roamX = lair[0] * w.ts + w.ts / 2.0;
                roamY = lair[1] * w.ts + w.ts / 2.0;
                roamTimer = 1;
            }
            lastBest = best;
            double tx = p.x, ty = p.y;
            if (strong && gateOpen && p.hpRatio() >= 0.35) {
                // Walk through the gate, away from the boss arena
                int[] b = zm.boss[myZone];
                double dxg = gate[0] - (b != null ? b[0] : gate[0]), dyg = gate[1] - (b != null ? b[1] : gate[1]);
                double len = Math.max(0.01, Math.hypot(dxg, dyg));
                tx = (gate[0] + dxg / len * 5) * w.ts;
                ty = (gate[1] + dyg / len * 5) * w.ts;
                best = null;
            } else if (p.hpRatio() < 0.35 && best != null) {
                tx = p.x - (best.x - p.x);
                ty = p.y - (best.y - p.y);
                gc.keyH.inject(KeyEvent.VK_SPACE, true);
            } else if (best != null) {
                tx = best.x;
                ty = best.y;
            } else {
                // Nothing to fight around: roam to a random spot
                roamTimer -= 0.3;
                if (roamTimer <= 0) {
                    roamTimer = 8;
                    double a = Math.random() * Math.PI * 2;
                    roamX = p.x + Math.cos(a) * w.ts * 25;
                    roamY = p.y + Math.sin(a) * w.ts * 25;
                }
                tx = roamX;
                ty = roamY;
            }
            if (p.hpRatio() >= 0.35 && Math.hypot(tx - p.x, ty - p.y) > w.ts * 2.5) {
                double[] step = navStep(w, tx, ty);
                tx = step[0];
                ty = step[1];
            }
            double ddx = tx - p.x, ddy = ty - p.y;
            dx = Math.abs(ddx) > w.ts * 0.5 ? (int) Math.signum(ddx) : 0;
            dy = Math.abs(ddy) > w.ts * 0.5 ? (int) Math.signum(ddy) : 0;
            if (Math.random() < 0.1) {
                dx = (int) (Math.random() * 3) - 1;
            }
        }
        boolean fighting = pl.combatTimer < 1;
        gc.keyH.inject(KeyEvent.VK_1, fighting && pl.hpRatio() < 0.6 && thinkTimer > 0.15);
        gc.keyH.inject(KeyEvent.VK_2, fighting && thinkTimer > 0.15);
        gc.keyH.inject(KeyEvent.VK_3, fighting && thinkTimer > 0.15);
        if (thinkTimer < 0.25) {
            gc.keyH.inject(KeyEvent.VK_SPACE, false);
        }
        gc.keyH.inject(KeyEvent.VK_D, dx > 0);
        gc.keyH.inject(KeyEvent.VK_Q, dx < 0);
        gc.keyH.inject(KeyEvent.VK_S, dy > 0);
        gc.keyH.inject(KeyEvent.VK_Z, dy < 0);
    }

    private static com.example.app.world.WorldInfo zones(World w) {
        return w.mode instanceof AdventureMode am ? am.info() : null;
    }

    private static int zoneOf(World w, double x, double y) {
        var zm = zones(w);
        return w.mode instanceof AdventureMode am ? am.zoneAt(x, y) : 0;
    }

    // ------------------------------------------------------------------ TRAVEL MODE

    /** -Djn.autopilot.mode=travel: invulnerable shaman following the road through every zone. */
    private boolean TRAVEL = "travel".equals(System.getProperty("jn.autopilot.mode"));
    private boolean BOSS_MODE = "boss".equals(System.getProperty("jn.autopilot.mode"));
    /** -Djn.autopilot.mode=idle: the shaman stands still (clicks and key presses only). */
    private boolean IDLE = "idle".equals(System.getProperty("jn.autopilot.mode"));
    /** -Djn.autopilot.mode=merchant: walk to the flock -Djn.startRoost=<flock> and stop within trade reach. */
    private boolean MERCHANT = "merchant".equals(System.getProperty("jn.autopilot.mode"));

    /** -Djn.autopilot.mode=fly: fly straight to the islet chosen by -Djn.feathers, then stand there. */
    private boolean FLY = "fly".equals(System.getProperty("jn.autopilot.mode"));
    /** -Djn.autopilot.mode=phoenix: walk to the Ashborn Phoenix and fight it (drive mode once close). */
    private boolean PHOENIX_HUNT = "phoenix".equals(System.getProperty("jn.autopilot.mode"));
    private boolean landed;

    private void fly(World w) {
        if (!(w.mode instanceof com.example.app.game.AdventureMode adv) || adv.flyIslet < 0) {
            return;
        }
        int[] s = adv.info().islands.get(adv.flyIslet);
        steer(w, s[0] * w.ts + w.ts / 2.0, s[1] * w.ts + w.ts / 2.0, landed);
        boolean onLand = !w.gc.tileM.isWaterTile((int) (w.player.x / w.ts), (int) ((w.player.y - 2) / w.ts));
        if (!landed && onLand && Math.hypot(w.player.x / w.ts - s[0], w.player.y / w.ts - s[1]) < Math.max(3, s[2] * 0.5)) {
            landed = true;
            System.out.printf("[FLY] landed on islet %d at tile %d,%d (t=%.0f s), zone %d%n", adv.flyIslet, (int) (w.player.x / w.ts),
                    (int) (w.player.y / w.ts), t, adv.zoneAt(w.player.x, w.player.y));
        }
    }

    private void huntPhoenix(World w, double dt) {
        if (!(w.mode instanceof com.example.app.game.AdventureMode adv)) {
            return;
        }
        var ph = adv.phoenix();
        if (ph.state() == com.example.app.game.Phoenix.State.FLYING && "fly".equals(System.getProperty("jn.phoenix"))) {
            watchFlight(w, adv, ph);
            return;
        }
        // Walk right up to it (the shaman attacks what is in reach); stand still while it flies or is gone
        Unit u = ph.unit();
        boolean close = u != null && w.player.distanceTo(u) < u.radius + w.ts * 0.6;
        steer(w, ph.x(), ph.y(), close || ph.state() != com.example.app.game.Phoenix.State.PERCHED);
    }

    private boolean flightJump;
    private int flightShots;
    private double flightShotTimer;

    /** -Djn.phoenix=fly: wait on the main island under the phoenix's path, and capture it as it passes over. */
    private void watchFlight(World w, com.example.app.game.AdventureMode adv, com.example.app.game.Phoenix ph) {
        steer(w, 0, 0, true);
        if (!flightJump) {
            for (double s = 8; s < 60 && !flightJump; s += 1) {
                double[] q = ph.pointAhead(s);
                int c = (int) (q[0] / w.ts), r = (int) (q[1] / w.ts);
                if (adv.zoneAt(q[0], q[1]) >= 0 && !w.gc.tileM.isSolidTile(c, r) && !w.gc.tileM.isSolidTile(c, r - 1)) {
                    w.player.setPosition(q[0], q[1] + w.ts * 2);
                    flightJump = true;
                    System.out.printf("[AP] waiting under the phoenix's path at tile %d,%d, zone %d (it passes in about %.0f s)%n", c, r, adv.zoneAt(q[0], q[1]), s);
                }
            }
            return;
        }
        flightShotTimer -= 1.0 / 60;
        double sx = ph.x() - w.camera.getCameraWorldX(), sy = ph.y() - ph.altitude() - w.camera.getCameraWorldY();
        if (flightShots < 4 && flightShotTimer <= 0 && sx > 40 && sx < w.gc.screenWidth - 40 && sy > 40 && sy < w.gc.screenHeight - 40) {
            captureRequested = shots != null;
            flightShots++;
            flightShotTimer = 0.35;
        }
    }

    private void steer(World w, double x, double y, boolean stop) {
        double ddx = x - w.player.x, ddy = y - w.player.y;
        gc.keyH.inject(KeyEvent.VK_D, !stop && ddx > w.ts * 0.3);
        gc.keyH.inject(KeyEvent.VK_Q, !stop && ddx < -w.ts * 0.3);
        gc.keyH.inject(KeyEvent.VK_S, !stop && ddy > w.ts * 0.3);
        gc.keyH.inject(KeyEvent.VK_Z, !stop && ddy < -w.ts * 0.3);
    }

    private void toMerchant(World w) {
        if (!(w.mode instanceof com.example.app.game.AdventureMode adv)) {
            return;
        }
        var m = adv.merchants();
        int f = Integer.getInteger("jn.startRoost", 0);
        boolean there = m.tradeable() >= 0 || !m.isPlaced(f);
        double ddx = m.x(f) - w.player.x, ddy = m.y(f) - w.player.y;
        gc.keyH.inject(KeyEvent.VK_D, !there && ddx > w.ts * 0.3);
        gc.keyH.inject(KeyEvent.VK_Q, !there && ddx < -w.ts * 0.3);
        gc.keyH.inject(KeyEvent.VK_S, !there && ddy > w.ts * 0.3);
        gc.keyH.inject(KeyEvent.VK_Z, !there && ddy < -w.ts * 0.3);
    }
    private java.util.List<int[]> waypoints;
    private int wpIndex, travelZone = -2;
    private double zoneEnterTime, travelStuck, travelSide;
    private double wpSince;      // seconds spent heading for the current waypoint
    private int wpWatched = -1, travelJumps;
    private double lastTx, lastTy;

    private void travel(World w, double dt) {
        Unit p = w.player;
        p.hp = p.maxHp;
        if (waypoints == null) {
            waypoints = loadWaypoints(w);
            System.out.println("[TRAVEL] " + waypoints.size() + " waypoints");
        }
        int zone = zoneOf(w, p.x, p.y);
        if (zone >= 0 && zone != travelZone) {
            if (travelZone >= 0) {
                System.out.printf("[TRAVEL] zone %d -> %d after %.0f s%n", travelZone, zone, t - zoneEnterTime);
            }
            travelZone = zone;
            zoneEnterTime = t;
        }
        if (wpIndex >= waypoints.size()) {
            release();
            return;
        }
        int[] wp = waypoints.get(wpIndex);
        double tx = wp[0] * w.ts + w.ts / 2.0, ty = wp[1] * w.ts + w.ts / 2.0;
        // Caught on an obstacle for 15 s (the steering below is simple): log the spot and jump to the waypoint
        if (wpIndex != wpWatched) {
            wpWatched = wpIndex;
            wpSince = 0;
        }
        wpSince += dt;
        if (wpSince > 15) {
            travelJumps++;
            System.out.printf("[TRAVEL] stuck 15 s at tile %d,%d before waypoint %d (%d,%d): jump %d%n", (int) (p.x / w.ts), (int) (p.y / w.ts),
                    wpIndex, wp[0], wp[1], travelJumps);
            p.setPosition(tx, wp[1] * w.ts + w.ts * 0.8);
            wpSince = 0;
            return;
        }
        if (p.distanceTo(tx, ty) < w.ts * 1.5) {
            wpIndex++;
            if (wpIndex == waypoints.size()) {
                System.out.printf("[TRAVEL] end of road at t=%.0f s (zone %d, %.0f s in it), %d jumps%n", t, zone, t - zoneEnterTime, travelJumps);
            }
            return;
        }
        // Follow a walkable path to the waypoint (roads bend around cliffs and lakes)
        if (p.distanceTo(tx, ty) > w.ts * 2.5) {
            double[] step = navStep(w, tx, ty);
            tx = step[0];
            ty = step[1];
        }
        // Stuck: side-step for a moment
        if (Math.hypot(p.x - lastTx, p.y - lastTy) < 1) {
            travelStuck += dt;
        } else {
            travelStuck = 0;
        }
        lastTx = p.x;
        lastTy = p.y;
        if (travelSide > 0) {
            // Keep the side-step keys pressed for a moment
            travelSide -= dt;
            return;
        }
        double ddx = tx - p.x, ddy = ty - p.y;
        // Small dead zone: the feet must reach the path cell, not just come near it
        dx = Math.abs(ddx) > w.ts * 0.1 ? (int) Math.signum(ddx) : 0;
        dy = Math.abs(ddy) > w.ts * 0.1 ? (int) Math.signum(ddy) : 0;
        if (travelStuck > 0.5) {
            // Stuck: walk sideways (perpendicular to the wanted direction) for a moment
            travelSide = 0.6;
            travelStuck = 0;
            int s = Math.random() < 0.5 ? 1 : -1;
            int ndx = dy != 0 ? s : 0, ndy = dx != 0 ? s : 0;
            if (dx != 0 && dy != 0) {
                ndx = -dx;
                ndy = 0;
            }
            if (ndx == 0 && ndy == 0) {
                ndx = s;
            }
            dx = ndx;
            dy = ndy;
        }
        gc.keyH.inject(KeyEvent.VK_D, dx > 0);
        gc.keyH.inject(KeyEvent.VK_Q, dx < 0);
        gc.keyH.inject(KeyEvent.VK_S, dy > 0);
        gc.keyH.inject(KeyEvent.VK_Z, dy < 0);
    }

    private void release() {
        gc.keyH.inject(KeyEvent.VK_D, false);
        gc.keyH.inject(KeyEvent.VK_Q, false);
        gc.keyH.inject(KeyEvent.VK_S, false);
        gc.keyH.inject(KeyEvent.VK_Z, false);
    }

    /** road.txt of the world (col,row per line), else gate centers then the last boss. */
    private java.util.List<int[]> loadWaypoints(World w) {
        java.util.List<int[]> list = new java.util.ArrayList<>();
        var info = zones(w);
        if (info == null) {
            return list;
        }
        java.nio.file.Path road = info.dir.resolve("road.txt");
        try {
            if (java.nio.file.Files.exists(road)) {
                for (String line : java.nio.file.Files.readAllLines(road)) {
                    String[] p = line.split(",");
                    if (p.length == 2) {
                        list.add(new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())});
                    }
                }
                return list;
            }
        } catch (Exception e) {
            list.clear();
        }
        for (int z = 0; z < info.zones; z++) {
            if (info.gate[z] != null) {
                list.add(info.gate[z]);
            } else if (info.boss[z] != null) {
                list.add(info.boss[z]);
            }
        }
        return list;
    }

    private com.example.app.game.GameMode newMode() {
        return "endless".equals(System.getProperty("jn.mode")) ? new com.example.app.game.EndlessMode() : new AdventureMode();
    }

    public boolean consumeCaptureRequest() {
        boolean r = captureRequested;
        captureRequested = false;
        return r;
    }

    public void saveFrame(BufferedImage frame) {
        try {
            File f = new File(shots, String.format("frame_%02d.png", shotIndex++));
            ImageIO.write(frame, "png", f);
            System.out.println("[AP] saved " + f.getAbsolutePath());
            if (Boolean.getBoolean("jn.shots.window") && gc.isShowing()) {
                // Debug: also what the game window really shows (fullscreen scaling), from the screen
                java.awt.Point p = gc.getLocationOnScreen();
                BufferedImage real = new java.awt.Robot().createScreenCapture(new java.awt.Rectangle(p.x, p.y, gc.getWidth(), gc.getHeight()));
                File w = new File(shots, String.format("window_%02d.png", shotIndex - 1));
                ImageIO.write(real, "png", w);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
