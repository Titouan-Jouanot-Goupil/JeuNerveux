package com.example.app.debug;

import com.example.app.core.Art;
import com.example.app.game.AnimalType;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Debug mode: the looks of a live save of creatures.csv (5.4.5, FEATURE-LIVE-EDITORS.md; asked how a species' colours,
 * body and features should follow a live save, the user chose "Re-bake in background"). The pictures come from the atlas
 * baked at build time with AWT, which the game has not: the species whose looks changed are baked again by the art module
 * ({@code tools.AtlasBake --species}) in a separate process, from the saved file, while play goes on; the platform reads
 * the new pictures off the game thread and swaps them in between two frames ({@link Art#loadSpecies}, {@link Art#useSpecies}).
 * Their stats changed at once (game.AnimalType.reload); their looks follow a second or two later. One bake at a time:
 * saves made meanwhile are baked together after it, from the newest file.
 */
public final class LiveArt {

    /** The platform's sprites (set when the game starts). */
    private static Art art;
    private static final Set<String> pending = new LinkedHashSet<>();
    private static Path pendingFile;
    private static boolean running;

    private LiveArt() {
    }

    /** The platform's art, which reads and swaps in the pictures baked again. */
    public static void platform(Art a) {
        art = a;
    }

    /**
     * The art module's classes and what they need, as a class path for a separate process: the project's own data first
     * (src/main/resources: tuning.csv and the tiles as they are now), the art module (-Djn.artClasses=<path>, else its build
     * in the project, made by gradlew run or gradlew gameJar), then the game's own class path. Null when the art module
     * is not built.
     */
    public static String artClasspath() {
        Path res = LiveFiles.resources();
        List<String> artPaths = new ArrayList<>();
        String forced = System.getProperty("jn.artClasses");
        if (forced != null) {
            artPaths.add(forced);
        } else if (res != null) {
            Path root = res.toAbsolutePath().normalize().getParent().getParent().getParent();
            Path classes = root.resolve("art/build/classes/java/main"), libs = root.resolve("art/build/libs");
            if (Files.isDirectory(classes)) {
                artPaths.add(classes.toString());
            } else if (Files.isDirectory(libs)) {
                try (var jars = Files.list(libs)) {
                    jars.filter(p -> p.toString().endsWith(".jar")).forEach(p -> artPaths.add(p.toString()));
                } catch (IOException e) {
                    // none
                }
            }
        }
        if (artPaths.isEmpty()) {
            return null;
        }
        List<String> cp = new ArrayList<>();
        if (res != null) {
            cp.add(res.toAbsolutePath().normalize().toString());
        }
        cp.addAll(artPaths);
        cp.add(System.getProperty("java.class.path"));
        return String.join(File.pathSeparator, cp);
    }

    /** Game thread (a live save of creatures.csv): the species whose looks changed get new pictures from `file`, in the background. */
    public static void bake(List<AnimalType> types, Path file) {
        if (types.isEmpty()) {
            return;
        }
        List<String> ids = types.stream().map(t -> t.id).toList();
        if (art == null) {
            return;
        }
        if (artClasspath() == null) {
            System.out.println("[ART] new looks of " + String.join(", ", ids) + ": at the next start (the art module is not built here;"
                    + " gradlew run builds it)");
            return;
        }
        synchronized (LiveArt.class) {
            pending.addAll(ids);
            pendingFile = file;
            if (running) {
                return;     // baked with the next round, from the newest file
            }
            running = true;
        }
        Thread t = new Thread(LiveArt::run, "live-art");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    /** What a separate java writes its messages in (Windows: the system's code page, not UTF-8). */
    private static java.nio.charset.Charset nativeCharset() {
        try {
            return java.nio.charset.Charset.forName(System.getProperty("native.encoding", "UTF-8"));
        } catch (RuntimeException e) {
            return StandardCharsets.UTF_8;
        }
    }

    /** The bake thread: rounds until nothing is pending. */
    private static void run() {
        while (true) {
            Set<String> ids;
            Path file;
            synchronized (LiveArt.class) {
                if (pending.isEmpty()) {
                    running = false;
                    return;
                }
                ids = new LinkedHashSet<>(pending);
                pending.clear();
                file = pendingFile;
            }
            bakeRound(ids, file);
        }
    }

    private static void bakeRound(Set<String> ids, Path file) {
        String names = String.join(", ", ids);
        long t0 = System.nanoTime();
        Path dir = null;
        try {
            dir = Files.createTempDirectory("jn-live-art");
            Path csv = dir.resolve("creatures.csv");
            Files.copy(file, csv);
            List<String> cmd = new ArrayList<>();
            cmd.add(ProcessHandle.current().info().command().orElse("java"));
            cmd.add("-Djava.awt.headless=true");
            cmd.add("-Djn.creatures=" + csv.toAbsolutePath());
            cmd.add("-Duser.home=" + System.getProperty("user.home"));
            cmd.add("-cp");
            cmd.add(artClasspath());
            cmd.add("com.example.app.tools.AtlasBake");
            cmd.add("--species");
            cmd.add(String.join(",", ids));
            cmd.add(dir.toAbsolutePath().toString());
            Path log = dir.resolve("bake.log");
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(log.toFile())
                    .directory(new File(System.getProperty("user.dir"))).start();
            if (!p.waitFor(2, TimeUnit.MINUTES)) {
                p.destroyForcibly();
                throw new IOException("the bake took over 2 minutes");
            }
            if (p.exitValue() != 0) {
                List<String> lines = new String(Files.readAllBytes(log), nativeCharset()).lines().toList();
                String why = lines.stream().filter(l -> l.contains("Exception") || l.contains("Error")).findFirst()
                        .orElse(lines.isEmpty() ? "" : lines.getLast());
                throw new IOException("exit " + p.exitValue() + ": " + why);
            }
            double bakeS = (System.nanoTime() - t0) / 1e9;
            Object loaded = art.loadSpecies(dir.resolve("atlas"));
            if (loaded == null) {
                return;
            }
            LiveFiles.later(world -> {
                List<AnimalType> types = new ArrayList<>();
                for (String id : ids) {
                    try {
                        types.add(AnimalType.byId(id));
                    } catch (IllegalArgumentException e) {
                        // a species of the next start
                    }
                }
                long t1 = System.nanoTime();
                art.useSpecies(loaded, types);
                System.out.println(String.format(Locale.ROOT, "[ART] new looks of %s (baked in %.1f s, swapped in %.2f ms)",
                        names, bakeS, (System.nanoTime() - t1) / 1e6));
                LiveFiles.measureFrom("looks of " + names);
            });
        } catch (Exception e) {
            System.out.println("[ART] new looks of " + names + " not baked (" + e.getMessage() + "): they keep their pictures");
        } finally {
            if (dir != null) {
                try (var all = Files.walk(dir)) {
                    for (Path f : all.sorted(Comparator.reverseOrder()).toList()) {
                        Files.deleteIfExists(f);
                    }
                } catch (IOException e) {
                    // left in the temporary folder
                }
            }
        }
    }
}
