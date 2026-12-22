package com.example.app.debug;

import com.example.app.core.DevMode;
import com.example.app.core.Keys;
import com.example.app.screen.App;

/** Desktop keys of the debug mode ({@link DevMode}; the rules read no keys). */
public final class DevKeys {
    private DevKeys() {
    }

    /** Title screen: the secret combination unlocks the debug mode for this session. */
    public static void checkSecret(App app) {
        if (!DevMode.available() && app.keyH.isPressed(Keys.VK_D) && app.keyH.isDown(Keys.VK_CONTROL)
                && app.keyH.isDown(Keys.VK_ALT) && app.keyH.isDown(Keys.VK_SHIFT)) {
            DevMode.unlock();
            System.out.println("[DEBUG] debug mode unlocked (F12 panel, F10 overlays)");
        }
    }

    /** In a run: F12 opens / closes the panel, F10 the overlays. */
    public static void handleKeys(App app) {
        if (!DevMode.available() || app.keyH.capturing) {
            return;
        }
        if (app.keyH.isPressed(Keys.VK_F12)) {
            DevMode.panel = !DevMode.panel;
        }
        if (app.keyH.isPressed(Keys.VK_F10)) {
            DevMode.overlays = !DevMode.overlays;
        }
    }
}
