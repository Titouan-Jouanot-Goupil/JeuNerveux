package com.example.app.game;

/**
 * The mistral: a sea wind that blows over the open sea only (water with no zone), clockwise around the island's
 * centre, at about {@link #SPEED_TILES} tiles a second with gusts (x0.6 to x1.4, a new one every 15 to 25 s).
 * A party flying with Wind Feathers is carried by it; white streaks show it on screen.
 */
public final class Mistral {

    public static final double SPEED_TILES = 2.6, GUST_MIN = 0.6, GUST_MAX = 1.4, GUST_EVERY_MIN = 15, GUST_EVERY_MAX = 25;
    /** A slight pull towards the island so that the wind turns around it instead of pushing out to the edge. */
    private static final double INWARD = 0.12;
    private static final int MAX_STREAKS = 70;

    final World w;
    private final double cx, cy;
    double gust = 1, gustTarget = 1, gustTimer = GUST_EVERY_MIN;
    final double[] sx = new double[MAX_STREAKS], sy = new double[MAX_STREAKS], life = new double[MAX_STREAKS],
            maxLife = new double[MAX_STREAKS], len = new double[MAX_STREAKS];
    int count;
    private double spawnAcc;

    /** Wind around (centreCol, centreRow), in tiles. */
    public Mistral(World w, double centreCol, double centreRow) {
        this.w = w;
        this.cx = centreCol * w.ts;
        this.cy = centreRow * w.ts;
    }

    public double gust() {
        return gust;
    }

    /** True over the open sea. */
    public boolean blowsAt(double x, double y) {
        return w.host.tileM.isSea((int) Math.floor(x / w.ts), (int) Math.floor(y / w.ts));
    }

    /** Wind at a world position in pixels a second, or null away from the open sea. */
    public double[] at(double x, double y) {
        if (!blowsAt(x, y)) {
            return null;
        }
        return direction(x, y, SPEED_TILES * w.ts * gust);
    }

    double[] direction(double x, double y, double speed) {
        double dx = x - cx, dy = y - cy, d = Math.max(1, Math.hypot(dx, dy));
        // Clockwise on screen (y down): at the top of the island the wind blows east
        double vx = -dy / d - dx / d * INWARD, vy = dx / d - dy / d * INWARD;
        double n = Math.hypot(vx, vy);
        return new double[]{vx / n * speed, vy / n * speed};
    }

    public void update(double dt) {
        gustTimer -= dt;
        if (gustTimer <= 0) {
            gustTimer = GUST_EVERY_MIN + Math.random() * (GUST_EVERY_MAX - GUST_EVERY_MIN);
            gustTarget = GUST_MIN + Math.random() * (GUST_MAX - GUST_MIN);
        }
        gust += (gustTarget - gust) * Math.min(1, dt * 0.6);

        // Streaks: born at random over the sea on screen, blown along (faster than the drift: they are gusts of air)
        for (int i = 0; i < count; i++) {
            life[i] -= dt;
            if (life[i] <= 0) {
                count--;
                sx[i] = sx[count];
                sy[i] = sy[count];
                life[i] = life[count];
                maxLife[i] = maxLife[count];
                len[i] = len[count];
                i--;
                continue;
            }
            double[] v = direction(sx[i], sy[i], SPEED_TILES * w.ts * gust * 2.2);
            sx[i] += v[0] * dt;
            sy[i] += v[1] * dt;
        }
        spawnAcc += dt * 30 * gust;
        double camX = w.camera.getCameraWorldX(), camY = w.camera.getCameraWorldY();
        while (spawnAcc >= 1) {
            spawnAcc--;
            if (count >= MAX_STREAKS) {
                continue;
            }
            double x = camX + Math.random() * w.host.screenWidth, y = camY + Math.random() * w.host.screenHeight;
            if (!blowsAt(x, y)) {
                continue;
            }
            sx[count] = x;
            sy[count] = y;
            maxLife[count] = life[count] = 0.6 + Math.random() * 0.8;
            len[count] = w.ts * (0.6 + Math.random() * 0.9);
            count++;
        }
    }

}
