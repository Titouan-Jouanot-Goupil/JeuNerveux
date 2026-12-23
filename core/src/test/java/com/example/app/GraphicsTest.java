package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.GraphicsOptions;
import com.example.app.game.GraphicsOptions.Option;
import com.example.app.game.SaveData;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The graphics options, kept for the next start. */
final class GraphicsTest {

    @Check("the graphics options are kept; the best look when there are none, or for a wrong word")
    void kept() throws IOException {
        Path file = SaveData.dir().resolve("graphics.properties");
        try {
            Files.deleteIfExists(file);
            GraphicsOptions.load();
            same("none kept", 0, lighter());
            isTrue("one written", GraphicsOptions.choose(Option.WORLD, true));
            GraphicsOptions.load();
            isTrue("only this one", GraphicsOptions.light(Option.WORLD) && lighter() == 1);
            isTrue("all written", GraphicsOptions.chooseAll(true));
            GraphicsOptions.load();
            same("all", Option.values().length, lighter());
            Files.writeString(file, "world=lihgt\nweather=light\n");
            GraphicsOptions.load();
            isTrue("a wrong word, a missing one", GraphicsOptions.light(Option.WEATHER) && lighter() == 1);
        } finally {
            Files.deleteIfExists(file);
            GraphicsOptions.load();
        }
    }

    @Check("graphics options that cannot be written say so")
    void notWritten() throws IOException {
        Path inTheWay = SaveData.dir().resolve("graphics.properties.tmp");
        Files.createDirectory(inTheWay);
        try {
            isTrue("told", !GraphicsOptions.choose(Option.WORLD, true));
        } finally {
            Files.delete(inTheWay);
            GraphicsOptions.load();
        }
    }

    private static int lighter() {
        int n = 0;
        for (Option o : Option.values()) {
            n += GraphicsOptions.light(o) ? 1 : 0;
        }
        return n;
    }
}
