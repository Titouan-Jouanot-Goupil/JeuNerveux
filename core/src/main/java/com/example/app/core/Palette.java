package com.example.app.core;

/**
 * Colours the rules share with the menus (5.0.1, phone port step 1b, FEATURE-PHONE.md). The desktop's {@code ui.Gui}
 * takes its colours of the same name from here, so both stay the same.
 */
public final class Palette {
    private Palette() {
    }

    /** Gold: rewards, bosses defeated, the player's news. */
    public static final Rgb GOLD = Rgb.of(255, 210, 80);
    /** Muted grey text. */
    public static final Rgb MUTED = Rgb.of(190, 190, 200);
    /** White (java.awt.Color.WHITE's value). */
    public static final Rgb WHITE = Rgb.of(255, 255, 255);
    /** Light grey (java.awt.Color.LIGHT_GRAY's value). */
    public static final Rgb LIGHT_GRAY = Rgb.of(192, 192, 192);
    /** Health bar of a wild elite species (5.1.0; was the desktop's {@code Assets.ELITE_TINT}). */
    public static final Rgb ELITE = Rgb.of(255, 200, 40);
}
