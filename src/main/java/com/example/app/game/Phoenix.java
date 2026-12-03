package com.example.app.game;

import com.example.app.world.WorldInfo;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * The Ashborn Phoenix, a legend of the sea (Adventure). It is always simulated, outside the world's units: it perches
 * on an islet for 90 to 180 s, then flies to another one (far ones preferred) along a curve at about 11 tiles a
 * second, flapping and gliding, high in the sky layer with a ground shadow and a tail of flames (it can be seen
 * from the main island when it passes the coast). Perched with the shaman within {@link #UNIT_TILES} tiles, it is
 * a wild unit that can be fought: it does not take off while fighting and heals in flight. It rises from its ashes
 * once per fight (see World.damage), and comes back on a random islet 5 minutes after its death, never stronger.
 */
public final class Phoenix {

    public static final String ID = "ashborn_phoenix";
    public static final double PERCH_MIN = 90, PERCH_MAX = 180, SPEED_TILES = 11;
    /** Seconds before it comes back after its death (debug: -Djn.phoenixRespawn=<s>). */
    public static final double RESPAWN = Double.parseDouble(System.getProperty("jn.phoenixRespawn", "300"));
    /** Debug: -Djn.weakPhoenix makes it easy to beat (to test its rebirth, death and return). */
    private static final boolean WEAK = Boolean.getBoolean("jn.weakPhoenix");
    /** A unit while perched with the shaman this close; the unit leaves beyond UNIT_TILES + 10 (not in a fight). */
    public static final double UNIT_TILES = 45;
    /** The species becomes known (bestiary) when seen this close. */
    public static final double SEEN_TILES = 14;
    public static final double ALTITUDE_TILES = 4.5, REBIRTH_HP = 0.5, LEASH_TILES = 6;
    /** It does not take off within this many seconds of a hit. */
    private static final double CALM_BEFORE_FLIGHT = 10;
    private static final Color GLOW = new Color(255, 150, 40);

    public enum State { PERCHED, FLYING, DEAD }

    private final World w;
    private final WorldInfo info;
    public final AnimalType type = AnimalType.byId(ID);
    private State state = State.PERCHED;
    private int islet, from;
    /** Ground position (pixels); in flight the bird is drawn ALTITUDE above it. */
    private double x, y;
    private double perchTimer, respawnTimer;
    private double ax, ay, bx, by, kx, ky, t, length;
    private double flapClock, phaseTimer, alt;
    private boolean gliding, left;
    private Unit unit;
    private double hpRatio = 1;
    private boolean announced;
    private double logTimer;
    // Flame tail (world pixels)
    private final List<double[]> embers = new ArrayList<>();

    public Phoenix(World w, WorldInfo info) {
        this.w = w;
        this.info = info;
    }

    public boolean exists() {
        return !info.islands.isEmpty();
    }

    /** Start of a run: perched on a random islet, or dead with `respawnLeft` seconds to go (from the saved run). */
    public void start(double respawnLeft, int preferredIslet) {
        if (!exists()) {
            state = State.DEAD;
            respawnTimer = Double.MAX_VALUE;
            return;
        }
        if (respawnLeft > 0) {
            state = State.DEAD;
            respawnTimer = respawnLeft;
            islet = Math.max(0, Math.min(info.islands.size() - 1, preferredIslet));
            System.out.printf("[PHOENIX] back in %.0f s%n", respawnLeft);
            return;
        }
        perch(preferredIslet >= 0 && preferredIslet < info.islands.size() ? preferredIslet : (int) (Math.random() * info.islands.size()),
                PERCH_MIN + Math.random() * (PERCH_MAX - PERCH_MIN));
    }

    public State state() {
        return state;
    }

    public Unit unit() {
        return unit != null && !unit.dead ? unit : null;
    }

    public boolean isUnit(Unit u) {
        return u != null && u == unit;
    }

    public int islet() {
        return islet;
    }

    /** Seconds before it comes back (0 while alive), for the saved run. */
    public double respawnLeft() {
        return state == State.DEAD ? Math.max(0, respawnTimer) : 0;
    }

    /** Ground position (pixels). */
    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    /** Islet closest to a world position (pixels). */
    public int nearestIslet(double px, double py) {
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < info.islands.size(); i++) {
            int[] s = info.islands.get(i);
            double d = Math.hypot(s[0] * w.ts - px, s[1] * w.ts - py);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        return best;
    }

    /** Debug: perch now on islet i for `seconds`. */
    public void perchNow(int i, double seconds) {
        removeUnit();
        perch(i, seconds);
    }

    private void perch(int i, double seconds) {
        islet = i;
        int[] s = info.islands.get(i);
        int[] spot = landingSpot(s);
        x = spot[0] * w.ts + w.ts / 2.0;
        y = spot[1] * w.ts + w.ts * 0.8;
        state = State.PERCHED;
        perchTimer = seconds;
        alt = 0;
        System.out.printf("[PHOENIX] perched on islet %d (tile %d,%d) for %.0f s%n", i, spot[0], spot[1], seconds);
    }

    /** A land tile near the islet's centre (its centre if walkable). */
    private int[] landingSpot(int[] s) {
        var tm = w.gc.tileM;
        for (int r = 0; r <= s[2]; r++) {
            for (int dr = -r; dr <= r; dr++) {
                for (int dc = -r; dc <= r; dc++) {
                    if (Math.max(Math.abs(dr), Math.abs(dc)) != r) {
                        continue;
                    }
                    int c = s[0] + dc, row = s[1] + dr;
                    if (!tm.isSolidTile(c, row) && !tm.isSolidTile(c, row - 1)) {
                        return new int[]{c, row};
                    }
                }
            }
        }
        return new int[]{s[0], s[1]};
    }

    // ------------------------------------------------------------------ UPDATE

    public void update(double dt) {
        if (!exists()) {
            return;
        }
        updateEmbers(dt);
        Unit p = w.player;
        switch (state) {
            case DEAD -> {
                respawnTimer -= dt;
                if (respawnTimer <= 0) {
                    // Reborn on another islet, as strong as before
                    int n = info.islands.size();
                    int i = n > 1 ? (islet + 1 + (int) (Math.random() * (n - 1))) % n : 0;
                    System.out.printf("[PHOENIX] reborn (t=%.0f s)%n", w.stats.time);
                    perch(i, PERCH_MIN + Math.random() * (PERCH_MAX - PERCH_MIN));
                }
            }
            case PERCHED -> {
                if (unit != null && unit.dead) {
                    onKilled(unit);
                    return;
                }
                double d = p == null || p.dead ? Double.MAX_VALUE : Math.hypot(p.x - x, p.y - y);
                if (unit == null && d < UNIT_TILES * w.ts && !w.ending) {
                    spawnUnit();
                } else if (unit != null && d > (UNIT_TILES + 10) * w.ts && !fighting()) {
                    removeUnit();
                }
                if (unit == null) {
                    hpRatio = Math.min(1, hpRatio + dt * 0.02);
                } else {
                    x = unit.x;
                    y = unit.y;
                    left = unit.facingLeft;
                }
                perchTimer -= dt;
                if (perchTimer <= 0 && !fighting()) {
                    takeOff();
                }
            }
            case FLYING -> fly(dt);
        }
        if (!announced && p != null && state != State.DEAD && Math.hypot(p.x - x, p.y - (y - alt)) < SEEN_TILES * w.ts) {
            announced = true;
            if (!w.isDiscovered(type)) {
                w.discoverType(type);
                System.out.println("[PHOENIX] seen by the shaman: added to the bestiary");
            }
        }
    }

    private boolean fighting() {
        return unit != null && !unit.dead && (unit.combatTimer < CALM_BEFORE_FLIGHT || (unit.pack != null && unit.pack.aggro));
    }

    private void spawnUnit() {
        WildPack pack = w.spawnPack(type, x, y, 1, LEASH_TILES);
        pack.zone = type.zone;
        unit = pack.members.getFirst();
        if (WEAK) {
            unit.rescale(300 / unit.maxHp, 0.01);
        }
        unit.hp = unit.maxHp * hpRatio;
        unit.facingLeft = left;
    }

    private void removeUnit() {
        if (unit != null) {
            if (!unit.dead) {
                hpRatio = unit.hpRatio();
                x = unit.x;
                y = unit.y;
            }
            if (unit.pack != null) {
                w.removePack(unit.pack);
            }
            unit = null;
        }
    }

    /** The phoenix fell (to the party: Adventure counts the rewards; or to anything else). */
    public void onKilled(Unit victim) {
        if (victim != unit || state == State.DEAD) {
            return;
        }
        unit = null;
        state = State.DEAD;
        respawnTimer = RESPAWN;
        hpRatio = 1;
        System.out.printf("[PHOENIX] defeated on islet %d, back in %.0f s on another islet (t=%.0f s)%n", islet, RESPAWN, w.stats.time);
    }

    private void takeOff() {
        removeUnit();
        hpRatio = 1;       // it heals in flight
        int n = info.islands.size();
        if (n < 2) {
            perchTimer = PERCH_MIN;
            return;
        }
        // Another islet, far ones preferred (weight = distance squared)
        double[] weight = new double[n];
        double total = 0;
        for (int i = 0; i < n; i++) {
            if (i != islet) {
                int[] s = info.islands.get(i);
                double d = Math.hypot(s[0] * w.ts - x, s[1] * w.ts - y);
                weight[i] = d * d;
                total += weight[i];
            }
        }
        double roll = Math.random() * total;
        int dest = islet == 0 ? 1 : 0;
        for (int i = 0; i < n; i++) {
            roll -= weight[i];
            if (weight[i] > 0 && roll < 0) {
                dest = i;
                break;
            }
        }
        int[] spot = landingSpot(info.islands.get(dest));
        ax = x;
        ay = y;
        bx = spot[0] * w.ts + w.ts / 2.0;
        by = spot[1] * w.ts + w.ts * 0.8;
        double dx = bx - ax, dy = by - ay, chord = Math.max(1, Math.hypot(dx, dy));
        // A curved path: the control point off to one side
        double side = (Math.random() < 0.5 ? -1 : 1) * (0.2 + Math.random() * 0.2) * chord;
        kx = (ax + bx) / 2 - dy / chord * side;
        ky = (ay + by) / 2 + dx / chord * side;
        length = chord * (1 + 0.6 * Math.pow(Math.abs(side) / chord, 2) * 4 / 3);
        t = 0;
        from = islet;
        islet = dest;
        state = State.FLYING;
        gliding = false;
        phaseTimer = 1.2;
        System.out.printf("[PHOENIX] takes off from islet %d to islet %d (%.0f tiles, about %.0f s)%n", from, dest,
                length / w.ts, length / (SPEED_TILES * w.ts));
    }

    private void fly(double dt) {
        t = Math.min(1, t + SPEED_TILES * w.ts * dt / length);
        double u = 1 - t;
        double nx = u * u * ax + 2 * u * t * kx + t * t * bx;
        double ny = u * u * ay + 2 * u * t * ky + t * t * by;
        if (Math.abs(nx - x) > 0.5) {
            left = nx < x;
        }
        x = nx;
        y = ny;
        // Climb after take-off, glide down to land
        double ALT = ALTITUDE_TILES * w.ts;
        alt = ALT * Math.min(1, Math.min(t * 8, (1 - t) * 6));
        // Flap and glide phases (always flapping while climbing)
        phaseTimer -= dt;
        if (phaseTimer <= 0) {
            gliding = !gliding;
            phaseTimer = gliding ? 1.4 + Math.random() * 1.6 : 1.0 + Math.random() * 0.8;
        }
        boolean flapping = !gliding || t < 0.12 || t > 0.9;
        if (flapping) {
            flapClock += dt * (t > 0.9 ? 1.4 : 1.0);
        }
        // Flame tail
        if (Math.random() < dt * 40) {
            embers.add(new double[]{x + (Math.random() - 0.5) * w.ts * 0.6, y - alt + (Math.random() - 0.5) * w.ts * 0.4,
                    0.5 + Math.random() * 0.6, 0, Math.random()});
        }
        if ((logTimer -= dt) <= 0) {
            logTimer = 10;
            Unit p = w.player;
            System.out.printf("[PHOENIX] flying at tile %d,%d (%.0f%%)%s%n", (int) (x / w.ts), (int) (y / w.ts), t * 100,
                    p == null ? "" : String.format(" %.0f tiles from the shaman", Math.hypot(p.x - x, p.y - y) / w.ts));
        }
        if (t >= 1) {
            perch(islet, PERCH_MIN + Math.random() * (PERCH_MAX - PERCH_MIN));
            hpRatio = 1;
        }
    }

    private void updateEmbers(double dt) {
        for (int i = embers.size() - 1; i >= 0; i--) {
            double[] e = embers.get(i);
            e[3] += dt;
            e[1] -= w.ts * 0.6 * dt;     // embers rise
            if (e[3] >= e[2]) {
                embers.remove(i);
            }
        }
    }

    // ------------------------------------------------------------------ DRAW

    /** Ground layer: the flight shadow, and a glow under the perched phoenix. */
    public void drawGround(Graphics2D g2, int camX, int camY) {
        if (state == State.DEAD) {
            return;
        }
        int sx = (int) x - camX, sy = (int) y - camY;
        if (sx < -300 || sy < -300 || sx > w.gc.screenWidth + 300 || sy > w.gc.screenHeight + 300) {
            return;
        }
        if (state == State.FLYING) {
            double k = 1 - 0.4 * alt / (ALTITUDE_TILES * w.ts);
            int sw = (int) (w.ts * 2.2 * k), sh = (int) (w.ts * 0.6 * k);
            g2.setColor(new Color(0, 0, 0, 70));
            g2.fillOval(sx - sw / 2, sy - sh / 2, sw, sh);
            return;
        }
        // Perched: a warm glow on the ground
        int r = (int) (w.ts * 2.2);
        g2.setPaint(new RadialGradientPaint(sx, sy, r, new float[]{0f, 1f},
                new Color[]{new Color(255, 140, 40, 90), new Color(255, 140, 40, 0)}));
        g2.fillOval(sx - r, sy - r, r * 2, r * 2);
        if (unit == null) {
            // Not a unit (the shaman is far): its sprite, without a health bar
            int px = (int) (type.size * w.ts);
            int frame = ((int) (w.time * 3)) % 2;
            BufferedImage img = Assets.animal(type, left, Assets.V_NORMAL, px, frame);
            g2.drawImage(img, sx - img.getWidth() / 2, sy - (int) (img.getHeight() * 0.95), null);
        }
    }

    /** Sky layer: the flying phoenix, its glow and its tail of flames. */
    public void drawSky(Graphics2D g2, int camX, int camY) {
        for (double[] e : embers) {
            int ex = (int) e[0] - camX, ey = (int) e[1] - camY;
            double k = 1 - e[3] / e[2];
            int size = (int) (3 + 5 * k);
            g2.setColor(new Color(255, (int) (120 + 120 * e[4] * k), 40, (int) (220 * k)));
            g2.fillRect(ex - size / 2, ey - size / 2, size, size);
        }
        if (state != State.FLYING) {
            return;
        }
        int sx = (int) x - camX, sy = (int) (y - alt) - camY;
        if (sx < -200 || sy < -200 || sx > w.gc.screenWidth + 200 || sy > w.gc.screenHeight + 200) {
            return;
        }
        int r = (int) (w.ts * 2.6);
        g2.setPaint(new RadialGradientPaint(sx, sy, r, new float[]{0f, 1f},
                new Color[]{new Color(GLOW.getRed(), GLOW.getGreen(), GLOW.getBlue(), 120), new Color(GLOW.getRed(), GLOW.getGreen(), GLOW.getBlue(), 0)}));
        g2.fillOval(sx - r, sy - r, r * 2, r * 2);
        boolean flapping = !gliding || t < 0.12 || t > 0.9;
        int frame = flapping ? ((int) (flapClock * 14)) % SkyArt.PHOENIX_FRAMES : SkyArt.PHOENIX_GLIDE;
        BufferedImage img = SkyArt.phoenix(frame, left);
        g2.drawImage(img, sx - img.getWidth() / 2, sy - img.getHeight() / 2, null);
    }

    /** Debug: ground position it will reach in `seconds` of flight (its position when not flying). */
    public double[] pointAhead(double seconds) {
        if (state != State.FLYING) {
            return new double[]{x, y};
        }
        double tt = Math.min(1, t + SPEED_TILES * w.ts * seconds / length), u = 1 - tt;
        return new double[]{u * u * ax + 2 * u * tt * kx + tt * tt * bx, u * u * ay + 2 * u * tt * ky + tt * tt * by};
    }

    /** Height of the flying bird over its shadow (pixels). */
    public double altitude() {
        return alt;
    }

    /** Within this many pixels of the shaman: a flame mark on the minimap. */
    public boolean nearShaman(double range) {
        Unit p = w.player;
        return state != State.DEAD && p != null && Math.hypot(p.x - x, p.y - y) < range;
    }
}
