package com.example.app.game;

import com.example.app.core.Rgb;
import com.example.app.utils.FileUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Every creature of the game, loaded from {@code resources/creatures.csv} (one line per creature).
 * Stats come from the <b>species ladder</b> ({@link Progression}): inside its first zone, each species is twice
 * as strong as the line before it in the CSV (weakest first), and the next zone's weakest species sits one rung
 * above the strongest of the zone before (the zone boss's hero is what makes that step). The <b>role</b> (swarm,
 * brute, ranged...) only shapes a species (more health or more damage, speed, reach): every role has the same
 * power on the same rung. The CSV also gives the look (body plan, colors, features), the behavior, the pack size,
 * the spawn weight and the <b>kind</b> (regular, elite, mini boss, boss).
 */
public final class AnimalType {

    // ------------------------------------------------------------------ BALANCE (ladder and role formula)

    /** Hp and damage of a skirmisher on rung 0 (the weakest creature); each rung multiplies them by Progression.RUNG_STAT. */
    public static final double BASE_HP = 40, BASE_DMG = 5;
    /** Experience of a whole pack on rung 0 (x Progression.RUNG_STAT per rung, like the stats). */
    public static final double PACK_XP = 10;
    /** Spirit Essence of a whole pack in zone 1, x ZONE_ESSENCE per zone. */
    public static final double PACK_ESSENCE = 4, ZONE_ESSENCE = 1.6;
    /** Rewards of a creature in packs of its zone's strongest species: a zone boss 8 packs, a mini boss 4, an elite 2
     * (an elite pack of 1-2 is worth two regular packs). */
    public static final double BOSS_REWARD_PACKS = 8, MINI_REWARD_PACKS = 4, ELITE_REWARD_PACKS = 2;
    /**
     * Army copies (tamed state; heroes start from them) of the special kinds. A zone's elites have ELITE_COPY_MIN to
     * ELITE_COPY_MAX times the power of its strongest regular species (spread evenly, weakest elite first): strong, never
     * stronger than the best species; its mini bosses MINI_COPY times SPECIAL_ANCHOR times its strongest regular species (one
     * value per mini boss, weakest first); its boss BOSS_COPY times its strongest mini boss (zone 10, no mini boss: x
     * SPECIAL_ANCHOR). A mini boss or a boss is that strong as a hero only: its army copy is held to {@link #army}.
     */
    public static final double ELITE_COPY_MIN = 0.5, ELITE_COPY_MAX = 1, BOSS_COPY = 3;
    /** Anchor of the mini bosses' and bosses' copies: this many times the zone's strongest species. */
    public static final double SPECIAL_ANCHOR = 4;
    public static final double[] MINI_COPY = {2.5, 3.5};
    /**
     * Pace of the game: the wild power of every elite, mini boss and boss of zone z is multiplied by GUARD_POWER[z] (army
     * copies and heroes unchanged; health and damage x its 2/3 power each). Measured on rival bots, who take a boss when its
     * odds are good: a zone lasts the climb of its ladder, the hunt of its heroes (3 kills each), then the growth its guards
     * ask for. Set with dragon runs (FEATURE-DIFFICULTY.md, Goal 3) toward 30, 55, 95, 105, 120, 145, 175, 205, 240, 270
     * minutes from boss to boss, the Ember Dragon beaten at 24 hours, by rivals who divide their kills between allies. They still
     * beat x4.1, x3.6, x3.1, x7.1, x6.3, x6.4, x9.4 and x12.1 in zones 3 to 10; far past that one may never grow enough and stay for
     * good. Declared before the static block, which lays the species out.
     */
    public static final double[] GUARD_POWER = {0.15, 0.4, 2.4, 2, 2.8, 4.8, 4.6, 4.5, 6.3, 7.5};
    /**
     * False while `tools.BalanceSim` tunes the guards to its odds, which GUARD_POWER then moves: the tune leaves the pace as it is. The
     * army copies are then as strong as the heroes, whose strength it tunes with them.
     */
    public static boolean guardPace = true;
    /**
     * Wild state of mini bosses and bosses: fix_wild (tuned by BalanceSim) times the copy's health and damage, and this many
     * times more health (long fights rather than one-shot wipes). Elites have no wild extra: their wild state is their army
     * copy.
     */
    public static final double MINI_TANK = 8, BOSS_TANK = 10;
    /** A legend has these multipliers over its zone boss (the Ember Dragon), then its own fix_wild (tuned), and twice its rewards. */
    public static final double LEGEND_HP = 1.3, LEGEND_DMG = 1.2, LEGEND_REWARD = 2;
    /** Tamed bosses and mini bosses (army copy and hero) are drawn at this share of their wild size. */
    public static final double BOSS_TAMED_SIZE = 0.55;
    /** The share of a shell that venom and piercing shots go through. */
    private static final double SHELL_PASSED = 0.5;

    /**
     * Role profile: hp, damage, seconds between attacks, speed, reach (tiles). Hp and damage are rescaled to the same
     * power (sqrt(toughness) x force per second): a tank puts it into toughness, an assassin or a bomber into force.
     */
    private record Role(double hp, double dmg, double atk, double speed, double reach) {
        double power() {
            return Progression.power(hp, dmg / atk);
        }
    }

    private static final Map<String, Role> ROLES = Map.of(
            "swarm", new Role(0.5, 0.6, 0.8, 115, 0.4),
            "skirmisher", new Role(1.0, 1.0, 0.9, 145, 0.5),
            "brute", new Role(1.7, 1.5, 1.2, 120, 0.6),
            "tank", new Role(2.8, 0.9, 1.3, 95, 0.6),
            "assassin", new Role(0.8, 1.8, 0.8, 175, 0.5),
            "ranged", new Role(0.7, 1.1, 1.6, 115, 5.0),
            "flyer", new Role(0.7, 0.9, 0.9, 185, 0.5),
            "support", new Role(0.8, 0.6, 1.5, 115, 4.0),
            "bomber", new Role(0.6, 3.0, 0.6, 165, 0.5),
            "boss", new Role(1, 1, 1.1, 125, 0.9));

    /**
     * Kind of species: regular species sit on the ladder and make the zone's packs; elites are rare strong species (Adventure:
     * at their spots, and 1 pack in 50 at night); a zone boss guards the gate to the next zone; mini bosses guard the other
     * gates. Elites, mini bosses and bosses are heroes after 3 kills and always tamed (elites). A legend (the Ashborn Phoenix)
     * belongs to no zone list, rung or spawn pool: it lives on its own (see Phoenix).
     */
    public enum Kind { REGULAR, ELITE, MINIBOSS, BOSS, LEGEND }

    // ------------------------------------------------------------------ REGISTRY

    /** Every species, in the order it was first loaded: its place is its index (arrays of the heroes, bots and saves). */
    private static final List<AnimalType> ALL = new ArrayList<>();
    private static final Map<String, AnimalType> BY_ID = new HashMap<>();
    /** The species in creatures.csv's order, which the ladder follows: ALL's order, until a live save moves a row. */
    private static final List<AnimalType> ORDER = new ArrayList<>();

    static {
        load();
    }

    public static final AnimalType MOUSE = byId("mouse");
    public static final AnimalType RAT = byId("rat");
    public static final AnimalType RABBIT = byId("rabbit");
    public static final AnimalType WOLF = byId("wolf");
    public static final AnimalType BEAR = byId("bear");
    /** Every species, by zone, then kind (regular, elite, mini boss, boss), then weakest first (made again at a live save). */
    public static List<AnimalType> BY_ZONE = byZone();

    // ------------------------------------------------------------------ FIELDS
    // The columns of creatures.csv are not final: a live save of the creature designer (debug mode) copies a changed row into the
    // species the game already holds (see reload), so the creatures, heroes and bots keep their species.

    private final int index;
    public final String id;
    public String displayName;
    public final String sprite;          // original PNG name (classic art), if any
    public int[] zones;
    public int zone;                     // first zone = tier
    public String role, behavior, body;
    /** Size in tiles, seconds between attacks, speed in pixels a second, reach in tiles: the species' own (base*) times the hand tuning. */
    public double size, atk, speed, reach;
    private double baseSize, baseAtk, baseSpeed, baseReach;
    private double hpShape, dmgShape;
    /** Its row of creatures.csv as read (trimmed): a live save copies a species only when its row changed. */
    private String row;
    /** Set by the ladder once every species is loaded: how tough it is and how hard it hits, in the wild and tamed (see fixWild). */
    public double rung, toughness, force, tamedToughness, tamedForce, xp, essence;
    /**
     * Its defense and penetration as a hero, in an army, in the wild: its toughness and force are health and strength with these. The three are
     * the same but for a mini boss or a boss, a guard in the wild and a lone wolf in an army, and for an elite (the pace of the game).
     */
    public Points heroPoints = Points.NONE, tamedPoints = Points.NONE, wildPoints = Points.NONE;
    /**
     * Hero stats when just unlocked: its ladder stats times the hand tuning (Tuning.HERO_*); the same as tamedToughness /
     * tamedForce unless tuned, but for mini bosses and bosses, weaker in the army. Untuned ladder stats (base*) are kept so a tuning change recomputes them.
     */
    public double heroToughness, heroForce;
    private double baseWildToughness, baseWildForce, baseTamedToughness, baseTamedForce;
    /** Its army copy's health and damage, as a share of its new hero's: 1 but for mini bosses and bosses ({@link #army}). */
    private double armyShare = 1;
    /** Hand tuning (Tuning, debug panel Tune tab): ten multipliers (Tuning.NAMES), and a wild pack size (0 = none). */
    public final double[] tune = {1, 1, 1, 1, 1, 1, 1, 1, 1, 1};
    public int tunePackMin, tunePackMax;
    /** Index of a regular species among its zone's (0 = the weakest; -1 for the special kinds). */
    public int zoneIndex = -1;
    /** Gold of one creature (Adventure): like essence, PACK_GOLD a pack in zone 1, x ZONE_GOLD per zone. */
    public double gold;
    /**
     * Fighting strength corrections (CSV columns fix_wild, fix_tamed; measured by tools/BalanceSim tune): behaviors make some
     * species stronger or weaker than their stats (exploders die in their blast, healers and splitters last longer...). Hp and
     * damage are multiplied by these so that every species really fights like its rung, in the wild and in the army. Regular
     * species and elites use fix_tamed in the wild too: their fix_wild is left unused.
     */
    public double fixWild = 1, fixTamed = 1;
    /** CSV column wild_hp: read and written back, but unused (a regular species fights in the wild like its army copy). */
    public double wildHp = 1;
    /**
     * Mini bosses and bosses (CSV column win, tools/BalanceSim wins): how often the reference army of its fight (a full army of
     * its zone's strongest species, the heroes due there) beats it the first time, before GUARD_POWER. 0 = not
     * measured: the first targets of its kind (mini boss 1/3, boss 1/5).
     */
    public double win;
    /**
     * Mini bosses and bosses (CSV column army): the power of their army copy, times that of their zone's strongest regular species. Set in the game,
     * full armies against the zone's boss and against packs, so that a copy is worth a little more than one of that species. As strong as the
     * heroes, an army of them beat a boss 3 to 10 times as strong.
     */
    public double army;
    /** Defense above (or below) that of its rung, in points (CSV column shell): its health is less (or more) by as much. */
    public double shell;
    public boolean aggressive;
    /** Zone boss or mini boss: boss behaviors (cleave, slam, enrage), a crown, always tamed when killed. */
    public boolean boss;
    /** Elite, mini boss, boss or legend: always joins when defeated, even a full army. */
    public boolean alwaysTamed;
    public Kind kind;
    public int main, light, dark, accent;
    public Set<String> features;
    public int packMin, packMax;
    /** Pack size of creatures.csv (packMin / packMax may hold a hand-tuned one, see Tuning). */
    public int csvPackMin, csvPackMax;
    public int weight;
    public String baseId, summonId;
    public Rgb tint;

    private AnimalType(int index, String[] f) {
        this.index = index;
        id = f[0].trim();
        displayName = f[1].trim();
        sprite = id;
        String[] zs = f[2].trim().split("\\|");
        zones = new int[zs.length];
        for (int i = 0; i < zs.length; i++) {
            zones[i] = Integer.parseInt(zs[i].trim());
        }
        zone = Arrays.stream(zones).min().orElse(0);
        role = f[3].trim();
        behavior = f[4].trim();
        body = f[5].trim();
        baseSize = size = Double.parseDouble(f[6].trim());
        main = Integer.parseInt(f[7].trim(), 16);
        light = Integer.parseInt(f[8].trim(), 16);
        dark = Integer.parseInt(f[9].trim(), 16);
        accent = Integer.parseInt(f[10].trim(), 16);
        features = new HashSet<>(Arrays.asList(f[11].trim().split("\\s+")));
        aggressive = Boolean.parseBoolean(f[12].trim());
        String[] pack = f[13].trim().split("-");
        packMin = Integer.parseInt(pack[0]);
        packMax = Integer.parseInt(pack.length > 1 ? pack[1] : pack[0]);
        csvPackMin = packMin;
        csvPackMax = packMax;
        weight = Integer.parseInt(f[14].trim());
        baseId = opt(f, 15);
        summonId = opt(f, 16);
        String tintHex = opt(f, 17);
        tint = tintHex == null ? null : Rgb.ofRgb(Integer.parseInt(tintHex, 16));
        fixWild = parseOr(opt(f, 18), 1);
        fixTamed = parseOr(opt(f, 19), 1);
        wildHp = parseOr(opt(f, 21), 1);
        win = parseOr(opt(f, 22), 0);
        army = parseOr(opt(f, 23), 1);
        shell = parseOr(opt(f, 24), 0);
        String k = opt(f, 20);
        kind = k != null ? Kind.valueOf(k.toUpperCase(Locale.ROOT)) : role.equals("boss") ? Kind.BOSS : Kind.REGULAR;
        boss = kind == Kind.BOSS || kind == Kind.MINIBOSS || kind == Kind.LEGEND;
        alwaysTamed = boss || kind == Kind.ELITE;

        Role r = ROLES.getOrDefault(role, ROLES.get("skirmisher"));
        // Same power for every role: only the split between toughness and force changes
        double shape = boss ? 1 : Progression.statMulOfPower(ROLES.get("skirmisher").power() / r.power());
        hpShape = r.hp() * shape;
        dmgShape = r.dmg() * shape;
        baseAtk = atk = r.atk();
        baseSpeed = speed = r.speed() * (features.contains("slow") ? 0.75 : 1) * (features.contains("fast") ? 1.25 : 1);
        baseReach = reach = r.reach();
    }

    /**
     * Stats of a creature on its ladder rung (second pass, once every species is known). Regular species: the rung of their
     * army copy; the wild state of a regular species or an elite is its army copy (an elite's x GUARD_POWER). Elites, mini
     * bosses and bosses: the rung of their army copy; the wild state of mini bosses and bosses is fix_wild times the copy (and
     * its kind's TANK times more health). Rewards follow `rewardRung` (special kinds: their zone's strongest species).
     */
    private void place(double rung, double rewardRung) {
        this.rung = rung;
        double mul = Progression.rungMul(rung);
        baseTamedToughness = BASE_HP * mul * hpShape * fixTamed;
        baseTamedForce = BASE_DMG * mul * dmgShape * fixTamed;
        if (kind == Kind.REGULAR || kind == Kind.ELITE) {
            // A regular species or an elite fights in the wild exactly like its army copy (fix_wild and wild_hp no longer count
            // for them); an elite's wild state is GUARD_POWER times it (the pace of the game)
            baseWildToughness = baseTamedToughness;
            baseWildForce = baseTamedForce;
        } else {
            baseWildToughness = BASE_HP * mul * hpShape * fixWild * tank() * wildHp;
            baseWildForce = BASE_DMG * mul * dmgShape * fixWild;
        }
        if (kind != Kind.REGULAR && guardPace) {
            double g = Progression.statMulOfPower(GUARD_POWER[Math.min(zone, GUARD_POWER.length - 1)]);
            baseWildToughness *= g;
            baseWildForce *= g;
        }
        boolean held = guardPace && (kind == Kind.MINIBOSS || kind == Kind.BOSS);
        armyShare = held ? Progression.statMulOfPower(army / Progression.powerOfRungs(rung - rewardRung)) : 1;
        placePoints();
        applyTuning();
        rewards(rewardRung);
    }

    /** How many times the health of its copy a guard has in the wild, to stand alone against an army. */
    private double tank() {
        return switch (kind) {
            case BOSS, LEGEND -> BOSS_TANK;
            case MINIBOSS -> MINI_TANK;
            default -> 1;
        };
    }

    /**
     * Its defense and penetration, whole numbers: those of its rung, and its shell; then what a guard has more, and a lone wolf less. What lets
     * a guard stand alone stays health: a boss is seen to have much of it.
     */
    private void placePoints() {
        double ofRung = Points.in(Progression.rungMul(rung)), held = Points.in(armyShare);
        heroPoints = wholePoints(ofRung, ofRung);
        tamedPoints = wholePoints(ofRung + held, ofRung + held);
        wildPoints = wholePoints(ofRung + Points.in(baseWildToughness / tank() / baseTamedToughness), ofRung + Points.in(baseWildForce / baseTamedForce));
    }

    private Points wholePoints(double defense, double penetration) {
        return new Points(Math.max(0, Math.round(defense) + shell), Math.max(0, Math.round(penetration)));
    }

    /** How many times harder a blow lands that goes through half of its shell, as venom and piercing shots do; 1 without a shell. */
    public double throughShell() {
        return Points.factor(Math.max(0, shell) * SHELL_PASSED);
    }

    /**
     * A legend: its zone boss's stats (wild and tamed) times LEGEND_HP / LEGEND_DMG, then its own corrections (relative to the
     * boss's).
     */
    private void placeLegend(AnimalType ref) {
        rung = ref.rung;
        baseWildToughness = ref.baseWildToughness * LEGEND_HP * fixWild;
        baseWildForce = ref.baseWildForce * LEGEND_DMG * fixWild;
        baseTamedToughness = ref.baseTamedToughness * LEGEND_HP * fixTamed;
        baseTamedForce = ref.baseTamedForce * LEGEND_DMG * fixTamed;
        armyShare = ref.armyShare;
        placePoints();
        applyTuning();
        rewards(Progression.topRung(ref.zone));
    }

    /** Ladder stats times the hand tuning (Tuning): wild, army copy and hero, each on its own. */
    private void applyTuning() {
        toughness = baseWildToughness * Tuning.mul(this, Tuning.WILD_HP);
        force = baseWildForce * Tuning.mul(this, Tuning.WILD_DMG);
        tamedToughness = baseTamedToughness * armyShare * Tuning.mul(this, Tuning.ARMY_HP);
        tamedForce = baseTamedForce * armyShare * Tuning.mul(this, Tuning.ARMY_DMG);
        heroToughness = baseTamedToughness * Tuning.mul(this, Tuning.HERO_HP);
        heroForce = baseTamedForce * Tuning.mul(this, Tuning.HERO_DMG);
        // The same for the three states
        atk = baseAtk / Tuning.mul(this, Tuning.ATTACK_SPEED);
        speed = baseSpeed * Tuning.mul(this, Tuning.SPEED);
        reach = baseReach * Tuning.mul(this, Tuning.REACH);
        size = baseSize * Tuning.mul(this, Tuning.SIZE);
    }

    private void rewards(double rewardRung) {
        double mul = Progression.rungMul(rewardRung);
        // A whole pack gives the rewards of its rung: big packs give less per creature
        double packs = switch (kind) {
            case BOSS -> BOSS_REWARD_PACKS;
            case LEGEND -> BOSS_REWARD_PACKS * LEGEND_REWARD;
            case MINIBOSS -> MINI_REWARD_PACKS;
            case ELITE -> ELITE_REWARD_PACKS;
            default -> 1;
        };
        xp = PACK_XP * mul * packs / averagePack();
        essence = PACK_ESSENCE * Math.pow(ZONE_ESSENCE, Progression.zoneFloat(rewardRung)) * packs / averagePack();
        gold = Item.PACK_GOLD * Math.pow(Item.ZONE_GOLD, Progression.zoneFloat(rewardRung)) * packs / averagePack();
    }

    private static double parseOr(String s, double def) {
        try {
            return s == null ? def : Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String opt(String[] f, int i) {
        return i < f.length && !f[i].isBlank() ? f[i].trim() : null;
    }

    private static void load() {
        // -Djn.creatures=<file>: another species file (the creature designer's check, tools.SpeciesReport)
        String forced = System.getProperty("jn.creatures");
        try (InputStream in = forced != null ? Files.newInputStream(Path.of(forced)) : FileUtils.loadFile("", "creatures.csv")) {
            for (AnimalType t : rows(in)) {
                ALL.add(t);
                ORDER.add(t);
                BY_ID.put(t.id, t);
            }
            Tuning.load();     // the hand tuning of the debug panel (tuning.csv), if any
            layout();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read creatures.csv", e);
        }
    }

    /** The species of a creatures.csv, in its order (index = place in the file); a wrong row says which and why. */
    private static List<AnimalType> rows(InputStream in) throws IOException {
        List<AnimalType> out = new ArrayList<>();
        BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        int n = 0;
        while ((line = br.readLine()) != null) {
            n++;
            line = line.strip();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("id,")) {
                continue;
            }
            AnimalType t;
            try {
                t = new AnimalType(out.size(), line.split(",", -1));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("line " + n + " (" + line.split(",", 2)[0].trim() + "): " + e.getMessage(), e);
            }
            t.row = line;
            out.add(t);
        }
        return out;
    }

    // ------------------------------------------------------------------ LIVE SAVES (debug mode, 5.4.4)

    /**
     * Debug mode, off the game thread (debug.LiveFiles): the species of a saved creatures.csv, new objects to give to
     * {@link #reload} on the game thread. Refuses the whole file for a wrong row, an id twice, or an escort or summon
     * that is no species of the file (the game would fail on it at its next start).
     */
    public static List<AnimalType> parseLive(Path file) throws IOException {
        List<AnimalType> fresh;
        try (InputStream in = Files.newInputStream(file)) {
            fresh = rows(in);
        }
        Set<String> ids = new HashSet<>();
        for (AnimalType t : fresh) {
            if (!ids.add(t.id)) {
                throw new IllegalArgumentException(t.id + " is in the file twice");
            }
        }
        for (AnimalType t : fresh) {
            for (String other : new String[]{t.baseId, t.summonId}) {
                if (other != null && !ids.contains(other)) {
                    throw new IllegalArgumentException(t.id + ": " + other + " is no species of the file");
                }
            }
        }
        if (fresh.isEmpty()) {
            throw new IllegalArgumentException("no species in the file");
        }
        return fresh;
    }

    /**
     * Game thread, between two steps: a saved creatures.csv given to the running game, as close as can be to starting it again
     * with that file. A changed row is copied into the species of the same id (its creatures, heroes and the bots keep it); the
     * ladder is laid out again (rows moved within a zone move the rungs); the creatures alive of every species whose stats
     * changed are rescaled like the Tune tab does (health, damage, attack speed, speed, reach, size, health share kept). The
     * hand tuning (tuning.csv) stays in memory and still applies; nothing is written. A new species comes at the next start
     * (the heroes', bots' and saves' tables are sized at the start), a removed one stays until then. Returns the species whose
     * looks changed (body, colours, features, tint, size, kind or behavior), whose pictures the art module bakes again
     * (debug.LiveArt).
     */
    public static List<AnimalType> reload(List<AnimalType> fresh, World w) {
        double[][] before = new double[ALL.size()][];
        for (AnimalType t : ALL) {
            before[t.index] = Tuning.stats(t);
        }
        List<String> edited = new ArrayList<>(), added = new ArrayList<>(), kept = new ArrayList<>();
        List<AnimalType> looks = new ArrayList<>();
        Set<String> inFile = new HashSet<>();
        List<AnimalType> order = new ArrayList<>();
        for (AnimalType f : fresh) {
            inFile.add(f.id);
            AnimalType t = BY_ID.get(f.id);
            if (t == null) {
                added.add(f.id);
                continue;
            }
            if (!f.row.equals(t.row)) {
                String look = t.lookKey();
                t.copyFrom(f);
                edited.add(t.id);
                if (!look.equals(t.lookKey())) {
                    looks.add(t);
                }
            }
            order.add(t);
        }
        // A removed species keeps its place in the order (after the nearest one before it that is still there)
        for (int i = 0; i < ORDER.size(); i++) {
            AnimalType t = ORDER.get(i);
            if (inFile.contains(t.id)) {
                continue;
            }
            kept.add(t.id);
            int at = 0;
            for (int j = i - 1; j >= 0; j--) {
                int k = order.indexOf(ORDER.get(j));
                if (k >= 0) {
                    at = k + 1;
                    break;
                }
            }
            order.add(at, t);
        }
        boolean moved = !order.equals(ORDER);
        ORDER.clear();
        ORDER.addAll(order);
        Tuning.applyPacks();
        layout();
        BY_ZONE = byZone();
        AdventureMode.refreshPools();
        List<AnimalType> restat = new ArrayList<>();
        for (AnimalType t : ALL) {
            if (!Arrays.equals(before[t.index], Tuning.stats(t))) {
                restat.add(t);
            }
        }
        int changed = restat.size(), units = 0;
        for (AnimalType t : restat) {
            // each species' new stats in the console when there are few
            units += Tuning.rescaleLive(w, t, before[t.index], changed <= 5 ? "[SPECIES]" : null);
        }
        StringBuilder sb = new StringBuilder("[SPECIES] creatures.csv read again: ");
        sb.append(edited.isEmpty() ? "no row changed" : edited.size() + " row" + (edited.size() > 1 ? "s" : "") + " changed ("
                + String.join(", ", edited.subList(0, Math.min(8, edited.size()))) + (edited.size() > 8 ? ", ..." : "") + ")");
        if (moved) {
            sb.append(", rows moved");
        }
        sb.append("; ").append(changed).append(" species with new stats, ").append(units).append(" creatures alive rescaled");
        System.out.println(sb);
        for (String id : added) {
            System.out.println("[SPECIES] " + id + " is new: it comes at the next start");
        }
        for (String id : kept) {
            System.out.println("[SPECIES] " + id + " is no longer in creatures.csv: it stays until the next start");
        }
        return looks;
    }

    /** What its pictures are made from (the sprite makers and the sizes AtlasBake bakes). */
    private String lookKey() {
        return body + '|' + main + '|' + light + '|' + dark + '|' + accent + '|' + new TreeSet<>(features) + '|' + tint
                + '|' + baseSize + '|' + boss + '|' + behavior;
    }

    /** The columns of another row of the same species (a live save), into this one. */
    private void copyFrom(AnimalType f) {
        row = f.row;
        displayName = f.displayName;
        zones = f.zones;
        zone = f.zone;
        role = f.role;
        behavior = f.behavior;
        body = f.body;
        baseSize = f.baseSize;
        main = f.main;
        light = f.light;
        dark = f.dark;
        accent = f.accent;
        features = f.features;
        aggressive = f.aggressive;
        csvPackMin = f.csvPackMin;
        csvPackMax = f.csvPackMax;
        weight = f.weight;
        baseId = f.baseId;
        summonId = f.summonId;
        tint = f.tint;
        fixWild = f.fixWild;
        fixTamed = f.fixTamed;
        wildHp = f.wildHp;
        win = f.win;
        army = f.army;
        shell = f.shell;
        kind = f.kind;
        boss = f.boss;
        alwaysTamed = f.alwaysTamed;
        hpShape = f.hpShape;
        dmgShape = f.dmgShape;
        baseAtk = f.baseAtk;
        baseSpeed = f.baseSpeed;
        baseReach = f.baseReach;
    }

    /**
     * Put every species on its rung and compute its stats (the user's new ladder). Regular species: CSV order inside their
     * first zone, weakest first, Progression.stepPower apart. Then, above the zone's strongest regular species (its top):
     * elites (army copy ELITE_COPY_MIN to ELITE_COPY_MAX x the top, weakest first in CSV order), mini bosses (MINI_COPY x
     * SPECIAL_ANCHOR x the top), the boss (BOSS_COPY x the strongest mini boss, or x SPECIAL_ANCHOR x the top in zone 10). A
     * legend copies its zone boss.
     */
    public static void layout() {
        int z10 = Progression.ZONES;
        int[] natives = new int[z10], elites = new int[z10], minis = new int[z10];
        for (AnimalType t : ORDER) {
            int z = Math.min(t.zone, z10 - 1);
            switch (t.kind) {
                case REGULAR -> natives[z]++;
                case ELITE -> elites[z]++;
                case MINIBOSS -> minis[z]++;
                default -> {
                }
            }
        }
        Progression.setZoneSizes(natives);
        int[] rank = new int[z10], eliteRank = new int[z10], miniRank = new int[z10];
        double[] topMini = new double[z10];
        for (int z = 0; z < z10; z++) {
            topMini[z] = Progression.topRung(z) + Progression.rungsOf(SPECIAL_ANCHOR);
        }
        for (Kind k : new Kind[]{Kind.REGULAR, Kind.ELITE, Kind.MINIBOSS, Kind.BOSS}) {
            for (AnimalType t : ORDER) {
                if (t.kind != k) {
                    continue;
                }
                int z = Math.min(t.zone, z10 - 1);
                double top = Progression.topRung(z);
                switch (k) {
                    case REGULAR -> {
                        t.zoneIndex = rank[z];
                        double r = Progression.speciesRung(z, rank[z]++);
                        t.place(r, r);
                    }
                    case ELITE -> {
                        double f = elites[z] > 1 ? eliteRank[z]++ / (double) (elites[z] - 1) : 1;
                        double r = top + Progression.rungsOf(ELITE_COPY_MIN * Math.pow(ELITE_COPY_MAX / ELITE_COPY_MIN, f));
                        t.place(r, top);
                    }
                    case MINIBOSS -> {
                        int i = Math.min(MINI_COPY.length - 1, miniRank[z]++);
                        double r = top + Progression.rungsOf(SPECIAL_ANCHOR)
                                + Progression.rungsOf(minis[z] == 1 ? (MINI_COPY[0] + MINI_COPY[MINI_COPY.length - 1]) / 2 : MINI_COPY[i]);
                        t.place(r, top);
                        topMini[z] = Math.max(topMini[z], r);
                    }
                    default -> t.place(topMini[z] + Progression.rungsOf(BOSS_COPY), top);
                }
            }
        }
        for (AnimalType t : ALL) {
            if (t.kind == Kind.LEGEND) {
                t.placeLegend(bossOfZone(Math.min(t.zone, z10 - 1)));
            }
        }
    }

    // ------------------------------------------------------------------ API

    /** The species of this id, or null: ids read from a save, where one may be damaged or from another version. */
    public static AnimalType find(String id) {
        return BY_ID.get(id);
    }

    public static AnimalType byId(String id) {
        AnimalType t = BY_ID.get(id);
        if (t == null) {
            throw new IllegalArgumentException("Unknown creature: " + id);
        }
        return t;
    }

    public static AnimalType[] values() {
        return ALL.toArray(new AnimalType[0]);
    }

    public static int count() {
        return ALL.size();
    }

    public int ordinal() {
        return index;
    }

    /** Save key (upper case id, compatible with older saves). */
    public String name() {
        return id.toUpperCase(Locale.ROOT);
    }

    public boolean isRegular() {
        return kind == Kind.REGULAR;
    }

    public boolean isElite() {
        return kind == Kind.ELITE;
    }

    public boolean isMiniBoss() {
        return kind == Kind.MINIBOSS;
    }

    public boolean isZoneBoss() {
        return kind == Kind.BOSS;
    }

    public boolean isLegend() {
        return kind == Kind.LEGEND;
    }

    /** Short label of the kind for menus ("" for regular species). */
    public String kindLabel() {
        return switch (kind) {
            case ELITE -> "Elite";
            case MINIBOSS -> "Mini boss";
            case BOSS -> "Boss";
            case LEGEND -> "Legend";
            default -> "";
        };
    }

    /** Health and damage of those it calls, times their own: an army copy's are held back as much as itself, or an army of them would bring another. */
    double helperMul(boolean wildOrHero) {
        return wildOrHero ? 1 : armyShare;
    }

    /** Size of a tamed copy (army, hero): bosses and mini bosses shrink to a creature's size. */
    public double tamedSize() {
        return boss ? size * BOSS_TAMED_SIZE : size;
    }

    /** Regular species that spawn in a zone's packs. */
    public static List<AnimalType> ofZone(int z) {
        List<AnimalType> out = new ArrayList<>();
        for (AnimalType t : ALL) {
            if (t.isRegular()) {
                for (int zz : t.zones) {
                    if (zz == z) {
                        out.add(t);
                        break;
                    }
                }
            }
        }
        return out;
    }

    /** Regular species native to zone z (first zone in the CSV), weakest first. */
    public static List<AnimalType> natives(int z) {
        return ofKind(Kind.REGULAR, z);
    }

    /** Elites of zone z, weakest first. */
    public static List<AnimalType> elitesOf(int z) {
        return ofKind(Kind.ELITE, z);
    }

    /** Mini bosses of zone z (CSV order). */
    public static List<AnimalType> miniBossesOf(int z) {
        return ofKind(Kind.MINIBOSS, z);
    }

    /** Every elite of every zone, weakest first. */
    public static List<AnimalType> elites() {
        List<AnimalType> out = new ArrayList<>();
        for (AnimalType t : ALL) {
            if (t.isElite()) {
                out.add(t);
            }
        }
        out.sort(Comparator.comparingDouble(t -> t.rung));
        return out;
    }

    private static List<AnimalType> ofKind(Kind kind, int z) {
        List<AnimalType> out = new ArrayList<>();
        for (AnimalType t : ALL) {
            if (t.kind == kind && t.zone == z) {
                out.add(t);
            }
        }
        out.sort(Comparator.comparingDouble(t -> t.rung));
        return out;
    }

    /** Every regular species, weakest first (the whole ladder). */
    public static List<AnimalType> ladder() {
        List<AnimalType> out = new ArrayList<>();
        for (AnimalType t : ALL) {
            if (t.isRegular()) {
                out.add(t);
            }
        }
        out.sort(Comparator.comparingDouble(t -> t.rung));
        return out;
    }

    /** The regular species whose rung is the closest to v. */
    public static AnimalType nearestRung(double v) {
        AnimalType best = null;
        for (AnimalType t : ALL) {
            if (t.isRegular() && (best == null || Math.abs(t.rung - v) < Math.abs(best.rung - v))) {
                best = t;
            }
        }
        return best;
    }

    /**
     * A species of the pool near rung `target`: species within `range` rungs, gaussian weight of spread `spread`
     * times their spawn weight (bosses are never picked). Falls back to the closest regular species.
     */
    public static AnimalType pickNear(List<AnimalType> pool, double target, double range, double spread) {
        double total = 0;
        double[] weights = new double[pool.size()];
        for (int i = 0; i < pool.size(); i++) {
            double d = pool.get(i).rung - target;
            if (!pool.get(i).boss && Math.abs(d) <= range) {
                weights[i] = pool.get(i).weight * Math.exp(-d * d / (2 * spread * spread));
                total += weights[i];
            }
        }
        double roll = Math.random() * total;
        for (int i = 0; i < pool.size() && total > 0; i++) {
            roll -= weights[i];
            if (roll < 0 && weights[i] > 0) {
                return pool.get(i);
            }
        }
        return nearestRung(target);
    }

    /** A species of the list picked by spawn weight (null for an empty list). */
    public static AnimalType pickWeighted(List<AnimalType> pool) {
        int total = 0;
        for (AnimalType t : pool) {
            total += Math.max(1, t.weight);
        }
        int roll = (int) (Math.random() * total);
        for (AnimalType t : pool) {
            roll -= Math.max(1, t.weight);
            if (roll < 0) {
                return t;
            }
        }
        return pool.isEmpty() ? null : pool.get(pool.size() - 1);
    }

    public static AnimalType weakestOf(int z) {
        List<AnimalType> n = natives(z);
        return n.isEmpty() ? null : n.get(0);
    }

    public static AnimalType strongestOf(int z) {
        List<AnimalType> n = natives(z);
        return n.isEmpty() ? null : n.get(n.size() - 1);
    }

    public double averagePack() {
        return (packMin + packMax) / 2.0;
    }

    /** Boss of a zone (zones beyond the list get the strongest one). */
    public static AnimalType bossOfZone(int z) {
        AnimalType best = null;
        for (AnimalType t : ALL) {
            if (!t.isZoneBoss()) {
                continue;
            }
            if (t.zone == z) {
                return t;
            }
            if (t.zone < z && (best == null || t.zone > best.zone)) {
                best = t;
            }
        }
        return best;
    }

    /** Every species by zone, then kind (regular, elite, mini boss, boss), then weakest first (hero panel, bestiary). */
    public static List<AnimalType> byZone() {
        List<AnimalType> out = new ArrayList<>(ALL);
        out.sort(Comparator.<AnimalType>comparingInt(t -> t.zone).thenComparingInt(t -> t.kind.ordinal())
                .thenComparingDouble(t -> t.rung).thenComparingInt(t -> t.index));
        return out;
    }

    /** Escort fallback of a boss (creatures.csv column base), else itself. */
    public AnimalType baseType() {
        return baseId != null ? byId(baseId) : this;
    }

    public AnimalType summonType() {
        return summonId != null ? byId(summonId) : null;
    }

    public boolean has(String feature) {
        return features.contains(feature);
    }

    public int packSize() {
        return packMin + (int) (Math.random() * (packMax - packMin + 1));
    }

    /** What the wild one, the army copy and the hero (before its level) have. */
    public Stats wildStats() {
        return Stats.of(toughness, force, wildPoints);
    }

    public Stats tamedStats() {
        return Stats.of(tamedToughness, tamedForce, tamedPoints);
    }

    public Stats heroStats() {
        return Stats.of(heroToughness, heroForce, heroPoints);
    }

    /** Power of the wild creature: sqrt(toughness) x force per second (Progression.power). */
    public double power() {
        return Progression.power(toughness, force / atk);
    }

    /**
     * Ladder position of the wild creature: its rung for regular species; for elites, mini bosses and bosses (whose rung is
     * their army copy's) the rung a regular species as strong (sqrt(toughness) x force per second) would sit on.
     */
    public double wildRung() {
        if (isRegular()) {
            return rung;
        }
        double ref = Progression.power(BASE_HP, BASE_DMG / 0.9);      // a plain skirmisher on rung 0
        return Math.log(power() / ref) / Math.log(2);
    }

    /** Level of the wild creature, as a real number: the shaman's level it matches (see Progression.levelAtRung). */
    public double levelValue() {
        return Progression.levelAtRung(wildRung());
    }

    /** Level of the wild creature shown to the player (levelValue rounded down). */
    public int level() {
        return (int) Math.floor(levelValue() + 1e-6);
    }

    @Override
    public String toString() {
        return id;
    }
}
