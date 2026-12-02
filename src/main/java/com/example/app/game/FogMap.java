package com.example.app.game;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Fog of war of an adventure save: which parts of the world the shaman has seen, in cells of
 * {@link #CELL} x {@link #CELL} tiles. Kept per save slot (a small compressed file next to the save) and
 * tied to the world it was explored on: a new world picture starts a new fog.
 */
public final class FogMap {

    /** Tiles per fog cell. */
    public static final int CELL = 4;
    /** Tiles seen around the shaman (a bit more than half a screen). */
    public static final double VISION = 18;

    private static final int MAGIC = 0x4A4E4647; // "JNFG"

    public final int cols, rows;
    public final String worldId;
    private final long[] bits;
    private int explored;
    private int version;
    // Cells revealed since the last drainFresh (for incremental map updates)
    private int[] fresh = new int[256];
    private int freshCount;
    private boolean freshOverflow;

    public FogMap(int tileCols, int tileRows, String worldId) {
        this.cols = Math.max(1, (tileCols + CELL - 1) / CELL);
        this.rows = Math.max(1, (tileRows + CELL - 1) / CELL);
        this.worldId = worldId == null ? "" : worldId;
        this.bits = new long[(cols * rows + 63) / 64];
    }

    public boolean isExploredCell(int cx, int cy) {
        if (cx < 0 || cy < 0 || cx >= cols || cy >= rows) {
            return false;
        }
        int i = cx + cy * cols;
        return (bits[i >>> 6] & (1L << (i & 63))) != 0;
    }

    public boolean isExploredTile(int col, int row) {
        return isExploredCell(Math.floorDiv(col, CELL), Math.floorDiv(row, CELL));
    }

    /** Reveal every cell whose center is within `radius` tiles of (tileX, tileY). True if something new was seen. */
    public boolean reveal(double tileX, double tileY, double radius) {
        int c0 = (int) Math.floor((tileX - radius) / CELL), c1 = (int) Math.floor((tileX + radius) / CELL);
        int r0 = (int) Math.floor((tileY - radius) / CELL), r1 = (int) Math.floor((tileY + radius) / CELL);
        double r2 = radius * radius;
        boolean changed = false;
        for (int cy = Math.max(0, r0); cy <= Math.min(rows - 1, r1); cy++) {
            double dy = (cy + 0.5) * CELL - tileY;
            for (int cx = Math.max(0, c0); cx <= Math.min(cols - 1, c1); cx++) {
                double dx = (cx + 0.5) * CELL - tileX;
                if (dx * dx + dy * dy > r2) {
                    continue;
                }
                int i = cx + cy * cols;
                long mask = 1L << (i & 63);
                if ((bits[i >>> 6] & mask) == 0) {
                    bits[i >>> 6] |= mask;
                    explored++;
                    changed = true;
                    if (freshCount == fresh.length) {
                        if (fresh.length >= 1 << 16) {
                            freshOverflow = true;
                            freshCount = 0;
                        } else {
                            fresh = Arrays.copyOf(fresh, fresh.length * 2);
                        }
                    }
                    if (!freshOverflow) {
                        fresh[freshCount++] = i;
                    }
                }
            }
        }
        if (changed) {
            version++;
        }
        return changed;
    }

    /** Changes every time a cell is revealed. */
    public int version() {
        return version;
    }

    public int exploredCells() {
        return explored;
    }

    /** Hands the cells revealed since the last call to `sink` (cell index = cx + cy * cols). False if too many to list. */
    public boolean drainFresh(java.util.function.IntConsumer sink) {
        boolean ok = !freshOverflow;
        if (ok) {
            for (int i = 0; i < freshCount; i++) {
                sink.accept(fresh[i]);
            }
        }
        freshCount = 0;
        freshOverflow = false;
        return ok;
    }

    // ------------------------------------------------------------------ FILE FORMAT

    public byte[] encode() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (DataOutputStream d = new DataOutputStream(out)) {
            d.writeInt(MAGIC);
            d.writeUTF(worldId);
            d.writeInt(cols);
            d.writeInt(rows);
            ByteArrayOutputStream packed = new ByteArrayOutputStream();
            try (DataOutputStream z = new DataOutputStream(new DeflaterOutputStream(packed))) {
                for (long b : bits) {
                    z.writeLong(b);
                }
            }
            d.writeInt(packed.size());
            packed.writeTo(d);
        }
        return out.toByteArray();
    }

    /** The fog stored in `data`, or null when it belongs to another world (or is damaged). */
    public static FogMap decode(byte[] data, int tileCols, int tileRows, String worldId) {
        try (DataInputStream d = new DataInputStream(new ByteArrayInputStream(data))) {
            if (d.readInt() != MAGIC) {
                return null;
            }
            String id = d.readUTF();
            FogMap fog = new FogMap(tileCols, tileRows, worldId);
            if (!id.equals(fog.worldId) || d.readInt() != fog.cols || d.readInt() != fog.rows) {
                return null;
            }
            byte[] packed = new byte[d.readInt()];
            d.readFully(packed);
            try (DataInputStream z = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(packed)))) {
                for (int i = 0; i < fog.bits.length; i++) {
                    fog.bits[i] = z.readLong();
                    fog.explored += Long.bitCount(fog.bits[i]);
                }
            }
            return fog;
        } catch (IOException e) {
            return null;
        }
    }
}
