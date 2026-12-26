package com.example.app.game;

import com.example.app.core.Rgb;

import java.util.Locale;

/** Those one talks to, the people of the village and a stranger: where they stand (tiles from where the island starts), how tall they are (tiles) and where they look. Their words are in {@link Story}. */
public enum Person {
    ELDER(1.4, -2.1, 1.6, false, Rgb.of(200, 180, 240)),
    TRAINER(5.7, 0, 1.6, false, Rgb.of(255, 175, 145)),
    SMITH(-2.5, 2.8, 1.6, true, Rgb.of(240, 190, 110)),
    KEEPER(1.5, 5.7, 1.2, false, Rgb.of(150, 220, 130)),
    /** One of those at the gates, wherever a gate is ({@link Guard}). */
    GUARD(0, 0, 1.6, false, Rgb.of(170, 200, 235)),
    /** Not of the village: it waits by a fire, somewhere else ({@link Stranger}). */
    STRANGER(0, 0, 1.6, false, Rgb.of(190, 150, 235));

    final double dx, dy;
    public final double size;
    public final Rgb color;
    final boolean looksLeft;

    Person(double dx, double dy, double size, boolean looksLeft, Rgb color) {
        this.dx = dx;
        this.dy = dy;
        this.size = size;
        this.looksLeft = looksLeft;
        this.color = color;
    }

    /** Who has that name in the story's keys; null, nobody. */
    static Person of(String id) {
        for (Person p : values()) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        return null;
    }

    /** Its name in the story's keys. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String displayName() {
        return Story.text("person." + id() + ".name");
    }

    /** It walks about, the others stand where they are: it has pictures of its steps. */
    public boolean walks() {
        return this == GUARD;
    }

    /** What it does here, in a few words. */
    public String role() {
        return Story.text("person." + id() + ".role");
    }
}
