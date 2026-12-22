package com.example.app.tile;

import com.example.app.utils.FileUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class TileMap {

    private final int maxCol, maxRow, layerCount;
    private final int[][][] tileMapNum;

    public TileMap(int[][][] tileMapNum){
        this.tileMapNum = tileMapNum;

        maxCol = tileMapNum.length;
        maxRow = tileMapNum[0].length;
        layerCount = tileMapNum[0][0].length;
    }

    public TileMap(int col, int row, int layer){
        this.tileMapNum = new int[col][row][layer];

        maxCol = col;
        maxRow = row;
        layerCount = layer;
    }

    public int getMaxCol() {
        return maxCol;
    }

    public int getMaxRow() {
        return maxRow;
    }

    public int getLayerCount() {
        return layerCount;
    }

    public int getTileNum(int col, int row, int layer){
        return tileMapNum[col][row][layer];
    }

    public void setTileNum(int value, int col, int row, int layer){
        tileMapNum[col][row][layer] = value;
    }

    /** A map of its own with the same tiles (the game may change the tiles of the map it shows). */
    public TileMap copy() {
        int[][][] t = new int[maxCol][maxRow][];
        for (int c = 0; c < maxCol; c++) {
            for (int r = 0; r < maxRow; r++) {
                t[c][r] = tileMapNum[c][r].clone();
            }
        }
        return new TileMap(t);
    }

    /** A classic map of the user's maps folder or of the game, by name. */
    public static TileMap load(String name) throws IOException {
        try (InputStream in = FileUtils.loadFile("maps", name)) {
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** A classic map file (debug mode: a live save of the tile map editor). */
    public static TileMap read(Path file) throws IOException {
        return parse(Files.readString(file));
    }

    /**
     * One line per row, tiles split by spaces, each tile its layers' ids split by ':'. Refused with its line: a row of another
     * length, a tile with another layer count, an id that is no tile.
     */
    private static TileMap parse(String text) {
        List<String> lines = new ArrayList<>(text.lines().toList());
        while (!lines.isEmpty() && lines.getLast().isBlank()) {
            lines.removeLast();
        }
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("the map is empty");
        }
        int rows = lines.size(), cols = -1, layers = -1;
        int[][][] t = null;
        for (int r = 0; r < rows; r++) {
            String line = lines.get(r).trim();
            String[] cells = line.isEmpty() ? new String[0] : line.split(" +");
            if (cols < 0) {
                cols = cells.length;
                layers = cells.length > 0 ? cells[0].split(":").length : 0;
                if (cols == 0 || layers == 0) {
                    throw new IllegalArgumentException("line 1: no tile");
                }
                t = new int[cols][rows][layers];
            }
            if (cells.length != cols) {
                throw new IllegalArgumentException("line " + (r + 1) + ": " + cells.length + " tiles, the first line has " + cols);
            }
            for (int c = 0; c < cols; c++) {
                String[] ids = cells[c].split(":");
                if (ids.length != layers) {
                    throw new IllegalArgumentException("line " + (r + 1) + ", tile " + (c + 1) + ": " + ids.length
                            + " layers, not " + layers);
                }
                for (int l = 0; l < layers; l++) {
                    int id;
                    try {
                        id = Integer.parseInt(ids[l]);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("line " + (r + 1) + ", tile " + (c + 1) + ": \"" + ids[l] + "\" is no number");
                    }
                    if (id < 0 || id >= TileRegistry.ALL.length) {
                        throw new IllegalArgumentException("line " + (r + 1) + ", tile " + (c + 1) + ": no tile " + id);
                    }
                    t[c][r][l] = id;
                }
            }
        }
        return new TileMap(t);
    }
}
