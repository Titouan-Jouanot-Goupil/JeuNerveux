package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.Marked;
import com.example.app.core.TextStyle;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Building;
import com.example.app.game.DarkPath;
import com.example.app.game.Equipment;
import com.example.app.game.HeroRoster;
import com.example.app.game.Person;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.Story;
import com.example.app.game.Talk;
import com.example.app.game.Unit;
import com.example.app.game.Village;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.tile.Tiles;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The village around the first camp hut: its people, what they say and remember, the Smith's work and the Trainer's fights. */
final class VillageTest {

    private static final AnimalType RAT = AnimalType.byId("rat"), KING = AnimalType.byId("rat_king");

    private final SaveData save = SaveData.create(3);
    private final HeadlessApp app;
    private final World w;
    private final AdventureMode mode;

    VillageTest() {
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
        mode = (AdventureMode) w.mode;
    }

    private void standBy(Person p) {
        Village.Villager v = mode.village().of(p);
        w.player.setPosition(v.x(), v.y() + w.ts);
        app.steps(1);
    }

    /** A talk with that one, led to where an answer does that (whatever the texts say); null when there is no way to it. */
    private Talk leadTo(Person p, String deed) {
        return Talking.leadTo(mode, p, deed);
    }

    private static int at(Talk talk, String deed) {
        return Talking.at(talk, deed);
    }

    /** That is asked of them, and they do it. */
    private void ask(Person p, String deed) {
        isTrue(deed + " can be asked", Talking.ask(mode, p, deed));
    }

    /** The number of the first answer to what that one says first that goes on, or ends the talk. */
    private int number(Person p, boolean ends) {
        List<Talk.Answer> answers = mode.talkTo(p).answers();
        return IntStream.range(0, answers.size()).filter(i -> answers.get(i).line().next().isEmpty() == ends).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------------ WHERE THEY ARE

    @Check("everyone and everything of the village stands on open ground beside the first camp hut")
    void places() {
        same("people", 4L, mode.village().people.stream().filter(v -> v.who() != Person.GUARD).count());
        same("buildings", 8, mode.village().places.size());
        double x = (mode.info().startCol + 0.5) * w.ts, y = (mode.info().startRow + 0.8) * w.ts;
        for (Village.Villager v : mode.village().people) {
            isTrue(v.who() + " on open ground", !w.isBlocked(v.x(), v.y(), w.player));
            isTrue(v.who() + " near", v.who() == Person.GUARD ? mode.inVillage(v.x(), v.y()) : Math.hypot(v.x() - x, v.y() - y) < 11 * w.ts);
        }
        mode.village().places.forEach(p -> isTrue(p.what() + " near", Math.hypot(p.x() - x, p.y() - y) < 11 * w.ts));
    }

    private boolean isGravel(int col, int row) {
        return app.tileM.layerTile(col, row, 0) == Tiles.GRAVEL;
    }

    /** Every tile of gravel that one walks to from the camp hut without leaving the gravel. */
    private Set<Integer> roads() {
        Set<Integer> seen = new HashSet<>(Set.of(mode.info().startCol + mode.info().startRow * 10_000));
        Deque<Integer> next = new ArrayDeque<>(seen);
        while (!next.isEmpty()) {
            int at = next.poll();
            for (int to : new int[]{at - 1, at + 1, at - 10_000, at + 10_000}) {
                if (isGravel(to % 10_000, to / 10_000) && seen.add(to)) {
                    next.add(to);
                }
            }
        }
        return seen;
    }

    /** How far that spot is from the nearest of these tiles, in tiles. */
    private double away(Set<Integer> tiles, double x, double y) {
        return tiles.stream().mapToDouble(at -> Math.hypot(at % 10_000 + 0.5 - x / w.ts, at / 10_000 + 0.5 - y / w.ts)).min().orElseThrow();
    }

    @Check("gravel roads lead from the camp hut to all that is built in the village and out of its gates, on open ground, and nothing grows on them")
    void gravelRoads() {
        Set<Integer> roads = roads();
        isTrue("gravel at the camp hut", isGravel(mode.info().startCol, mode.info().startRow));
        for (Village.Place p : mode.village().places) {
            isTrue(p.what() + " has its road", away(roads, p.x(), p.y()) < 2);
        }
        guards().forEach(g -> isTrue("a road through its gate", away(roads, g.x(), g.y()) < 2.5));
        for (int at : roads) {
            isTrue("open ground", !app.tileM.isSolidTile(at % 10_000, at / 10_000));
            same("nothing on it", 0, app.tileM.layerTile(at % 10_000, at / 10_000, 1));
        }
        isTrue("out of the village", roads.stream().anyMatch(at -> !mode.inVillage((at % 10_000 + 0.5) * w.ts, (at / 10_000 + 0.5) * w.ts)));
    }

    // ------------------------------------------------------------------ THE FENCE AND THE GUARDS

    /** Every tile one walks to from the camp hut, within so many tiles; who leaps goes over what is built. */
    private Set<Integer> reached(int tiles, boolean leaps) {
        int startCol = mode.info().startCol, startRow = mode.info().startRow;
        Set<Integer> seen = new HashSet<>(Set.of(startCol + startRow * 10_000));
        Deque<Integer> next = new ArrayDeque<>(seen);
        while (!next.isEmpty()) {
            int at = next.poll(), c = at % 10_000, r = at / 10_000;
            for (int[] to : new int[][]{{c - 1, r}, {c + 1, r}, {c, r - 1}, {c, r + 1}}) {
                boolean shut = leaps ? app.tileM.isSolidGround(to[0], to[1]) : app.tileM.isSolidTile(to[0], to[1]);
                if (!shut && Math.abs(to[0] - startCol) <= tiles && Math.abs(to[1] - startRow) <= tiles && seen.add(to[0] + to[1] * 10_000)) {
                    next.add(to[0] + to[1] * 10_000);
                }
            }
        }
        return seen;
    }

    /** Every tile of the fence. */
    private Set<Integer> posts() {
        return reached(30, true).stream().filter(at -> app.tileM.isSolidTile(at % 10_000, at / 10_000)).collect(Collectors.toSet());
    }

    /** A tile of the fence with open ground west and east of it, none of its posts there nor the army's camp. */
    private int[] post() {
        for (int at : reached(30, true)) {
            int c = at % 10_000, r = at / 10_000;
            if (app.tileM.isSolidTile(c, r) && !app.tileM.isSolidTile(c - 1, r) && !app.tileM.isSolidTile(c + 1, r) && app.tileM.isSolidTile(c, r - 1) && app.tileM.isSolidTile(c, r + 1)
                    && mode.inVillage((c - 3.5) * w.ts, (r + 0.5) * w.ts) != mode.inVillage((c + 4.5) * w.ts, (r + 0.5) * w.ts)
                    && IntStream.rangeClosed(-4, 4).noneMatch(i -> i != 0 && app.tileM.isSolidTile(c + i, r))) {
                return new int[]{c, r};
            }
        }
        throw new AssertionError("no fence");
    }

    @Check("the fence of the village keeps nobody in: with its gates one walks wherever one walked without it")
    void fenceHasGates() {
        Set<Integer> without = reached(45, true), with = reached(45, false);
        long posts = without.stream().filter(at -> app.tileM.isSolidTile(at % 10_000, at / 10_000)).count();
        isTrue("a fence of " + posts + " posts", posts > 15);
        same("ground shut off", 0L, without.stream().filter(at -> !with.contains(at) && !app.tileM.isSolidTile(at % 10_000, at / 10_000)).count());
        isTrue("guards at each gate", mode.village().people.stream().filter(v -> v.who() == Person.GUARD).count() >= 4);
        for (Village.Villager v : mode.village().people) {
            isTrue(v.who() + " stands inside, on open ground", !w.isBlocked(v.x(), v.y(), w.player));
        }
    }

    @Check("wild creatures and shamans walk round the fence, what a shaman tamed leaps over it, and one sees and shoots over it")
    void whoTheFenceStops() {
        int[] at = post();
        double x = (at[0] + 0.5) * w.ts, y = (at[1] + 0.8) * w.ts;
        isTrue("a wild one", w.isBlocked(x, y, new Unit(RAT, Unit.TEAM_WILD, w.ts)));
        isTrue("the shaman", w.isBlocked(x, y, w.player));
        isTrue("not a tamed one", !w.isBlocked(x, y, new Unit(RAT, Unit.TEAM_PLAYER, w.ts)));
        isTrue("nor a bird", !w.isBlocked(x, y, new Unit(AnimalType.byId("owl"), Unit.TEAM_WILD, w.ts)));
        isTrue("nor a look", w.clearLine(x - 2 * w.ts, y, x + 2 * w.ts, y));
    }

    private List<Village.Villager> guards() {
        return mode.village().people.stream().filter(v -> v.who() == Person.GUARD).toList();
    }

    private Village.Villager guard() {
        return guards().getFirst();
    }

    private void noPacks() {
        new ArrayList<>(w.packs).forEach(w::removePack);
    }

    /** A wild creature that stands still beside that one. */
    private Unit beside(Village.Villager v, AnimalType type) {
        Unit u = new Unit(type, Unit.TEAM_WILD, w.ts);
        u.setPosition(v.x(), v.y() + w.ts);
        u.speed = 0;
        w.addUnit(u);
        return u;
    }

    /** That many of the strongest ordinary creatures of the zone come to that one; whether it still stands so many seconds later. */
    private boolean standsUpTo(Village.Villager v, int many, int seconds) {
        noPacks();
        WildPack pack = w.spawnPack(AnimalType.strongestOf(0), v.x(), v.y() + w.ts, many, 12);
        for (int i = 0; i < seconds * 60 && v.isUp() && !pack.isEmpty(); i++) {
            app.steps(1);
        }
        w.removePack(pack);
        return v.isUp();
    }

    /** The shaman is out of all this, and nothing hurts him. */
    private void keepAway() {
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        w.player.dmg = 0;
        w.player.setPosition(w.player.x + 40 * w.ts, w.player.y);
        app.steps(2);
    }

    @Check("a guard hits as hard as the strongest ordinary creature of its zone, for nobody's gain, and leaves the last blow to a shaman who fights it")
    void guardsHit() {
        keepAway();
        AnimalType strongest = AnimalType.strongestOf(0);
        Village.Villager one = guard();
        mode.village().people.removeIf(v -> v.who() == Person.GUARD && v != one);
        app.steps(1);
        Unit target = beside(one, RAT);
        target.baseMaxHp = target.maxHp = target.hp = target.felt(strongest.force) * 2.5;
        double essence = w.essenceEarned, gold = w.stats.gold, xp = w.xp, before = target.hp;
        for (int i = 0; i < 120 && target.hp >= before; i++) {
            app.steps(1);
        }
        near("one blow", strongest.force, (before - target.hp) * target.points.hard, strongest.force * 0.02);
        app.steps(600);
        isTrue("brought down", target.dead);
        isTrue("nobody's gain", essence == w.essenceEarned && gold == w.stats.gold && xp == w.xp && w.army.minions.isEmpty());
        Unit fought = beside(one, RAT);
        fought.baseMaxHp = fought.maxHp = fought.hp = fought.felt(strongest.force) * 2.5;
        w.damage(fought, 10, w.player);
        app.steps(600);
        isTrue("still up for the shaman", !fought.dead && fought.hp < fought.maxHp / 2);
        w.damage(fought, 1e12, w.player);
        app.steps(1);
        isTrue("his gain", fought.dead && w.xp > xp);
    }

    @Check("a guard alone beats some of the strongest ordinary creatures of its zone, and falls to ten of them")
    void guardsFall() {
        keepAway();
        Village.Villager one = guard();
        mode.village().people.removeIf(v -> v.who() == Person.GUARD && v != one);
        isTrue("three", standsUpTo(one, 3, 60));
        one.body.hp = one.body.maxHp;
        isTrue("ten", !standsUpTo(one, 10, 60));
    }

    @Check("the guards walk the roads of the village and come back to their gate, those of the army's camp walk about there, and one of the two always stays")
    void guardsWalk() {
        keepAway();
        List<Village.Villager> guards = guards();
        List<double[]> posts = guards.stream().map(g -> new double[]{g.x(), g.y()}).toList();
        Set<Integer> roads = roads();
        double[] farthest = new double[guards.size()];
        int[] back = new int[guards.size()];
        for (int s = 0; s < 240; s++) {
            for (int step = 0; step < 60; step++) {
                noPacks();
                app.steps(1);
            }
            for (int i = 0; i < guards.size(); i++) {
                double away = Math.hypot(guards.get(i).x() - posts.get(i)[0], guards.get(i).y() - posts.get(i)[1]) / w.ts;
                farthest[i] = Math.max(farthest[i], away);
                back[i] += away < 1 && farthest[i] > 3 ? 1 : 0;
                boolean ofCamp = mode.village().camp.isIn(posts.get(i)[0], posts.get(i)[1], 0);
                isTrue("on a road, or beside its gate", ofCamp ? mode.village().camp.isIn(guards.get(i).x(), guards.get(i).y(), 0.5) : away < 4.5 || away(roads, guards.get(i).x(), guards.get(i).y()) < 1.4);
                isTrue("open ground", !w.isBlocked(guards.get(i).x(), guards.get(i).y(), w.player));
                int other = i ^ 1;
                isTrue("one stays", away < 1.1 || Math.hypot(guards.get(other).x() - posts.get(other)[0], guards.get(other).y() - posts.get(other)[1]) < 1.1 * w.ts);
            }
        }
        for (int i = 0; i < guards.size(); i++) {
            isTrue("guard " + i + " walked " + farthest[i] + " tiles", farthest[i] > 3 && back[i] > 0);
        }
    }

    @Check("the guards run at a wild creature that got inside the fence and beat it down from up close; one outside they leave alone")
    void guardsRun() {
        keepAway();
        noPacks();
        Village.Villager elder = mode.village().of(Person.ELDER);
        Unit in = beside(elder, RAT);
        double nearest = guards().stream().mapToDouble(g -> g.body.distanceTo(in)).min().orElseThrow();
        isTrue("none of them beside it yet", nearest > 2 * w.ts);
        double hp = in.hp;
        for (int i = 0; i < 60 * 20 && in.hp == hp; i++) {
            app.steps(1);
        }
        isTrue("struck", in.hp < hp);
        isTrue("from up close", guards().stream().anyMatch(g -> g.body.distanceTo(in) < 1.5 * w.ts));
        app.steps(60 * 10);
        isTrue("beaten", in.dead);
        noPacks();
        int[] post = post();
        Unit out = new Unit(AnimalType.byId("mouse"), Unit.TEAM_WILD, w.ts);      // it attacks nobody
        out.setPosition((post[0] + (mode.inVillage((post[0] + 2.5) * w.ts, post[1] * w.ts) ? -4 : 4)) * w.ts, (post[1] + 0.8) * w.ts);
        out.speed = 0;
        w.addUnit(out);
        app.steps(60 * 15);
        isTrue("left alone", !out.dead && out.hp == out.maxHp);
    }

    @Check("the guards come to help a shaman who is attacked in the village, also from outside its fence")
    void guardsHelp() {
        app.steps(1);
        noPacks();
        int[] post = post();
        int in = mode.inVillage((post[0] + 3.5) * w.ts, (post[1] + 0.8) * w.ts) ? 1 : -1;
        w.player.setPosition((post[0] + 0.5 + in) * w.ts, (post[1] + 0.8) * w.ts);
        Unit rat = new Unit(RAT, Unit.TEAM_WILD, w.ts);
        rat.setPosition((post[0] + 0.5 - 3 * in) * w.ts, (post[1] + 0.8) * w.ts);
        rat.speed = 0;
        rat.baseMaxHp = rat.maxHp = rat.hp = 400;
        w.addUnit(rat);
        boolean atShaman = false;
        for (int i = 0; i < 60 * 15 && (rat.lastAttacker == null || !rat.lastAttacker.isVillager()); i++) {
            app.steps(1);
            atShaman |= rat.target == w.player;
        }
        isTrue("it was at the shaman", atShaman);
        isTrue("struck by a guard", rat.lastAttacker != null && rat.lastAttacker.isVillager());
    }

    @Check("wild packs come up to the village and now and then one tries to get in: the guards beat it, and who stands in the village is not hurt")
    void theWildComes() {
        Set<Integer> posts = posts();
        int near = 0, seconds = 60 * 12;
        double[] health = new double[1];
        Set<WildPack> tries = new HashSet<>();
        Set<Unit> seen = new HashSet<>();
        for (int s = 0; s < seconds; s++) {
            app.steps(60);
            boolean any = false;
            for (WildPack p : w.packs) {
                if (p.hasRoamGoal && mode.inVillage(p.roamX, p.roamY)) {
                    tries.add(p);
                }
                for (Unit u : p.members) {
                    any |= away(posts, u.x, u.y) < 4;
                    seen.add(u);
                }
            }
            near += any ? 1 : 0;
            health[0] = Math.max(health[0], 1 - w.player.hpRatio());
        }
        isTrue("some near the fence " + near + " s of " + seconds, near > seconds / 10);
        isTrue("some on their way in, not all: " + tries.size(), !tries.isEmpty() && tries.size() < 20);
        isTrue("some at the guards", seen.stream().anyMatch(u -> u.lastAttacker != null && u.lastAttacker.isVillager()));
        isTrue("the shaman lost " + health[0], health[0] < 0.5 && !w.player.dead);
        isTrue("the guards stand", guards().stream().allMatch(Village.Villager::isUp));
    }

    @Check("a calm pack that roams far from the village is led up to its fence, no elite and nobody who fights")
    void led() {
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        double x = w.player.x, y = w.player.y;
        WildPack far = null;
        for (int turn = 0; turn < 64 && far == null; turn++) {
            double toX = x + Math.cos(turn * 0.1) * 20 * w.ts, toY = y + Math.sin(turn * 0.1) * 20 * w.ts;
            if (!w.isBlocked(toX, toY, w.player) && !mode.village().camp.isIn(toX, toY, 6) && w.clearLine(toX, toY, x + Math.cos(turn * 0.1) * 13 * w.ts, y + Math.sin(turn * 0.1) * 13 * w.ts)) {
                far = w.spawnPack(AnimalType.byId("mouse"), toX, toY, 1, 0);
            }
        }
        isTrue("a pack", far != null);
        far.roams = true;
        Unit mouse = far.leader();
        mouse.speed = 0;
        Set<Integer> posts = posts();
        int led = 0, ledElite = 0;
        for (int i = 0; i < 60 * 420; i++) {
            for (WildPack p : new ArrayList<>(w.packs)) {
                if (p != far) {
                    w.removePack(p);
                }
            }
            mouse.elite = i >= 60 * 300;
            if (i == 60 * 300) {
                far.hasRoamGoal = false;
            }
            app.steps(1);
            // For a spot of its own choice it takes 25 seconds at most
            boolean isLed = far.hasRoamGoal && far.roamTimer > 26;
            led += isLed && !mouse.elite && !mode.inVillage(far.roamX, far.roamY) && away(posts, far.roamX, far.roamY) < 7 ? 1 : 0;
            ledElite += isLed && mouse.elite ? 1 : 0;
        }
        isTrue("led to the village", led > 0);
        same("an elite", 0, ledElite);
    }

    @Check("a wild creature that runs after somebody behind the fence takes a gate")
    void theWildTakesTheGate() {
        mode.village().people.clear();      // somebody nearer would be attacked first
        mode.village().places.clear();
        app.steps(1);
        noPacks();
        int[] post = post();
        boolean inEast = mode.inVillage((post[0] + 3.5) * w.ts, (post[1] + 0.8) * w.ts);
        w.player.setPosition((post[0] + (inEast ? 3 : -2)) * w.ts, (post[1] + 0.8) * w.ts);
        WildPack pack = w.spawnPack(RAT, (post[0] + (inEast ? -2 : 3)) * w.ts, (post[1] + 0.8) * w.ts, 1, 0);
        Unit rat = pack.leader();
        isTrue("a fence between them", !w.isBlocked(rat.x, rat.y, rat) && rat.distanceTo(w.player) > 3 * w.ts);
        rat.speed *= 3;
        for (int i = 0; i < 60 * 30 && !rat.inReach(w.player); i++) {
            w.player.hp = w.player.maxHp;
            rat.hp = rat.maxHp;
            w.damage(rat, 1e-6, w.player);
            app.steps(1);
        }
        isTrue("there it is", rat.inReach(w.player));
    }

    @Check("no crowd of its zone brings down who lives in the village, somebody far stronger does; badly hurt, one is back the next morning, with the same quests")
    void peopleFall() {
        keepAway();
        Village.Villager elder = mode.village().of(Person.ELDER);
        isTrue("forty of them", standsUpTo(elder, 40, 30));
        var quest = mode.quests().stage("friends");
        w.damage(elder.body, elder.body.maxToughness() * 2, beside(elder, AnimalType.bossOfZone(9)));
        w.units.stream().filter(u -> u.type == AnimalType.bossOfZone(9)).toList().forEach(w::takeOut);
        app.steps(1);
        isTrue("badly hurt", !elder.isUp());
        w.player.setPosition(elder.x(), elder.y() + w.ts);
        app.steps(1);
        isTrue("nobody to talk with", mode.village().near(w.player) != elder);
        save.calendar += World.DAY_SECONDS;
        app.steps(1);
        isTrue("up again", elder.isUp() && elder.body.hp == elder.body.maxHp && mode.village().near(w.player) != null);
        same("the same quest", quest, mode.quests().stage("friends"));
    }

    @Check("the player's side attacks the village on his order alone; its guards strike back, and nobody talks with him until they forget it")
    void orderAgainstTheVillage() {
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        Village.Villager one = guard();
        w.player.dmg = one.body.maxToughness() / w.player.points.sharp / 50;
        double[] in = {(mode.info().startCol + 0.5) * w.ts - one.x(), (mode.info().startRow + 0.5) * w.ts - one.y()};
        w.player.setPosition(one.x() + in[0] / Math.hypot(in[0], in[1]) * 1.5 * w.ts, one.y() + in[1] / Math.hypot(in[0], in[1]) * 1.5 * w.ts);
        isTrue("on open ground", !w.isBlocked(w.player.x, w.player.y, w.player));
        app.steps(120);
        near("not without the order", one.body.maxHp, one.body.hp, 1e-6);
        app.press(Keys.VK_K);
        isTrue("on the screen", mode.village().isAttacked() && app.texts().contains("Attack the village [K]"));
        app.steps(240);
        isTrue("on the order", one.body.hp < one.body.maxHp);
        isTrue("struck back", w.player.hp < w.player.maxHp);
        isTrue("no talk", mode.village().near(w.player) == null);
        app.press(Keys.VK_K);
        app.steps(30);
        double hp = w.player.hp;
        app.steps(60 * 25);
        isTrue("at most twenty seconds longer", w.player.hp >= hp - 20 * w.player.felt(AnimalType.strongestOf(0).force) * guards().size());
        standBy(Person.ELDER);
        isTrue("forgotten", mode.village().near(w.player) != null);
        app.press(Keys.VK_K);
        w.player.setPosition(w.player.x + 50 * w.ts, w.player.y);
        app.steps(2);
        isTrue("far away the order is forgotten", !mode.village().isAttacked());
    }

    // ------------------------------------------------------------------ THE DARK PATH

    /** All of them but that many are brought down by that creature. */
    private void bringDown(Unit by, int but) {
        List<Village.Villager> up = mode.village().people.stream().filter(Village.Villager::isUp).toList();
        up.subList(0, up.size() - but).forEach(v -> w.damage(v.body, 1e12, by));
        app.steps(1);
    }

    private void nextMorning() {
        save.calendar += World.DAY_SECONDS;
        app.steps(2);
        isTrue("up again", mode.village().people.stream().allMatch(Village.Villager::isUp));
    }

    @Check("everyone of a village brought down before the morning, the last by the player's side, is a step on the dark path: its zone darkens slowly and for good, once")
    void darkPath() {
        DarkPath path = mode.darkPath();
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        bringDown(w.player, 1);
        isTrue("one still stands", path.zones() == 0);
        nextMorning();
        bringDown(w.player, 1);
        same("the morning began it again", 0, path.zones());
        nextMorning();
        Unit wolf = w.spawnPack(RAT, w.player.x + 3 * w.ts, w.player.y, 1, 2).members.get(0);
        bringDown(w.player, 1);
        bringDown(wolf, 0);
        same("not when the wild does it", 0, path.zones());
        nextMorning();
        bringDown(w.player, 0);
        isTrue("a step", path.zones() == 1 && path.isDark(0) && !path.isDark(1));
        String said = app.texts();
        isTrue("told: " + said, said.contains("Nobody is left standing") && said.contains("1 of " + mode.info().zones));
        isTrue("slowly", path.around() < 0.05);
        double since = save.darkSince[0];
        save.calendar += 120;
        app.steps(60 * 5);
        near("half of it", 0.5, path.around(), 0.05);
        nextMorning();
        app.steps(60 * 5);
        near("all of it", 1, path.around(), 1e-9);
        bringDown(w.player, 0);
        same("once a zone", since, save.darkSince[0]);
        same("still one", 1, path.zones());
        int[] next = mode.entrance(1);
        w.player.setPosition((next[0] + 0.5) * w.ts, (next[1] + 0.5) * w.ts);
        app.steps(60 * 5);
        near("not in the next zone", 0, path.around(), 1e-9);
        mode.saveRun();
        near("kept with the save", since, SaveData.peek(3).darkSince[0], 1);
        same("and only that zone", -1.0, SaveData.peek(3).darkSince[1]);
    }

    // ------------------------------------------------------------------ TALKS

    @Check("T beside one of the village opens a talk, the numbers answer, the game waits; it ends with an answer that leads nowhere, with T, or with Esc")
    void talkKeys() {
        w.player.setPosition(w.player.x, w.player.y + 12 * w.ts);
        app.steps(1);
        app.press(Keys.VK_T);
        same("nobody near", "NONE", app.menu());
        standBy(Person.ELDER);
        app.press(Keys.VK_T);
        same("a talk", "PEOPLE", app.menu());
        isTrue("it says who", app.texts().contains(Person.ELDER.displayName()));
        double time = w.stats.time;
        app.steps(30);
        near("the game waits", time, w.stats.time, 1e-9);
        readOn();
        String first = app.texts();
        app.press(Keys.VK_1 + number(Person.ELDER, false));
        isTrue("something else is said", !first.equals(app.texts()));
        same("still talking", "PEOPLE", app.menu());
        app.press(Keys.VK_T);
        same("T leaves", "NONE", app.menu());
        app.press(Keys.VK_T);
        readOn();
        app.press(Keys.VK_1 + number(Person.ELDER, true));
        same("nothing more is said", "NONE", app.menu());
        app.press(Keys.VK_T);
        app.press(Keys.VK_ESCAPE);
        same("Esc leaves", "NONE", app.menu());
    }

    @Check("a click anywhere goes on with what is said, up to its last page: there only an answer is a click for")
    void clickGoesOn() {
        app.letters = 16;
        standBy(Person.ELDER);
        app.press(Keys.VK_T);
        isTrue("more than one page: " + app.texts(), app.texts().contains("continue (click)") && !app.texts().contains("1. "));
        int[][] anywhere = {{3, 3}, {app.screenWidth - 3, app.screenHeight / 2}, {app.screenWidth / 2, app.screenHeight - 20}};
        for (int i = 0; i < 9 && app.texts().contains("continue ("); i++) {
            String before = app.texts();
            clickAt(anywhere[i % 3]);
            isTrue("the next page", !before.equals(app.texts()));
        }
        isTrue("the answers", app.texts().contains("1. "));
        String last = app.texts();
        clickAt(anywhere[0]);
        same("nothing more to go on to", last, app.texts());
        app.press(Keys.VK_ESCAPE);
        app.keyH.touch = true;
        app.press(Keys.VK_T);
        isTrue("with a finger", app.texts().contains("continue (tap)"));
    }

    private void clickAt(int[] at) {
        app.mouseH.moveTo(at[0], at[1]);
        app.mouseH.injectClick();
        app.steps(1);
        app.texts();
        app.steps(1);
    }

    /** To the last page of what is said, by the first number key. */
    private void readOn() {
        for (int i = 0; i < 9 && app.texts().contains("continue ("); i++) {
            app.press(Keys.VK_1);
            same("still talking", "PEOPLE", app.menu());
        }
        isTrue("the end of it, with the answers", !app.texts().contains("continue (") && app.texts().contains("1. "));
    }

    @Check("what is said comes in pages of whole sentences, none lost, with its important words between two stars")
    void pages() throws IOException {
        Properties file = new Properties();
        try (InputStream in = VillageTest.class.getResourceAsStream("/" + Story.FILE)) {
            file.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        // Letters as wide as the game's
        Gfx g = (Gfx) Proxy.newProxyInstance(Gfx.class.getClassLoader(), new Class<?>[]{Gfx.class}, (it, method, with) -> 16 * ((String) with[with.length - 1]).length());
        List<String> said = file.stringPropertyNames().stream().filter(k -> k.matches("talk\\.\\w+\\.\\w+") && !k.endsWith(".start")).toList();
        isTrue("texts", said.size() > 50);
        for (String key : said) {
            String text = file.getProperty(key);
            same(key + ": pairs of stars", 0L, text.chars().filter(c -> c == '*').count() % 2);
            List<List<Marked.Line>> pages = Marked.pages(g, text, TextStyle.STORY, 588, 5);
            for (List<Marked.Line> page : pages) {
                isTrue(key + ": it fits", page.size() <= 5);
                isTrue(key + ": whole sentences, " + page, page.get(page.size() - 1).text().matches(".*[.!?}]\\*?"));
            }
            same(key + ": nothing lost", text, pages.stream().flatMap(List::stream).map(Marked.Line::text).collect(Collectors.joining(" ")));
        }
        for (String key : file.stringPropertyNames().stream().filter(k -> k.matches("talk\\.\\w+\\.\\w+\\.\\d")).toList()) {
            String answer = file.getProperty(key).replaceAll("^\\[[^]]*] |\\{[^}]*}| ?>.*", "");
            isTrue(key + ": an answer in large letters fits its button: " + answer, answer.length() <= 41);
        }
        Marked.Line second = Marked.wrap(g, "one *two three* four", TextStyle.STORY, g.stringWidth(TextStyle.STORY, "one two")).get(1);
        isTrue("a mark goes on to the next line", second.important() && second.text().startsWith("three*"));
    }

    @Check("each line of the talks can be followed: what it leads to, asks and does is there, and everyone has a name, something to do and to say")
    void lines() {
        same("wrong lines", List.of(), mode.wrongLines());
        for (Person p : Person.values()) {
            isTrue(p + " named", Story.has("person." + p.id() + ".name") && Story.has("person." + p.id() + ".role"));
            Talk talk = mode.talkTo(p);
            isTrue(p + " speaks", Story.has("talk." + p.id() + ".start") && !talk.says().startsWith("talk.") && !talk.answers().isEmpty());
        }
    }

    @Check("the village remembers a shaman it met, also after the game is closed, after a death and in the next cycle")
    void remembers() {
        String first = mode.talkTo(Person.ELDER).says();
        same("nothing said yet", first, mode.talkTo(Person.ELDER).says());
        ask(Person.ELDER, "+met_elder");
        String then = mode.talkTo(Person.ELDER).says();
        isTrue("another welcome", !first.equals(then));
        save.save();
        isTrue("read again", SaveData.peek(3).remembered.contains("met_elder"));
        save.cycleWon = true;
        w.damage(w.player, 1e9, null);
        app.steps(400);
        same("the next cycle", 1, SaveData.peek(3).cycle);
        isTrue("after a death, and in the next cycle", SaveData.peek(3).remembered.contains("met_elder"));
    }

    @Check("what is said depends on the bosses beaten and on what is worn")
    void conditions() {
        ask(Person.ELDER, "+met_elder");
        String before = mode.talkTo(Person.ELDER).says();
        save.bossDefeated[0] = true;
        isTrue("the first boss counts", !before.equals(mode.talkTo(Person.ELDER).says()));
        isTrue("no staff to make stronger", leadTo(Person.SMITH, "raise:staff") == null);
    }

    // ------------------------------------------------------------------ THE SMITH

    @Check("the Smith makes a staff and an armor of the zones the shaman has seen, and a level more of each, at the merchants' and the camp hut's prices; without the gold nothing happens")
    void smith() {
        save.gold = 0;
        Talk talk = leadTo(Person.SMITH, "make:staff");
        isTrue("not enough gold", !talk.answers().get(at(talk, "make:staff")).may());
        isTrue("still talking", talk.answer(at(talk, "make:staff")));
        isTrue("nothing made", !save.equipment.has(Equipment.Kind.STAFF));

        int price = Equipment.buyPrice(0);
        save.gold = price;
        ask(Person.SMITH, "make:staff");
        isTrue("made", save.equipment.has(Equipment.Kind.STAFF) && save.equipment.zone(Equipment.Kind.STAFF) == 0);
        near("paid", 0, save.gold, 1e-9);

        int more = save.equipment.nextLevelPrice(Equipment.Kind.STAFF);
        save.gold = more - 1;
        talk = leadTo(Person.SMITH, "raise:staff");
        isTrue("a coin is missing", !talk.answers().get(at(talk, "raise:staff")).may());
        save.gold = more + 5;
        ask(Person.SMITH, "raise:staff");
        same("a level more", 1, save.equipment.level(Equipment.Kind.STAFF));
        near("at the camp hut's price", 5, save.gold, 1e-9);
        isTrue("worn at once", w.minionForce() > 1);

        save.gold = 1e9;
        isTrue("not of a land it has not seen", leadTo(Person.SMITH, "make:staff") == null);
        save.zoneSeen[1] = true;
        ask(Person.SMITH, "make:armor");
        same("the best it can make", 1, save.equipment.zone(Equipment.Kind.ARMOR));
    }

    // ------------------------------------------------------------------ THE TRAINER'S FIGHTS

    /** The shaman's own army: three rats and the hero of the Rat King, one of them hurt. */
    private List<Unit> ownArmy() {
        w.heroes.kills[KING.ordinal()] = HeroRoster.killsForLevel(KING, 3);
        w.heroes.deploy(KING);
        for (int i = 0; i < 3; i++) {
            w.addStartingMinion(RAT);
        }
        app.steps(1);
        w.army.minions.getFirst().hp *= 0.5;
        List<Unit> own = new ArrayList<>(w.army.minions);
        own.addAll(w.army.heroes);
        same("a hero too", 1, w.army.heroes.size());
        return own;
    }

    private void begin(ShamanClass c) {
        standBy(Person.TRAINER);
        ask(Person.TRAINER, "try:" + c.name().toLowerCase(Locale.ROOT));
        app.steps(1);
        isTrue("it goes on", mode.trial() != null);
    }

    private List<Unit> foes() {
        return w.units.stream().filter(u -> u.team == Unit.TEAM_WILD && u.pack != null && u.pack.angryAtPlayer).toList();
    }

    @Check("a fight of the Trainer's lends an army of the class with its first power, and its foes come; the shaman's own creatures and heroes wait")
    void lent() {
        for (ShamanClass c : ShamanClass.values()) {
            List<Unit> own = c == ShamanClass.WARRIOR ? ownArmy() : new ArrayList<>(w.army.minions);
            begin(c);
            isTrue("none of its own fights", own.stream().noneMatch(w.units::contains));
            isTrue("all of the class's family", w.army.size() >= 4 && w.army.minions.stream().allMatch(u -> c.leads(u.type)));
            isTrue("that class fights", w.bonus.build().shamanClass() == c && w.bonus.build().power() != null);
            isTrue("its own class stays", save.build.shamanClass() == null);
            app.steps(200);
            isTrue("foes come", !foes().isEmpty());
            app.press(Keys.VK_X);
            isTrue("the power works", w.bonus.power.isOn(w.bonus.build().power()));
            w.player.setPosition(w.player.x, w.player.y + 16 * w.ts);
            app.steps(2);
            isTrue("over", mode.trial() == null);
        }
    }

    @Check("beaten foes of the Trainer's end the fight and are worth nothing: no level, gold, essence, kill or creature; the shaman has its own army again, as it was")
    void wins() {
        List<Unit> own = ownArmy();
        double[] health = own.stream().mapToDouble(u -> u.hp).toArray();
        double shaman = w.player.hp = 0.7 * w.player.maxHp;
        begin(ShamanClass.WARRIOR);
        double[] worth = {w.level, w.xp, save.gold, w.essenceEarned, w.stats.kills, w.stats.captures, w.heroes.kills[AnimalType.byId("mole").ordinal()]};
        app.steps(200);
        Unit passing = new Unit(RAT, Unit.TEAM_WILD, w.ts);
        passing.setPosition(w.player.x, w.player.y);
        w.addUnit(passing);
        w.damage(passing, 1e9, w.player);
        for (Unit u : foes()) {
            w.damage(u, 1e9, w.army.minions.getFirst());
        }
        app.steps(3);
        isTrue("over", mode.trial() == null && save.remembered.contains("won_warrior"));
        double[] now = {w.level, w.xp, save.gold, w.essenceEarned, w.stats.kills, w.stats.captures, w.heroes.kills[AnimalType.byId("mole").ordinal()]};
        isTrue("nothing earned: " + Arrays.toString(now), Arrays.equals(worth, now));
        List<Unit> back = new ArrayList<>(w.army.minions);
        back.addAll(w.army.heroes);
        same("its own army", own, back);
        isTrue("they walk again", own.stream().allMatch(u -> !u.dead && w.units.contains(u)));
        isTrue("nobody else", w.units.stream().filter(u -> u.team == Unit.TEAM_PLAYER).count() == own.size() + 1);
        for (int i = 0; i < health.length; i++) {
            near("as it was", health[i], own.get(i).hp, 0.05 * own.get(i).maxHp);
        }
        near("the shaman too", shaman, w.player.hp, 0.02 * w.player.maxHp);
        isTrue("its own gear and class", w.equipment == save.equipment && w.bonus.build() == save.build);
        isTrue("room for its army again", w.army.cap > 5 || w.army.cap == 3 + w.level);
    }

    @Check("a hero on its way back waits too: it does not come in the middle of a fight of the Trainer's")
    void heroWaits() {
        ownArmy();
        w.damage(w.army.heroes.getFirst(), 1e9, null);
        app.steps(1);
        double left = w.heroes.respawnLeft(KING);
        isTrue("it comes back in a while", left > 5);
        begin(ShamanClass.HUNTER);
        app.steps(100);
        near("it waits", left, w.heroes.respawnLeft(KING), 0.1);
    }

    @Check("nobody falls in a fight of the Trainer's: a blow that would bring the shaman down ends it, and so does walking away")
    void spared() {
        List<Unit> own = ownArmy();
        begin(ShamanClass.HUNTER);
        app.steps(200);
        w.damage(w.player, 1e9, foes().getFirst());
        app.steps(2);
        isTrue("alive, the fight over", !w.player.dead && mode.trial() == null);
        isTrue("tried, not won", save.remembered.contains("tried_hunter") && !save.remembered.contains("won_hunter"));
        isTrue("its army is back", w.units.containsAll(own) && foes().isEmpty());
        begin(ShamanClass.WARRIOR);
        w.player.setPosition(w.player.x, w.player.y + 16 * w.ts);
        app.steps(2);
        isTrue("left", mode.trial() == null && !save.remembered.contains("won_warrior"));
    }

    @Check("whoever else strikes during a fight of the Trainer's ends it: the shaman has its own army again, and may fall")
    void disturbed() {
        List<Unit> own = ownArmy();
        begin(ShamanClass.WARRIOR);
        Unit stranger = new Unit(RAT, Unit.TEAM_WILD, w.ts);
        stranger.setPosition(w.player.x, w.player.y);
        w.addUnit(stranger);
        w.damage(w.army.minions.getFirst(), 1, stranger);
        app.steps(2);
        isTrue("over", mode.trial() == null && w.units.containsAll(own));
        w.removeUnit(stranger);
        begin(ShamanClass.WARRIOR);
        w.damage(w.player, 1e9, stranger);
        app.steps(1);
        isTrue("no mercy from others", w.player.dead);
    }

    @Check("a save during a fight of the Trainer's keeps the shaman's own army and health, and nothing changes at the camp hut meanwhile")
    void saved() {
        ownArmy();
        w.player.hp = 0.6 * w.player.maxHp;
        begin(ShamanClass.HUNTER);
        mode.saveRun();
        SaveData read = SaveData.peek(3);
        same("three rats", List.of("rat", "rat", "rat"), read.run.minions.stream().map(m -> m.type().id).toList());
        near("its health", 0.6, read.run.hpRatio, 0.02);
        isTrue("the hero is kept", read.heroDeployed[KING.ordinal()]);
        isTrue("no class from it", read.build.shamanClass() == null);
        w.player.setPosition((mode.info().startCol + 0.5) * w.ts, (mode.info().startRow + 0.8) * w.ts);
        isTrue("not now", mode.nearestHutTiles() < 3 && !mode.atCampHut() && !mode.canChangeHeroes());
    }


    @Check("the guards bring down a creature that a shaman struck once, then left: it does not stay for ever before the village")
    void struckAndLeft() {
        keepAway();
        Village.Villager one = guard();
        Unit struck = beside(one, RAT);
        struck.baseMaxHp = struck.maxHp = struck.hp = struck.felt(AnimalType.strongestOf(0).force) * 2.5;
        w.damage(struck, 10, w.player);
        app.steps(60 * 40);
        isTrue("brought down", struck.dead);
    }
}
