package com.example.app.game;

/** What happened during one run (shown on the end screen). */
public class RunStats {
    public double time;
    /** A part of one for each kill shared with allies. */
    public double kills;
    public int captures;
    public int maxArmy;
    public int level = 1;
    public int bossesKilled;
    public int essence;
    public int wave;
    public int score;
    public int heroesUnlocked;
    /** Gold earned this run (Adventure). */
    public double gold;

    public static String formatTime(double seconds) {
        int s = (int) seconds;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    /** Long durations: "2 h 05 min", "14 min". */
    public static String formatDuration(double seconds) {
        int m = (int) (seconds / 60);
        return m >= 60 ? String.format("%d h %02d min", m / 60, m % 60) : m + " min";
    }
}
