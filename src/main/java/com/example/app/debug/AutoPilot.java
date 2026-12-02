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

    public static AutoPilot fromProperties(GameCanvas gc) {
        String d = System.getProperty("jn.autopilot");
        if (d == null) {
            return null;
        }
        String dir = System.getProperty("jn.shots");
        return new AutoPilot(gc, Double.parseDouble(d), dir == null ? null : new File(dir));
    }

    private AutoPilot(GameCanvas gc, double duration, File shots) {
        this.gc = gc;
        this.duration = duration;
        this.shots = shots;
        if (shots != null) {
            shots.mkdirs();
        }
    }

    /** Called every frame, before the screen update. */
    public void update(double dt) {
        t += dt;
        if (!started && t > 0.8) {
            started = true;
            if (gc.editorMode) {
                gc.openMapDrawer();
            } else {
                gc.startRun(newMode());
            }
        }
        if (t >= nextShot) {
            nextShot += 6;
            captureRequested = shots != null;
        }
        if (gc.getScreen() instanceof com.example.app.screen.RunEndScreen) {
            endScreenTimer += dt;
            if (endScreenTimer > 0.5 && endScreenTimer - dt <= 0.5) {
                captureRequested = shots != null;
                System.out.println("[AP] run ended");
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
            drive(w, dt);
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
                System.out.printf("[AP] t=%.0f fps=%d units=%d lv=%d army=%d/%d heroes=%d hp=%.0f/%.0f kills=%d zone=%d bosses=%d%n", t, gc.getFps(),
                        w.units.size(), w.level, w.army.size(), w.army.cap, w.heroes.deployedCount(), w.player.hp, w.player.maxHp, w.stats.kills,
                        zoneOf(w, w.player.x, w.player.y), w.stats.bossesKilled);
            }
        }
        if (t > duration) {
            System.out.println("[AP] done");
            System.exit(0);
        }
    }

    private double lastX, lastY, stuckTimer, escapeTimer;
    private Unit ignored, lastBest;
    private double ignoreTimer;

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
            double[] gate = zm != null && myZone >= 0 ? zm.gateCenter(myZone) : null;
            boolean gateOpen = gate != null && !w.gc.tileM.isSolidTile((int) gate[0], (int) gate[1]);
            boolean strong = w.army.size() >= w.army.cap - 1 && w.level >= 5 + myZone * 5;
            Unit boss = null;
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
                // Prefer weak animals unless the army is big
                double danger = u.maxHp / Math.max(1, 60 + w.army.size() * 40.0);
                double score = d * (1 + danger);
                if (score < bestScore) {
                    bestScore = score;
                    best = u;
                }
            }
            if (strong && boss != null) {
                best = boss;
            }
            lastBest = best;
            double tx = p.x, ty = p.y;
            if (strong && gateOpen && p.hpRatio() >= 0.35) {
                // Walk through the gate, away from the boss arena
                int[] b = zm.bossTile[myZone];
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

    private static com.example.app.game.ZoneMap zones(World w) {
        return w.mode instanceof AdventureMode am ? am.zones() : null;
    }

    private static int zoneOf(World w, double x, double y) {
        var zm = zones(w);
        return zm == null ? 0 : zm.zoneAtWorld(x, y, w.ts);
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
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
