package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.SaveData;
import com.example.app.game.Upgrade;
import com.example.app.utils.SafeFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

final class SaveDataTest {

    private static final int SLOT = 2;
    private final Path file = SaveData.dir().resolve("slot" + SLOT + ".properties");

    SaveDataTest() throws IOException {
        SaveData.delete(SLOT);
    }

    /** A game well under way, saved twice: the second save leaves the first as its backup. */
    private SaveData game() {
        SaveData s = SaveData.create(SLOT);
        s.level = 41;
        s.xp = 1234.5;
        s.essence = 777;
        s.gold = 9001;
        s.cycle = 1;
        s.totalKills = 5000;
        s.bossDefeated[0] = s.bossDefeated[1] = true;
        s.gateOpen[0] = s.gateOpen[12] = true;
        s.keys[1] = 1;
        s.keys[13] = 1.0 / 3 + 1.0 / 3;
        s.upgrades[Upgrade.VITALITY.ordinal()] = 4;
        AnimalType mole = AnimalType.byId("mole");
        s.heroKills[mole.ordinal()] = 60 + 1.0 / 3;      // a third of a kill, shared with two allies
        s.discovered[mole.ordinal()] = true;
        s.bots.setProperty("bot.0.name", "Tamsin");
        s.run = new SaveData.RunState();
        s.run.x = 4800;
        s.run.y = 9600;
        s.run.level = 41;
        s.run.phoenixIslet = 5;
        s.run.minions.add(new SaveData.Minion(mole, false, 0.8, 100, 20, 1.1, 90, 0.5));
        isTrue("saved", s.save());
        isTrue("saved again", s.save());
        return s;
    }

    private void damage(String text) throws IOException {
        Files.writeString(file, text);
    }

    @Check("everything saved comes back")
    void roundTrip() {
        SaveData a = game(), b = SaveData.peek(SLOT);
        same("level", a.level, b.level);
        same("xp", a.xp, b.xp);
        same("essence", a.essence, b.essence);
        same("gold", a.gold, b.gold);
        same("cycle", a.cycle, b.cycle);
        same("kills", a.totalKills, b.totalKills);
        isTrue("bosses", Arrays.equals(a.bossDefeated, b.bossDefeated));
        isTrue("gates", Arrays.equals(a.gateOpen, b.gateOpen));
        isTrue("keys", Arrays.equals(a.keys, b.keys));
        isTrue("camp ranks", Arrays.equals(a.upgrades, b.upgrades));
        isTrue("hero kills", Arrays.equals(a.heroKills, b.heroKills));
        isTrue("known species", Arrays.equals(a.discovered, b.discovered));
        same("rivals", a.bots, b.bots);
        same("position", a.run.x + "," + a.run.y, b.run.x + "," + b.run.y);
        same("phoenix islet", 5, b.run.phoenixIslet);
        same("army", a.run.minions, b.run.minions);
    }

    @Check("the game keeps its files in a folder of its own: JeuNerveux's saves are neither read nor touched")
    void ownFolder() throws IOException {
        String saves = System.getProperty("jn.saves"), home = System.getProperty("user.home");
        Path other = Files.createTempDirectory("home"), old = other.resolve(".myapp/jeuNerveux/saves/slot1.properties");
        Files.createDirectories(old.getParent());
        Files.writeString(old, "level=41\n#end\n");
        Files.writeString(other.resolve(".myapp/jeuNerveux/save.properties"), "essence=9\n");
        try {
            System.clearProperty("jn.saves");
            System.setProperty("user.home", other.toString());
            same("its folder", other.resolve(".myapp/theDarkCultsHope/saves"), SaveData.dir());
            isTrue("no game yet", SaveData.peek(1) == null);
            isTrue("saved", SaveData.create(1).save());
            same("the old save as it was", "level=41\n#end\n", Files.readString(old));
            try (var files = Files.walk(other.resolve(".myapp/jeuNerveux"))) {
                same("files and folders there", 4L, files.count());
            }
        } finally {
            System.setProperty("jn.saves", saves);
            System.setProperty("user.home", home);
        }
    }

    @Check("in a save from before the balance changed, the army's creatures have their species' strength of today, with the wounds they had")
    void beforeTheBalance() throws IOException {
        SaveData s = SaveData.create(SLOT);
        AnimalType boss = AnimalType.bossOfZone(0);
        s.run = new SaveData.RunState();
        s.run.minions.add(new SaveData.Minion(boss, false, 1, 1e6, 1e5, 1.1, 90, 0.5));
        isTrue("saved", s.save());
        near("kept as it is today", 1e6, SaveData.peek(SLOT).run.minions.get(0).toughness(), 1);
        damage(Files.readString(file).replaceFirst("(?m)^balance=.*$", "balance=" + (SaveData.BALANCE - 1)));
        SaveData.Minion now = SaveData.peek(SLOT).run.minions.get(0);
        near("health", boss.tamedToughness, now.toughness(), 1e-6);
        near("damage", boss.tamedForce, now.force(), 1e-6);
        near("wounds", 0.5, now.hpRatio(), 1e-9);
    }

    @Check("in a save from before the keys, the gates of the bosses the player or a rival beat are still open")
    void beforeTheKeys() throws IOException {
        SaveData s = SaveData.create(SLOT);
        s.bossDefeated[0] = true;
        s.bots.setProperty("bot.1.bosses", "0110000000");
        isTrue("saved", s.save());
        String now = Files.readString(file), before = now.replaceAll("(?m)^keys=.*\\R", "");
        isTrue("a line less", before.length() < now.length());
        same("none open with the keys", "[false, false, false, false]", gates());
        damage(before);
        same("those of the three beaten bosses", "[true, true, true, false]", gates());
    }

    private String gates() {
        return Arrays.toString(Arrays.copyOf(SaveData.peek(SLOT).gateOpen, 4));
    }

    @Check("a damaged save is read from its backup, never as a new game")
    void damagedSave() throws IOException {
        game();
        String good = Files.readString(file);
        String cutBetweenLines = good.substring(0, good.indexOf('\n', good.length() / 2) + 1);
        for (String bad : new String[]{"", "\0".repeat(good.length()), good.substring(0, good.length() / 2), cutBetweenLines}) {
            damage(bad);
            SaveData s = SaveData.peek(SLOT);
            isTrue("found", s != null);
            same("level", 41, s.level);
            isTrue("not said damaged", !SaveData.damaged(SLOT));
        }
        SaveData s = SaveData.peek(SLOT);
        isTrue("saved", s.save());
        same("the next save heals the slot", 41, SaveData.peek(SLOT).level);
        same("the backup is still the good one", 41, backupLevel());
    }

    private int backupLevel() throws IOException {
        return Integer.parseInt(SafeFile.read(SafeFile.beside(file, SafeFile.BACKUP)).getProperty("level"));
    }

    @Check("without a backup the slot is damaged, not empty, and its file is kept")
    void damagedWithoutBackup() throws IOException {
        game();
        Files.delete(SafeFile.beside(file, SafeFile.BACKUP));
        damage("");
        isTrue("not read", SaveData.peek(SLOT) == null);
        isTrue("said damaged", SaveData.damaged(SLOT));
        SaveData.delete(SLOT);
        isTrue("now empty", SaveData.peek(SLOT) == null && !SaveData.damaged(SLOT));
        isTrue("put aside", Files.exists(SafeFile.beside(file, ".damaged")));
    }

    @Check("a deleted save does not come back from its backup")
    void deleted() {
        game();
        SaveData.delete(SLOT);
        isTrue("empty", SaveData.peek(SLOT) == null && !SaveData.damaged(SLOT));
    }

    @Check("one damaged number costs that number, not the game")
    void damagedNumbers() throws IOException {
        game();
        String good = Files.readString(file);
        for (String line : good.split("\n")) {
            int eq = line.indexOf('=');
            if (eq < 0 || line.startsWith("#")) {
                continue;
            }
            damage(good.replace(line + "\n", line.substring(0, eq + 1) + "1x;?\n"));
            isTrue(line.substring(0, eq) + " damaged: the save must still open", SaveData.peek(SLOT) != null);
        }
    }

    @Check("a save that cannot be written says so and keeps the old one")
    void cannotWrite() throws IOException {
        SaveData s = game();
        Path tmp = SafeFile.beside(file, SafeFile.NEW);
        Files.createDirectory(tmp);        // the new file cannot be made
        try {
            s.level = 42;
            isTrue("told", !s.save() && SaveData.writeFailed());
        } finally {
            Files.delete(tmp);
        }
        same("the old save", 41, SaveData.peek(SLOT).level);
        isTrue("written once possible", s.save() && !SaveData.writeFailed());
        same("the new save", 42, SaveData.peek(SLOT).level);
    }

    @Check("a save written beside the game holds the game of that moment, and what comes after waits for it")
    void besideTheGame() throws IOException {
        SaveData s = game();
        for (int level = 50; level < 60; level++) {
            s.level = level;
            s.saveSoon();
            s.level = 99;             // the game goes on
            same("read after it", level, SaveData.peek(SLOT).level);
        }
        s.level = 60;
        s.saveSoon();
        s.level = 61;
        isTrue("saved over it", s.save());
        same("the last one stays", 61, SaveData.peek(SLOT).level);
        Path tmp = SafeFile.beside(file, SafeFile.NEW);
        Files.createDirectory(tmp);
        try {
            s.saveSoon();
            same("the old save", 61, SaveData.peek(SLOT).level);
            isTrue("told", SaveData.writeFailed());
        } finally {
            Files.delete(tmp);
        }
        s.level = 62;
        s.saveSoon();
        SaveData.finishWriting();
        isTrue("told once it works again", !SaveData.writeFailed());
        same("on the disk", 62, SaveData.peek(SLOT).level);
        s.saveSoon();
        SaveData.delete(SLOT);
        isTrue("deleted for good", SaveData.peek(SLOT) == null);
    }

    @Check("any save that fails is told to the player at once, one time, and again after one that worked")
    void toldOnce() throws IOException, ReflectiveOperationException {
        SaveData s = SaveData.create(SLOT);
        HeadlessApp app = HeadlessApp.adventure(s);
        Path tmp = SafeFile.beside(file, SafeFile.NEW);
        same("nothing to tell", 0, warnings(app));
        for (int turn = 1; turn <= 2; turn++) {
            Files.createDirectory(tmp);
            try {
                s.save();              // a purchase, a boss beaten: not the clock's save
                same("told", 1, warnings(app));
                s.save();
                same("once", 0, warnings(app));
            } finally {
                Files.delete(tmp);
            }
            s.save();
            same("nothing to tell again", 0, warnings(app));
        }
    }

    /** One step of the game: 1 when it warned that it could not save. */
    private static int warnings(HeadlessApp app) throws ReflectiveOperationException {
        var title = app.world().mode.getClass().getDeclaredField("bannerTitle");
        title.setAccessible(true);
        title.set(app.world().mode, null);
        app.steps(1);
        return "The game could not be saved".equals(title.get(app.world().mode)) ? 1 : 0;
    }

    @Check("a save from an older version (no end mark, no phoenix, no level) still opens")
    void olderSave() throws IOException {
        game();
        StringBuilder old = new StringBuilder("#JeuNerveux adventure save 2\n");
        for (String line : Files.readString(file).split("\n")) {
            if (!line.startsWith("#") && !line.startsWith("run.phoenix") && !line.startsWith("level=")) {
                old.append(line).append('\n');
            }
        }
        damage(old.toString());
        SaveData s = SaveData.peek(SLOT);
        same("essence", 777, s.essence);
        same("level", 1, s.level);
        same("phoenix islet", -1, s.run.phoenixIslet);
    }
}
