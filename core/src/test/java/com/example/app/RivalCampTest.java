package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.ArmyCamp;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** What a rival's army does while its shaman is in the village: what the player's does. */
final class RivalCampTest {

    private static final AnimalType RAT = AnimalType.byId("rat"), MOLE = AnimalType.byId("mole");

    private final World w;
    private final HeadlessApp app;
    private final AdventureMode mode;
    private final ArmyCamp camp;
    private final BotShaman b;

    RivalCampTest() {
        SaveData save = SaveData.create(4);
        save.bots.setProperty("bots.personalities", "KIND");
        save.bots.setProperty("bots.count", "1");
        save.bots.setProperty("bots.maxStartZone", "1");
        app = HeadlessApp.adventure(save);
        w = app.world();
        mode = (AdventureMode) w.mode;
        camp = mode.village().camp;
        b = w.bots.getFirst();
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        while (b.unit != null) {        // it leaves the player alone, and changes its army
            stands(w.player, 170, 0);
            app.steps(1);
        }
        b.stored.clear();
        b.stored.addAll(Collections.nCopies(7, RAT));
        b.stored.add(MOLE);
        stands(w.player, 2, 3);
    }

    private double at(double tiles) {
        return (mode.info().startCol + tiles + 0.5) * w.ts;
    }

    private double row(double tiles) {
        return (mode.info().startRow + tiles + 0.8) * w.ts;
    }

    private void stands(Unit u, double dx, double dy) {
        u.setPosition(at(dx), row(dy));
    }

    /** The rival stands there (tiles from the camp hut) for so many seconds, whatever it wants to do. */
    private void stays(double dx, double dy, double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            new ArrayList<>(w.packs).forEach(w::removePack);
            stands(b.unit, dx, dy);
            app.steps(1);
        }
    }

    private boolean isInVillage(Unit u) {
        return mode.inVillage(u.x, u.y) && !camp.isIn(u.x, u.y, 0);
    }

    @Check("a rival's army rests at the camp outside while its shaman is in the village, all but its strongest creature, is healed there, and follows it again outside")
    void waits() {
        b.comesTo(at(15), row(0));
        for (int i = 0; i < 600 && b.unit == null; i++) {
            app.steps(1);
        }
        List<Unit> army = b.army.minions;
        same("its army", 8, army.size());
        stays(15, 0, 3);
        same("outside with it", 0L, army.stream().filter(this::isInVillage).count());
        stays(4, 0, 14);
        Unit mole = army.stream().filter(u -> u.type == MOLE).findFirst().orElseThrow();
        isTrue("its strongest one is with it", isInVillage(mole) && mole.distanceTo(b.unit) < 3 * w.ts);
        same("the others at the camp", 7L, army.stream().filter(u -> camp.isIn(u.x, u.y, 0)).count());
        for (int seconds : new int[]{2, 4}) {       // its Rally, spent at once, would heal them all the second time too
            army.forEach(u -> u.hp = u.maxHp * 0.4);
            stays(4, 0, seconds);
        }
        isTrue("healed there", army.stream().filter(u -> u != mole).allMatch(u -> u.hpRatio() > 0.7));
        isTrue("not the one in the village", mole.hpRatio() < 0.45);
        stays(15, 0, 12);
        same("outside again", 0L, army.stream().filter(this::isInVillage).count());
        isTrue("all beside it", army.stream().allMatch(u -> u.distanceTo(b.unit) < 4 * w.ts));
    }
}
