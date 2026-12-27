package com.example.app.core;

import com.example.app.game.AnimalType;
import com.example.app.game.Building;
import com.example.app.game.Person;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;

/**
 * The sprites the world draws. Each platform has them in its own way, and keeps each one made once.
 */
public interface Art {
    /** Sprite variants: as drawn, or flashing white when hit. */
    int V_NORMAL = 0, V_FLASH = 2;
    /** Merchant birds in flight: flapping frames, then the gliding frame. */
    int FLAP_FRAMES = 8, GLIDE = 8;
    /** The phoenix in flight: flapping frames, then the gliding frame. */
    int PHOENIX_FRAMES = 12, PHOENIX_GLIDE = 12;

    /** One of the village: at rest, breathing in, a hand up, the hand down. */
    int VILLAGER_REST = 0, VILLAGER_BREATH = 1, VILLAGER_UP = 2, VILLAGER_DOWN = 3, VILLAGER_POSES = 4;
    /** Then, of those who walk ({@link Person#walks}), a round of steps: from the first one, so many. */
    int VILLAGER_WALK = VILLAGER_POSES, VILLAGER_STEPS = 4;

    int PORTRAIT = 116;

    /** A creature, facing left or right, about px x px, one of the pictures of its {@link #motion}. */
    Sprite animal(AnimalType type, boolean left, int variant, int px, int frame);

    /** How the pictures of a creature follow each other. */
    Motion motion(AnimalType type);

    /** The shaman, like a creature: one of the pictures of its {@link #shamanMotion}. */
    Sprite shaman(boolean left, int variant, int px, int frame);

    Motion shamanMotion();

    /** A merchant flock's bird in flight. */
    Sprite birdFlying(int flock, int frame, boolean left);

    /** A merchant flock's bird on the ground, in a pose of {@code Merchants} (STAND, PECK, HOP, FLAP). */
    Sprite birdGround(int flock, int pose, boolean left);

    /** The phoenix in flight. */
    Sprite phoenix(int frame, boolean left);

    /** The camp hut, its bottom centre at the hut's spot. */
    Sprite campHut();

    /** One of the village, standing, in one of the poses above. */
    Sprite villager(Person who, int pose, boolean left);

    /** The head and shoulders of one of them, seen from near: {@link #PORTRAIT} dots wide and high. */
    Sprite portrait(Person who);

    /** Something built in the village. */
    Sprite building(Building what);

    /**
     * A picture the rules made of pixels (the minimap's terrain and marks), made into the platform's own once (the caller keeps
     * it). Opaque: red, green and blue only, alpha ignored.
     */
    Sprite picture(Pixels pixels, boolean opaque);

    /** The pixels of a rectangle copied again into a picture made by {@link #picture} from them (the minimap's fog). */
    void repaint(Sprite picture, Pixels pixels, int x, int y, int w, int h);

    /** A picture made by {@link #picture} no longer drawn: the platform may free it (a big one has its own texture on libGDX). */
    default void forget(Sprite picture) {
    }

    /**
     * Debug mode (debug.LiveArt): creature pictures baked again by the art module for a live save of creatures.csv, in {@code
     * dir} (an atlas of their own: sprites.txt and its pages). Called off the game thread: reads them and returns what to give
     * to {@link #useSpecies}; null if the platform cannot.
     */
    default Object loadSpecies(Path dir) throws IOException {
        return null;
    }

    /** Game thread: from now on these species are drawn with the pictures {@link #loadSpecies} read. */
    default void useSpecies(Object loaded, Collection<AnimalType> types) {
    }
}
