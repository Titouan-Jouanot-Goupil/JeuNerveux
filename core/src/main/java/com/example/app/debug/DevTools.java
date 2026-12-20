package com.example.app.debug;

import com.example.app.screen.App;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.Unit;
import com.example.app.game.WildPack;
import com.example.app.game.World;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Actions of the debug panel: cheats, spawning, teleports and the dev tools run as separate processes. */
public final class DevTools {

    private DevTools() {
    }

    /** Debug output folder (screenshots, tool logs, world pictures), in the working directory. */
    public static File outDir() {
        File d = new File(System.getProperty("user.dir"), "debug-out");
        d.mkdirs();
        return d;
    }

    public static File shotsDir() {
        String s = System.getProperty("jn.shots");
        File d = s != null ? new File(s) : new File(outDir(), "shots");
        d.mkdirs();
        return d;
    }

    // ------------------------------------------------------------------ cheats

    public static void healAll(World w) {
        for (Unit u : w.units) {
            if (!u.dead && (u.isPlayer || u.team == Unit.TEAM_PLAYER)) {
                u.hp = u.maxHp;
            }
        }
    }

    public static void killNearby(World w, double tiles) {
        int n = 0;
        for (Unit u : new ArrayList<>(w.units)) {
            if (!u.dead && u.team == Unit.TEAM_WILD && u.distanceTo(w.player) < tiles * w.ts) {
                w.damage(u, u.hp + 1, w.player);
                n++;
            }
        }
        System.out.println("[DEBUG] killed " + n + " wild creatures");
    }

    /** The shaman's level, up or down (4.20.44, the user, #39): no essence for it, the army keeps its creatures. */
    public static void changeLevel(World w, int by) {
        w.setLevel(w.level + by);
        System.out.printf(java.util.Locale.ROOT, "[DEBUG] level %d: health %.4g, army %d / %d%n", w.level, w.player.maxHp, w.army.size(), w.army.cap);
    }

    /** What the last button of the Army tab did. */
    public static String armyNote = "";

    /** Adds up to `count` army copies of t (as many as there is room for). */
    public static void addToArmy(World w, AnimalType t, int count) {
        int n = 0;
        while (n < count && !w.army.isFull() && w.addStartingMinion(t) != null) {
            n++;
        }
        armyNote = n > 0 ? "+" + n + " " + t.displayName : "The army is full: replace it, kill it or raise your level.";
        System.out.println("[DEBUG] army +" + n + " " + t.id + " (" + w.army.size() + " / " + w.army.cap + ")");
    }

    /** The whole army becomes army copies of t. */
    public static void replaceArmy(World w, AnimalType t) {
        for (Unit u : new ArrayList<>(w.army.minions)) {
            w.removeUnit(u);
        }
        addToArmy(w, t, Integer.MAX_VALUE);
    }

    /** Kills every creature of the army, or every deployed hero (they come back after their usual time). */
    public static void killArmy(World w, boolean heroes) {
        int n = 0;
        for (Unit u : new ArrayList<>(heroes ? w.army.heroes : w.army.minions)) {
            if (!u.dead) {
                w.damage(u, u.hp + 1, null);
                n++;
            }
        }
        armyNote = n + (heroes ? n == 1 ? " hero" : " heroes" : n == 1 ? " creature" : " creatures") + " killed";
        System.out.println("[DEBUG] army: " + armyNote);
    }

    /** The hero of t gets this level (0 to 100); a locked one is unlocked. */
    public static void heroLevel(World w, AnimalType t, int level) {
        w.heroes.setLevel(t, level);
        armyNote = "Hero " + t.displayName + ": level " + w.heroes.level(t);
        System.out.printf(java.util.Locale.ROOT, "[DEBUG] hero %s: level %d, %d kills, x%.2f%n", t.id, w.heroes.level(t), w.heroes.kills[t.ordinal()], HeroRoster.strength(w.heroes.level(t)));
    }

    /** Deploys the hero of t where the shaman stands (no camp hut needed), or calls it back. */
    public static void toggleHero(World w, AnimalType t) {
        if (w.heroes.deployed[t.ordinal()]) {
            w.heroes.recall(t);
            armyNote = "Hero " + t.displayName + " called back";
        } else if (!w.heroes.isUnlocked(t)) {
            armyNote = "Hero " + t.displayName + " is locked: give it a level first.";
        } else {
            armyNote = w.heroes.deploy(t) ? "Hero " + t.displayName + " deployed" : "Already " + HeroRoster.MAX_DEPLOYED + " heroes deployed: call one back.";
        }
        System.out.println("[DEBUG] " + armyNote);
    }

    // ------------------------------------------------------------------ win chance

    private static final int ODDS_FIGHTS = 400;
    private static volatile boolean oddsRunning;
    /** The last win chance: against what, with what, and the result. */
    public static volatile String oddsTitle = "", oddsSide = "", oddsText = "";

    public static boolean oddsRunning() {
        return oddsRunning;
    }

    /**
     * The odds of the shaman, his army and his deployed heroes as they are now (level, gear, hero levels, hand tuning),
     * all at full health, against `count` wild creatures of t (a mini boss or a boss comes with its usual escort):
     * 400 fights of the balance simulator, away from the game loop (4.20.44, the user, #39).
     */
    public static void winChance(World w, AnimalType t, int count) {
        if (oddsRunning || w.player == null) {
            return;
        }
        List<com.example.app.tools.BalanceSim.Fighter> side = new ArrayList<>();
        side.add(new com.example.app.tools.BalanceSim.Fighter(null, false, w.player.maxHp, w.player.dmg, w.player.atkInterval));
        int heroes = 0;
        for (Unit u : w.army.minions) {
            side.add(new com.example.app.tools.BalanceSim.Fighter(u.type, false, u.maxHp, u.dmg, u.atkInterval));
        }
        for (Unit u : w.army.heroes) {
            if (!u.dead) {
                side.add(new com.example.app.tools.BalanceSim.Fighter(u.type, true, u.maxHp, u.dmg, u.atkInterval));
                heroes++;
            }
        }
        int escorts = t.isZoneBoss() ? 3 : t.isMiniBoss() ? 2 : 0;
        boolean cry = w.abilities.unlocked[com.example.app.game.Abilities.WAR_CRY], bolt = w.abilities.unlocked[com.example.app.game.Abilities.SPIRIT_BOLT];
        double mul = w.enemyMul;
        oddsTitle = "Against " + count + " " + t.displayName + (escorts > 0 ? " and " + escorts + " escorts" : "");
        oddsSide = "With you (level " + w.level + "), " + w.army.size() + (w.army.size() == 1 ? " creature" : " creatures") + " and " + heroes + (heroes == 1 ? " hero" : " heroes");
        oddsText = "Computing...";
        oddsRunning = true;
        Thread th = new Thread(() -> {
            try {
                long t0 = System.nanoTime();
                double[] r = com.example.app.tools.BalanceSim.winChance(side, cry, bolt, t, count, escorts, mul, ODDS_FIGHTS);
                oddsText = String.format(java.util.Locale.ROOT, "Win %.0f%%", 100 * r[0])
                        + (r[0] > 0 ? String.format(java.util.Locale.ROOT, ", %.0f%% of the army left, %.0f s", 100 * r[1], r[2]) : "");
                System.out.printf(java.util.Locale.ROOT, "[DEBUG] win chance: %s, %s: %s (%d fights, %d ms)%n", oddsTitle, oddsSide, oddsText, ODDS_FIGHTS, (System.nanoTime() - t0) / 1_000_000);
            } catch (RuntimeException e) {
                oddsText = "Failed: " + e;
                e.printStackTrace();
            } finally {
                oddsRunning = false;
            }
        }, "win-chance");
        th.setDaemon(true);
        th.start();
    }

    /** Multiplies the shaman's damage per hit by factor, at once (0: back to normal); kept until the game closes. */
    public static void shamanAttack(World w, double factor) {
        DebugFlags.shamanAttack = factor == 0 ? 1 : Math.max(0.01, Math.min(1e15, DebugFlags.shamanAttack * factor));
        w.refreshPlayerStats();
        System.out.printf(java.util.Locale.ROOT, "[DEBUG] shaman attack x%.4g: %.4g per hit%n", DebugFlags.shamanAttack, w.player.dmg);
    }

    public static void unlockHeroes(World w) {
        int n = 0;
        for (AnimalType t : AnimalType.values()) {
            if (HeroRoster.canBeHero(t) && !w.heroes.isUnlocked(t)) {
                w.heroes.kills[t.ordinal()] = HeroRoster.killsToUnlock(t);
                n++;
            }
        }
        System.out.println("[DEBUG] " + n + " heroes unlocked");
    }

    public static void revealFog(World w) {
        int cols = w.gc.tileM.getWorldWidth() / w.ts, rows = w.gc.tileM.getWorldHeight() / w.ts;
        for (int r = 0; r < rows; r += 20) {
            for (int c = 0; c < cols; c += 20) {
                w.fog.reveal(c, r, 16);
            }
        }
        System.out.println("[DEBUG] fog revealed");
    }

    /** Fills the army with the strongest regular species of the shaman's zone. */
    public static void fillArmy(World w) {
        int zone = w.mode instanceof AdventureMode adv ? Math.max(0, adv.zoneAt(w.player.x, w.player.y)) : 0;
        AnimalType t = AnimalType.strongestOf(zone);
        int n = 0;
        while (!w.army.isFull() && w.addStartingMinion(t) != null) {
            n++;
        }
        System.out.println("[DEBUG] army +" + n + " " + t.id);
    }

    public static void spawn(World w, AnimalType t, int count, boolean angry) {
        double angle = Math.random() * Math.PI * 2;
        WildPack p = w.spawnPack(t, w.player.x + Math.cos(angle) * w.ts * 7, w.player.y + Math.sin(angle) * w.ts * 7, count, 12);
        if (angry) {
            p.angerAtShaman(w.time + 3);
        }
        System.out.println("[DEBUG] spawned " + count + " " + t.id);
    }

    public static void setClock(World w, double hour) {
        double now = w.clockHours();
        double delta = (hour - now) / 24 * World.DAY_SECONDS;
        if (delta < 0) {
            delta += World.DAY_SECONDS;
        }
        DebugFlags.clockShift += delta;
        System.out.printf("[DEBUG] clock %02.0f:00%n", hour);
    }

    // ------------------------------------------------------------------ teleports

    /** Moves the shaman (and his army) to a walkable spot near (x, y). */
    public static void teleport(World w, double x, double y) {
        if (w.player == null) {
            return;
        }
        int col = (int) (x / w.ts), row = (int) (y / w.ts);
        for (int rad = 0; rad < 12; rad++) {
            for (int dr = -rad; dr <= rad; dr++) {
                for (int dc = -rad; dc <= rad; dc++) {
                    double px = (col + dc + 0.5) * w.ts, py = (row + dr + 0.8) * w.ts;
                    if (!w.isBlocked(px, py, w.player)) {
                        moveParty(w, px, py);
                        System.out.printf("[DEBUG] teleport to tile %d,%d%n", col + dc, row + dr);
                        return;
                    }
                }
            }
        }
        System.out.println("[DEBUG] teleport: no walkable tile there");
    }

    private static void moveParty(World w, double x, double y) {
        w.player.setPosition(x, y);
        for (Unit u : w.units) {
            if (!u.dead && !u.isPlayer && u.team == Unit.TEAM_PLAYER) {
                u.setPosition(x + (Math.random() - 0.5) * w.ts, y + (Math.random() - 0.5) * w.ts);
                u.target = null;
            }
        }
        w.camera.snapTo(x, y);
    }

    public static void teleportToZone(World w, AdventureMode adv, int z) {
        int[] t = z > 0 ? adv.entrance(z) : new int[]{adv.info().startCol, adv.info().startRow};
        if (t != null) {
            teleport(w, (t[0] + 0.5) * w.ts, (t[1] + 0.5) * w.ts);
        }
    }

    public static void teleportToLair(World w, AdventureMode adv, int z) {
        int[][] boss = adv.info().boss;
        if (z < boss.length && boss[z] != null) {
            teleport(w, (boss[z][0] + 0.5) * w.ts, (boss[z][1] + 6.5) * w.ts);
        }
    }

    /**
     * Next to a special spot (dev tests of the shrines, 4.20.16): "elite", "mini" (a lair or a side gate mini boss) or
     * "boss", optionally ":zone" (1-based, default 1); 2 tiles below the spot, inside its ring.
     */
    public static void teleportToSpot(World w, AdventureMode adv, String spec) {
        String[] p = spec.split(":");
        int z = p.length > 1 ? Integer.parseInt(p[1].trim()) - 1 : 0;
        com.example.app.world.WorldInfo info = adv.info();
        int[] at = null;
        switch (p[0].trim()) {
            case "elite" -> {
                int[][] spots = info.eliteSpotsOf(z);
                at = spots.length > 0 ? spots[0] : null;
            }
            case "boss" -> at = z < info.boss.length ? info.boss[z] : null;
            default -> {
                int seen = 0;
                for (com.example.app.world.WorldInfo.Gate g : info.lairs) {
                    if (g.guard != null && seen++ == z) {
                        at = g.guard;
                    }
                }
            }
        }
        if (at == null) {
            System.out.println("[DEBUG] no " + spec + " spot");
            return;
        }
        System.out.printf("[DEBUG] %s spot at tile %d,%d%n", spec, at[0], at[1]);
        teleport(w, (at[0] + 0.5) * w.ts, (at[1] + 2.5) * w.ts);
    }

    // ------------------------------------------------------------------ bots

    /** Puts a bot shaman next to the player (it appears there if it was far). */
    public static void bringBot(World w, com.example.app.game.bots.BotShaman b) {
        if (w.player == null || b.dead) {
            return;
        }
        double x = w.player.x + w.ts * 1.5, y = w.player.y;
        if (b.unit != null) {
            b.unit.setPosition(x, y);
            for (Unit u : w.units) {
                if (u.bot == b && u != b.unit && !u.dead) {
                    u.setPosition(x + (Math.random() - 0.5) * w.ts * 2, y + (Math.random() - 0.5) * w.ts * 2);
                }
            }
        }
        b.x = x;
        b.y = y;
        System.out.println("[DEBUG] " + b.name + " brought next to the player");
    }

    public static void botLevels(com.example.app.game.bots.BotShaman b, int levels) {
        for (int i = 0; i < levels; i++) {
            b.gainXp((World.xpToNext(b.level) - b.xp) / (1 + 0.10 * b.rank(com.example.app.game.Upgrade.WISDOM)) + 0.01);
        }
    }

    // ------------------------------------------------------------------ screenshots

    public static void screenshot(App gc) {
        AutoPilot ap = gc.getAutoPilot();
        if (ap == null) {
            ap = AutoPilot.live(gc, "idle", shotsDir());
            gc.setAutoPilot(ap);
        }
        ap.requestShot();
    }

    // ------------------------------------------------------------------ external tools

    private static Process tool;
    private static String toolName = "";
    private static final List<String> OUTPUT = new ArrayList<>();
    private static String status = "No tool run yet";

    public static synchronized boolean toolRunning() {
        return tool != null && tool.isAlive();
    }

    public static synchronized List<String> toolOutput() {
        return new ArrayList<>(OUTPUT);
    }

    public static synchronized String toolStatus() {
        return status;
    }

    /** BalanceSim in its own JVM (it changes the species tables it simulates): mode "" is the report. */
    public static void runBalanceSim(String mode, String arg) {
        List<String> cmd = javaCommand("com.example.app.tools.BalanceSim");
        if (!mode.isEmpty()) {
            cmd.add(mode);
        }
        if (arg != null) {
            cmd.add(arg);
        }
        start(cmd, "BalanceSim " + (mode.isEmpty() ? "report" : mode) + (arg != null ? " " + arg : ""), "balancesim-" + (mode.isEmpty() ? "report" : mode) + ".txt");
    }

    /**
     * SampleWorldImage: the default world picture, into debug-out/world.png. A tool of the art module since 5.4.0 (AWT, not in
     * the game): run with its classes (LiveArt.artClasspath, 5.4.5; it could not start in 5.4.0-5.4.4).
     */
    public static void runWorldPicture() {
        String cp = LiveArt.artClasspath();
        if (cp == null) {
            synchronized (DevTools.class) {
                status = "SampleWorldImage: needs the art module built (gradlew run builds it)";
            }
            return;
        }
        List<String> cmd = javaCommand("com.example.app.tools.SampleWorldImage");
        cmd.set(2, cp);
        cmd.add(new File(outDir(), "world.png").getAbsolutePath());
        start(cmd, "SampleWorldImage", "world-picture.txt");
    }

    public static synchronized void stopTool() {
        if (tool != null) {
            tool.destroy();
            status = toolName + ": stopped";
        }
    }

    private static List<String> javaCommand(String mainClass) {
        String java = ProcessHandle.current().info().command().orElse("java");
        List<String> cmd = new ArrayList<>();
        cmd.add(java);
        cmd.add("-cp");
        cmd.add(System.getProperty("java.class.path"));
        cmd.add(mainClass);
        return cmd;
    }

    private static synchronized void start(List<String> cmd, String name, String logFile) {
        if (toolRunning()) {
            return;
        }
        OUTPUT.clear();
        toolName = name;
        status = name + ": running...";
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true).directory(new File(System.getProperty("user.dir")));
            tool = pb.start();
        } catch (Exception e) {
            status = name + ": could not start (" + e.getMessage() + ")";
            return;
        }
        Process p = tool;
        File log = new File(outDir(), logFile);
        Thread t = new Thread(() -> {
            List<String> all = new ArrayList<>();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                    all.add(line);
                    synchronized (DevTools.class) {
                        OUTPUT.add(line);
                        if (OUTPUT.size() > 4000) {
                            OUTPUT.remove(0);
                        }
                    }
                }
                int code = p.waitFor();
                Files.write(log.toPath(), all, StandardCharsets.UTF_8);
                synchronized (DevTools.class) {
                    if (status.endsWith("running...")) {
                        status = name + ": done (exit " + code + "), saved to " + log.getName();
                    }
                }
            } catch (Exception e) {
                synchronized (DevTools.class) {
                    status = name + ": " + e.getMessage();
                }
            }
        }, "dev-tool");
        t.setDaemon(true);
        t.start();
        System.out.println("[DEBUG] started " + name);
    }
}
