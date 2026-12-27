package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.Lang;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.EndlessMode;
import com.example.app.game.Equipment;
import com.example.app.game.Item;
import com.example.app.game.Language;
import com.example.app.game.Merchants;
import com.example.app.game.Person;
import com.example.app.game.Power;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.Story;
import com.example.app.game.Upgrade;
import com.example.app.game.Words;
import com.example.app.game.World;
import com.example.app.game.bots.Difficulty;
import com.example.app.game.bots.Personality;
import com.example.app.screen.CampScreen;
import com.example.app.screen.RunEndScreen;
import com.example.app.screen.SaveSlotsScreen;
import com.example.app.screen.ShopPanel;
import com.example.app.screen.TalkPanel;
import com.example.app.screen.TitleScreen;
import com.example.app.world.WorldBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The game in French. */
final class LangTest {

    private static final String FOLDER = "/fr/";

    /** Does that with the game in French, then in English again. */
    private static void inFrench(Runnable does) {
        Language.FRENCH.speak();
        try {
            does.run();
        } finally {
            Language.ENGLISH.speak();
        }
    }

    private static HeadlessApp atTitle() {
        HeadlessApp app = new HeadlessApp();
        app.start();
        app.setScreen(new TitleScreen(app));
        return app;
    }

    /** The texts asked for in French that its files do not have. */
    private static Set<?> missing() {
        try {
            var phrases = Lang.class.getDeclaredField("phrases");
            phrases.setAccessible(true);
            var missing = phrases.get(null).getClass().getDeclaredField("missing");
            missing.setAccessible(true);
            return (Set<?>) missing.get(phrases.get(null));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static String file(String name) {
        try (InputStream in = LangTest.class.getResourceAsStream(name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** What stood on the screens cut short ("Camp upgr..."), for want of room. */
    private final Set<String> cut = new TreeSet<>();
    private final List<Drawn> panels = new ArrayList<>();

    private void look(HeadlessApp app) {
        cut(app.texts().lines());
    }

    private void cut(Stream<String> said) {
        said.filter(line -> line.contains("...")).forEach(cut::add);
    }

    /** A picture for a panel drawn without its keys, looked at in the end. */
    private Gfx drawn(HeadlessApp app) {
        Drawn panel = new Drawn();
        panel.wide = app.letters;
        panels.add(panel);
        return panel.gfx;
    }

    private void allToldAndWhole() {
        panels.forEach(panel -> cut(panel.calls.stream().filter(call -> call.startsWith("drawString"))));
        same("still in English", Set.of(), missing());
        same("cut", Set.of(), cut);
    }

    /** The pixel font's small letters. */
    private static final int LETTER = 8;

    // ------------------------------------------------------------------ THE SCREENS

    @Check("in French no English is left and nothing is cut on the screens before a game")
    void beforeAGame() {
        HeadlessApp app = atTitle();
        app.letters = LETTER;
        for (int slot = 1; slot <= SaveData.SLOTS; slot++) {
            SaveData.delete(slot);
        }
        SaveData.create(2).save();
        inFrench(() -> {
            isTrue("the title", app.texts().contains("Aventure "));
            for (String panel : new String[]{"Commandes", "Graphismes"}) {
                app.clickOn(panel);
                look(app);
                app.clickOn("Terminé");
            }
            app.clickOn("Guide");
            guide(app);
            app.press(Keys.VK_ESCAPE);
            app.setScreen(new SaveSlotsScreen(app));
            app.clickOn("Supprimer");
            look(app);
            app.press(Keys.VK_ESCAPE);
            app.clickOn("Commencer");
            look(app);
            app.clickOn("Suivant");
            look(app);
            app.setScreen(new CampScreen(app));
            look(app);
            allToldAndWhole();
        });
        SaveData.delete(2);
    }

    private void guide(HeadlessApp app) {
        for (Words.Page page : Words.pages()) {
            app.clickOn(page.title());
            look(app);
        }
        for (String uses : new String[]{"Potions", "Pouvoirs"}) {
            app.clickOn(uses);
            look(app);
        }
    }

    @Check("in French no English is left and nothing is cut on the screens of an adventure, its menus and its people")
    void inAnAdventure() {
        SaveData save = SaveData.create(3);
        save.bots.setProperty("bots.personalities", "MERCENARY,KIND");
        save.bots.setProperty("bots.count", "2");
        save.bots.setProperty("bots.alwaysReal", "true");
        save.gold = 1e6;
        save.essence = 100_000;
        for (int slot = 0; slot < Item.SLOTS; slot++) {
            save.items[Item.ofSlot(slot).ordinal()] = Item.ofSlot(slot).max;       // the longest number the shop writes
        }
        HeadlessApp app = HeadlessApp.adventure(save);
        app.letters = LETTER;
        World w = app.world();
        inFrench(() -> {
            AnimalType.BY_ZONE.forEach(w::discoverType);
            for (int i = 0; i < 600 && w.bots.get(0).unit == null; i++) {
                app.steps(1);
            }
            look(app);
            for (int key : new int[]{Keys.VK_H, Keys.VK_B, Keys.VK_L, Keys.VK_J, Keys.VK_C, Keys.VK_U}) {
                app.press(key);
                look(app);
                app.press(Keys.VK_ESCAPE);
            }
            for (int size = 0; size < 3; size++) {
                app.press(Keys.VK_M);
                look(app);
            }
            w.bots.forEach(b -> {
                TalkPanel.open(w, b);
                TalkPanel.draw(app, drawn(app), w, b, () -> { });
            });
            for (int flock = 0; flock < Merchants.NAMES.length; flock++) {
                ShopPanel.draw(app, drawn(app), w, flock);
            }
            people(app, (AdventureMode) w.mode);
            w.become(ShamanClass.HUNTER);
            app.press(Keys.VK_C);
            look(app);
            for (int i = 0; i < 4 && !app.menu().equals("PAUSE"); i++) {
                app.press(Keys.VK_ESCAPE);
            }
            isTrue("the pause", app.texts().contains("Reprendre "));
            allToldAndWhole();
        });
    }

    /** Where that text begins on the screen, then where it ends. */
    private static int[] across(HeadlessApp app, String text) {
        String line = app.texts().lines().filter(l -> l.contains(text)).findFirst().orElseThrow();
        String[] words = line.split(" ");
        int x = Integer.parseInt(words[words.length - 2]);
        return new int[]{x, x + LETTER * line.substring(0, line.lastIndexOf(' ', line.lastIndexOf(' ') - 1)).length()};
    }

    @Check("in French what the keys open at a hut stays clear of the orders to the army")
    void hutHint() {
        SaveData save = SaveData.create(3);
        save.bots.setProperty("bots.count", "0");
        HeadlessApp app = HeadlessApp.adventure(save);
        app.letters = LETTER;
        app.steps(1);
        inFrench(() -> {
            int order = across(app, "Attaquer la faune")[1] + 8;
            for (String opens : new String[]{"Choisir une classe", "Améliorer le camp"}) {
                int[] hint = across(app, opens);
                isTrue(opens + " from " + hint[0] + ", the order to " + order, hint[0] - 14 >= order);
                isTrue(opens + " to " + hint[1], hint[1] + 14 <= app.screenWidth - 196);
            }
        });
    }

    @Check("in French what the key opens at a merchant flock stays inside its box, clear of the small map")
    void flockHint() {
        HeadlessApp app = HeadlessApp.adventure(SaveData.create(3));
        app.letters = LETTER;
        World w = app.world();
        Merchants birds = ((AdventureMode) w.mode).merchants();
        inFrench(() -> {
            for (int f = 0; f < Merchants.NAMES.length; f++) {
                w.player.setPosition(birds.x(f) + w.ts, birds.y(f) + w.ts);
                app.steps(1);
                List<String> calls = app.drawn().calls;
                int hint = 0;
                while (!calls.get(hint).startsWith("drawString ") || !calls.get(hint).contains("Commercer avec")) {
                    hint++;
                }
                int[] said = across(app, "Commercer avec");
                String[] box = calls.subList(0, hint).stream().filter(c -> c.startsWith("drawRoundRect ")).reduce((a, b) -> b).orElseThrow().split(" ");
                int from = Integer.parseInt(box[1]), to = from + Integer.parseInt(box[3]);
                isTrue(Merchants.NAMES[f] + " from " + said[0] + " to " + said[1] + ", in " + from + " to " + to, said[0] - 8 >= from && said[1] + 8 <= to);
                isTrue("clear of the map", to <= app.screenWidth - 196);
            }
        });
    }

    /** Every answer of everyone is seen, the first one given. */
    private void people(HeadlessApp app, AdventureMode mode) {
        for (Person p : Person.values()) {
            var talk = mode.talkTo(p);
            for (int said = 0; said < 6 && !talk.answers().isEmpty(); said++) {
                Lang.tell(talk.says());
                talk.answers().forEach(a -> Lang.tell(a.text()));
                if (!talk.answer(0)) {
                    break;
                }
            }
        }
        app.steps(30);
        look(app);
    }

    @Check("in French no English is left and nothing is cut on the screens of the endless mode and at a run's end")
    void endless() {
        HeadlessApp app = new HeadlessApp();
        app.start();
        app.letters = LETTER;
        inFrench(() -> {
            app.startRun(new EndlessMode());
            app.steps(30);
            isTrue("the wave", app.texts().contains("Vague "));
            app.world().endRun(false, "You died");
            app.setScreen(new RunEndScreen(app, app.world()));
            look(app);
            allToldAndWhole();
        });
    }

    /** Every quest goes on at once, in a game with rivals. */
    private static HeadlessApp withEveryQuest() throws ReflectiveOperationException {
        SaveData save = SaveData.create(4);
        save.bots.setProperty("bots.count", "2");
        Properties log = new Properties();
        log.setProperty("quests", Story.text("quests").replace(" ", " open 0;") + " open 0");
        var load = save.quests.getClass().getDeclaredMethod("load", Properties.class);
        load.setAccessible(true);
        load.invoke(save.quests, log);
        return HeadlessApp.adventure(save);
    }

    private static int heightOf(String line) {
        return Integer.parseInt(line.substring(line.lastIndexOf(' ') + 1));
    }

    /** Not by a click: its name is cut on its button when every letter is as wide as the story's. */
    private static void choose(String quest) {
        try {
            var chosen = Class.forName("com.example.app.screen.JournalPanel").getDeclaredField("chosen");
            chosen.setAccessible(true);
            chosen.set(null, quest);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Check("what the journal says of each quest ends above its buttons, in both languages")
    void journal() throws ReflectiveOperationException {
        HeadlessApp app = withEveryQuest();
        app.letters = 16;                                    // the large letters of the story
        app.press(Keys.VK_J);
        Runnable read = () -> {
            for (String quest : Story.text("quests").split(" ")) {
                choose(quest);
                List<String> journal = app.texts().lines().dropWhile(line -> !line.startsWith("Journal ")).toList();
                int button = heightOf(journal.stream().filter(line -> line.startsWith(Lang.tell("Follow it") + " ")).findFirst().orElseThrow());
                same(quest + ", on its buttons or under them", List.of(), journal.stream().filter(line -> heightOf(line) > button - 24 && heightOf(line) != button
                        && !line.matches(".* 3\\d \\d+")).toList());          // the keys' hint, on the left
            }
        };
        read.run();
        inFrench(read);
    }

    // ------------------------------------------------------------------ THE NAMES

    @Check("every species, place, piece of gear, item, class, power and way to play has its French")
    void names() {
        List<String> names = new ArrayList<>(List.of(WorldBuilder.BIOME_NAMES));
        names.addAll(List.of(Merchants.NAMES));
        names.addAll(List.of(Equipment.ARMOR_NAMES));
        names.addAll(List.of(Equipment.STAFF_NAMES));
        for (AnimalType t : AnimalType.values()) {
            names.addAll(List.of(t.displayName, t.kindLabel(), t.role, t.behavior));
        }
        for (Item i : Item.values()) {
            names.addAll(List.of(i.displayName, i.description));
        }
        for (Upgrade u : Upgrade.values()) {
            names.addAll(List.of(u.displayName, u.description));
        }
        for (ShamanClass c : ShamanClass.values()) {
            names.addAll(List.of(c.displayName, c.family, c.motto, c.each, c.first));
        }
        for (Difficulty d : Difficulty.values()) {
            names.add(d.displayName);
            for (Personality p : Personality.values()) {
                names.addAll(List.of(p.displayName, p.described(d), p.greeting(d)));
            }
        }
        inFrench(() -> {
            names.forEach(Lang::tell);
            same("still in English", Set.of(), missing());
            for (Power p : Power.values()) {
                isTrue(p.name() + " has its words", !p.displayName().startsWith("power.") && !p.does().contains("Your"));
            }
        });
    }

    @Check("a name takes its French article: le, la, l' or les, du, de la, de l' or des")
    void articles() {
        inFrench(() -> {
            same("un", "Le Roi des rats tombe", Lang.tell("The Rat King falls"));
            same("une", "La Reine des frelons tombe", Lang.tell("The Hornet Queen falls"));
            same("before a vowel", "Brakka a battu l'Hydre des marais avant vous", Lang.tell("Brakka beat the Bog Hydra first"));
            same("not before every h", "Le Hibou tombe", Lang.tell("The Owl falls"));
            same("des", "La porte vers les Dunes brûlées est ouverte", Lang.tell("The gate to Sunscorch Dunes is open"));
            same("du", "Reçu\u00A0: un pouvoir du Renard alpha", Lang.tell("Received: a power of Alpha Fox"));
            same("de l'", "Reçu\u00A0: un pouvoir de l'Hydre des marais", Lang.tell("Received: a power of Bog Hydra"));
        });
    }

    // ------------------------------------------------------------------ THE FILES

    @Check("a text told twice is told once: no French text is another one's English")
    void toldTwice() {
        inFrench(() -> {
            for (String line : file(FOLDER + "texts.txt").split("\\R")) {
                String[] pair = line.split(" => ", 2);
                if (!line.startsWith("#") && pair.length == 2 && !pair[0].contains("{")) {
                    String told = Lang.tell(pair[0].strip());
                    same(line, told, Lang.tell(told));
                }
            }
        });
    }

    @Check("each hole of a text is filled once in its French")
    void holes() {
        for (String line : file(FOLDER + "texts.txt").split("\\R")) {
            String[] pair = line.split(" => ", 2);
            if (!line.startsWith("#") && pair.length == 2) {
                Set<String> places = new TreeSet<>(), all = new TreeSet<>();
                all(pair[1], "\\{(?:\\p{L}+ )?(\\d)}").forEach(m -> places.add(m.group(1)));
                for (int i = 0; i < all(pair[0], "\\{#?}").size(); i++) {
                    all.add(String.valueOf(i));
                }
                same(line, all, places);
            }
        }
    }

    private static List<MatchResult> all(String text, String pattern) {
        return Pattern.compile(pattern).matcher(text).results().toList();
    }

    @Check("the story's French has every line people say, with the same holes and its important words marked, and changes nothing of what they do")
    void story() throws IOException {
        Properties english = new Properties(), french = new Properties();
        try (var one = new InputStreamReader(LangTest.class.getResourceAsStream("/" + Story.FILE), StandardCharsets.UTF_8);
             var other = new InputStreamReader(LangTest.class.getResourceAsStream(FOLDER + Story.FILE), StandardCharsets.UTF_8)) {
            english.load(one);
            french.load(other);
        }
        Set<String> untold = new TreeSet<>(english.stringPropertyNames());
        untold.removeAll(french.stringPropertyNames());
        // What is left in English is no text: where a talk starts, what a quest asks for
        untold.removeIf(key -> key.equals("quests") || key.matches(".*\\.(start|from|where|after|goal|minutes)"));
        same("not told", Set.of(), untold);
        for (String key : french.stringPropertyNames()) {
            String said = french.getProperty(key), was = english.getProperty(key, "");
            isTrue(key + " is a line of the game", !was.isEmpty());
            same(key + ": its stars", 0L, said.chars().filter(c -> c == '*').count() % 2);
            if (key.matches("talk\\..*\\.\\d")) {
                isTrue(key + " has words only", !said.matches(".*[>\\[\\]].*"));
                was = was.replaceFirst("\\s*>.*", "").replaceFirst("^\\[[^\\]]*\\]\\s*", "");
                same(key + ": the best answer in both", was.startsWith("*"), said.startsWith("*"));
            }
            same(key + ": its holes", holesOf(was), holesOf(said));
        }
        String before = Story.text("talk.elder.friends_done.1");
        inFrench(() -> same("what comes next", before.substring(before.indexOf('>')), Story.text("talk.elder.friends_done.1").replaceFirst("[^>]*", "")));
    }

    private static Set<String> holesOf(String text) {
        Set<String> holes = new TreeSet<>();
        all(text, "\\{[^}]*}").forEach(m -> holes.add(m.group()));
        return holes;
    }

    @Check("the guide has the same pages in French, with as many words, each explained")
    void words() {
        List<Words.Page> english = Words.pages();
        inFrench(() -> {
            List<Words.Page> french = Words.pages();
            same("pages", english.size(), french.size());
            for (int i = 0; i < french.size(); i++) {
                same(french.get(i).title(), english.get(i).entries().size(), french.get(i).entries().size());
                french.get(i).entries().forEach(e -> isTrue(e.word() + " is explained, in a sentence", e.meaning().endsWith(".")));
            }
        });
    }

    // ------------------------------------------------------------------ THE CHOICE

    @Check("the title screen changes the language at once and it is kept; English when there is none, or for a wrong word")
    void chosen() throws IOException {
        Path file = SaveData.dir().resolve("language.properties");
        try {
            Files.deleteIfExists(file);
            HeadlessApp app = atTitle();
            isTrue("in English", app.texts().contains("Adventure "));
            app.clickOn("Français");
            isTrue("in French at once", app.texts().contains("Aventure "));
            Language.ENGLISH.speak();
            Language.load();
            same("kept", Language.FRENCH, Language.now());
            app.clickOn("English");
            isTrue("back in English", app.texts().contains("Adventure "));
            Files.writeString(file, "language=klingon\n");
            Language.load();
            same("a wrong word", Language.ENGLISH, Language.now());
        } finally {
            Files.deleteIfExists(file);
            Language.ENGLISH.speak();
        }
    }

    @Check("a game packed in French opens in French until the player chooses, and then keeps what they chose")
    void packedIn() throws IOException {
        Path file = SaveData.dir().resolve("language.properties");
        System.setProperty("jn.first", "french");
        try {
            Files.deleteIfExists(file);
            Language.load();
            same("nothing chosen yet", Language.FRENCH, Language.now());
            isTrue("kept", Language.ENGLISH.choose());
            Language.load();
            same("chosen", Language.ENGLISH, Language.now());
        } finally {
            System.clearProperty("jn.first");
            Files.deleteIfExists(file);
            Language.ENGLISH.speak();
        }
    }

    @Check("a language that cannot be kept says so")
    void notKept() throws IOException {
        Path inTheWay = SaveData.dir().resolve("language.properties.tmp");
        Files.createDirectory(inTheWay);
        try {
            HeadlessApp app = atTitle();
            app.clickOn("Français");
            isTrue("told, in French", app.texts().contains("La langue n'a pas pu être sauvegardée"));
        } finally {
            Files.delete(inTheWay);
            Language.ENGLISH.speak();
        }
    }
}
