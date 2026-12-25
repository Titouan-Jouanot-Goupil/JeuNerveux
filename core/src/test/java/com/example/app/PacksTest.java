package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.WildPack;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** What wild packs do: whom they fight, forget and hunt. */
final class PacksTest {

    private final HeadlessApp app;
    private final World w;
    private final AdventureMode mode;
    /** The packs of the test: the others are taken out as they come. */
    private final Set<Unit> mine = new HashSet<>();
    private final double x, y;

    PacksTest() {
        SaveData save = SaveData.create(5);
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
        mode = (AdventureMode) w.mode;
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e30;
        w.player.baseDmg = w.player.dmg = 1e30;       // no pack leaves him alone as too weak for it
        int[] open = mode.info().boss[0];       // a boss stands on open ground
        x = (open[0] + 0.5) * w.ts;
        y = (open[1] + 0.5) * w.ts;
    }

    private WildPack pack(AnimalType t, double tilesAway, int count) {
        WildPack p = w.spawnPack(t, x + tilesAway * w.ts, y, count, 10);
        mine.addAll(p.members);
        return p;
    }

    private void seconds(double n) {
        for (int i = 0; i < n * 60; i++) {
            for (Unit u : List.copyOf(w.units)) {
                if (u.team == Unit.TEAM_WILD && !mine.contains(u)) {
                    w.takeOut(u);
                }
            }
            w.player.atkTimer = 1;       // he strikes nobody by himself
            app.steps(1);
        }
    }

    @Check("a pack forgets the shaman once he is more than two tiles out of its reach, and leaves him alone until he is that close again or hits it")
    void forgets() {
        w.player.setPosition(x, y);
        WildPack wolves = pack(AnimalType.WOLF, 3, 3);
        seconds(1);
        isTrue("it goes for him", wolves.angryAtPlayer);
        w.player.setPosition(x - 8 * w.ts, y);
        seconds(1.5);
        isTrue("forgotten", !wolves.angryAtPlayer && wolves.members.stream().allMatch(u -> u.target == null));
        Unit wolf = wolves.members.get(0);
        for (int i = 0; i < 60; i++) {
            w.player.setPosition(wolf.x - 4.5 * w.ts, wolf.y);
            seconds(1 / 60.0);
            isTrue("left alone within its usual sight", !wolves.angryAtPlayer);
        }
        w.damage(wolf, 1, w.player);
        isTrue("not once he hits it", wolves.angryAtPlayer);
    }

    @Check("twelve minutes after its last meal a pack hunts a weaker one; one kill feeds it, and it leaves the next one alone")
    void hungryPack() {
        w.player.setPosition(x - 40 * w.ts, y);
        WildPack wolves = pack(AnimalType.WOLF, 0, 4), prey = pack(AnimalType.byId("rabbit"), 9, 3);
        w.time += World.HUNGER_SECONDS;
        isTrue("hungry", w.isHungry(wolves));
        for (int s = 0; s < 60 && w.isHungry(wolves); s++) {
            seconds(1);
        }
        isTrue("it has eaten", !w.isHungry(wolves));
        isTrue("one of them", prey.members.size() < 3);
        w.time += World.HUNGER_SECONDS - 5;
        isTrue("not hungry before twelve minutes", !w.isHungry(wolves));
        w.time += 6;
        isTrue("then again", w.isHungry(wolves));
    }

    @Check("a hungry mini boss leaves its spot to hunt, and goes back to it after three kills")
    void hungryGuard() {
        w.player.setPosition(x - 40 * w.ts, y);
        WildPack guard = pack(AnimalType.miniBossesOf(0).get(0), 0, 1);
        guard.roams = false;
        List<Unit> prey = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            prey.addAll(pack(AnimalType.byId("rabbit"), 11, 1).members);
        }
        w.time += World.HUNGER_SECONDS;
        int before = w.rivalKills, eaten = 0, hungryAt = 0;
        boolean left = false;
        for (int s = 0; s < 300 && (w.isHungry(guard) || guard.away); s++) {
            boolean hungry = w.isHungry(guard);
            seconds(1);
            hungryAt = hungry ? eaten : hungryAt;
            isTrue("no more once it is fed", hungry || w.rivalKills - before == eaten);
            eaten = w.rivalKills - before;
            prey.stream().filter(u -> u.distanceTo(guard.homeX, guard.homeY) > 14 * w.ts).forEach(u -> u.setPosition(x + 11 * w.ts, y));       // none strays
            left |= guard.away;
        }
        isTrue("it left its spot", left);
        isTrue("three kills feed it, no fewer: one blow may kill two", hungryAt < World.GUARD_MEALS && eaten >= World.GUARD_MEALS);
        isTrue("fed and home again", !w.isHungry(guard) && !guard.away);
        Unit it = guard.members.get(0);
        isTrue("on its spot", it.distanceTo(guard.homeX, guard.homeY) < 3 * w.ts);
    }

    @Check("a charge goes on until it hits, however long its target runs")
    void chargeWithoutLimit() {
        AnimalType charger = Arrays.stream(AnimalType.values()).filter(t -> !t.boss && "charger".equals(t.behavior)).findFirst().orElseThrow();
        w.player.setPosition(x, y);
        Unit u = pack(charger, 5, 1).members.get(0);
        u.baseDmg = u.dmg = 1e27;
        for (int i = 0; i < 600 && !u.charging; i++) {
            w.player.setPosition(u.x - 4 * w.ts, u.y);
            seconds(1 / 60.0);
        }
        isTrue("it charges", u.charging);
        for (int i = 0; i < 60 * 60; i++) {
            u.setPosition(x + 5 * w.ts, y);
            w.player.setPosition(x, y);
            seconds(1 / 60.0);
            isTrue("still after " + i / 60 + " s", u.charging);
        }
        double before = w.player.hp;
        u.setPosition(w.player.x + w.ts, w.player.y);
        seconds(0.2);
        isTrue("over once it hit", !u.charging && w.player.hp < before);
    }
}
