package com.example.app.debug;

import com.example.app.game.AnimalType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** Debug mode: the folder of the creatures painted by hand, and which of them changed since the last look. */
final class Painted {

    private final Path folder;
    private Map<String, Long> known;

    Painted(Path folder) throws IOException {
        this.folder = folder;
        known = stamps(folder);
    }

    /** Each file of the folder with its time and size as one number; none when the folder is not there. */
    static Map<String, Long> stamps(Path folder) throws IOException {
        Map<String, Long> out = new TreeMap<>();
        if (Files.isDirectory(folder)) {
            try (var list = Files.list(folder)) {
                for (Path f : list.toList()) {
                    out.put(f.getFileName().toString(), Files.getLastModifiedTime(f).toMillis() * 31 + Files.size(f));
                }
            }
        }
        return out;
    }

    /** The species whose files are new, gone or not the same (a species of the next start left out). */
    List<AnimalType> changed() throws IOException {
        Map<String, Long> now = stamps(folder);
        Set<String> names = new HashSet<>(now.keySet());
        names.addAll(known.keySet());
        names.removeIf(n -> Objects.equals(now.get(n), known.get(n)));
        known = now;
        return List.of(AnimalType.values()).stream().filter(t -> names.contains(t.id + ".png") || names.contains(t.id + ".properties")).toList();
    }
}
