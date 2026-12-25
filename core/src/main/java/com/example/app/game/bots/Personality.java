package com.example.app.game.bots;

import com.example.app.core.Rgb;

/**
 * Personality of a bot shaman: how it treats the other shamans (the player and the other bots). The player picks 0 to 5 of them for
 * the bots of a new save, one of each at most.
 */
public enum Personality {
    KIND("Kind", "Never attacks. Flees and avoids whoever attacks it. Offers and accepts alliances.",
            "Never attacks. Flees and avoids whoever attacks it. Offers and accepts alliances.",
            "Never attacks you, never helps you. Flees and avoids you once attacked.", Rgb.of(120, 220, 140)),
    TRAITOR("Traitor", "Attacks any shaman weaker or wounded. Offers an alliance when much weaker, breaks it when stronger.",
            "Attacks weaker or wounded rivals, never you. Breaks its alliances with them when stronger.",
            "Attacks you when you are weaker than it, or wounded.",
            Rgb.of(200, 90, 230)),
    HONORABLE("Honorable", "Never attacks a lower level shaman. Challenges equal or stronger ones. Keeps every truce.",
            "Challenges rivals of its level or above, never you. Keeps every truce.",
            "Challenges you when your level is at least its own. Never attacks a lower level shaman.",
            Rgb.of(90, 160, 255)),
    VENGEFUL("Vengeful", "Ignores everyone until hit, then hunts the attacker until one of them falls.",
            "Hunts any rival that hits it until one of them falls, never you.",
            "Ignores you until hit, then hunts you until one of you falls.", Rgb.of(240, 80, 70)),
    MERCENARY("Mercenary", "Fights for gold: hire it for a few minutes. A higher offer from a bot turns it.",
            "Fights for gold: hire it for a few minutes. A higher offer from a bot turns it.",
            "Not for hire: it stands with the other rivals, against you.", Rgb.of(250, 190, 60));

    public final String displayName;
    /** What it does, by difficulty. */
    private final String normal, easy, hard;
    /** Its colour (a rules colour, see FEATURE-PHONE.md; the desktop draws it with ui.AwtColor.of). */
    public final Rgb color;

    Personality(String displayName, String normal, String easy, String hard, Rgb color) {
        this.displayName = displayName;
        this.normal = normal;
        this.easy = easy;
        this.hard = hard;
        this.color = color;
    }

    /** What the player can expect of it on that difficulty. */
    public String described(Difficulty d) {
        return switch (d) {
            case EASY -> easy;
            case NORMAL -> normal;
            case HARD -> hard;
            case ABOMINATION -> "Your enemy for good: as soon as it sees you, it comes to kill you.";
        };
    }

    /** Its first words when the player talks to it. */
    public String greeting(Difficulty d) {
        if (d == Difficulty.ABOMINATION) {
            return "You will not leave here alive.";
        }
        return switch (this) {
            case KIND -> d.rivalsUnited() ? "Leave me alone, please." : "Hello, friend!";
            case TRAITOR -> "Well, well...";
            case HONORABLE -> "Greetings, shaman.";
            case VENGEFUL -> "What do you want?";
            case MERCENARY -> d.rivalsUnited() ? "My sword is not for you." : "Looking for a sword?";
        };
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
