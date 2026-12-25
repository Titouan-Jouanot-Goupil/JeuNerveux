package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.game.SaveData;
import com.example.app.game.bots.Difficulty;
import com.example.app.game.bots.Personality;
import com.example.app.screen.CampScreen;
import com.example.app.screen.SaveSlotsScreen;

import static com.example.app.Checks.isTrue;

/** The screen of the saves, and the choices of a new game. */
final class SlotsTest {

    private final HeadlessApp app = new HeadlessApp();

    SlotsTest() {
        app.start();
        for (int slot = 1; slot <= SaveData.SLOTS; slot++) {
            SaveData.delete(slot);
        }
        SaveData.create(2).save();
        app.setScreen(new SaveSlotsScreen(app));
    }

    private boolean shows(String text) {
        return app.texts().contains(text);
    }

    @Check("Escape goes one step back: from a question or a choice to the one before, from the saves to the title")
    void escape() {
        app.clickOn("Delete");
        isTrue("asked", shows("This cannot be undone."));
        app.press(Keys.VK_ESCAPE);
        isTrue("not deleted", !shows("This cannot be undone.") && SaveData.peek(2) != null);
        app.clickOn("New game");
        isTrue("difficulties", shows("Difficulty"));
        app.clickOn("Next");
        isTrue("rivals", shows("Your rivals"));
        app.press(Keys.VK_ESCAPE);
        isTrue("back to the difficulties", shows("Difficulty") && !shows("Your rivals"));
        app.press(Keys.VK_ESCAPE);
        isTrue("back to the saves", shows("Adventure saves") && !shows("Difficulty"));
        app.press(Keys.VK_ESCAPE);
        isTrue("the title", shows("The Dark Cult's Hope") && !shows("Adventure saves"));
        app.setScreen(new CampScreen(app));
        app.press(Keys.VK_ESCAPE);
        isTrue("from the camp to the saves", shows("Adventure saves"));
    }

    @Check("the rivals to choose are told as they are on the difficulty chosen")
    void rivalsAsTheyAre() {
        app.clickOn("New game");
        app.clickOn("Next");
        isTrue("Normal", shows(Personality.KIND.described(Difficulty.NORMAL)));
        app.press(Keys.VK_ESCAPE);
        app.clickOn(Difficulty.HARD.displayName, 620);
        app.clickOn("Next");
        isTrue("Hard", shows(Personality.KIND.described(Difficulty.HARD)) && !shows(Personality.KIND.described(Difficulty.NORMAL)));
    }
}
