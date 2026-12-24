package com.example.app.music;

import java.util.ArrayList;
import java.util.List;

/** A piece of the soundtrack: its score is {@code music/<name>.txt}. */
public record Track(String name) {

    public static final Track MENU = new Track("menu"), ENDLESS = new Track("endless"), PHOENIX = new Track("phoenix");
    private static final int ZONES = 10;
    private static final String BOSS = "boss-";

    /** The music of a zone (0 = the first). */
    public static Track zone(int z) {
        return new Track("zone-" + (z + 1));
    }

    /** The music of the boss of a zone (0 = the first). */
    public static Track boss(int z) {
        return new Track(BOSS + (z + 1));
    }

    /** The music of a boss or of the phoenix: it lasts as long as they are close. */
    boolean isEncounter() {
        return name.startsWith(BOSS) || equals(PHOENIX);
    }

    public static List<Track> all() {
        List<Track> all = new ArrayList<>(List.of(MENU, ENDLESS, PHOENIX));
        for (int z = 0; z < ZONES; z++) {
            all.add(zone(z));
            all.add(boss(z));
        }
        return all;
    }
}
