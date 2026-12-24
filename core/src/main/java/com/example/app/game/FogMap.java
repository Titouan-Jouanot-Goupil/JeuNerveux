package com.example.app.game;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Fog of war of an adventure save: which parts of the world the shaman has seen, in cells of
 * {@link #CELL} x {@link #CELL} tiles. Kept per save slot (a small compressed file next to the save) and
 * tied to the world it was explored on: a new world picture starts a new fog.
 * <p>
 * Three states (the band "3 times the range"): explored within {@link #VISION} tiles of the shaman, glimpsed within {@link
 * #GLIMPSE} tiles.
 */
public final class FogMap {

    /** Tiles per fog cell. */
    public static final int CELL = 4;
    /** Tiles seen around the shaman (a bit more than half a screen). */
    public static final double VISION = 18;
    /** Tiles glimpsed around the shaman: the see-through fog, 3 times the sight. */
    public static final double GLIMPSE = VISION * 3;

    private static final int MAGIC = 0x4A4E4647; // "JNFG": explored cells only (before 4.20.15)
    private static final int MAGIC2 = 0x4A4E4632; // "JNF2": explored, then glimpsed cells

    public final int cols, rows;
    public final String worldId;
    private final long[] bits;
    private final long[] glimpsed;
    private int explored;
    private int version;
    // Cells revealed or glimpsed since the last drainFresh (for incremental map updates)
    private int[] fresh = new int[256];
    private int freshCount;
    private boolean freshOverflow;

    public FogMap(int tileCols, int tileRows, String worldId) {
        this.cols = Math.max(1, (tileCols + CELL - 1) / CELL);
        this.rows = Math.max(1, (tileRows + CELL - 1) / CELL);
        this.worldId = worldId == null ? "" : worldId;
        this.bits = new long[(cols * rows + 63) / 64];
        this.glimpsed = new long[bits.length];
    }

    public boolean isExploredCell(int cx, int cy) {
        return isSet(bits, cx, cy);
    }

    public boolean isExploredTile(int col, int row) {
        return isExploredCell(Math.floorDiv(col, CELL), Math.floorDiv(row, CELL));
    }

    /** Explored or glimpsed: the map shows the terrain there (darkened when only glimpsed) and the interest points. */
    public boolean isGlimpsedTile(int col, int row) {
        int cx = Math.floorDiv(col, CELL), cy = Math.floorDiv(row, CELL);
        return isSet(glimpsed, cx, cy) || isSet(bits, cx, cy);
    }

    public boolean isGlimpsedCell(int cx, int cy) {
        return isSet(glimpsed, cx, cy);
    }

    private boolean isSet(long[] layer, int cx, int cy) {
        if (cx < 0 || cy < 0 || cx >= cols || cy >= rows) {
            return false;
        }
        int i = cx + cy * cols;
        return (layer[i >>> 6] & (1L << (i & 63))) != 0;
    }

    /** This explored map as it is now, for a thread that writes it while the game goes on. */
    FogMap copy() {
        FogMap f = new FogMap(cols * CELL, rows * CELL, worldId);
        System.arraycopy(bits, 0, f.bits, 0, bits.length);
        System.arraycopy(glimpsed, 0, f.glimpsed, 0, glimpsed.length);
        return f;
    }

    /**
     * Debug mode, a world.png saved while the game runs: this explored map on another island, explored and glimpsed where its
     * cells are inside both, dark elsewhere.
     */
    public FogMap movedTo(int tileCols, int tileRows, String newWorldId) {
        FogMap f = new FogMap(tileCols, tileRows, newWorldId);
        for (int cy = 0; cy < Math.min(rows, f.rows); cy++) {
            for (int cx = 0; cx < Math.min(cols, f.cols); cx++) {
                int i = cx + cy * cols, j = cx + cy * f.cols;
                if ((bits[i >>> 6] & (1L << (i & 63))) != 0) {
                    f.bits[j >>> 6] |= 1L << (j & 63);
                    f.explored++;
                }
                if ((glimpsed[i >>> 6] & (1L << (i & 63))) != 0) {
                    f.glimpsed[j >>> 6] |= 1L << (j & 63);
                }
            }
        }
        return f;
    }

    /** Reveal every cell whose center is within `radius` tiles of (tileX, tileY). True if something new was seen. */
    public boolean reveal(double tileX, double tileY, double radius) {
        return mark(bits, tileX, tileY, radius);
    }

    /** Glimpse every cell whose center is within `radius` tiles of (tileX, tileY): the see-through fog. */
    public boolean glimpse(double tileX, double tileY, double radius) {
        return mark(glimpsed, tileX, tileY, radius);
    }

    private boolean mark(long[] layer, double tileX, double tileY, double radius) {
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
                if ((layer[i >>> 6] & mask) == 0) {
                    layer[i >>> 6] |= mask;
                    if (layer == bits) {
                        explored++;
                    }
                    changed = true;
                    addFresh(i);
                }
            }
        }
        if (changed) {
            version++;
        }
        return changed;
    }

    /** Glimpse every cell `which` picks (index = cx + cy * cols), and those within `beyond` cells of one. */
    void glimpse(IntPredicate which, int beyond) {
        boolean changed = false;
        for (int i = 0; i < cols * rows; i++) {
            if (which.test(i)) {
                changed |= glimpseSquare(i % cols, i / cols, beyond);
            }
        }
        if (changed) {
            version++;
        }
    }

    private boolean glimpseSquare(int cx, int cy, int beyond) {
        boolean changed = false;
        for (int y = Math.max(0, cy - beyond); y <= Math.min(rows - 1, cy + beyond); y++) {
            for (int x = Math.max(0, cx - beyond); x <= Math.min(cols - 1, cx + beyond); x++) {
                if (!isSet(glimpsed, x, y)) {
                    int i = x + y * cols;
                    glimpsed[i >>> 6] |= 1L << (i & 63);
                    changed = true;
                    addFresh(i);
                }
            }
        }
        return changed;
    }

    private void addFresh(int i) {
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

    /**
     * Fog of an old save, which knew only the explored cells: the glimpsed band is rebuilt around them, as far beyond them as
     * the shaman glimpses beyond what it sees ({@link #GLIMPSE} - {@link #VISION} tiles).
     */
    private void glimpseAroundExplored() {
        int reach = (int) Math.round((GLIMPSE - VISION) / CELL), reach2 = reach * reach;
        for (int cy = 0; cy < rows; cy++) {
            for (int cx = 0; cx < cols; cx++) {
                if (!isExploredCell(cx, cy) || (isExploredCell(cx - 1, cy) && isExploredCell(cx + 1, cy)
                        && isExploredCell(cx, cy - 1) && isExploredCell(cx, cy + 1))) {
                    continue;       // only the edge of the explored land
                }
                for (int dy = -reach; dy <= reach; dy++) {
                    int y = cy + dy;
                    if (y < 0 || y >= rows) {
                        continue;
                    }
                    for (int dx = -reach; dx <= reach; dx++) {
                        int x = cx + dx;
                        if (x >= 0 && x < cols && dx * dx + dy * dy <= reach2) {
                            int i = x + y * cols;
                            glimpsed[i >>> 6] |= 1L << (i & 63);
                        }
                    }
                }
            }
        }
    }

    /** Changes every time a cell is revealed or glimpsed. */
    public int version() {
        return version;
    }

    public int exploredCells() {
        return explored;
    }

    /** Hands the cells revealed or glimpsed since the last call to `sink` (cell index = cx + cy * cols). False if too many to list. */
    public boolean drainFresh(IntConsumer sink) {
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
            d.writeInt(MAGIC2);
            d.writeUTF(worldId);
            d.writeInt(cols);
            d.writeInt(rows);
            ByteArrayOutputStream packed = new ByteArrayOutputStream();
            try (DataOutputStream z = new DataOutputStream(new DeflaterOutputStream(packed))) {
                for (long b : bits) {
                    z.writeLong(b);
                }
                for (long b : glimpsed) {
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
            int magic = d.readInt();
            if (magic != MAGIC && magic != MAGIC2) {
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
                if (magic == MAGIC2) {
                    for (int i = 0; i < fog.glimpsed.length; i++) {
                        fog.glimpsed[i] = z.readLong();
                    }
                }
            }
            if (magic == MAGIC) {
                fog.glimpseAroundExplored();
            }
            return fog;
        } catch (IOException e) {
            return null;
        }
    }
}
