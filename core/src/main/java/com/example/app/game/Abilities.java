package com.example.app.game;

import com.example.app.core.Rgb;
import com.example.app.core.Palette;

import java.util.ArrayList;

/**
 * The shaman's active skills (keys 1, 2, 3). Rally is known from the start;
 * War Cry and Spirit Bolt are unlocked in the Shaman Camp.
 */
public final class Abilities {

    public static final int RALLY = 0;
    public static final int WAR_CRY = 1;
    public static final int SPIRIT_BOLT = 2;
    public static final int COUNT = 3;

    public static final String[] NAMES = {"Rally", "War Cry", "Spirit Bolt"};
    public static final double[] COOLDOWN = {30, 40, 16};

    public static final double RALLY_ARMY_HEAL = 0.25;
    public static final double RALLY_SELF_HEAL = 0.15;
    public static final double WAR_CRY_DMG = 1.5;
    public static final double WAR_CRY_SPEED = 1.2;
    public static final double WAR_CRY_TIME = 6;
    public static final double BOLT_RADIUS_TILES = 3;
    /**
     * 4.15.0 (the user): every enemy in the blast takes this share of the caster's own max health (150K health: 15K
     * damage), bosses too; the caster takes nothing. It grows with levels and Vitality, like the shaman's health. Was
     * 4 x the shaman's damage + 8% of each creature's max health (2% on bosses).
     */
    public static final double BOLT_SHAMAN_HP_SHARE = 0.10;

    private static final Rgb HEAL = Rgb.of(120, 255, 150);
    private static final Rgb CRY = Rgb.of(255, 120, 60);
    private static final Rgb CRY_GOLD = Rgb.of(255, 225, 120);
    private static final Rgb BOLT = Rgb.of(150, 200, 255);

    private final World w;
    public final boolean[] unlocked = {true, false, false};
    public final double[] cooldown = new double[COUNT];
    private final ArrayList<Unit> scratch = new ArrayList<>();

    public Abilities(World w) {
        this.w = w;
    }

    public void update(double dt) {
        for (int i = 0; i < COUNT; i++) {
            cooldown[i] = Math.max(0, cooldown[i] - dt);
        }
    }

    public boolean isReady(int i) {
        return unlocked[i] && cooldown[i] <= 0;
    }

    public boolean use(int i) {
        Unit p = w.player;
        if (p == null || p.dead || !isReady(i)) {
            return false;
        }
        cooldown[i] = COOLDOWN[i];
        cast(i, p, w.army);
        return true;
    }

    /** The effect of an ability cast by a shaman (the player or a bot) for its army; cooldowns are the caller's. */
    public void cast(int i, Unit p, Army army) {
        switch (i) {
            case RALLY -> {
                for (Unit u : army.minions) {
                    u.hp = Math.min(u.maxHp, u.hp + u.maxHp * RALLY_ARMY_HEAL);
                }
                for (Unit u : army.heroes) {
                    u.hp = Math.min(u.maxHp, u.hp + u.maxHp * RALLY_ARMY_HEAL);
                }
                p.hp = Math.min(p.maxHp, p.hp + p.maxHp * RALLY_SELF_HEAL);
                w.effects.ring(p.x, p.y, 8, w.ts * 5, HEAL, 0.7);
                w.effects.text(p.x, p.y - p.px - 6, "Rally!", HEAL, Effects.MEDIUM, 1.2);
            }
            case WAR_CRY -> {
                buff(army.minions);
                buff(army.heroes);
                // 4.20.8 (the user, #16): a second, golden shockwave and a burst on every creature it fires up
                w.effects.ring(p.x, p.y, 8, w.ts * 5, CRY, 0.6);
                w.effects.ring(p.x, p.y, 4, w.ts * 3.2, CRY_GOLD, 0.45);
                for (Unit u : army.minions) {
                    w.effects.ring(u.x, u.y, 2, u.px * 0.9, CRY, 0.5);
                }
                for (Unit u : army.heroes) {
                    w.effects.ring(u.x, u.y, 2, u.px * 1.1, CRY_GOLD, 0.6);
                }
                w.effects.text(p.x, p.y - p.px - 6, "War Cry!", CRY, Effects.MEDIUM, 1.2);
            }
            case SPIRIT_BOLT -> {
                double radius = BOLT_RADIUS_TILES * w.ts;
                double dmg = p.maxHp * BOLT_SHAMAN_HP_SHARE;
                w.grid.queryIn(p.x, p.y, radius, w.hostileMask(p.team), scratch);
                for (Unit u : scratch) {
                    if (w.hasLineOfSight(p, u)) {
                        w.damage(u, dmg, p);
                    }
                }
                w.effects.ring(p.x, p.y, 6, radius, BOLT, 0.45);
                w.effects.ring(p.x, p.y, 6, radius * 0.6, Palette.WHITE, 0.3);
            }
            default -> {
            }
        }
    }

    private void buff(ArrayList<Unit> list) {
        for (Unit u : list) {
            u.buffDmgMul = WAR_CRY_DMG;
            u.buffSpeedMul = WAR_CRY_SPEED;
            u.buffTimer = WAR_CRY_TIME;
        }
    }
}
