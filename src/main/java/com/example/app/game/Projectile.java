package com.example.app.game;

import com.example.app.ui.AwtColor;
import com.example.app.core.Rgb;

import java.awt.*;

/**
 * A shot (arrow, spit, fireball, healing spark...). A damage shot flies straight (4.14.0): it aims where its target will
 * be if it keeps going (lead), then never turns, so a target that changes course can dodge it and it can miss. It hits
 * the first foe on its path. A healing spark still homes on its ally.
 */
public final class Projectile {

    /** A straight shot flies this long past its aim point before it drops (0.2 s: 1.5 tiles at the usual speed). */
    private static final double OVERSHOOT_SECONDS = 0.2;
    /** Longest lead (seconds of the target's course) a shot aims ahead. */
    private static final double MAX_LEAD = 1.5;

    public double x, y, vx, vy;
    public final int team;            // team of the shooter: hits the other team
    public final Unit source;
    public Unit target;
    public final double damage;
    public final boolean venom, heal;
    public final Rgb color;
    public final double radius;
    public double life = 2.2;
    public boolean done;

    public Projectile(Unit source, Unit target, double damage, double speed, Rgb color, double radius, boolean venom, boolean heal) {
        this.source = source;
        this.target = target;
        this.team = source.team;
        this.damage = damage;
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

    /** Healing sparks steer toward their ally; damage shots fly straight. */
    public void steer(double dt) {
        if (!heal || target == null || target.dead) {
            return;
        }
        double speed = Math.hypot(vx, vy);
        double tx = target.x - x, ty = target.y - target.px * 0.35 - y;
        double len = Math.max(1, Math.hypot(tx, ty));
        double k = Math.min(1, dt * 5);
        vx += (tx / len * speed - vx) * k;
        vy += (ty / len * speed - vy) * k;
        double s = Math.max(1, Math.hypot(vx, vy));
        vx = vx / s * speed;
        vy = vy / s * speed;
    }

    public void draw(Graphics2D g2, int camX, int camY) {
        int sx = (int) x - camX, sy = (int) y - camY;
        int r = (int) Math.max(3, radius);
        g2.setColor(new Color(0, 0, 0, 70));
        g2.fillOval(sx - r, sy - r + r * 3, r * 2, r);
        g2.setColor(AwtColor.of(color).darker().darker());
        g2.fillOval(sx - r - 1, sy - r - 1, r * 2 + 2, r * 2 + 2);
        g2.setColor(AwtColor.of(color));
        g2.fillOval(sx - r, sy - r, r * 2, r * 2);
        g2.setColor(Color.WHITE);
        g2.fillRect(sx - 1, sy - 1, 2, 2);
    }
}
