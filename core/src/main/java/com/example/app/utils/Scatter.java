package com.example.app.utils;

/** Chance that a place decides: what looks scattered by hand is the same each time one comes back. */
public final class Scatter {

    private Scatter() {
    }

    /** Always the same number for a place, from 0 to below 1. */
    public static double at(int x, int y, int salt) {
        int h = x * 374761393 + y * 668265263 + salt * 1442695041;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0x1000000;
    }
}
