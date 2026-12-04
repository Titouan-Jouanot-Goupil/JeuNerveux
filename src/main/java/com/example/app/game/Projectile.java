package com.example.app.game;

import java.awt.*;

/** A shot (arrow, spit, fireball, healing spark...) flying toward a target; homes slightly. */
public final class Projectile {

    public double x, y, vx, vy;
    public final int team;            // team of the shooter: hits the other team
    public final Unit source;
    public Unit target;
    public final double damage;
    public final boolean venom, heal;
    public final Color color;
    public final double radius;
    public double life = 2.2;
    public boolean done;

    public Projectile(Unit source, Unit target, double damage, double speed, Color color, double radius, boolean venom, boolean heal) {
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
        double tx = target.x - x, ty = target.y - target.px * 0.35 - y;
        double len = Math.max(1, Math.hypot(tx, ty));
        vx = tx / len * speed;
        vy = ty / len * speed;
    }

    /** Steer a little toward the target (so moving targets can still be hit). */
    public void steer(double dt) {
        if (target == null || target.dead) {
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
        g2.setColor(color.darker().darker());
        g2.fillOval(sx - r - 1, sy - r - 1, r * 2 + 2, r * 2 + 2);
        g2.setColor(color);
        g2.fillOval(sx - r, sy - r, r * 2, r * 2);
        g2.setColor(Color.WHITE);
        g2.fillRect(sx - 1, sy - 1, 2, 2);
    }
}
