package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.UiFile;
import com.example.app.game.SaveData;
import com.example.app.game.Words;

import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The list of the game's words. */
final class WordsTest {

    @Check("the list has each word once, with what it is, those the players asked for among them")
    void everyWordOnce() {
        Set<String> words = new HashSet<>();
        for (Words.Page page : Words.pages()) {
            isTrue(page.title() + " has words", !page.entries().isEmpty());
            for (Words.Entry e : page.entries()) {
                isTrue(e.word() + " is there once", words.add(e.word()));
                isTrue(e.word() + " is explained, in a sentence", e.meaning().length() > 10 && e.meaning().endsWith("."));
            }
        }
        for (String asked : List.of("Species", "Elite", "Mini boss", "Boss", "Shaman", "Player", "Rival")) {
            isTrue(asked, words.contains(asked));
        }
    }

    @Check("a long text is cut in lines at its spaces, nothing lost")
    void wrapped() {
        Gfx tenPixelsALetter = (Gfx) Proxy.newProxyInstance(Gfx.class.getClassLoader(), new Class<?>[]{Gfx.class},
                (picture, method, arguments) -> 10 * ((String) arguments[arguments.length - 1]).length());
        same("lines", List.of("who leads", "creatures:", "a shaman"),
                Ui.wrap(tenPixelsALetter, "who leads creatures: a shaman", TextStyle.SMALL, 100));
        same("one line", List.of("a shaman"), Ui.wrap(tenPixelsALetter, "a shaman", TextStyle.SMALL, 100));
    }

    @Check("the words open from the pause menu, the game stopped, and not where their rule says never")
    void fromPause() {
        SaveData save = SaveData.create(1);
        save.bots.setProperty("bots.count", "0");
        HeadlessApp app = HeadlessApp.adventure(save);
        try {
            app.press(Keys.VK_ESCAPE);
            app.click(384, 436);
            same("open", "WORDS", app.menu());
            isTrue("stopped", app.world().paused);
            app.press(Keys.VK_ESCAPE);
            same("closed", "NONE", app.menu());
            UiFile.apply(Map.of("show.words", "never"));
            app.press(Keys.VK_ESCAPE);
            app.click(384, 436);
            same("never", "PAUSE", app.menu());
        } finally {
            UiFile.apply(Map.of());
        }
    }
}
