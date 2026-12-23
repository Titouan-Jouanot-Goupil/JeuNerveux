package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Motion;
import com.example.app.core.Motion.State;
import com.example.app.core.Steps;

import java.util.Map;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** Which picture a creature shows: its rest, its steps, its attack. */
final class MotionTest {

    private static final double LONG_AGO = 99, TICK = 1 / 60.0;
    /** Walks at one of its sizes a second (0.5 in a round of 8 pictures at 16), runs at four. */
    private static final Map<String, String> TWO_WAYS = Map.of("idle", "0 4 1", "walk", "4 8 16", "stride", "0.5", "run", "12 8 16", "stride.run", "2");

    @Check("steps follow the ground a creature covers, not the clock: slowed down, its feet slow down as much")
    void stride() {
        Motion m = new Motion(Map.of("walk", "4 8 20", "stride", "0.5"));
        Steps steps = new Steps(0);
        for (int i = 0; i < 400; i++) {
            double way = i * 0.01317 + 0.0007;
            steps.cover(i == 0 ? 0.0007 : 0.01317, i % 7 == 0 ? 10 : TICK);
            same("after " + way + " of its size", 4 + (int) (way / 0.5 * 8) % 8, m.now(LONG_AGO, LONG_AGO, true, steps, i * 7.1, i));
        }
        Motion byTime = new Motion(Map.of("walk", "0 2 7"));
        same("without a stride, the clock", 1, byTime.now(LONG_AGO, LONG_AGO, true, new Steps(0.3), 0.2, 0));
    }

    @Check("a creature walks when it goes slowly and runs when it goes fast, and does not waver between the two")
    void walkAndRun() {
        Motion m = new Motion(TWO_WAYS);
        Steps steps = new Steps(0);
        isTrue("slowly, it walks", !runs(m, steps, 1.2));
        isTrue("fast, it runs", runs(m, steps, 3.5));
        isTrue("just under the middle it runs on", runs(m, steps, 1.9));
        isTrue("slowly again, it walks", !runs(m, steps, 1.2));
        isTrue("just over the middle it walks on", !runs(m, steps, 2.1));
    }

    /** Whether it shows its run after a second at this pace. */
    private static boolean runs(Motion m, Steps steps, double sizesASecond) {
        int shown = 0;
        for (int i = 0; i < 60; i++) {
            steps.cover(sizesASecond * TICK, TICK);
            shown = m.now(LONG_AGO, LONG_AGO, true, steps, 0, 0);
        }
        return shown >= 12;
    }

    @Check("an attack shows before a hit, a hit before the steps, and each plays once")
    void order() {
        Motion m = new Motion(Map.of("idle", "0 2 4", "walk", "2 3 10", "attack", "5 2 10", "hit", "7 1 5", "lunge", "false"));
        Steps steps = new Steps(0);
        same("attack begins", 5, m.now(0, 0, true, steps, 0, 0));
        same("attack ends", 6, m.now(0.19, 0, true, steps, 0, 0));
        same("then the hit", 7, m.now(0.21, 0.1, true, steps, 0, 0));
        same("then the steps", 3, m.now(LONG_AGO, LONG_AGO, true, steps, 0.11, 0));
        same("then the rest", 1, m.now(LONG_AGO, LONG_AGO, false, steps, 0.11, 0.3));
        same("the last picture stays", 6, m.once(State.ATTACK, 5));
        same("pictures", 8, m.pictures);
        isTrue("an effect is on unless the painting says no", m.hop && m.flash && !m.lunge);
    }

    @Check("who strikes on the way keeps stepping: its feet do not slide while the blow lasts")
    void charge() {
        Motion m = new Motion(Map.of("idle", "0 4 1", "walk", "4 8 16", "stride", "0.8", "attack", "12 4 16", "charge", "16"));
        same("a round of steps for each picture of the blow", 48, m.pictures);
        Steps steps = new Steps(0);
        same("standing, the blow alone", 13, m.now(0.07, LONG_AGO, false, steps, 0, 0));
        steps.cover(0.35, TICK);
        same("on the way, the same moment of the blow, its steps going on", 16 + 8 + 3, m.now(0.07, LONG_AGO, true, steps, 0, 0));
    }

    @Check("an animation without pictures shows the rest")
    void missing() {
        Motion m = new Motion(Map.of("idle", "0 2 1"));
        same("walking", 1, m.now(LONG_AGO, LONG_AGO, true, new Steps(0), 0, 1.5));
        isTrue("no death", !m.has(State.DEATH) && m.seconds(State.DEATH) == 0);
    }
}
