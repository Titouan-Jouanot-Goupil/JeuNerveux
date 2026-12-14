package com.example.app.debug;

import com.example.app.GameCanvas;

import java.awt.event.KeyEvent;

/**
 * Development switch for the debug mode (panel F12, overlays F10). Available with -Djn.dev=true (gradlew run sets it)
 * or, in a shipped jar, after Ctrl+Alt+Shift+D on the title screen (for that session only).
 */
public final class DevMode {

    private static boolean unlocked = Boolean.getBoolean("jn.dev");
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

    /** Title screen: the secret combination unlocks the debug mode for this session. */
    public static void checkSecret(GameCanvas gc) {
        if (!unlocked && gc.keyH.isPressed(KeyEvent.VK_D) && gc.keyH.isDown(KeyEvent.VK_CONTROL)
                && gc.keyH.isDown(KeyEvent.VK_ALT) && gc.keyH.isDown(KeyEvent.VK_SHIFT)) {
            unlocked = true;
            noticeTimer = 3;
            System.out.println("[DEBUG] debug mode unlocked (F12 panel, F10 overlays)");
        }
    }

    /** In a run: F12 opens / closes the panel, F10 the overlays. */
    public static void handleKeys(GameCanvas gc) {
        if (!unlocked || gc.keyH.capturing) {
            return;
        }
        if (gc.keyH.isPressed(KeyEvent.VK_F12)) {
            panel = !panel;
        }
        if (gc.keyH.isPressed(KeyEvent.VK_F10)) {
            overlays = !overlays;
        }
    }
}
