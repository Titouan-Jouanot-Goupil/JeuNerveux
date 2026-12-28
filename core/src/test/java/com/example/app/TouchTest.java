package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Action;
import com.example.app.core.Keys;
import com.example.app.debug.CrashFile;
import com.example.app.game.AdventureMode;
import com.example.app.game.Minimap;
import com.example.app.game.Person;
import com.example.app.game.SaveData;
import com.example.app.game.Village;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.handler.Lens;
import com.example.app.handler.TouchPad;
import com.example.app.handler.TouchPointer;
import com.example.app.screen.TouchControls;

import java.util.ArrayList;
import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The game played with the fingers: the stick, the buttons beside the picture, the taps on it. */
final class TouchTest {

    /** The first and the last pixel of a phone twice as wide as high, in those of the picture. */
    private static final int LEFT = -240, RIGHT = 1008;

    private final HeadlessApp app;
    private final World w;
    private final Lens lens;
    private final TouchControls touch;

    TouchTest() {
        SaveData save = SaveData.create(5);
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
        app.keyH.touch = true;
        lens = new Lens(app.screenWidth, app.screenHeight);
        touch = new TouchControls(app, lens);
        touch.room(LEFT, RIGHT);
        steps(1);
    }

    private void steps(int n) {
        for (int i = 0; i < n; i++) {
            touch.refresh();
            app.steps(1);
        }
        touch.refresh();
    }

    /** What the controls draw, one text a line, with its place. */
    private List<String> drawn() {
        Drawn drawn = new Drawn();
        touch.draw(drawn.gfx);
        return drawn.calls.stream().filter(c -> c.startsWith("drawString ")).map(c -> c.substring(11)).toList();
    }

    private List<String> names() {
        List<String> names = new ArrayList<>();
        for (String d : drawn()) {
            String name = d.replaceAll(" -?\\d+ -?\\d+$", "");
            if (!names.contains(name)) {
                names.add(name);
            }
        }
        return names;
    }

    /** A tap where that name is drawn beside the picture. */
    private void tap(String name) {
        String[] at = drawn().stream().filter(d -> d.matches(name + " -?\\d+ -?\\d+")).findFirst().orElseThrow().split(" ");
        tapAt(Integer.parseInt(at[at.length - 2]), Integer.parseInt(at[at.length - 1]));
    }

    private void tapAt(int x, int y) {
        touch.down(0, x, y);
        steps(1);
        app.texts();
        touch.up(0);
        steps(1);
        app.texts();
        steps(1);
    }

    /** Android's Back, seen by a menu while it is drawn. */
    private void back() {
        app.keyH.tap(Keys.VK_ESCAPE);
        steps(1);
        app.texts();
        steps(1);
    }

    @Check("a finger on the left leads the shaman exactly where it slides, whatever the angle, always as fast, until it leaves; near its middle, nowhere")
    void stick() {
        app.villageAway();
        double pace = walked(60, 0)[0];
        isTrue("walks", pace > 0);
        for (int angle = 0; angle < 360; angle += 5) {
            double x = Math.cos(Math.toRadians(angle)), y = Math.sin(Math.toRadians(angle));
            double[] far = walked((int) Math.round(200 * x), (int) Math.round(200 * y));
            isTrue("finger at " + angle + " degrees: " + far[0] + ", " + far[1],
                    Math.hypot(far[0] - pace * x, far[1] - pace * y) < pace * 0.01);
        }
        double[] still = walked(5, 5);
        isTrue("near its middle", still[0] == 0 && still[1] == 0);
    }

    /** How far one step takes the shaman, from the same place each time, with a finger that slid so far on the stick. */
    private double[] walked(int dx, int dy) {
        double x = w.player.x, y = w.player.y;
        touch.down(3, -120, 430);
        touch.move(3, -120 + dx, 430 + dy);
        steps(1);
        double[] far = {w.player.x - x, w.player.y - y};
        touch.up(3);
        double stopped = w.player.x;
        steps(1);
        isTrue("it stops", w.player.x == stopped && !walks());
        w.player.setPosition(x, y);
        return far;
    }

    private boolean walks() {
        return w.player.moveX != 0 || w.player.moveY != 0;
    }

    @Check("the keys of a computer lead eight ways, two of them as fast as one, and a stick let go gives them back")
    void keys() {
        int[] keys = {Keys.VK_D, Keys.VK_S, Keys.VK_Q, Keys.VK_Z};
        for (int i = 0; i < 4; i++) {
            app.keyH.inject(keys[i], true);
            steps(1);
            same("one key", i * 90, angle());
            app.keyH.inject(keys[(i + 1) % 4], true);
            steps(1);
            same("two keys", i * 90 + 45, angle());
            app.keyH.inject(keys[i], false);
            app.keyH.inject(keys[(i + 1) % 4], false);
            steps(1);
            isTrue("none", !walks());
        }
        app.keyH.inject(Keys.VK_D, true);
        touch.down(3, -120, 430);
        touch.move(3, -120, 500);
        steps(1);
        same("the stick first", 90, angle());
        touch.up(3);
        steps(1);
        same("then the key", 0, angle());
        app.keyH.inject(Keys.VK_D, false);
    }

    /** The way the shaman goes, in degrees from the right, clockwise, once checked that they go at full pace. */
    private int angle() {
        isTrue("full pace", Math.abs(Math.hypot(w.player.moveX, w.player.moveY) - 1) < 1e-9);
        return (int) Math.round(Math.toDegrees(Math.atan2(w.player.moveY, w.player.moveX)) + 360) % 360;
    }

    @Check("one thumb walks while the other dashes; a finger that slides off its button still holds it, and lets it go when it leaves")
    void twoThumbs() {
        touch.down(0, -120, 430);
        touch.move(0, -60, 430);
        touch.down(1, RIGHT - 52, 518);
        steps(1);
        isTrue("walks and dashes", w.player.moveX > 0 && app.keyH.isDown(Action.DASH));
        touch.move(1, 400, 300);
        steps(1);
        isTrue("still holds it", app.keyH.isDown(Action.DASH) && w.player.moveX > 0);
        touch.up(1);
        steps(1);
        isTrue("dash let go, the stick not", !app.keyH.isDown(Action.DASH) && w.player.moveX > 0);
        touch.letGo();
        steps(15);      // the dash ends
        isTrue("nothing is held once the game is left", !walks());
    }

    @Check("beside the picture: what can be done here, the fight, the map and the list of the menus; in a menu, only the way back")
    void buttons() {
        List<String> here = names();
        isTrue("at the camp hut: " + here, here.containsAll(List.of("Talk", "Camp", "Class", "Map", "Menu", "Dash")));
        tap("Menu");
        tap("Menu");
        isTrue("again, the fight: " + names(), names().contains("Dash"));
        tap("Menu");
        same("the list", List.of("Talk", "Camp", "Class", "Menu", "Map", "Heroes", "Bestiary", "Journal", "Pause"), names());
        tap("Bestiary");
        same("opened", "BESTIARY", app.menu());
        isTrue("the shaman still fights under it: " + names(), names().containsAll(List.of("Back", "Dash")) && !names().contains("Map"));
        tap("Back");
        same("closed", "NONE", app.menu());
        tap("Menu");
        tap("Pause");
        same("paused", "PAUSE", app.menu());
        same("only the way back", List.of("Back"), names());
        tap("Back");
        same("goes on", "NONE", app.menu());
    }

    @Check("the power's button goes with the power, given for a trial of the Trainer's and taken back when it ends: no picture between fails")
    void lentPower() {
        AdventureMode mode = (AdventureMode) w.mode;
        Village.Villager trainer = mode.village().of(Person.TRAINER);
        for (String c : List.of("warrior", "hunter")) {
            w.player.setPosition(trainer.x(), trainer.y() + w.ts);
            isTrue(c, Talking.ask(mode, Person.TRAINER, "try:" + c));
            for (int i = 0; i < 30; i++) {
                playedAndDrawn();
            }
            isTrue("lent, its button is there", w.bonus.build().power() != null && names().contains("Dash"));
            w.player.setPosition(trainer.x(), trainer.y() + 16 * w.ts);
            for (int i = 0; i < 5; i++) {
                playedAndDrawn();
            }
            isTrue("over, and taken back", mode.trial() == null && w.bonus.build().power() == null);
        }
    }

    /** As a phone does it: the fingers, a step of the game, then its picture. */
    private void playedAndDrawn() {
        touch.refresh();
        app.steps(1);
        drawn();
    }

    @Check("a tap on the picture is a click where it lands; a finger that slides clicks nothing")
    void taps() {
        app.press(Keys.VK_ESCAPE);
        steps(1);
        int[] at = place("Controls");
        touch.down(0, at[0], at[1]);
        touch.move(0, at[0] + 60, at[1]);
        touch.up(0);
        steps(1);
        app.texts();
        steps(1);
        isTrue("nothing opened: " + app.texts(), app.texts().contains("Paused"));
        tapAt(at[0], at[1]);
        isTrue("the controls: " + app.texts(), app.texts().contains("Put a finger on the left side"));
        at = place("Music: on");
        tapAt(at[0], at[1]);
        isTrue("no music any more", app.texts().contains("Music: off"));
    }

    /** Two fingers go twice as far from each other, on both sides of that point. */
    private void spread(int[] at) {
        touch.down(0, at[0] - 50, at[1]);
        touch.down(1, at[0] + 50, at[1]);
        touch.move(0, at[0] - 100, at[1]);
        touch.move(1, at[0] + 100, at[1]);
        touch.up(0);
        touch.up(1);
    }

    private int[] place(String text) {
        String[] at = app.texts().lines().filter(l -> l.startsWith(text + " ")).findFirst().orElseThrow().substring(text.length() + 1).split(" ");
        return new int[]{Integer.parseInt(at[0]) + 4, Integer.parseInt(at[1]) - 4};
    }

    @Check("two fingers enlarge a menu where they are, a tap then finds what is drawn under it, and the next screen is whole again")
    void enlarge() {
        app.press(Keys.VK_ESCAPE);
        steps(1);
        int[] at = place("Controls");
        spread(at);
        isTrue("twice as large: " + lens.zoom(), lens.zoom() > 1.9 && lens.zoom() < 2.1);
        int[] under = lens.under(at[0], at[1]);
        isTrue("the same point under the fingers: " + under[0] + ", " + under[1], Math.abs(under[0] - at[0]) <= 1 && Math.abs(under[1] - at[1]) <= 1);
        touch.down(0, 100, 100);
        touch.move(0, 5000, 5000);
        touch.up(0);
        same("slid as far as the picture's corner, no further", "0, 0", lens.under(0, 0)[0] + ", " + lens.under(0, 0)[1]);
        touch.down(0, 700, 500);
        touch.move(0, -5000, -5000);
        touch.up(0);
        same("nor past the other one", app.screenWidth + ", " + app.screenHeight,
                lens.under(app.screenWidth, app.screenHeight)[0] + ", " + lens.under(app.screenWidth, app.screenHeight)[1]);
        lens.reset();
        spread(at);
        tapAt(at[0], at[1]);
        isTrue("the controls", app.texts().contains("Put a finger on the left side"));
        back();
        back();
        same("the menu", "NONE", app.menu());
        same("the game is never enlarged", 1.0, lens.zoom());
    }

    @Check("the map's button opens the world map and closes it, Back too; one finger moves it, even with two steps for a picture, two zoom it")
    void map() {
        Minimap map = Minimap.of(w);
        tap("Map");
        isTrue("open", map.isWorldMap());
        back();
        isTrue("Back closes it", !map.isWorldMap() && app.menu().equals("NONE"));
        tap("Map");
        same("whole", "1.0", zoom());
        touch.down(0, 250, 400);
        touch.down(1, 300, 400);
        for (int x = 300; x <= 400; x += 10) {
            touch.move(1, x, 400);
            steps(1);
        }
        touch.up(1);
        touch.up(0);
        isTrue("larger: " + zoom(), Double.parseDouble(zoom()) > 2);
        double before = middle(map);
        touch.down(0, 380, 300);
        steps(1);
        touch.move(0, 340, 280);
        steps(2);      // as on a slow phone
        touch.up(0);
        steps(1);
        isTrue("it follows the finger: " + before + ", " + middle(map), middle(map) > before + 1);
        tap("Map");
        isTrue("closed", !map.isWorldMap());
        app.press(Keybinds.firstKey(Action.MAP));
        isTrue("and there is one to open again", map.isWorldMap());
    }

    private String zoom() {
        return app.texts().lines().filter(l -> l.startsWith("Zoom x")).findFirst().orElseThrow().substring(6, 9);
    }

    /** The column in the middle of the world map. */
    private static double middle(Minimap map) {
        try {
            var col = Minimap.class.getDeclaredField("viewCol");
            col.setAccessible(true);
            return col.getDouble(map);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Check("no text names a key nor a click on a touch screen, and the hints of a computer keep theirs")
    void noKeys() {
        saysNoKey("the game");
        Action[] menus = {Action.HEROES, Action.BESTIARY, Action.JOURNAL, Action.CLASS, Action.CAMP, Action.TALK, Action.PAUSE};
        String[] opened = {"HEROES", "BESTIARY", "JOURNAL", "CLASS", "CAMP", "PEOPLE", "PAUSE"};
        for (int i = 0; i < menus.length; i++) {
            app.press(Keybinds.firstKey(menus[i]));
            same("open", opened[i], app.menu());
            saysNoKey(opened[i]);
            app.press(Keys.VK_ESCAPE);
        }
        app.press(Keybinds.firstKey(Action.MAP));
        saysNoKey("the world map");
        app.press(Keys.VK_ESCAPE);
        app.keyH.touch = false;
        isTrue("on a computer", app.texts().contains("[M] Map") && app.texts().contains("Dash [Space]"));
    }

    private void saysNoKey(String screen) {
        String said = app.texts();
        isTrue(screen + ": " + said, said.lines().noneMatch(l -> l.matches(".*\\[\\w+\\].*|.*\\bEsc\\b.*|.*[Cc]lick.*|.*wheel.*")));
    }

    @Check("called away, the player finds the adventure paused, and saved as it was even if the game never comes back")
    void setAside() {
        w.player.setPosition(w.player.x + 3 * w.ts, w.player.y);
        double x = w.player.x;
        app.setAside();
        SaveData.finishWriting();
        same("paused", "PAUSE", app.menu());
        same("saved where the shaman stood", x, SaveData.peek(5).run.x);
        same("no run counted as ended", 0, SaveData.peek(5).runs);
    }

    @Check("ended while its player was away, the game opens again in the adventure, paused where it was left")
    void goOn() {
        w.player.setPosition(w.player.x + 3 * w.ts, w.player.y);
        double x = w.player.x;
        isTrue("one to go back to", app.inAdventure());
        app.setAside();
        SaveData.finishWriting();
        app.showTitle();
        app.steps(1);
        isTrue("none at the title", !app.inAdventure());
        SaveData.select(5);
        app.goOn();
        app.steps(1);
        same("paused", "PAUSE", app.menu());
        same("where it was", x, app.world().player.x);
    }

    @Check("an error that ended the game without a word is told at the next start, once, with the place it came from")
    void toldNextTime() {
        isTrue("nothing yet", CrashFile.takeUntold() == null);
        CrashFile.write(new IllegalStateException("for a test"));
        isTrue("told already, on its own page", CrashFile.takeUntold() == null);
        CrashFile.tellNextTime();
        String told = CrashFile.takeUntold();
        isTrue(told, told.matches("IllegalStateException at TouchTest:\\d+"));
        isTrue("once", CrashFile.takeUntold() == null);
    }

    @Check("a finger near a small button finds it, and the stick never goes past its rim")
    void nearEnough() {
        TouchPad pad = new TouchPad(app.keyH);
        pad.show(new TouchPad.Zone(LEFT, 290, 240, 286), List.of(new TouchPad.Button(Keys.VK_1, 800, 100, 30, 30), new TouchPad.Button(Keys.VK_2, 900, 100, 30, 30)));
        same("6 pixels away", Keys.VK_1, pad.down(0, 764, 100).key());
        isTrue("far away", pad.down(1, 700, 100) == null);
        same("the nearer of two", Keys.VK_2, pad.down(1, 866, 100).key());
        pad.show(null, List.of(new TouchPad.Button(Keys.VK_1, 800, 100, 30, 30), new TouchPad.Button(Keys.VK_2, 866, 100, 30, 30)));
        same("within reach of both", Keys.VK_2, pad.down(4, 834, 100).key());
        pad.show(new TouchPad.Zone(LEFT, 290, 240, 286), List.of());
        pad.down(2, -100, 400);
        pad.move(2, 600, 400);
        same("the stick's lean", TouchPad.REACH, pad.stick()[2]);
    }

    @Check("one finger left on the world map after a zoom with two goes on pulling the map, without being lifted")
    void fingerLeft() {
        TouchPointer pointer = new TouchPointer(app.mouseH, lens);
        pointer.down(1, 300, 300, true);
        pointer.down(2, 400, 300, true);
        pointer.move(2, 460, 300);
        pointer.up(1);
        app.mouseH.beginFrame(true);
        isTrue("held", app.mouseH.leftClickPressed);
        same("where the finger is", 460, app.mouseH.getScreenX());
        pointer.up(2);
        app.mouseH.beginFrame(true);
        app.mouseH.beginFrame(true);
        isTrue("let go", !app.mouseH.leftClickPressed);
    }
}
