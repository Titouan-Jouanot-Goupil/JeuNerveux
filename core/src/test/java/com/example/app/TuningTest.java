package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.SaveData;
import com.example.app.game.Tuning;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.util.Arrays;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The species tuned by hand, in play. */
final class TuningTest {

    private final AnimalType t = AnimalType.MOUSE;
    private final HeadlessApp app;
    private final World w;

    TuningTest() {
        SaveData save = SaveData.create(4);
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
    }

    private static String everySpecies() {
        StringBuilder all = new StringBuilder();
        for (AnimalType t : AnimalType.values()) {
            all.append(Arrays.toString(new double[]{t.toughness, t.force, t.tamedToughness, t.tamedForce, t.heroToughness, t.heroForce, t.atk, t.speed, t.reach, t.size, t.packMin, t.packMax}));
        }
        return all.toString();
    }

    @Check("a species tuned by hand changes at once in the world, its wild ones apart from the army's, and a reset gives it back exactly")
    void atOnce() {
        String before = everySpecies();
        Unit wild = w.spawnPack(t, w.player.x + 20 * w.ts, w.player.y, 1, 10).members.get(0), tamed = w.addStartingMinion(t);
        app.steps(1);
        wild.hp = wild.maxHp / 4;
        double wildHealth = wild.maxHp, wildBlow = wild.dmg, armyHealth = tamed.maxHp;
        try {
            Tuning.change(w, t, Tuning.WILD_HP, 2);
            near("a wild one's health", 2 * wildHealth, wild.maxHp, 1e-6);
            near("as wounded as before", 0.25, wild.hp / wild.maxHp, 1e-9);
            near("its blows", wildBlow, wild.dmg, 1e-9);
            near("one of the army", armyHealth, tamed.maxHp, 1e-6);
            Tuning.change(w, t, Tuning.ARMY_HP, 0.5);
            near("then half", armyHealth / 2, tamed.maxHp, 1e-6);
            Tuning.setPack(t, 7, 9);
            same("the smallest pack", 7, t.packMin);
            same("the largest", 9, t.packMax);
            isTrue("tuned", Tuning.tuned(t));
        } finally {
            Tuning.reset(w, t);
        }
        same("every species as before", before, everySpecies());
        near("the wild one too", wildHealth, wild.maxHp, wildHealth * 1e-9);
        near("and the army's", armyHealth, tamed.maxHp, armyHealth * 1e-9);
        isTrue("nothing left", !Tuning.tuned(t));
    }
}
