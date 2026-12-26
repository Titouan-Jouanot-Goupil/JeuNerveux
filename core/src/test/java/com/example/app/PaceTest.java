package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.core.Pace;
import com.example.app.handler.Keyboard;
import com.example.app.handler.Mouse;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The steps of the rules between two pictures, on a computer too slow for sixty pictures a second. */
final class PaceTest {

    private static final double STEP = 1.0 / 60;

    @Check("a slow computer plays at the clock's speed, down to 15 pictures a second")
    void keepsTheClock() {
        for (int pictures : new int[]{15, 20, 25, 33, 45, 55, 60}) {
            Pace pace = new Pace();
            int steps = 0;
            for (int i = 0; i < 60 * pictures; i++) {
                steps += pace.steps(1.0 / pictures, 1);
            }
            isTrue(pictures + " pictures a second: " + steps + " steps in a minute", Math.abs(steps - 3600) <= 60);
        }
    }

    @Check("a computer on time takes one step a picture, whatever its small delays; two at thirty pictures a second")
    void onTime() {
        Pace sixty = new Pace(), thirty = new Pace();
        for (int i = 0; i < 6000; i++) {
            double shake = (i % 2 == 0 ? 0.004 : -0.004) + 0.0001;      // and a cap a hair too slow
            same("at sixty, picture " + i, 1, sixty.steps(STEP + shake, 1));
            same("at thirty, picture " + i, 2, thirty.steps(2 * STEP + shake, 2));
        }
    }

    @Check("a phone's screen may ask for more pictures than the game makes: it gets those it makes, at the clock's speed")
    void fasterScreen() {
        for (int asked : new int[]{60, 90, 120, 144}) {
            for (int made : new int[]{60, 30}) {
                Pace pace = new Pace();
                int pictures = 0, steps = 0;
                long last = -1_000_000_000_000L;
                for (int i = 0; i < 60 * asked; i++) {
                    long now = -1_000_000_000_000L + (long) (i * 1e9 / asked) + (i % 3) * 1_000_000L;     // the screen's calls shake
                    if (!pace.tooSoon(now, asked, made)) {
                        steps += pace.steps((now - last) / 1e9, 60 / made);
                        last = now;
                        pictures++;
                    }
                }
                String what = asked + " asked, " + made + " made: " + pictures + " pictures, " + steps + " steps in a minute";
                isTrue(what, Math.abs(pictures - 60 * made) <= 60 && Math.abs(steps - 3600) <= 60);
            }
        }
    }

    @Check("after a long stop the game goes on from there: it never leaps to catch up")
    void noLeap() {
        Pace pace = new Pace();
        pace.steps(STEP, 1);
        same("the picture after the stop", Pace.MOST, pace.steps(30, 1));
        int more = 0;
        for (int i = 0; i < 600; i++) {
            more += pace.steps(STEP, 1) - 1;
        }
        isTrue(more + " more steps later", more <= 1);
    }

    @Check("of a picture's several steps, only the last one is given the key that went down, the letter and the click")
    void onePress() {
        Keyboard keys = new Keyboard();
        Mouse mouse = new Mouse();
        keys.press(Keys.VK_M);
        keys.typed('m');
        mouse.press(true);
        mouse.release(true);
        mouse.turnWheel(2);
        for (int step = 1; step <= 3; step++) {
            boolean drawn = step == 3;
            keys.beginFrame(drawn);
            mouse.beginFrame(drawn);
            isTrue("held in every step", keys.isDown(Keys.VK_M));
            same("down, step " + step, drawn, keys.isPressed(Keys.VK_M));
            same("first key, step " + step, drawn ? Keys.VK_M : -1, keys.firstPressed());
            same("typed, step " + step, drawn ? (int) 'm' : -1, keys.getLastKeyCode());
            same("clicked, step " + step, drawn, mouse.clicked());
            same("wheel, step " + step, drawn ? 2 : 0, mouse.wheel);
        }
        keys.beginFrame(true);
        mouse.beginFrame(true);
        isTrue("once", !keys.isPressed(Keys.VK_M) && keys.getLastKeyCode() == -1 && !mouse.clicked() && mouse.wheel == 0);
    }
}
