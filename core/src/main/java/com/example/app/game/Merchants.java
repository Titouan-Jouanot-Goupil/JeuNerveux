package com.example.app.game;

import com.example.app.core.Rgb;
import com.example.app.world.WorldInfo;

/**
 * The three merchant flocks (Adventure). Each one spends a season at a hidden roost of one zone of its route and
 * migrates when the season changes: it flies in V formation to its next roost at {@link #FLIGHT_TILES} tiles a
 * second, simulated wherever the shaman is and drawn in the sky layer (with ground shadows) when it crosses the view.
 * A flock trades only while it roosts, with the shaman within {@link #TRADE_TILES} tiles. Its roost in a zone is
 * roost (year + flock) % 3, so the spot changes every year. On start or resume the flocks are already at their roosts.
 */
public final class Merchants {

    // Every flock also sells the armor and staff of the zone it roosts in ({@link Equipment}); the Ash Ravens (zones 7 to 10)
    // sell only those, so zones 9 and 10 have theirs.
    public static final String[] NAMES = {"Hearth Finches", "Saffron Cranes", "Storm Albatrosses", "Ash Ravens"};
    public static final String[] WARES = {"consumables", "no wares of their own", "travel gear", "no wares of their own"};
    /** Zone (0-based) of each flock in spring, summer, autumn and winter. */
    public static final int[][] ROUTES = {{0, 2, 1, 3}, {2, 4, 5, 3}, {5, 7, 6, 4}, {7, 9, 8, 6}};
    public static final Rgb[] COLORS = {Rgb.of(230, 120, 60), Rgb.of(255, 190, 70), Rgb.of(170, 200, 235), Rgb.of(196, 140, 240)};
    public static final int FLOCKS = 4, ON_GROUND = 5, IN_FLIGHT = 7;
    /** The flock of the first zones is on the maps wherever it is. */
    static final int ALWAYS_KNOWN = 0;
    /** SaveData.roostSeen when every flock's roost is known this season (a Roost Chart). */
    public static final int ALL_SEEN = (1 << FLOCKS) - 1;
    public static final double FLIGHT_TILES = 8, TRADE_TILES = 3, SEEN_TILES = 12, ALTITUDE_TILES = 3.5;

    final World w;
    final WorldInfo info;
    final Flock[] flocks = new Flock[FLOCKS];
    private long season = -1;
    double time;

    /** Ground poses of a roosting bird (the rules' numbers; CreatureArt draws them). */
    public static final int STAND = 0, PECK = 1, HOP = 2, FLAP = 3;

    static final class Flock {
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

    double px(int col) {
        return col * w.ts + w.ts / 2.0;
    }

    double py(int row) {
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
                    System.out.printf("[MERCHANT] %s fly from zone %d to zone %d (%.0f tiles, %.0f s)%n", NAMES[fl.id],
                            fl.zone + 1, r[0] + 1,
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
            fl.pose[i] = STAND;
            fl.poseTimer[i] = Math.random() * 2;
        }
    }

    /** Idle birds: stand, peck, hop a little, sometimes flap. */
    private void animateGround(Flock fl, double dt) {
        for (int i = 0; i < ON_GROUND; i++) {
            fl.poseTimer[i] -= dt;
            if (fl.poseTimer[i] > 0) {
                if (fl.pose[i] == HOP) {
                    fl.bx[i] += (fl.left[i] ? -1 : 1) * w.ts * 0.9 * dt;
                }
                continue;
            }
            double r = Math.random();
            if (r < 0.40) {
                fl.pose[i] = PECK;
                fl.poseTimer[i] = 0.3 + Math.random() * 0.5;
            } else if (r < 0.62) {
                fl.pose[i] = HOP;
                fl.poseTimer[i] = 0.18;
                // hop back toward the middle of the roost
                fl.left[i] = fl.bx[i] > 0 ? Math.random() < 0.75 : Math.random() < 0.25;
            } else if (r < 0.70) {
                fl.pose[i] = FLAP;
                fl.poseTimer[i] = 0.35;
            } else {
                fl.pose[i] = STAND;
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





    interface BirdSpot {
        void at(double x, double y, int i);
    }

    /** V formation: the leader at the flock's position, the others behind it on both sides. */
    void forEachInFlight(Flock fl, BirdSpot out) {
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
