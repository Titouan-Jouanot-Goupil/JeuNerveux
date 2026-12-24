package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.world.WorldStore;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** Whole games played by the autopilot, each in a program of its own ({@link Replay}). */
final class ReplayTest {

    private static Process play(int seed, Path dir) throws IOException {
        Path saves = Files.createDirectories(dir.resolve("saves"));
        List<String> c = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-ea",
                "--add-opens", "java.base/java.lang=ALL-UNNAMED", "--add-opens", "java.base/java.util=ALL-UNNAMED",
                "-cp", System.getProperty("java.class.path"), "-Duser.home=" + System.getProperty("user.home"), "-Djn.saves=" + saves, "-Djn.dev=true",
                "-Djn.seed=" + seed, "-Djn.autopilot=120", "-Djn.autopilot.mode=play", "-Djn.god=true", "-Djn.botsMode=real",
                "com.example.app.Replay"));
        return new ProcessBuilder(c).redirectErrorStream(true).redirectOutput(dir.resolve("log.txt").toFile()).start();
    }

    private static List<String> checksums(Path home) throws IOException {
        List<String> log = Files.readAllLines(home.resolve("log.txt"));
        List<String> errors = log.stream().filter(l -> l.contains("Exception") || l.contains("Error")).collect(Collectors.toList());
        same("errors", List.of(), errors);
        return log.stream().filter(l -> l.startsWith("[SIM]")).collect(Collectors.toList());
    }

    @Check("two minutes of play, rivals included: no error, and the same seed gives the same game step for step")
    void sameSeedSameGame() throws Exception {
        Path dir = Files.createTempDirectory(new File(System.getProperty("jn.saves")).toPath(), "replay");
        int[] seeds = {1, 1, 2};
        WorldStore.ensureWorld();       // built once, for the three of them
        Process[] p = new Process[seeds.length];
        for (int i = 0; i < p.length; i++) {
            p[i] = play(seeds[i], Files.createDirectories(dir.resolve("g" + i)).toAbsolutePath());
        }
        for (Process q : p) {
            same("exit", 0, q.waitFor());
        }
        List<String> first = checksums(dir.resolve("g0"));
        isTrue("a checksum at least every 10 s: " + first.size(), first.size() >= 12);
        same("the same game", first, checksums(dir.resolve("g1")));
        isTrue("another seed, another game", !first.equals(checksums(dir.resolve("g2"))));
    }
}
