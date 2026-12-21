package com.example.app.game;

import com.example.app.utils.FileUtils;
import com.example.app.utils.SafeFile;
import com.example.app.world.WorldInfo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * One adventure save slot: everything kept between runs (camp upgrades, heroes, bosses, waystone, discovered
 * species, explored map) and the run in progress when the player chose "Save and quit".
 * Slots are files in <user home>/.myapp/jeuNerveux/saves/ (slotN.properties + slotN.fog, the explored map);
 * -Djn.saves=<folder> uses another folder. Endless Survival never uses a slot (see {@link Records}).
 * A slot is written with {@link SafeFile}, the save before it kept as slotN.properties.bak; a damaged file is never read
 * as a new game: its backup is loaded instead, and without one the slot is {@link #damaged}.
 */
public final class SaveData {

    public static final int SLOTS = 6;
    /**
     * Balance version: 2 = species ladder (3.2.0), 3 = elite species and one-rung zone gap (3.4.0: the golden elites
     * are gone), 4 = boss copies 3 times the zone's strongest species (3.4.1), 5 = power is sqrt(health) x damage per
     * second, health and damage x1.59 per rung (4.0.0), 6 = camp upgrades x1.5 to x3 per rank, all ranks refunded (4.1.0),
     * 7 = the difficulty ladder: slow steps in a zone, capped packs, stronger specials (4.16.0), 8 = specials retuned on
     * the measured live luck with the boss attacks counted: their tamed copies' stats moved (4.18.0), 9 = elites at most
     * their zone's best species and zones 3-10 tuned to the user's sandbox (zones 1-2): army copies moved (4.20.0),
     * 10 = zones 1-2 tuned for rival bots to clear both in under 2 hours: Rat King and Alpha Fox copies x0.56 (4.20.21),
     * 11 = zones 3-10 x3 a species and Leadership past its 3rd rank cheaper (4.20.55): Leadership ranks stay, the essence paid above the new
     * prices comes back.
     * Older saves get their removed upgrades
     * refunded and their tamed creatures the current species stats.
     */
    public static final int BALANCE = 11;
    /** Last key written, last line of the file: a file cut short between two lines has {@link #ENDS} without it (older saves have neither). */
    private static final String ENDS = " (ends with #end)", END = "#end";

    private static SaveData current;
    private static boolean migrated;
    private static final boolean[] damaged = new boolean[SLOTS + 1];
    private static boolean writeFailed;

    public final int slot;
    public String name;
    public long created, lastPlayed;
    public double playTime;

    public int essence;
    public int totalEssence;
    public final int[] upgrades = new int[Upgrade.values().length];

    // Merchants (3.7.0): gold (kept when the shaman falls), consumables carried, gear ranks
    public double gold;
    public double totalGold;
    /** Consumables carried, or the gear rank bought (index = Item.ordinal). */
    public final int[] items = new int[Item.values().length];
    /** The shaman's armor and staff (4.20.62), kept across deaths and cycles like the gear. */
    public final Equipment equipment = new Equipment();
    /** Gold given back on loading for the army gear removed in 4.20.62 (0 when none; shown once in the log). */
    public int gearRefund;
    /** Seconds of Adventure play on the season calendar (across runs). */
    public double calendar;
    /** Roosts seen (bit = flock) during the season {@link #roostSeason} (absolute season number). */
    public int roostSeen;
    public long roostSeason = -1;

    /** The 3 bot shamans of this save (keys "bot.N.*", see bots.BotShaman; empty until the first Adventure run). */
    public final Properties bots = new Properties();

    // Heroes (permanent in Adventure)
    public final int[] heroKills = new int[AnimalType.count()];
    /** Creatures of each species tamed in this save (bestiary). */
    public final int[] tamed = new int[AnimalType.count()];
    public final boolean[] heroDeployed = new boolean[AnimalType.count()];

    // Fog of war: species known once killed, zones known once entered, the map once seen (fog file)
    public final boolean[] discovered = new boolean[AnimalType.count()];
    public final boolean[] zoneSeen = new boolean[16];
    private FogMap fog;
    /** {@link FogMap#version} of the explored map on the disk (-1: not written yet). */
    private int fogWritten = -1;
    /** Loaded from its backup: the damaged file is put aside by the next save. */
    private boolean fromBackup;

    // Adventure world progress
    public final boolean[] bossDefeated = new boolean[16];
    /** Side gates opened for good (index = gate id), on the world {@link #gatesWorld} (cleared when the world changes). */
    public final boolean[] sideGateOpen = new boolean[64];
    public String gatesWorld = "";
    public int victories;
    public int cycle;               // adventure victories make the next cycle harder
    public int waystone;            // zone the next adventure starts in (entrance of an unlocked zone)
    /** The Ember Dragon fell in the run in progress: the next cycle starts when that run ends. */
    public boolean cycleWon;

    // Stats
    public int runs;
    public int totalKills;
    /** The shaman's level and xp at the end of the last run: a death keeps them (4.14.0); a new cycle starts at 1. */
    public int level = 1;
    public double xp;

    /** Run kept by "Save and quit" (null when no run is in progress). */
    public RunState run;

    /** A run in progress: where the shaman stands and what the run has gathered so far. */
    public static final class RunState {
        public double x, y, hpRatio = 1;
        public int level = 1;
        public double xp, essence;
        public double time;
        public int kills, captures, maxArmy, bossesKilled, heroesUnlocked;
        /** Seconds before each zone's defeated boss comes back (0 = there). */
        public final double[] respawn = new double[16];
        /** Seconds before each side gate's mini boss comes back (index = gate id). */
        public final double[] guardRespawn = new double[64];
        /** Seconds before each elite spot's elite comes back (4.17.0; index = the spot's place in the world's list). */
        public final double[] eliteRespawn = new double[64];
        /** Seconds before the Ashborn Phoenix comes back (0 = alive) and the islet it was last on. */
        public double phoenixRespawn;
        public int phoenixIslet = -1;
        public final List<Minion> minions = new ArrayList<>();
    }

    /** A tamed creature of a saved run. */
    public record Minion(AnimalType type, boolean elite, double size, double baseHp, double baseDmg,
                         double atkInterval, double speed, double hpRatio) {
        /** A creature with the current stats of its species (saves made before the species ladder). */
        static Minion of(AnimalType t, double hpRatio) {
            return new Minion(t, false, t.tamedSize(), t.tamedHp, t.tamedDmg, t.atk, t.speed, hpRatio);
        }
    }

    private SaveData(int slot) {
        this.slot = slot;
        this.name = "Save " + slot;
    }

    // ------------------------------------------------------------------ SLOTS

    /** The selected slot; selects the last used one (or creates slot 1) when none is selected yet. */
    public static SaveData get() {
        if (current == null) {
            int last = Records.get().lastSlot;
            SaveData s = last >= 1 && last <= SLOTS ? peek(last) : null;
            for (int i = 1; s == null && i <= SLOTS; i++) {
                s = peek(i);
            }
            for (int i = 1; s == null && i <= SLOTS; i++) {
                s = damaged[i] ? null : create(i);
            }
            current = s != null ? s : create(1);
        }
        return current;
    }

    /** The selected slot, or null. */
    public static SaveData current() {
        return current;
    }

    /** Make a slot the current one (null if it does not exist). */
    public static SaveData select(int slot) {
        SaveData s = peek(slot);
        if (s != null) {
            current = s;
            Records r = Records.get();
            r.lastSlot = slot;
            r.save();
        }
        return s;
    }

    /** Start a new save in a slot (replacing what was there) and select it. */
    public static SaveData create(int slot) {
        delete(slot);
        SaveData s = new SaveData(slot);
        s.created = System.currentTimeMillis();
        s.lastPlayed = s.created;
        s.save();
        current = s;
        Records r = Records.get();
        r.lastSlot = slot;
        r.save();
        return s;
    }

    /** Read a slot without selecting it: its file, else its backup. Null when empty or {@link #damaged}. */
    public static SaveData peek(int slot) {
        damaged[slot] = false;
        for (String ending : new String[]{"", SafeFile.NEW, SafeFile.BACKUP}) {
            try {
                Path p = file(slot, ".properties" + ending);
                if (!Files.exists(p)) {
                    continue;
                }
                SaveData s = load(slot, p);
                s.fromBackup = !ending.isEmpty();
                if (s.fromBackup) {
                    System.out.println("[SAVE] slot " + slot + " read from " + p.getFileName());
                }
                damaged[slot] = false;
                return s;
            } catch (IOException | RuntimeException e) {
                damaged[slot] = true;
                System.err.println("Could not read save " + slot + ending + ": " + e);
            }
        }
        return null;
    }

    /** The slot holds a save that cannot be read, nor its backup (as of the last {@link #peek}): not an empty slot. */
    public static boolean damaged(int slot) {
        return damaged[slot];
    }

    /** The last save could not be written (disk full, folder locked): the game tells the player. */
    public static boolean writeFailed() {
        return writeFailed;
    }

    /** Delete a slot, its backup and its explored map (cannot be undone). A damaged save is put aside, not deleted. */
    public static void delete(int slot) {
        try {
            if (damaged[slot]) {
                putAside(slot);
            }
            // The backup first: alone, it would bring the save back
            for (String file : new String[]{".properties" + SafeFile.BACKUP, ".properties" + SafeFile.NEW, ".properties", ".fog", ".fog" + SafeFile.NEW}) {
                Files.deleteIfExists(file(slot, file));
            }
            damaged[slot] = false;
        } catch (IOException e) {
            System.err.println("Could not delete save " + slot + ": " + e);
        }
        if (current != null && current.slot == slot) {
            current = null;
        }
    }

    /** Folder holding the slots (and the records). */
    public static Path dir() throws IOException {
        String override = System.getProperty("jn.saves");
        Path dir = override != null ? Path.of(override) : FileUtils.getUserGameDir("saves");
        Files.createDirectories(dir);
        if (override == null && !migrated) {
            migrated = true;
            migrateLegacy(dir);
        }
        return dir;
    }

    private static Path file(int slot, String ext) throws IOException {
        return dir().resolve("slot" + slot + ext);
    }

    /** The slot's unreadable file is kept as slotN.properties.damaged, for whoever wants to look at it. */
    private static void putAside(int slot) throws IOException {
        Path p = file(slot, ".properties");
        if (Files.exists(p)) {
            Files.move(p, SafeFile.beside(p, ".damaged"), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Saves from before 3.1 were one file: it becomes slot 1 (its Endless records go to the records file). */
    private static void migrateLegacy(Path dir) {
        try {
            Path legacy = FileUtils.getUserGameDir().resolve("save.properties");
            Path slot1 = dir.resolve("slot1.properties");
            if (!Files.exists(legacy) || Files.exists(slot1)) {
                return;
            }
            Properties props = read(legacy);
            Files.copy(legacy, slot1);
            SaveData s = load(1, slot1);
            for (AnimalType t : AnimalType.values()) {
                if (s.heroKills[t.ordinal()] > 0) {
                    s.discovered[t.ordinal()] = true;
                }
            }
            for (int z = 0; z < s.bossDefeated.length; z++) {
                if (s.bossDefeated[z]) {
                    s.zoneSeen[z] = true;
                    s.zoneSeen[Math.min(s.zoneSeen.length - 1, z + 1)] = true;
                    AnimalType boss = AdventureLayout.BOSSES[Math.min(AdventureLayout.BOSSES.length - 1, z)];
                    s.discovered[boss.ordinal()] = true;
                }
            }
            s.zoneSeen[0] = true;
            s.created = System.currentTimeMillis();
            s.lastPlayed = s.created;
            s.save();
            Records r = Records.get();
            r.endlessBestScore = Math.max(r.endlessBestScore, intOf(props, "endless.bestScore"));
            r.endlessBestWave = Math.max(r.endlessBestWave, intOf(props, "endless.bestWave"));
            r.lastSlot = 1;
            r.save();
            Files.move(legacy, legacy.resolveSibling("save.properties.old"), StandardCopyOption.REPLACE_EXISTING);
            System.out.println("[SAVE] old save moved to slot 1");
        } catch (Exception e) {
            System.err.println("Could not move the old save to slot 1: " + e);
        }
    }

    // ------------------------------------------------------------------ CAMP

    public int rank(Upgrade u) {
        return upgrades[u.ordinal()];
    }

    public boolean canBuy(Upgrade u) {
        int r = rank(u);
        return r < u.maxRank && essence >= u.cost(r);
    }

    public boolean buy(Upgrade u) {
        if (!canBuy(u)) {
            return false;
        }
        essence -= u.cost(rank(u));
        upgrades[u.ordinal()]++;
        save();
        return true;
    }

    // ------------------------------------------------------------------ MERCHANTS

    /** Consumables carried, or gear rank. */
    public int count(Item it) {
        return items[it.ordinal()];
    }

    /** Price of the next one of an item. */
    public int price(Item it) {
        return it.price(it.isGear() ? count(it) : 0);
    }

    /** True if the item can be bought now (room left, enough gold; a Roost Chart once a season). */
    public boolean canBuy(Item it) {
        boolean room = it.kind == Item.Kind.INSTANT ? roostSeen != Merchants.ALL_SEEN : count(it) < it.max;
        return room && gold >= price(it);
    }

    /** Pay for an item: a consumable or a gear rank is added (an instant item is applied by the caller). */
    public boolean buy(Item it) {
        if (!canBuy(it)) {
            return false;
        }
        gold -= price(it);
        if (it.kind != Item.Kind.INSTANT) {
            items[it.ordinal()]++;
        }
        save();
        return true;
    }

    /** Furthest zone reachable: every boss before it is defeated (waystones up to it are open). */
    public int furthestZone(int zones) {
        int z = 0;
        while (z < zones - 1 && z < bossDefeated.length && bossDefeated[z]) {
            z++;
        }
        return z;
    }

    /** Waystone the next adventure starts at (clamped to the unlocked ones). */
    public int startZone(int zones) {
        return Math.max(0, Math.min(waystone, furthestZone(zones)));
    }

    public int discoveredCount() {
        int n = 0;
        for (boolean d : discovered) {
            if (d) {
                n++;
            }
        }
        return n;
    }

    public int bossesDefeated() {
        int n = 0;
        for (boolean b : bossDefeated) {
            if (b) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ FOG OF WAR

    /** Explored map of this save on `world` (loaded once; a different world starts a new fog). */
    /** Debug mode (5.4.7): the explored map moved to a new island (written by the next save). */
    public void replaceFog(FogMap f) {
        fog = f;
        fogWritten = -1;
    }

    public FogMap fog(WorldInfo world) {
        if (fog != null && fog.worldId.equals(world.layoutHash)) {
            return fog;
        }
        fog = null;
        fogWritten = -1;
        try {
            Path p = file(slot, ".fog");
            if (Files.exists(p)) {
                fog = FogMap.decode(Files.readAllBytes(p), world.cols, world.rows, world.layoutHash);
                if (fog == null) {
                    System.err.println("The explored map of save " + slot + " is another world's or damaged: it starts again");
                }
            }
        } catch (IOException e) {
            System.err.println("Could not read the explored map: " + e);
        }
        if (fog == null) {
            fog = new FogMap(world.cols, world.rows, world.layoutHash);
        }
        return fog;
    }

    // ------------------------------------------------------------------ FILE

    /** A save's keys; an IOException if the file is empty, cut short or full of zeros (a power cut while it was written). */
    private static Properties read(Path p) throws IOException {
        List<String> lines = Files.readAllLines(p, StandardCharsets.ISO_8859_1);
        if (!lines.isEmpty() && lines.get(0).endsWith(ENDS) && !lines.get(lines.size() - 1).equals(END)) {
            throw new IOException(p.getFileName() + " is cut short");
        }
        return SafeFile.read(p);
    }

    private static SaveData load(int slot, Path p) throws IOException {
        Properties props = read(p);
        SaveData d = new SaveData(slot);
        d.name = props.getProperty("name", d.name);
        d.created = longOf(props, "created");
        d.lastPlayed = longOf(props, "lastPlayed");
        d.playTime = doubleOf(props, "playTime");
        d.essence = intOf(props, "essence");
        d.totalEssence = intOf(props, "totalEssence");
        for (String k : props.stringPropertyNames()) {
            if (k.startsWith("bot.") || k.startsWith("bots.")) {
                d.bots.setProperty(k, props.getProperty(k));
            }
        }
        for (Upgrade u : Upgrade.values()) {
            d.upgrades[u.ordinal()] = Math.min(u.maxRank, intOf(props, "upgrade." + u.name()));
        }
        boolean oldBalance = intOf(props, "balance") < BALANCE;
        if (oldBalance) {
            // 3.2.0: the Strength and Pack Bond upgrades are gone, their Spirit Essence comes back
            int refund = refund(intOf(props, "upgrade.STRENGTH"), 25, 1.21) + refund(intOf(props, "upgrade.PACK_BOND"), 30, 1.21);
            d.essence += refund;
            if (refund > 0) {
                System.out.println("[SAVE] slot " + slot + ": Strength and Pack Bond refunded, +" + refund + " essence");
            }
        }
        if (intOf(props, "balance") < 6) {
            // 4.1.0: camp upgrades cost x1.5 to x3 per rank: every rank bought at the old prices is refunded and reset
            long back = 0;
            for (Upgrade u : Upgrade.values()) {
                int rank = intOf(props, "upgrade." + u.name());
                double[] old = OLD_PRICES[u.ordinal()];
                back += refund(rank, (int) old[0], old[1]);
                d.upgrades[u.ordinal()] = 0;
            }
            d.essence = (int) Math.min(Integer.MAX_VALUE, d.essence + back);
            if (back > 0) {
                System.out.println("[SAVE] slot " + slot + ": camp upgrades reset to the 4.1.0 prices, +" + back + " essence");
            }
        }
        if (intOf(props, "balance") >= 6 && intOf(props, "balance") < 11) {
            // 4.20.55: Leadership past its 3rd rank is cheaper; the ranks stay (a reset could have cut the army), the difference comes back
            int ranks = d.upgrades[Upgrade.LEADERSHIP.ordinal()];
            long back = 0;
            for (int r = 0; r < ranks; r++) {
                back += Math.max(0, Upgrade.LEADERSHIP.oldCost(r) - Upgrade.LEADERSHIP.cost(r));
            }
            d.essence = (int) Math.min(Integer.MAX_VALUE, d.essence + back);
            if (back > 0) {
                System.out.println("[SAVE] slot " + slot + ": Leadership at the 4.20.55 prices, +" + back + " essence");
            }
        }
        Map<String, AnimalType> byName = new HashMap<>();
        for (AnimalType t : AnimalType.values()) {
            byName.put(t.name(), t);
            d.heroKills[t.ordinal()] = intOf(props, "hero.kills." + t.name());
            d.tamed[t.ordinal()] = intOf(props, "tamed." + t.name());
            d.heroDeployed[t.ordinal()] = "true".equals(props.getProperty("hero.deployed." + t.name()));
        }
        for (String id : props.getProperty("discovered", "").split(",")) {
            AnimalType t = byName.get(id.trim().toUpperCase(Locale.ROOT));
            if (t != null) {
                d.discovered[t.ordinal()] = true;
            }
        }
        for (String z : props.getProperty("zonesSeen", "").split(",")) {
            try {
                int i = Integer.parseInt(z.trim());
                if (i >= 0 && i < d.zoneSeen.length) {
                    d.zoneSeen[i] = true;
                }
            } catch (NumberFormatException ignored) {
                // empty list
            }
        }
        for (int i = 0; i < d.bossDefeated.length; i++) {
            d.bossDefeated[i] = "true".equals(props.getProperty("boss." + i));
        }
        for (int i = 0; i < d.sideGateOpen.length; i++) {
            d.sideGateOpen[i] = "true".equals(props.getProperty("gate." + i));
        }
        d.gatesWorld = props.getProperty("gates.world", "");
        d.gold = doubleOf(props, "gold");
        d.totalGold = doubleOf(props, "totalGold");
        d.calendar = doubleOf(props, "calendar");
        d.roostSeen = intOf(props, "roosts.seen");
        d.roostSeason = props.getProperty("roosts.season") == null ? -1 : longOf(props, "roosts.season");
        for (Item it : Item.values()) {
            d.items[it.ordinal()] = Math.max(0, Math.min(it.max, intOf(props, (it.isGear() ? "item." : "inv.") + it.name())));
        }
        d.equipment.load(props, "gear.");
        // 4.20.62: War Paint, Bark Hide and Shaman's Mantle left the shop; their ranks are paid back once (the keys are not saved again)
        for (int i = 0; i < Item.OLD_GEAR.length; i++) {
            int ranks = Math.max(0, Math.min(Item.OLD_GEAR_MAX[i], intOf(props, "item." + Item.OLD_GEAR[i])));
            d.gearRefund += Item.oldGearRefund(ranks);
        }
        if (d.gearRefund > 0) {
            d.gold += d.gearRefund;
            System.out.printf("[SHOP] the army gear left the shop: %d gold given back%n", d.gearRefund);
        }
        d.victories = intOf(props, "victories");
        d.cycle = intOf(props, "cycle");
        d.waystone = intOf(props, "waystone");
        d.cycleWon = "true".equals(props.getProperty("cycleWon"));
        d.runs = intOf(props, "runs");
        d.totalKills = intOf(props, "totalKills");
        d.level = Math.max(1, intOf(props, "level"));
        d.xp = Math.max(0, doubleOf(props, "xp"));
        if ("true".equals(props.getProperty("run")) && props.getProperty("run.x") != null && props.getProperty("run.y") != null) {
            RunState r = new RunState();
            r.x = doubleOf(props, "run.x");
            r.y = doubleOf(props, "run.y");
            r.hpRatio = doubleOf(props, "run.hp");
            r.level = Math.max(1, intOf(props, "run.level"));
            r.xp = doubleOf(props, "run.xp");
            r.essence = doubleOf(props, "run.essence");
            r.time = doubleOf(props, "run.time");
            r.kills = intOf(props, "run.kills");
            r.captures = intOf(props, "run.captures");
            r.maxArmy = intOf(props, "run.maxArmy");
            r.bossesKilled = intOf(props, "run.bossesKilled");
            r.heroesUnlocked = intOf(props, "run.heroesUnlocked");
            for (int z = 0; z < r.respawn.length; z++) {
                r.respawn[z] = doubleOf(props, "run.respawn." + z);
            }
            for (int g = 0; g < r.guardRespawn.length; g++) {
                r.guardRespawn[g] = doubleOf(props, "run.guard." + g);
            }
            for (int s = 0; s < r.eliteRespawn.length; s++) {
                r.eliteRespawn[s] = doubleOf(props, "run.elite." + s);
            }
            r.phoenixRespawn = doubleOf(props, "run.phoenix");
            r.phoenixIslet = props.getProperty("run.phoenixIslet") == null ? -1 : intOf(props, "run.phoenixIslet");
            int n = intOf(props, "run.minions");
            for (int i = 0; i < n; i++) {
                String[] f = props.getProperty("run.minion." + i, "").split(";");
                AnimalType t = f.length == 8 ? byName.get(f[0]) : null;
                if (t == null) {
                    continue;
                }
                try {
                    boolean elite = "1".equals(f[1]);
                    double hpRatio = Double.parseDouble(f[7]);
                    r.minions.add(oldBalance ? Minion.of(t, hpRatio)
                            : new Minion(t, elite, Double.parseDouble(f[2]), Double.parseDouble(f[3]),
                            Double.parseDouble(f[4]), Double.parseDouble(f[5]), Double.parseDouble(f[6]), hpRatio));
                } catch (NumberFormatException ignored) {
                    // damaged line: that creature is lost
                }
            }
            d.run = r;
        }
        return d;
    }

    /** {base cost, growth} of every upgrade before 4.1.0, in Upgrade order (refunded by saves of balance < 6). */
    private static final double[][] OLD_PRICES = {
            {25, 1.21}, {40, 1.26}, {60, 1.70}, {30, 1.60}, {40, 1.70}, {50, 1.70}, {40, 1.60}, {30, 1.50}, {150, 1}, {300, 1}};

    /** Spirit Essence spent on `rank` ranks of a removed upgrade (cost = base x growth^rank). */
    private static int refund(int rank, int base, double growth) {
        int sum = 0;
        for (int r = 0; r < rank; r++) {
            sum += (int) Math.round(base * Math.pow(growth, r));
        }
        return sum;
    }

    private static int intOf(Properties props, String key) {
        try {
            return Integer.parseInt(props.getProperty(key, "0").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static long longOf(Properties props, String key) {
        try {
            return Long.parseLong(props.getProperty(key, "0").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static double doubleOf(Properties props, String key) {
        try {
            return Double.parseDouble(props.getProperty(key, "0").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Writes the slot. False if it could not be written: the save before stays as it was (see {@link #writeFailed}). */
    public boolean save() {
        Properties props = properties();
        try {
            if (fromBackup) {
                putAside(slot);
                fromBackup = false;
            }
            SafeFile.write(file(slot, ".properties"), true, out -> {
                props.store(out, "JeuNerveux adventure save " + slot + ENDS);
                out.write((END + "\n").getBytes(StandardCharsets.ISO_8859_1));
            });
            if (fog != null && fog.version() != fogWritten) {
                SafeFile.write(file(slot, ".fog"), false, out -> out.write(fog.encode()));
                fogWritten = fog.version();
            }
            writeFailed = false;
        } catch (IOException | RuntimeException e) {
            writeFailed = true;
            System.err.println("Could not write save " + slot + ": " + e);
        }
        return !writeFailed;
    }

    private Properties properties() {
        Properties props = new Properties();
        props.setProperty("name", name);
        props.setProperty("created", String.valueOf(created));
        props.setProperty("lastPlayed", String.valueOf(lastPlayed));
        props.setProperty("playTime", String.valueOf(Math.round(playTime)));
        props.setProperty("balance", String.valueOf(BALANCE));
        props.setProperty("essence", String.valueOf(essence));
        props.setProperty("totalEssence", String.valueOf(totalEssence));
        for (Upgrade u : Upgrade.values()) {
            props.setProperty("upgrade." + u.name(), String.valueOf(upgrades[u.ordinal()]));
        }
        StringBuilder disc = new StringBuilder();
        for (AnimalType t : AnimalType.values()) {
            if (heroKills[t.ordinal()] > 0) {
                props.setProperty("hero.kills." + t.name(), String.valueOf(heroKills[t.ordinal()]));
            }
            if (tamed[t.ordinal()] > 0) {
                props.setProperty("tamed." + t.name(), String.valueOf(tamed[t.ordinal()]));
            }
            if (heroDeployed[t.ordinal()]) {
                props.setProperty("hero.deployed." + t.name(), "true");
            }
            if (discovered[t.ordinal()]) {
                disc.append(disc.isEmpty() ? "" : ",").append(t.name());
            }
        }
        props.setProperty("discovered", disc.toString());
        StringBuilder seen = new StringBuilder();
        for (int z = 0; z < zoneSeen.length; z++) {
            if (zoneSeen[z]) {
                seen.append(seen.isEmpty() ? "" : ",").append(z);
            }
        }
        props.setProperty("zonesSeen", seen.toString());
        for (int i = 0; i < bossDefeated.length; i++) {
            props.setProperty("boss." + i, String.valueOf(bossDefeated[i]));
        }
        for (int i = 0; i < sideGateOpen.length; i++) {
            if (sideGateOpen[i]) {
                props.setProperty("gate." + i, "true");
            }
        }
        if (!gatesWorld.isEmpty()) {
            props.setProperty("gates.world", gatesWorld);
        }
        props.setProperty("gold", String.valueOf(Math.floor(gold)));
        props.setProperty("totalGold", String.valueOf(Math.round(totalGold)));
        props.setProperty("calendar", String.valueOf(Math.round(calendar)));
        props.setProperty("roosts.seen", String.valueOf(roostSeen));
        props.setProperty("roosts.season", String.valueOf(roostSeason));
        for (Item it : Item.values()) {
            if (items[it.ordinal()] > 0) {
                props.setProperty((it.isGear() ? "item." : "inv.") + it.name(), String.valueOf(items[it.ordinal()]));
            }
        }
        equipment.save(props, "gear.");
        props.setProperty("victories", String.valueOf(victories));
        props.setProperty("cycle", String.valueOf(cycle));
        props.setProperty("waystone", String.valueOf(waystone));
        if (cycleWon) {
            props.setProperty("cycleWon", "true");
        }
        props.setProperty("runs", String.valueOf(runs));
        props.setProperty("totalKills", String.valueOf(totalKills));
        props.setProperty("level", String.valueOf(level));
        props.setProperty("xp", String.valueOf(xp));
        if (run != null) {
            RunState r = run;
            props.setProperty("run", "true");
            props.setProperty("run.x", String.valueOf(r.x));
            props.setProperty("run.y", String.valueOf(r.y));
            props.setProperty("run.hp", String.valueOf(r.hpRatio));
            props.setProperty("run.level", String.valueOf(r.level));
            props.setProperty("run.xp", String.valueOf(r.xp));
            props.setProperty("run.essence", String.valueOf(r.essence));
            props.setProperty("run.time", String.valueOf(r.time));
            props.setProperty("run.kills", String.valueOf(r.kills));
            props.setProperty("run.captures", String.valueOf(r.captures));
            props.setProperty("run.maxArmy", String.valueOf(r.maxArmy));
            props.setProperty("run.bossesKilled", String.valueOf(r.bossesKilled));
            props.setProperty("run.heroesUnlocked", String.valueOf(r.heroesUnlocked));
            for (int z = 0; z < r.respawn.length; z++) {
                if (r.respawn[z] > 0) {
                    props.setProperty("run.respawn." + z, String.valueOf(Math.round(r.respawn[z])));
                }
            }
            for (int g = 0; g < r.guardRespawn.length; g++) {
                if (r.guardRespawn[g] > 0) {
                    props.setProperty("run.guard." + g, String.valueOf(Math.round(r.guardRespawn[g])));
                }
            }
            for (int s = 0; s < r.eliteRespawn.length; s++) {
                if (r.eliteRespawn[s] > 0) {
                    props.setProperty("run.elite." + s, String.valueOf(Math.round(r.eliteRespawn[s])));
                }
            }
            if (r.phoenixRespawn > 0) {
                props.setProperty("run.phoenix", String.valueOf(Math.round(r.phoenixRespawn)));
            }
            props.setProperty("run.phoenixIslet", String.valueOf(r.phoenixIslet));
            props.setProperty("run.minions", String.valueOf(r.minions.size()));
            for (int i = 0; i < r.minions.size(); i++) {
                Minion m = r.minions.get(i);
                props.setProperty("run.minion." + i, String.join(";", m.type().name(), m.elite() ? "1" : "0",
                        String.valueOf(m.size()), String.valueOf(m.baseHp()), String.valueOf(m.baseDmg()),
                        String.valueOf(m.atkInterval()), String.valueOf(m.speed()), String.valueOf(m.hpRatio())));
            }
        }
        for (String k : bots.stringPropertyNames()) {
            props.setProperty(k, bots.getProperty(k));
        }
        return props;
    }
}
