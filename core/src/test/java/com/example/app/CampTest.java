package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Army;
import com.example.app.game.ArmyCamp;
import com.example.app.game.Building;
import com.example.app.game.HeroRoster;
import com.example.app.game.NearPath;
import com.example.app.game.Person;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.Unit;
import com.example.app.game.Village;
import com.example.app.game.World;
import com.example.app.tile.Tiles;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The camp outside the village, where the army waits while its shaman is in there. */
final class CampTest {

    private static final AnimalType RAT = AnimalType.byId("rat"), MOLE = AnimalType.byId("mole"), KING = AnimalType.byId("rat_king");
    /** Ground before the gates (tiles from the camp hut): of the east one, further on, of the north one, and in the village. */
    private static final double[] EAST = {15, 0}, FURTHER = {24, 0}, NORTH = {5, -9}, INSIDE = {4, 0}, BY_FENCE = {11, -5};

    private final SaveData save = SaveData.create(3);
    private final HeadlessApp app;
    private final World w;
    private final AdventureMode mode;
    private final ArmyCamp camp;
    /** How many steps a creature that is not to be there spent in the village. */
    private int trespasses;

    CampTest() {
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
        mode = (AdventureMode) w.mode;
        camp = mode.village().camp;
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        w.army.cap = 30;
        for (Unit u : new ArrayList<>(w.army.minions)) {
            w.removeUnit(u);
        }
    }

    // ------------------------------------------------------------------ WHO IS WHERE

    private void army(int rats, int moles) {
        for (int i = 0; i < rats + moles; i++) {
            w.addStartingMinion(i < rats ? RAT : MOLE);
        }
    }

    private boolean isInVillage(Unit u) {
        return inVillageBut(u.x, u.y);
    }

    /** In the village, not in the camp. */
    private boolean inVillageBut(double x, double y) {
        return mode.inVillage(x, y) && !camp.isIn(x, y, 0);
    }

    private long inVillage() {
        return all().stream().filter(this::isInVillage).count();
    }

    private List<Unit> all() {
        List<Unit> all = new ArrayList<>(w.army.heroes);
        all.addAll(w.army.minions);
        return all;
    }

    /** So many seconds without anybody of the wild. */
    private void pass(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            step();
        }
    }

    private void step() {
        new ArrayList<>(w.packs).forEach(w::removePack);
        app.steps(1);
        trespasses += (int) all().stream().filter(u -> isInVillage(u) && camp.waits(u)).count();
    }

    /** The shaman walks there, through the gates. */
    private void walk(double[] to) {
        double x = (mode.info().startCol + to[0] + 0.5) * w.ts, y = (mode.info().startRow + to[1] + 0.8) * w.ts, pace = w.player.speed / 60;
        NearPath ways = new NearPath();
        for (int i = 0; i < 60 * 40 && w.player.distanceTo(x, y) > w.ts * 0.5; i++) {
            double[] next = ways.next(w, w.player, x, y, app.tileM::isSolidTile);
            double far = Math.max(1, w.player.distanceTo(next[0], next[1]));
            w.player.setPosition(w.player.x + (next[0] - w.player.x) / far * pace, w.player.y + (next[1] - w.player.y) / far * pace);
            step();
        }
        isTrue("there he is", w.player.distanceTo(x, y) <= w.ts * 0.5);
    }

    private void isAtCamp(String when, int inside) {
        same(when + ": in the village", (long) inside, inVillage());
        same(when + ": at the camp", (long) all().size() - inside, all().stream().filter(u -> camp.isIn(u.x, u.y, 0)).count());
    }

    private void isBeside(String when, Unit u) {
        isTrue(when + ": beside him", u.distanceTo(w.player) < 3 * w.ts);
    }

    private void isBesideShaman(String when) {
        double farthest = all().stream().mapToDouble(u -> u.distanceTo(w.player)).max().orElseThrow() / w.ts;
        isTrue(when + ": the farthest at " + farthest + " tiles", farthest < 4);
    }

    // ------------------------------------------------------------------ THE CAMP

    @Check("the army's camp lies outside the village, along its fence and far from its gates: tents and a banner around a fire on open ground, two guards beside it, a gravel road to it")
    void place() {
        same("tents", 3L, camp.places.stream().filter(p -> p.what() == Building.TENT).count());
        same("a banner", 1L, camp.places.stream().filter(p -> p.what() == Building.BANNER).count());
        int col = (int) (camp.fire.x / w.ts), row = (int) (camp.fire.y / w.ts);
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                isTrue("open ground", !app.tileM.isSolidTile(col + dx, row + dy));
            }
        }
        double fromHut = Math.hypot(col - mode.info().startCol, row - mode.info().startRow);
        isTrue("outside, " + fromHut + " tiles from the camp hut", fromHut > 13 && fromHut < 26);
        isTrue("along the fence", IntStream.rangeClosed(-8, 8).anyMatch(dx -> IntStream.rangeClosed(-7, 7).anyMatch(dy -> inVillageBut(camp.fire.x + dx * w.ts, camp.fire.y + dy * w.ts))));
        double toGate = mode.village().people.stream().filter(v -> v.who() == Person.GUARD && !camp.isIn(v.x(), v.y(), 0)).mapToDouble(v -> v.body.distanceTo(camp.fire) / w.ts).min().orElseThrow();
        isTrue("far from the gates' guards: " + toGate + " tiles", toGate > 11);
        same("guards", 2L, mode.village().people.stream().filter(v -> v.who() == Person.GUARD && camp.isIn(v.x(), v.y(), 0)).count());
        same("gravel at the fire", Tiles.GRAVEL, app.tileM.layerTile(col, row, 0));
        isTrue("no pack appears there", mode.inVillage(camp.fire.x, camp.fire.y) && mode.isSafeArea(camp.fire.x, camp.fire.y));
    }

    @Check("while the shaman is in the village his army waits at its camp, all but the strongest creature, hero or not, which walks in with him; outside they all follow him")
    void waits() {
        army(16, 1);
        Unit mole = w.army.minions.get(16);         // its place is two tiles east of the shaman
        pass(12);
        isAtCamp("at first", 1);
        isTrue("the strongest one", isInVillage(mole));
        isBeside("the strongest one", mole);
        walk(EAST);
        pass(3);
        same("out of the east gate", 0L, inVillage());
        isBesideShaman("out of the east gate");
        walk(FURTHER);
        isBesideShaman("further on");
        walk(INSIDE);
        pass(10);
        isAtCamp("back in", 1);
        walk(BY_FENCE);
        pass(6);
        isAtCamp("right behind the fence", 1);
        isBeside("right behind the fence", mole);
        walk(INSIDE);
        w.heroes.kills[KING.ordinal()] = HeroRoster.killsForLevel(KING, 3);
        w.heroes.deploy(KING);
        pass(12);
        Unit king = w.army.heroes.getFirst();
        isTrue("a hero stronger than all", Army.power(king) > Army.power(mole));
        isAtCamp("with a hero", 1);
        isTrue("the hero now", isInVillage(king));
    }

    @Check("the army walks round the village, not through it: out of the other gate to its shaman, and after him from one gate to the other")
    void walksRound() {
        army(12, 0);
        pass(12);
        walk(NORTH);
        pass(8);
        same("out of the north gate", 0L, inVillage());
        isBesideShaman("out of the north gate");
        for (double[] to : new double[][]{{16, -3}, NORTH, EAST}) {
            int before = trespasses;
            double in = 0;
            walk(to);
            for (int i = 0; i < 180; i++) {
                step();
                in += inVillage();
            }
            isTrue("in the village on the way for " + in / 60 + " s, all together", in < 30);
            same("nobody waited", before, trespasses);
            isBesideShaman("at the next place");
        }
    }

    /** Who was called for a moment by one of the army. */
    private List<Unit> called() {
        return w.units.stream().filter(u -> u.lifeTimer > 0 && u.team == Unit.TEAM_PLAYER && !u.dead).toList();
    }

    /** The bosses fight one that nothing kills until each has called somebody, then it is gone. */
    private void fight(double x, double y, Unit... bosses) {
        Unit foe = wild(x, y, 1e12);
        foe.dmg = 0;
        for (int i = 0; i < 60 * 20 && Stream.of(bosses).anyMatch(b -> called().stream().noneMatch(u -> u.summoner == b)); i++) {
            step();
        }
        w.takeOut(foe);
        isTrue("each called somebody", Stream.of(bosses).allMatch(b -> called().stream().anyMatch(u -> u.summoner == b)));
    }

    @Check("whom the bosses of the army call outside stays outside when the shaman goes into the village; whom the one with him calls in there stays with it")
    void summons() {
        Unit king = w.addStartingMinion(KING), mother = w.addStartingMinion(AnimalType.byId("hive_mother"));
        king.maxHp *= 4;
        king.hp = king.maxHp;
        isTrue("the king is the strongest", Army.power(king) > Army.power(mother));
        pass(12);
        walk(EAST);
        pass(3);
        fight(w.player.x + 2 * w.ts, w.player.y, king, mother);
        List<Unit> helpers = called();
        walk(INSIDE);
        for (int i = 0; i < 60 * 8; i++) {
            step();
            same("called outside, in the village", 0L, i < 60 ? 0L : helpers.stream().filter(u -> !u.dead && isInVillage(u)).count());
        }
        isTrue("the king is in", isInVillage(king));
        pass(12);
        same("nobody called is left", 0, called().size());
        fight(king.x + 1.5 * w.ts, king.y, king);
        List<Unit> inside = called();
        pass(3);
        isTrue("called inside, in the village", inside.stream().allMatch(this::isInVillage));
    }

    // ------------------------------------------------------------------ THE WILD, AND THE ORDER

    private Unit wild(double x, double y, double health) {
        Unit u = new Unit(MOLE, Unit.TEAM_WILD, w.ts);
        u.setPosition(x, y);
        u.speed = 0;
        u.baseMaxHp = u.maxHp = u.hp = health;
        w.addUnit(u);
        return u;
    }

    @Check("who waits at the camp fights nobody and is healed as at a camp hut; the guards beat the wild that attacks it; with no guard left it defends itself")
    void rests() {
        army(6, 0);
        pass(12);
        w.player.setPosition(w.player.x + 6 * w.ts, w.player.y);       // out of the camp hut's reach
        Unit hurt = w.army.minions.stream().filter(camp::waits).findFirst().orElseThrow();
        hurt.hp = 0.3 * hurt.maxHp;
        pass(4);
        near("healed", 0.7, hurt.hpRatio(), 0.03);
        Unit foe = wild(camp.fire.x + w.ts, camp.fire.y + 2.2 * w.ts, 5 * MOLE.wildStats().health());
        boolean armyFights = false, byGuard = false;
        for (int i = 0; i < 60 * 30 && !foe.dead; i++) {
            app.steps(1);
            armyFights |= w.army.minions.stream().filter(camp::waits).anyMatch(u -> u.target != null);
            byGuard |= foe.lastAttacker != null && foe.lastAttacker.isVillager();
        }
        isTrue("beaten by the guards", foe.dead && byGuard);
        isTrue("nobody of the army fought", !armyFights);
        for (Village.Villager v : mode.village().people) {
            if (v.who() == Person.GUARD) {
                w.damage(v.body, 1e15, null);
            }
        }
        Unit second = wild(camp.fire.x + w.ts, camp.fire.y + 2.2 * w.ts, RAT.wildStats().health());
        second.dmg = 0;
        for (int i = 0; i < 60 * 40 && !second.dead; i++) {
            app.steps(1);
        }
        isTrue("beaten by the army", second.dead && second.lastAttacker != null && second.lastAttacker.team == Unit.TEAM_PLAYER);
    }

    /** What each of them got back in two seconds, of its health; nobody of the wild around. */
    private double[] healed(Unit... those) {
        for (Unit u : those) {
            u.hp = 0.3 * u.maxHp;
        }
        pass(2);
        return Stream.of(those).mapToDouble(u -> u.hpRatio() - 0.3).toArray();
    }

    @Check("in the village only who rests at the camp is healed: not the creature that walks in with the shaman, nor those he calls in to attack; beside the fire with him all are")
    void onlyWhoRests() {
        army(4, 1);
        w.army.minions.forEach(u -> {
            u.baseMaxHp = u.maxHp = u.hp = 1e9;                        // nobody falls, no guard either
            u.baseDmg = u.dmg = u.type == MOLE ? 2 : 1;
        });
        pass(12);
        Unit rat = w.army.minions.get(0), mole = w.army.minions.get(4);
        double[] hut = mode.huts().getFirst();
        w.player.setPosition(hut[0] + w.ts, hut[1] + w.ts);
        w.player.hp = 0.3 * w.player.maxHp;
        double[] back = healed(rat, mole);
        near("who rests", 0.2, back[0], 0.02);
        near("who walks with him, beside the hut", 0, back[1], 1e-9);
        isTrue("the shaman, by his hut", w.player.hpRatio() > 0.45);
        app.press(Keys.VK_K);
        pass(9);
        isTrue("called in", isInVillage(rat));
        w.player.setPosition(hut[0] + w.ts, hut[1] + w.ts);
        near("who attacks", 0, Math.max(0, healed(rat, mole)[0]), 1e-9);
        app.press(Keys.VK_K);
        w.player.setPosition(camp.fire.x, camp.fire.y + 1.5 * w.ts);
        pass(20);
        back = healed(rat, mole);
        near("around the fire with him", 0.2, back[0], 0.02);
        near("the strongest one too", 0.2, back[1], 0.02);
    }

    @Check("the wild around the village brings nobody of a weak army down that waits at its camp, nor a guard there")
    void isSafe() {
        for (int i = 0; i < 6; i++) {
            w.addStartingMinion(AnimalType.byId("mouse"));
        }
        app.steps(60 * 60 * 8);
        isTrue("the army: " + w.army.size() + " of 6", w.army.size() >= 5);
        isTrue("the guards", mode.village().people.stream().allMatch(Village.Villager::isUp));
    }

    @Check("on the order to attack the village the whole army goes in; it goes back to its camp when the order ends, where the angry guards leave it alone")
    void order() {
        army(8, 0);
        w.army.minions.forEach(u -> {
            u.baseMaxHp = u.maxHp = u.hp = 1e9;
            u.baseDmg = u.dmg = 1;                                     // no guard falls
        });
        pass(12);
        isAtCamp("before", 1);
        app.press(Keys.VK_K);
        isTrue("the order", mode.village().isAttacked());
        pass(10);
        isTrue("most of them in: " + inVillage(), inVillage() >= 6);
        app.press(Keys.VK_K);
        pass(9);
        isAtCamp("after", 1);
        List<Unit> waiting = w.army.minions.stream().filter(camp::waits).toList();
        waiting.forEach(u -> u.lastAttacker = null);
        pass(5);
        isTrue("the guards of the camp stand", mode.village().people.stream().filter(v -> v.who() == Person.GUARD && camp.isIn(v.x(), v.y(), 0)).count() == 2);
        isTrue("left alone", waiting.stream().allMatch(u -> u.lastAttacker == null));
    }

    // ------------------------------------------------------------------ WHERE IT STANDS AT ONCE

    @Check("a run that goes on in the village finds the army at its camp, and so does the end of a fight of the Trainer's, whose lent creatures stay with the shaman")
    void gathers() {
        army(4, 0);      // as many as its level leads
        pass(12);
        Village.Villager trainer = mode.village().of(Person.TRAINER);
        w.player.setPosition(trainer.x(), trainer.y() + w.ts);
        app.steps(1);
        isTrue("a fight", Talking.ask(mode, Person.TRAINER, "try:" + ShamanClass.WARRIOR.name().toLowerCase(Locale.ROOT)));
        app.steps(200);
        isTrue("lent creatures with him", w.army.size() >= 4 && all().stream().allMatch(this::isInVillage));
        w.damage(w.player, 1e15, w.army.minions.getFirst());      // the Trainer stops it
        app.steps(2);
        isTrue("over", mode.trial() == null);
        isAtCamp("after it", 1);
        w.player.setPosition((mode.info().startCol + 2.5) * w.ts, (mode.info().startRow + 0.8) * w.ts);
        mode.saveRun();
        World again = HeadlessApp.adventure(SaveData.peek(3)).world();
        ArmyCamp there = ((AdventureMode) again.mode).village().camp;
        same("all of it", 4, again.army.size());
        same("at its camp at once", 3L, again.army.minions.stream().filter(u -> there.isIn(u.x, u.y, 0)).count());
    }

    @Check("a creature far behind its shaman comes back at 1.2 times his speed, whatever its own, so that it catches up")
    void farBehind() {
        walk(FURTHER);
        app.villageAway();
        army(1, 0);
        Unit rat = w.army.minions.get(0);
        app.steps(60);
        rat.speed = w.player.speed / 3;
        double x = w.player.x, y = w.player.y;
        for (int side = 0; side < 8; side++) {
            double at = side * Math.PI / 4, toX = x + Math.cos(at) * 12 * w.ts, toY = y + Math.sin(at) * 12 * w.ts;
            if (!w.isBlocked(toX, toY, rat)) {
                rat.setPosition(toX, toY);
            }
        }
        double fastest = 0;
        for (int i = 0; i < 60 && rat.distanceTo(w.player) > 9 * w.ts; i++) {
            double fromX = rat.x, fromY = rat.y;
            app.steps(1);
            fastest = Math.max(fastest, Math.hypot(rat.x - fromX, rat.y - fromY) * 60);
        }
        near("its pace", 1.2 * World.SHAMAN_SPEED, fastest, 0.02 * w.player.speed);
    }
}
