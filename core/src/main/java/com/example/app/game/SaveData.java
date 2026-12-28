package com.example.app.game;

import com.example.app.game.bots.BotShaman;
import com.example.app.utils.FileUtils;
import com.example.app.utils.GameVersion;
import com.example.app.utils.SafeFile;
import com.example.app.world.WorldInfo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * One adventure save slot: everything kept between runs (camp upgrades, heroes, bosses, waystone, discovered
 * species, explored map) and the run in progress when the player chose "Save and quit".
 * Slots are files in <user home>/.myapp/theDarkCultsHope/saves/ (slotN.properties + slotN.fog, the explored map);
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
     * prices comes back, 12 = army copies of mini bosses and bosses weaker than their zone's strongest species.
     * Older saves get their removed upgrades
     * refunded and their tamed creatures the current species stats.
     */
    public static final int BALANCE = 12;
    /** Last key written, last line of the file: a file cut short between two lines has {@link #ENDS} without it (older saves have neither). */
    private static final String ENDS = " (ends with #end)", END = "#end";

    private static SaveData current;
    private static final boolean[] damaged = new boolean[SLOTS + 1];
    private static volatile boolean writeFailed;
    /** The save being written beside the game ({@link #saveSoon}), or the last one. */
    private static Future<?> writing;
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "save-writer");
        t.setDaemon(true);
        return t;
    });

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
    /** The shaman's class and its training, kept across deaths and cycles. */
    public final Build build = new Build();
    /** Gold given back on loading for the army gear removed in 4.20.62 (0 when none; shown once in the log). */
    public int gearRefund;
    /** Seconds of Adventure play on the season calendar (across runs). */
    public double calendar;
    /** The player was told what a potion is, at the first one. */
    public boolean toldOfPotions;
    /** Roosts seen (bit = flock) during the season {@link #roostSeason} (absolute season number). */
    public int roostSeen;
    public long roostSeason = -1;

    /** The 3 bot shamans of this save (keys "bot.N.*", see bots.BotShaman; empty until the first Adventure run). */
    public final Properties bots = new Properties();

    // Heroes (permanent in Adventure)
    public final double[] heroKills = new double[AnimalType.count()];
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
    /**
     * Gates opened for good, by gate id: the gate to zone z + 1 is z, the side gates and the lairs come after. Those after are of the world
     * {@link #gatesWorld} only. A lair opens nothing: true once its mini boss fell.
     */
    public final boolean[] gateOpen = new boolean[64];
    /** The calendar when the shadow began to spread over each zone (see DarkPath); -1: never. */
    public final double[] darkSince = never(Progression.ZONES);
    /** What the player holds of the key of each gate ({@link GateKeys}), by gate id: 1 a whole key. */
    public final double[] keys = new double[64];
    public String gatesWorld = "";
    public int victories;
    public final QuestLog quests = new QuestLog();
    /** What the people of the village remember of this shaman, a word each. */
    public final Set<String> remembered = new TreeSet<>();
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
        public double kills;
        public int captures, maxArmy, bossesKilled, heroesUnlocked;
        /** Seconds before each zone's defeated boss comes back (0 = there). */
        public final double[] respawn = new double[16];
        /** Seconds before each side gate's mini boss comes back (index = gate id). */
        public final double[] guardRespawn = new double[64];
        /** Seconds before each elite spot's elite comes back (4.17.0; index = the spot's place in the world's list). */
        public final double[] eliteRespawn = new double[64];
        /** Seconds before the Ashborn Phoenix comes back (0 = alive) and the islet it was last on. */
        public double phoenixRespawn;
        public int phoenixIslet = -1;
        /** Seconds before each ability is ready, seconds of incense left, sure tames left of the Taming Bell. */
        public final double[] cooldown = new double[Abilities.COUNT];
        /** Seconds before the class's power is ready. */
        public double powerRecharge;
        public double calm;
        public int sureTames;
        /** Alliances, contracts, wars and grudges ({@link com.example.app.game.bots.Diplomacy#save}). */
        public final Properties pacts = new Properties();
        public final List<Minion> minions = new ArrayList<>();
    }

    /** A tamed creature of a saved run. */
    public record Minion(AnimalType type, boolean elite, double size, double toughness, double force,
                         double atkInterval, double speed, double hpRatio) {
        /** A creature with the current stats of its species (saves made before the species ladder). */
        static Minion of(AnimalType t, double hpRatio) {
            return new Minion(t, false, t.tamedSize(), t.tamedToughness, t.tamedForce, t.atk, t.speed, hpRatio);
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
        finishWriting();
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

    /** A file beside the saves, the records or the achievements, was written or could not be: told as for a save. */
    static void wrote(boolean isDone) {
        writeFailed = !isDone;
    }

    /** Delete a slot, its backup and its explored map (cannot be undone). A damaged save is put aside, not deleted. */
    public static void delete(int slot) {
        finishWriting();
        try {
            if (damaged[slot]) {
                putAside(slot);
            }
            // The backup first: alone, it would bring the save back
            for (String file : new String[]{".properties" + SafeFile.BACKUP, ".properties" + SafeFile.NEW, ".properties", ".fog",
                    ".fog" + SafeFile.NEW}) {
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

    /** The player beat the boss of that zone and the gate it kept is open: the waystone behind it is theirs. */
    public boolean passed(int zone) {
        return zone < bossDefeated.length && bossDefeated[zone] && gateOpen[zone];
    }

    /** Another island: its side gates are shut and the keys of the old one open nothing. The gates between the zones stay as they are. */
    public void onNewIsland(String world) {
        Arrays.fill(gateOpen, Progression.ZONES - 1, gateOpen.length, false);
        Arrays.fill(keys, 0);
        for (String key : bots.stringPropertyNames()) {
            if (key.endsWith(".keys")) {
                bots.setProperty(key, "");
            }
        }
        gatesWorld = world;
        if (run != null) {
            Arrays.fill(run.guardRespawn, 0);
            Arrays.fill(run.eliteRespawn, 0);
        }
    }

    /** Furthest zone reachable: every zone before it is passed (waystones up to it are open). */
    public int furthestZone(int zones) {
        int z = 0;
        while (z < zones - 1 && passed(z)) {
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

    /** Debug mode: the explored map moved to a new island (written by the next save). */
    public void replaceFog(FogMap f) {
        finishWriting();
        fog = f;
        fogWritten = -1;
    }

    /** Explored map of this save on `world` (loaded once; a different world starts a new fog). */
    public FogMap fog(WorldInfo world) {
        if (fog != null && fog.worldId.equals(world.layoutHash)) {
            return fog;
        }
        finishWriting();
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
        d.readProfile(props);
        d.readUpgrades(props);
        d.readSpecies(props);
        d.readWorld(props);
        d.readShop(props);
        if ("true".equals(props.getProperty("run")) && props.getProperty("run.x") != null && props.getProperty("run.y") != null) {
            d.run = readRun(props);
        }
        return d;
    }

    private void readProfile(Properties props) {
        name = props.getProperty("name", name);
        created = longOf(props, "created");
        lastPlayed = longOf(props, "lastPlayed");
        playTime = doubleOf(props, "playTime");
        victories = intOf(props, "victories");
        Arrays.stream(props.getProperty("story.remembered", "").split(" ")).filter(word -> !word.isEmpty()).forEach(remembered::add);
        cycle = intOf(props, "cycle");
        waystone = intOf(props, "waystone");
        cycleWon = "true".equals(props.getProperty("cycleWon"));
        runs = intOf(props, "runs");
        totalKills = intOf(props, "totalKills");
        level = Math.max(1, intOf(props, "level"));
        xp = Math.max(0, doubleOf(props, "xp"));
        for (String k : props.stringPropertyNames()) {
            if (k.startsWith("bot.") || k.startsWith("bots.")) {
                bots.setProperty(k, props.getProperty(k));
            }
        }
    }

    /** Spirit Essence and the camp's ranks; what older versions sold at other prices is paid back. */
    private void readUpgrades(Properties props) {
        essence = intOf(props, "essence");
        totalEssence = intOf(props, "totalEssence");
        for (Upgrade u : Upgrade.values()) {
            upgrades[u.ordinal()] = Math.min(u.maxRank, intOf(props, "upgrade." + u.name()));
        }
        int version = intOf(props, "balance");
        if (version < BALANCE) {
            // 3.2.0: the Strength and Pack Bond upgrades are gone, their Spirit Essence comes back
            int back = refund(intOf(props, "upgrade.STRENGTH"), 25, 1.21) + refund(intOf(props, "upgrade.PACK_BOND"), 30, 1.21);
            essence += back;
            refundLog(back, "Strength and Pack Bond refunded");
        }
        if (version < 6) {
            // 4.1.0: camp upgrades cost x1.5 to x3 per rank: every rank bought at the old prices is refunded and reset
            long back = 0;
            for (Upgrade u : Upgrade.values()) {
                double[] old = OLD_PRICES[u.ordinal()];
                back += refund(intOf(props, "upgrade." + u.name()), (int) old[0], old[1]);
                upgrades[u.ordinal()] = 0;
            }
            essence = (int) Math.min(Integer.MAX_VALUE, essence + back);
            refundLog(back, "camp upgrades reset to the 4.1.0 prices");
        } else if (version < 11) {
            // 4.20.55: Leadership past its 3rd rank is cheaper; the ranks stay (a reset could have cut the army), the difference comes back
            long back = 0;
            for (int r = 0; r < upgrades[Upgrade.LEADERSHIP.ordinal()]; r++) {
                back += Math.max(0, Upgrade.LEADERSHIP.oldCost(r) - Upgrade.LEADERSHIP.cost(r));
            }
            essence = (int) Math.min(Integer.MAX_VALUE, essence + back);
            refundLog(back, "Leadership at the 4.20.55 prices");
        }
    }

    private void refundLog(long back, String why) {
        if (back > 0) {
            System.out.println("[SAVE] slot " + slot + ": " + why + ", +" + back + " essence");
        }
    }

    private void readSpecies(Properties props) {
        for (AnimalType t : AnimalType.values()) {
            heroKills[t.ordinal()] = doubleOf(props, "hero.kills." + t.name());
            tamed[t.ordinal()] = intOf(props, "tamed." + t.name());
            heroDeployed[t.ordinal()] = "true".equals(props.getProperty("hero.deployed." + t.name()));
        }
        for (String id : props.getProperty("discovered", "").split(",")) {
            AnimalType t = species(id.trim().toUpperCase(Locale.ROOT));
            if (t != null) {
                discovered[t.ordinal()] = true;
            }
        }
    }

    /** The species of that name in the saves, null when it no longer exists. */
    private static AnimalType species(String name) {
        for (AnimalType t : AnimalType.values()) {
            if (t.name().equals(name)) {
                return t;
            }
        }
        return null;
    }

    private void readWorld(Properties props) {
        for (String z : props.getProperty("zonesSeen", "").split(",")) {
            try {
                int i = Integer.parseInt(z.trim());
                if (i >= 0 && i < zoneSeen.length) {
                    zoneSeen[i] = true;
                }
            } catch (NumberFormatException ignored) {
                // empty list
            }
        }
        for (int i = 0; i < bossDefeated.length; i++) {
            bossDefeated[i] = "true".equals(props.getProperty("boss." + i));
        }
        for (int i = 0; i < gateOpen.length; i++) {
            gateOpen[i] = "true".equals(props.getProperty("gate." + i));
        }
        for (int z = 0; z < darkSince.length; z++) {
            darkSince[z] = props.getProperty("dark." + z) == null ? -1 : doubleOf(props, "dark." + z);
        }
        String held = props.getProperty("keys");
        if (held != null) {
            GateKeys.read(held, keys);
        } else {
            openGatesOfBeatenBosses();
        }
        gatesWorld = props.getProperty("gates.world", "");
        calendar = doubleOf(props, "calendar");
        toldOfPotions = Boolean.parseBoolean(props.getProperty("told.potions"));
        roostSeen = intOf(props, "roosts.seen");
        roostSeason = props.getProperty("roosts.season") == null ? -1 : longOf(props, "roosts.season");
    }

    /** A save from before the keys: a boss opened its gate as it fell, to the player or to a rival. */
    private void openGatesOfBeatenBosses() {
        for (int z = 0; z < Progression.ZONES - 1; z++) {
            gateOpen[z] |= bossDefeated[z];
            for (int i = 0; i < BotShaman.MAX; i++) {
                String beaten = bots.getProperty("bot." + i + ".bosses", "");
                gateOpen[z] |= z < beaten.length() && beaten.charAt(z) == '1';
            }
        }
    }

    private void readShop(Properties props) {
        gold = doubleOf(props, "gold");
        totalGold = doubleOf(props, "totalGold");
        for (Item it : Item.values()) {
            items[it.ordinal()] = Math.max(0, Math.min(it.max, intOf(props, (it.isGear() ? "item." : "inv.") + it.name())));
        }
        equipment.load(props, "gear.");
        quests.load(props);
        build.load(props, "class.");
        build.teachPast(props, "class.", zone -> cycle > 0 || bossDefeated[zone]);
        // 4.20.62: War Paint, Bark Hide and Shaman's Mantle left the shop; their ranks are paid back once (the keys are not saved again)
        for (int i = 0; i < Item.OLD_GEAR.length; i++) {
            int ranks = Math.max(0, Math.min(Item.OLD_GEAR_MAX[i], intOf(props, "item." + Item.OLD_GEAR[i])));
            gearRefund += Item.oldGearRefund(ranks);
        }
        if (gearRefund > 0) {
            gold += gearRefund;
            System.out.printf("[SHOP] the army gear left the shop: %d gold given back%n", gearRefund);
        }
    }

    /** The keys of a run's pacts. */
    private static final String PACT = "run.pact.";

    /** The run it left in the middle. */
    private static RunState readRun(Properties props) {
        RunState r = new RunState();
        r.x = doubleOf(props, "run.x");
        r.y = doubleOf(props, "run.y");
        r.hpRatio = doubleOf(props, "run.hp");
        r.level = Math.max(1, intOf(props, "run.level"));
        r.xp = doubleOf(props, "run.xp");
        r.essence = doubleOf(props, "run.essence");
        r.time = doubleOf(props, "run.time");
        r.kills = doubleOf(props, "run.kills");
        r.captures = intOf(props, "run.captures");
        r.maxArmy = intOf(props, "run.maxArmy");
        r.bossesKilled = intOf(props, "run.bossesKilled");
        r.heroesUnlocked = intOf(props, "run.heroesUnlocked");
        doublesOf(props, "run.respawn.", r.respawn);
        doublesOf(props, "run.guard.", r.guardRespawn);
        doublesOf(props, "run.elite.", r.eliteRespawn);
        r.phoenixRespawn = doubleOf(props, "run.phoenix");
        r.phoenixIslet = props.getProperty("run.phoenixIslet") == null ? -1 : intOf(props, "run.phoenixIslet");
        doublesOf(props, "run.cooldown.", r.cooldown);
        r.powerRecharge = doubleOf(props, "run.powerRecharge");
        r.calm = doubleOf(props, "run.calm");
        r.sureTames = intOf(props, "run.sureTames");
        for (String key : props.stringPropertyNames()) {
            if (key.startsWith(PACT)) {
                r.pacts.setProperty(key.substring(PACT.length()), props.getProperty(key));
            }
        }
        boolean oldBalance = intOf(props, "balance") < BALANCE;
        int n = intOf(props, "run.minions");
        for (int i = 0; i < n; i++) {
            Minion m = minion(props.getProperty("run.minion." + i, "").split(";"), oldBalance);
            if (m != null) {
                r.minions.add(m);
            }
        }
        return r;
    }

    /** A creature's line; null when it is damaged or its species is gone: that creature is lost. */
    private static Minion minion(String[] f, boolean oldBalance) {
        AnimalType t = f.length == 8 ? species(f[0]) : null;
        if (t == null) {
            return null;
        }
        try {
            double hpRatio = Double.parseDouble(f[7]);
            return oldBalance ? Minion.of(t, hpRatio)
                    : new Minion(t, "1".equals(f[1]), Double.parseDouble(f[2]), Double.parseDouble(f[3]),
                    Double.parseDouble(f[4]), Double.parseDouble(f[5]), Double.parseDouble(f[6]), hpRatio);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void doublesOf(Properties props, String key, double[] into) {
        for (int i = 0; i < into.length; i++) {
            into[i] = doubleOf(props, key + i);
        }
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
        finishWriting();
        writer().run();
        return !writeFailed;
    }

    /**
     * Writes the slot beside the game, for the saves that come while playing: forcing a file onto the disk takes longer than a
     * frame. It holds the game as it is now; {@link #writeFailed} says later how it went. Every other save, a reading and a
     * deletion wait for it.
     */
    public void saveSoon() {
        finishWriting();
        writing = WRITER.submit(writer());
    }

    /** Waits for the save written beside the game, if there is one: before the files are read or deleted, or the game ends. */
    public static void finishWriting() {
        if (writing == null) {
            return;
        }
        try {
            writing.get();
        } catch (ExecutionException e) {
            writeFailed = true;
            System.err.println("Could not write the save: " + e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        writing = null;
    }

    /** The writing of the slot as it is now, to run at once or beside the game. */
    private Runnable writer() {
        Properties props = properties();
        int version = fog == null ? fogWritten : fog.version();
        FogMap map = version == fogWritten ? null : fog.copy();
        return () -> {
            try {
                if (fromBackup) {
                    putAside(slot);
                    fromBackup = false;
                }
                SafeFile.write(file(slot, ".properties"), true, out -> {
                    props.store(out, GameVersion.NAME + " adventure save " + slot + ENDS);
                    out.write((END + "\n").getBytes(StandardCharsets.ISO_8859_1));
                });
                if (map != null) {
                    SafeFile.write(file(slot, ".fog"), false, out -> out.write(map.encode()));
                    fogWritten = version;
                }
                writeFailed = false;
            } catch (IOException | RuntimeException e) {
                writeFailed = true;
                System.err.println("Could not write save " + slot + ": " + e);
            }
        };
    }

    private Properties properties() {
        Properties props = new Properties();
        put(props, "name", name);
        put(props, "created", created);
        put(props, "lastPlayed", lastPlayed);
        put(props, "playTime", Math.round(playTime));
        put(props, "balance", BALANCE);
        put(props, "essence", essence);
        put(props, "totalEssence", totalEssence);
        for (Upgrade u : Upgrade.values()) {
            put(props, "upgrade." + u.name(), upgrades[u.ordinal()]);
        }
        writeSpecies(props);
        writeWorld(props);
        put(props, "gold", Math.floor(gold));
        put(props, "totalGold", Math.round(totalGold));
        put(props, "calendar", Math.round(calendar));
        put(props, "told.potions", toldOfPotions);
        put(props, "roosts.seen", roostSeen);
        put(props, "roosts.season", roostSeason);
        for (Item it : Item.values()) {
            if (items[it.ordinal()] > 0) {
                put(props, (it.isGear() ? "item." : "inv.") + it.name(), items[it.ordinal()]);
            }
        }
        equipment.save(props, "gear.");
        quests.save(props);
        build.save(props, "class.");
        put(props, "victories", victories);
        put(props, "story.remembered", String.join(" ", remembered));
        put(props, "cycle", cycle);
        put(props, "waystone", waystone);
        if (cycleWon) {
            put(props, "cycleWon", true);
        }
        put(props, "runs", runs);
        put(props, "totalKills", totalKills);
        put(props, "level", level);
        put(props, "xp", xp);
        if (run != null) {
            writeRun(props, run);
        }
        for (String k : bots.stringPropertyNames()) {
            put(props, k, bots.getProperty(k));
        }
        return props;
    }

    private static void put(Properties props, String key, Object value) {
        props.setProperty(key, String.valueOf(value));
    }

    /** What this save knows and did with each species. */
    private void writeSpecies(Properties props) {
        List<String> known = new ArrayList<>();
        for (AnimalType t : AnimalType.values()) {
            int i = t.ordinal();
            if (heroKills[i] > 0) {
                put(props, "hero.kills." + t.name(), heroKills[i]);
            }
            if (tamed[i] > 0) {
                put(props, "tamed." + t.name(), tamed[i]);
            }
            if (heroDeployed[i]) {
                put(props, "hero.deployed." + t.name(), true);
            }
            if (discovered[i]) {
                known.add(t.name());
            }
        }
        put(props, "discovered", String.join(",", known));
    }

    private static double[] never(int zones) {
        double[] since = new double[zones];
        Arrays.fill(since, -1);
        return since;
    }

    /** Zones seen, bosses beaten, gates open, zones in the shadow, keys held. */
    private void writeWorld(Properties props) {
        List<String> seen = new ArrayList<>();
        for (int z = 0; z < zoneSeen.length; z++) {
            if (zoneSeen[z]) {
                seen.add(String.valueOf(z));
            }
        }
        put(props, "zonesSeen", String.join(",", seen));
        for (int i = 0; i < bossDefeated.length; i++) {
            put(props, "boss." + i, bossDefeated[i]);
        }
        for (int i = 0; i < gateOpen.length; i++) {
            if (gateOpen[i]) {
                put(props, "gate." + i, true);
            }
        }
        for (int z = 0; z < darkSince.length; z++) {
            if (darkSince[z] >= 0) {
                put(props, "dark." + z, Math.round(darkSince[z]));
            }
        }
        put(props, "keys", GateKeys.write(keys));
        if (!gatesWorld.isEmpty()) {
            put(props, "gates.world", gatesWorld);
        }
    }

    private static void writeRun(Properties props, RunState r) {
        put(props, "run", true);
        put(props, "run.x", r.x);
        put(props, "run.y", r.y);
        put(props, "run.hp", r.hpRatio);
        put(props, "run.level", r.level);
        put(props, "run.xp", r.xp);
        put(props, "run.essence", r.essence);
        put(props, "run.time", r.time);
        put(props, "run.kills", r.kills);
        put(props, "run.captures", r.captures);
        put(props, "run.maxArmy", r.maxArmy);
        put(props, "run.bossesKilled", r.bossesKilled);
        put(props, "run.heroesUnlocked", r.heroesUnlocked);
        writeTimers(props, "run.respawn.", r.respawn);
        writeTimers(props, "run.guard.", r.guardRespawn);
        writeTimers(props, "run.elite.", r.eliteRespawn);
        if (r.phoenixRespawn > 0) {
            put(props, "run.phoenix", Math.round(r.phoenixRespawn));
        }
        put(props, "run.phoenixIslet", r.phoenixIslet);
        writeTimers(props, "run.cooldown.", r.cooldown);
        put(props, "run.powerRecharge", r.powerRecharge);
        put(props, "run.calm", r.calm);
        put(props, "run.sureTames", r.sureTames);
        for (String key : r.pacts.stringPropertyNames()) {
            put(props, PACT + key, r.pacts.getProperty(key));
        }
        put(props, "run.minions", r.minions.size());
        for (int i = 0; i < r.minions.size(); i++) {
            Minion m = r.minions.get(i);
            put(props, "run.minion." + i, String.join(";", m.type().name(), m.elite() ? "1" : "0",
                    String.valueOf(m.size()), String.valueOf(m.toughness()), String.valueOf(m.force()),
                    String.valueOf(m.atkInterval()), String.valueOf(m.speed()), String.valueOf(m.hpRatio())));
        }
    }

    /** The timers still running, in whole seconds. */
    private static void writeTimers(Properties props, String key, double[] left) {
        for (int i = 0; i < left.length; i++) {
            if (left[i] > 0) {
                put(props, key + i, Math.round(left[i]));
            }
        }
    }
}
