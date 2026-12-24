package com.example.app.world;

import java.util.Arrays;

/**
 * Which zone each square of the island belongs to, in cells of a few tiles: the whole island at once, where {@link RegionTiles}
 * only knows the regions around the creatures. Read off the game's thread, for it opens every region's file.
 */
public final class ZoneCells {

    /** Not on any zone's land: the sea, a wall, an islet. */
    public static final int NONE = -1;

    private final int cols;
    private final byte[] zone;
    private int land;

    private ZoneCells(int cols, int rows) {
        this.cols = cols;
        zone = new byte[cols * rows];
        Arrays.fill(zone, (byte) NONE);
    }

    /** Reads the island's zones, `cell` tiles a side to a square. */
    public static ZoneCells read(WorldInfo info, int cell) {
        ZoneCells z = new ZoneCells((info.cols + cell - 1) / cell, (info.rows + cell - 1) / cell);
        for (int ry = 0; ry * WorldFormat.REGION < info.rows; ry++) {
            for (int rx = 0; rx * WorldFormat.REGION < info.cols; rx++) {
                z.add(WorldFormat.readRegion(info.dir, rx, ry)[3], rx * WorldFormat.REGION, ry * WorldFormat.REGION, cell, info);
            }
        }
        for (byte b : z.zone) {
            z.land += b == NONE ? 0 : 1;
        }
        return z;
    }

    private void add(byte[] zones, int col0, int row0, int cell, WorldInfo info) {
        for (int i = 0; i < zones.length; i++) {
            int col = col0 + i % WorldFormat.REGION, row = row0 + i / WorldFormat.REGION, z = zones[i] & 255;
            if (z < info.zones && col < info.cols && row < info.rows) {
                zone[col / cell + row / cell * cols] = (byte) z;
            }
        }
    }

    /** The zone of square i (its column + its row * columns), or {@link #NONE}. */
    public int zoneOf(int i) {
        return zone[i];
    }

    /** How many squares hold land of a zone. */
    public int land() {
        return land;
    }

    public int count() {
        return zone.length;
    }
}
