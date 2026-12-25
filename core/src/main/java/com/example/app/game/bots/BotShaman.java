package com.example.app.game.bots;

import com.example.app.core.DebugFlags;
import com.example.app.core.Palette;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.game.Abilities;
import com.example.app.game.Achievements;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Army;
import com.example.app.game.BossCall;
import com.example.app.game.Brawl;
import com.example.app.game.Effects;
import com.example.app.game.Equipment;
import com.example.app.game.FogMap;
import com.example.app.game.GateKeys;
import com.example.app.game.HeroRoster;
import com.example.app.game.Item;
import com.example.app.game.Merchants;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Tuning;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.world.WorldInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;

/**
 * A bot shaman (Adventure): another player of the same world, with its own level, army, heroes, camp ranks, essence and gold,
 * playing by the player's rules.
 * <ul>
 *   <li>Near the player (within {@link #MATERIALIZE_TILES}) it is real: its shaman and creatures are units of the
 *   world, driven by its {@link BotBrain} (it hunts, tames, goes to its camp, fights bosses, crosses gates).</li>
 *   <li>Farther away (outside the simulated window) it plays on paper at the same pace: packs of its zone at
 *   {@link #FAR_PACKS_PER_MINUTE}, the same rewards, captures and camp purchases, boss fights decided by the strength
 *   of its army.</li>
 *   <li>A fallen bot shaman comes back after {@link #RESPAWN_SECONDS} at its furthest waystone, like a new run of the
 *   player: the level of that waystone, no army; it keeps its essence, camp ranks and heroes.</li>
 * </ul>
 */
public class BotShaman {

    /** What a shaman has that its kills and purchases change. */
    record Belongings(Army army, int[] ranks, Equipment equipment, double[] heroKills, boolean[] bossBeaten, double[] keys) {
        static Belongings none() {
            return new Belongings(new Army(), new int[Upgrade.values().length], new Equipment(), new double[AnimalType.count()],
                    new boolean[Progression.ZONES], new double[64]);
        }
    }

    /** At most one bot per personality (5); saves made before 4.7.0 have 3. */
    public static final int MAX = Personality.values().length, DEFAULT_COUNT = 3;
    /** Furthest zone (1-based) a new rival may first appear in: chosen at new game, 1 to 9; 5 before. */
    public static final int DEFAULT_MAX_START_ZONE = 5, MAX_START_ZONE = 9;
    public static final double MATERIALIZE_TILES = 24, DEMATERIALIZE_TILES = 32;
    /** A fallen bot is back this long after its death (10 s, was 60). */
    public static final double RESPAWN_SECONDS = 10;
    /**
     * Packs a rival farms a minute when it is far, walking, resting and losses included: with what its allies share, it gains levels at the
     * pace of the live ones (levels 5, 10 and 16 after about 25, 70 and 155 minutes).
     */
    public static final double FAR_PACKS_PER_MINUTE = Double.parseDouble(System.getProperty("jn.farPacks", "0.5"));
    /**
     * Length of a farm fight and of a boss fight on paper, for the share of it War Cry covers (6 s): live bots' real fights
     * last 7 s (median), their Rat King fights 20-35 s.
     */
    static final double FARM_FIGHT_SECONDS = 7, BOSS_FIGHT_SECONDS = 30;
    /** Walking speed on paper (pixels a second, the shaman walks 215 on open ground). */
    public static final double FAR_SPEED = 150;
    /** Chance that a bot of a new save (not a Traitor) first appears in zones 2 to 5, geared for its zone. */
    public static final double LATE_START_CHANCE = 0.5;
    public static final Rgb[] COLORS = {Rgb.of(80, 170, 255), Rgb.of(255, 150, 50), Rgb.of(225, 90, 210),
            Rgb.of(70, 215, 200), Rgb.of(160, 130, 255)};
    private static final String[] NAMES = {"Brakka", "Ysolde", "Tamsin", "Orrik", "Vela", "Kesh", "Morrow", "Ilsa",
            "Garn", "Seren", "Toma", "Ruk", "Elva", "Dorn", "Nyx", "Halde"};

    public final World w;
    public final AdventureMode adv;
    public final int index, team;
    public String name;
    public Personality personality;
    public Rgb color;

    /** The shaman unit while present (null when far or fallen). */
    public Unit unit;
    public final Army army;
    public int level = 1;
    public double xp, essence, gold;
    public int potions;
    public final int[] ranks;
    /** Its armor and staff: bought from the flock roosting in its zone, levels at a camp. */
    public final Equipment equipment;
    public final double[] heroKills;
    public final boolean[] bossBeaten;
    /** What it holds of the key of each gate ({@link GateKeys}), by gate id: 1 a whole key. */
    public final double[] keys;
    public double kills;
    public int deaths, bossKills, shamanKills;
    /** Position (world pixels) and zone; follows the shaman unit while present. */
    public double x, y;
    public int zone;
    /** Zone of its first appearance (its first waystone: a bot geared for a later zone comes back there). */
    public int homeZone;
    /** The furthest zone it went on to without beating the boss before it, through a gate another shaman opened. */
    private int reachedZone;
    /** The zone it had to walk back from, too weak for its species (-1: none). */
    private int tooWeakFor = -1;
    /** Army on paper while far (the minions' species) and the heroes deployed (at most HeroRoster.MAX_DEPLOYED). */
    public final List<AnimalType> stored = new ArrayList<>();
    public final List<AnimalType> deployed = new ArrayList<>();
    private final double[] heroRespawn = new double[AnimalType.count()];
    public double respawnTimer;
    public boolean dead;
    /** What it is doing (debug panel, leaderboard). */
    /** What it is doing, and its text for the log and the debug panel: see {@link #doing}. */
    Act act = Act.START;
    public String goal = Act.START.words;
    public final double[] abilityCooldown = new double[Abilities.COUNT];
    /** Its dash, the player's rule: a 0.2 s burst at 3.2 times the speed, unhurt while it lasts. */
    public double dashTimer, dashCooldown;
    /** Creatures tamed and lost while live, and all the experience earned (test logs of the autopilot). */
    public int dbgTamed, dbgLost;
    private double dbgXp;
    public final BotBrain brain;
    /** Seconds in its current zone, and the paper clocks. */
    public double zoneTime;
    private double packClock, travelX = -1, travelY, autosave, statusLog, wanderX = -1, wanderY, wanderTimer;
    /** Who killed its shaman last (a team), or -1. */
    public int lastKillerTeam = -1;
    /** The player has defeated it at least once (achievement "Last shaman standing"), saved. */
    public boolean beatenByYou;

    public BotShaman(World w, AdventureMode adv, int index) {
        this(w, adv, index, Unit.FIRST_BOT_TEAM + index, Belongings.none());
        this.color = COLORS[index % COLORS.length];
    }

    BotShaman(World w, AdventureMode adv, int index, int team, Belongings has) {
        this.w = w;
        this.adv = adv;
        this.index = index;
        this.team = team;
        army = has.army;
        ranks = has.ranks;
        equipment = has.equipment;
        heroKills = has.heroKills;
        bossBeaten = has.bossBeaten;
        keys = has.keys;
        brain = new BotBrain(this);
    }

    /**
     * A new bot with this personality: at the world's start, level 1, or (not a Traitor, LATE_START_CHANCE) first appearing in
     * zones 2 to maxStartZone, geared for its zone. maxStartZone (1 to 9) is chosen at new game: 1 keeps every rival in zone 1
     * with the player.
     */
    public static BotShaman create(World w, AdventureMode adv, int index, Personality p, Random rnd, int maxStartZone) {
        BotShaman b = new BotShaman(w, adv, index);
        b.personality = p;
        b.name = NAMES[rnd.nextInt(NAMES.length)];
        String[] dr = System.getProperty("jn.luckDare", "").split(",");
        if (dr.length == 2) {
            double lo = Double.parseDouble(dr[0]), hi = Double.parseDouble(dr[1]);
            b.dare = lo * Math.pow(hi / lo, new Random(System.nanoTime() + index).nextDouble());
            System.out.printf(Locale.ROOT, "[DARE] %s takes special fights from ratio %.2f%n", b.name, b.dare);
        }
        // A bot that never attacks on sight may first appear further on (zones 2 to maxStartZone), geared for that zone; a
        // Traitor always starts in zone 1 from zero, like the player
        int zones = adv.info().zones;
        String[] forced = System.getProperty("jn.botStartZones", "").split(",");
        int start = index < forced.length && !forced[index].isBlank() ? Math.max(1, Integer.parseInt(forced[index].trim())) - 1
                : p != Personality.TRAITOR && Math.min(maxStartZone, zones) > 1 && rnd.nextDouble() < LATE_START_CHANCE
                ? 1 + rnd.nextInt(Math.min(maxStartZone, zones) - 1) : 0;
        if (start > 0 && p != Personality.TRAITOR) {
            b.gearFor(Math.min(start, zones - 1), rnd);
        } else {
            b.respawnAt(0);
            b.level = 1;
        }
        b.newsZone = b.zone;
        return b;
    }

    /**
     * First appearance in zone z (> 0) as if it had played there: the zone's entry level (where its weakest species live), the
     * camp ranks of 20 minutes of the zone before, some gold and 2 potions. (the new ladder): the heroes of the zone before's
     * elites, mini bosses and boss, a full army of the zone before's strongest species and as many of its boss's copies as it
     * takes to farm this zone's entrance (at most 8). Its earlier bosses are not marked beaten (no gate opens for it): its home
     * waystone is this zone.
     */
    void gearFor(int z, Random rnd) {
        homeZone = z;
        for (Upgrade u : Upgrade.values()) {
            ranks[u.ordinal()] = Progression.campRank(u, z - 1);
        }
        for (int i = z - 1, n = 0; i >= 0 && n < HeroRoster.MAX_DEPLOYED; i--) {
            AnimalType t = AnimalType.strongestOf(i);
            if (t != null && HeroRoster.canBeHero(t)) {
                heroKills[t.ordinal()] = HeroRoster.killsToUnlock(t);
                n++;
            }
        }
        List<AnimalType> specials = new ArrayList<>(refHeroes(z - 1, true));
        specials.add(AnimalType.bossOfZone(z - 1));
        for (AnimalType t : specials) {
            if (t != null) {
                heroKills[t.ordinal()] = HeroRoster.killsToUnlock(t);
            }
        }
        respawnAt(z);
        gold = Math.round(Item.goldPerMinute(z - 1) * 10);
        potions = 2;
        startArmy(z);
    }

    /**
     * The army of its first appearance in zone z (> 0): a full army of the zone before's strongest species, then as many of
     * that zone's boss copies as it takes to farm zone z's entrance (at most 8). Also after each death while the gate behind
     * its start zone is shut: it cannot walk back to farm the zone before.
     */
    void startArmy(int z) {
        AnimalType top = AnimalType.strongestOf(z - 1), boss = AnimalType.bossOfZone(z - 1);
        stored.clear();
        for (int i = 0, n = Math.max(rank(Upgrade.COMPANIONS), armyCap()); i < n && top != null; i++) {
            stored.add(top);
        }
        for (int copies = 0; copies < 8 && boss != null && !canFarm(z); copies++) {
            if (!stored.isEmpty()) {
                stored.remove(stored.size() - 1);
            }
            stored.add(0, boss);
        }
    }

    /** A late starter whose way back is shut: the gate behind its start zone is still closed (nobody beat that boss). */
    boolean cutOff() {
        return homeZone > 0 && zone == homeZone && !w.host.tileM.isGateOpen(homeZone - 1);
    }

    /** Distinct names for the n bots of a new save. */
    public static String[] pickNames(Random rnd, int n) {
        List<String> pool = new ArrayList<>(List.of(NAMES));
        Collections.shuffle(pool, rnd);
        return pool.subList(0, Math.min(n, pool.size())).toArray(new String[0]);
    }

    // ------------------------------------------------------------------ stats

    public int rank(Upgrade u) {
        return ranks[u.ordinal()];
    }

    public int armyCap() {
        return World.armyCap(level, rank(Upgrade.LEADERSHIP));
    }

    public double shamanMaxHp() {
        return AdventureMode.SHAMAN_HP * Progression.shamanHpMul(level) * (1 + 0.12 * rank(Upgrade.VITALITY)) * equipment.shamanHpMul();
    }

    private double shamanSpeed() {
        return World.SHAMAN_SPEED * (1 + 0.05 * rank(Upgrade.SWIFTNESS));
    }

    /** Its shaman's hit: 12, plus its staff. */
    public double shamanDmg() {
        return equipment.shamanDamage();
    }

    public double minionHpMul() {
        return equipment.armyHpMul();
    }

    public double minionDmgMul() {
        return equipment.armyDmgMul();
    }

    /** Power of a creature or hero on paper x its armor and staff (power = sqrt(health) x damage). */
    double gearPowerMul() {
        return Math.sqrt(minionHpMul()) * minionDmgMul();
    }

    public double captureChance() {
        return Math.min(1, World.CAPTURE_CHANCE + 0.05 * rank(Upgrade.TAMING));
    }

    /** Its chance to tame a creature of species t: elites, mini bosses and bosses always join (the player's rule). */
    double captureChance(AnimalType t) {
        return t.alwaysTamed ? 1 : captureChance();
    }

    public boolean heroUnlocked(AnimalType t) {
        return HeroRoster.canBeHero(t) && HeroRoster.unlockedAfter(t, heroKills[t.ordinal()]);
    }

    static double tamedPower(AnimalType t) {
        return Progression.power(t.tamedHp, t.tamedDmg / t.atk);
    }

    double heroPower(AnimalType t) {
        return tamedPower(t) * Progression.powerOfStatMul(HeroRoster.growth(t, heroKills[t.ordinal()]));
    }

    /** Fights it takes on (paper and live): their Σhp × Σdps at most this share of its own (about 45% hp lost). */
    public static final double FIGHT_RATIO = 0.7;

    /**
     * Lanchester ratio of a fight: (their total health × total damage per second) / (ours). Under 1 we win, losing about 1 -
     * √(1 - r) of our health; over 1 we lose.
     */
    public static double fightRatio(double myHp, double myDps, double hp, double dps) {
        return myHp <= 0 || myDps <= 0 ? Double.MAX_VALUE : hp * dps / (myHp * myDps);
    }

    /** Share of our health a won fight of ratio r costs (Lanchester square law). */
    public static double fightLoss(double r) {
        return r >= 1 ? 1 : 1 - Math.sqrt(1 - r);
    }

    /** {total health, total damage per second} of its side beside its allies: live units (current health) or the paper army. */
    public double[] side() {
        double hp = 0, dps = 0;
        if (unit != null) {
            hp += unit.hp;
            dps += unit.dmg / unit.atkInterval;
            for (Unit m : army.minions) {
                hp += m.dead ? 0 : m.hp;
                dps += m.dead ? 0 : m.dmg / m.atkInterval;
            }
            for (Unit h : army.heroes) {
                hp += h.dead ? 0 : h.hp;
                dps += h.dead ? 0 : h.dmg / h.atkInterval;
            }
        } else {
            hp += shamanMaxHp();
            dps += shamanDmg() / SHAMAN_ATK_SECONDS;
            double hm = minionHpMul(), dm = minionDmgMul();
            for (AnimalType t : stored) {
                hp += t.tamedHp * hm;
                dps += t.tamedDmg / t.atk * dm;
            }
            for (AnimalType t : deployed) {
                double g = HeroRoster.growth(t, heroKills[t.ordinal()]);
                hp += t.heroHp * g * hm;
                dps += t.heroDmg / t.atk * g * dm;
            }
        }
        double kept = w.allies.strength(team);
        return new double[]{hp * kept, dps * kept};
    }

    /** Fight ratio of this health and damage a second against n wild creatures of species t, as strong as this cycle makes them. */
    private double packRatio(double hp, double dps, AnimalType t, double n) {
        return fightRatio(hp, dps, t.hp * w.enemyMul * n, t.dmg * w.enemyMul / t.atk * n);
    }

    /** Fight ratio of its side (paper army) against a wild pack of n creatures of species t. */
    double paperRatio(AnimalType t, double n) {
        double[] s = side();
        double hp = s[0], dps = s[1];
        if (unit == null) {
            // On paper: its shaman's abilities, as in a live fight: one Rally heals its side by a quarter, War Cry (once
            // bought) covers most of the fight. Without them the ladder past zone 1 has rungs no full army of the rung below
            // beats by the fight ratio (sprite -> goblin archer 1.33), so paper bots stalled for an hour
            hp *= 1 + Abilities.RALLY_ARMY_HEAL;
            dps *= warCryMul(FARM_FIGHT_SECONDS);
        }
        return packRatio(hp, dps, t, n);
    }

    /** Average damage multiplier of War Cry (x1.5 damage, x1.2 attack speed for 6 s) over a fight this long, once bought. */
    double warCryMul(double seconds) {
        if (rank(Upgrade.WAR_CRY) <= 0) {
            return 1;
        }
        return 1 + (Abilities.WAR_CRY_DMG * Abilities.WAR_CRY_SPEED - 1) * Math.min(1, Abilities.WAR_CRY_TIME / seconds);
    }

    /** Seconds between two hits of its shaman. */
    private static final double SHAMAN_ATK_SECONDS = 0.6;

    double shamanPower() {
        return Progression.power(shamanMaxHp(), shamanDmg() / SHAMAN_ATK_SECONDS);
    }

    /** Total power: the shaman, the army and the heroes (live units when present, the paper army when far). */
    public double power() {
        double p = shamanPower() * (unit != null ? unit.hpRatio() : 1);
        if (unit != null) {
            for (Unit m : army.minions) {
                p += Army.power(m);
            }
            for (Unit h : army.heroes) {
                p += Army.power(h);
            }
        } else {
            double g = gearPowerMul();       // Its armor and staff
            for (AnimalType t : stored) {
                p += tamedPower(t) * g;
            }
            for (AnimalType t : deployed) {
                p += heroPower(t) * g;
            }
        }
        return p;
    }

    public int armySize() {
        return unit != null ? army.minions.size() : stored.size();
    }

    /** BalanceSim's win targets of the special fights: an elite 1/2, a mini boss 1/3, a boss 1/5. */
    public static final double ELITE_ODDS = 0.5, MINI_ODDS = 1.0 / 3, BOSS_ODDS = 0.2;

    /**
     * Power of BalanceSim's reference side at a zone's special fights: the shaman at the next zone's entry level, a full army
     * of the zone's strongest species and these heroes, just unlocked.
     */
    static double refPower(int z, List<AnimalType> heroes) {
        int lvl = Progression.entryLevel(z + 1);
        double ref = Progression.expectedArmy(lvl, z) * tamedPower(AnimalType.strongestOf(z))
                + Progression.power(AdventureMode.SHAMAN_HP * Progression.shamanHpMul(lvl), AdventureMode.SHAMAN_DMG / 0.6);
        for (AnimalType h : heroes) {
            ref += tamedPower(h);
        }
        return ref;
    }

    /** The heroes BalanceSim deploys at a zone's mini bosses (its elites) or boss (its elites and mini bosses, the strongest 5). */
    static List<AnimalType> refHeroes(int z, boolean boss) {
        List<AnimalType> out = new ArrayList<>(AnimalType.elitesOf(z));
        if (boss) {
            out.addAll(AnimalType.miniBossesOf(z));
        }
        out.sort((a, b) -> Double.compare(b.rung, a.rung));
        return new ArrayList<>(out.subList(0, Math.min(out.size(), HeroRoster.MAX_DEPLOYED)));
    }

    /**
     * Win odds of a special fight with this power: BalanceSim's target at its reference power, then the live curve:
     * Phi(z(target) + ln(power / reference) / ODDS_SPREAD). Abilities are in the target, so none are added on paper.
     */
    private double odds(double target, double ref) {
        double mine = power() * w.allies.powerKept(team);
        if (dare > 0) {
            return mine / ref >= dare ? 0.95 : 0.01;      // the luck test: fair from its daring up
        }
        return Math.max(0.01, Math.min(0.95, phi(probit(target) + Math.log(mine / ref) / ODDS_SPREAD)));
    }

    /**
     * Spread of live special fights over the power ratio (natural log): 1,096 live elite fights (LK1-16) went from
     * 20% to 80% won between ratios 0.15 and 0.38 (fit sigma 0.53); the sim's luck alone is 0.28 x 1.5 = 0.42.
     */
    static final double ODDS_SPREAD = 0.5;

    /** Standard normal distribution function (Abramowitz-Stegun 7.1.26, error under 1.5e-7). */
    static double phi(double x) {
        double t = 1 / (1 + 0.3275911 * Math.abs(x) / Math.sqrt(2));
        double y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t
                * Math.exp(-x * x / 2);
        return x < 0 ? (1 - y) / 2 : (1 + y) / 2;
    }

    /** Inverse of phi (bisection; p in 0..1). */
    static double probit(double p) {
        double lo = -8, hi = 8;
        for (int i = 0; i < 50; i++) {
            double mid = (lo + hi) / 2;
            if (phi(mid) < p) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return (lo + hi) / 2;
    }

    /**
     * Win odds against this elite, mini boss or boss by a formula, where the simulator is left out: from the win rate BalanceSim
     * measured for it (creatures.csv column win), or its kind's first target where none is. Those rates leave out the pace of the
     * game (AnimalType.GUARD_POWER), so it counts here, like a guard made stronger by the cycle or by hand (Tune tab).
     */
    public double oddsAgainst(AnimalType foe) {
        double win = foe.win > 0 ? foe.win : foe.isElite() ? ELITE_ODDS : foe.isMiniBoss() ? MINI_ODDS : BOSS_ODDS;
        double byHand = Math.sqrt(Tuning.mul(foe, Tuning.WILD_HP)) * Tuning.mul(foe, Tuning.WILD_DMG)
                * Tuning.mul(foe, Tuning.ATTACK_SPEED);
        double ref = foe.isElite() ? refPower(foe.zone, List.of()) : refPower(foe.zone, refHeroes(foe.zone, !foe.isMiniBoss()));
        return odds(win, ref * byHand * AnimalType.GUARD_POWER[foe.zone] * Progression.power(w.enemyMul, w.enemyMul));
    }

    /** Win odds against the hardest of a zone's elites (the reference: a full army of the zone's strongest species). */
    public double eliteOdds(int z) {
        double p = 1;
        for (AnimalType e : AnimalType.elitesOf(z)) {
            p = Math.min(p, fightOdds(e));
        }
        return p;
    }

    /** Win odds of a boss fight in its zone (the reference adds the zone's elite and mini boss heroes). */
    public double bossOdds(int z) {
        return fightOdds(AnimalType.bossOfZone(z));
    }

    /**
     * Bots judge elite, mini boss and boss fights with the balance sim: the formula above gave 45-60% for Elder Stag fights they
     * won 17% of (AF, 82 fights), and 25-45% for Rat King fights they won 9% of (44). On paper too: by the formula a rival out of
     * the player's sight beat the Ember Dragon in 6 hours, a live one in 14. -Djn.simOdds=false goes back to it (to compare).
     */
    static final boolean SIM_ODDS = !"false".equals(System.getProperty("jn.simOdds"));
    /** Sim fights an estimate runs (about 4 ms). */
    static final int SIM_ODDS_TRIALS = 32;
    /** Game seconds an estimate is kept, unless its level, army or heroes change. */
    static final double SIM_ODDS_EVERY = 15;
    /**
     * Every estimate starts the sim's draws from this seed: with fresh draws each time, a bot waiting below 45% asked again
     * every 15 s and went at its first lucky answer (AG: Rat King fights it put at 45-60% started at 41% and were won 35%). Now
     * only a change of its side changes the answer.
     */
    static final long SIM_ODDS_SEED = 42053;
    private final double[] simOddsValue = new double[AnimalType.count()], simOddsAt = new double[AnimalType.count()];
    private final long[] simOddsKey = new long[AnimalType.count()];
    /** What a won fight leaves of its creatures: the share of them, and of their power (the strong ones fall last). */
    private final double[] simLeft = new double[AnimalType.count()], simPowerLeft = new double[AnimalType.count()];
    private final int[] simOddsArmy = new int[AnimalType.count()];     // its creatures then
    private double lastSimAt = -1;      // when it last worked out a fight

    /** True when the odds of this fight come from the sim: an elite, a mini boss or a zone boss (not in the luck test). */
    private boolean usesSim(AnimalType foe) {
        return SIM_ODDS && dare <= 0 && foe != null && (foe.isElite() || foe.isMiniBoss() || foe.isZoneBoss());
    }

    /** The odds it goes by: {@link #simOdds}, or the formula where the sim is left out. */
    public double fightOdds(AnimalType foe) {
        return usesSim(foe) ? simOdds(foe) : oddsAgainst(foe);
    }

    /** An ally this close (tiles) comes along: it counts in the odds, and the ally counts it in its own. */
    static final double BESIDE_TILES = 30;

    /** The allied sides whose shaman stands close enough to fight at its side, as a bit mask. */
    private int alliesBeside() {
        int mask = 0;
        for (int o = 0; o < Diplomacy.TEAMS; o++) {
            mask |= o != team && w.diplomacy.allied(team, o) && standsBeside(o) ? 1 << o : 0;
        }
        return mask;
    }

    /** That side's shaman is close to its own, both on the map or both on paper. */
    private boolean standsBeside(int o) {
        if (unit != null) {
            Unit s = w.diplomacy.shamanUnit(o);
            return s != null && s.distanceTo(unit) < w.ts * BESIDE_TILES;
        }
        BotShaman ally = w.botOfTeam(o);
        return ally != null && ally.unit == null && !ally.dead && Math.hypot(ally.x - x, ally.y - y) < w.ts * BESIDE_TILES;
    }

    /** Its shaman, creatures and heroes join that side of a fight. */
    private void joins(List<Brawl.Fighter> side) {
        if (unit != null) {
            addSide(side, unit, army, w.allies.strength(team));
        } else {
            addPaperSide(side);
        }
    }

    /** A side as it stands: its shaman first, then its creatures and heroes alive, with the health they have, each times what it keeps. */
    private static void addSide(List<Brawl.Fighter> side, Unit shaman, Army army, double kept) {
        side.add(new Brawl.Fighter(null, false, Math.max(1, shaman.hp) * kept, shaman.dmg * kept, shaman.atkInterval));
        for (Unit m : army.minions) {
            if (!m.dead) {
                side.add(new Brawl.Fighter(m.type, false, Math.max(1, m.hp) * kept, m.dmg * kept, m.atkInterval));
            }
        }
        for (Unit h : army.heroes) {
            if (!h.dead) {
                side.add(new Brawl.Fighter(h.type, true, Math.max(1, h.hp) * kept, h.dmg * kept, h.atkInterval));
            }
        }
    }

    /** Its side on paper: its shaman first, then its creatures and the heroes that are not down, rested. */
    private void addPaperSide(List<Brawl.Fighter> side) {
        double kept = w.allies.strength(team), hm = minionHpMul() * kept, dm = minionDmgMul() * kept;
        side.add(new Brawl.Fighter(null, false, shamanMaxHp() * kept, shamanDmg() * kept, SHAMAN_ATK_SECONDS));
        for (AnimalType t : stored) {
            side.add(new Brawl.Fighter(t, false, t.tamedHp * hm, t.tamedDmg * dm, t.atk));
        }
        for (AnimalType t : deployed) {
            if (heroRespawn[t.ordinal()] <= 0) {
                double g = HeroRoster.growth(t, heroKills[t.ordinal()]);
                side.add(new Brawl.Fighter(t, true, t.heroHp * g * hm, t.heroDmg * g * dm, t.atk));
            }
        }
    }

    /** Heroes that would fight now: alive, or on paper not down. */
    private long heroesUp() {
        return unit != null ? army.heroes.stream().filter(h -> !h.dead).count()
                : deployed.stream().filter(t -> heroRespawn[t.ordinal()] <= 0).count();
    }

    /**
     * BalanceSim's win chance (the debug panel's, with the sim's luck) of its side as it is now, its shaman, creatures and
     * heroes alive with the health they have, against the guard and the escort it spawns with (3 for a boss, 2 for a mini
     * boss), x the cycle's enemy strength. AF (773 live mini boss and boss fights, each replayed from its setup as it
     * started): predicted 12 / 29 / 39 / 50 / 69 / 90%, won 8 / 20 / 36 / 49 / 79 / 95%. Their health now, not full: a
     * hurt army fights as one (at full health the same fights predicted 39 / 51% were won 22 / 42%), so it heals first.
     */
    private double simOdds(AnimalType foe) {
        int i = foe.ordinal(), allies = alliesBeside();
        long key = (((long) level * 64 + armySize()) * 16 + heroesUp()) * 16
                + rank(Upgrade.WAR_CRY) * 4L + rank(Upgrade.SPIRIT_BOLT);
        // Who stands beside it, its armor and staff (zone and level of each)
        key = key * 256 + allies;
        key = key * 53361 + ((equipment.armorZone + 1) * 21L + equipment.armorLevel) * 231 + (equipment.staffZone + 1) * 21L
                + equipment.staffLevel;
        boolean known = simOddsAt[i] > 0, fresh = known && key == simOddsKey[i] && w.time - simOddsAt[i] < SIM_ODDS_EVERY;
        // A fight takes milliseconds to work out, and it compares all the guards of its zone: one a step, or the picture would jerk.
        // An older answer serves meanwhile, but never one from before it lost creatures
        if (fresh || known && lastSimAt == w.time && armySize() >= simOddsArmy[i]) {
            return simOddsValue[i];
        }
        lastSimAt = w.time;
        List<Brawl.Fighter> side = new ArrayList<>();
        joins(side);
        for (int o = 0; o < Diplomacy.TEAMS; o++) {
            if ((allies & 1 << o) != 0) {
                if (o == Unit.TEAM_PLAYER) {
                    addSide(side, w.diplomacy.shamanUnit(o), w.army, w.allies.strength(o));
                } else {
                    w.botOfTeam(o).joins(side);
                }
            }
        }
        int escorts = foe.isZoneBoss() ? 3 : foe.isElite() ? 0 : 2;
        double[] fight = new Brawl(SIM_ODDS_SEED).winChance(side, rank(Upgrade.WAR_CRY) > 0, rank(Upgrade.SPIRIT_BOLT) > 0, foe, 1,
                escorts, w.enemyMul, SIM_ODDS_TRIALS);
        simLeft[i] = fight[1];
        simPowerLeft[i] = fight[3];
        double p = fight[0];
        p = Math.max(0.01, Math.min(0.99, p));
        simOddsValue[i] = p;
        simOddsAt[i] = Math.max(1e-9, w.time);
        simOddsKey[i] = key;
        simOddsArmy[i] = armySize();
        return p;
    }

    /**
     * Odds it calls good for a special fight (0.45); -Djn.fairOdds=<odds> lowers it for the luck test (bots take special fights
     * at every strength, and the [LUCK] log measures how much luck real fights have).
     */
    static final double FAIR_ODDS = Double.parseDouble(System.getProperty("jn.fairOdds", "0.45"));

    /**
     * The luck test's daring (-Djn.luckDare=<lo>,<hi>): each bot takes special fights from its own share of the reference power
     * up, drawn between lo and hi (evenly on a log scale), so the [LUCK] fights spread over every strength. 0 = off (the odds
     * above).
     */
    private double dare;

    /** This mini boss or boss would more likely beat it (never said of a legend, which roams the sea). */
    boolean wouldLoseTo(AnimalType guard) {
        return !guard.isLegend() && fightOdds(guard) < FAIR_ODDS;
    }

    /** Fair odds for a special fight it chooses: good odds, or fair ones after 20 minutes in the zone once its power stops growing. */
    private boolean fairOdds(double p) {
        return fairOdds(p, 0.25);
    }

    /**
     * The same for a fight against foe: after 20 minutes a live bot takes a mini boss or boss on the sim's odds from 1/3 (1/4
     * on the paper formula, whose 25-45% Rat King fights were won 9% of the time live).
     */
    private boolean fairOdds(double p, AnimalType foe) {
        return fairOdds(p, usesSim(foe) ? PATIENT_SIM_ODDS : 0.25);
    }


    static final double PATIENT_SIM_ODDS = 1.0 / 3;

    private boolean fairOdds(double p, double patient) {
        return p >= FAIR_ODDS || (zoneTime > 20 * 60 && p >= Math.min(patient, FAIR_ODDS) && !powerGrowing());
    }

    // ------------------------------------------------------------------ luck log

    /** The elite, mini boss or boss of its zone it fights live, its power over the reference then, and how long it is away. */
    private Unit luckFoe;
    private double luckRatio, luckOdds, luckAway;
    private String luckSetup = "set=";
    /** Its army size and creatures lost so far as the fight starts (a fight it leaves with its army gone is lost). */
    private int luckArmy, luckLost0;
    /** The special fight was one it chose: fair odds as it started. */
    private boolean luckChosen;

    /**
     * In a special fight it chose (fair odds as it started) with the foe alive and near: it fights it out like a player, no
     * retreat on the fight ratio. L4: bots fell back in 159 of 173 mini boss fights they took at 45% or more, and their slow
     * creatures were caught and killed while they ran (3 wins, all where they stayed).
     */
    boolean committed() {
        return luckFoe != null && luckChosen && !luckFoe.dead && unit != null && luckFoe.distanceTo(unit) < w.ts * 12;
    }

    /** Share of its army lost in a fight it leaves at which the fight counts as lost. */
    static final double LUCK_WIPED = 0.7;

    /**
     * Live: a fight with a special of its zone starts (its pack is on, within 7 tiles). The [LUCK] log line at its end
     * (win, loss, or left) holds its power over BalanceSim's reference then: the sim's luck is measured from it.
     */
    void noteSpecialFight(Unit foe) {
        if (foe == luckFoe) {
            return;
        }
        if (luckFoe != null) {
            logLuck("left");
        }
        luckFoe = foe;
        luckAway = 0;
        luckArmy = army.minions.size() + army.heroes.size();
        luckLost0 = dbgLost;
        int z = foe.type.zone;
        double ref = foe.type.isElite() ? refPower(z, List.of()) : refPower(z, refHeroes(z, !foe.type.isMiniBoss()));
        luckRatio = power() * w.allies.powerKept(team) / ref;
        luckOdds = fightOdds(foe.type);
        luckChosen = foe.type.isZoneBoss() ? fairBossOdds() : fairOdds(luckOdds, foe.type);
        luckSetup = setupOf(foe);
    }

    /**
     * Both sides as the fight starts, for BalanceSim luckcal (it replays the fight): S:level:maxHp:hp:dmg:War Cry:Spirit
     * Bolt, then M (army), H (heroes) and F (the foe's pack) as id:maxHp:hp:dmg, separated by |.
     */
    private String setupOf(Unit foe) {
        if (unit == null) {
            return "set=";
        }
        StringBuilder s = new StringBuilder("set=");
        s.append(String.format(Locale.ROOT, "S:%d:%.0f:%.0f:%.1f:%d:%d", level, unit.maxHp, unit.hp, unit.dmg,
                rank(Upgrade.WAR_CRY), rank(Upgrade.SPIRIT_BOLT)));
        for (Unit m : army.minions) {
            s.append(unitTag("M", m));
        }
        for (Unit h : army.heroes) {
            s.append(unitTag("H", h));
        }
        for (Unit f : foe.pack != null ? foe.pack.members : List.of(foe)) {
            if (!f.dead && f.type != null) {
                s.append(unitTag("F", f));
            }
        }
        return s.toString();
    }

    private static String unitTag(String side, Unit u) {
        return String.format(Locale.ROOT, "|%s:%s:%.0f:%.0f:%.2f", side, u.type == null ? "shaman"
                : u.type.id, u.maxHp, Math.max(0, u.hp), u.dmg);
    }

    /** Live, every thought: the fight noted ends when the foe falls, or after 20 s with it over 25 tiles away. */
    void checkLuck(double dt) {
        if (luckFoe == null) {
            return;
        }
        if (luckFoe.dead) {
            Unit k = luckFoe.killer;
            // "other" names the killer (a creature id, "shaman", "bot:<name>" for another bot's side); dead with no killer =
            // its pack despawned far from everyone (World.removePack): it was left
            logLuck(k == null ? "left" : k == unit || k.bot == this ? "win"
                    : "other:" + (k.bot != null ? "bot:" + k.bot.name : k.type == null ? "shaman" : k.type.id));
        } else if (unit != null && luckFoe.distanceTo(unit) > w.ts * 25 && (luckAway += dt) > 20) {
            logLuck("left");
        }
    }

    private void logLuck(String outcome) {
        // A fight it leaves after losing most of the army it came with is a lost fight (its shaman escaped), and so is one
        // another side ends after that (a wild pack or another bot finishes the foe its army could not)
        if ((outcome.equals("left") || outcome.startsWith("other")) && luckArmy > 0 && dbgLost - luckLost0 >= luckArmy * LUCK_WIPED) {
            outcome = "loss";
        }
        AnimalType t = luckFoe.type;
        System.out.printf(Locale.ROOT, "[LUCK] %s %s %s zone %d ratio %.3f odds %.2f %s %s%n", name, t.isElite() ? "elite"
                : t.isMiniBoss() ? "mini" : "boss",
                t.id, t.zone + 1, luckRatio, luckOdds, luckSetup, outcome);
        luckFoe = null;
    }

    /** Ready to fight its zone boss: good odds, or fair odds after a long time in the zone once its power stops growing. */
    public boolean bossReady() {
        if (zone >= Progression.ZONES || bossBeaten[zone] || w.time < bossAt) {
            return false;
        }
        // Not while its power still grows (10% in 5 minutes): fair-odds tries fired during the climb after a plateau, and a
        // lost one sends it back to the zone's entry level with no army
        return fairBossOdds();
    }

    /**
     * Odds it calls good for its zone's boss, and for one it waited for: higher than for the other guards, since the sim is too
     * hopeful there (alone in zones 3 and 4 rivals won 16 of 60 fights it put at 45% or more). From 60% they beat the bosses of
     * zones 4 and 5 in 12 fights instead of 41.
     */
    static final double BOSS_ODDS_GOOD = 0.6, BOSS_ODDS_PATIENT = 0.45;

    private boolean fairBossOdds() {
        double p = bossOdds(zone);
        if (!usesSim(AnimalType.bossOfZone(zone))) {
            return fairOdds(p);
        }
        return p >= BOSS_ODDS_GOOD || zoneTime > 20 * 60 && p >= BOSS_ODDS_PATIENT && !powerGrowing();
    }

    /** How much stronger each kill makes it, and how fast. */
    final Growth growth = new Growth(this);

    /**
     * The elite or mini boss of its zone it goes for: at fair odds, the one that makes it grow the fastest, if that is faster than
     * hunting; null when none is. Once its power has stopped growing, the creatures it catches are lost as fast as they come and only its
     * level helps: it hunts, which brings the most experience, and only goes for a guard whose hero it has not.
     */
    public AnimalType nextGuard() {
        if (zone >= Progression.ZONES) {
            return null;
        }
        AnimalType best = null;
        double most = growth.hunting();
        boolean stalled = zoneTime - peakTime > STALLED;
        for (List<AnimalType> kind : List.of(AnimalType.elitesOf(zone), AnimalType.miniBossesOf(zone))) {
            for (AnimalType guard : kind) {
                double grows = stalled && heroUnlocked(guard) ? -1 : growthFrom(guard);
                if (grows > most) {
                    best = guard;
                    most = grows;
                }
            }
        }
        return best;
    }

    /** How fast it grows by going for that elite or mini boss of its zone; -1 when it does not go now. */
    private double growthFrom(AnimalType guard) {
        int[] spot = lairOf(guard);
        double odds = spot == null || w.time < guardAt[guard.ordinal()] ? 0 : fightOdds(guard);
        if (!fairOdds(odds, guard)) {
            return -1;
        }
        // A won fight leaves some of its creatures, a lost one none
        boolean sim = usesSim(guard);
        odds = sim ? Math.min(1, odds + Growth.BETTER_THAN_SIMULATED) : odds;
        double left = sim ? simLeft[guard.ordinal()] : 1 - lostOnPaper(odds), powerLeft = sim ? simPowerLeft[guard.ordinal()] : left;
        return growth.perMinute(guard, odds, 1 - odds * left, 1 - odds * powerLeft, secondsFor(guard, spot));
    }

    /** Seconds it takes to go to that guard at its lair, to wait for it or call it back, and to fight it. */
    private double secondsFor(AnimalType guard, int[] lair) {
        double walk = adv.roadTiles(x, y, (lair[1] + 0.5) * w.ts, (lair[2] + 0.8) * w.ts) * w.ts / World.SHAMAN_SPEED;
        double wait = guard.isElite() ? adv.spotEliteRespawnLeft(lair[0]) - walk       // nobody calls an elite back
                : Math.min(adv.guardRespawnLeft(lair[0]) - walk, BossCall.SECONDS);
        return walk + Math.max(0, wait) + GUARD_SECONDS;
    }

    /** Seconds a fight against an elite or a mini boss takes, with the rest after it. */
    private static final double GUARD_SECONDS = 40;

    /** Where that elite or mini boss of its zone stands: {its index, col, row}, or null. */
    int[] lairOf(AnimalType guard) {
        return guard.isElite() ? adv.spotOfElite(zone, guard) : adv.guardSpot(zone, guard);
    }

    static final double PAPER_CALL_SECONDS = 60;

    /** Game time from which it goes to its boss's lair again (live, it found the lair empty). */
    private double bossAt;

    /** No boss fight for that many seconds (live: its lair was empty, the boss not back yet). */
    public void bossLater(double seconds) {
        bossAt = Math.max(bossAt, w.time + seconds);
    }

    /** Game time from which it goes for each elite and mini boss again (index = species ordinal). */
    private final double[] guardAt = new double[AnimalType.count()];

    /** No fight with that elite or mini boss for that many seconds (it was not at its lair, or no way led there). */
    public void guardLater(AnimalType guard, double seconds) {
        guardAt[guard.ordinal()] = Math.max(guardAt[guard.ordinal()], w.time + seconds);
    }

    /** It takes on its zone's elites now: fair odds against one. */
    public boolean eliteFair() {
        return zone < Progression.ZONES && !AnimalType.elitesOf(zone).isEmpty() && fairOdds(eliteOdds(zone));
    }

    /**
     * Ready to go on to the next zone: at once when it beat its boss, as a player does; without beating it when the gate is open
     * already and it beats the species behind it. When it had to walk back from there, too weak, only once it beats them.
     */
    public boolean wantsNextZone() {
        int next = zone + 1;
        if (next >= adv.info().zones || !w.host.tileM.isGateOpen(zone)) {
            return false;
        }
        return bossBeaten[zone] && next != tooWeakFor || canFarm(next);
    }

    /** It beat the boss of that zone and the gate it kept is open. */
    private boolean passed(int z) {
        return bossBeaten[z] && w.host.tileM.isGateOpen(z);
    }

    /** The shut gate of its zone it has the whole key of, null when there is none. */
    WorldInfo.Gate gateToOpen() {
        return adv.keys().toOpen(keys, zone);
    }

    /** It sets out for the next zone, which is its own from now on. */
    void goesOn() {
        if (!bossBeaten[zone]) {
            reachedZone = Math.max(reachedZone, zone + 1);
        }
    }

    /** It leaves its zone, too weak for the species there, to farm an earlier one. */
    public void turnsBack() {
        tooWeakFor = zone;
    }

    /** It may heal and shop at zone z's waystone: its first zone, one it reached, or one whose boss before it beat. */
    private boolean hasCamp(int z) {
        return z == homeZone || z == reachedZone || passed(z - 1);
    }

    /** The camps it may use (world pixels): the start's, and the waystones' it has. */
    List<double[]> camps() {
        WorldInfo info = adv.info();
        List<double[]> camps = new ArrayList<>();
        camps.add(new double[]{(info.startCol + 0.5) * w.ts, (info.startRow + 0.9) * w.ts});
        for (int z = 1; z < info.zones; z++) {
            int[] e = hasCamp(z) ? adv.entrance(z) : null;
            if (e != null) {
                camps.add(new double[]{(e[0] + 0.5) * w.ts, (e[1] + 0.9) * w.ts});
            }
        }
        return camps;
    }

    /**
     * It can farm zone z: it beats an average pack of the zone's weakest species within FIGHT_RATIO (the paper rule with its
     * abilities, its creatures at full health). A zone's entrance species need the zone before's boss copies and heroes, so a
     * bot back at a waystone without them walks back to farm the zone before.
     */
    public boolean canFarm(int z) {
        if (z <= 0) {
            return true;
        }
        double hp = shamanMaxHp(), dps = shamanDmg() / 0.6;
        if (unit != null) {
            for (Unit m : army.minions) {
                hp += m.dead ? 0 : m.maxHp;
                dps += m.dead ? 0 : m.dmg / m.atkInterval;
            }
            for (Unit h : army.heroes) {
                hp += h.dead ? 0 : h.maxHp;
                dps += h.dead ? 0 : h.dmg / h.atkInterval;
            }
            hp *= w.allies.strength(team);
            dps *= w.allies.strength(team);
        } else {
            double[] s = side();
            hp = s[0];
            dps = s[1];
        }
        hp *= 1 + Abilities.RALLY_ARMY_HEAL;
        dps *= warCryMul(FARM_FIGHT_SECONDS);
        // The zone's weakest species holds its entrance in tanky packs (wild health x13 and more): beating them is what
        // it takes (species of earlier zones that also live there do not count)
        AnimalType t = AnimalType.weakestOf(z);
        double n = t.averagePack();
        return packRatio(hp, dps, t, n) <= FIGHT_RATIO;
    }

    /** It does this now, to or with `of` (a name, a zone; null: nothing to add). */
    void doing(Act act, Object of) {
        this.act = act;
        goal = act.text(of);
    }

    /** The zone it farms: its own, or the nearest one before it that it can farm, back through open gates. */
    public int farmZone() {
        int z = Math.min(zone, Progression.ZONES - 1);
        while (z > 0 && !canFarm(z) && w.host.tileM.isGateOpen(z - 1)) {
            z--;
        }
        return z;
    }

    /** Game time when it may fight its zone's beaten boss again. */
    private double bossAgainAt;

    /**
     * It fights its zone's beaten boss again, for the rest of its key or for one more copy (copies stack): it cannot go on to the next zone
     * yet, the boss is back, and its odds are fair.
     */
    public boolean bossAgain() {
        return zone + 1 < adv.info().zones && zone < bossBeaten.length && bossBeaten[zone] && w.time >= bossAgainAt && w.time >= bossAt
                && !wantsNextZone() && fairBossOdds();
    }

    private double powerBefore, powerNow, powerAt = -1e9;
    /** Its highest power in this zone, and its time in the zone when it got there; seconds without a higher one: it has stopped growing. */
    private double peak, peakTime;
    private static final double STALLED = 15 * 60;

    /** Its power grew by a tenth or more over the last 5 to 10 minutes. */
    boolean powerGrowing() {
        return powerBefore > 0 && powerNow > powerBefore * 1.1;
    }

    // ------------------------------------------------------------------ progression

    public void gainXp(double amount) {
        xp += amount * (1 + 0.10 * rank(Upgrade.WISDOM));
        dbgXp += amount;
        boolean up = false;
        while (xp >= World.xpToNext(level)) {
            xp -= World.xpToNext(level);
            level++;
            essence += level;
            up = true;
            if (level % 5 == 0) {
                w.event(name + " (" + personality.displayName + ") reached level " + level, color);
            }
        }
        if (up) {
            army.cap = armyCap();
            if (unit != null) {
                double r = unit.hpRatio();
                unit.baseMaxHp = shamanMaxHp();
                unit.maxHp = unit.baseMaxHp;
                unit.hp = Math.max(1, unit.maxHp * Math.max(r, 0.5));
                w.effects.text(unit.x, unit.y - unit.px - 8, name + " level " + level, color, Effects.MEDIUM, 1.5);
            }
        }
    }

    /** Next camp rank worth buying (Leadership first, then Vitality, Taming...), or null. */
    public Upgrade nextPurchase() {
        Upgrade best = null;
        double bestScore = Double.MAX_VALUE;
        for (Upgrade u : Upgrade.values()) {
            int r = rank(u);
            // No rank that adds nothing (at its level's limit)
            if (r >= u.maxRank || u == Upgrade.LEADERSHIP && armyCap() >= World.armyLimit(level)) {
                continue;
            }
            double weight = switch (u) {
                case LEADERSHIP -> 3;
                // Bought first: its creatures of the shaman's level at every start, and the only army at a waystone start
                case COMPANIONS -> 3;
                case VITALITY -> 2;
                case TAMING -> 1.5;
                case WISDOM -> 1.2;
                // War Cry (+50% army damage for 6 s) ends fights before they cost creatures: it buys it early (on paper too,
                // where its fights now count it)
                case WAR_CRY -> 4;
                case SPIRIT_BOLT -> 1.1;
                case FORTUNE -> 1;
                case SWIFTNESS -> 0.8;
                default -> 0.6;
            };
            double score = u.cost(r) / weight;
            if (score < bestScore) {
                bestScore = score;
                best = u;
            }
        }
        return best;
    }

    /** A camp rank it can afford, or a level of its armor or staff. */
    public boolean canBuy() {
        Upgrade u = nextPurchase();
        return u != null && essence >= u.cost(rank(u)) || nextLevel() != null;
    }

    /** Spends its essence at a camp: every rank it can afford, in its order; then its gold on armor and staff levels. */
    public void buyUpgrades() {
        Upgrade u;
        while ((u = nextPurchase()) != null && essence >= u.cost(rank(u))) {
            essence -= u.cost(rank(u));
            ranks[u.ordinal()]++;
            System.out.printf("[BOT] %s bought %s rank %d (essence left %.0f)%n", name, u.name(), rank(u), essence);
        }
        buyLevels();
        army.cap = armyCap();
        if (unit != null) {
            unit.speed = shamanSpeed();
            unit.baseMaxHp = shamanMaxHp();
            double r = unit.hpRatio();
            unit.maxHp = unit.baseMaxHp;
            unit.hp = unit.maxHp * r;
        }
    }

    // ------------------------------------------------------------------ armor and staff

    /** A flock roosting in its zone this season with a piece it wants and can pay for, or -1. */
    public int shopFlock() {
        Merchants m = adv.merchants();
        if (m == null || !wantsPiece(zone)) {
            return -1;
        }
        for (int f = 0; f < Merchants.FLOCKS; f++) {
            if (m.isPlaced(f) && !m.isFlying(f) && m.zone(f) == zone) {
                return f;
            }
        }
        return -1;
    }

    /** It wants zone z's armor or staff: later than its own, and it has the gold. */
    boolean wantsPiece(int z) {
        for (Equipment.Kind k : Equipment.Kind.values()) {
            if (equipment.canBuy(k, z) && gold >= Equipment.buyPrice(z)) {
                return true;
            }
        }
        return false;
    }

    /** Buys zone z's armor and staff, those it can pay for (the armor first). */
    public void buyPieces(int z) {
        for (Equipment.Kind k : Equipment.Kind.values()) {
            int price = Equipment.buyPrice(z);
            if (equipment.canBuy(k, z) && gold >= price) {
                gold -= price;
                equipment.buy(k, z);
                System.out.printf("[BOT] %s bought %s %s (zone %d) for %d gold (gold left %.0f)%n", name, k,
                        Equipment.name(k, z), z + 1, price, gold);
            }
        }
        refreshGear();
    }

    /** Gold it keeps for its zone's pieces it has not bought yet (a flock may come any season). */
    double gearReserve() {
        double r = 0;
        for (Equipment.Kind k : Equipment.Kind.values()) {
            if (zone >= 0 && zone < Equipment.ZONES && equipment.zone(k) < zone) {
                r += Equipment.buyPrice(zone);
            }
        }
        return r;
    }

    /** The next level it buys at a camp: the cheaper of its two pieces, if it keeps its reserve; or null. */
    Equipment.Kind nextLevel() {
        Equipment.Kind best = null;
        int bestPrice = Integer.MAX_VALUE;
        for (Equipment.Kind k : Equipment.Kind.values()) {
            int p = equipment.nextLevelPrice(k);
            if (p > 0 && p < bestPrice) {
                best = k;
                bestPrice = p;
            }
        }
        return best != null && gold - bestPrice >= gearReserve() ? best : null;
    }

    /** Spends its gold on levels of its armor and staff (at a camp). */
    void buyLevels() {
        Equipment.Kind k;
        boolean any = false;
        while ((k = nextLevel()) != null) {
            gold -= equipment.nextLevelPrice(k);
            equipment.upgrade(k);
            any = true;
        }
        if (any) {
            System.out.printf("[BOT] %s armor %s level %d, staff %s level %d (gold left %.0f)%n", name,
                    equipment.armorZone < 0 ? "none" : "zone " + (equipment.armorZone + 1), equipment.armorLevel,
                    equipment.staffZone < 0 ? "none" : "zone " + (equipment.staffZone + 1), equipment.staffLevel, gold);
            refreshGear();
        }
    }

    /** Its live shaman, creatures and heroes take its armor and staff as they are now. */
    void refreshGear() {
        if (unit == null) {
            return;
        }
        double r = unit.hpRatio();
        unit.baseMaxHp = shamanMaxHp();
        unit.maxHp = unit.baseMaxHp;
        unit.hp = unit.maxHp * r;
        unit.baseDmg = shamanDmg();
        unit.dmg = unit.baseDmg;
        for (Unit m : army.minions) {
            if (!m.dead) {
                m.rescale(minionHpMul(), minionDmgMul());
            }
        }
        for (Unit h : army.heroes) {
            if (!h.dead) {
                applyHeroStats(h, h.type);
            }
        }
    }

    /** The heroes it would deploy: its strongest unlocked ones. */
    List<AnimalType> bestHeroes() {
        List<AnimalType> all = new ArrayList<>();
        for (AnimalType t : AnimalType.values()) {
            if (heroUnlocked(t)) {
                all.add(t);
            }
        }
        all.sort((a, b) -> Double.compare(heroPower(b), heroPower(a)));
        return all.subList(0, Math.min(HeroRoster.MAX_DEPLOYED, all.size()));
    }

    public boolean heroesToDeploy() {
        return !deployed.containsAll(bestHeroes());
    }

    /** Power its best heroes would add over those deployed now (a live bot walks back to a hut for it). */
    public double heroGain() {
        double gain = 0;
        for (AnimalType t : bestHeroes()) {
            gain += heroPower(t);
        }
        for (AnimalType t : deployed) {
            gain -= heroPower(t);
        }
        return gain;
    }

    /** At a camp: deploys its best heroes (spawned at once when present). */
    public void deployHeroes() {
        List<AnimalType> best = bestHeroes();
        if (unit != null) {
            for (Unit h : new ArrayList<>(army.heroes)) {
                if (!best.contains(h.type)) {
                    removeUnit(h);
                    army.heroes.remove(h);
                }
            }
        }
        deployed.clear();
        deployed.addAll(best);
        if (unit != null) {
            for (AnimalType t : best) {
                if (heroUnit(t) == null && heroRespawn[t.ordinal()] <= 0) {
                    spawnHero(t);
                }
            }
            army.assignSlots();
        }
    }

    private Unit heroUnit(AnimalType t) {
        for (Unit h : army.heroes) {
            if (h.type == t) {
                return h;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ kills and deaths

    /** Experience of a kill of this species, by the player's rule: less when it is below its level, more in a harder cycle. */
    double xpOf(AnimalType t) {
        return t.xp * w.rewardMul * World.xpLevelMul(w.levelOf(t), level);
    }

    /** A wild creature fell to its side, or to an ally's: the player's rewards, its share of them, and taming when it is its to tame. */
    public void onWildKilled(Unit v, double share, boolean tames) {
        AnimalType t = v.type;
        if (t == null) {
            return;
        }
        double before = heroKills[t.ordinal()];
        earn(t, v.rewardMul, share);
        if (HeroRoster.canBeHero(t)) {
            if (HeroRoster.levelOf(t, heroKills[t.ordinal()]) > HeroRoster.levelOf(t, before)) {
                for (Unit h : army.heroes) { // A hero's level counts at once, like the player's
                    if (h.type == t && !h.dead) {
                        applyHeroStats(h, t);
                    }
                }
            }
        }
        if (Math.random() < (0.035 + 0.02 * rank(Upgrade.HERBALISM)) * share) {
            potions++;
        }
        if (v.boss) {
            bossKills++;
        }
        if (tames && unit != null) {
            tameLive(v);
        } else if (tames) {
            tamePaper(t);
        }
    }

    /** The same for a kill of its own worked out on paper. */
    void onPaperKill(AnimalType t, double share, boolean tames) {
        earn(t, 1, share);
        if (tames) {
            tamePaper(t);
        }
    }

    /** What its share of the death of a creature of species t brings, live or on paper. */
    private void earn(AnimalType t, double mul, double share) {
        kills += share;
        heroKills[t.ordinal()] += share;
        gainXp(xpOf(t) * mul * share);
        essence += t.essence * w.rewardMul * mul * share * (1 + 0.10 * rank(Upgrade.FORTUNE));
        gold += t.gold * w.rewardMul * mul * share;
    }

    /** Taming a wild creature it killed (present): elites and bosses always, others at its capture chance; a full army swaps its weakest. */
    private void tameLive(Unit victim) {
        boolean bossKind = victim.type.boss, always = victim.type.alwaysTamed;
        if (Math.random() >= captureChance(victim.type)) {
            return;
        }
        dbgTamed++;
        Unit m = new Unit(victim.type, team, w.ts);
        if (!bossKind) {
            m.setSize(victim.px / (double) w.ts, w.ts);
        }
        m.baseMaxHp = victim.baseMaxHp * victim.type.tamedHp / victim.type.hp;
        m.baseDmg = victim.baseDmg * victim.type.tamedDmg / victim.type.dmg;
        m.maxHp = 1;
        m.hp = 1;
        m.rescale(minionHpMul(), minionDmgMul());
        m.hp = m.maxHp;
        if (!bossKind) {
            m.atkInterval = victim.atkInterval;
            m.speed = victim.speed;
        }
        w.joinWhereItFell(m, victim, unit);
        if (army.minions.size() >= armyCap()) {
            Unit weakest = army.weakest();
            if (weakest == null || (!always && Army.power(weakest) >= Army.power(m))) {
                return;
            }
            removeUnit(weakest);
            army.minions.remove(weakest);
        }
        addMinionUnit(m);
    }

    /** A unit of its side died (its shaman, a creature, a hero or a summon). */
    public void onUnitDeath(Unit v) {
        if (v == unit) {
            if (System.getProperty("jn.autopilot") != null) { // test log (autopilot only): how it fell
                double[] c = brain.nearestCamp();
                System.out.printf(Locale.ROOT,
                        "[DEATH] %s goal=%s camp=%.1f tiles power=%.0f threatRatio=%.2f army=%d dashCd=%.1f%n", name, goal,
                        Math.hypot(c[0] - v.x, c[1] - v.y) / w.ts, power(), brain.threatRatio(w, v), army.minions.size(), dashCooldown);
            }
            Unit k = v.killer;
            lastKillerTeam = k != null ? k.team : -1;
            String by = k == null ? "?" : k.team == Unit.TEAM_WILD ? (k.type != null ? k.type.displayName : "a wild creature")
                    : w.diplomacy.name(k.team);
            if (k != null && k.bot != null && k.team != team) {
                k.bot.shamanKills++;
                w.event(k.bot.name + " (" + k.bot.personality.displayName + ") defeated " + name + " (" + personality.displayName
                        + ")", k.bot.color);
            }
            if (k != null && k.team == Unit.TEAM_PLAYER) {
                w.rivalsBeaten++;
                Achievements.onRivalDefeated(w, this, w.diplomacy.challengeOf(team) == Unit.TEAM_PLAYER);
                w.event("You defeated " + name + " (" + personality.displayName + ")", Palette.GOLD);
            }
            die(by);
            return;
        }
        if (!v.hero) {
            dbgLost++;
            // Test log (autopilot only)
            if (System.getProperty("jn.autopilot") != null) System.out.printf(Locale.ROOT,
                    "[LOST] %s %s by %s goal=%s army=%d%n", name, v.type == null ? "?" : v.type.id, v.killer == null
                    || v.killer.type == null ? "?" : v.killer.type.id, goal, army.minions.size());
        }
        if (v.hero && v.type != null) {
            heroRespawn[v.type.ordinal()] = HeroRoster.RESPAWN;
        }
        army.remove(v);
        army.assignSlots();
    }

    /** Its shaman fell: its army is lost, it comes back after RESPAWN_SECONDS at its furthest waystone. */
    public void die(String by) {
        if (luckFoe != null) {
            logLuck("loss");
        }
        deaths++;
        w.diplomacy.onShamanDeath(team);
        System.out.printf(Locale.ROOT, "[BOT] %s (%s, level %d) fell to %s%n", name, personality.displayName, level, by);
        if (unit != null) {
            w.effects.text(unit.x, unit.y - unit.px, name + " falls!", color, Effects.LARGE, 2.5);
            for (Unit m : new ArrayList<>(army.minions)) {
                removeUnit(m);
            }
            for (Unit h : new ArrayList<>(army.heroes)) {
                removeUnit(h);
            }
            unit = null;
        }
        army.minions.clear();
        army.heroes.clear();
        stored.clear();
        dead = true;
        respawnTimer = RESPAWN_SECONDS;
        doing(Act.FALLEN, null);
        brain.reset();
    }

    /**
     * Back like a new run: at its furthest waystone, at its own level (a death keeps it, like the player's) or that waystone's
     * if higher, with its camp companions only, like the player's new run. A late starter whose way back is shut gets its start
     * army after it ({@link #startArmy}).
     */
    void respawnAt(int z) {
        zone = z;
        int entry = Math.max(1, Progression.entryLevel(z));
        if (level < entry) {
            level = entry;
            xp = 0;
        }
        double[] spot = spawnSpot(z);
        x = spot[0];
        y = spot[1];
        stored.clear();
        AnimalType companion = Progression.startCompanion(Math.max(0, z), level);   // Its level's in zone 1
        // Its camp companions only, like the player's new run at a waystone; it walks back to farm the zone before (farmZone)
        int n = rank(Upgrade.COMPANIONS);
        for (int i = 0; i < n; i++) {
            stored.add(companion);
        }
        deployed.clear();
        deployed.addAll(bestHeroes());
        Arrays.fill(heroRespawn, 0);
        dead = false;
        zoneTime = 0;
        travelX = -1;
        army.cap = armyCap();
    }

    /**
     * Where it (re)appears in zone z: an open tile in the first fifth of the zone's road, where its weakest species live (the
     * mice of zone 1), at least 15 tiles from the start camp or the zone's waystone; the waystone itself when no such tile is
     * found. Only a tile it can walk to the waystone from (1 respawn in 60 in zone 6 landed in a closed ring of rocks; a rival
     * stayed there for 495 game hours).
     */
    double[] spawnSpot(int z) {
        int[] e = z > 0 ? adv.entrance(z) : new int[]{adv.info().startCol, adv.info().startRow};
        if (e == null) {
            e = new int[]{adv.info().startCol, adv.info().startRow};
        }
        var tm = w.host.tileM;
        boolean[] reach = null;
        for (int i = 0; i < 400; i++) {
            double a = Math.random() * Math.PI * 2, r = 15 + Math.random() * 30;
            int c = e[0] + (int) Math.round(Math.cos(a) * r), row = e[1] + (int) Math.round(Math.sin(a) * r);
            if (tm.zoneAt(c, row) != z || tm.isSolidTile(c, row) || tm.isSolidTile(c, row - 1) || tm.isSolidTile(c + 1, row)
                    || tm.isSolidTile(c - 1, row)) {
                continue;
            }
            if (reach == null) {
                reach = walkableFrom(e[0], e[1], z);
            }
            if (!reach[(c - e[0] + SPAWN_REACH) + (row - e[1] + SPAWN_REACH) * (2 * SPAWN_REACH + 1)]) {
                continue;
            }
            if (adv.roadProgress(z, c, row) <= 0.2) {
                return new double[]{(c + 0.5) * w.ts, (row + 0.8) * w.ts};
            }
        }
        return new double[]{(e[0] + 0.5) * w.ts + (index - 1) * w.ts * 2, (e[1] + 1.8) * w.ts};
    }

    /** How far from the waystone {@link #walkableFrom} looks, in tiles (the spot is 15-45 tiles away). */
    static final int SPAWN_REACH = 80;

    /**
     * The tiles within SPAWN_REACH of (c0, r0) it walks to from there, over open tiles of zone z or below (as
     * its long path search: 4 ways, no zone it has not earned), as a square of 2 * SPAWN_REACH + 1 tiles a side.
     */
    private boolean[] walkableFrom(int c0, int r0, int z) {
        var tm = w.host.tileM;
        int wd = 2 * SPAWN_REACH + 1;
        boolean[] seen = new boolean[wd * wd];
        int[] queue = new int[wd * wd];
        int head = 0, tail = 0;
        int start = SPAWN_REACH + SPAWN_REACH * wd;
        seen[start] = true;
        queue[tail++] = start;
        int[] ddx = {1, -1, 0, 0}, ddy = {0, 0, 1, -1};
        while (head < tail) {
            int cur = queue[head++], cx = cur % wd, cy = cur / wd;
            for (int k = 0; k < 4; k++) {
                int nx = cx + ddx[k], ny = cy + ddy[k];
                if (nx < 0 || ny < 0 || nx >= wd || ny >= wd) {
                    continue;
                }
                int idx = nx + ny * wd, c = c0 - SPAWN_REACH + nx, r = r0 - SPAWN_REACH + ny;
                if (seen[idx] || tm.isSolidTile(c, r) || tm.zoneAt(c, r) > z) {
                    continue;
                }
                seen[idx] = true;
                queue[tail++] = idx;
            }
        }
        return seen;
    }

    /**
     * Highest zone it has earned: its start zone, the zone after the furthest it passed, or the one it went on to without that.
     * Shared side gates can lead it further (a bot fleeing the zone 1 mini boss ran into zone 3 and stayed there): it then still
     * plays this zone, so it walks back to it.
     */
    public int earnedZone() {
        int z = Math.max(homeZone, reachedZone);
        for (int i = 0; i < Math.min(bossBeaten.length, adv.info().zones - 1); i++) {
            if (passed(i)) {
                z = Math.max(z, i + 1);
            }
        }
        return z;
    }

    /** The zone where it stands, never above the one it earned (-1 outside every zone). */
    private int zoneHere() {
        int z = adv.zoneAt(x, y);
        return z < 0 ? z : Math.min(z, earnedZone());
    }

    /** Run time it stepped into a zone it has not earned (NaN while it stands in its own): logged, for the benches. */
    private double strayAt = Double.NaN;

    private void noteStray(int here, int earned) {
        if (here > earned && Double.isNaN(strayAt)) {
            strayAt = w.time;
            System.out.printf("[BOT] %s strays into zone %d (earned: zone %d): walks back%n", name, here + 1, earned + 1);
        } else if (here >= 0 && here <= earned && !Double.isNaN(strayAt)) {
            System.out.printf(Locale.ROOT, "[BOT] %s is back in zone %d after %.0f s astray%n", name, here + 1, w.time - strayAt);
            strayAt = Double.NaN;
        }
    }

    /** It beat the boss of zone z (live or on paper). */
    public void onBossDefeated(int z) {
        if (z < 0 || z >= bossBeaten.length) {
            return;
        }
        boolean first = !bossBeaten[z];
        bossBeaten[z] = true;
        bossAgainAt = w.time + (unit != null ? 0 : PAPER_CALL_SECONDS);    // live it goes and calls it back in its ring
        AnimalType boss = AnimalType.bossOfZone(z);
        w.event(name + " (" + personality.displayName + ") defeated " + (boss != null ? boss.displayName : "the boss of zone " + (z + 1)),
                first ? Palette.GOLD : color);
        say(first ? "Boss down!" : "Again!");
        System.out.printf("[BOT] %s defeated the boss of zone %d%s%n", name, z + 1, first ? " (first time)" : "");
    }

    // ------------------------------------------------------------------ update

    public void update(double dt) {
        for (int i = 0; i < abilityCooldown.length; i++) {
            abilityCooldown[i] = Math.max(0, abilityCooldown[i] - dt);
        }
        dashCooldown = Math.max(0, dashCooldown - dt);
        autosave(dt);
        if (dead) {
            waitForRespawn(dt);
            return;
        }
        Unit p = w.player;
        boolean live = playsLive(p);
        if (unit == null && live && w.time > 1) {
            materialize();
        } else if (unit != null && !live) {
            dematerialize();
        }
        // A rival that plays live waits for its unit (a game's first second) instead of playing that second on paper: in full
        // reality it took boss and elite fights on paper there
        if (unit == null && live) {
            return;
        }
        noteGrowth(dt);
        if (unit != null) {
            liveUpdate(p, dt);
        } else {
            farUpdate(dt);
        }
    }

    /** Its power every 5 minutes: still growing fast, it waits for better odds before a fair-odds boss fight. */
    void noteGrowth(double dt) {
        zoneTime += dt;
        if (w.time - powerAt < 300) {
            return;
        }
        powerBefore = powerNow;
        powerNow = power();
        powerAt = w.time;
        if (powerNow > peak * 1.1 || zoneTime < peakTime) {     // (or in a zone since less time: a new one, or it died)
            peak = powerNow;
            peakTime = zoneTime;
        }
    }

    private void autosave(double dt) {
        if (w.ending || (autosave -= dt) > 0) {     // the run's end is saved: a new cycle may have made it start again
            return;
        }
        autosave = 10;
        save(SaveData.get().bots);
        if (System.getProperty("jn.autopilot") != null && (statusLog -= 10) <= 0) {
            statusLog = 30;
            System.out.println("[BOT] " + summary() + (unit != null ? " (near)" : "") + " tamed=" + dbgTamed + " lost=" + dbgLost
                    + String.format(Locale.ROOT, " earned=%.4e", dbgXp));
        }
    }

    private void waitForRespawn(double dt) {
        respawnTimer -= dt;
        if (respawnTimer > 0) {
            return;
        }
        respawnAt(earnedZone());
        boolean cut = cutOff();
        if (cut) {
            startArmy(zone);
        }
        System.out.printf("[BOT] %s is back at zone %d, level %d%s%n", name, zone + 1, level, cut ? " (way back shut: start army)" : "");
    }

    /** Live near the player, on paper far away; or always live (full reality) or always on paper. */
    private boolean playsLive(Unit p) {
        double dist = p != null && !p.dead ? Math.hypot(p.x - x, p.y - y) / w.ts : Double.MAX_VALUE;
        String m = playMode();
        return m.equals("real") || (!m.equals("paper") && (unit == null ? dist < MATERIALIZE_TILES : dist <= DEMATERIALIZE_TILES));
    }

    /** One step of a rival that stands in the world: where it is, its heroes that come back, then its brain. */
    private void liveUpdate(Unit p, double dt) {
        x = unit.x;
        y = unit.y;
        if (p != null && !p.dead && unit.distanceTo(p) < FogMap.VISION * w.ts) {
            noteSeen();
        }
        noteStray(adv.zoneAt(x, y), earnedZone());
        if (changedZone()) {
            noteZone();
        }
        for (AnimalType t : deployed) {
            int i = t.ordinal();
            if (heroRespawn[i] > 0 && (heroRespawn[i] -= dt) <= 0 && heroUnit(t) == null) {
                spawnHero(t);
                army.assignSlots();
            }
        }
        brain.update(dt);
    }

    /**
     * The zone it plays, from where it stands; past an open side gate into one it has not earned, still its own. The zone before is
     * only ground it crosses on the way to a place in its own or beyond: the shortest way in from zone 8's entrance cuts a corner of zone 7,
     * and a rival turned back to that entrance at each first step out. True: another than before.
     */
    boolean changedZone() {
        int z = zoneHere();
        if (z < 0 || z == zone || z < zone && brain.walk.goesTo(zone)) {
            return false;
        }
        zone = z;
        zoneTime = 0;
        return true;
    }

    /** The player's dash: a 0.2 s burst, unhurt. */
    void dash() {
        dashTimer = 0.2;
        dashCooldown = World.DASH_COOLDOWN * (1 - 0.08 * rank(Upgrade.SWIFTNESS));
        w.effects.ring(unit.x, unit.y, 4, w.ts * 0.9, Rgb.of(200, 230, 255), 0.3);
    }

    /** Casts an ability that is ready. */
    void cast(int ability) {
        abilityCooldown[ability] = Abilities.COOLDOWN[ability];
        w.abilities.cast(ability, unit, army);
    }

    /** A potion on the ground worth walking to now (world pixels), or null: rivals carry theirs. */
    double[] potionToFetch() {
        return null;
    }

    /**
     * How bots play away from the player: "auto" (live within MATERIALIZE_TILES, on paper beyond), "real" (always live: the
     * "full reality" option of a new game) or "paper" (always on paper). -Djn.botsMode overrides it (dev tests).
     */
    public String playMode() {
        String forced = System.getProperty("jn.botsMode");
        if (forced != null && (forced.equals("real") || forced.equals("paper") || forced.equals("auto"))) {
            return forced;
        }
        return adv.botsAlwaysReal ? "real" : "auto";
    }

    // ------------------------------------------------------------------ present (real units)

    private void materialize() {
        Unit s = new Unit(null, team, w.ts);
        s.setSize(1.6, w.ts);
        s.radius = w.ts * 0.32;
        s.baseMaxHp = shamanMaxHp();
        s.baseDmg = shamanDmg();          // With its staff
        s.maxHp = s.baseMaxHp;
        s.hp = s.maxHp;
        s.dmg = shamanDmg();
        s.atkInterval = SHAMAN_ATK_SECONDS;
        s.speed = shamanSpeed();
        s.reach = w.ts * 1.0;
        s.bot = this;
        s.sideColor = color;
        double[] spot = walkableNear(x, y, s);
        s.setPosition(spot[0], spot[1]);
        unit = s;
        w.addUnit(s);
        army.minions.clear();
        army.heroes.clear();
        army.cap = armyCap();
        for (AnimalType t : stored) {
            Unit m = new Unit(t, team, w.ts);
            m.rescale(minionHpMul(), minionDmgMul());
            m.hp = m.maxHp;
            double a = Math.random() * Math.PI * 2;
            m.setPosition(s.x + Math.cos(a) * w.ts, s.y + Math.sin(a) * w.ts * 0.6);
            if (w.isBlocked(m.x, m.y, m)) {
                m.setPosition(s.x, s.y);
            }
            addMinionUnit(m);
        }
        stored.clear();
        for (AnimalType t : deployed) {
            if (heroRespawn[t.ordinal()] <= 0) {
                spawnHero(t);
            }
        }
        army.assignSlots();
        brain.reset();
        say(switch (personality) {
            case KIND -> "Hello there!";
            case TRAITOR -> "Hm. You again.";
            case HONORABLE -> "Well met, shaman.";
            case VENGEFUL -> "...";
            case MERCENARY -> "Swords for hire!";
        });
        System.out.printf(Locale.ROOT, "[BOT] %s appears near the player (level %d, army %d, zone %d)%n", name, level,
                army.minions.size(), zone + 1);
    }

    private void dematerialize() {
        stored.clear();
        for (Unit m : army.minions) {
            stored.add(m.type);
            removeUnit(m);
        }
        for (Unit h : army.heroes) {
            removeUnit(h);
        }
        army.minions.clear();
        army.heroes.clear();
        x = unit.x;
        y = unit.y;
        removeUnit(unit);
        unit = null;
        travelX = -1;
    }

    /** Takes a unit of its side out of the world (no death, no rewards). */
    private void removeUnit(Unit u) {
        w.takeOut(u);
    }

    private void addMinionUnit(Unit m) {
        m.bot = this;
        m.sideColor = color;
        army.minions.add(m);
        army.assignSlots();
        w.addUnit(m);
    }

    /** Health and damage of one of its heroes: the hero's base x its level x this bot's gear. */
    private void applyHeroStats(Unit h, AnimalType t) {
        double g = HeroRoster.growth(t, heroKills[t.ordinal()]);
        h.rescale(g * minionHpMul(), g * minionDmgMul());
    }

    private void spawnHero(AnimalType t) {
        if (unit == null) {
            return;
        }
        Unit h = new Unit(t, team, w.ts);
        h.hero = true;
        h.setSize(t.tamedSize() * HeroRoster.SIZE_MUL, w.ts);
        h.speed = t.speed * HeroRoster.SPEED_MUL;
        h.baseMaxHp = t.heroHp;     // the army copy unless tuned by hand (Tuning)
        h.baseDmg = t.heroDmg;
        h.maxHp = h.hp = t.heroHp;
        applyHeroStats(h, t);
        h.hp = h.maxHp;
        h.bot = this;
        h.sideColor = color;
        double a = Math.random() * Math.PI * 2;
        h.setPosition(unit.x + Math.cos(a) * w.ts, unit.y + Math.sin(a) * w.ts * 0.6);
        if (w.isBlocked(h.x, h.y, h)) {
            h.setPosition(unit.x, unit.y);
        }
        army.heroes.add(h);
        w.addUnit(h);
    }

    private double[] walkableNear(double px, double py, Unit probe) {
        int col = (int) (px / w.ts), row = (int) (py / w.ts);
        for (int r = 0; r < 20; r++) {
            for (int dr = -r; dr <= r; dr++) {
                for (int dc = -r; dc <= r; dc++) {
                    if (Math.max(Math.abs(dr), Math.abs(dc)) != r) {
                        continue;
                    }
                    double cx = (col + dc + 0.5) * w.ts, cy = (row + dr + 0.8) * w.ts;
                    if (!w.isBlocked(cx, cy, probe) && !w.host.tileM.isSolidTile(col + dc, row + dr)) {
                        return new double[]{cx, cy};
                    }
                }
            }
        }
        return new double[]{px, py};
    }

    // ------------------------------------------------------------------ far (on paper)

    /** The species it farms in a zone: the strongest native one whose average pack it beats by FIGHT_RATIO. */
    AnimalType farmSpecies(int z) {
        return farmSpecies(z, FIGHT_RATIO);
    }

    /** The strongest regular species of zone z whose average pack it beats within the fight ratio r. */
    AnimalType farmSpecies(int z, double r) {
        AnimalType best = null;
        for (AnimalType t : AnimalType.natives(z)) {
            if (t.boss || t.isElite()) {
                continue;
            }
            // The live rule (Lanchester: total health x total damage), so paper and live bots climb the same ladder
            if (paperRatio(t, t.averagePack()) <= r) {
                best = t;
            }
        }
        return best != null ? best : AnimalType.weakestOf(z);
    }

    /** The strongest regular species of zone z it beats: aggressive ones within ratio r, passive ones within passive. */
    AnimalType farmSpecies(int z, double r, double passive) {
        AnimalType best = null;
        for (AnimalType t : AnimalType.natives(z)) {
            if (!t.boss && !t.isElite() && paperRatio(t, t.averagePack()) <= (t.aggressive ? r : passive)) {
                best = t;
            }
        }
        return best != null ? best : AnimalType.weakestOf(z);
    }

    /** How far from the middle of its hunting grounds it wanders, on paper (tiles). */
    private static final double WANDER_TILES = 25;

    /**
     * Walks about the grounds of the species it hunts in zone z, as a live rival does, toward another open tile every 20 to 40 s: that is where
     * rivals meet and ally. All over the zone they allied 4 times an hour instead of 22, and the last bosses hardly fell.
     */
    private void wander(int z, double dt) {
        wanderTimer -= dt;
        if (wanderX < 0 || wanderTimer <= 0 || Math.hypot(wanderX - x, wanderY - y) < w.ts) {
            wanderTimer = 20 + Math.random() * 20;
            int[] grounds = adv.groundsOf(farmSpecies(z), z);
            for (int i = 0; i < 20 && grounds != null; i++) {
                double a = Math.random() * Math.PI * 2, r = w.ts * Math.random() * WANDER_TILES;
                double nx = (grounds[0] + 0.5) * w.ts + Math.cos(a) * r, ny = (grounds[1] + 0.5) * w.ts + Math.sin(a) * r;
                int c = (int) (nx / w.ts), row = (int) (ny / w.ts);
                if (adv.zoneAt(nx, ny) == z && !w.host.tileM.isSolidTile(c, row) && !w.host.tileM.isSolidTile(c, row - 1)) {
                    wanderX = nx;
                    wanderY = ny;
                    break;
                }
            }
        }
        if (wanderX >= 0) {
            double dx = wanderX - x, dy = wanderY - y, d = Math.hypot(dx, dy);
            double s = FAR_SPEED * (d > w.ts * WANDER_TILES * 2 ? 1 : 0.35) * dt;       // at hunting pace once it is there
            if (d > s) {
                x += dx / d * s;
                y += dy / d * s;
            }
        }
    }

    /** One step of a rival on paper: the first of these that has something to do is the step. */
    private void farUpdate(double dt) {
        int z = Math.max(0, Math.min(adv.info().zones - 1, zone));
        if (farHunt(dt) || farTravel(dt)) {
            return;
        }
        farShopping();
        WorldInfo.Gate gate = gateToOpen();
        if (gate != null) {
            adv.keys().open(gate, this);        // on paper it stands at the gate at once, like at its camp
        }
        if (farBoss(z) || farGoOn(z) || farGuardFight() || farGoBack(z)) {
            return;
        }
        // It walks about the grounds of its prey while it hunts, so it can be met there
        wander(z, dt);
        farFarm(z, dt);
        farElites(z, dt);
        if (dead) {
            return;
        }
        // Wander a little around its zone
        x += (Math.random() - 0.5) * w.ts * dt;
        y += (Math.random() - 0.5) * w.ts * dt;
    }

    /** A rival it attacks or holds a grudge against: it walks to it, and two far shamans fight on paper. */
    private boolean farHunt(double dt) {
        int foe = w.diplomacy.huntTarget(this);
        double[] fp = foe >= 0 ? w.diplomacy.position(foe) : null;
        if (fp == null) {
            return false;
        }
        double dx = fp[0] - x, dy = fp[1] - y, d = Math.hypot(dx, dy), s = FAR_SPEED * dt;
        BotShaman fb = w.botOfTeam(foe);
        if (d < w.ts * 4 && fb != null && fb.unit == null) {
            paperDuel(fb);
            return true;
        }
        if (d > s) {
            x += dx / d * s;
            y += dy / d * s;
        }
        doing(Act.HUNT, w.diplomacy.name(foe));
        return true;
    }

    /** On its way to the next zone, or back to the one before. */
    private boolean farTravel(double dt) {
        if (travelX < 0) {
            return false;
        }
        double dx = travelX - x, dy = travelY - y, d = Math.hypot(dx, dy);
        if (d < FAR_SPEED * dt) {
            x = travelX;
            y = travelY;
            travelX = -1;
            int nz = zoneHere();
            if (nz >= 0 && nz != zone) {
                zone = nz;
                noteZone();
                zoneTime = 0;
            }
        } else {
            x += dx / d * FAR_SPEED * dt;
            y += dy / d * FAR_SPEED * dt;
        }
        doing(Act.TRAVEL, adv.zoneAt(travelX, travelY) + 1);
        return true;
    }

    private void farShopping() {
        // On paper it reaches a flock roosting in its zone at once, like its camp
        if (shopFlock() >= 0) {
            buyPieces(zone);
        }
        if (canBuy()) {
            buyUpgrades();
        }
        if (heroesToDeploy()) {
            deployHeroes();
        }
    }

    private boolean farBoss(int z) {
        if (!bossReady() && !bossAgain()) {
            return false;
        }
        farBossFight(z);
        return true;
    }

    /** Game time from which it goes for an elite or a mini boss on paper again: when it is done with the last one. */
    private double farGuardAt;
    /**
     * An elite or a mini boss takes this many times longer on paper than it counts on ({@link #secondsFor}): the detours and rests of a live
     * rival. Without them three rivals beat 32 elites an hour, as fast as they come back, against 5 to 20 live.
     */
    static final double FAR_GUARD_TIME = Double.parseDouble(System.getProperty("jn.farGuards", "2"));

    /** An elite or a mini boss, when one makes it grow faster than hunting: it hunts nothing in the time that takes. */
    private boolean farGuardFight() {
        if (w.time < farGuardAt) {
            return true;
        }
        AnimalType guard = nextGuard();
        if (guard == null) {
            return false;
        }
        farGuardAt = w.time + secondsFor(guard, lairOf(guard)) * FAR_GUARD_TIME;
        doing(Act.FIGHT, guard.displayName);
        farSpecialFight(guard, fightOdds(guard));
        if (guard.isElite()) {
            goneOnPaper(guard);
        }
        return true;
    }

    /**
     * An elite it fought is gone from its spot until it comes back, for every rival on paper: each with an elite of its own, three of them
     * beat it three times over and grew that much too fast.
     */
    private void goneOnPaper(AnimalType elite) {
        guardLater(elite, DebugFlags.bossRespawn);
        for (BotShaman other : w.bots) {
            if (!dead && other.unit == null) {
                other.guardLater(elite, DebugFlags.bossRespawn);
            }
        }
    }

    private boolean farGoOn(int z) {
        if (!wantsNextZone() || !setOut(adv.entrance(z + 1))) {
            return false;
        }
        goesOn();
        return true;
    }

    /** Nothing in its zone it can farm (back at a waystone without the boss copies): back to the zone before. */
    private boolean farGoBack(int z) {
        int fz = farmZone();
        if (fz >= z || !setOut(adv.groundsOf(farmSpecies(fz), fz))) {
            return false;
        }
        turnsBack();
        return true;
    }

    /** Sets out for a tile, if there is one. */
    private boolean setOut(int[] tile) {
        if (tile == null) {
            return false;
        }
        travelX = (tile[0] + 0.5) * w.ts;
        travelY = (tile[1] + 0.8) * w.ts;
        return true;
    }

    /** Farms the zone at the player's pace. */
    private void farFarm(int z, double dt) {
        AnimalType t = farmSpecies(z);
        doing(Act.HUNT, t.displayName);
        packClock += dt * FAR_PACKS_PER_MINUTE / 60;
        while (packClock >= 1) {
            packClock -= 1;
            int n = Math.max(1, (int) Math.round(t.averagePack()));
            // The fight costs creatures, as it does live (heroes come back, the shaman heals): each one falls at half the share
            // of health the fight costs
            double loss = fightLoss(paperRatio(t, n)) * 0.5;
            stored.removeIf(s -> Math.random() < loss);
            for (int i = 0; i < n; i++) {
                w.allies.onPaperKill(this, t);
            }
        }
    }

    /**
     * An elite now and then, met as often as a player sees one: it fights it at fair odds and walks around it otherwise (their
     * heroes unlock after 3 defeats, a tamed elite is worth 2-4 of its best species).
     */
    private void farElites(int z, double dt) {
        eliteClock += dt * elitesPerMinute() / 60;
        while (eliteClock >= 1) {
            eliteClock -= 1;
            List<AnimalType> elites = AnimalType.elitesOf(z);
            double p = eliteOdds(z);
            if (!elites.isEmpty() && fairOdds(p)) {
                farSpecialFight(elites.get((int) (Math.random() * elites.size())), p);
                if (dead) {
                    return;
                }
            }
        }
    }

    /** On paper: a creature it killed joins at its capture chance; a full army swaps its weakest. */
    private void tamePaper(AnimalType t) {
        if (Math.random() >= captureChance(t)) {
            return;
        }
        if (stored.size() < armyCap()) {
            stored.add(t);
            return;
        }
        int weakest = -1;
        for (int i = 0; i < stored.size(); i++) {
            if (weakest < 0 || tamedPower(stored.get(i)) < tamedPower(stored.get(weakest))) {
                weakest = i;
            }
        }
        if (weakest >= 0 && tamedPower(stored.get(weakest)) < tamedPower(t)) {
            stored.set(weakest, t);
        }
    }

    /**
     * Elite packs a player sees a minute: one pack in World.NIGHT_ELITE_CHANCE is an elite (1 in 50, as the player's), at night
     * only (11 hours of 24), at about 4 packs a minute (BalanceSim's pace of play). Paper bots fight fewer, bigger packs, so
     * the elites are counted apart. Follows a live save of balance.properties.
     */
    static double elitesPerMinute() {
        return World.NIGHT_ELITE_CHANCE * 4 * 11 / 24;
    }
    private double eliteClock;

    /**
     * An elite or mini boss fight on paper: won at odds p, costing a share of its army that shrinks with the odds (half at even
     * odds); the creature joins (elites too, always); lost = its shaman falls.
     */
    void farSpecialFight(AnimalType foe, double p) {
        System.out.printf(Locale.ROOT, "[BOT] %s fights %s (odds %.0f%%, level %d, army %d)%n", name, foe.displayName, p * 100,
                level, armySize());
        if (Math.random() >= (usesSim(foe) ? p + Growth.BETTER_THAN_SIMULATED : p)) {
            die(foe.displayName);
            return;
        }
        wonOnPaper(foe, usesSim(foe) ? 1 - simLeft[foe.ordinal()] : lostOnPaper(p));
        System.out.printf(Locale.ROOT, "[BOT] %s defeated %s%n", name, foe.displayName);
        int[] lair = foe.isMiniBoss() ? lairOf(foe) : null;
        if (lair != null) {
            adv.keys().onGuardFell(team, adv.keptBy(lair[0]));
        }
    }

    /** Share of its army a guard beaten on paper costs, from the odds. */
    private static double lostOnPaper(double odds) {
        return Math.max(0.1, 0.8 - 0.6 * odds);
    }

    /** What a guard beaten on paper brings, as any kill does, and the share of the army it cost. */
    private void wonOnPaper(AnimalType foe, double lost) {
        int lose = (int) Math.round(stored.size() * lost);
        Collections.shuffle(stored);
        for (int i = 0; i < lose && !stored.isEmpty(); i++) {
            stored.remove(stored.size() - 1);
        }
        w.allies.onPaperKill(this, foe);
    }

    /** A boss fight on paper: won at bossOdds, for the creatures it costs; lost = its shaman falls. */
    void farBossFight(int z) {
        double p = bossOdds(z);
        AnimalType boss = AnimalType.bossOfZone(z);
        System.out.printf(Locale.ROOT, "[BOT] %s fights %s (odds %.0f%%, level %d, army %d)%n", name, boss.displayName, p * 100,
                level, armySize());
        if (Math.random() < p) {
            bossKills++;
            wonOnPaper(boss, usesSim(boss) ? 1 - simLeft[boss.ordinal()] : 0.7);
            onBossDefeated(z);
            w.allies.onBoss(team, z);
        } else {
            die(boss.displayName);
        }
    }

    // ------------------------------------------------------------------ save

    public void save(Properties p) {
        String k = "bot." + index + ".";
        p.setProperty(k + "name", name);
        p.setProperty(k + "personality", personality.name());
        p.setProperty(k + "level", String.valueOf(level));
        p.setProperty(k + "home", String.valueOf(homeZone));
        p.setProperty(k + "reached", String.valueOf(reachedZone));
        p.setProperty(k + "xp", String.valueOf(xp));   // the full number (rounded to a long)
        p.setProperty(k + "essence", String.valueOf(Math.round(essence)));
        p.setProperty(k + "gold", String.valueOf(Math.round(gold)));
        equipment.save(p, k + "gear.");
        p.setProperty(k + "potions", String.valueOf(potions));
        p.setProperty(k + "x", String.valueOf(Math.round(x)));
        p.setProperty(k + "y", String.valueOf(Math.round(y)));
        p.setProperty(k + "zone", String.valueOf(zone));
        p.setProperty(k + "stats", kills + "," + deaths + "," + bossKills + "," + shamanKills);
        p.setProperty(k + "byYou", String.valueOf(beatenByYou));
        p.setProperty(k + "dead", dead ? String.valueOf(Math.round(respawnTimer)) : "-1");
        StringBuilder r = new StringBuilder();
        for (Upgrade u : Upgrade.values()) {
            r.append(u.name()).append(':').append(rank(u)).append(',');
        }
        p.setProperty(k + "ranks", r.toString());
        StringBuilder bosses = new StringBuilder();
        for (boolean b : bossBeaten) {
            bosses.append(b ? '1' : '0');
        }
        p.setProperty(k + "bosses", bosses.toString());
        p.setProperty(k + "keys", GateKeys.write(keys));
        StringBuilder heroes = new StringBuilder();
        for (AnimalType t : AnimalType.values()) {
            if (heroKills[t.ordinal()] > 0) {
                heroes.append(t.id).append(':').append(heroKills[t.ordinal()]).append(',');
            }
        }
        p.setProperty(k + "heroKills", heroes.toString());
        List<AnimalType> armyNow = new ArrayList<>(stored);
        if (unit != null) {
            for (Unit m : army.minions) {
                armyNow.add(m.type);
            }
        }
        p.setProperty(k + "army", ids(armyNow));
        p.setProperty(k + "deployed", ids(deployed));
    }

    private static String ids(List<AnimalType> list) {
        StringBuilder s = new StringBuilder();
        for (AnimalType t : list) {
            s.append(t.id).append(',');
        }
        return s.toString();
    }

    private static void species(String ids, List<AnimalType> into) {
        for (String id : ids.split(",")) {
            AnimalType t = AnimalType.find(id);
            if (t != null) {
                into.add(t);
            }
        }
    }

    /**
     * A new cycle: of each rival the save keeps its name, its personality and whether the player beat it once; its level, army,
     * camp, gear, heroes and bosses are gone, and {@link #load} finds none.
     */
    public static void startAgain(Properties p) {
        for (String key : p.stringPropertyNames()) {
            if (key.startsWith("bot.") && !key.endsWith(".name") && !key.endsWith(".personality") && !key.endsWith(".byYou")) {
                p.remove(key);
            }
        }
    }

    /** Rival `index` of the cycle before, created anew: the same name and personality, from its start. Null when the save has none. */
    public static BotShaman again(World w, AdventureMode adv, int index, Properties p, Random rnd, int maxStartZone) {
        String k = "bot." + index + ".", name = p.getProperty(k + "name");
        if (name == null) {
            return null;
        }
        BotShaman b = create(w, adv, index, Personality.byName(p.getProperty(k + "personality"), Personality.HONORABLE), rnd, maxStartZone);
        b.name = name;
        b.beatenByYou = Boolean.parseBoolean(p.getProperty(k + "byYou", "false"));
        return b;
    }

    /** Loads bot `index` from the save (null when it has none, or only what a new cycle keeps). */
    public static BotShaman load(World w, AdventureMode adv, int index, Properties p) {
        String k = "bot." + index + ".";
        if (p.getProperty(k + "name") == null || p.getProperty(k + "level") == null) {
            return null;
        }
        BotShaman b = new BotShaman(w, adv, index);
        b.name = p.getProperty(k + "name");
        b.personality = Personality.byName(p.getProperty(k + "personality"), Personality.HONORABLE);
        b.level = Math.max(1, num(p, k + "level", 1));
        b.homeZone = num(p, k + "home", 0);
        b.reachedZone = num(p, k + "reached", 0);
        b.xp = Math.max(0, real(p, k + "xp"));
        b.essence = num(p, k + "essence", 0);
        b.gold = num(p, k + "gold", 0);
        b.equipment.load(p, k + "gear.");
        b.potions = num(p, k + "potions", 0);
        b.x = num(p, k + "x", 0);
        b.y = num(p, k + "y", 0);
        b.zone = num(p, k + "zone", 0);
        b.beatenByYou = Boolean.parseBoolean(p.getProperty(k + "byYou", "false"));
        String[] st = p.getProperty(k + "stats", "0,0,0,0").split(",");
        if (st.length >= 4) {
            b.kills = part(st[0]);
            b.deaths = parse(st[1]);
            b.bossKills = parse(st[2]);
            b.shamanKills = parse(st[3]);
        }
        for (String e : p.getProperty(k + "ranks", "").split(",")) {
            String[] kv = e.split(":");
            if (kv.length == 2) {
                for (Upgrade u : Upgrade.values()) {
                    if (u.name().equals(kv[0])) {
                        b.ranks[u.ordinal()] = Math.min(u.maxRank, parse(kv[1]));
                    }
                }
            }
        }
        String bosses = p.getProperty(k + "bosses", "");
        for (int i = 0; i < Math.min(bosses.length(), b.bossBeaten.length); i++) {
            b.bossBeaten[i] = bosses.charAt(i) == '1';
        }
        // A save from before the side gate fix may hold a bot in a zone it has not earned
        GateKeys.read(p.getProperty(k + "keys", ""), b.keys);
        b.zone = Math.min(b.zone, b.earnedZone());
        for (String e : p.getProperty(k + "heroKills", "").split(",")) {
            String[] kv = e.split(":");
            AnimalType t = AnimalType.find(kv[0]);
            if (kv.length == 2 && t != null) {
                b.heroKills[t.ordinal()] = part(kv[1]);
            }
        }
        species(p.getProperty(k + "army", ""), b.stored);
        species(p.getProperty(k + "deployed", ""), b.deployed);
        int deadLeft = num(p, k + "dead", -1);
        if (deadLeft >= 0) {
            b.dead = true;
            b.respawnTimer = deadLeft;
        }
        b.army.cap = b.armyCap();
        if (b.stored.size() > b.army.cap) { // a save from before the limit of 20 or 12: the strongest stay
            b.stored.sort(Comparator.comparingDouble(t -> -tamedPower(t)));
            b.stored.subList(b.army.cap, b.stored.size()).clear();
        }
        b.newsZone = b.zone;
        return b;
    }

    /** A saved count that may hold a part of a kill. */
    private static double part(String s) {
        try {
            return Math.max(0, Double.parseDouble(s.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** A saved number kept whole (a rival's experience passes 10^9 in zone 3 and 10^38 in zone 10; num cut it at 2.1 billion). */
    private static double real(Properties p, String key) {
        try {
            double v = Double.parseDouble(p.getProperty(key, "0"));
            return Double.isFinite(v) ? v : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int num(Properties p, String key, int def) {
        try {
            return (int) Math.round(Double.parseDouble(p.getProperty(key, String.valueOf(def))));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Two far shamans fight on paper: this one wins with odds a² / (a² + b²) of their powers; the winner loses 40% of
     * its army, the loser falls.
     */
    private void paperDuel(BotShaman o) {
        if (o.personality == Personality.KIND && personality != Personality.KIND) {
            o.paperEscape(this);
            return;
        }
        double a = w.diplomacy.power(team), b = w.diplomacy.power(o.team);
        boolean win = Math.random() < a * a / Math.max(1e-9, a * a + b * b);
        BotShaman winner = win ? this : o, loser = win ? o : this;
        System.out.printf(Locale.ROOT, "[BOT] %s and %s fight far away (power %.0f vs %.0f): %s wins%n", name, o.name, a, b, winner.name);
        int lost = (int) Math.round(winner.stored.size() * 0.4);
        for (int i = 0; i < lost && !winner.stored.isEmpty(); i++) {
            winner.stored.remove(winner.stored.size() - 1);
        }
        w.event(winner.name + " (" + winner.personality.displayName + ") defeated " + loser.name + " ("
                + loser.personality.displayName + ")", winner.color);
        winner.shamanKills++;
        loser.die(winner.name);
    }

    /** Kind: caught far away, it runs back to its nearest camp and loses a quarter of its army covering the retreat. */
    private void paperEscape(BotShaman hunter) {
        int lost = (int) Math.round(stored.size() * 0.25);
        for (int i = 0; i < lost && !stored.isEmpty(); i++) {
            stored.remove(stored.size() - 1);
        }
        double[] camp = brain.nearestCamp();
        x = camp[0];
        y = camp[1];
        travelX = -1;
        int z = zoneHere();
        if (z >= 0) {
            zone = z;
        }
        w.diplomacy.kindEscapes(team, hunter.team);
        System.out.printf("[BOT] %s escapes from %s far away (lost %d creatures)%n", name, hunter.name, lost);
        w.event(name + " (" + personality.displayName + ") escaped from " + hunter.name + " (" + hunter.personality.displayName
                + ")", color);
    }

    /** Furthest zone it has been seen in this session (news when it goes further). */
    private int newsZone;

    private void noteZone() {
        if (zone > newsZone) {
            newsZone = zone;
            w.event(name + " (" + personality.displayName + ") reached zone " + (zone + 1), color);
        }
    }

    /** Its last line, shown in a speech bubble above it until bubbleUntil (run time). */
    /** Where the player last saw it (world map), NaN until seen. */
    public double seenX = Double.NaN, seenY;
    /** Run time and level when it was last seen (the world map shows how old its marker is). */
    public double seenAt;
    public int seenLevel;

    /** The player sees it now: its marker moves here. */
    public void noteSeen() {
        seenX = x;
        seenY = y;
        seenAt = w.time;
        seenLevel = level;
    }
    public String bubble;
    public double bubbleUntil;

    private double lastSay = -99;

    /** A line said by its shaman: floating text above it when present (bubbles in 4.5.0), and the log. */
    public void say(String text) {
        if (w.time - lastSay < 2.5) {
            return;
        }
        lastSay = w.time;
        System.out.println("[BOT] " + name + ": " + text);
        bubble = text;
        bubbleUntil = w.time + 3.5;
    }

    /** One line for the debug panel and the leaderboard. */
    public String summary() {
        return String.format(Locale.ROOT, "%s (%s) lv %d, zone %d, army %d/%d, power %s, %s", name, personality.displayName,
                level, zone + 1, armySize(), armyCap(), Text.num(power()), dead ? "back in " + (int) respawnTimer + " s" : goal);
    }
}
