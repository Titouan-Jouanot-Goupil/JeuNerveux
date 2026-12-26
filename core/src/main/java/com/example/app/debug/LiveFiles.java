package com.example.app.debug;

import com.example.app.core.DevMode;
import com.example.app.core.UiFile;
import com.example.app.game.AnimalType;
import com.example.app.game.Balance;
import com.example.app.game.EndlessMode;
import com.example.app.game.TitleMode;
import com.example.app.game.World;
import com.example.app.screen.App;
import com.example.app.tile.TileFile;
import com.example.app.tile.TileManager;
import com.example.app.tile.TileMap;
import com.example.app.utils.FileUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Debug mode: a save in one of the editors shows in the running game, without restarting it.
 * <p>
 * A daemon thread looks every half second at the time and size of each watched file of the project (its src/main/resources, or
 * the file a -Djn.* switch names). A changed file is read once its time and size have not moved between two looks, so a file
 * being written is never read half way; it is read and parsed on that thread, and what was read is applied by the game thread
 * between two steps ({@link #step}), so a frame only pays for the apply. A file that cannot be read or parsed leaves the game
 * as it is and says why ({@code [LIVE]...}).
 * <p>
 * Started the first time a step runs with the debug mode available (-Djn.dev=true, which gradlew run sets, or the secret
 * keys), and only when a project file is found: a player's jar has no watcher thread.
 */
public final class LiveFiles {

    /** Reads a file off the game thread; an exception's message says why it could not. */
    public interface Reader<T> {
        T read(Path file) throws Exception;
    }

    /** The time between two looks at the files. */
    static final long LOOK_MS = 500;

    private static final List<Watch<?>> watches = new ArrayList<>();
    /** What was read, waiting for the game thread. */
    private static final ConcurrentLinkedQueue<Consumer<World>> ready = new ConcurrentLinkedQueue<>();
    private static boolean started;
    /** The game (a live world swap starts the run again on the new island). */
    private static App app;
    private static Thread thread;
    /**
     * After a file is applied, the longest time between two steps in the next second, reported: what the save cost the frames,
     * measured where the player sees it.
     */
    private static long lastStep, watchUntil, secondStart;
    private static double longestMs, beforeMs, secondMax, lastSecondMax;
    private static int stepsAfter;
    private static String watched;

    private LiveFiles() {
    }

    /**
     * A file of the project: the one {@code -D<property>} names, else {@code src/main/resources/<name>} seen from the
     * game's folder or its parent (a game started in desktop-gdx, as by an IDE); null if there is none.
     */
    public static Path project(String property, String name) {
        String forced = property != null ? System.getProperty(property) : null;
        if (forced != null) {
            Path p = Path.of(forced);
            return Files.exists(p) ? p : null;
        }
        for (String dir : new String[]{"src/main/resources", "../src/main/resources"}) {
            Path p = Path.of(dir, name);
            if (Files.exists(p)) {
                return p;
            }
        }
        return null;
    }

    /**
     * Debug mode, at the start (App.begin, no autopilot): an editor's Play button opens what it edits: {@code
     * -Djn.play=adventure} (the world map, the species), {@code endless}, {@code title}, or {@code map:<name>} (the tile map
     * editor: the title's scenery stays on the title screen, another classic map opens in Endless).
     */
    public static void play(App game) {
        String what = System.getProperty("jn.play");
        if (what == null || what.isBlank() || !DevMode.available()) {
            return;
        }
        if (what.equals("adventure")) {
            game.startAdventure();
        } else if (what.equals("endless")) {
            game.startRun(new EndlessMode());
        } else if (what.startsWith("map:")) {
            String name = what.substring(4);
            if (name.equals(TitleMode.MAP)) {
                System.out.println("[PLAY] " + name + ": the title screen");
                return;
            }
            try (var in = FileUtils.loadFile("maps", name)) {
                game.startRun(new EndlessMode(name));
            } catch (IOException e) {
                System.out.println("[PLAY] no map " + name + " (" + e.getMessage() + "): the title screen");
                return;
            }
        } else if (!what.equals("title")) {
            System.out.println("[PLAY] -Djn.play=" + what + ": adventure, endless, title or map:<name>; the title screen");
            return;
        }
        var tm = game.host.tileM;
        System.out.println("[PLAY] " + what
                + (!what.equals("adventure") && tm != null && tm.getMapName() != null
                ? ": map " + tm.getMapName() + " (" + tm.getMaxWorldCol()
                + " x " + tm.getMaxWorldRow() + ")" : ""));
    }

    /** The game, once it stepped. */
    static App app() {
        return app;
    }

    /** Off the game thread (debug.LiveArt): something to do on the game thread at its next step. */
    static void later(Consumer<World> r) {
        ready.add(r);
    }

    /**
     * Game thread, every step: starts the watcher the first time the debug mode is available, applies what was read to
     * the game and its world now (null on a screen without one).
     */
    public static void step(App game, World world) {
        app = game;
        if (!started) {
            if (!DevMode.available()) {
                return;
            }
            started = true;
            start();
        }
        if (thread == null) {
            return;
        }
        long now = System.nanoTime();
        double gap = lastStep == 0 ? 0 : (now - lastStep) / 1e6;
        if (now - secondStart >= 1_000_000_000L) {
            lastSecondMax = secondMax;
            secondMax = 0;
            secondStart = now;
        }
        secondMax = Math.max(secondMax, gap);
        if (watchUntil != 0) {
            longestMs = Math.max(longestMs, gap);
            stepsAfter++;
            if (gap > 40) {
                System.out.println(String.format(Locale.ROOT, "[LIVE] %s: a frame of %.1f ms, %d steps after", watched, gap, stepsAfter));
            }
            if (now >= watchUntil) {
                System.out.println(String.format(Locale.ROOT, "[LIVE] %s: longest frame in the second after: %.1f ms (before: %.1f ms)",
                        watched, longestMs, beforeMs));
                watchUntil = 0;
            }
        }
        lastStep = now;
        for (Consumer<World> r; (r = ready.poll()) != null; ) {
            r.accept(world);
        }
        LiveWorld.step(world);
    }

    /** Game thread: a file was just applied; its next second's longest frame is reported (one at a time). */
    static void measureFrom(String name) {
        if (watchUntil == 0) {
            watched = name;
            stepsAfter = 0;
            longestMs = 0;
            beforeMs = Math.max(lastSecondMax, secondMax);
        } else if (!watched.contains(name)) {
            watched += " + " + name;
        }
        watchUntil = System.nanoTime() + 1_000_000_000L;
    }

    /** The editors' files, then the thread (none if no file of the project was found). */
    private static void start() {
        // The UI editor: colours, text sizes and what shows when
        Path ui = UiFile.live();
        if (ui != null) {
            watch(UiFile.FILE, ui, UiFile::read, (v, w) -> UiFile.apply(v));
        }
        // The creature designer: the spawn numbers
        Path balance = project("jn.balance", Balance.FILE);
        if (balance != null) {
            watch(Balance.FILE, balance, Balance::read, (v, w) -> Balance.apply(v));
        }
        // The creature designer: the species, copied into the species the game holds, their creatures rescaled; the species whose
        // looks changed baked again in the background
        Path creatures = project("jn.creatures", "creatures.csv");
        if (creatures != null) {
            watch("creatures.csv", creatures, AnimalType::parseLive, (rows, w) -> LiveArt.bake(AnimalType.reload(rows, w), creatures));
            watchPainted(creatures);
        }
        watchTiles();
        // The tile map editor: the classic maps: the one on screen swapped at once, the others when they next open
        Path maps = project("jn.maps", "maps");
        if (maps != null && Files.isDirectory(maps)) {
            try (var list = Files.list(maps)) {
                for (Path f : list.filter(Files::isRegularFile).filter(p -> !p.getFileName().toString().endsWith(".png")).sorted().toList()) {
                    String name = f.getFileName().toString();
                    watch("maps/" + name, f, TileMap::read, (map, w) -> mapSaved(name, map, w));
                }
            } catch (IOException e) {
                System.out.println("[LIVE] maps: cannot be listed (" + e.getMessage() + ")");
            }
        }
        // The world map editor: Adventure's island, built again in the background, then swapped in, the save adapted
        Path world = project("jn.world", "maps/world.png");
        if (world != null) {
            watch("world.png", world, Files::readAllBytes, (bytes, w) -> LiveWorld.build(bytes));
        }
        if (watches.isEmpty()) {
            return;
        }
        thread = new Thread(LiveFiles::run, "live-files");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
        StringBuilder names = new StringBuilder();
        int mapCount = 0;
        for (Watch<?> w : watches) {
            if (w.name.startsWith("maps/")) {
                mapCount++;
                continue;
            }
            names.append(names.length() == 0 ? "" : ", ").append(w.name);
        }
        if (mapCount > 0) {
            names.append(names.length() == 0 ? "" : ", ").append("maps/* (").append(mapCount).append(" maps)");
        }
        System.out.println("[LIVE] watching " + names + " (the editors' saves show while the game runs)");
    }

    /** The creature designer: the creatures painted by hand, whose pictures alone are baked again. */
    private static void watchPainted(Path creatures) {
        Path resources = FileUtils.projectResources();
        if (resources == null) {
            return;
        }
        Path folder = resources.resolve("entities/painted");
        try {
            Painted known = new Painted(folder);
            watch("entities/painted", folder, f -> known.changed(), (types, w) -> LiveArt.bake(types, creatures));
        } catch (IOException e) {
            System.out.println("[LIVE] " + folder + ": cannot be listed (" + e.getMessage() + ")");
        }
    }

    /** The tile painter: the painted tiles and their borders, baked again together; a new tile comes with the next start. */
    private static void watchTiles() {
        Path resources = FileUtils.projectResources();
        for (String name : resources == null ? List.<String>of() : List.of("tiles/painted", "tiles/edges", "tiles/shores", TileFile.FILE)) {
            watch(name, resources.resolve(name), f -> f, (f, w) -> LiveArt.bakeTiles());
        }
    }

    /**
     * Game thread: a classic map saved in the tile map editor. It replaces the build's copy for the rest of the run; on
     * screen (the title's scenery, the Endless arena), it shows at once and every creature standing on a new wall or out
     * of a smaller map is moved to the nearest tile it can stand on.
     */
    private static void mapSaved(String name, TileMap map, World w) {
        TileManager.useLive(name, map);
        if (w != null && w.host.tileM.shows(name)) {
            w.host.tileM.setTileMap(map.copy());
            int moved = w.unstick(40);
            System.out.println("[MAP] " + name + " read again: on screen now (" + map.getMaxCol() + " x " + map.getMaxRow() + ")"
                    + (moved > 0 ? ", " + moved + " creature" + (moved > 1 ? "s" : "") + " moved off its walls" : ""));
        } else {
            System.out.println("[MAP] " + name + " read again: used the next time it opens");
        }
    }

    /** Watches a file from now on: what the game read at its start is taken as its present state. */
    static synchronized <T> void watch(String name, Path file, Reader<T> reader, BiConsumer<T, World> apply) {
        watches.add(new Watch<>(name, file, reader, apply));
    }

    private static void run() {
        try {
            while (true) {
                Thread.sleep(LOOK_MS);
                List<Watch<?>> now;
                synchronized (LiveFiles.class) {
                    now = new ArrayList<>(watches);
                }
                for (Watch<?> w : now) {
                    w.look();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** One watched file and the state of its last looks. */
    private static final class Watch<T> {
        final String name;
        final Path file;
        final Reader<T> reader;
        final BiConsumer<T, World> apply;
        /** The file's time and size when it was last read (or when the watch began). */
        long readTime, readSize;
        /** At the last look. */
        long seenTime, seenSize;

        Watch(String name, Path file, Reader<T> reader, BiConsumer<T, World> apply) {
            this.name = name;
            this.file = file;
            this.reader = reader;
            this.apply = apply;
            long[] s = stamp();
            readTime = seenTime = s[0];
            readSize = seenSize = s[1];
        }

        /** Last modified time and size (a folder: its files, all together); -1, -1 for a file that is not there. */
        long[] stamp() {
            try {
                if (Files.isDirectory(file)) {
                    Map<String, Long> all = Painted.stamps(file);
                    return new long[]{all.hashCode(), all.size()};
                }
                BasicFileAttributes a = Files.readAttributes(file, BasicFileAttributes.class);
                return new long[]{a.lastModifiedTime().toMillis(), a.size()};
            } catch (Exception e) {
                return new long[]{-1, -1};
            }
        }

        void look() {
            long[] s = stamp();
            boolean moved = s[0] != seenTime || s[1] != seenSize;
            seenTime = s[0];
            seenSize = s[1];
            if (moved || (s[0] == readTime && s[1] == readSize)) {
                return;     // being written (wait one more look), or nothing new
            }
            readTime = s[0];
            readSize = s[1];
            long t0 = System.nanoTime();
            T value;
            try {
                if (s[1] < 0) {
                    throw new NoSuchFileException(file.toString());
                }
                value = reader.read(file);
            } catch (Exception e) {
                String why = e instanceof NoSuchFileException ? "the file is gone" : e.getMessage() != null ? e.getMessage() : e.toString();
                System.out.println("[LIVE] " + name + ": cannot be read (" + why + "), the game keeps what it had");
                return;
            }
            double readMs = (System.nanoTime() - t0) / 1e6;
            ready.add(world -> {
                long t1 = System.nanoTime();
                try {
                    apply.accept(value, world);
                } catch (RuntimeException e) {
                    System.out.println("[LIVE] " + name + ": could not be applied (" + e + ")");
                    e.printStackTrace(System.out);
                    return;
                }
                System.out.println(String.format(Locale.ROOT, "[LIVE] %s: read in %.1f ms (watcher), applied in %.2f ms (game)",
                        name, readMs, (System.nanoTime() - t1) / 1e6));
                measureFrom(name);
            });
        }
    }
}
