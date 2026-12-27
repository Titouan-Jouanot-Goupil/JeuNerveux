package com.example.app.game;

import com.example.app.core.Palette;
import com.example.app.core.Rgb;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The village around the island's first camp hut (Adventure): its people, who stand where they are drawn, and what is built there. Roaming
 * packs come up to its {@link Fence}, and some try a gate ({@link Prowlers}): guards ({@link Watch}) fight what gets in. All of them can be brought down
 * ({@link Resident}). The army waits outside ({@link ArmyCamp}). Gravel roads lead from door to door ({@link GravelRoads}). Placed from where the island starts, on open ground, so that it stands on any island.
 */
public final class Village {

    /** The colour of what a friend of the village says. */
    static final Rgb KIND = Rgb.of(190, 240, 170);
    private static final Rgb FALLEN = Rgb.of(255, 150, 130);
    /** A shaman talks to one of its people within this many tiles. */
    static final double TALK_TILES = 2.8;
    /** How far a place is looked for around the one wanted (tiles). */
    private static final int LOOK_TILES = 6;
    /** Between what is built and the fence (tiles). */
    private static final int YARD = 2;

    /** Someone, at its feet (pixels). */
    public static class Villager extends Resident {
        private final Person who;

        Villager(Person who, double x, double y, int ts) {
            super(x, y, who.size, who.walks(), who != Person.STRANGER, ts);
            this.who = who;
        }

        public Person who() {
            return who;
        }

        @Override
        String name() {
            return who == Person.GUARD ? "A guard" : who.displayName();
        }
    }

    /** An animal of the village. */
    static final class Pet extends Resident {
        final AnimalType type;

        private Pet(AnimalType type, double x, double y, int ts) {
            super(x, y, type.size, false, true, ts);
            this.type = type;
        }

        @Override
        String name() {
            return "The " + type.displayName.toLowerCase(Locale.ROOT);
        }
    }

    /** Something built, the middle of its foot (pixels). */
    public record Place(Building what, double x, double y) {
    }

    private final AdventureMode mode;
    public final List<Villager> people = new ArrayList<>();
    public final List<Place> places = new ArrayList<>();
    final Fence fence;
    public final ArmyCamp camp;
    final Watch watch;
    private final Prowlers prowlers;
    private final Map<AnimalType, Pet> animals = new HashMap<>();
    /** Everyone who is here now. */
    private final List<Resident> residents = new ArrayList<>();
    /** The player's order: his side attacks who lives here. */
    private boolean attacked;
    /** What the Trainer lends, while a fight of theirs lasts; null else. */
    private Trial trial;

    Village(AdventureMode mode, int startCol, int startRow) {
        this.mode = mode;
        for (Building b : Building.values()) {
            double[] at = b.stands ? openGround(startCol + b.dx, startRow + b.dy) : null;
            if (at != null) {
                places.add(new Place(b, at[0], at[1]));
            }
        }
        for (Person p : EnumSet.complementOf(EnumSet.of(Person.GUARD, Person.STRANGER))) {
            double[] at = openGround(startCol + p.dx, startRow + p.dy);
            if (at != null) {
                people.add(new Villager(p, at[0], at[1], mode.w.ts));
            }
        }
        int[] box = around(startCol, startRow);
        fence = new Fence(mode.w.host.tileM, mode.w.ts, box, startCol, startRow);
        mode.w.host.tileM.setFence(fence.posts);
        camp = new ArmyCamp(mode.w, fence);
        GravelRoads roads = new GravelRoads(mode.w.host.tileM, mode.w.ts, camp.with(box), new int[]{startCol, startRow}, places, fence.gates, camp.fire);
        mode.w.host.tileM.setRoads(roads.plot);
        people.addAll(guards());
        people.addAll(camp.guards);
        watch = new Watch(mode.w, fence, camp, roads, people);
        prowlers = new Prowlers(mode.w, fence, camp, roads.stops, (box[0] + box[2] + 1) / 2.0 * mode.w.ts, (box[1] + box[3] + 1) / 2.0 * mode.w.ts);
        camp.gather();
    }

    /** The tiles of the village, from the first column and row to the last ones, its fence on the edge. */
    private int[] around(int startCol, int startRow) {
        int ts = mode.w.ts;
        int[] box = {startCol - 3, startRow - 4, startCol + 3, startRow + 3};
        for (Place p : places) {
            box[0] = Math.min(box[0], (int) ((p.x - p.what.wide / 2.0) / ts));
            box[1] = Math.min(box[1], (int) ((p.y - p.what.high) / ts));
            box[2] = Math.max(box[2], (int) ((p.x + p.what.wide / 2.0) / ts));
            box[3] = Math.max(box[3], (int) (p.y / ts));
        }
        return new int[]{box[0] - YARD, box[1] - YARD, box[2] + YARD, box[3] + YARD};
    }

    /** Two guards inside each gate, one on each side of the way: while one walks about, the other stays. */
    private List<Guard> guards() {
        List<Guard> guards = new ArrayList<>();
        for (Fence.Gate g : fence.gates) {
            Guard first = guard(g, -1.7), second = guard(g, 1.7);
            first.other = second;
            second.other = first;
            guards.add(first);
            guards.add(second);
        }
        return guards;
    }

    private Guard guard(Fence.Gate g, double aside) {
        return new Guard(g.x() + (g.inX() * 1.2 + g.inY() * aside) * mode.w.ts, g.y() + (g.inY() * 1.2 + g.inX() * aside) * mode.w.ts, mode.w.ts);
    }

    /** Inside the fence, or right before it, or in the army's camp. */
    boolean isIn(double x, double y) {
        return fence.isIn(x, y, 1) || camp.isIn(x, y, 0);
    }

    /** Where who walks from there to that place goes first, for the fence between the two; null: straight on. */
    double[] throughGate(double x, double y, double toX, double toY) {
        return mode.w.host.tileM.hasFence() ? fence.way(x, y, toX, toY) : null;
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
                if (away < nearest && isFree((col + dx + 0.5) * ts, (row + dy + 0.8) * ts) && !map.isSolidTile(c, r) && !map.isSolidTile(c - 1, r) && !map.isSolidTile(c + 1, r) && !map.isSolidTile(c, r - 1)) {
                    nearest = away;
                    best = new double[]{(col + dx + 0.5) * ts, (row + dy + 0.8) * ts};
                }
            }
        }
        return best;
    }

    /** Nothing is built there yet. */
    private boolean isFree(double x, double y) {
        return places.stream().noneMatch(p -> Math.abs(p.x - x) < p.what.wide / 2.0 + mode.w.ts * 0.5 && Math.abs(p.y - y) < mode.w.ts);
    }

    Place place(Building b) {
        return places.stream().filter(p -> p.what == b).findFirst().orElse(null);
    }

    /** The animals that live there now, also those that rest: in the pen, the rabbit but while it is away; beside the straw man, the beast given to the Trainer. */
    List<Pet> pets() {
        List<Pet> pets = new ArrayList<>();
        Place pen = place(Building.PEN), straw = place(Building.DUMMY);
        if (pen != null && !mode.quests().pet.isAway()) {
            pets.add(pet(LostPet.TYPE, pen.x - 0.7 * mode.w.ts, pen.y - 0.45 * mode.w.ts));
        }
        if (pen != null) {
            pets.add(pet(AnimalType.byId("hedgehog"), pen.x + 0.45 * mode.w.ts, pen.y - 0.55 * mode.w.ts));
        }
        if (straw != null && SaveData.get().remembered.contains("gave_hive")) {
            pets.add(pet(AnimalType.byId("hive_mother"), straw.x + 1.8 * mode.w.ts, straw.y + 0.6 * mode.w.ts));
        }
        return pets;
    }

    private Pet pet(AnimalType type, double x, double y) {
        return animals.computeIfAbsent(type, t -> new Pet(t, x, y, mode.w.ts));
    }

    public Villager of(Person p) {
        return people.stream().filter(v -> v.who == p).findFirst().orElse(null);
    }

    /** Somebody who lives here has a new quest for the shaman. */
    boolean calls() {
        return people.stream().anyMatch(v -> v.who != Person.STRANGER && v.isUp() && mode.quests().calls(v.who, Quests.Stage.NEW));
    }

    /** Who is close enough to the shaman to talk with, or null; nobody interrupts a fight of the Trainer's, nor talks with who attacks the village. */
    public Villager near(Unit shaman) {
        if (shaman == null || shaman.dead || trial != null || attacked || watch.isAngryAt(Unit.TEAM_PLAYER)) {
            return null;
        }
        Villager best = null;
        double nearest = TALK_TILES * mode.w.ts;
        for (Villager v : people) {
            double d = shaman.distanceTo(v.x(), v.y());
            if (d < nearest && v.isUp()) {
                nearest = d;
                best = v;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ WHO ATTACKS IT

    /** The player's side may be told to attack somebody this near (tiles), and forgets it this far from everyone. */
    private static final double ORDER_TILES = 12, FORGET_TILES = 25;

    /** The player's order to attack who lives here is given. */
    public boolean isAttacked() {
        return attacked;
    }

    /** Somebody is near enough for that order. */
    public boolean mayBeAttacked() {
        return trial == null && isNear(ORDER_TILES);
    }

    /** The player gives that order, or takes it back. */
    public void order() {
        attacked = !attacked && mayBeAttacked();
    }

    private boolean isNear(double tiles) {
        Unit p = mode.w.player;
        return p != null && !p.dead && residents.stream().anyMatch(r -> r.isUp() && p.distanceTo(r.x(), r.y()) < tiles * mode.w.ts);
    }

    /** Whom that team attacks here: the wild and a rival at war with the player who stands in the village, the player everyone, on his order. */
    int foesMask(int team) {
        int inside = 1 << Unit.TEAM_VILLAGE;
        if (trial != null) {
            return 0;
        } else if (team == Unit.TEAM_PLAYER) {
            return attacked ? inside | 1 << Unit.TEAM_APART : 0;
        }
        return team == Unit.TEAM_WILD || mode.w.diplomacy.hostile(team, Unit.TEAM_PLAYER) ? inside : 0;
    }

    void onHurt(Unit attacker) {
        if (attacker != null && attacker.team != Unit.TEAM_WILD && !attacker.isVillager()) {
            watch.remember(attacker.team);
        }
    }

    void onFall(Unit body) {
        for (Resident r : residents) {
            if (r.body == body) {
                r.fall(mode.w);
                mode.w.effects.ring(r.x(), r.y(), 3, mode.w.ts, Palette.WHITE, 0.5);
                mode.w.event(r.name() + " is badly hurt, and back in the morning", FALLEN);
            }
        }
        if (body.killer != null && body.killer.team == Unit.TEAM_PLAYER && isEmpty()) {
            mode.darkPath().nobodyLeft(mode.zoneAt(camp.fire.x, camp.fire.y));
        }
    }

    /** Everyone who lives here lies hurt, the guards too; the animals do not count. */
    private boolean isEmpty() {
        return people.stream().noneMatch(v -> v.who != Person.STRANGER && v.isUp());
    }

    /** Everyone who lives here now is in the world, whoever left is not. */
    private void settle() {
        List<Resident> now = new ArrayList<>(people);
        now.addAll(pets());
        if (mode.quests().pet.isOut()) {
            now.add(mode.quests().pet.rabbit);
        }
        for (Resident r : residents) {
            if (!now.contains(r)) {
                r.leave(mode.w);
            }
        }
        for (Resident r : now) {
            if (r.stay(mode.w)) {
                mode.w.event(r.name() + " is up again", KIND);
            }
        }
        residents.clear();
        residents.addAll(now);
        attacked &= isNear(FORGET_TILES);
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
        prowlers.callOff();
        trial = new Trial(mode.w, c, new double[]{trainer.x(), trainer.y()}, foesFrom());
        mode.banner("A " + c.displayName + "'s army is lent to you", "Your own waits: beat what comes from the east", 3);
        return true;
    }

    /** Where the foes of a fight come from: the open land past the straw man. */
    private double[] foesFrom() {
        return openGround(mode.info().startCol + Person.TRAINER.dx + Trial.FOES_TILES, mode.info().startRow + Person.TRAINER.dy);
    }

    void update(double dt) {
        settle();
        camp.update(attacked);
        watch.update(dt);
        prowlers.update(dt);
        if (trial != null && trial.isOver(dt)) {
            Trial done = trial;
            trial = null;
            done.giveBack();
            camp.gather();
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
