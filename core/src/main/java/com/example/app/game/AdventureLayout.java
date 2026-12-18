package com.example.app.game;

/** Bosses of the adventure, in zone order (the world itself comes from maps/world.png, see WorldBuilder). */
public final class AdventureLayout {

    public static final AnimalType[] BOSSES = new AnimalType[10];

    static {
        for (int z = 0; z < BOSSES.length; z++) {
            BOSSES[z] = AnimalType.bossOfZone(z);
        }
    }

    private AdventureLayout() {
    }
}
