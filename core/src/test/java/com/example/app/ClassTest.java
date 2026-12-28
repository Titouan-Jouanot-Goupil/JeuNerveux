package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.core.UiFile;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Army;
import com.example.app.game.Build;
import com.example.app.game.Camp;
import com.example.app.game.ClassBonus;
import com.example.app.game.Person;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.Story;
import com.example.app.game.Talk;
import com.example.app.game.Unit;
import com.example.app.game.WildPack;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The Warrior and the Hunter: how a shaman becomes one, what it gives, and how its army fights then. */
final class ClassTest {

    private static final int TRIES = 2000;
    private static final AnimalType SQUIRREL = AnimalType.byId("squirrel"), ARCHER = AnimalType.byId("goblin_archer"), MOLE = AnimalType.byId("mole"),
            BOAR = AnimalType.byId("boar");

    private final SaveData save = SaveData.create(3);
    private final HeadlessApp app;
    private final World w;

    ClassTest() {
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
        for (WildPack p : new ArrayList<>(w.packs)) {
            p.members.forEach(w::takeOut);
        }
        w.packs.clear();
        w.army.cap = 30;
        app.villageAway();
    }

    /** One that is weak enough for a party to be noticed, and hurts nobody. */
    private Unit wild(AnimalType t, double tiles) {
        Unit u = foe(t, tiles);
        u.baseMaxHp = u.maxHp = u.hp = t.wildStats().health();
        u.dmg = 0;
        return u;
    }

    /** The player's shaman of that class with n creatures of species t, all standing at that many tiles east of it, for ever. */
    private List<Unit> army(ShamanClass c, AnimalType t, int n, double tiles) {
        w.become(c);
        noArmy();
        for (int i = 0; i < n; i++) {
            isTrue("room", w.addStartingMinion(t) != null);
        }
        app.steps(1);
        for (Unit m : w.army.minions) {
            stand(m, w.player.x + tiles * w.ts, w.player.y + (m.slot - n / 2.0) * 4);
        }
        return w.army.minions;
    }

    private void noArmy() {
        for (Unit m : new ArrayList<>(w.army.minions)) {
            w.removeUnit(m);
        }
        w.army.cap = 30;
    }

    /** It stays there whatever it does, and nothing kills it. */
    private static void stand(Unit u, double x, double y) {
        u.setPosition(x, y);
        u.speed = 0;
        u.baseMaxHp = u.maxHp = u.hp = 1e15;
    }

    private Unit foe(AnimalType t, double tiles) {
        Unit u = new Unit(t, Unit.TEAM_WILD, w.ts);
        stand(u, w.player.x + tiles * w.ts, w.player.y);
        w.addUnit(u);
        return u;
    }

    private static double lost(Unit u) {
        return u.maxToughness() - u.toughness();
    }

    private Unit beaten(AnimalType t) {
        Unit u = new Unit(t, Unit.TEAM_WILD, w.ts);
        u.setPosition(w.player.x + w.ts, w.player.y);
        u.hp = 0;
        return u;
    }

    private double joined(AnimalType t) {
        int n = 0;
        for (int i = 0; i < TRIES; i++) {
            Unit m = w.tryCapture(beaten(t));
            if (m != null) {
                n++;
                w.removeUnit(m);
            }
        }
        return n / (double) TRIES;
    }

    /** That many creatures of species t beaten by the player's shaman, which stays at its level. */
    private void beat(AnimalType t, int n) {
        int level = w.level;
        for (int i = 0; i < n; i++) {
            Unit u = foe(t, 2);
            app.steps(1);
            w.damage(u, 2 * u.toughness(), w.player);
            app.steps(1);
            w.level = level;
            w.xp = 0;
        }
    }

    // ------------------------------------------------------------------ BECOMING ONE

    @Check("close fighters and those that charge are the Warrior's family, those that shoot the Hunter's, the others nobody's")
    void families() {
        for (AnimalType t : AnimalType.values()) {
            same(t.id, switch (t.behavior) {
                case "melee", "charger" -> "WARRIOR";
                case "ranged" -> "HUNTER";
                default -> "null";
            }, String.valueOf(ShamanClass.of(t)));
        }
    }

    @Check("a shaman has no class until it chooses one, at a camp hut only; the first is free, another is paid in essence")
    void choosing() {
        isTrue("none at first", save.build.shamanClass() == null);
        double x = w.player.x, y = w.player.y;
        w.player.setPosition(x + 40 * w.ts, y);
        isTrue("not far from a hut", !Camp.become(w, save, ShamanClass.HUNTER));
        w.player.setPosition(x, y);
        isTrue("at the hut", Camp.become(w, save, ShamanClass.HUNTER));
        same("a Hunter", ShamanClass.HUNTER, save.build.shamanClass());
        same("free", 0, save.essence);
        isTrue("not twice the same", !Camp.canBecome(w, save, ShamanClass.HUNTER));
        save.essence = Build.CHANGE_PRICE - 1;
        isTrue("too poor to change", !Camp.become(w, save, ShamanClass.WARRIOR));
        save.essence = Build.CHANGE_PRICE + 5;
        isTrue("paid", Camp.become(w, save, ShamanClass.WARRIOR));
        same("the essence left", 5, save.essence);
        same("a Warrior", ShamanClass.WARRIOR, save.build.shamanClass());
    }

    @Check("who trains the shaman offers the first class once both trainings are won, far from any hut and for nothing, and never a second one")
    void choosingWithTheTrainer() {
        AdventureMode mode = (AdventureMode) w.mode;
        isTrue("not before", !Talking.ask(mode, Person.TRAINER, "class:warrior"));
        isTrue("the trainings", Talking.ask(mode, Person.TRAINER, "accept:trials"));
        save.remembered.addAll(List.of("won_warrior", "won_hunter"));
        app.steps(2);
        same("offered right after the reward", "class:warrior", afterTheReward(mode));
        isTrue("a Warrior", Talking.ask(mode, Person.TRAINER, "class:warrior"));
        same("the class", ShamanClass.WARRIOR, save.build.shamanClass());
        same("free", 0, save.essence);
        isTrue("not a second one", Talking.leadTo(mode, Person.TRAINER, "class:hunter") == null);
        isTrue("the hut is told", Story.text("talk.trainer.chosen_warrior").contains("{key:CLASS}"));
    }

    /** What the first answer does once the reward is taken. */
    private static String afterTheReward(AdventureMode mode) {
        Talk talk = Talking.leadTo(mode, Person.TRAINER, "finish:trials");
        talk.answer(Talking.at(talk, "finish:trials"));
        return talk.answers().get(0).line().does().get(0);
    }

    @Check("the class and the training are saved, and kept after a death and in the next cycle")
    void kept() {
        w.become(ShamanClass.HUNTER);
        w.level = 9;
        beat(SQUIRREL, 4);
        double trained = save.build.training(99);
        isTrue("trained", trained > 1);
        isTrue("saved", save.save());
        Build read = SaveData.peek(3).build;
        same("class in the file", ShamanClass.HUNTER, read.shamanClass());
        near("training in the file", trained, read.training(99), 1e-3);
        for (boolean won : new boolean[]{false, true}) {
            HeadlessApp run = HeadlessApp.adventure(save);
            save.cycleWon = won;
            run.world().endRun(won, "The end");
            run.steps(4 * 60);
            World next = HeadlessApp.adventure(save).world();
            same("class after a " + (won ? "won cycle" : "death"), ShamanClass.HUNTER, next.bonus.build().shamanClass());
            near("training", trained, next.bonus.build().training(99), 1e-3);
        }
    }

    // ------------------------------------------------------------------ WHAT IT GIVES

    @Check("a Warrior has 20% more health, a Hunter walks 10% faster, and changing back leaves nothing of it")
    void atOnce() {
        double health = w.player.maxHp, speed = w.player.speed;
        w.become(ShamanClass.WARRIOR);
        near("a Warrior's health", 1.2 * health, w.player.maxHp, 1e-6);
        near("a Warrior's speed", speed, w.player.speed, 1e-9);
        w.become(ShamanClass.HUNTER);
        near("a Hunter's health", health, w.player.maxHp, 1e-6);
        near("a Hunter's speed", 1.1 * speed, w.player.speed, 1e-9);
        w.become(null);
        near("without a class", speed, w.player.speed, 1e-9);
        near("its health", health, w.player.maxHp, 1e-6);
    }

    @Check("a Hunter walks 10% faster in the next run too, not faster each time")
    void walkOnce() {
        double speed = w.player.speed;
        w.become(ShamanClass.HUNTER);
        near("in a new run", 1.1 * speed, HeadlessApp.adventure(save).world().player.speed, 1e-9);
    }

    @Check("creatures of its family join a shaman more often: six in ten, the others still five")
    void taming() {
        w.become(ShamanClass.HUNTER);
        near("a shooter", 0.6, joined(SQUIRREL), 0.045);
        near("a close fighter", 0.5, joined(MOLE), 0.045);
        w.become(ShamanClass.WARRIOR);
        near("a shooter for a Warrior", 0.5, joined(SQUIRREL), 0.045);
        near("a close fighter for a Warrior", 0.6, joined(MOLE), 0.045);
    }

    @Check("each close fighter with a Warrior takes 1.5% off the damage of its whole party, twelve at most, and shooters nothing")
    void lessDamage() {
        for (int[] pair : new int[][]{{0, 0}, {1, 1}, {5, 5}, {12, 12}, {15, 12}}) {
            army(ShamanClass.WARRIOR, MOLE, pair[0], 3);
            w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
            w.damage(w.player, 1000, null);
            near(pair[0] + " moles", 1000 * (1 - 0.015 * pair[1]), lost(w.player), 1e-3);
        }
        Unit mole = w.army.minions.get(0);
        double before = mole.toughness();
        w.damage(mole, 1e12, null);
        near("a creature of its party", 0.82e12, before - mole.toughness(), 1e6);
        army(ShamanClass.WARRIOR, SQUIRREL, 5, 3);
        same("squirrels", 1.0, w.bonus.damageTaken());
        army(ShamanClass.HUNTER, MOLE, 5, 3);
        same("a Hunter's moles", 1.0, w.bonus.damageTaken());
    }

    @Check("each shooter with a Hunter makes its whole party attack 2% faster, twelve at most")
    void fasterAttacks() {
        for (int[] pair : new int[][]{{1, 1}, {10, 10}, {14, 12}}) {
            Unit m = army(ShamanClass.HUNTER, SQUIRREL, pair[0], 1).get(0);
            Unit foe = foe(BOAR, 2.5);
            app.steps(1);
            m.target = foe;
            m.atkTimer = 0;
            double hits = 0, until = w.time + 60 * m.atkInterval, last = m.atkTimer;
            while (w.time < until) {
                app.steps(1);
                hits += m.atkTimer > last ? 1 : 0;
                last = m.atkTimer;
            }
            near(pair[0] + " squirrels", 60 * (1 + 0.02 * pair[1]), hits, 4);
            w.takeOut(foe);
        }
    }

    @Check("a hero of the family counts, one that fell does not")
    void heroesCount() {
        army(ShamanClass.WARRIOR, MOLE, 3, 3);
        w.heroes.kills[AnimalType.BEAR.ordinal()] = 100;
        w.heroes.deploy(AnimalType.BEAR);
        app.steps(1);
        same("with the bear", 4, w.bonus.family());
        w.damage(w.heroes.unitOf(AnimalType.BEAR), 1e18, null);
        same("fallen", 3, w.bonus.family());
    }

    // ------------------------------------------------------------------ ANOTHER WAY OF FIGHTING

    @Check("from four close fighters near a Warrior, a wild creature beside it goes for them; with three, or too far away, for the shaman")
    void line() {
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e15;
        for (int n : new int[]{3, 4}) {
            for (int tiles : new int[]{3, 8}) {
                army(ShamanClass.WARRIOR, MOLE, n, tiles);
                Unit boar = wild(BOAR, -1);
                app.steps(30);
                isTrue("it fights", boar.target != null);
                same(n + " moles at " + tiles + " tiles", n < 4 || tiles > 6, boar.target == w.player);
                w.takeOut(boar);
            }
        }
        army(ShamanClass.HUNTER, MOLE, 6, 3);
        Unit boar = wild(BOAR, -1);
        app.steps(30);
        same("a Hunter's army holds no line", w.player, boar.target);
    }

    @Check("from eight close fighters a dash throws down what it hits: it lies still a moment, then stands a few seconds before it can fall again")
    void thrownDown() {
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e15;       // else the archer may kill the shaman, and the run ends with the count
        for (int n : new int[]{7, 8}) {
            army(ShamanClass.WARRIOR, BOAR, n, 0);
            Unit archer = foe(ARCHER, 4);       // it steps back, so that they dash again and again
            archer.speed = 150;
            archer.baseMaxHp = archer.maxHp = 10 * ARCHER.wildStats().health();      // few enough for the boars to be worth a fight
            for (Unit m : w.army.minions) {
                m.speed = 120;
                m.specialTimer = 0.6 * m.slot;
            }
            List<Double> lay = new ArrayList<>(), stood = new ArrayList<>();
            double since = w.time, walked = 0, shots = 0;
            for (int i = 0; i < 40 * 60; i++) {
                if (lay.size() == 1 && !archer.isDown() && i % 360 == 0) {
                    archer.setPosition(w.player.x + 4 * w.ts, w.player.y);      // in reach again
                }
                double x = archer.x, y = archer.y, next = archer.atkTimer;
                boolean down = archer.isDown();
                archer.hp = archer.maxHp;
                app.steps(1);
                if (down) {
                    walked += Math.hypot(archer.x - x, archer.y - y);
                    isTrue("it does not shoot", archer.atkTimer <= next || !archer.isDown());
                } else {
                    shots += archer.atkTimer > next ? 1 : 0;
                }
                if (down != archer.isDown()) {
                    (down ? lay : stood).add(w.time - since);
                    since = w.time;
                }
            }
            isTrue("it shot " + shots + " times, standing", shots > 3);
            same(n + " boars throw it down", n == 8, !lay.isEmpty());
            if (n == 8) {
                isTrue("more than once", lay.size() > 1);
                lay.forEach(s -> near("seconds on the ground", 1.5, s, 0.05));
                stood.subList(1, stood.size()).forEach(s -> isTrue("it stood " + s + " s", s >= 3.95));
                isTrue("it was pushed, it did not walk: " + walked / lay.size(), walked / lay.size() < 0.5 * w.ts);
            }
            w.takeOut(archer);
        }
    }

    @Check("bosses and mini bosses stand firm under the dash of eight close fighters")
    void bossesStand() {
        for (AnimalType t : List.of(AnimalType.bossOfZone(1), AnimalType.byId("old_badger"))) {
            army(ShamanClass.WARRIOR, BOAR, 9, 0);
            Unit boss = foe(t, 4);
            boss.dmg = 0;
            w.army.minions.forEach(m -> m.speed = 120);
            for (int i = 0; i < 8 * 60; i++) {
                app.steps(1);
                isTrue(t.id + " stands", !boss.isDown());
            }
            isTrue(t.id + " was hit", boss.lastAttacker != null && boss.lastAttacker.type == BOAR);
            w.takeOut(boss);
        }
    }

    @Check("from four shooters they go back with a Hunter that walks away, and shoot on; with three they stop to fight")
    void backwards() {
        double[] three = new ClassTest().walkAway(3), four = new ClassTest().walkAway(4);
        isTrue("beside it: " + four[0] + " tiles, three " + three[0], four[0] < 0.6 * three[0]);
        isTrue("each shot " + four[1] + " times", four[1] > 0.4);
    }

    /** A Hunter with n archers walks away from a boar that comes after them: how far they are from it (tiles), how often each shot. */
    private double[] walkAway(int n) {
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e15;
        army(ShamanClass.HUNTER, ARCHER, n, 0);
        w.army.minions.forEach(m -> m.speed = ARCHER.speed * w.ts);
        Unit boar = foe(BOAR, 3.5);
        boar.speed = 0.7 * w.player.speed;
        boar.dmg = 0;
        app.steps(20);
        w.damage(boar, 1, w.player);
        double shots = w.behaviors.shots, far = 0;
        app.keyH.inject(Keys.VK_UP, true);
        for (int i = 0; i < 240; i++) {
            app.steps(1);
            far += w.army.minions.stream().mapToDouble(m -> m.distanceTo(w.player)).average().orElseThrow() / w.ts / 240;
        }
        app.keyH.inject(Keys.VK_UP, false);
        return new double[]{far, (w.behaviors.shots - shots) / n};
    }

    // ------------------------------------------------------------------ THE HUNTER'S TRAINING

    @Check("a Hunter's shooters are trained by beating wild shooters, never past its level; a Warrior and close fighters teach nothing")
    void training() {
        w.become(ShamanClass.WARRIOR);
        w.level = 5;
        beat(SQUIRREL, 2);
        same("a Warrior", 0.0, save.build.training(5));
        w.become(ShamanClass.HUNTER);
        beat(MOLE, 2);
        same("moles", 0.0, save.build.training(5));
        beat(SQUIRREL, 1);
        double first = save.build.training(5);
        near("the first one: as strong as it", SQUIRREL.levelValue(), first, 0.11);
        beat(SQUIRREL, 10);
        double then = save.build.training(5);
        isTrue("ten more: about one level, less and less, not " + (then - first), then - first > 0.4 && then - first < 1);
        beat(ARCHER, 60);
        same("never past its level", 5.0, save.build.training(5));
        same("nothing kept for later", 5.0, save.build.training(9));
        w.level = 2;
        same("a lower level counts less of it", 2.0, save.build.training(2));
    }

    @Check("fully trained, a shooter has 85% of the power of the strongest species of its zone one level before its end; training never makes one weaker")
    void trainedStrength() {
        w.become(ShamanClass.HUNTER);
        w.level = 4;
        beat(ARCHER, 80);
        for (int[] zone : new int[][]{{4, 0}, {5, 0}, {8, 1}, {9, 1}}) {
            near("level " + zone[0] + ": the strongest of zone " + (zone[1] + 1), Progression.topRung(zone[1]), Progression.strongestJoinedRung(zone[0]), 1e-9);
        }
        isTrue("in between", Progression.strongestJoinedRung(6) > Progression.topRung(0) && Progression.strongestJoinedRung(6) < Progression.strongestJoinedRung(7));
        noArmy();
        double mole = Army.power(w.addStartingMinion(MOLE)), wild = Progression.power(SQUIRREL.tamedToughness, SQUIRREL.tamedForce / SQUIRREL.atk);
        double squirrel = Army.power(w.addStartingMinion(SQUIRREL));
        isTrue("much more than its own", squirrel > 2 * wild);
        near("of a mole's", 0.85, squirrel / mole, 0.12);
        AnimalType wyvern = AnimalType.byId("wyvern");
        same("a stronger species keeps its own strength", 1.0, save.build.trained(wyvern, 4));
        same("a mole is not trained", 1.0, save.build.trained(MOLE, 4));
        w.become(ShamanClass.WARRIOR);
        near("no longer a Hunter: its own strength again", wild, Army.power(w.army.minions.get(1)), wild * 1e-6);
    }

    @Check("what a kill teaches makes the shooters already there stronger at once, the heroes too")
    void trainedAtOnce() {
        w.become(ShamanClass.HUNTER);
        w.level = 5;
        noArmy();
        Unit m = w.addStartingMinion(SQUIRREL);
        w.heroes.kills[SQUIRREL.ordinal()] = 60;
        w.heroes.deploy(SQUIRREL);
        app.steps(1);
        double creature = m.maxToughness(), hero = w.heroes.unitOf(SQUIRREL).maxToughness();
        int level = w.heroes.level(SQUIRREL);
        beat(ARCHER, 6);
        isTrue("the creature", m.maxToughness() > 1.2 * creature);
        same("no hero level gained", level, w.heroes.level(SQUIRREL));
        near("the hero as much", m.maxToughness() / creature, w.heroes.unitOf(SQUIRREL).maxToughness() / hero, 1e-6);
    }

    @Check("a full army keeps a creature of the family until one five times stronger comes")
    void familyKept() {
        AnimalType shooter = null, fighter = null;
        for (AnimalType a : AnimalType.values()) {
            for (AnimalType b : AnimalType.values()) {
                double more = tamedPower(a) / tamedPower(b);
                if (a.isRegular() && b.isRegular() && ShamanClass.HUNTER.leads(a) && ShamanClass.WARRIOR.leads(b) && more > 1.05 && more < 3.8) {
                    shooter = a;
                    fighter = b;
                }
            }
        }
        isTrue("a close fighter a little weaker than a shooter", fighter != null);
        for (ShamanClass c : new ShamanClass[]{null, ShamanClass.HUNTER, ShamanClass.WARRIOR}) {
            fullOf(c, shooter);
            w.sureTames = 1;
            same(fighter.id + " in the place of a stronger " + shooter.id + ", " + c, c == ShamanClass.WARRIOR, w.tryCapture(beaten(fighter)) != null);
        }
        fullOf(ShamanClass.HUNTER, SQUIRREL);
        w.sureTames = 1;
        isTrue("no mole pushes out a Hunter's untrained squirrel", w.tryCapture(beaten(AnimalType.byId("mole"))) == null);
        double strong = tamedPower(shooter);
        for (AnimalType t : AnimalType.values()) {
            if (t.isRegular() && ShamanClass.WARRIOR.leads(t) && tamedPower(t) > 5.05 * strong) {
                fullOf(ShamanClass.HUNTER, shooter);
                w.sureTames = 1;
                isTrue(t.id + ", much stronger, finds a place with a Hunter", w.tryCapture(beaten(t)) != null);
                break;
            }
        }
    }

    /** An army of three, no room left. */
    private void fullOf(ShamanClass c, AnimalType t) {
        w.become(c);
        noArmy();
        w.army.cap = 3;
        while (!w.army.isFull()) {
            w.addStartingMinion(t);
        }
    }

    private static double tamedPower(AnimalType t) {
        return Progression.power(t.tamedToughness, t.tamedForce / t.atk);
    }

    // ------------------------------------------------------------------ THE SCREENS

    @Check("the menu of the classes opens with its key, stops the game, and its button makes the shaman one")
    void menu() {
        app.press(Keys.VK_C);
        same("open", "CLASS", app.menu());
        isTrue("the game waits", w.paused);
        isTrue("nothing chosen", app.texts().contains("Choose your class"));
        app.clickOn("Become a Hunter");
        same("chosen", ShamanClass.HUNTER, save.build.shamanClass());
        isTrue("said", app.texts().contains("You are a Hunter") && app.texts().contains("Become a Warrior: " + Build.CHANGE_PRICE + " essence"));
        app.press(Keys.VK_C);
        same("closed", "NONE", app.menu());
        UiFile.apply(Map.of("show.class_menu", "never"));
        app.press(Keys.VK_C);
        same("never", "NONE", app.menu());
        UiFile.apply(Map.of());
    }

    @Check("the class and how many of its family are there stand under the level, the class of a species in the bestiary")
    void said() {
        isTrue("none yet", app.texts().contains("No class yet"));
        army(ShamanClass.WARRIOR, MOLE, 1, 3);
        isTrue("one", app.texts().contains("Warrior") && app.texts().contains("1 close fighter "));
        army(ShamanClass.WARRIOR, MOLE, 5, 3);
        isTrue("five", app.texts().contains("5 close fighters"));
        beat(SQUIRREL, 1);
        app.press(Keys.VK_B);
        isTrue("the squirrel's", app.texts().contains("Hunter"));
        isTrue("no number of the bonus", !app.texts().contains("%"));
    }

    @Check("without a class nothing is given, even with a whole army of close fighters or of shooters")
    void none() {
        for (AnimalType t : List.of(MOLE, SQUIRREL)) {
            army(null, t, 12, 3);
            ClassBonus b = w.bonus;
            same("family", 0, b.family());
            isTrue(t.id, b.damageTaken() == 1 && b.attackSpeed() == 1 && b.shamanHealth() == 1 && b.shamanWalk() == 1 && b.taming(t) == 0
                    && !b.holdsTheLine() && !b.knocksDown() && !b.shootsBackwards());
        }
    }

    @Check("a level gained lets a Hunter's shooters use more of their training at once")
    void levelOfTraining() {
        Properties trained = new Properties();
        trained.setProperty("x.name", "HUNTER");
        trained.setProperty("x.training", "60");
        w.become(ShamanClass.HUNTER);
        save.build.load(trained, "x.");
        w.setLevel(5);
        noArmy();
        Unit m = w.addStartingMinion(SQUIRREL);
        double before = m.maxToughness();
        w.gainXp(1e30);
        double after = m.maxToughness();
        isTrue("stronger at level " + w.level, after > before);
        w.become(ShamanClass.HUNTER);
        near("as much as its level allows", m.maxToughness(), after, after * 1e-9);
    }
}
