package editors.palette;

import editors.common.EditorConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The colours a picture may use and what each means, from the config's color.1, color.2, ... lines ("RRGGBB Name"). */
final class Legend {

    record Entry(int rgb, String name) {
    }

    final List<Entry> entries = new ArrayList<>();
    private final Map<Integer, Entry> byRgb = new HashMap<>();

    static Legend of(EditorConfig c) {
        Legend l = new Legend();
        for (String v : c.list("color")) {
            String[] parts = v.trim().split("\\s+", 2);
            int rgb = Integer.parseInt(parts[0].replace("#", ""), 16) & 0xFFFFFF;
            Entry e = new Entry(rgb, parts.length > 1 ? parts[1] : parts[0]);
            l.entries.add(e);
            l.byRgb.put(rgb, e);
        }
        if (l.entries.isEmpty()) {
            throw new IllegalArgumentException(c.file().getFileName() + ": no color.1 line (\"RRGGBB Name\")");
        }
        return l;
    }

    Entry of(int rgb) {
        return byRgb.get(rgb);
    }

    static String hex(int rgb) {
        return String.format("%06X", rgb & 0xFFFFFF);
    }

    /** Pixels of each legend colour (in legend order), then the colours the legend lacks, most used first. */
    record Count(Map<Entry, Integer> known, Map<Integer, Integer> unknown, int unknownTotal) {
    }

    Count count(int[] px) {
        Map<Integer, Integer> all = new HashMap<>();
        for (int p : px) {
            all.merge(p, 1, Integer::sum);
        }
        Map<Entry, Integer> known = new LinkedHashMap<>();
        for (Entry e : entries) {
            known.put(e, all.getOrDefault(e.rgb, 0));
        }
        Map<Integer, Integer> unknown = new LinkedHashMap<>();
        int total = 0;
        List<Map.Entry<Integer, Integer>> rest = new ArrayList<>();
        for (Map.Entry<Integer, Integer> e : all.entrySet()) {
            if (!byRgb.containsKey(e.getKey())) {
                rest.add(e);
                total += e.getValue();
            }
        }
        rest.sort((a, b) -> b.getValue() - a.getValue());
        for (Map.Entry<Integer, Integer> e : rest) {
            unknown.put(e.getKey(), e.getValue());
        }
        return new Count(known, unknown, total);
    }
}
