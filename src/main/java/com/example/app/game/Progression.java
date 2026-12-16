package com.example.app.game;

/**
 * The species ladder and the expected progression through the 10 zones, shared by the game and the balance
 * simulator.
 * <ul>
 *   <li>Every species sits on a <b>rung</b>, a measure of power: one rung up doubles it. Power is {@link #power}: the
 *   square root of the health times the damage per second, so health and damage both grow by {@link #RUNG_STAT} per
 *   rung (each role keeps its own split, see AnimalType).</li>
 *   <li>4.16.0, the user's new ladder: inside a zone each species is a little stronger than the one before it
 *   ({@link #stepPower}, x1.25 at the zone's start to x2 at its top; zones 1-2: {@link #EVEN_STEP} each, the user); the zone's weakest species is
 *   {@link #ENTRY_STEP} times the zone before's strongest (a hard step: it needs the zone boss's copy or hero).
 *   Elites, mini bosses and the boss sit above the zone's top (see AnimalType.layout).</li>
 *   <li>The shaman enters zone z around level {@link #entryLevel(int)}; levels only raise his health (it follows
 *   the rung he is expected to fight) and the army size.</li>
 * </ul>
 */
public final class Progression {

    public static final int LEVELS_PER_ZONE = 4;
    public static final int ZONES = 10;
    /** Hp and damage gained per rung: sqrt(m) x m = 2, so the power (sqrt(health) x damage per second) doubles. */
    public static final double RUNG_STAT = Math.pow(2, 2.0 / 3);

    /** Power of a creature (since 4.0.0): the square root of its health times its damage per second. */
    public static double power(double hp, double dps) {
        return Math.sqrt(hp) * dps;
    }

    /** Power gained when health and damage are both multiplied by f. */
    public static double powerOfStatMul(double f) {
        return Math.pow(f, 1.5);
    }

    /** Health and damage multiplier (both) that gives this power ratio. */
    public static double statMulOfPower(double ratio) {
        return Math.pow(ratio, 1 / 1.5);
    }

    /** Rungs of a power ratio (log2). */
    public static double rungsOf(double powerRatio) {
        return Math.log(powerRatio) / Math.log(2);
    }

    /**
     * Power of a zone's species over the one before it (4.16.0, the user: x1.1 to x2.5, slow steps inside a zone):
     * STEP_FIRST between its two weakest species, rising evenly to STEP_LAST between its two strongest.
     */
    public static final double STEP_FIRST = 1.25, STEP_LAST = 2.0;
    /** Power of a zone's weakest species over the zone before's strongest (4.16.0; was 2, one rung). */
    public static final double ENTRY_STEP = 2.0;

    /**
     * The user, for zones 1 and 2: "make every normal species twice as strong as the one before" (4.20.35), then "i want a x3
     * ratio between species now" (4.20.36), zone 2's weakest over zone 1's strongest too. Zones 3-10 keep their own steps and start
     * from there (zone 3's weakest species is still ENTRY_STEP times zone 2's strongest).
     */
    public static final int EVEN_ZONES = 2;
    public static final double EVEN_STEP = 3.0;
    /**
     * Zones 3-10: each species, a zone's weakest too, is this much stronger than the one before. x3 since 4.20.55, like zones 1-2 (the user:
     * "less than x4 between every species", with an army growing to 30 by zone 10, World.armyCap). x4 in 4.20.52 (the user, asked how to make the
     * progression like zone 1, chose « x4 a species, packs 1-10 »), x5.3-5.6 in zones 3-5 in 4.20.54; x1.25-x2 inside a zone and ENTRY_STEP
     * into it before.
     */
    public static final double STEEP_STEP = 3.0;

    /** Power of the weakest species of zone z over the strongest of the zone before. */
    private static double entryStep(int z) {
        return z < EVEN_ZONES ? EVEN_STEP : STEEP_STEP;
    }

    /** Power of species `index` (1 to n-1) of a zone of n species over species index-1. */
    public static double stepPower(int zone, int index, int n) {
        if (zone < EVEN_ZONES) {
            return EVEN_STEP;
        }
        return ZONE_STEP[zone] > 0 ? ZONE_STEP[zone] : STEEP_STEP;
    }

    /**
     * A zone's own step between its species (0: STEEP_STEP; its weakest stays STEEP_STEP over the zone before's strongest), for
     * `tools.BalanceSim steps`. 4.20.54 had x5.63, x5.3, x5.27 in zones 3-5 (the user: "fine tune up to zone 5 accordingly to the odds in zone 1
     * and 2"); none since 4.20.55 (the user: "less than x4 between every species").
     */
    private static final double[] ZONE_STEP = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0};

    /** For the balance tool: zone z's step (0 for STEEP_STEP); then AnimalType.layout(). */
    public static void setZoneStep(int z, double step) {
        ZONE_STEP[z] = step;
    }

    private static double slopeStep(int index, int n) {
        if (n <= 2) {
            return STEP_LAST;
        }
        double f = (index - 1) / (double) (n - 2);
        return STEP_FIRST + (STEP_LAST - STEP_FIRST) * f;
    }

    /** First and last rung of each zone's regular species; BASE[ZONES] is where an eleventh zone would start. */
    private static final double[] BASE = new double[ZONES + 1], TOP = new double[ZONES];
    private static final int[] SIZE = new int[ZONES];

    static {
        int[] defaults = new int[ZONES];
        java.util.Arrays.fill(defaults, 10);
        setZoneSizes(defaults);
    }

    private Progression() {
    }

    /** Rung of species `index` of zone z (its weakest is index 0), on a zone of SIZE[z] species starting at `base`. */
    private static double rungIn(int z, double base, int index) {
        double r = base;
        for (int i = 1; i <= index; i++) {
            r += rungsOf(stepPower(z, i, SIZE[z]));
        }
        return r;
    }

    /** Called by {@link AnimalType} with the number of species native to each zone (first zone in creatures.csv). */
    static void setZoneSizes(int[] natives) {
        double b = 0;
        for (int z = 0; z < ZONES; z++) {
            SIZE[z] = Math.max(1, z < natives.length ? natives[z] : 1);
            BASE[z] = b;
            TOP[z] = rungIn(z, b, SIZE[z] - 1);
            b = TOP[z] + rungsOf(entryStep(z + 1));
        }
        BASE[ZONES] = b;
    }

    /** Rung of the regular species of zone z with this index (0 = its weakest). */
    public static double speciesRung(int z, int index) {
        z = clampZone(z);
        return rungIn(z, BASE[z], Math.max(0, Math.min(SIZE[z] - 1, index)));
    }

    private static int clampZone(int z) {
        return Math.max(0, Math.min(ZONES - 1, z));
    }

    /** Rung of the weakest species of zone z. */
    public static double baseRung(int z) {
        return BASE[clampZone(z)];
    }

    /** Rung of the strongest species of zone z. */
    public static double topRung(int z) {
        return TOP[clampZone(z)];
    }

    /** Average rungs between two neighbouring species of zone z (spawn spreads are counted in species). */
    public static double meanStep(int z) {
        z = clampZone(z);
        return SIZE[z] > 1 ? (TOP[z] - BASE[z]) / (SIZE[z] - 1) : 1;
    }

    /** Rung at a share p (0..1) of the way from zone z's weakest species to its strongest, counted in species. */
    public static double rungAtShare(int z, double p) {
        z = clampZone(z);
        double idx = Math.max(0, Math.min(1, p)) * (SIZE[z] - 1);
        int i = (int) Math.floor(idx);
        double a = speciesRung(z, i), b = speciesRung(z, Math.min(SIZE[z] - 1, i + 1));
        return a + (b - a) * (idx - i);
    }

    /** Share (0..1) of the way from zone z's weakest species to its strongest of rung v, counted in species. */
    public static double shareOfRung(int z, double v) {
        z = clampZone(z);
        if (SIZE[z] <= 1) {
            return 0.5;
        }
        for (int i = 1; i < SIZE[z]; i++) {
            double a = speciesRung(z, i - 1), b = speciesRung(z, i);
            if (v <= b + 1e-9) {
                return Math.max(0, (i - 1 + (v - a) / Math.max(1e-9, b - a)) / (SIZE[z] - 1));
            }
        }
        return 1;
    }

    public static int zoneSize(int z) {
        return SIZE[clampZone(z)];
    }

    /** Hp (or damage) multiplier of a rung over rung 0. */
    public static double rungMul(double rung) {
        return Math.pow(RUNG_STAT, rung);
    }

    /** Zone whose level range covers rung v (zone z covers [base(z), base(z+1))). */
    public static int zoneOfRung(double v) {
        for (int z = ZONES - 1; z > 0; z--) {
            if (v >= BASE[z]) {
                return z;
            }
        }
        return 0;
    }

    /** Zone as a real number: 2.5 = halfway through zone 3 (ladder position of a rung). */
    public static double zoneFloat(double v) {
        int z = zoneOfRung(v);
        double span = BASE[z + 1] - BASE[z];
        return z + Math.max(0, (v - BASE[z]) / span);
    }

    /** Expected shaman level when fighting the species of rung v (zone z spans 4 levels). */
    public static double levelAtRung(double v) {
        return 1 + LEVELS_PER_ZONE * zoneFloat(v);
    }

    /**
     * The species of the Companions camp upgrade, one creature a rank at a run's start (4.20.56, the user, #19 "start with
     * +1 tamed creature useless", chose "Match your level"): at the zone 1 start the strongest zone 1 species a shaman of
     * this level is expected to have met ({@link #levelAtRung}: the mouse at level 1, the rabbit at 3, the mole from 4.6;
     * always the mouse before), at a waystone (zone > 0) the zone before's strongest. Rivals the same.
     */
    public static AnimalType startCompanion(int zone, int level) {
        if (zone > 0) {
            AnimalType top = AnimalType.strongestOf(zone - 1);
            return top != null ? top : AnimalType.MOUSE;
        }
        AnimalType best = null;
        for (AnimalType t : AnimalType.natives(0)) {      // weakest first
            if (best == null || levelAtRung(t.rung) <= level + 1e-9) {
                best = t;
            }
        }
        return best != null ? best : AnimalType.MOUSE;
    }

    /** Rung of the species the shaman is expected to fight at this level (continuous, keeps growing past zone 10). */
    public static double rungAtLevel(double level) {
        double zf = Math.max(0, (level - 1) / LEVELS_PER_ZONE);
        int z = Math.min(ZONES - 1, (int) Math.floor(zf));
        return BASE[z] + (zf - z) * (BASE[z + 1] - BASE[z]);
    }

    /**
     * Shaman health multiplier of a level: it follows the creatures' damage one level behind (4.1.0: level L has the
     * health level L-1 had before; levels 1 and 2 share the base health).
     */
    public static double shamanHpMul(int level) {
        return rungMul(rungAtLevel(level - HP_LAG));
    }

    /** Test switch (4.14.0, -Djn.hpLag=0): the shaman's health of its own level instead of the level before. */
    static final int HP_LAG = Integer.getInteger("jn.hpLag", 1);

    /** Level of a run started at the entrance of zone z (waystone), and the expected level when entering it. */
    public static int entryLevel(int z) {
        return 1 + LEVELS_PER_ZONE * Math.max(0, z);
    }

    /** Creature tier (0..9) of zone `zone` in a world of `zones` zones: other sizes are stretched over the 10 tiers. */
    public static int tierOf(int zone, int zones) {
        int last = ZONES - 1;
        if (zones <= 1 || zones == ZONES) {
            return Math.max(0, Math.min(zone, last));
        }
        return Math.max(0, Math.min(last, (int) Math.round(zone * (double) last / (zones - 1))));
    }

    /** Minutes of farming a zone that set the camp upgrade ranks expected there (each upgrade its own minutes). */
    public static final double CAMP_MINUTES = 20;

    /** Spirit Essence of CAMP_MINUTES in zone z (Item.INCOME_PACKS_PER_MINUTE packs a minute, Fortune not counted). */
    public static double campBudget(int z) {
        return CAMP_MINUTES * Item.INCOME_PACKS_PER_MINUTE * AnimalType.PACK_ESSENCE * Math.pow(AnimalType.ZONE_ESSENCE, z);
    }

    /** Most ranks of u that CAMP_MINUTES of zone z's essence buy (z < 0: none). */
    public static int campRank(Upgrade u, int z) {
        if (z < 0) {
            return 0;
        }
        double budget = campBudget(Math.min(z, ZONES - 1));
        int r = 0;
        while (r < u.maxRank && u.totalCost(r + 1) <= budget) {
            r++;
        }
        return r;
    }

    /**
     * Camp ranks {Vitality, Leadership} expected after CAMP_MINUTES in zone k: the species of zone z are met with the
     * ranks of zone z-1 (tierRanks(z - 1)), its boss and mini bosses with those of zone z.
     */
    public static int[] tierRanks(int k) {
        return new int[]{campRank(Upgrade.VITALITY, k), campRank(Upgrade.LEADERSHIP, k)};
    }

    /** Army size expected at a level with the Leadership of 20 minutes in zone `campZone` (-1: none). */
    public static int expectedArmy(int level, int campZone) {
        return World.armyCap(level, tierRanks(campZone)[1]);
    }
}
