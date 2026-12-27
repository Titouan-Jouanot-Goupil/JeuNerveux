package com.example.app.game;

import java.util.Properties;

/**
 * The shaman's armor and staff, bought with gold.
 * <ul>
 *   <li>One armor and one staff per zone, sold by the flock roosting in that zone this season ({@link Merchants}). Buying a
 *   later zone's piece replaces the one worn; it starts at level 0, a bit above the old one at level 20.</li>
 *   <li>20 levels a piece, bought with gold at a camp hut.</li>
 *   <li>Army bonus of zone z's piece: {@link #armyBonus}, +2% bought in zone 1 up to +100% for zone 10's at level 20. The armor
 *   makes the army that much tougher and the shaman twice as much ("Twice the army's %"); the staff makes the army's blows that much harder. Half of a
 *   bonus is health or strength, the other half defense or penetration ("Armor gives defense, the staff gives penetration").</li>
 *   <li>The staff adds to the shaman's hit at each level: at level 20 he hits like one tamed creature of the zone's
 *   strongest species ("Like 1 creature"), {@link #staffForce}.</li>
 *   <li>A piece and its 20 levels cost about 2 hours of that zone's gold ("About 2 hours").</li>
 * </ul>
 * A pure bonus, like the gear before it: no wild creature or boss is made stronger for it. Rivals buy them too.
 */
public final class Equipment {

    public enum Kind { ARMOR, STAFF }

    public static final int ZONES = 10, MAX_LEVEL = 20;
    public static final String[] ARMOR_NAMES = {"Woven Grass Vest", "Bark Jerkin", "Reed Scale Coat", "Sandhide Robe", "Redstone Mail",
            "Wolfpelt Cloak", "Frostweave Mantle", "Crystal Plate", "Cinder Hauberk", "Dragonscale Armor"};
    public static final String[] STAFF_NAMES = {"Willow Stick", "Thorn Staff", "Bogwood Staff", "Sunbleached Staff", "Canyon Totem",
            "Stormpeak Staff", "Rime Staff", "Glimmer Rod", "Ember Staff", "Dragonbone Staff"};
    /** Army bonus: ZONE_STEP a zone, BOUGHT for the piece itself, LEVEL_STEP a level (zone 10 at level 20: +100%). */
    public static final double ZONE_STEP = 0.10, BOUGHT = 0.02, LEVEL_STEP = 0.004;
    /** The armor gives the shaman this many times the army's health bonus. */
    public static final double SHAMAN_ARMOR = 2;
    /** Minutes of the zone's gold: buying a piece, then its 20 levels together, each level LEVEL_GROWTH times the one before. */
    public static final double BUY_MINUTES = 30, LEVEL_MINUTES = 90, LEVEL_GROWTH = 1.08;

    /** Zone (0-based) of the armor and staff worn, -1 for none, and their levels (0 to MAX_LEVEL). */
    public int armorZone = -1, armorLevel, staffZone = -1, staffLevel;

    public int zone(Kind k) {
        return k == Kind.ARMOR ? armorZone : staffZone;
    }

    public int level(Kind k) {
        return k == Kind.ARMOR ? armorLevel : staffLevel;
    }

    public boolean has(Kind k) {
        return zone(k) >= 0;
    }

    /** Name of zone z's piece of this kind. */
    public static String name(Kind k, int z) {
        String[] names = k == Kind.ARMOR ? ARMOR_NAMES : STAFF_NAMES;
        return names[Math.max(0, Math.min(names.length - 1, z))];
    }

    /** Army bonus of zone z's piece (0-based, -1 = none) at this level: 0.02 + 0.10 z + 0.004 level. */
    public static double armyBonus(int z, int level) {
        return z < 0 ? 0 : ZONE_STEP * z + BOUGHT + LEVEL_STEP * level;
    }

    /** Damage of a tamed creature of zone z's strongest species (what zone z's staff gives at level 20). */
    public static double creatureForce(int z) {
        AnimalType t = AnimalType.strongestOf(Math.max(0, z));
        return t == null ? 0 : t.tamedForce;
    }

    /**
     * Damage zone z's staff adds to the shaman's hit at this level: the same step every level, from just above the staff
     * before at level 20 to one tamed creature of the zone's strongest species at level 20.
     */
    public static double staffForce(int z, int level) {
        if (z < 0) {
            return 0;
        }
        double low = z == 0 ? 0 : creatureForce(z - 1), high = creatureForce(z);
        return low + (high - low) * (Math.min(MAX_LEVEL, level) + 1) / (MAX_LEVEL + 1);
    }

    /** What a bonus gives in health or strength, 0.41 for +41%: half of it, the other half being points ({@link #pointsOf}). */
    public static double shareOf(double bonus) {
        return Math.sqrt(1 + bonus) - 1;
    }

    /** What a bonus gives in defense or penetration. */
    public static double pointsOf(double bonus) {
        return Points.of(1 + bonus) / 2;
    }

    /** Strength and penetration of the shaman with zone z's staff at this level. */
    public static Stats staffStats(int z, int level) {
        double hit = AdventureMode.SHAMAN_DMG + staffForce(z, level);
        return Stats.of(0, hit, new Points(0, Points.in(hit / AdventureMode.SHAMAN_DMG)));
    }

    /** What the armor and the staff give the army in points: half of their bonus. The other half is health and strength. */
    public Points armyPoints() {
        return new Points(pointsOf(armyBonus(armorZone, armorLevel)), pointsOf(armyBonus(staffZone, staffLevel)));
    }

    /**
     * The defense and the penetration of a shaman of that level: what makes him tougher at each level is mostly defense, as in the species he
     * meets, and his staff lets him go through theirs. His armor gives him twice the army's bonus, half of it in points too.
     */
    public Points shamanPoints(int level) {
        double armor = pointsOf(SHAMAN_ARMOR * armyBonus(armorZone, armorLevel));
        return new Points(Points.in(Progression.shamanToughness(level)) + armor, Points.in(shamanForce() / AdventureMode.SHAMAN_DMG));
    }

    public double armyToughness() {
        return 1 + armyBonus(armorZone, armorLevel);
    }

    public double armyForce() {
        return 1 + armyBonus(staffZone, staffLevel);
    }

    public double shamanToughness() {
        return 1 + SHAMAN_ARMOR * armyBonus(armorZone, armorLevel);
    }

    /** The shaman's hit: his 12, plus the staff's damage. */
    public double shamanForce() {
        return AdventureMode.SHAMAN_DMG + staffForce(staffZone, staffLevel);
    }

    /** Gold for zone z's piece (either kind). */
    public static int buyPrice(int z) {
        return Item.roundPrice(BUY_MINUTES * Item.goldPerMinute(z));
    }

    /** Gold to raise zone z's piece to this level (1 to MAX_LEVEL). */
    public static int levelPrice(int z, int toLevel) {
        double first = LEVEL_MINUTES * (LEVEL_GROWTH - 1) / (Math.pow(LEVEL_GROWTH, MAX_LEVEL) - 1);
        return Item.roundPrice(first * Math.pow(LEVEL_GROWTH, toLevel - 1) * Item.goldPerMinute(z));
    }

    /** Only a later zone's piece is worth buying (an earlier one is weaker even at level 20). */
    public boolean canBuy(Kind k, int z) {
        return z >= 0 && z < ZONES && z > zone(k);
    }

    public void buy(Kind k, int z) {
        if (k == Kind.ARMOR) {
            armorZone = z;
            armorLevel = 0;
        } else {
            staffZone = z;
            staffLevel = 0;
        }
    }

    /** Gold for the next level of the piece worn, or -1 (none, or at level 20). */
    public int nextLevelPrice(Kind k) {
        int z = zone(k), l = level(k);
        return z < 0 || l >= MAX_LEVEL ? -1 : levelPrice(z, l + 1);
    }

    public void upgrade(Kind k) {
        if (k == Kind.ARMOR) {
            armorLevel = Math.min(MAX_LEVEL, armorLevel + 1);
        } else {
            staffLevel = Math.min(MAX_LEVEL, staffLevel + 1);
        }
    }

    public void copyFrom(Equipment o) {
        armorZone = o.armorZone;
        armorLevel = o.armorLevel;
        staffZone = o.staffZone;
        staffLevel = o.staffLevel;
    }

    /** Reads prefix + armor.zone, armor.level, staff.zone, staff.level (a missing zone = none). */
    public void load(Properties p, String prefix) {
        armorZone = clampZone(p.getProperty(prefix + "armor.zone"));
        armorLevel = armorZone < 0 ? 0 : clampLevel(p.getProperty(prefix + "armor.level"));
        staffZone = clampZone(p.getProperty(prefix + "staff.zone"));
        staffLevel = staffZone < 0 ? 0 : clampLevel(p.getProperty(prefix + "staff.level"));
    }

    public void save(Properties p, String prefix) {
        if (armorZone >= 0) {
            p.setProperty(prefix + "armor.zone", String.valueOf(armorZone));
            p.setProperty(prefix + "armor.level", String.valueOf(armorLevel));
        }
        if (staffZone >= 0) {
            p.setProperty(prefix + "staff.zone", String.valueOf(staffZone));
            p.setProperty(prefix + "staff.level", String.valueOf(staffLevel));
        }
    }

    private static int clampZone(String s) {
        try {
            return s == null ? -1 : Math.max(-1, Math.min(ZONES - 1, Integer.parseInt(s.trim())));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static int clampLevel(String s) {
        try {
            return s == null ? 0 : Math.max(0, Math.min(MAX_LEVEL, Integer.parseInt(s.trim())));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
