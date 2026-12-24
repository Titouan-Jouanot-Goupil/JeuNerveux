package com.example.app.game.bots;

import com.example.app.core.Rgb;

import java.util.Properties;

/** How a save's rivals treat the player and each other, chosen with the save. No creature is stronger for it. */
public enum Difficulty {
    EASY("Easy", "Rivals never attack you, and always accept an alliance with you.", Rgb.of(120, 220, 140)),
    NORMAL("Normal", "Each rival follows its personality: some become your allies, some attack you, and they fight each other.",
            Rgb.of(90, 160, 255)),
    HARD("Hard", "Rivals never ally with you. They never fight each other: they ally whenever they meet, and grow faster together.",
            Rgb.of(250, 190, 60)),
    ABOMINATION("Abomination", "As Hard, and every rival is your enemy for good: as soon as one sees you, it comes to kill you.",
            Rgb.of(240, 80, 70));

    private static final String KEY = "bots.difficulty";

    public final String displayName, description;
    public final Rgb color;

    Difficulty(String displayName, String description, Rgb color) {
        this.displayName = displayName;
        this.description = description;
        this.color = color;
    }

    /** The difficulty of a save's rivals: Normal when the save says none, as those made before there was a choice. */
    public static Difficulty of(Properties bots) {
        String name = System.getProperty("jn.difficulty", bots.getProperty(KEY, NORMAL.name()));
        for (Difficulty d : values()) {
            if (d.name().equals(name.trim())) {
                return d;
            }
        }
        System.err.println("Unknown difficulty in the save, played as Normal: " + name);
        return NORMAL;
    }

    public void choose(Properties bots) {
        bots.setProperty(KEY, name());
    }

    /** Rivals stand together: allies of each other whenever they meet, never of the player. */
    public boolean rivalsUnited() {
        return this == HARD || this == ABOMINATION;
    }
}
