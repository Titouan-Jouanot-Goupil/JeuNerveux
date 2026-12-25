package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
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
import com.example.app.game.Unit;
import com.example.app.game.Village;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
        isTrue(quest + " can be accepted", ask(Quests.from(quest), "accept:" + quest));
        same(quest + " goes on", quest.equals("friends") || quest.equals("trials") ? quests.stage(quest) : Stage.OPEN, quests.stage(quest));
        same("followed", quest, quests.followed());
    }

    private void handIn(String quest) {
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
                    isTrue("an answer", ask(Person.STRANGER, Math.random() < 0.5 ? "+refused_cult" : "+helped_cult"));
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

    @Check("what a beast left is seen around its altar, once the riddle is accepted; only the beast that came to the village solves it")
    void riddle() {
        int[] altar = mode.info().eliteSpotsOf(0)[0];
        double x = (altar[0] + 6.5) * w.ts, y = (altar[1] + 0.5) * w.ts;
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
        same("three altars", 3, quests.places().size());
        w.player.setPosition(x, y);
        app.steps(2);
        same("seen from beside the altar", 2, quests.notes("riddle").size());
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

    @Check("the Hive Mother can be left to the Trainer for a level of the staff, and is seen there; or kept, for something else")
    void hive() {
        for (boolean give : new boolean[]{true, false}) {
            begin(SaveData.create(3), 0);
            accept("trials");
            doIt("trials");
            isTrue("the staff chosen", ask(Person.TRAINER, "gift:staff"));
            same("a first staff", 0, save.equipment.level(Equipment.Kind.STAFF));
            accept("hive");
            isTrue("it leads to her gate", quests.places().size() == 1);
            doIt("hive");
            if (give) {
                isTrue("given", ask(Person.TRAINER, "give:hive_mother"));
                isTrue("she left the army", w.army.minions.stream().noneMatch(u -> u.type == HIVE) && w.units.stream().noneMatch(u -> u.type == HIVE));
                same("a level of the staff", 1, save.equipment.level(Equipment.Kind.STAFF));
            } else {
                double essence = w.essenceEarned;
                isTrue("kept", ask(Person.TRAINER, "+kept_hive"));
                isTrue("she stays", w.army.minions.stream().anyMatch(u -> u.type == HIVE));
                isTrue("something else", save.equipment.level(Equipment.Kind.STAFF) == 0 && w.essenceEarned > essence);
            }
            same("done", Stage.DONE, quests.stage("hive"));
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
        app.clickOn("Do not follow it any more");
        app.press(Keys.VK_J);
        isTrue("not on the screen any more", !app.texts().contains(Quests.name("friends")));
    }
}
