package com.example.app.game;

import com.example.app.core.Art;
import com.example.app.creature.Creatures;
import com.example.app.creature.Flocks;
import com.example.app.creature.Look;
import com.example.app.creature.Moment;
import com.example.app.creature.Moves;
import com.example.app.creature.Shaman;
import com.example.app.creature.Villager;
import com.example.app.tile.Painting;

import java.awt.image.BufferedImage;
import java.util.Set;

/**
 * The game's living things drawn by code: the species of creatures.csv (their body plan, colours and look words given to
 * {@link Creatures}), the shaman, the merchant flocks' birds and the phoenix in the sky. They all face right.
 */
public final class CreatureArt {

    /** How strongly a species' tint colours the four others. */
    private static final double TINT = 0.45;
    /** By flock (Merchants): Hearth Finches, Saffron Cranes, Storm Albatrosses, Ash Ravens. Body, belly, wings, beak or crown. */
    private static final Look[] FLOCKS = {
            bird("finch", 0xB4532A, 0xF2C27A, 0x5A2E1A, 0xF2C230),
            bird("crane", 0xEFEBE0, 0xFFFFFF, 0x2A2A2E, 0xF4A62A),
            bird("albatross", 0xF0F2F4, 0xFFFFFF, 0x46505E, 0xF0C850),
            bird("raven", 0x2E2A30, 0x4A4250, 0x1A161C, 0xE8642A),
    };
    /** Their pictures' sides on screen, in the air and on the ground, and the phoenix's: a flying bird needs room for its wings. */
    private static final int[] FLYING = {36, 66, 84, 54}, GROUND = {30, 60, 51, 45};
    private static final int PHOENIX = 120;
    /** The game's tile. */
    private static final int TILE = 48;
    /** Shares of its usual speed: between wandering about and going somewhere; after prey (WildBehaviour). */
    private static final double STROLL = 0.75, HUNT = 1.2;

    private CreatureArt() {
    }

    /** A species on squares x squares, at one of the moments of its {@link #moves}. */
    public static BufferedImage draw(AnimalType t, int squares, Moment at) {
        return Creatures.draw(look(t).at(at), squares);
    }

    /**
     * What a species' pictures show and how they follow each other. Its walk fits what it does in the wild, from a stroll to its usual
     * speed; its run what it does in a hurry: hunting, or keeping up with a shaman in the size it has in an army.
     */
    public static Moves moves(AnimalType t) {
        double walk = t.speed * STROLL, run = Math.max(t.speed * HUNT, World.SHAMAN_SPEED);
        return Moves.of(look(t), walk / size(t, t.size), run / size(t, t.tamedSize()), size(t, t.size));
    }

    /** The size on screen of a creature of some tiles. */
    private static int size(AnimalType t, double tiles) {
        Unit u = new Unit(t, Unit.TEAM_WILD, TILE);
        u.setSize(tiles, TILE);
        u.drawScale = World.drawScale(u);
        return u.drawPx();
    }

    private static Look look(AnimalType t) {
        Look look = new Look(t.body, t.main, t.light, t.dark, t.accent, t.features, Moment.STILL, t.id.hashCode());
        return t.tint == null ? look : look.tinted(t.tint.argb & 0xFFFFFF, TINT);
    }

    private static Look bird(String kind, int body, int belly, int wings, int beak) {
        return new Look(kind, body, belly, wings, beak, Set.of(), Moment.STILL, 0);
    }

    /** How many squares a picture of px pixels has: 32 for a tile of 48. */
    private static int squares(int px) {
        return px * 2 / 3;
    }

    /** The shaman, px x px on screen. */
    public static BufferedImage shaman(Moment at, int px) {
        return Painting.sized(Shaman.draw(squares(px), at), px);
    }

    /** The shaman's pictures, px on screen, the steps covering the ground its speed does. */
    public static Moves shamanMoves(int px) {
        return Shaman.moves(World.SHAMAN_SPEED / px, px);
    }

    /** One of the village, px x px on screen, in a pose of Art. */
    public static BufferedImage villager(Person who, int pose, int px) {
        return Painting.sized(Villager.draw(who.id(), squares(px), pose), px);
    }

    /** A flock's bird in the air: a picture of its wing beat, or its glide (Art.GLIDE). */
    public static BufferedImage flying(int flock, int frame) {
        return Painting.sized(Flocks.flying(FLOCKS[flock], squares(FLYING[flock]), frame, Art.FLAP_FRAMES), FLYING[flock]);
    }

    /** A flock's bird on the ground, in a pose of Merchants. */
    public static BufferedImage ground(int flock, int pose) {
        Flocks.Pose p = switch (pose) {
            case Merchants.PECK -> Flocks.Pose.PECK;
            case Merchants.HOP -> Flocks.Pose.HOP;
            case Merchants.FLAP -> Flocks.Pose.FLAP;
            default -> Flocks.Pose.STAND;
        };
        return Painting.sized(Flocks.standing(FLOCKS[flock], squares(GROUND[flock]), p), GROUND[flock]);
    }

    /** The phoenix in the sky, in the colours it has on the ground: a picture of its wing beat, or its glide (Art.PHOENIX_GLIDE). */
    public static BufferedImage phoenix(int frame) {
        return Painting.sized(Creatures.phoenixFlying(look(AnimalType.byId(Phoenix.ID)), squares(PHOENIX), frame, Art.PHOENIX_FRAMES), PHOENIX);
    }
}
