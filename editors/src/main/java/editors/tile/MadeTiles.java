package editors.tile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The tiles made in the tile painter, as the tiles' file names them: {@code new.clover = 41 087D34 ground}. */
public final class MadeTiles {

    static final String START = "new.";

    /** @param kind ground, decor, solid or liquid */
    public record Made(String name, String title, String kind, int id) {
        /** Does it stop a walker? */
        public boolean blocks() {
            return kind.equals("solid") || kind.equals("liquid");
        }
    }

    private MadeTiles() {
    }

    static Made of(String key, String value) {
        String[] f = value.split("\\s+");
        String name = key.substring(START.length()), title = name.replace('_', ' ');
        return new Made(name, title.substring(0, 1).toUpperCase(Locale.ROOT) + title.substring(1), f[2].toLowerCase(Locale.ROOT), Integer.parseInt(f[0]));
    }

    /** Those of a tiles' file, for an editor that only reads it. */
    public static List<Made> read(Path file) throws IOException {
        TileText text = new TileText(Files.readString(file));
        List<Made> out = new ArrayList<>();
        for (String key : text.keys(START)) {
            try {
                out.add(of(key, text.get(key, "")));
            } catch (RuntimeException e) {
                throw new IOException(file.getFileName() + ": " + key + " = " + text.get(key, "") + " is not a tile", e);
            }
        }
        return out;
    }
}
