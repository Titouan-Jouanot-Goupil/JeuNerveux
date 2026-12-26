package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Action;
import com.example.app.core.DebugFlags;
import com.example.app.core.DevMode;
import com.example.app.handler.Keybinds;
import com.example.app.core.Keys;
import com.example.app.core.UiFile;
import com.example.app.game.AnimalType;
import com.example.app.game.GraphicsOptions;
import com.example.app.game.GraphicsOptions.Option;
import com.example.app.game.Minimap;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.WorldRenderer;
import com.example.app.game.bots.BotShaman;
import com.example.app.screen.TalkPanel;

import java.util.List;
import java.util.Map;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The menus over a run, opened by their keys. */
final class MenuTest {

    private final HeadlessApp app;
    private final World w;

    MenuTest() {
        SaveData save = SaveData.create(5);
        save.bots.setProperty("bots.personalities", "MERCENARY");
        save.bots.setProperty("bots.count", "1");
        save.bots.setProperty("bots.maxStartZone", "1");
        save.bots.setProperty("bots.alwaysReal", "true");
        app = HeadlessApp.adventure(save);
        w = app.world();
        for (int i = 0; i < 600 && w.bots.get(0).unit == null; i++) {
            app.steps(1);
        }
    }

    private String press(int key) {
        app.press(key);
        return app.menu() + (w.paused ? " stops" : " goes on");
    }

    @Check("what an alliance brings is told between a rival's answers and the way out, no line over another, with the tallest letters too")
    void allianceTold() {
        TalkPanel.open(w, w.bots.get(0));      // a Mercenary: four answers
        Drawn drawn = new Drawn();
        drawn.wide = 8;
        drawn.tall = 12;
        TalkPanel.draw(app, drawn.gfx, w, w.bots.get(0), () -> { });
        int answer = below(drawn, "Challenge"), gold = below(drawn, "Gold "), first = below(drawn, "In one zone");
        int second = below(drawn, "strength. Who"), leave = below(drawn, "Leave");
        String lines = answer + ", " + gold + ", " + first + ", " + second + ", " + leave;
        isTrue("their lines: " + lines, gold >= answer + 18 && first >= gold + 11 && second >= first + 11 && leave >= second + 18);
    }

    /** How far down that text is written. */
    private static int below(Drawn drawn, String text) {
        String line = drawn.calls.stream().filter(c -> c.startsWith("drawString ") && c.contains(text)).findFirst().orElseThrow();
        return Integer.parseInt(line.substring(line.lastIndexOf(' ') + 1));
    }

    @Check("each key opens its menu in place of the other, again closes it; Escape closes any, then pauses")
    void oneAtATime() throws ReflectiveOperationException {
        BotShaman b = w.bots.get(0);
        same("heroes", "HEROES goes on", press(Keys.VK_H));
        same("bestiary", "BESTIARY goes on", press(Keys.VK_B));
        same("bestiary again", "NONE goes on", press(Keys.VK_B));
        same("camp at the start's hut", "CAMP stops", press(Keys.VK_U));
        b.unit.setPosition(w.player.x + w.ts, w.player.y);
        same("talk in place of the camp", "TALK stops", press(Keys.VK_T));
        same("no camp over a talk", "TALK stops", press(Keys.VK_U));
        same("heroes in place of the talk", "HEROES goes on", press(Keys.VK_H));
        same("no camp over the heroes", "HEROES goes on", press(Keys.VK_U));
        same("closed", "NONE goes on", press(Keys.VK_ESCAPE));
        same("paused", "PAUSE stops", press(Keys.VK_ESCAPE));
        same("nothing opens over the pause", "PAUSE stops", press(Keys.VK_H));
        same("resumed", "NONE goes on", press(Keys.VK_ESCAPE));
    }

    @Check("in the pause menu nothing moves: no creature breathes, no wing beats, no water runs")
    void nothingMoves() throws ReflectiveOperationException, InterruptedException {
        for (String id : new String[]{"fox", "bat", "bog_slime"}) {
            Unit u = new Unit(AnimalType.byId(id), Unit.TEAM_WILD, w.ts);
            u.setPosition(w.player.x + 3 * w.ts, w.player.y);
            w.addUnit(u);
        }
        w.player.hover = 40;
        app.steps(30);
        press(Keys.VK_ESCAPE);
        var before = world();
        Thread.sleep(700);
        app.steps(30);
        same("a while later", before, world());
        press(Keys.VK_ESCAPE);
        app.steps(30);
        isTrue("the game goes on after it", !before.equals(world()));
    }

    private List<String> world() {
        Drawn drawn = new Drawn();
        WorldRenderer.draw(w, drawn.gfx);
        return drawn.calls;
    }

    @Check("the debug settings change while the game is paused, beside the pause menu")
    void debugWhilePaused() throws ReflectiveOperationException {
        var unlocked = DevMode.class.getDeclaredField("unlocked");
        unlocked.setAccessible(true);
        DevMode.unlock();
        DebugFlags.gameSpeed = 64;
        try {
            same("paused", "PAUSE stops", press(Keys.VK_ESCAPE));
            same("the panel leaves it open", "PAUSE stops", press(Keys.VK_F12));
            app.click(630, 250);        // Cheats, game speed: x1
            same("speed", 1.0, DebugFlags.gameSpeed);
            app.click(656, 56);         // the Spawn tab
            app.click(500, 155);        // its search box
            app.keyH.typed(27);
            same("Escape ends the typing only", "PAUSE stops", press(Keys.VK_ESCAPE));
            DebugFlags.gameSpeed = 64;
            app.click(182, 324);        // Graphics
            app.keyH.inject(Keys.VK_ESCAPE, true);
            app.click(1, 1);
            app.keyH.inject(Keys.VK_ESCAPE, false);
            DebugFlags.gameSpeed = 1;
            app.click(194, 212);        // Resume, in the middle of what the panel leaves, the graphics closed at any speed
            same("resumed", "NONE goes on", press(Keys.VK_F9));
            same("the panel closes", "NONE goes on", press(Keys.VK_F12));
            same("paused again", "PAUSE stops", press(Keys.VK_ESCAPE));
            app.click(384, 212);        // Resume, back in the middle of the screen
            same("resumed again", "NONE goes on", press(Keys.VK_F9));
        } finally {
            DevMode.panel = false;
            DebugFlags.gameSpeed = 1;
            unlocked.setBoolean(null, false);
        }
    }

    @Check("the graphics options open from the pause menu, answer and close back to it; not where their rule says never")
    void graphicsFromPause() throws ReflectiveOperationException {
        try {
            same("paused", "PAUSE stops", press(Keys.VK_ESCAPE));
            app.click(372, 324);        // Graphics, between the controls and the achievements
            same("Escape is the options' own there", "PAUSE stops", press(Keys.VK_ESCAPE));
            app.click(588, 193);        // 30 pictures a second
            isTrue("one choice", GraphicsOptions.light(Option.PICTURES) && !GraphicsOptions.light(Option.WORLD));
            app.click(384, 447);        // Slow computer
            isTrue("all of them", GraphicsOptions.light(Option.WORLD) && GraphicsOptions.light(Option.WEATHER));
            app.click(556, 447);        // Done
            app.click(384, 212);        // Resume, under it
            same("resumed", "NONE goes on", press(Keys.VK_F9));
            GraphicsOptions.chooseAll(false);
            UiFile.apply(Map.of("show.graphics", "never"));
            same("paused again", "PAUSE stops", press(Keys.VK_ESCAPE));
            app.click(372, 324);
            app.click(588, 193);
            isTrue("no such menu", !GraphicsOptions.light(Option.PICTURES));
        } finally {
            UiFile.apply(Map.of());
            GraphicsOptions.chooseAll(false);
        }
    }

    @Check("the world map neither moves nor grows behind an open menu")
    void mapBehindMenu() throws ReflectiveOperationException {
        press(Keys.VK_M);
        isTrue("the world map", Minimap.of(w).isWorldMap());
        Minimap.of(w).draw(new Drawn().gfx, w);      // its frame, which the zoom needs
        var zoom = Minimap.class.getDeclaredField("zoom");
        zoom.setAccessible(true);
        press(Keys.VK_B);
        press(Keybinds.key(Action.MAP_ZOOM_IN, 0));
        same("behind the bestiary", 1.0, zoom.get(Minimap.of(w)));
        press(Keys.VK_B);
        press(Keybinds.key(Action.MAP_ZOOM_IN, 0));
        same("alone", 1.5, zoom.get(Minimap.of(w)));
        press(Keys.VK_H);
        press(Keys.VK_M);
        isTrue("its key does nothing behind the heroes", Minimap.of(w).isWorldMap());
        press(Keys.VK_H);
        press(Keys.VK_M);
        isTrue("alone it closes the map", !Minimap.of(w).isWorldMap());
    }

    @Check("a talk closes when the rival falls, every menu when the run ends")
    void closesAlone() throws ReflectiveOperationException {
        BotShaman b = w.bots.get(0);
        b.unit.setPosition(w.player.x + w.ts, w.player.y);
        same("talk", "TALK stops", press(Keys.VK_T));
        b.dead = true;
        same("the rival fell", "NONE goes on", press(Keys.VK_F9));
        same("heroes", "HEROES goes on", press(Keys.VK_H));
        w.endRun(false, "Run abandoned");
        isTrue("closed", press(Keys.VK_F9).startsWith("NONE"));
    }

    @Check("a menu opens where its rule says, the leaderboard too, and closes where it may not show")
    void whereTheRuleSays() throws ReflectiveOperationException {
        UiFile.apply(Map.of("show.leaderboard", "hut"));
        same("the leaderboard at the start's hut", "LEADERBOARD goes on", press(Keys.VK_L));
        w.player.setPosition(w.player.x + 40 * w.ts, w.player.y);
        same("closed away from the hut", "NONE goes on", press(Keys.VK_F9));
        same("shut there", "NONE goes on", press(Keys.VK_L));
        UiFile.apply(Map.of("show.heroes_menu", "never", "show.world_map", "hut"));
        same("anywhere, as the game has it", "LEADERBOARD goes on", press(Keys.VK_L));
        same("no heroes", "LEADERBOARD goes on", press(Keys.VK_H));
        UiFile.apply(Map.of("show.leaderboard", "never", "show.world_map", "hut"));
        same("closed by its new rule", "NONE goes on", press(Keys.VK_F9));
        press(Keys.VK_M);
        isTrue("no world map away from a hut", !Minimap.of(w).isWorldMap() && !Minimap.of(w).visible);
        UiFile.apply(Map.of());
        press(Keys.VK_M);
        press(Keys.VK_M);
        isTrue("the world map everywhere again", Minimap.of(w).isWorldMap());
        UiFile.apply(Map.of("show.world_map", "hut"));
        press(Keys.VK_F9);
        isTrue("the minimap in its place", !Minimap.of(w).isWorldMap() && Minimap.of(w).visible);
        UiFile.apply(Map.of());
    }
}
