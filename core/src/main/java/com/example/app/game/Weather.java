package com.example.app.game;

/**
 * Seasons (Adventure): a calendar of play time kept in the save, 4 seasons of 2 days (48 minutes) each, and their
 * looks: a light screen tint and screen-space particles (petals in spring, pollen by day and fireflies at night in
 * summer, falling leaves in autumn, snow in winter). Particles follow the camera so they seem to hang in the world.
 */
public final class Weather {

    /** Length of a season in seconds of play (-Djn.season=<s> to test). */
    public static final double SEASON_SECONDS = Double.parseDouble(System.getProperty("jn.season", String.valueOf(2 * World.DAY_SECONDS)));
    public static final String[] NAMES = {"Spring", "Summer", "Autumn", "Winter"};
    public static final int SPRING = 0, SUMMER = 1, AUTUMN = 2, WINTER = 3;

    private static final int MAX = 60;
    final double[] x = new double[MAX], y = new double[MAX], vx = new double[MAX], vy = new double[MAX], phase = new double[MAX];
    final int[] kind = new int[MAX], color = new int[MAX];
    int count;
    private int lastCamX = Integer.MIN_VALUE, lastCamY;
    int season = -1;
    private boolean night;
    private double time;

    /** Absolute season number (0 = the first spring). */
    public static long seasonIndex(double calendar) {
        return (long) Math.floor(calendar / SEASON_SECONDS);
    }

    public static int seasonOf(double calendar) {
        return (int) (seasonIndex(calendar) % 4);
    }

    /** Year (1 for the first). */
    public static int yearOf(double calendar) {
        return 1 + (int) (seasonIndex(calendar) / 4);
    }

    /** Seconds before the next season. */
    public static double leftInSeason(double calendar) {
        return SEASON_SECONDS - (calendar - seasonIndex(calendar) * SEASON_SECONDS);
    }

    static final int PETAL = 0, POLLEN = 1, FIREFLY = 2, LEAF = 3, SNOW = 4;
    private static final int[] PETALS = {0xFFC4DD, 0xFFE3EE, 0xF7A8C8}, LEAVES = {0xE07A2C, 0xC9472B, 0xE8B03A, 0x9A5B2E};

    /** How many particles a season (and the time of day) shows. */
    private int wanted() {
        return switch (season) {
            case SPRING -> 34;
            case SUMMER -> night ? 30 : 12;
            case AUTUMN -> 32;
            case WINTER -> 60;
            default -> 0;
        };
    }

    public void update(double dt, int season, boolean night, int camX, int camY, int sw, int sh) {
        time += dt;
        if (season != this.season || night != this.night) {
            this.season = season;
            this.night = night;
            count = Math.min(count, wanted());
            for (int i = 0; i < count; i++) {
                spawn(i, sw, sh, true);
            }
        }
        if (lastCamX == Integer.MIN_VALUE) {
            lastCamX = camX;
            lastCamY = camY;
        }
        double sx = camX - lastCamX, sy = camY - lastCamY;
        lastCamX = camX;
        lastCamY = camY;
        if (Math.abs(sx) > sw || Math.abs(sy) > sh) {
            sx = 0;    // teleport: keep the particles where they are
            sy = 0;
        }
        while (count < wanted()) {
            spawn(count++, sw, sh, true);
        }
        for (int i = 0; i < count; i++) {
            phase[i] += dt;
            double sway = switch (kind[i]) {
                case PETAL -> Math.sin(phase[i] * 1.7) * 26;
                case LEAF -> Math.sin(phase[i] * 2.3) * 40;
                case SNOW -> Math.sin(phase[i] * 1.1) * 12;
                case FIREFLY -> Math.sin(phase[i] * 0.9) * 14;
                default -> Math.sin(phase[i] * 0.7) * 8;
            };
            x[i] += (vx[i] + sway) * dt - sx;
            y[i] += vy[i] * dt - sy;
            if (kind[i] == FIREFLY || kind[i] == POLLEN) {
                vx[i] += (Math.random() - 0.5) * 30 * dt;
                vy[i] += (Math.random() - 0.5) * 30 * dt;
                vx[i] = Math.max(-18, Math.min(18, vx[i]));
                vy[i] = Math.max(-14, Math.min(14, vy[i]));
            }
            if (x[i] < -30 || x[i] > sw + 30 || y[i] < -30 || y[i] > sh + 30) {
                spawn(i, sw, sh, false);
            }
        }
    }

    /** A new particle: anywhere on screen at first, then from the edge it drifts in from. */
    private void spawn(int i, int sw, int sh, boolean anywhere) {
        int k = switch (season) {
            case SPRING -> PETAL;
            case SUMMER -> night ? FIREFLY : POLLEN;
            case AUTUMN -> LEAF;
            default -> SNOW;
        };
        kind[i] = k;
        phase[i] = Math.random() * 10;
        switch (k) {
            case PETAL -> {
                vx[i] = 12 + Math.random() * 14;
                vy[i] = 18 + Math.random() * 16;
                color[i] = PETALS[(int) (Math.random() * PETALS.length)];
            }
            case LEAF -> {
                vx[i] = 20 + Math.random() * 25;
                vy[i] = 32 + Math.random() * 26;
                color[i] = LEAVES[(int) (Math.random() * LEAVES.length)];
            }
            case SNOW -> {
                vx[i] = -6 + Math.random() * 12;
                vy[i] = 26 + Math.random() * 34;
                color[i] = Math.random() < 0.3 ? 2 : 1;      // size
            }
            default -> {
                vx[i] = (Math.random() - 0.5) * 20;
                vy[i] = (Math.random() - 0.5) * 16;
            }
        }
        boolean drifts = k == PETAL || k == LEAF || k == SNOW;
        if (anywhere || !drifts) {
            x[i] = Math.random() * sw;
            y[i] = Math.random() * sh;
        } else if (Math.random() < 0.7) {
            x[i] = Math.random() * sw;
            y[i] = -20;
        } else {
            x[i] = vx[i] > 0 ? -20 : sw + 20;
            y[i] = Math.random() * sh * 0.7;
        }
    }




}
