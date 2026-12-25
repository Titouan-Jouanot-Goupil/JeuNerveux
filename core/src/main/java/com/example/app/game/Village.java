package com.example.app.game;

import com.example.app.core.Rgb;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * The village around the island's first camp hut (Adventure): its people, who stand where they are drawn, and what is built there. Roaming
 * packs never come that near. Placed from where the island starts, on open ground, so that it stands on any island.
 */
public final class Village {

    /** The colour of what a friend of the village says. */
    static final Rgb KIND = Rgb.of(190, 240, 170);
    /** A shaman talks to one of its people within this many tiles. */
    static final double TALK_TILES = 2.8;
    /** How far a place is looked for around the one wanted (tiles). */
    private static final int LOOK_TILES = 6;

    /** Someone, at its feet (pixels). */
    public record Villager(Person who, double x, double y) {
    }

    /** Something built, the middle of its foot (pixels). */
    public record Place(Building what, double x, double y) {
    }

    private final AdventureMode mode;
    public final List<Villager> people = new ArrayList<>();
    public final List<Place> places = new ArrayList<>();
    /** One that lives in the village, at its feet (pixels): seen, and nothing else. */
    record Pet(AnimalType type, double x, double y) {
    }
    /** What the Trainer lends, while a fight of theirs lasts; null else. */
    private Trial trial;

    Village(AdventureMode mode, int startCol, int startRow) {
        this.mode = mode;
        for (Building b : Building.values()) {
            double[] at = openGround(startCol + b.dx, startRow + b.dy);
            if (at != null) {
                places.add(new Place(b, at[0], at[1]));
            }
        }
        for (Person p : EnumSet.complementOf(EnumSet.of(Person.STRANGER))) {
            double[] at = openGround(startCol + p.dx, startRow + p.dy);
            if (at != null) {
                people.add(new Villager(p, at[0], at[1]));
            }
        }
    }

    /** The open spot nearest to that one (tiles in, pixels out), or null when it is all water and rock. */
    private double[] openGround(double col, double row) {
        var map = mode.w.host.tileM;
        int ts = mode.w.ts;
        double[] best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (int dy = -LOOK_TILES; dy <= LOOK_TILES; dy++) {
            for (int dx = -LOOK_TILES; dx <= LOOK_TILES; dx++) {
                int c = (int) Math.floor(col + dx), r = (int) Math.floor(row + dy);
                double away = Math.hypot(dx, dy);
                if (away < nearest && !map.isSolidTile(c, r) && !map.isSolidTile(c - 1, r) && !map.isSolidTile(c + 1, r) && !map.isSolidTile(c, r - 1)) {
                    nearest = away;
                    best = new double[]{(col + dx + 0.5) * ts, (row + dy + 0.8) * ts};
                }
            }
        }
        return best;
    }

    Place place(Building b) {
        return places.stream().filter(p -> p.what == b).findFirst().orElse(null);
    }

    /** Who lives there now: in the pen, the rabbit but while it is away; beside the straw man, the beast given to the Trainer. */
    List<Pet> pets() {
        List<Pet> pets = new ArrayList<>();
        Place pen = place(Building.PEN), straw = place(Building.DUMMY);
        if (pen != null && !mode.quests().pet.isAway()) {
            pets.add(new Pet(LostPet.TYPE, pen.x - 0.7 * mode.w.ts, pen.y - 0.45 * mode.w.ts));
        }
        if (pen != null) {
            pets.add(new Pet(AnimalType.byId("hedgehog"), pen.x + 0.45 * mode.w.ts, pen.y - 0.55 * mode.w.ts));
        }
        if (straw != null && SaveData.get().remembered.contains("gave_hive")) {
            pets.add(new Pet(AnimalType.byId("hive_mother"), straw.x + 1.8 * mode.w.ts, straw.y + 0.6 * mode.w.ts));
        }
        return pets;
    }

    public Villager of(Person p) {
        return people.stream().filter(v -> v.who == p).findFirst().orElse(null);
    }

    /** Who is close enough to the shaman to talk with, or null; nobody interrupts a fight of the Trainer's. */
    public Villager near(Unit shaman) {
        if (shaman == null || shaman.dead || trial != null) {
            return null;
        }
        Villager best = null;
        double nearest = TALK_TILES * mode.w.ts;
        for (Villager v : people) {
            double d = shaman.distanceTo(v.x, v.y);
            if (d < nearest) {
                nearest = d;
                best = v;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ THE TRAINER'S FIGHTS

    /** The fight with lent creatures that goes on, or null. */
    public Trial trial() {
        return trial;
    }

    /** The Trainer lends an army of that class, and calls what it fights; false while another fight goes on. */
    boolean tryClass(ShamanClass c) {
        Villager trainer = of(Person.TRAINER);
        if (trial != null || trainer == null) {
            return false;
        }
        trial = new Trial(mode.w, c, new double[]{trainer.x, trainer.y}, foesFrom());
        mode.banner("A " + c.displayName + "'s army is lent to you", "Your own waits: beat what comes from the east", 3);
        return true;
    }

    /** Where the foes of a fight come from: the open land past the straw man. */
    private double[] foesFrom() {
        return openGround(mode.info().startCol + Person.TRAINER.dx + Trial.FOES_TILES, mode.info().startRow + Person.TRAINER.dy);
    }

    void update(double dt) {
        if (trial != null && trial.isOver(dt)) {
            Trial done = trial;
            trial = null;
            done.giveBack();
            mode.onTrialOver(done);
        }
    }

    /** The shaman's own creatures, also while the Trainer keeps them. */
    List<Unit> ownCreatures() {
        return trial != null ? trial.kept : mode.w.army.minions;
    }

    /** The shaman's own bonus, also while it fights with what the Trainer lends. */
    ClassBonus ownBonus() {
        return trial != null ? trial.own : mode.w.bonus;
    }
}
