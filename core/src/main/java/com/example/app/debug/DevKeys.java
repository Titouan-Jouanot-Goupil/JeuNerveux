package com.example.app.debug;

import com.example.app.core.Keys;
import com.example.app.screen.App;


/** Desktop keys of the debug mode ({@link DevMode}: 5.0.x, phone port step 1c, the rules read no keys). */
public final class DevKeys {
    private DevKeys() {
    }

    /** Title screen: the secret combination unlocks the debug mode for this session. */
    public static void checkSecret(App gc) {
        if (!DevMode.unlocked && gc.keyH.isPressed(Keys.VK_D) && gc.keyH.isDown(Keys.VK_CONTROL)
                && gc.keyH.isDown(Keys.VK_ALT) && gc.keyH.isDown(Keys.VK_SHIFT)) {
            DevMode.unlocked = true;
            DevMode.noticeTimer = 3;
            System.out.println("[DEBUG] debug mode unlocked (F12 panel, F10 overlays)");
        }
    }

    /** In a run: F12 opens / closes the panel, F10 the overlays. */
    public static void handleKeys(App gc) {
        if (!DevMode.unlocked || gc.keyH.capturing) {
            return;
        }
        if (gc.keyH.isPressed(Keys.VK_F12)) {
            DevMode.panel = !DevMode.panel;
        }
        if (gc.keyH.isPressed(Keys.VK_F10)) {
            DevMode.overlays = !DevMode.overlays;
        }
    }
}
