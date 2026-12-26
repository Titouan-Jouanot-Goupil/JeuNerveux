package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.UiFile;
import com.example.app.game.Shown;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** When each part shows: the rules of ui.properties, the file the UI editor shows. */
final class ShownTest {

    @Check("the UI editor's file has every rule the game reads, and no other")
    void nothingMissing() throws IOException {
        Properties file = new Properties();
        try (InputStream in = ShownTest.class.getResourceAsStream("/" + UiFile.FILE)) {
            file.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        var rules = new TreeSet<>(file.stringPropertyNames());
        rules.removeIf(key -> !key.startsWith("show.") && !key.startsWith("map."));
        same("rules", new TreeSet<>(Shown.DEFAULTS.keySet()), rules);
    }

    @Check("a rule never shows, always shows, and a wrong word keeps the game's own")
    void words() {
        UiFile.apply(Map.of("show.hud_keys", "never", "show.leaderboard", "always", "show.hud_news", "sometimes"));
        isTrue("never", !Shown.is("show.hud_keys", null));
        isTrue("always", Shown.is("show.leaderboard", null));
        isTrue("a wrong word: always, as the game's own", Shown.is("show.hud_news", null));
        UiFile.apply(Map.of());
        isTrue("nothing in the file", Shown.is("show.hud_keys", null) && !Shown.is("show.bestiary_wild", null));
    }

    @Check("without a settings file the leaderboard opens anywhere, a hero's card shows its health and attack, and the bestiary keeps its army columns for F10")
    void theGamesOwn() {
        UiFile.apply(Map.of());
        isTrue("the leaderboard", Shown.is("show.leaderboard", null));
        isTrue("a hero's health and attack", Shown.is("show.hero_stats", null));
        isTrue("no army columns", !Shown.is("show.bestiary_army", null));
    }
}
