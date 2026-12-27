package com.example.app.game;

import com.example.app.core.Rgb;

import java.util.ArrayList;
import java.util.List;

/**
 * A shot (arrow, spit, fireball, healing spark...). A damage shot flies straight: it aims where its target will be if it keeps
 * going (lead), then never turns, so a target that changes course can dodge it and it can miss. It hits the first foe on its
 * path, and every one behind it when it pierces; one that homes turns toward its foe instead. A healing spark homes on its ally.
 */
public final class Projectile {

    /** A straight shot flies this long past its aim point before it drops (0.2 s: 1.5 tiles at the usual speed). */
    private static final double OVERSHOOT_SECONDS = 0.2;
    /** One that went through a foe flies on this long: 3 tiles. */
    private static final double BEHIND_SECONDS = 0.4;
    /** One that turns toward its foe flies this long: 11 tiles. */
    private static final double HOMING_SECONDS = 1.5;
    /** How sharply a shot turns, a second: a spark in a wide curve, a homing shot at once. */
    private static final double TURN = 5, HOMING_TURN = 12;
    /** Longest lead (seconds of the target's course) a shot aims ahead. */
    private static final double MAX_LEAD = 1.5;

    public double x, y, vx, vy;
    public final int team;            // team of the shooter: hits the other team
    public final Unit source;
    public Unit target;
    /** How hard it hits, or heals. */
    public final double force;
    public final boolean venom, heal;
    public final Rgb color;
    public final double radius;
    public double life = 2.2;
    /** It goes through every foe it hits, and turns toward the one it is after. */
    private boolean pierces, homes;
    /** The foes it went through, which it no longer hits. */
    private final List<Unit> passed = new ArrayList<>(0);

    public Projectile(Unit source, Unit target, double force, double speed, Rgb color, double radius, boolean venom, boolean heal) {
        this.source = source;
        this.target = target;
        this.team = source.team;
        this.force = force;
        this.color = color;
        this.radius = radius;
        this.venom = venom;
        this.heal = heal;
        x = source.x + (source.facingLeft ? -1 : 1) * source.px * 0.25;
        y = source.y - source.px * 0.45;
        double rx = target.x - x, ry = target.y - target.px * 0.35 - y;
        double lead = heal ? 0 : leadTime(rx, ry, target.velX, target.velY, speed);
        double tx = rx + target.velX * lead, ty = ry + target.velY * lead;
        double len = Math.max(1, Math.hypot(tx, ty));
        vx = tx / len * speed;
        vy = ty / len * speed;
        if (!heal) {
            life = Math.min(life, len / speed + OVERSHOOT_SECONDS);
        }
    }

    /**
     * Seconds until a shot at this speed meets a target at (rx, ry) moving at (tvx, tvy): the smallest positive root of
     * |r + v t| = speed t; 0 (aim at it now) when there is none or it is too far ahead.
     */
    static double leadTime(double rx, double ry, double tvx, double tvy, double speed) {
        double a = tvx * tvx + tvy * tvy - speed * speed;
        double b = 2 * (rx * tvx + ry * tvy);
        double c = rx * rx + ry * ry;
        double t;
        if (Math.abs(a) < 1e-6) {
            t = b < 0 ? -c / b : -1;
        } else {
            double disc = b * b - 4 * a * c;
            if (disc < 0) {
                return 0;
            }
            double sq = Math.sqrt(disc);
            double t1 = (-b - sq) / (2 * a), t2 = (-b + sq) / (2 * a);
            t = t1 > 0 && (t2 <= 0 || t1 < t2) ? t1 : t2;
        }
        return t > 0 && t <= MAX_LEAD ? t : 0;
    }

    /** This shot will go through every foe it hits. */
    void pierce() {
        pierces = true;
    }

    /** How hard it hits that foe: a piercing one goes through part of a shell. */
    double forceOn(Unit hit) {
        return pierces ? force * Behaviors.throughShell(hit) : force;
    }

    /** This shot will turn toward its foe as long as it flies, which is longer than one that flies straight. */
    void home() {
        homes = true;
        life = HOMING_SECONDS;
    }

    /** It hit that foe: true when it flies on behind it, for {@link #BEHIND_SECONDS} at least. */
    boolean goesThrough(Unit hit) {
        if (!pierces) {
            return false;
        }
        passed.add(hit);
        life = Math.max(life, BEHIND_SECONDS);
        return true;
    }

    boolean mayHit(Unit u) {
        return !u.dead && !passed.contains(u);
    }

    /** It turns toward its foe, which is no longer there: it needs another one. */
    boolean isLost() {
        return homes && (target == null || !mayHit(target));
    }

    /** Healing sparks steer toward their ally, homing shots toward their foe; the others fly straight. */
    public void steer(double dt) {
        if (!heal && !homes || target == null || target.dead) {
            return;
        }
        double speed = Math.hypot(vx, vy);
        double tx = target.x - x, ty = target.y - target.px * 0.35 - y;
        double len = Math.max(1, Math.hypot(tx, ty));
        double k = Math.min(1, dt * (homes ? HOMING_TURN : TURN));
        vx += (tx / len * speed - vx) * k;
        vy += (ty / len * speed - vy) * k;
        double s = Math.max(1, Math.hypot(vx, vy));
        vx = vx / s * speed;
        vy = vy / s * speed;
    }

}
