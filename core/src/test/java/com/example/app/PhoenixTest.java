package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Phoenix;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The Ashborn Phoenix, met again and again. */
final class PhoenixTest {

    private static final int SECOND = 60;

    private final HeadlessApp app = HeadlessApp.adventure(SaveData.create(6));
    private final World w = app.world();
    private final Phoenix phoenix = ((AdventureMode) w.mode).phoenix();

    @Check("the phoenix is reborn where it fell, 3 seconds after its death, as strong as before")
    void rebornInPlace() {
        Unit bird = met();
        double health = bird.maxHp, x = bird.x + 3 * w.ts, y = bird.y + 2 * w.ts;
        bird.setPosition(x, y);
        app.steps(1);
        kill(bird);
        app.steps(2 * SECOND);
        same("two seconds later", Phoenix.State.DEAD, phoenix.state());
        app.steps(SECOND + 5);
        same("three seconds later", Phoenix.State.PERCHED, phoenix.state());
        Unit again = phoenix.unit();
        isTrue("a new one, to fight", again != null && again != bird);
        near("tiles from where it fell", 0, Math.hypot(again.x - x, again.y - y) / w.ts, 1);
        near("its health", health, again.maxHp, health * 1e-9);
        near("whole", again.maxHp, again.hp, health * 1e-9);
    }

    @Check("each death of the phoenix counts for its hero and pays, however quick the next one")
    void farmed() {
        double paid = 0;
        for (int n = 1; n <= 4; n++) {
            Unit bird = met();
            double before = SaveData.get().gold;
            kill(bird);
            near("kills", n, w.heroes.kills[phoenix.type.ordinal()], 1e-9);
            double gold = SaveData.get().gold - before;
            isTrue("gold", gold > 0 && (paid == 0 || Math.abs(gold - paid) <= 1));
            paid = gold;
            app.steps(3 * SECOND + 5);
        }
    }

    @Check("left alone, the reborn phoenix flies on to another islet")
    void fliesOn() {
        kill(met());
        app.steps(3 * SECOND + 5);
        w.player.setPosition(phoenix.x() + 70 * w.ts, phoenix.y());
        int islet = phoenix.islet();
        for (int s = 0; s < Phoenix.PERCH_MAX + 5 && phoenix.state() == Phoenix.State.PERCHED; s++) {
            phoenix.update(1);
        }
        same("on its way", Phoenix.State.FLYING, phoenix.state());
        isTrue("to another one", phoenix.islet() != islet);
    }

    @Check("a run saved while the phoenix was dead finds it on its islet after 3 seconds at most, even an older save")
    void savedDead() {
        phoenix.start(290, 0);
        same("still dead", Phoenix.State.DEAD, phoenix.state());
        phoenix.update(3.1);
        same("back", Phoenix.State.PERCHED, phoenix.state());
        same("its islet", 0, phoenix.islet());
        double x = phoenix.x(), y = phoenix.y();
        phoenix.perchNow(0, 60);
        near("on the ground of that islet", 0, Math.hypot(phoenix.x() - x, phoenix.y() - y), 1);
    }

    @Check("the wild phoenix is a third as strong as the Ember Dragon and pays twice as much; tamed, it is about as strong as the dragon")
    void aThirdOfTheDragon() {
        AnimalType bird = phoenix.type, dragon = AnimalType.byId("ember_dragon");
        near("its health", 1 / 3.0, bird.toughness / dragon.toughness, 0.03);
        near("its hits", 1 / 3.0, bird.force / dragon.force, 0.03);
        near("its gold", 2, bird.gold / dragon.gold, 1e-9);
        near("its essence", 2, bird.essence / dragon.essence, 1e-9);
        near("its health once tamed", 1, bird.tamedToughness / dragon.tamedToughness, 0.1);
        near("its hits once tamed", 1, bird.tamedForce / dragon.tamedForce, 0.1);
    }

    /** The phoenix as a creature of the world, the shaman beside it, nobody else in the fight. */
    private Unit met() {
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e60;
        for (int i = 0; i < 5 && phoenix.unit() == null; i++) {
            w.player.setPosition(phoenix.x() + 30 * w.ts, phoenix.y());
            app.steps(1);
        }
        return phoenix.unit();
    }

    /** Struck down twice: it rises once from its ashes in each fight. */
    private void kill(Unit bird) {
        w.damage(bird, 2 * bird.toughness(), w.player);
        w.damage(bird, 2 * bird.toughness(), w.player);
        isTrue("dead", bird.dead);
        app.steps(1);
    }
}
