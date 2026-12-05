package com.example.app.game;

/**
 * The species ladder and the expected progression through the 10 zones, shared by the game and the balance
 * simulator.
 * <ul>
 *   <li>Every species sits on a <b>rung</b>: inside a zone each species is twice as powerful as the one before it.
 *   Power is {@link #power}: the square root of the health times the damage per second, so health and damage both
 *   grow by {@link #RUNG_STAT} per rung (each role keeps its own split, see AnimalType).</li>
 *   <li>The weakest species of a zone sits one rung above the strongest of the previous zone ({@link #ZONE_OVERLAP}
 *   = 0): an army of the previous zone's strongest species needs the zone boss's hero to beat it.</li>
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
    /** The next zone starts this many rungs early (0: its weakest species is one rung above the zone's strongest). */
    public static final double ZONE_OVERLAP = 0;

    /** First rung of each zone; BASE[ZONES] is where an eleventh zone would start. */
    private static final double[] BASE = new double[ZONES + 1];
    private static final int[] SIZE = new int[ZONES];

    static {
        int[] defaults = new int[ZONES];
        java.util.Arrays.fill(defaults, 10);
        setZoneSizes(defaults);
    }

    private Progression() {
    }

    /** Called by {@link AnimalType} with the number of species native to each zone (first zone in creatures.csv). */
    static void setZoneSizes(int[] natives) {
        double b = 0;
        for (int z = 0; z < ZONES; z++) {
            SIZE[z] = Math.max(1, z < natives.length ? natives[z] : 1);
            BASE[z] = b;
            b += SIZE[z] - ZONE_OVERLAP;
        }
        BASE[ZONES] = b;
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
        z = clampZone(z);
        return BASE[z] + SIZE[z] - 1;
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
        return Math.min(World.MAX_ARMY, World.BASE_ARMY + level + tierRanks(campZone)[1]);
    }
}
