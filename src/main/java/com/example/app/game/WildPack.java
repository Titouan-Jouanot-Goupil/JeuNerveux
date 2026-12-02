package com.example.app.game;

import java.util.ArrayList;

/** A group of wild animals sharing a home, an aggro state and a leash. */
public class WildPack {

    public final AnimalType type;
    public final ArrayList<Unit> members = new ArrayList<>();
    public double homeX, homeY;
    public boolean aggro;
    public boolean returning;
    public double leash;
    public int zone = -1;
    public boolean hunting;   // endless waves: chase the player anywhere, never leash

    public WildPack(AnimalType type, double homeX, double homeY, double leash) {
        this.type = type;
        this.homeX = homeX;
        this.homeY = homeY;
        this.leash = leash;
    }

    public boolean isEmpty() {
        return members.isEmpty();
    }
}
