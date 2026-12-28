package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.core.Text;
import com.example.app.core.UiFile;
import com.example.app.game.Achievements;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Hud;
import com.example.app.game.Person;
import com.example.app.game.Phoenix;
import com.example.app.game.Pickup;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.Unit;
import com.example.app.game.Village;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.game.WorldRenderer;
import com.example.app.game.bots.BotShaman;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The rules of a fight, in a real adventure without a window. */
final class FightRulesTest {

    private final HeadlessApp app;
    private final World w;

    FightRulesTest() {
        SaveData save = SaveData.create(3);
        save.bots.setProperty("bots.personalities", "HONORABLE");
        save.bots.setProperty("bots.count", "1");
        save.bots.setProperty("bots.alwaysReal", "true");
        app = HeadlessApp.adventure(save);
        w = app.world();
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
        for (int i = 0; i < 600 && w.bots.get(0).unit == null; i++) {
            app.steps(1);
        }
    }

    private Unit add(AnimalType type, int team, double x, double y) {
        Unit u = new Unit(type, team, w.ts);
        u.setPosition(x, y);
        w.addUnit(u);
        return u;
    }

    private Unit minion(AnimalType type) {
        Unit m = add(type, Unit.TEAM_PLAYER, w.player.x + w.ts, w.player.y);
        w.army.minions.add(m);
        w.army.assignSlots();
        return m;
    }

    @Check("a weak venom after a strong one that ran out does its own damage, not the strong one's")
    void venom() {
        Unit viper = null;
        for (AnimalType t : AnimalType.values()) {
            if (t.has("venom")) {
                viper = new Unit(t, Unit.TEAM_WILD, w.ts);
                break;
            }
        }
        isTrue("a species has venom", viper != null);
        Unit v = minion(AnimalType.BEAR);
        w.behaviors.onHit(viper, v, 10_000);
        double strong = v.poisonDps;
        w.behaviors.onHit(viper, v, 10);
        near("the strongest counts while it lasts", strong, v.poisonDps, 1e-9);
        v.poisonTime = 0;
        w.behaviors.onHit(viper, v, 10);
        near("then the new one", strong / 1000, v.poisonDps, 1e-9);
    }

    @Check("a rival's creatures too go for a Warrior's four close fighters rather than for the shaman beside them")
    void lineAgainstRivals() {
        w.attackRivals = true;
        for (ShamanClass c : new ShamanClass[]{null, ShamanClass.WARRIOR}) {
            w.become(c);
            for (int i = w.army.minions.size(); i < 4; i++) {
                Unit bear = minion(AnimalType.BEAR);
                bear.setPosition(w.player.x + 3 * w.ts, w.player.y);
                bear.speed = 0;
                bear.baseMaxHp = bear.maxHp = bear.hp = 1e18;
            }
            Unit rival = rivalNextTo(w.player), mouse = new Unit(AnimalType.MOUSE, rival.team, w.ts);
            mouse.bot = w.bots.get(0);
            mouse.setPosition(w.player.x - w.ts, w.player.y);
            mouse.speed = 0;
            w.addUnit(mouse);
            w.damage(w.player, 1, mouse);
            for (int i = 0; i < 20; i++) {
                mouse.hp = mouse.maxHp;
                app.steps(1);
            }
            same("the shaman is its target, " + c, c == null, mouse.target == w.player);
            isTrue("it has one", mouse.target != null);
            w.takeOut(mouse);
        }
    }

    private Unit rivalNextTo(Unit m) {

        BotShaman b = w.bots.get(0);
        isTrue("the rival is in the world", b.unit != null);
        b.unit.baseMaxHp = b.unit.maxHp = b.unit.hp = 1e9;
        b.unit.setPosition(m.x + w.ts, m.y);
        return b.unit;
    }

    @Check("the army leaves a rival alone, even one that attacks, until the player's order")
    void rivalsOnOrderOnly() {
        Unit m = minion(AnimalType.MOUSE);
        m.baseMaxHp = m.maxHp = m.hp = 1e9;
        app.steps(1);
        Unit rival = rivalNextTo(m);
        isTrue("no order at the start", !w.attackRivals);
        for (int i = 0; i < 90; i++) {
            w.damage(m, 1, rival);
            app.steps(1);
            isTrue("not its target", m.target != rival);
        }
        w.attackRivals = true;
        rivalNextTo(m);
        w.damage(m, 1, rival);
        same("on the order it hits back", rival, m.target);
        w.attackRivals = false;
        app.steps(20);
        isTrue("the rival still stands", !rival.dead);
        isTrue("the order taken back, it lets go", m.target != rival);
    }

    private Unit wild(AnimalType type, double tilesAway) {
        WildPack pack = w.spawnPack(type, w.player.x + tilesAway * w.ts, w.player.y, 1, 12);
        app.steps(1);
        Unit u = pack.members.get(0);
        u.setPosition(w.player.x + tilesAway * w.ts, w.player.y);
        u.baseMaxHp = u.maxHp = u.hp = 1e15;
        u.speed = 0;
        return u;
    }

    @Check("told to, the player's side leaves the wild alone; those that hurt it are fought, with their pack, until they stop")
    void wildLeftAlone() {
        app.villageAway();
        for (WildPack p : new ArrayList<>(w.packs)) {
            w.removePack(p);
        }
        app.press(Keys.VK_G);
        isTrue("told", w.spareWild);
        Unit m = minion(AnimalType.BEAR), shooter = minion(AnimalType.byId("squirrel"));
        m.baseMaxHp = m.maxHp = m.hp = shooter.baseMaxHp = shooter.maxHp = shooter.hp = 1e12;
        Unit calm = wild(AnimalType.byId("rabbit"), 1.5), other = wild(AnimalType.byId("mole"), -1.5);
        other.dmg = calm.dmg = 0;
        double hp = calm.hp, otherHp = other.hp;
        app.steps(180);
        near("the one that grazes is not touched", hp, calm.hp, 1);
        near("nor is the one beside it", otherHp, other.hp, 1);
        w.damage(m, 1, other);
        isTrue("the one that hurt us is fought", isHurt(other, 120));
        near("the other one still not", hp, calm.hp, 1);
        w.damage(other, 1e18, null);
        app.press(Keys.VK_G);
        calm.atkTimer = 1e9;
        isTrue("told to attack again, it does", !w.spareWild && isHurt(calm, 120));
        same("the bear too", calm, m.target);
        app.press(Keys.VK_G);
        app.steps(600);
        isTrue("called off in the middle of a fight, it lets go", !calm.dead && !isHurt(calm, 120));
    }

    /** Something hurts it in that many steps, though it heals in between. */
    private boolean isHurt(Unit u, int steps) {
        for (int i = 0; i < steps; i++) {
            double hp = u.hp;
            app.steps(1);
            if (u.hp < hp) {
                return true;
            }
        }
        return false;
    }

    @Check("the creatures of a rival leave the village in peace but while he is at war with the player and finds him there; then its guards strike them")
    void rivalsAndTheVillage() {
        Village village = ((AdventureMode) w.mode).village();
        Village.Villager elder = village.of(Person.ELDER);
        BotShaman b = w.bots.get(0);
        Unit bear = add(AnimalType.BEAR, b.team, elder.x() + w.ts, elder.y());
        bear.bot = b;
        bear.dmg = 0.5 * AnimalType.strongestOf(0).toughness / bear.points.sharp;     // a guard has ten times that health: time to strike back
        b.unit.maxHp = b.unit.hp = w.player.maxHp = w.player.baseMaxHp = 1e12;
        bear.maxHp = bear.hp = bear.felt(1e12);
        double[] hp = new double[2];
        for (int war = 0; war < 2; war++) {
            for (int i = 0; i < 180 + 600 * war; i++) {        // in peace the bear leaves the village: it comes back first
                new ArrayList<>(w.packs).forEach(w::removePack);
                b.unit.setPosition(elder.x() + 2 * w.ts, elder.y() + w.ts);
                w.player.setPosition(elder.x() - 5 * w.ts, elder.y() + 5 * w.ts);
                w.player.hp = w.player.maxHp;
                app.steps(1);
            }
            hp[war] = village.people.stream().mapToDouble(v -> v.body.hp / v.body.maxHp).min().orElseThrow();
            if (war == 0) {
                same("nor do the guards strike", bear.maxHp, bear.hp);
            }
            w.diplomacy.onAttack(b.team, Unit.TEAM_PLAYER);
        }
        near("in peace", 1, hp[0], 1e-9);
        isTrue("at war", hp[1] < 0.99);
        isTrue("the guards strike", bear.hp < bear.maxHp);
    }

    @Check("the player's order reaches the rivals twelve tiles around, no further")
    void orderReach() {
        BotShaman b = w.bots.get(0);
        w.attackRivals = true;
        for (int tiles : new int[]{11, 13}) {
            for (int i = 0; i < 61; i++) {       // the sides look around once a second
                b.unit.setPosition(w.player.x + tiles * w.ts, w.player.y);
                app.steps(1);
            }
            same("at " + tiles + " tiles", tiles < 12, w.diplomacy.ordered(b.team));
        }
    }

    @Check("a blow takes its damage off, no more and no less, and kills at the last point of health")
    void blows() {
        Unit wolf = add(AnimalType.WOLF, Unit.TEAM_WILD, w.player.x + 3 * w.ts, w.player.y);
        double full = wolf.maxHp;
        w.damage(wolf, wolf.toughness() / 4, w.player);
        near("three quarters left", 0.75, wolf.hp / full, 1e-9);
        w.damage(wolf, wolf.toughness() * 0.999, w.player);
        isTrue("alive by a hair", !wolf.dead);
        w.damage(wolf, wolf.toughness(), w.player);
        isTrue("dead", wolf.dead);
        w.damage(wolf, 1, w.player);
        app.steps(1);
        same("one death", 1.0, w.stats.kills);
    }

    @Check("health, damage and heals show in numbers in play, and not where their rules say never")
    void numbers() {
        Unit wolf = add(AnimalType.WOLF, Unit.TEAM_WILD, w.player.x + 2 * w.ts, w.player.y);
        wolf.baseMaxHp = wolf.maxHp = wolf.hp = 1e18;      // the bear beside it hits hard
        w.heroes.kills[AnimalType.BEAR.ordinal()] = 100;
        w.heroes.deploy(AnimalType.BEAR);
        app.steps(1);
        Unit hero = w.heroes.unitOf(AnimalType.BEAR);
        hero.baseMaxHp = hero.maxHp = hero.hp = 3e18;
        try {
            for (boolean shown : new boolean[]{true, false}) {
                UiFile.apply(shown ? Map.of() : Map.of("show.damage_numbers", "never", "show.heal_numbers", "never", "show.health_numbers", "never"));
                w.effects.clear();
                w.damage(wolf, 1234 * wolf.points.hard, w.player);
                w.damage(w.player, 2345 * w.player.points.hard, wolf);
                w.pickups.add(new Pickup(w.player.x, w.player.y));
                app.steps(1);
                Drawn drawn = new Drawn();
                WorldRenderer.draw(w, drawn.gfx);
                Hud.draw(drawn.gfx, w);
                String text = drawn.calls.stream().filter(c -> c.startsWith("drawString")).collect(Collectors.joining("\n"));
                for (String number : new String[]{Text.num(1234), "-" + Text.num(2345), "+" + Text.num(w.player.maxHp * Pickup.SELF_HEAL),
                        Text.num(w.player.maxHp), Text.num(hero.maxHp)}) {
                    same(number + (shown ? " as the game is" : " with rules that say never"), shown, text.contains(number));
                }
            }
        } finally {
            UiFile.apply(Map.of());
        }
    }

    @Check("every blow in sight says what it took: to one of the player's side, by it, and between others")
    void everyBlow() {
        app.villageAway();
        Unit bear = minion(AnimalType.BEAR);
        Unit wolf = add(AnimalType.WOLF, Unit.TEAM_WILD, w.player.x + 2 * w.ts, w.player.y), mole = add(AnimalType.byId("mole"), Unit.TEAM_WILD, w.player.x, w.player.y + 2 * w.ts);
        Unit far = add(AnimalType.WOLF, Unit.TEAM_WILD, w.player.x + 60 * w.ts, w.player.y);
        for (Unit u : List.of(bear, wolf, mole, far)) {
            u.baseMaxHp = u.maxHp = u.hp = 1e18;
        }
        w.effects.clear();
        w.damage(bear, 1234 * bear.points.hard, wolf);
        w.damage(wolf, 2345 * wolf.points.hard, bear);
        w.damage(mole, 3456 * mole.points.hard, wolf);
        w.damage(far, 4567 * far.points.hard, bear);
        Drawn drawn = new Drawn();
        WorldRenderer.draw(w, drawn.gfx);
        String text = drawn.calls.stream().filter(c -> c.startsWith("drawString")).collect(Collectors.joining("\n"));
        for (String number : List.of("-" + Text.num(1234), Text.num(2345), Text.num(3456))) {
            isTrue(number, text.contains(number));
        }
        isTrue("nothing for a blow out of sight", !text.contains(Text.num(4567)));
    }

    @Check("a healer heals the wounded of its army, and how much shows, but where its rule says never")
    void healer() {
        app.villageAway();
        AnimalType type = Arrays.stream(AnimalType.values()).filter(t -> t.behavior.equals("healer")).findFirst().orElseThrow();
        minion(type);
        Unit bear = minion(AnimalType.BEAR);
        try {
            for (boolean shown : new boolean[]{true, false}) {
                UiFile.apply(shown ? Map.of() : Map.of("show.heal_numbers", "never"));
                app.steps(180);       // what was said before is gone
                bear.hp = bear.maxHp * 0.3;
                boolean said = false;
                for (int i = 0; i < 40; i++) {
                    app.steps(6);
                    Drawn drawn = new Drawn();
                    WorldRenderer.draw(w, drawn.gfx);
                    said |= drawn.calls.stream().anyMatch(c -> c.matches("drawString \\+[0-9].*"));
                }
                isTrue("healed", bear.hp > bear.maxHp * 0.3);
                same(shown ? "said" : "not said", shown, said);
            }
        } finally {
            UiFile.apply(Map.of());
        }
    }

    @Check("a wild creature that is hit fights back, and so does the army against it")
    void wildFightsBack() {
        Unit m = minion(AnimalType.BEAR);
        app.steps(1);
        Unit wolf = add(AnimalType.WOLF, Unit.TEAM_WILD, m.x + w.ts, m.y);
        w.damage(m, 1, wolf);
        same("the creature's target", wolf, m.target);
    }

    @Check("an enraged boss's copy comes back calm from a save, an ordinary creature as it was")
    void enrageNotKept() {
        AnimalType boss = AnimalType.bossOfZone(0);
        Unit b = w.restoreMinion(new SaveData.Minion(boss, false, 1, 100, 10, boss.atk * 0.5, boss.speed * 2, 1));
        near("attack", boss.atk, b.atkInterval, 1e-9);
        near("speed", boss.speed, b.speed, 1e-9);
        AnimalType wolf = AnimalType.WOLF;
        Unit c = w.restoreMinion(new SaveData.Minion(wolf, false, 1, 100, 10, wolf.atk * 0.9, wolf.speed * 1.1, 1));
        near("attack", wolf.atk * 0.9, c.atkInterval, 1e-9);
    }

    @Check("a creature's steps count the ground it covers, in its own size: held by the edge of the world, its feet stop")
    void steps() throws ReflectiveOperationException {
        var move = World.class.getDeclaredMethod("move", Unit.class, double.class);
        move.setAccessible(true);
        Unit bear = new Unit(AnimalType.BEAR, Unit.TEAM_WILD, w.ts);
        bear.setPosition(w.player.x, w.player.y);
        bear.moveX = 1;
        double way = bear.steps.way(), x = bear.x;
        move.invoke(w, bear, 0.1);
        isTrue("it walks", bear.x > x);
        near("the way", (bear.x - x) / bear.drawPx(), bear.steps.way() - way, 1e-9);
        bear.setPosition(1, w.player.y);
        bear.moveX = -1;
        way = bear.steps.way();
        move.invoke(w, bear, 0.1);
        near("held", way, bear.steps.way(), 1e-9);
    }

    @Check("a unit taken out in the step it was added never enters the world")
    void takenOutAtOnce() {
        Unit u = add(AnimalType.WOLF, Unit.TEAM_WILD, w.player.x + 5 * w.ts, w.player.y);
        w.takeOut(u);
        app.steps(1);
        isTrue("not in the world", !w.units.contains(u));
    }

    @Check("the player's own win over the phoenix is the achievement, not a rival's")
    void phoenix() throws ReflectiveOperationException {
        HeadlessApp.noAchievements();
        var unit = Phoenix.class.getDeclaredField("unit");
        var phoenix = AdventureMode.class.getDeclaredField("phoenix");
        unit.setAccessible(true);
        phoenix.setAccessible(true);
        for (boolean byRival : new boolean[]{true, false}) {
            Unit bird = new Unit(AnimalType.byId(Phoenix.ID), Unit.TEAM_WILD, w.ts);
            unit.set(phoenix.get(w.mode), bird);
            if (byRival) {
                w.mode.onWildKilledByBot(bird, w.bots.get(0));
            } else {
                w.mode.onWildKilled(bird, w.player);
            }
            same(byRival ? "after a rival's win" : "after the player's", !byRival, Achievements.get().has(Achievements.Id.PHOENIX));
        }
    }

    @Check("the phoenix struck down rises once from its ashes with half its health, and dies the next time")
    void rebirth() {
        Unit bird = add(AnimalType.byId(Phoenix.ID), Unit.TEAM_WILD, w.player.x + 20 * w.ts, w.player.y);
        app.steps(1);
        w.damage(bird, 2 * bird.toughness(), w.player);
        isTrue("it lives", !bird.dead && bird.reborn);
        near("half its health", 0.5, bird.hp / bird.maxHp, 1e-9);
        w.damage(bird, 2 * bird.toughness(), w.player);
        isTrue("dead", bird.dead);
    }

    @Check("a boss under 30% of its health is enraged until it is healed to the full")
    void rageEnds() {
        AnimalType boss = AnimalType.bossOfZone(0);
        Unit b = minion(boss);
        app.steps(1);
        b.hp = b.maxHp * 0.2;
        app.steps(1);
        isTrue("enraged", b.enraged && b.atkInterval < boss.atk);
        b.hp = b.maxHp * 0.9;
        app.steps(1);
        isTrue("still", b.enraged);
        b.hp = b.maxHp;
        app.steps(1);
        isTrue("calm", !b.enraged);
        near("attack", boss.atk, b.atkInterval, 1e-9);
        near("speed", boss.speed, b.speed, 1e-9);
    }

    @Check("peace made: a rival's creatures let go, and an arrow already in flight does not start the war again")
    void peace() {
        BotShaman b = w.bots.get(0);
        Unit m = minion(AnimalType.BEAR);
        m.baseMaxHp = m.maxHp = m.hp = 1e18;      // these shamans' health makes huge blows
        rivalNextTo(m);
        Unit c = new Unit(AnimalType.WOLF, b.team, w.ts);
        c.bot = b;
        c.setPosition(m.x + w.ts, m.y);
        w.addUnit(c);
        w.damage(m, 1, c);
        app.steps(1);
        c.target = m;
        isTrue("at war", w.diplomacy.hostile(b.team, Unit.TEAM_PLAYER));
        w.diplomacy.makePeace(b.team, Unit.TEAM_PLAYER);
        app.steps(20);
        isTrue("let go", c.target != m);
        w.damage(m, 1, c);
        isTrue("the arrow", !w.diplomacy.hostile(b.team, Unit.TEAM_PLAYER));
        w.time += 5;
        w.damage(m, 1, c);
        isTrue("a new attack", w.diplomacy.hostile(b.team, Unit.TEAM_PLAYER));
    }

    @Check("the Taming Bell spends a charge only for a creature that joins")
    void bell() {
        while (!w.army.isFull()) {
            minion(AnimalType.BEAR);
        }
        w.sureTames = 2;
        Unit mouse = new Unit(AnimalType.MOUSE, Unit.TEAM_WILD, w.ts);
        isTrue("no room for a weaker one", w.tryCapture(mouse) == null);
        same("charges", 2, w.sureTames);
        w.removeUnit(w.army.minions.get(0));
        isTrue("it joins", w.tryCapture(mouse) != null);
        same("charges left", 1, w.sureTames);
    }

    @Check("a fallen hero taken out and sent again still waits its 30 seconds")
    void fallenHeroWaits() {
        AnimalType t = AnimalType.BEAR;
        w.heroes.kills[t.ordinal()] = 100;
        isTrue("sent", w.heroes.deploy(t));
        app.steps(1);
        w.damage(w.heroes.unitOf(t), 2 * w.heroes.unitOf(t).maxToughness(), null);
        app.steps(1);
        w.heroes.recall(t);
        isTrue("sent again", w.heroes.deploy(t));
        app.steps(1);
        isTrue("not there yet", w.heroes.unitOf(t) == null && w.heroes.respawnLeft(t) > 29);
        app.steps(31 * 60);
        isTrue("back", w.heroes.unitOf(t) != null);
    }

    @Check("an Honorable rival's challenge ends with its fight")
    void challengeEnds() {
        BotShaman b = w.bots.get(0);
        w.diplomacy.playerChallenges(b);
        w.attackRivals = false;
        same("challenged", Unit.TEAM_PLAYER, w.diplomacy.challengeOf(b.team));
        b.unit.setPosition(w.player.x + 60 * w.ts, w.player.y);
        w.time += 100;      // past the 90 s of an attack
        app.steps(120);
        same("over", -1, w.diplomacy.challengeOf(b.team));
    }
}
