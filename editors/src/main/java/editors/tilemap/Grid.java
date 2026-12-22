package editors.tilemap;

import editors.common.OpenFiles;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.regex.Pattern;

/**
 * A tile map as text: one line per row, cells split by a cell separator, each cell the tile id of every layer split by a layer
 * separator ({@code 1:0:2 1:0:0...}). The size and the layer count come from the file (its first line and first cell). Saving
 * writes the same format with the file's own line endings. Undo keeps whole copies (small maps).
 */
final class Grid {

    static final int MAX_UNDO = 200;

    int cols, rows, layers;
    /** [layer][row][col] */
    int[][][] ids;
    private final String cellSep, layerSep;
    private String newline = System.lineSeparator();
    private boolean endsWithNewline = true;
    private final Deque<int[][][]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private int[][][] saved;
    /** Problems met while reading (ragged rows, cells with too few layers, not numbers). */
    final List<String> problems = new ArrayList<>();

    Grid(int cols, int rows, int layers, String cellSep, String layerSep) {
        this.cols = cols;
        this.rows = rows;
        this.layers = layers;
        this.cellSep = cellSep;
        this.layerSep = layerSep;
        ids = new int[layers][rows][cols];
        saved = copy(ids);
    }

    static Grid read(Path file, String cellSep, String layerSep) throws IOException {
        return OpenFiles.read(file, f -> parse(f, cellSep, layerSep));
    }

    private static Grid parse(Path file, String cellSep, String layerSep) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        List<String> lines = new ArrayList<>();
        for (String l : text.split("\r?\n", -1)) {
            if (!l.isBlank()) {
                lines.add(l.strip());
            }
        }
        if (lines.isEmpty()) {
            throw new IOException(file.getFileName() + " is empty");
        }
        String cs = cellSep.equals(" ") ? "\\s+" : Pattern.quote(cellSep);
        String[] first = lines.getFirst().split(cs);
        int layers = first[0].split(Pattern.quote(layerSep), -1).length;
        Grid g = new Grid(first.length, lines.size(), layers, cellSep, layerSep);
        for (int r = 0; r < g.rows; r++) {
            String[] cells = lines.get(r).split(cs);
            if (cells.length != g.cols) {
                g.problems.add("row " + (r + 1) + " has " + cells.length + " cells, not " + g.cols);
            }
            for (int c = 0; c < g.cols && c < cells.length; c++) {
                String[] p = cells[c].split(Pattern.quote(layerSep), -1);
                if (p.length != layers) {
                    g.problems.add("row " + (r + 1) + ", cell " + (c + 1) + ": " + p.length + " layers, not " + layers);
                }
                for (int l = 0; l < layers && l < p.length; l++) {
                    try {
                        g.ids[l][r][c] = Integer.parseInt(p[l].trim());
                    } catch (NumberFormatException e) {
                        g.problems.add("row " + (r + 1) + ", cell " + (c + 1) + ": " + p[l] + " is not a tile id");
                    }
                }
            }
        }
        g.newline = text.contains("\r\n") ? "\r\n" : "\n";
        g.endsWithNewline = text.endsWith("\n");
        g.saved = copy(g.ids);
        return g;
    }

    String text() {
        StringBuilder b = new StringBuilder();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (c > 0) {
                    b.append(cellSep);
                }
                for (int l = 0; l < layers; l++) {
                    if (l > 0) {
                        b.append(layerSep);
                    }
                    b.append(ids[l][r][c]);
                }
            }
            if (r < rows - 1 || endsWithNewline) {
                b.append(newline);
            }
        }
        return b.toString();
    }

    void save(Path file) throws IOException {
        OpenFiles.write(file, text().getBytes(StandardCharsets.UTF_8));
        saved = copy(ids);
    }

    boolean changed() {
        return !Arrays.deepEquals(ids, saved);
    }

    boolean inside(int c, int r) {
        return c >= 0 && r >= 0 && c < cols && r < rows;
    }

    int get(int layer, int c, int r) {
        return ids[layer][r][c];
    }

    /** Call before a change (a stroke, a fill, a resize): keeps a copy for undo. */
    void begin() {
        undo.push(copy(ids));
        if (undo.size() > MAX_UNDO) {
            undo.removeLast();
        }
        redo.clear();
    }

    boolean set(int layer, int c, int r, int id) {
        if (!inside(c, r) || ids[layer][r][c] == id) {
            return false;
        }
        ids[layer][r][c] = id;
        return true;
    }

    void rect(int layer, int c0, int r0, int c1, int r1, int id) {
        for (int r = Math.max(0, Math.min(r0, r1)); r <= Math.min(rows - 1, Math.max(r0, r1)); r++) {
            for (int c = Math.max(0, Math.min(c0, c1)); c <= Math.min(cols - 1, Math.max(c0, c1)); c++) {
                ids[layer][r][c] = id;
            }
        }
    }

    /** Flood fill of the cells of this layer that have the same id as (c, r), 4 neighbours. */
    int fill(int layer, int c, int r, int id) {
        if (!inside(c, r)) {
            return 0;
        }
        int from = ids[layer][r][c];
        if (from == id) {
            return 0;
        }
        int n = 0;
        Deque<int[]> todo = new ArrayDeque<>();
        todo.push(new int[]{c, r});
        while (!todo.isEmpty()) {
            int[] p = todo.pop();
            if (!inside(p[0], p[1]) || ids[layer][p[1]][p[0]] != from) {
                continue;
            }
            ids[layer][p[1]][p[0]] = id;
            n++;
            todo.push(new int[]{p[0] + 1, p[1]});
            todo.push(new int[]{p[0] - 1, p[1]});
            todo.push(new int[]{p[0], p[1] + 1});
            todo.push(new int[]{p[0], p[1] - 1});
        }
        return n;
    }

    /** New size; the map keeps its top left corner, new cells get fill on layer 0 and 0 above. */
    void resize(int newCols, int newRows, int fill) {
        int[][][] n = new int[layers][newRows][newCols];
        for (int l = 0; l < layers; l++) {
            for (int r = 0; r < newRows; r++) {
                for (int c = 0; c < newCols; c++) {
                    n[l][r][c] = r < rows && c < cols ? ids[l][r][c] : l == 0 ? fill : 0;
                }
            }
        }
        ids = n;
        cols = newCols;
        rows = newRows;
    }

    boolean undo(boolean back) {
        Deque<int[][][]> from = back ? undo : redo, to = back ? redo : undo;
        if (from.isEmpty()) {
            return false;
        }
        to.push(copy(ids));
        ids = from.pop();
        layers = ids.length;
        rows = ids[0].length;
        cols = ids[0][0].length;
        return true;
    }

    static int[][][] copy(int[][][] a) {
        int[][][] b = new int[a.length][][];
        for (int l = 0; l < a.length; l++) {
            b[l] = new int[a[l].length][];
            for (int r = 0; r < a[l].length; r++) {
                b[l][r] = a[l][r].clone();
            }
        }
        return b;
    }
}
