package com.example.app.game;

import com.example.app.core.Rgb;
import com.example.app.world.WorldInfo;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * The three merchant flocks (Adventure). Each one spends a season at a hidden roost of one zone of its route and
 * migrates when the season changes: it flies in V formation to its next roost at {@link #FLIGHT_TILES} tiles a
 * second, simulated wherever the shaman is and drawn in the sky layer (with ground shadows) when it crosses the view.
 * A flock trades only while it roosts, with the shaman within {@link #TRADE_TILES} tiles. Its roost in a zone is
 * roost (year + flock) % 3, so the spot changes every year. On start or resume the flocks are already at their roosts.
 */
public final class Merchants {

    // 4.20.62: every flock also sells the armor and staff of the zone it roosts in ({@link Equipment}); the Ash Ravens (zones
    // 7 to 10, the user chose "A fourth flock") sell only those, so zones 9 and 10 have theirs. The Saffron Cranes' army gear left.
    public static final String[] NAMES = {"Hearth Finches", "Saffron Cranes", "Storm Albatrosses", "Ash Ravens"};
    public static final String[] WARES = {"consumables", "no wares of their own", "travel gear", "no wares of their own"};
    /** Zone (0-based) of each flock in spring, summer, autumn and winter. */
    public static final int[][] ROUTES = {{0, 2, 1, 3}, {2, 4, 5, 3}, {5, 7, 6, 4}, {7, 9, 8, 6}};
    public static final Rgb[] COLORS = {Rgb.of(230, 120, 60), Rgb.of(255, 190, 70), Rgb.of(170, 200, 235), Rgb.of(196, 140, 240)};
    public static final int FLOCKS = 4, ON_GROUND = 5, IN_FLIGHT = 7;
    /** SaveData.roostSeen when every flock's roost is known this season (a Roost Chart). */
    public static final int ALL_SEEN = (1 << FLOCKS) - 1;
    public static final double FLIGHT_TILES = 8, TRADE_TILES = 3, SEEN_TILES = 12, ALTITUDE_TILES = 3.5;

    private final World w;
    private final WorldInfo info;
    private final Flock[] flocks = new Flock[FLOCKS];
    private long season = -1;
    private double time;

    private static final class Flock {
        final int id;
        double x, y;                  // roost or current flight position (feet, pixels)
        boolean flying;
        double fromX, fromY, toX, toY, flown, length;
        int zone = -1, roost = -1;
        final double[] bx = new double[ON_GROUND], by = new double[ON_GROUND], poseTimer = new double[ON_GROUND];
        final int[] pose = new int[ON_GROUND];
        final boolean[] left = new boolean[ON_GROUND];

        Flock(int id) {
            this.id = id;
        }
    }

    public Merchants(World w, WorldInfo info) {
        this.w = w;
        this.info = info;
        for (int f = 0; f < FLOCKS; f++) {
            flocks[f] = new Flock(f);
        }
    }

    /** Roost {zone, k, col, row} of a flock in an absolute season, or null when the world has none. */
    public int[] roostOf(int f, long seasonIndex) {
        if (info.roosts == null || info.zones == 0) {
            return null;
        }
        int zone = Math.min(info.zones - 1, ROUTES[f][(int) (seasonIndex % 4)]);
        int[][] list = zone < info.roosts.length ? info.roosts[zone] : null;
        if (list == null || list.length == 0) {
            return null;
        }
        int k = (int) ((seasonIndex / 4 + f) % list.length);
        return new int[]{zone, k, list[k][0], list[k][1]};
    }

    private double px(int col) {
        return col * w.ts + w.ts / 2.0;
    }

    private double py(int row) {
        return row * w.ts + w.ts * 0.8;
    }

    public void update(double dt, double calendar) {
        time += dt;
        long s = Weather.seasonIndex(calendar);
        if (s != season) {
            boolean first = season < 0;
            season = s;
            for (Flock fl : flocks) {
                int[] r = roostOf(fl.id, s);
                if (r == null) {
                    continue;
                }
                double tx = px(r[2]), ty = py(r[3]);
                if (first || fl.zone < 0) {
                    land(fl, tx, ty);
                } else {
                    fl.flying = true;
                    fl.fromX = fl.x;
                    fl.fromY = fl.y;
                    fl.toX = tx;
                    fl.toY = ty;
                    fl.flown = 0;
                    fl.length = Math.max(1, Math.hypot(tx - fl.x, ty - fl.y));
                    System.out.printf("[MERCHANT] %s fly from zone %d to zone %d (%.0f tiles, %.0f s)%n", NAMES[fl.id], fl.zone + 1, r[0] + 1,
                            fl.length / w.ts, fl.length / (FLIGHT_TILES * w.ts));
                }
                fl.zone = r[0];
                fl.roost = r[1];
            }
        }
        double speed = FLIGHT_TILES * w.ts;
        for (Flock fl : flocks) {
            if (fl.flying) {
                fl.flown += speed * dt;
                double t = Math.min(1, fl.flown / fl.length);
                fl.x = fl.fromX + (fl.toX - fl.fromX) * t;
                fl.y = fl.fromY + (fl.toY - fl.fromY) * t;
                if (t >= 1) {
                    land(fl, fl.toX, fl.toY);
                    System.out.printf("[MERCHANT] %s landed in zone %d (roost %d)%n", NAMES[fl.id], fl.zone + 1, fl.roost);
                }
            } else if (fl.zone >= 0) {
                animateGround(fl, dt);
            }
        }
        // Roosts seen this season (shown on the world map)
        SaveData save = SaveData.get();
        if (save.roostSeason != s) {
            save.roostSeason = s;
            save.roostSeen = 0;
        }
        Unit p = w.player;
        if (p != null && !p.dead) {
            for (Flock fl : flocks) {
                if (!fl.flying && fl.zone >= 0 && (save.roostSeen & (1 << fl.id)) == 0
                        && p.distanceTo(fl.x, fl.y) < SEEN_TILES * w.ts && w.clearLine(p.x, p.y, fl.x, fl.y)) {
                    save.roostSeen |= 1 << fl.id;
                    System.out.printf("[MERCHANT] found the %s in zone %d%n", NAMES[fl.id], fl.zone + 1);
                    w.effects.text(fl.x, fl.y - w.ts * 1.5, "The " + NAMES[fl.id] + "!", COLORS[fl.id], Effects.LARGE, 2.5);
                }
            }
        }
    }

    private void land(Flock fl, double x, double y) {
        fl.flying = false;
        fl.x = x;
        fl.y = y;
        for (int i = 0; i < ON_GROUND; i++) {
            double a = i * 2 * Math.PI / ON_GROUND + Math.random() * 0.6;
            double r = w.ts * (0.7 + Math.random() * 1.3);
            fl.bx[i] = Math.cos(a) * r;
            fl.by[i] = Math.sin(a) * r * 0.6;
            fl.left[i] = Math.random() < 0.5;
            fl.pose[i] = SkyArt.STAND;
            fl.poseTimer[i] = Math.random() * 2;
        }
    }

    /** Idle birds: stand, peck, hop a little, sometimes flap. */
    private void animateGround(Flock fl, double dt) {
        for (int i = 0; i < ON_GROUND; i++) {
            fl.poseTimer[i] -= dt;
            if (fl.poseTimer[i] > 0) {
                if (fl.pose[i] == SkyArt.HOP) {
                    fl.bx[i] += (fl.left[i] ? -1 : 1) * w.ts * 0.9 * dt;
                }
                continue;
            }
            double r = Math.random();
            if (r < 0.40) {
                fl.pose[i] = SkyArt.PECK;
                fl.poseTimer[i] = 0.3 + Math.random() * 0.5;
            } else if (r < 0.62) {
                fl.pose[i] = SkyArt.HOP;
                fl.poseTimer[i] = 0.18;
                // hop back toward the middle of the roost
                fl.left[i] = fl.bx[i] > 0 ? Math.random() < 0.75 : Math.random() < 0.25;
            } else if (r < 0.70) {
                fl.pose[i] = SkyArt.FLAP;
                fl.poseTimer[i] = 0.35;
            } else {
                fl.pose[i] = SkyArt.STAND;
                fl.poseTimer[i] = 0.8 + Math.random() * 2.2;
                if (Math.random() < 0.3) {
                    fl.left[i] = !fl.left[i];
                }
            }
        }
    }

    /** Flock the shaman can trade with (roosting, within reach), or -1. */
    public int tradeable() {
        Unit p = w.player;
        if (p == null || p.dead) {
            return -1;
        }
        for (Flock fl : flocks) {
            if (!fl.flying && fl.zone >= 0 && p.distanceTo(fl.x, fl.y) < TRADE_TILES * w.ts) {
                return fl.id;
            }
        }
        return -1;
    }

    public boolean isFlying(int f) {
        return flocks[f].flying;
    }

    public boolean isPlaced(int f) {
        return flocks[f].zone >= 0;
    }

    /** Current position (pixels): the roost, or the flock in flight. */
    public double x(int f) {
        return flocks[f].x;
    }

    public double y(int f) {
        return flocks[f].y;
    }

    public int zone(int f) {
        return flocks[f].zone;
    }

    // ------------------------------------------------------------------ DRAW

    private static final Color NEST = new Color(110, 80, 50), NEST_DARK = new Color(70, 48, 30), SHADOW = new Color(0, 0, 0, 70);

    /** Nests at every roost, birds at the roosts, shadows of the flocks in flight. */
    public void drawGround(Graphics2D g2, int camX, int camY) {
        int ts = w.ts;
        for (int[][] zoneRoosts : info.roosts) {
            if (zoneRoosts == null) {
                continue;
            }
            for (int[] r : zoneRoosts) {
                double nx = px(r[0]), ny = py(r[1]);
                if (w.isOnScreen(nx, ny, ts * 2)) {
                    drawNest(g2, (int) nx - camX, (int) ny - camY - ts / 4);
                }
            }
        }
        for (Flock fl : flocks) {
            if (fl.zone < 0) {
                continue;
            }
            if (fl.flying) {
                forEachInFlight(fl, (bx, by, i) -> {
                    if (w.isOnScreen(bx, by, ts * 2)) {
                        int s = fl.id == 0 ? 8 : fl.id == 1 ? 16 : fl.id == 3 ? 12 : 20;
                        g2.setColor(SHADOW);
                        g2.fillOval((int) bx - camX - s / 2, (int) by - camY - s / 4, s, s / 2);
                    }
                });
                continue;
            }
            if (!w.isOnScreen(fl.x, fl.y, ts * 4)) {
                continue;
            }
            for (int i = 0; i < ON_GROUND; i++) {
                BufferedImage img = SkyArt.ground(fl.id, fl.pose[i], fl.left[i]);
                int bx = (int) (fl.x + fl.bx[i]) - camX, by = (int) (fl.y + fl.by[i]) - camY;
                g2.setColor(SHADOW);
                g2.fillOval(bx - img.getWidth() / 4, by - 4, img.getWidth() / 2, 7);
                g2.drawImage(img, bx - img.getWidth() / 2, by - img.getHeight(), null);
            }
        }
    }

    private static void drawNest(Graphics2D g2, int cx, int cy) {
        g2.setColor(NEST_DARK);
        g2.fillOval(cx - 15, cy - 6, 30, 13);
        g2.setColor(NEST);
        g2.setStroke(new BasicStroke(2f));
        g2.drawOval(cx - 15, cy - 6, 30, 13);
        g2.drawLine(cx - 17, cy - 1, cx - 7, cy + 4);
        g2.drawLine(cx + 6, cy - 6, cx + 17, cy);
        g2.setColor(new Color(240, 230, 200));
        g2.fillOval(cx - 4, cy - 2, 5, 4);
        g2.fillOval(cx + 2, cy - 1, 5, 4);
    }

    /** Flocks in flight, over the night. */
    public void drawSky(Graphics2D g2, int camX, int camY) {
        int ts = w.ts;
        for (Flock fl : flocks) {
            if (!fl.flying) {
                continue;
            }
            boolean left = fl.toX < fl.fromX;
            forEachInFlight(fl, (bx, by, i) -> {
                double ay = by - ALTITUDE_TILES * ts;
                if (!w.isOnScreen(bx, ay, ts * 2)) {
                    return;
                }
                // each bird flaps for a while, then glides
                double cycle = time + i * 0.37;
                int frame = (cycle % 3.2) < 2.0 ? (int) (cycle * (fl.id == 2 ? 7 : fl.id == 1 ? 9 : fl.id == 3 ? 11 : 14)) % SkyArt.FLAP_FRAMES : SkyArt.GLIDE;
                BufferedImage img = SkyArt.flying(fl.id, frame, left);
                g2.drawImage(img, (int) bx - camX - img.getWidth() / 2, (int) ay - camY - img.getHeight() / 2, null);
            });
        }
    }

    private interface BirdSpot {
        void at(double x, double y, int i);
    }

    /** V formation: the leader at the flock's position, the others behind it on both sides. */
    private void forEachInFlight(Flock fl, BirdSpot out) {
        double dx = fl.toX - fl.fromX, dy = fl.toY - fl.fromY, len = Math.max(1, Math.hypot(dx, dy));
        double ux = dx / len, uy = dy / len;
        double gap = w.ts * (fl.id == 0 ? 0.9 : fl.id == 1 ? 1.5 : fl.id == 3 ? 1.2 : 1.9);
        for (int i = 0; i < IN_FLIGHT; i++) {
            int row = (i + 1) / 2;
            int side = i == 0 ? 0 : (i % 2 == 0 ? 1 : -1);
            double wob = Math.sin(time * 1.3 + i) * w.ts * 0.15;
            double bx = fl.x - ux * row * gap + (-uy) * side * row * gap * 0.8 + wob;
            double by = fl.y - uy * row * gap + ux * side * row * gap * 0.8;
            out.at(bx, by, i);
        }
    }
}
