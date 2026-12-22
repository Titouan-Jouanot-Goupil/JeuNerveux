package editors.settings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static editors.EditorChecks.check;

/** The settings editor's file: read, written, found. */
public final class SettingsChecks {

    private static final String FILE = """
            # @word hut at a camp hut
            # @group Menus
            # Leaderboard (L)
            # @type flags always hut
            show.leaderboard = hut

            # @group Colours
            # Gold
            # @type colour
            color.gold = FFD250
            """;

    private SettingsChecks() {
    }

    public static void run() throws IOException {
        Path f = Files.createTempFile("settings", ".properties");
        Files.writeString(f, FILE);
        Settings s = Settings.read(f);
        check("a word's text comes from the file, else it is the word",
                s.textOf("hut").equals("at a camp hut") && s.textOf("always").equals("always"));
        check("a word's text is no setting's description", s.get("show.leaderboard").description.equals("Leaderboard (L)")
                && s.groupNotes.get("Menus").isEmpty());
        s.get("show.leaderboard").value = "always";
        s.save();
        check("a save changes the value and nothing else",
                Files.readString(f).equals(FILE.replace("show.leaderboard = hut", "show.leaderboard = always")));
        String[] said = {""};
        SettingsPanel form = new SettingsPanel(f, text -> said[0] = text, () -> {
        });
        form.filter("gold");
        check("Find names the tab that has the text", said[0].equals("1 found: Colours"));
        form.filter("silver");
        check("Find says when no setting has it", said[0].equals("No setting has silver"));
        check("a wrong rule is refused", Settings.read(f).get("show.leaderboard").problem("somewhere") != null);
        Files.delete(f);
    }
}
