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

    @Check("the game shows the same with its settings file and without it")
    void sameWithoutTheFile() throws IOException {
        Properties file = new Properties();
        try (InputStream in = ShownTest.class.getResourceAsStream("/" + UiFile.FILE)) {
            file.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        Shown.DEFAULTS.forEach((key, rule) -> {
            if (key.startsWith("show.")) {
                same(key, rule.contains("always"), file.getProperty(key).contains("always"));
            }
        });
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

    @Check("without a settings file the leaderboard opens anywhere, health, damage and heals are told in numbers, and the bestiary says what a species is worth in an army, but keeps how many are tamed for F10")
    void theGamesOwn() {
        UiFile.apply(Map.of());
        isTrue("the leaderboard", Shown.is("show.leaderboard", null));
        isTrue("a hero's health and attack", Shown.is("show.hero_stats", null));
        for (String number : new String[]{"health_numbers", "damage_numbers", "heal_numbers", "shop_staff_damage", "bestiary_army"}) {
            isTrue(number, Shown.is("show." + number, null));
        }
        isTrue("not how many are tamed", !Shown.is("show.bestiary_tamed", null));
    }
}
