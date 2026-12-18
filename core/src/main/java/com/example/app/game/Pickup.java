package com.example.app.game;

/** A healing potion dropped by a defeated animal. Walk over it to drink it (heals the shaman only). */
public class Pickup {

    public static final double LIFETIME = 30;
    public static final double SELF_HEAL = 0.25;

    public double x, y;
    public double life = LIFETIME;

    public Pickup(double x, double y) {
        this.x = x;
        this.y = y;
    }


}
