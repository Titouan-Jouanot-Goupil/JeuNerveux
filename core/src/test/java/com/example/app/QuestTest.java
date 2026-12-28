package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.core.Ui;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Building;
import com.example.app.game.Equipment;
import com.example.app.game.Item;
import com.example.app.game.Person;
import com.example.app.game.Quests;
import com.example.app.game.Quests.Stage;
import com.example.app.game.SaveData;
import com.example.app.game.Story;
import com.example.app.game.Talk;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.Village;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.world.WorldInfo;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The quests of the village: given and handed in by talking, what each asks, the one a rival can take, and the journal. */
final class QuestTest {

    private static final AnimalType MOLE = AnimalType.byId("mole"), HIVE = AnimalType.byId("hive_mother");

    private SaveData save;
    private HeadlessApp app;
    private World w;
    private AdventureMode mode;
    private Quests quests;

    QuestTest() {
        begin(SaveData.create(3), 0);
    }

    private void begin(SaveData on, int rivals) {
        save = on;
        save.bots.setProperty("bots.count", String.valueOf(rivals));
        app = HeadlessApp.adventure(save);
        w = app.world();
        mode = (AdventureMode) w.mode;
        quests = mode.quests();
    }

    /** The game closed and opened again. */
    private void again() {
        mode.saveRun();
        begin(SaveData.select(3), 0);
    }

    // ------------------------------------------------------------------ BY TALKING

    private boolean ask(Person p, String deed) {
        boolean asked = Talking.ask(mode, p, deed);
        app.steps(1);
        return asked;
    }

    private void accept(String quest) {
        if (Quests.from(quest) == null) {
            w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
            isTrue(quest + " is found on the road", Talking.walkUntilFound(app, quest, 1) > 0);
            return;
        }
        isTrue(quest + " can be accepted", ask(Quests.from(quest), "accept:" + quest));
        same(quest + " goes on", quest.equals("friends") || quest.equals("trials") ? quests.stage(quest) : Stage.OPEN, quests.stage(quest));
        same("followed", quest, quests.followed());
    }

    private void handIn(String quest) {
        if (Quests.from(quest) == null) {
            same(quest + " is over by itself", Stage.DONE, quests.stage(quest));
            isTrue("the Elder hears something of it", ask(Person.ELDER, "+told_tracks"));
            return;
        }
        same(quest + " is ready", Stage.READY, quests.stage(quest));
        isTrue(quest + " can be handed in", ask(Quests.from(quest), "finish:" + quest));
        same(quest + " is done", Stage.DONE, quests.stage(quest));
    }

    private void lead(AnimalType t, int count) {
        w.army.cap = 30;
        for (int i = 0; i < count; i++) {
            w.addStartingMinion(t);
        }
        app.steps(1);
    }

    /** The player's side beats one of that species, there and now. */
    private void beat(AnimalType t) {
        mode.onWildKilled(new Unit(t, Unit.TEAM_WILD, w.ts), w.player);
        app.steps(1);
    }

    /** The elite that did it, and one that did not. */
    private AnimalType culprit() {
        return elites().stream().filter(t -> quests.notes("riddle").get(0).equals(Story.text("riddle." + t.id + ".did"))).findFirst().orElseThrow();
    }

    private AnimalType another() {
        return elites().stream().filter(t -> t != culprit()).findFirst().orElseThrow();
    }

    private static List<AnimalType> elites() {
        return List.of(AnimalType.byId("thornback_hare"), AnimalType.byId("hornet_queen"), AnimalType.byId("meadow_lynx"));
    }

    /** What that quest asks is done, whatever it takes. */
    private void doIt(String quest) {
        switch (quest) {
            case "friends" -> lead(MOLE, 3);
            case "trials" -> save.remembered.addAll(List.of("won_warrior", "won_hunter"));
            case "riddle" -> beat(culprit());
            case "hive" -> lead(HIVE, 1);
            case "tracks" -> {
                w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
                if (!"tracks".equals(quests.followed())) {
                    quests.follow("tracks");
                }
                for (int i = 0; i < 200 && mode.village().of(Person.STRANGER) == null; i++) {
                    double[] to = quests.places().get(0);
                    w.player.setPosition(to[0], to[1]);
                    app.steps(1);
                }
                isTrue("the stranger speaks", ask(Person.STRANGER, "accept:offer"));
                if (Math.random() < 0.5) {
                    isTrue("an answer", ask(Person.STRANGER, Math.random() < 0.5 ? "essence:40" : "+helped_cult"));
                }
                walkTo(Person.ELDER);
            }
            case "button" -> {
                w.player.setPosition(quests.pet.x(), quests.pet.y());
                app.steps(2);
                bringHome();
            }
            default -> throw new AssertionError("nobody taught the test the quest " + quest);
        }
        app.steps(1);
    }

    /** Beside the pen, and the time for the rabbit to come. */
    private void bringHome() {
        walkTo(Person.KEEPER);
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
        for (int i = 0; i < 900 && quests.pet.isOut(); i++) {
            app.steps(1);
        }
    }

    /** Beside that one, by a flight. */
    private void walkTo(Person p) {
        Village.Villager v = mode.village().of(p);
        w.player.setPosition(v.x() + w.ts, v.y() + w.ts);
        app.steps(5);
    }

    // ------------------------------------------------------------------ THE RULES

    @Check("every quest can be accepted, done and handed in, in any order the village gives them, also with the game closed and opened between two of them")
    void anyOrder() {
        for (int turn = 0; turn < 2; turn++) {
            save.bossDefeated[0] = true;
            List<String> left = new ArrayList<>(all());
            while (!left.isEmpty()) {
                Collections.shuffle(left);
                String q = left.stream().filter(one -> quests.stage(one) == Stage.NEW).findFirst().orElseThrow();
                accept(q);
                if (turn == 1) {
                    again();
                }
                if (quests.stage(q) != Stage.READY) {
                    doIt(q);
                }
                handIn(q);
                left.remove(q);
            }
            isTrue("nothing goes on but the offer", quests.known().stream().allMatch(q -> q.equals("offer") || quests.stage(q) == Stage.DONE));
            begin(SaveData.create(3), 0);
        }
    }

    @Check("one story at a time: who gave a quest speaks of what is left of it and has no other one meanwhile; nobody ever leaves more than three answers")
    void oneStoryAtATime() {
        for (int turn = 0; turn < 3; turn++) {
            begin(SaveData.create(3), turn);
            if (turn > 0) {
                save.bossDefeated[0] = true;
                isTrue("the news first, once", ask(Person.ELDER, "+told_first"));
            }
            for (int given = 0; given < 6; given++) {
                fewAnswers();
                List<String> next = new ArrayList<>(all().stream().filter(one -> quests.stage(one) == Stage.NEW).toList());
                if (next.isEmpty()) {
                    break;
                }
                Collections.shuffle(next);
                String q = next.get(0);
                accept(q);
                fewAnswers();
                if (quests.stage(q) == Stage.OPEN) {
                    onlyThat(q);
                    doIt(q);
                }
                fewAnswers();
                handIn(q);
            }
        }
    }

    @Check("a quest that could be had waits until the one of the same person that goes on is over")
    void nextOneWaits() {
        accept("trials");
        same("another person's can be had", Stage.NEW, quests.stage("friends"));
        doIt("trials");
        same("the other one waits", Stage.HIDDEN, quests.stage("hive"));
        handIn("trials");
        same("now it can be had", Stage.NEW, quests.stage("hive"));
    }

    /** What that quest's giver says while it goes on: a text of its own that ends in "_left". */
    private void onlyThat(String quest) {
        Person giver = Quests.from(quest);
        if (giver == null) {
            return;
        }
        isTrue(quest + ": what is left of it, " + mode.talkTo(giver), mode.talkTo(giver).toString().contains("_left "));
        isTrue("no other one of theirs is to be had", all().stream().noneMatch(q -> Quests.from(q) == giver && quests.stage(q) == Stage.NEW));
        for (String other : all()) {
            isTrue(other + " is not offered", Quests.from(other) != giver || Talking.leadTo(mode, giver, "accept:" + other) == null);
        }
    }

    /** Whatever one says to them: walks through every talk, by words alone. */
    private void fewAnswers() {
        for (Person p : Person.values()) {
            for (int walk = 0; walk < 40; walk++) {
                Talk talk = mode.talkTo(p);
                boolean goesOn = true;
                for (int said = 0; goesOn && said < 6; said++) {
                    int answers = talk.answers().size(), i = (int) (Math.random() * answers);
                    isTrue(answers + " answers: " + talk, answers > 0 && answers <= Talk.ANSWERS);
                    goesOn = talk.answers().get(i).line().does().isEmpty() && talk.answer(i);
                }
            }
        }
    }

    /** Every quest of the village; what the stranger wants has its own tests. */
    private static List<String> all() {
        List<String> all = new ArrayList<>(List.of(Story.text("quests").split(" ")));
        all.removeAll(List.of("offer", "ambush"));
        return all;
    }

    @Check("three tamed creatures that follow make the first quest ready, two do not; it brings gold and essence once")
    void friends() {
        accept("friends");
        lead(MOLE, 2);
        same("two", Stage.OPEN, quests.stage("friends"));
        isTrue("not to be handed in", !ask(Person.ELDER, "finish:friends"));
        lead(MOLE, 1);
        double gold = save.gold, essence = w.essenceEarned;
        handIn("friends");
        isTrue("a reward", save.gold > gold && w.essenceEarned > essence);
        isTrue("once", !ask(Person.ELDER, "finish:friends") && !ask(Person.ELDER, "accept:friends"));
    }

    @Check("the riddle comes after the first quest, and another beast did it in another save")
    void riddleGiven() {
        same("not yet", Stage.HIDDEN, quests.stage("riddle"));
        isTrue("not offered", !ask(Person.ELDER, "accept:riddle"));
        AnimalType first = culprit();
        save.created += 1000;
        isTrue("another", culprit() != first);
    }

    @Check("what a beast left is seen around its enclosure, once the riddle is accepted; only the beast that came to the village solves it")
    void riddle() {
        int[] middle = mode.info().eliteSpotsOf(0)[0];
        double x = (middle[0] + 8.5) * w.ts, y = (middle[1] + 0.5) * w.ts;
        w.player.setPosition(x, y);
        app.steps(2);
        walkTo(Person.ELDER);
        accept("friends");
        lead(MOLE, 3);
        handIn("friends");
        same("nothing seen before", 1, quests.notes("riddle").size());
        beat(culprit());
        accept("riddle");
        same("what was beaten before does not count", Stage.OPEN, quests.stage("riddle"));
        same("three enclosures", 3, quests.places().size());
        w.player.setPosition(x, y);
        app.steps(2);
        same("seen from outside", 2, quests.notes("riddle").size());
        same("two left to look at", 2, quests.places().size());
        beat(another());
        same("not that one", Stage.OPEN, quests.stage("riddle"));
        beat(culprit());
        same("that one", Stage.READY, quests.stage("riddle"));
    }

    @Check("the riddle is lost to a rival who beats that beast first, not in the first minutes, nor for another beast; an ally's win is the player's; nothing else is ever lost")
    void race() {
        begin(SaveData.create(3), 2);
        accept("friends");
        lead(MOLE, 3);
        handIn("friends");
        accept("riddle");
        BotShaman rival = w.bots.get(0);
        mode.onWildKilledByBot(new Unit(culprit(), Unit.TEAM_WILD, w.ts), rival);
        same("too early", Stage.OPEN, quests.stage("riddle"));
        save.calendar += 3600;
        mode.onWildKilledByBot(new Unit(another(), Unit.TEAM_WILD, w.ts), rival);
        same("another beast", Stage.OPEN, quests.stage("riddle"));
        Unit elite = new Unit(culprit(), Unit.TEAM_WILD, w.ts);
        mode.onWildKilledByBot(elite, rival);
        same("lost", Stage.LOST, quests.stage("riddle"));
        app.steps(1);
        isTrue("followed no more", quests.followed() == null);
        String said = mode.talkTo(Person.ELDER).says();
        isTrue("she speaks of it, once", ask(Person.ELDER, "+told_lost") && !said.equals(mode.talkTo(Person.ELDER).says()));

        begin(SaveData.create(3), 2);
        accept("friends");
        lead(MOLE, 3);
        handIn("friends");
        accept("riddle");
        save.calendar += 3600;
        w.diplomacy.ally(w.bots.get(0).team, Unit.TEAM_PLAYER, Double.POSITIVE_INFINITY);
        app.steps(1);
        mode.onWildKilledByBot(new Unit(culprit(), Unit.TEAM_WILD, w.ts), w.bots.get(0));
        same("with an ally", Stage.READY, quests.stage("riddle"));
    }

    /** The first quest is over, and the riddle can be asked for, with that many rivals. */
    private void untilTheRiddle(int rivals) {
        begin(SaveData.create(3), rivals);
        accept("friends");
        lead(MOLE, 3);
        handIn("friends");
    }

    @Check("the Elder says before the riddle that the others are shamans like the player, for how long they leave it, and that it is had only once")
    void warned() {
        untilTheRiddle(1);
        Talk talk = Talking.leadTo(mode, Person.ELDER, "+told_fair");
        for (String said : new String[]{"shamans like you", "for 20 minutes", "only one feast"}) {
            isTrue(said + ": " + talk.says(), talk.says().contains(said));
        }
        talk.answer(Talking.at(talk, "+told_fair"));
        isTrue("what they are: " + talk.says(), talk.says().contains("other players") && talk.says().contains("the same prices"));
        isTrue("and the riddle is still to be had there", Talking.at(talk, "accept:riddle") >= 0);
    }

    @Check("a quest that can be had only once says so in the journal as long as it goes on, and when a rival can take it from now on; alone, nothing hurries")
    void onlyOnce() {
        untilTheRiddle(1);
        same("one that waits", "", quests.once("trials"));
        accept("riddle");
        app.steps(2);
        app.press(Keys.VK_J);
        app.steps(2);
        isTrue("in the journal", app.texts().contains("Only once") && app.texts().contains("20 min"));
        app.press(Keys.VK_J);
        save.calendar += 19 * 60;
        app.steps(1);
        isTrue("a minute left", quests.once("riddle").contains("1 min") && !save.remembered.contains("riddle_race"));
        save.calendar += 60;
        app.steps(1);
        isTrue("the race: " + quests.once("riddle"), quests.once("riddle").contains("looking for it now") && save.remembered.contains("riddle_race"));
        beat(culprit());
        same("nothing hurries any more", "", quests.once("riddle"));

        untilTheRiddle(0);
        accept("riddle");
        same("alone", "", quests.once("riddle"));
    }

    @Check("who loses the riddle to a rival still has a part of its reward from the Elder, once")
    void consoled() {
        untilTheRiddle(1);
        accept("riddle");
        save.calendar += 20 * 60;
        mode.onWildKilledByBot(new Unit(culprit(), Unit.TEAM_WILD, w.ts), w.bots.get(0));
        same("lost", Stage.LOST, quests.stage("riddle"));
        double had = w.essenceEarned;
        isTrue("she kept something", ask(Person.ELDER, "+told_lost"));
        near("essence", had + 60, w.essenceEarned, 1e-6);
        isTrue("once", !ask(Person.ELDER, "+told_lost"));
    }

    @Check("a quest about a mini boss leads to where it stands, and says a side gate only of one that keeps a gate, a lair only of one that lives in one")
    void miniBossPlaces() throws IOException {
        Properties story = new Properties();
        try (InputStream in = Story.class.getResourceAsStream("/" + Story.FILE)) {
            story.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        for (String quest : List.of(Story.text("quests").split(" "))) {
            String where = story.getProperty("quest." + quest + ".where", "");
            if (!where.startsWith("guard:")) {
                continue;
            }
            AnimalType mini = AnimalType.byId(where.substring("guard:".length()));
            int place = mode.guardSpot(mini.zone, mini)[0];
            WorldInfo.Gate at = mode.info().sideGates().get(place);
            w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e9;
            w.player.setPosition((at.guard[0] + 4.5) * w.ts, (at.guard[1] + 0.5) * w.ts);
            app.steps(120);
            same("who stands there", mini, mode.guardUnit(place).type);
            String said = story.stringPropertyNames().stream().filter(k -> k.startsWith("quest." + quest + ".")
                    || k.startsWith("talk." + Quests.from(quest).id() + "." + quest)).map(story::getProperty).reduce("", (a, b) -> a + "\n" + b);
            isTrue(quest + " says where", said.contains(at.lair ? "lair" : "side gate"));
            isTrue(quest + " says nothing else", !said.contains(at.lair ? "side gate" : "lair"));
        }
    }

    @Check("the Hive Mother can be left to the Trainer for a level of the staff, or kept; the same essence for bringing her, either way")
    void hive() {
        for (boolean give : new boolean[]{true, false}) {
            begin(SaveData.create(3), 0);
            accept("trials");
            doIt("trials");
            isTrue("the staff chosen", ask(Person.TRAINER, "gift:staff"));
            same("a first staff", 0, save.equipment.level(Equipment.Kind.STAFF));
            accept("hive");
            isTrue("it leads to her lair", quests.places().size() == 1);
            doIt("hive");
            double essence = w.essenceEarned;
            if (give) {
                isTrue("given", ask(Person.TRAINER, "give:hive_mother"));
                isTrue("she left the army", w.army.minions.stream().noneMatch(u -> u.type == HIVE) && w.units.stream().noneMatch(u -> u.type == HIVE));
                same("a level of the staff", 1, save.equipment.level(Equipment.Kind.STAFF));
            } else {
                isTrue("kept", ask(Person.TRAINER, "+kept_hive"));
                isTrue("she stays", w.army.minions.stream().anyMatch(u -> u.type == HIVE));
                same("the staff as it was", 0, save.equipment.level(Equipment.Kind.STAFF));
            }
            near("the essence", 50 * w.essenceMul, w.essenceEarned - essence, 1e-9);
            same("done", Stage.DONE, quests.stage("hive"));
        }
    }

    @Check("who kept the Hive Mother can still leave her to the Trainer while she follows: the same level of the staff, no essence a second time, and once")
    void hiveLater() {
        accept("trials");
        doIt("trials");
        isTrue("the staff chosen", ask(Person.TRAINER, "gift:staff"));
        accept("hive");
        doIt("hive");
        isTrue("kept", ask(Person.TRAINER, "+kept_hive"));
        int essence = w.essenceAtHut(save);
        Unit she = w.army.minions.stream().filter(u -> u.type == HIVE).findFirst().orElseThrow();
        w.removeUnit(she);
        isTrue("nothing said of her once she is gone", Talking.leadTo(mode, Person.TRAINER, "give:hive_mother") == null);
        lead(HIVE, 1);
        isTrue("one can still train", Talking.leadTo(mode, Person.TRAINER, "try:hunter") != null);
        isTrue("given after all", ask(Person.TRAINER, "give:hive_mother"));
        same("a level of the staff", 1, save.equipment.level(Equipment.Kind.STAFF));
        same("no essence again, none to pay", essence, w.essenceAtHut(save));
        isTrue("she lives in the village", save.remembered.contains("gave_hive") && !save.remembered.contains("kept_hive") && w.army.minions.stream().noneMatch(u -> u.type == HIVE));
        lead(HIVE, 1);
        isTrue("only once", Talking.leadTo(mode, Person.TRAINER, "give:hive_mother") == null);
    }

    /** Beside the Trainer, the talk opened and read to its answers: whether this one is written in gold. */
    private boolean inGold(String answer) {
        var he = mode.village().of(Person.TRAINER);
        w.player.setPosition(he.x() + w.ts, he.y());
        app.steps(1);
        app.press(Keys.VK_T);
        for (int i = 0; i < 9 && app.texts().contains("continue ("); i++) {
            app.press(Keys.VK_1);
        }
        List<String> calls = app.drawn().calls;
        int said = 0;
        while (!calls.get(said).startsWith("drawString ") || !calls.get(said).contains(answer)) {
            said++;
        }
        String color = calls.subList(0, said).stream().filter(c -> c.startsWith("setColor ")).reduce((a, b) -> b).orElseThrow();
        app.press(Keys.VK_ESCAPE);
        same("the talk is over", "NONE", app.menu());
        return color.contains(Ui.GOLD.toString());
    }

    @Check("of the Trainer's two offers the one that brings more is lit in gold, now and later: the Hive Mother left to him")
    void best() {
        accept("trials");
        doIt("trials");
        ask(Person.TRAINER, "gift:staff");
        accept("hive");
        doIt("hive");
        for (String then : new String[]{"+kept_hive", ""}) {
            Talk talk = Talking.leadTo(mode, Person.TRAINER, "give:hive_mother");
            for (Talk.Answer a : talk.answers()) {
                same(a.text() + " is lit", a.line().does().contains("give:hive_mother"), a.best());
                isTrue("no star is shown", !a.text().contains("*"));
                same(a.text() + " in gold", a.best(), inGold(a.text()));
            }
            isTrue("then", then.isEmpty() || ask(Person.TRAINER, then));
        }
    }

    @Check("the Keeper's rabbit runs away once met, waits on open ground out of the village, follows whoever comes near along the way they walk, and is home at its pen")
    void button() {
        isTrue("in its pen", !quests.pet.isOut());
        accept("button");
        double startX = (mode.info().startCol + 0.5) * w.ts, startY = (mode.info().startRow + 0.8) * w.ts;
        double x = quests.pet.x(), y = quests.pet.y();
        isTrue("away, on open ground", quests.pet.isOut() && Math.hypot(x - startX, y - startY) > 12 * w.ts && !w.isBlocked(x, y, w.player));
        same("in the first zone", 0, mode.zoneAt(x, y));
        app.steps(60);
        near("it waits", x, quests.pet.x(), 1e-9);
        w.player.setPosition(x + 2 * w.ts, y);
        app.steps(2);
        isTrue("it is followed no more on the map but to the pen", quests.places().get(0)[0] != x);
        for (int i = 0; i < 200; i++) {
            app.keyH.inject(Keys.VK_LEFT, true);
            app.steps(1);
            isTrue("behind, near", w.player.distanceTo(quests.pet.x(), quests.pet.y()) < 4 * w.ts);
        }
        app.keyH.inject(Keys.VK_LEFT, false);
        app.steps(1);
        int bells = save.count(Item.TAMING_BELL);
        same("not home yet", Stage.OPEN, quests.stage("button"));
        bringHome();
        handIn("button");
        isTrue("back in the pen", !quests.pet.isOut());
        same("the bell", bells + 1, save.count(Item.TAMING_BELL));
        isTrue("a pen", mode.village().places.stream().anyMatch(p -> p.what() == Building.PEN));
    }

    @Check("the wild leaves the lost rabbit in peace; brought down on the player's order, it waits again where it hid the next morning")
    void rabbitFalls() {
        accept("button");
        double x = quests.pet.x(), y = quests.pet.y();
        double much = 1e18;       // a wolf of zone 5 bites for 1e12
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = much;
        w.player.dmg = 0;
        w.player.setPosition(x + w.ts, y);
        app.steps(2);
        double full = rabbit().hp;
        WildPack wolves = w.spawnPack(AnimalType.WOLF, x, y, 5, 12);
        w.time += World.HUNGER_SECONDS;       // hungry, they go for anybody, even for a shaman this strong
        double least = much;
        for (int i = 0; i < 300; i++) {
            app.steps(1);
            near("in peace", full, rabbit().hp, 1e-6);
            least = Math.min(least, w.player.hp);
        }
        isTrue("while the wolves bite the shaman beside it", least < much);
        w.removePack(wolves);
        w.player.dmg = 1e9;
        app.press(Keys.VK_K);
        for (int i = 0; i < 1200 && rabbit() != null; i++) {
            app.steps(1);
        }
        isTrue("brought down", rabbit() == null);
        app.press(Keys.VK_K);
        save.calendar += World.DAY_SECONDS;
        w.player.setPosition(x + 10 * w.ts, y);
        app.steps(2);
        isTrue("up again, and lost again", rabbit() != null && quests.pet.isOut() && quests.pet.x() == x && quests.pet.y() == y);
    }

    /** Its body in the world, or null. */
    private Unit rabbit() {
        return w.units.stream().filter(u -> u.isVillager() && u.distanceTo(quests.pet.x(), quests.pet.y()) < 1).findFirst().orElse(null);
    }

    @Check("behind a shaman who walks, the rabbit walks as fast and the same way, step after step: it does not shake")
    void steady() {
        accept("button");
        w.player.setPosition(quests.pet.x() + 2 * w.ts, quests.pet.y());
        app.keyH.inject(Keys.VK_LEFT, true);
        app.steps(20);
        app.keyH.inject(Keys.VK_LEFT, false);
        // Along the road home, where nothing stops the shaman
        w.player.setPosition((mode.info().startCol + 0.5) * w.ts, (mode.info().startRow + 0.8) * w.ts);
        for (int i = 0; i < 1200 && w.player.distanceTo(quests.pet.x(), quests.pet.y()) > 2 * w.ts; i++) {
            app.steps(1);
        }
        for (int key : List.of(Keys.VK_RIGHT, Keys.VK_LEFT)) {
            app.keyH.inject(key, true);
            app.steps(70);
            double x = quests.pet.x(), y = quests.pet.y(), me = w.player.x, meY = w.player.y;
            for (int i = 0; i < 40; i++) {
                app.steps(1);
                double mine = Math.hypot(w.player.x - me, w.player.y - meY), its = Math.hypot(quests.pet.x() - x, quests.pet.y() - y);
                isTrue("the shaman walks", mine > 1);
                near("as fast, step " + i, mine, its, 0.35 * mine);
                x = quests.pet.x();
                y = quests.pet.y();
                me = w.player.x;
                meY = w.player.y;
            }
            app.keyH.inject(key, false);
            app.steps(30);
            near("it stands when the shaman does", 0, Math.hypot(quests.pet.x() - x, quests.pet.y() - y), w.ts);
        }
    }

    @Check("a key follows the quests that go on one after the other, and the screen tells which of how many")
    void rotate() {
        accept("friends");
        accept("trials");
        accept("button");
        for (String next : List.of("friends", "trials", "button", "friends")) {
            app.press(Keys.VK_V);
            same("followed", next, quests.followed());
            isTrue("on the screen", app.texts().contains(Quests.name(next)) && app.texts().contains((List.of("friends", "trials", "button").indexOf(next) + 1) + "/3"));
        }
        quests.follow("friends");
        isTrue("none", quests.followed() == null);
        app.press(Keys.VK_V);
        same("the first again", "friends", quests.followed());
    }

    @Check("quests are kept when the game is closed, after a fall and in the next cycle, and so is the one followed")
    void kept() {
        accept("friends");
        accept("button");
        accept("trials");
        quests.follow("button");
        again();
        same("followed", "button", quests.followed());
        same("three accepted", 3, quests.known().size());
        isTrue("the rabbit waits still", quests.pet.isOut());
        lead(MOLE, 3);
        handIn("friends");
        save.cycleWon = true;
        w.damage(w.player, 1e9, null);
        app.steps(400);
        begin(SaveData.select(3), 0);
        same("the next cycle", 1, save.cycle);
        same("done stays done", Stage.DONE, quests.stage("friends"));
        same("the others go on", Stage.OPEN, quests.stage("trials"));
    }

    @Check("J opens the journal, which tells each quest, what it asks and what was found out; the one followed is on the screen until it is not followed any more")
    void journal() {
        app.press(Keys.VK_J);
        same("open", "JOURNAL", app.menu());
        isTrue("nothing yet", app.texts().contains("No quest yet"));
        app.press(Keys.VK_J);
        same("shut", "NONE", app.menu());
        isTrue("nothing on the screen", !app.texts().contains(Quests.name("friends")));
        accept("friends");
        lead(MOLE, 2);
        isTrue("on the screen, with its count", app.texts().contains(Quests.name("friends")) && app.texts().contains("2 of 3"));
        app.press(Keys.VK_J);
        isTrue("its name and who gave it", app.texts().contains(Quests.name("friends")) && app.texts().contains(Person.ELDER.displayName()));
        app.clickOn("Stop following");
        app.press(Keys.VK_J);
        isTrue("not on the screen any more", !app.texts().contains(Quests.name("friends")));
    }

    @Check("what an answer brings is saved with the quest: a game cut short right after keeps both")
    void savedTogether() {
        w.army.cap = 30;
        accept("friends");
        lead(MOLE, 3);
        mode.saveRun();
        double before = w.essenceEarned;
        handIn("friends");
        double after = w.essenceEarned;
        isTrue("essence for it", after > before);
        SaveData.finishWriting();
        begin(SaveData.select(3), 0);
        same("done", Stage.DONE, quests.stage("friends"));
        near("and paid", after, w.essenceEarned, 1e-6);
    }

    @Check("the essence told is the essence received, Fortune counted")
    void fortune() {
        save.upgrades[Upgrade.FORTUNE.ordinal()] = 5;
        begin(save, 0);
        w.army.cap = 30;
        accept("friends");
        lead(MOLE, 3);
        double before = w.essenceEarned;
        handIn("friends");
        String told = "Received: " + Math.round(w.essenceEarned - before) + " essence";
        isTrue(told, w.events.stream().anyMatch(e -> e.text().equals(told)));
    }

    @Check("an ally who beats another beast than the right one, far away, tells the player nothing about the riddle")
    void allyBeatsAnother() {
        begin(SaveData.create(3), 2);
        w.army.cap = 30;
        accept("friends");
        lead(MOLE, 3);
        handIn("friends");
        accept("riddle");
        BotShaman ally = w.bots.get(0);
        w.diplomacy.ally(ally.team, Unit.TEAM_PLAYER, 1e6);
        app.steps(600);
        mode.guards().eliteOnPaper(another(), ally);
        app.steps(2);
        isTrue("nothing said", !app.texts().contains(Story.text("riddle.wrong")));
        same("it goes on", Stage.OPEN, quests.stage("riddle"));
    }

    @Check("an elite that a rival far away beats again does not come back later for it")
    void oneClock() {
        begin(SaveData.create(3), 1);
        AnimalType elite = another(0);
        BotShaman rival = w.bots.get(0);
        w.diplomacy.ally(rival.team, Unit.TEAM_PLAYER, 1e6);
        mode.guards().eliteOnPaper(elite, rival);
        app.steps(60);
        double left = mode.spotEliteRespawnLeft(mode.spotOfElite(0, elite)[0]);
        isTrue("gone", left > 0);
        mode.guards().eliteOnPaper(elite, rival);
        isTrue("as before", mode.spotEliteRespawnLeft(mode.spotOfElite(0, elite)[0]) <= left);
    }

    private static AnimalType another(int i) {
        return elites().get(i);
    }
}
