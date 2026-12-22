package com.example.app.core;

/** Colours the rules share with the menus ({@link Ui}). */
public final class Palette {
    private Palette() {
    }

    /** Gold: rewards, bosses defeated, the player's news. */
    public static final Rgb GOLD = Rgb.of(255, 210, 80);
    /** Muted grey text. */
    public static final Rgb MUTED = Rgb.of(190, 190, 200);
    /** White (AWT's Color.WHITE's value). */
    public static final Rgb WHITE = Rgb.of(255, 255, 255);
    /** Light grey (AWT's Color.LIGHT_GRAY's value). */
    public static final Rgb LIGHT_GRAY = Rgb.of(192, 192, 192);
    /** Health bar of a wild elite species. */
    public static final Rgb ELITE = Rgb.of(255, 200, 40);
}
