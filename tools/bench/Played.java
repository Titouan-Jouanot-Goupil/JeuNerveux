import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Stands for the game in played.sh: reads one of its files, waits while a build goes by, then reads others as the game does all along. */
public class Played {

    public static void main(String[] args) throws Exception {
        System.out.println("PLAYED before: " + read("story.properties"));
        Path gone = Path.of(System.getProperty("jn.built"));
        Files.writeString(Path.of(gone + ".ready"), "");
        for (int i = 0; i < 1200 && !Files.exists(gone); i++) {
            Thread.sleep(50);
        }
        for (String name : new String[]{"maps/TitleScenery", "maps/world.png", "words.md"}) {
            System.out.println("PLAYED after, " + name + ": " + read(name));
        }
    }

    private static String read(String name) {
        try (InputStream in = Played.class.getResourceAsStream("/" + name)) {
            return in == null ? "FAILED, not found" : in.readAllBytes().length + " bytes";
        } catch (IOException e) {
            return "FAILED, " + e;
        }
    }
}
