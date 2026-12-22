package com.example.app.game.bots;

import com.example.app.core.Rgb;

/**
 * Personality of a bot shaman: how it treats the other shamans (the player and the other bots). The player picks 3 of
 * the 5 for the bots of a new save (0 to 5, one per personality).
 */
public enum Personality {
    KIND("Kind", "Never attacks. Flees and avoids whoever attacks it. Offers and accepts alliances.", Rgb.of(120, 220, 140)),
    TRAITOR("Traitor", "Attacks any shaman weaker or wounded. Offers an alliance when much weaker, breaks it when stronger.",
            Rgb.of(200, 90, 230)),
    HONORABLE("Honorable", "Never attacks a lower level shaman. Challenges equal or stronger ones. Keeps every truce.",
            Rgb.of(90, 160, 255)),
    VENGEFUL("Vengeful", "Ignores everyone until hit, then hunts the attacker until one of them falls.", Rgb.of(240, 80, 70)),
    MERCENARY("Mercenary", "Fights for gold: hire it for a few minutes. A higher offer from a bot turns it.", Rgb.of(250, 190, 60));

    public final String displayName, description;
    /** Its colour (a rules colour, see FEATURE-PHONE.md; the desktop draws it with ui.AwtColor.of). */
    public final Rgb color;

    Personality(String displayName, String description, Rgb color) {
        this.displayName = displayName;
        this.description = description;
        this.color = color;
    }

    public static Personality byName(String s, Personality fallback) {
        for (Personality p : values()) {
            if (p.name().equals(s)) {
                return p;
            }
        }
        return fallback;
    }
}
