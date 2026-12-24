package com.example.app.game.bots;

import com.example.app.game.Behaviors;
import com.example.app.game.Projectile;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.util.ArrayList;

/** A live rival's shaman steps out of the way of shots, and dashes through the charges it cannot outrun. */
final class BotDodge {

    private final BotShaman b;

    BotDodge(BotShaman b) {
        this.b = b;
    }

    /** Its shaman steps aside from foe shots, which fly straight (-Djn.dodge=false to test without). */
    static final boolean DODGE = !"false".equals(System.getProperty("jn.dodge"));
    /** Shots looked at: within this many tiles, and their course over the next DODGE_HORIZON seconds. */
    private static final double DODGE_TILES = 7, DODGE_HORIZON = 0.9;
    /** Extra room kept from a shot's path, in tiles. */
    private static final double DODGE_MARGIN = 0.25;
    private static final int DODGE_DIRS = 16;
    private final ArrayList<Projectile> shots = new ArrayList<>();

    /**
     * When a foe shot would hit its shaman on its way this frame, it takes the way (16 directions at full speed, or
     * standing still) that the fewest shots would hit, the closest to its way on a tie. Shots fly straight: their course
     * and its shaman's are straight lines over the next moment, so each check is a closest approach.
     */
    void dodge(World w, Unit u) {
        int bit = 1 << b.team;
        double ts = w.ts, bodyY = u.y - u.px * 0.35, near = ts * DODGE_TILES;
        shots.clear();
        for (Projectile p : w.behaviors.projectiles) {
            if (!p.heal && (w.hostileMask(p.team) & bit) != 0 && Math.abs(p.x - u.x) < near && Math.abs(p.y - bodyY) < near) {
                shots.add(p);
            }
        }
        if (shots.isEmpty()) {
            return;
        }
        double speed = u.speed * u.buffSpeedMul;
        double cur = shotDamage(u, bodyY, u.moveX * speed * u.moveSpeedMul, u.moveY * speed * u.moveSpeedMul, ts);
        if (cur <= 0) {
            return;
        }
        double bestX = 0, bestY = 0, best = shotDamage(u, bodyY, 0, 0, ts) * 1000;
        for (int k = 0; k < DODGE_DIRS; k++) {
            double a = Math.PI * 2 * k / DODGE_DIRS, dx = Math.cos(a), dy = Math.sin(a);
            if (w.isBlocked(u.x + dx * ts * 0.45, u.y + dy * ts * 0.45, u)) {
                continue;
            }
            double s = shotDamage(u, bodyY, dx * speed, dy * speed, ts) * 1000 - (dx * u.moveX + dy * u.moveY);
            if (s < best) {
                best = s;
                bestX = dx;
                bestY = dy;
            }
        }
        if (best >= cur * 1000) {
            return;
        }
        u.moveX = bestX;
        u.moveY = bestY;
        u.moveSpeedMul = Math.max(1, u.moveSpeedMul);
    }

    /** It dashes this long before a blow hits (s), and only for a hit that takes this share of its health. */
    private static final double BLOW_NEAR = 0.1, BLOW_HURTS = 0.1;
    private final ArrayList<Unit> chargers = new ArrayList<>();

    /** The creature whose charge or blast is about to hit its shaman hard, null when none is: a charge goes on until it hits, only a dash is safe. */
    Unit blowArriving(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 4, w.hostileMask(b.team), chargers);
        for (Unit c : chargers) {
            double left = c.distanceTo(u) - c.reach - c.radius - u.radius, speed = c.effectiveSpeed() * Behaviors.DASH_SPEED;
            boolean charge = c.charging && c.target == u && left < speed * BLOW_NEAR;
            if (!c.dead && (charge || c.fuse >= 0 && c.fuse < BLOW_NEAR && inBlast(w, u, c))
                    && c.effectiveDamage() * (charge ? Behaviors.DASH_DMG : 1) > u.hp * BLOW_HURTS) {
                return c;
            }
        }
        return null;
    }

    /** The blast of c, whose fuse burns, will hit its shaman where it stands. */
    private static boolean inBlast(World w, Unit u, Unit c) {
        return c.distanceTo(u) < w.ts * (Behaviors.BLAST_TILES + 0.3) + c.radius + u.radius;
    }

    /** Beside a creature whose fuse burns (it stands still meanwhile), its shaman walks away from it. */
    void leaveBlast(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 4, w.hostileMask(b.team), chargers);
        for (Unit c : chargers) {
            if (!c.dead && c.fuse >= 0 && inBlast(w, u, c)) {
                u.moveToward(u.x * 2 - c.x, u.y * 2 - c.y);
                u.moveSpeedMul = Math.max(1, u.moveSpeedMul);
                return;
            }
        }
    }

    /** Damage of the shots that would hit its shaman moving at (vx, vy) over the next DODGE_HORIZON seconds. */
    private double shotDamage(Unit u, double bodyY, double vx, double vy, double ts) {
        double sum = 0;
        for (Projectile p : shots) {
            double rx = p.x - u.x, ry = p.y - bodyY, wx = p.vx - vx, wy = p.vy - vy;
            double w2 = wx * wx + wy * wy;
            double t = w2 < 1e-6 ? 0 : Math.max(0, Math.min(Math.min(p.life, DODGE_HORIZON), -(rx * wx + ry * wy) / w2));
            double hx = rx + wx * t, hy = ry + wy * t;
            double r = Math.max(u.radius + p.radius + 6, ts * 0.45) + ts * DODGE_MARGIN;
            if (hx * hx + hy * hy < r * r) {
                sum += p.damage;
            }
        }
        return sum;
    }
}
