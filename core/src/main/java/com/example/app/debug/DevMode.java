package com.example.app.debug;

/**
 * Development switch for the debug mode (panel F12, overlays F10). Available with -Djn.dev=true (gradlew run sets it)
 * or, in a shipped jar, after Ctrl+Alt+Shift+D on the title screen (for that session only).
 */
public final class DevMode {
    /** Unlocked: with -Djn.dev=true, or by the secret keys (desktop: DevKeys, 5.0.x). */
    static boolean unlocked = Boolean.getBoolean("jn.dev");

    /** The debug panel is open (F12). */
    public static boolean panel;
    /** The debug overlays are drawn (F10). */
    public static boolean overlays;
    /** Time left on the "Debug mode unlocked" notice. */
    public static double noticeTimer;

    private DevMode() {
    }

    public static boolean available() {
        return unlocked;
    }

    /** The debug mode is being used now: its panel (F12) or its overlays (F10) are on. */
    public static boolean inUse() {
        return unlocked && (panel || overlays);
    }

    /**
     * Every number of the game is shown (F10, 4.20.45, the user): damage dealt and taken, healing, health on the bars, the wild
     * creatures' stats in the bestiary. Without it a fight shows no number at all.
     */
    public static boolean numbers() {
        return unlocked && overlays;
    }
}
