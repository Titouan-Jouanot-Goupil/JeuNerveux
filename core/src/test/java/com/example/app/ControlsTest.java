package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Action;
import com.example.app.core.Keys;
import com.example.app.core.Ui;
import com.example.app.handler.Keybinds;
import com.example.app.game.SaveData;
import com.example.app.screen.ControlsPanel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The player chooses his keys. */
final class ControlsTest {

    private final HeadlessApp app = HeadlessApp.adventure(SaveData.create(2));
    private final ControlsPanel panel = new ControlsPanel();

    /** The panel drawn once, with that key pressed (0: none) or a click there (null: none). */
    private Drawn draw(int key, int[] click) {
        app.keyH.beginFrame(true);
        app.mouseH.moveTo(0, 0);                    // a key under the mouse has another colour
        app.mouseH.beginFrame(true);
        if (click != null) {
            app.mouseH.moveTo(click[0], click[1]);
            app.mouseH.injectClick();
            app.mouseH.beginFrame(true);
        }
        if (key != 0) {
            app.keyH.inject(key, true);
            app.keyH.beginFrame(true);
        }
        Drawn drawn = new Drawn();
        panel.draw(app, drawn.gfx);
        if (key != 0) {
            app.keyH.inject(key, false);
        }
        return drawn;
    }

    /** A click on the first key of that action, then the new key. */
    private void choose(Action a, int key) {
        String line = draw(0, null).calls.stream().filter(c -> c.startsWith("drawString " + a.label + " ")).findFirst().orElseThrow();
        String[] said = line.split(" ");
        draw(0, new int[]{Integer.parseInt(said[said.length - 2]) + 250 + 60, Integer.parseInt(said[said.length - 1]) - 4});
        draw(key, null);
    }

    /** The keys on red ground: the first words written after it. */
    private List<String> red() {
        List<String> red = new ArrayList<>();
        boolean onRed = false;
        for (String call : draw(0, null).calls) {
            if (call.startsWith("drawString ") && onRed) {
                red.add(call.split(" ")[1]);
            }
            onRed = call.equals("setColor " + Ui.KEY_SHARED) || onRed && !call.startsWith("drawString ");
        }
        return red;
    }

    @Check("a key given to a second control stays with the first one: both show it in red, and it does both, until one of them gets another")
    void sharedKeys() {
        panel.open();
        try {
            same("nothing in red at first", List.of(), red());
            choose(Action.TALK, Keys.VK_H);
            same("the heroes keep it", "H", Keybinds.describe(Action.HEROES));
            same("the talk has it", "H", Keybinds.describe(Action.TALK));
            same("who else has it", List.of(Action.HEROES), Keybinds.sharing(Action.TALK, Keys.VK_H));
            same("both in red", List.of("H", "H"), red());
            choose(Action.HEROES, Keys.VK_O);
            same("no longer", List.of(), red());
            Keybinds.bind(Action.TALK, 1, Keys.VK_H);
            same("a control has a key once", "H", Keybinds.describe(Action.TALK));
        } finally {
            Keybinds.reset();
            Keybinds.save();
        }
        isTrue("no two controls begin with the same key", Arrays.stream(Action.values())
                .allMatch(a -> Keybinds.sharing(a, Keybinds.firstKey(a)).isEmpty()));
    }

    @Check("one press of F11 switches the full screen once, even when the window loses the key for a moment; the next press switches back")
    void fullScreen() {
        app.keyH.press(Keys.VK_F11);
        app.steps(3);
        same("switched", 1, app.switches);
        app.keyH.release(Keys.VK_F11);         // the window let go of it, the finger did not
        app.steps(20);
        app.keyH.press(Keys.VK_F11);
        app.steps(120);
        same("still full", 1, app.switches);
        app.keyH.release(Keys.VK_F11);
        app.steps(3);
        app.keyH.press(Keys.VK_F11);
        app.steps(3);
        same("back", 2, app.switches);
    }
}
