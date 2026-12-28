package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.core.UiFile;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Points;
import com.example.app.game.Power;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.Story;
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

/** The powers of the classes: who teaches them, how they are chosen, and what each does while it lasts. */
final class PowerTest {

    private static final AnimalType ARCHER = AnimalType.byId("goblin_archer"), MOLE = AnimalType.byId("mole"), BOAR = AnimalType.byId("boar");

    private final SaveData save = SaveData.create(3);
    private final HeadlessApp app;
    private final World w;

    PowerTest() {
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
        for (WildPack p : new ArrayList<>(w.packs)) {
            p.members.forEach(w::takeOut);
        }
        w.packs.clear();
        app.villageAway();
        w.army.cap = 30;
        lasting(w.player);
    }

    private static void lasting(Unit u) {
        u.baseMaxHp = u.maxHp = u.hp = 1e15;
    }

    /** A creature that stays there whatever it does, and nothing kills it. */
    private Unit foe(AnimalType t, double tilesX, double tilesY) {
        Unit u = new Unit(t, Unit.TEAM_WILD, w.ts);
        u.setPosition(w.player.x + tilesX * w.ts, w.player.y + tilesY * w.ts);
        u.speed = 0;
        lasting(u);
        w.addUnit(u);
        return u;
    }

    private Unit follower(AnimalType t, double tiles) {
        Unit m = w.addStartingMinion(t);
        app.steps(1);
        m.setPosition(w.player.x + tiles * w.ts, w.player.y);
        m.speed = 0;
        lasting(m);
        return m;
    }

    /** The shaman is of the class of that power, which both bosses taught it, and calls it out. */
    private void callOut(Power p) {
        w.become(p.of);
        for (int zone = 0; zone < 2; zone++) {
            fell(zone, 2);
        }
        isTrue("chosen", w.choosePower(p));
        app.press(Keys.VK_X);
        isTrue(p + " is on", w.bonus.power.isOn(p));
    }

    /** The boss of that zone falls that many tiles from the shaman, by its hand; tamed, it is sent away. */
    private void fell(int zone, double tiles) {
        double x = w.player.x, y = w.player.y;
        int[] place = ((AdventureMode) w.mode).info().boss[zone];
        w.stats.time += 301;       // it is back, if it fell already
        w.player.setPosition((place[0] + 4) * w.ts, place[1] * w.ts);
        app.steps(90);
        Unit boss = w.units.stream().filter(u -> !u.dead && u.team == Unit.TEAM_WILD && u.type == AnimalType.bossOfZone(zone)).findFirst().orElseThrow();
        w.player.setPosition(boss.x + tiles * w.ts, boss.y);
        List<Unit> army = List.copyOf(w.army.minions);
        w.damage(boss, 2 * boss.maxToughness(), w.player);
        app.steps(1);
        w.army.minions.stream().filter(u -> !army.contains(u)).toList().forEach(w::removeUnit);
        for (WildPack p : new ArrayList<>(w.packs)) {
            p.members.forEach(w::takeOut);
        }
        w.player.setPosition(x, y);
        app.steps(1);
    }

    private static double lost(Unit u) {
        return u.maxHp - u.hp;
    }

    // ------------------------------------------------------------------ THE LESSONS

    @Check("the first boss teaches one of the class's two powers, of one's choice, the second the other; a lesson serves both classes")
    void lessons() {
        w.become(ShamanClass.HUNTER);
        isTrue("nothing at first", !w.choosePower(Power.PIERCING) && !w.choosePower(Power.HOMING));
        fell(0, 2);
        isTrue("a choice waits", save.build.hasToChoose() && save.build.mayChoose(Power.PIERCING) && save.build.mayChoose(Power.HOMING));
        isTrue("Homing", w.choosePower(Power.HOMING));
        same("with it", Power.HOMING, save.build.power());
        isTrue("only one", !w.choosePower(Power.PIERCING));
        w.become(ShamanClass.WARRIOR);
        isTrue("a Warrior has its own choice", save.build.hasToChoose() && w.choosePower(Power.THORNS) && !w.choosePower(Power.TAUNT));
        fell(1, 2);
        isTrue("the other one now", w.choosePower(Power.TAUNT));
        same("one at a time", Power.TAUNT, save.build.power());
        w.become(ShamanClass.HUNTER);
        same("the Hunter's as it was", Power.HOMING, save.build.power());
        isTrue("both", w.choosePower(Power.PIERCING) && w.choosePower(Power.HOMING));
        same("nobody else teaches", List.of(), save.build.teachersLeft());
    }

    @Check("a boss teaches those who are in the fight, once; one that falls far away teaches nothing, and may still later")
    void inTheFight() {
        w.become(ShamanClass.HUNTER);
        fell(0, 60);
        isTrue("beaten, not learnt", save.bossDefeated[0] && !save.build.hasToChoose());
        fell(0, 2);
        isTrue("learnt", save.build.hasToChoose());
        w.choosePower(Power.PIERCING);
        fell(0, 2);
        isTrue("nothing more", !save.build.mayChoose(Power.HOMING));
    }

    @Check("a power is chosen at a camp hut only, and never one of another class")
    void whereChosen() {
        w.become(ShamanClass.HUNTER);
        fell(0, 2);
        double x = w.player.x, y = w.player.y;
        w.player.setPosition(x + 40 * w.ts, y);
        isTrue("far from a hut", !w.choosePower(Power.PIERCING));
        w.player.setPosition(x, y);
        isTrue("at the hut", w.choosePower(Power.PIERCING));
    }

    @Check("the powers learnt and the one chosen are saved, and kept after a death and in the next cycle")
    void kept() {
        w.become(ShamanClass.HUNTER);
        fell(0, 2);
        w.choosePower(Power.HOMING);
        isTrue("saved", save.save());
        SaveData read = SaveData.peek(3);
        same("in the file", Power.HOMING, read.build.power());
        isTrue("no more than learnt", !read.build.mayChoose(Power.PIERCING));
        for (boolean won : new boolean[]{false, true}) {
            HeadlessApp run = HeadlessApp.adventure(save);
            save.cycleWon = won;
            run.world().endRun(won, "The end");
            run.steps(4 * 60);
            same("after a " + (won ? "won cycle" : "death"), Power.HOMING, HeadlessApp.adventure(save).world().bonus.build().power());
        }
    }

    @Check("a save from before the powers learns from the bosses it beat, one that learnt nothing yet does not")
    void olderSave() {
        for (int beaten = 0; beaten <= 2; beaten++) {
            Properties p = new Properties();
            save.build.become(ShamanClass.HUNTER);
            save.bossDefeated[0] = beaten > 0;
            save.bossDefeated[1] = beaten > 1;
            isTrue("saved", save.save());
            same("written: no lesson, " + beaten + " beaten", 2, SaveData.peek(3).build.teachersLeft().size());
            isTrue("the keys are taken out", withoutLessons(p));
            same("before the powers, " + beaten + " beaten", 2 - beaten, SaveData.peek(3).build.teachersLeft().size());
        }
    }

    /** The file of the save as an older game wrote it. */
    private boolean withoutLessons(Properties p) {
        try {
            var file = java.nio.file.Path.of(System.getProperty("jn.saves"), "slot3.properties");
            List<String> lines = new ArrayList<>(java.nio.file.Files.readAllLines(file, java.nio.charset.StandardCharsets.ISO_8859_1));
            boolean there = lines.removeIf(l -> l.startsWith("class.lessons") || l.startsWith("class.powers"));
            java.nio.file.Files.write(file, lines, java.nio.charset.StandardCharsets.ISO_8859_1);
            return there;
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    // ------------------------------------------------------------------ CALLING IT OUT

    @Check("a power called out lasts its seconds, then recharges; without one the key does nothing")
    void lasts() {
        app.press(Keys.VK_X);
        same("nothing", 0.0, w.bonus.power.recharge());
        callOut(Power.TAUNT);
        int on = 0, waits = 0;
        while (w.bonus.power.isOn(Power.TAUNT)) {
            app.steps(1);
            on++;
        }
        near("seconds on", Power.TAUNT.seconds(), on / 60.0, 0.1);
        app.press(Keys.VK_X);
        isTrue("not twice", !w.bonus.power.isOn(Power.TAUNT));
        while (w.bonus.power.recharge() > 0) {
            app.steps(1);
            waits++;
        }
        near("seconds between two", Power.TAUNT.recharge(), (on + waits) / 60.0, 0.1);
        app.press(Keys.VK_X);
        isTrue("again", w.bonus.power.isOn(Power.TAUNT));
    }

    @Check("leaving the game does not bring a power back sooner")
    void rechargeSaved() {
        callOut(Power.THORNS);
        w.mode.saveRun();
        double left = w.bonus.power.recharge();
        isTrue("it recharges", left > 10);
        near("in the next run", left, HeadlessApp.adventure(SaveData.peek(3)).world().bonus.power.recharge(), 0.1);
    }

    // ------------------------------------------------------------------ WHAT EACH DOES

    /** What each of these lost to one shot of an archer at the first. */
    private double[] shot(Unit archer, List<Unit> foes, int steps) {
        w.behaviors.projectiles.clear();
        archer.setPosition(w.player.x, foes.get(0).y);
        foes.forEach(f -> f.hp = f.maxHp);
        archer.atkTimer = 1e9;
        w.behaviors.onAttack(archer, foes.get(0));
        double[] hurt = new double[foes.size()];
        for (int s = 0; s < steps; s++) {
            app.steps(1);
            for (int i = 0; i < hurt.length; i++) {
                hurt[i] += lost(foes.get(i));
                foes.get(i).hp = foes.get(i).maxHp;
            }
        }
        return hurt;
    }

    /** It lost health in one of these steps: creatures heal at once here, so strong they are. */
    private boolean hurtWithin(Unit u, int steps) {
        boolean hurt = false;
        for (int i = 0; i < steps; i++) {
            app.steps(1);
            hurt |= u.hp < u.maxHp;
        }
        return hurt;
    }

    /** One whose own strikes are not counted: the shaman's. */
    private void harmless() {
        w.player.dmg = 0;
    }

    @Check("while Piercing lasts a shot goes through every foe on its way, once each; without it, it stops at the first")
    void piercing() {
        w.become(ShamanClass.HUNTER);
        harmless();
        Unit archer = follower(ARCHER, 0);
        archer.maxHp = archer.hp = 1e15;
        List<Unit> foes = List.of(foe(BOAR, 2.2, 0), foe(BOAR, 3.4, 0), foe(BOAR, 4.6, 0));
        app.steps(1);
        double[] without = shot(archer, foes, 60);
        double blow = foes.get(0).felt(archer.force());
        near("the first", blow, without[0], blow * 0.02);
        near("behind it", 0, without[1] + without[2], 1e-6);
        callOut(Power.PIERCING);
        double[] with = shot(archer, foes, 60);
        for (int i = 0; i < 3; i++) {
            near("foe " + (i + 1), blow, with[i], blow * 0.02);
        }
    }

    @Check("a piercing shot goes through half of a shell, and hits as hard as another where there is none")
    void piercingAShell() {
        w.become(ShamanClass.HUNTER);
        harmless();
        Unit archer = follower(ARCHER, 0);
        archer.maxHp = archer.hp = 1e15;
        List<Unit> foes = List.of(foe(AnimalType.byId("rock_golem"), 2.2, 0));
        app.steps(1);
        double without = shot(archer, foes, 60)[0];
        callOut(Power.PIERCING);
        double shell = AnimalType.byId("rock_golem").shell;
        isTrue("a golem has a shell", shell > 0);
        near("5 points of 10", without * Points.factor(shell / 2), shot(archer, foes, 60)[0], without * 0.05);
    }

    @Check("while Homing lasts a shot turns after a foe that ran aside, and takes another when its own has fallen; without it, it misses")
    void homing() {
        w.become(ShamanClass.HUNTER);
        harmless();
        Unit archer = follower(ARCHER, 0);
        for (boolean on : new boolean[]{false, true}) {
            if (on) {
                callOut(Power.HOMING);
            }
            Unit runner = foe(BOAR, 4, 0), other = foe(BOAR, 4, 6);
            app.steps(1);
            archer.atkTimer = 1e9;
            w.behaviors.projectiles.clear();
            w.behaviors.onAttack(archer, runner);
            app.steps(6);
            runner.setPosition(runner.x, runner.y + 3 * w.ts);
            same("it ran aside, " + (on ? "homing" : "straight"), on, hurtWithin(runner, 60));
            other.setPosition(runner.x, runner.y + 1.5 * w.ts);
            other.hp = other.maxHp;
            w.behaviors.onAttack(archer, runner);
            w.takeOut(runner);
            runner.dead = true;
            same("its foe fell, " + (on ? "homing" : "straight"), on, hurtWithin(other, 90));
            w.takeOut(other);
        }
    }

    @Check("while Homing lasts the shooters shoot half as far again, the close fighters reach no farther")
    void homingReach() {
        w.become(ShamanClass.HUNTER);
        harmless();
        Unit archer = follower(ARCHER, 0), mole = follower(MOLE, 0), far = foe(BOAR, archer.reach / w.ts * 1.4, 0);
        app.steps(1);
        isTrue("too far", !archer.inReach(far));
        callOut(Power.HOMING);
        app.steps(1);
        near("the archer", archer.reach * 1.5, archer.effectiveReach(), 1e-9);
        near("the mole", mole.reach, mole.effectiveReach(), 1e-9);
        app.steps(11 * 60);
        near("over", archer.reach, archer.effectiveReach(), 1e-9);
    }

    /** That many steps, its health always whole. */
    private void stands(Unit u, int steps) {
        for (int i = 0; i < steps; i++) {
            u.hp = u.maxHp;
            app.steps(1);
        }
    }

    @Check("while Taunt lasts the foes near turn from the shaman to its army, whose party takes less damage")
    void taunt() {
        w.become(ShamanClass.WARRIOR);
        Unit mole = follower(MOLE, 3), boar = foe(BOAR, -1, 0);
        boar.baseMaxHp = boar.maxHp = boar.hp = boar.felt(5000);      // few enough for this party to be worth a fight
        w.damage(boar, 1, w.player);
        stands(boar, 30);
        same("without it: the shaman, one mole holds no line", w.player, boar.target);
        callOut(Power.TAUNT);
        stands(boar, 30);
        same("the mole", mole, boar.target);
        double share = w.bonus.damageTaken();
        stands(boar, 9 * 60);
        same("over", w.player, boar.target);
        near("a third less damage meanwhile", 0.7 * w.bonus.damageTaken(), share, 1e-9);
    }

    @Check("a Taunt calls the packs that hear it, at eight tiles at most; peaceful creatures graze on")
    void tauntCalls() {
        w.become(ShamanClass.WARRIOR);
        fell(0, 2);
        isTrue("chosen", w.choosePower(Power.TAUNT));
        WildPack rabbits = w.spawnPack(AnimalType.byId("rabbit"), w.player.x, w.player.y + 3 * w.ts, 2, 10);
        WildPack near = w.spawnPack(BOAR, w.player.x + 6 * w.ts, w.player.y, 1, 10), far = w.spawnPack(BOAR, w.player.x + 11 * w.ts, w.player.y, 1, 10);
        w.update(0);
        isTrue("none came by itself", !near.angryAtPlayer);
        w.usePower();
        isTrue("near", near.angryAtPlayer);
        isTrue("far", !far.angryAtPlayer);
        isTrue("the rabbits", !rabbits.angryAtPlayer);
    }

    @Check("while Thorns lasts what strikes a creature is bitten back as hard as by its own attack, from afar too; the shaman and venom bring nothing")
    void thorns() {
        w.become(ShamanClass.WARRIOR);
        Unit mole = follower(MOLE, 3), archer = foe(ARCHER, 30, 0);
        app.steps(1);
        archer.hp = archer.maxHp;
        w.damage(mole, archer.blow(), archer);
        near("without it", 0, lost(archer), 1e-6);
        callOut(Power.THORNS);
        archer.hp = archer.maxHp;
        w.damage(mole, archer.blow(), archer);
        double bite = archer.felt(mole.blow());
        near("bitten back", bite, lost(archer), 0.2);
        archer.hp = archer.maxHp;
        w.damage(mole, archer.blow() / 4, archer);
        near("a quarter of a blow", bite / 4, lost(archer), 0.2);
        archer.hp = archer.maxHp;
        w.damage(w.player, archer.blow(), archer);
        near("the shaman", 0, lost(archer), 0.2);
        mole.poisonDps = 10;
        mole.poisonTime = 3;
        mole.poisonSource = archer;
        isTrue("the venom worked", hurtWithin(mole, 40));
        near("venom", 0, lost(archer), 0.2);
    }

    // ------------------------------------------------------------------ THE SCREENS

    @Check("the class menu opens on the powers when one waits, its button takes it along, and its slot stands beside the abilities")
    void menu() {
        w.become(ShamanClass.HUNTER);
        isTrue("no slot yet", !app.texts().lines().anyMatch(l -> l.startsWith("X ")));
        fell(0, 2);
        isTrue("said at the hut", app.texts().contains("Choose your power"));
        app.press(Keys.VK_C);
        String page = app.texts();
        for (Power p : Power.of(ShamanClass.HUNTER)) {
            isTrue(p + " is explained", page.contains(p.displayName()));
        }
        isTrue("who teaches the other", page.contains("The Alpha Fox teaches one more"));
        app.clickOn("Learn it");
        same("the first of them", Power.PIERCING, save.build.power());
        isTrue("said", app.texts().contains("With you") && app.texts().contains("Not learnt"));
        app.press(Keys.VK_C);
        isTrue("its slot", app.texts().lines().anyMatch(l -> l.startsWith("X ")));
        UiFile.apply(Map.of("show.hud_power", "never"));
        isTrue("not by its rule", !app.texts().lines().anyMatch(l -> l.startsWith("X ")));
        UiFile.apply(Map.of());
    }

    @Check("every power has its name and its sentence in the story's file")
    void words() {
        for (Power p : Power.values()) {
            String id = "power." + p.name().toLowerCase(java.util.Locale.ROOT);
            isTrue(p + " has a name", Story.has(id + ".name") && !p.displayName().isEmpty());
            isTrue(p + " is explained", Story.has(id + ".does") && p.does().endsWith("."));
        }
    }

    @Check("a power that works stops with the class that knew it")
    void otherClass() {
        callOut(Power.TAUNT);
        isTrue("on", w.bonus.power.isOn(Power.TAUNT));
        w.become(ShamanClass.HUNTER);
        isTrue("off", !w.bonus.power.isOn(Power.TAUNT) && w.bonus.power.recharge() > 0);
    }
}
