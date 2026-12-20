package com.example.app.debug;

import com.example.app.game.AdventureMode;
import com.example.app.game.FogMap;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.screen.App;
import com.example.app.world.WorldInfo;
import com.example.app.world.WorldStore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;

/**
 * Debug mode: Adventure's island follows a world.png saved in the world map editor while the game runs (5.4.7,
 * FEATURE-LIVE-EDITORS.md). The island is built again on a thread of its own (a few seconds; WorldBuilder, as at a start)
 * into a cache folder of its own, while play goes on. Then, between two frames: a run in progress is kept as "Save and
 * quit" keeps it; the save is adapted to the new island (asked, the user chose "Adapt the save": the explored map kept
 * where its cells are still inside the island, the old island's side gates closed, the run kept where it stands); the new
 * island is used from then on; a run in progress goes on there at once, and at the next step the shaman, the army and
 * every creature standing on ground that is no longer walkable are moved to the nearest walkable tile. One build at a time;
 * saves made meanwhile are built after it, from the newest picture.
 */
public final class LiveWorld {

    private static byte[] pending;
    private static boolean running;
    /** Builds so far: the cache folders world-live0 and world-live1 take turns, so none is written while in use. */
    private static int builds;
    /** A new island swapped in: its first Adventure step moves what stands on unwalkable ground (game thread). */
    private static boolean unstickNext;
    private static String unstickWhy;
    /** The world on screen at the swap (the run left, or the screen it happened on): not the one to move things in. */
    private static java.lang.ref.WeakReference<World> left = new java.lang.ref.WeakReference<>(null);

    private LiveWorld() {
    }

    /** Game thread: a saved world.png (its bytes), built in the background. */
    static void build(byte[] bytes) {
        synchronized (LiveWorld.class) {
            pending = bytes;
            if (running) {
                return;     // built after the one in progress, from the newest picture
            }
            running = true;
        }
        Thread t = new Thread(LiveWorld::run, "live-world");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static void run() {
        while (true) {
            byte[] bytes;
            synchronized (LiveWorld.class) {
                if (pending == null) {
                    running = false;
                    return;
                }
                bytes = pending;
                pending = null;
            }
            try {
                WorldInfo now = WorldStore.current();
                if (now != null && now.layoutHash.equals(WorldStore.layoutOf(bytes))) {
                    System.out.println("[WORLD] world.png read again: the same island, nothing to build");
                    continue;
                }
                System.out.println("[WORLD] world.png read again: the new island is built in the background (a few seconds)");
                long t0 = System.nanoTime();
                List<String> report = new ArrayList<>();
                WorldInfo info = WorldStore.buildLive(bytes, "world-live" + (builds++ % 2), report);
                double seconds = (System.nanoTime() - t0) / 1e9;
                CountDownLatch swapped = new CountDownLatch(1);
                LiveFiles.later(w -> {
                    try {
                        swap(info, w, seconds);
                    } finally {
                        swapped.countDown();
                    }
                });
                swapped.await();    // the next build writes the other folder only once this island is the one in use
            } catch (Exception e) {
                System.out.println("[WORLD] world.png: the island cannot be built (" + e + "), the game keeps its island");
            }
        }
    }

    /** Game thread: the new island in use from now on, the save adapted, a run in progress going on there. */
    private static void swap(WorldInfo info, World w, double buildSeconds) {
        long t0 = System.nanoTime();
        App app = LiveFiles.app();
        boolean inRun = w != null && w.mode instanceof AdventureMode && w.player != null && !w.player.dead && !w.ending
                && app != null && app.getScreen() instanceof com.example.app.screen.PlayScreen;
        WorldInfo old = null;
        if (inRun) {
            old = ((AdventureMode) w.mode).info();
            w.mode.saveRun();
        } else {
            try {
                old = WorldStore.current();
            } catch (java.io.IOException e) {
                // no island built yet: no explored map to keep
            }
        }
        SaveData save = SaveData.get();
        int kept = adapt(save, old, info);
        WorldStore.useLive(info);
        if (inRun) {
            app.startRun(new AdventureMode());
        }
        unstickNext = true;
        left = new java.lang.ref.WeakReference<>(w);     // the new run is on screen from the next step
        unstickWhy = "world.png";
        System.out.println(String.format(Locale.ROOT, "[WORLD] world.png: the new island (%d x %d) built in %.1f s, swapped in %.0f ms; %s",
                info.cols, info.rows, buildSeconds, (System.nanoTime() - t0) / 1e6,
                inRun ? "the run goes on there (as after Save and quit)" : "used the next time Adventure starts"));
        System.out.println("[WORLD] warning: save slot " + save.slot + " now belongs to the new island (explored map kept on "
                + kept + " cells still inside it, the old island's side gates closed)");
        LiveFiles.measureFrom("world.png");
    }

    /** The save on the new island: the explored map moved, side gates closed, the run kept where it stands. */
    private static int adapt(SaveData save, WorldInfo old, WorldInfo info) {
        int kept = 0;
        if (old != null) {
            FogMap fog = save.fog(old).movedTo(info.cols, info.rows, info.layoutHash);
            kept = fog.exploredCells();
            save.replaceFog(fog);
        }
        // As a start on a new world picture does (AdventureMode.start), but the run stays where it is (moved to walkable
        // ground at its first step) instead of going back to its waystone
        Arrays.fill(save.sideGateOpen, false);
        save.gatesWorld = info.layoutHash;
        if (save.run != null) {
            Arrays.fill(save.run.guardRespawn, 0);
            Arrays.fill(save.run.eliteRespawn, 0);
        }
        save.save();
        return kept;
    }

    /** Game thread, every step: after a swap, the first step of the next Adventure world moves what stands on unwalkable ground. */
    static void step(World w) {
        if (!unstickNext || w == null || w == left.get() || !(w.mode instanceof AdventureMode) || w.player == null) {
            return;
        }
        unstickNext = false;
        long t0 = System.nanoTime();
        int c0 = (int) (w.player.x / w.ts), r0 = (int) (w.player.y / w.ts);
        int moved = w.unstick(200);
        int c1 = (int) (w.player.x / w.ts), r1 = (int) (w.player.y / w.ts);
        System.out.println(String.format(Locale.ROOT, "[WORLD] %s: %d creature%s moved to walkable ground in %.1f ms; the shaman %s",
                unstickWhy, moved, moved == 1 ? "" : "s", (System.nanoTime() - t0) / 1e6,
                c0 == c1 && r0 == r1 ? "stays at tile " + c0 + "," + r0 : "moved from tile " + c0 + "," + r0 + " to " + c1 + "," + r1));
    }
}
