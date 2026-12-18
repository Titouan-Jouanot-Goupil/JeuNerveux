package com.example.app.game;

/**
 * The shaman's camp hut (Adventure): one at the world's start and one at every waystone opened. Heroes are deployed
 * and recalled only within {@link #REACH_TILES} of a hut. Drawn as pixel art (a thatched hut, a totem and a small
 * fire), scaled x3 like the creatures.
 */
public final class CampHut {

    /** Heroes can be changed, camp upgrades bought and the party healed within this many tiles of a hut. */
    public static final double REACH_TILES = 4;

    private CampHut() {
    }



}
