package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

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

    private String press(int key) throws ReflectiveOperationException {
        app.keyH.inject(key, true);
        app.steps(1);
        app.keyH.inject(key, false);
        app.steps(1);
        var menu = app.getScreen().getClass().getDeclaredField("menu");
        menu.setAccessible(true);
        return menu.get(app.getScreen()) + (w.paused ? " stops" : " goes on");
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
}
