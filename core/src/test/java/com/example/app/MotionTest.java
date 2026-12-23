package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Motion;
import com.example.app.core.Motion.State;

import java.util.Map;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** Which picture a creature shows: its animations, and the two pictures of the creatures nobody painted. */
final class MotionTest {

    private static final double LONG_AGO = 99;

    @Check("a creature nobody painted keeps its two pictures: one at rest, both at 7 a second walking")
    void drawn() {
        for (int i = 0; i < 400; i++) {
            double t = i * 0.013;
            same("walking at " + t, (int) (t * 7) % 2, Motion.DRAWN.now(0, 0, true, t, t));
            same("at rest", 0, Motion.DRAWN.now(0, 0, false, t, t));
        }
        same("pictures", 2, Motion.DRAWN.pictures);
    }

    @Check("an attack shows before a hit, a hit before the steps, and each plays once")
    void order() {
        Motion m = new Motion(Map.of("idle", "0 2 4", "walk", "2 3 10", "attack", "5 2 10", "hit", "7 1 5", "lunge", "false"));
        same("attack begins", 5, m.now(0, 0, true, 0, 0));
        same("attack ends", 6, m.now(0.19, 0, true, 0, 0));
        same("then the hit", 7, m.now(0.21, 0.1, true, 0, 0));
        same("then the steps", 3, m.now(LONG_AGO, LONG_AGO, true, 0.11, 0));
        same("then the rest", 1, m.now(LONG_AGO, LONG_AGO, false, 0.11, 0.3));
        same("the last picture stays", 6, m.once(State.ATTACK, 5));
        same("pictures", 8, m.pictures);
        isTrue("an effect is on unless the painting says no", m.hop && m.flash && !m.lunge);
    }

    @Check("an animation without pictures shows the rest")
    void missing() {
        Motion m = new Motion(Map.of("idle", "0 2 1"));
        same("walking", 1, m.now(LONG_AGO, LONG_AGO, true, 0, 1.5));
        isTrue("no death", !m.has(State.DEATH) && m.seconds(State.DEATH) == 0);
    }
}
