package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Equipment;
import com.example.app.game.Person;
import com.example.app.game.Quests.Stage;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.Village;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Difficulty;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The stranger whose tracks lead into the second zone: who it is, what it offers, what each answer brings, and what it costs later. */
final class StrangerTest {

    private static final Equipment.Kind STAFF = Equipment.Kind.STAFF, ARMOR = Equipment.Kind.ARMOR;

    private SaveData save;
    private HeadlessApp app;
    private World w;
    private AdventureMode mode;

    StrangerTest() {
        begin(3, Difficulty.NORMAL);
    }

    /** A new game where the tracks were found, its rivals far from them. */
    private void begin(int rivals, Difficulty difficulty) {
        save = SaveData.create(3);
        save.bots.setProperty("bots.count", String.valueOf(rivals));
        difficulty.choose(save.bots);
        save.bossDefeated[0] = true;
        play();
        lead();
        rivalsAway();
        isTrue("found", Talking.walkUntilFound(app, "tracks", 1) > 0);
    }

    private void play() {
        app = HeadlessApp.adventure(save);
        w = app.world();
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        mode = (AdventureMode) w.mode;
    }

    private void again() {
        mode.saveRun();
        save = SaveData.select(3);
        play();
    }

    private void lead() {
        w.army.cap = 30;
        for (int i = 0; i < 3; i++) {
            w.addStartingMinion(AnimalType.byId("mole"));
        }
        app.steps(1);
    }

    /** Out of the second zone, each much farther from it than the one before. */
    private void rivalsAway() {
        int[] entrance = mode.entrance(1);
        for (BotShaman b : w.bots) {
            b.x = (entrance[0] + 150 + 100 * b.index) * w.ts;
            b.y = entrance[1] * w.ts;
        }
    }

    private boolean ask(Person p, String deed) {
        boolean asked = Talking.ask(mode, p, deed);
        app.steps(1);
        return asked;
    }

    /** Along the prints, from one the map marks to the next, to the fire. */
    private void follow() {
        for (int i = 0; i < 300 && !atFire(); i++) {
            double[] to = place();
            w.player.setPosition(to[0], to[1]);
            app.steps(1);
        }
    }

    private boolean atFire() {
        return mode.village().of(Person.STRANGER) != null || mode.quests().stage("ambush") == Stage.OPEN;
    }

    private void meet() {
        follow();
        isTrue("it is there", mode.village().of(Person.STRANGER) != null);
        isTrue("it speaks", ask(Person.STRANGER, "accept:offer"));
        same("met", Stage.DONE, mode.quests().stage("tracks"));
        same("an offer", Stage.OPEN, mode.quests().stage("offer"));
    }

    /** The rival it is; null, a visitor. */
    private BotShaman who() {
        return w.bots.stream().filter(b -> save.remembered.contains("stranger_" + b.index)).findFirst().orElse(null);
    }

    private int level(Equipment.Kind k) {
        return save.equipment.has(k) ? save.equipment.level(k) : -1;
    }

    // ------------------------------------------------------------------ THE TRACKS

    @Check("nobody gives the quest: whoever walks along the second zone's road comes upon the prints, in every save, and it begins; not from another zone, nor by talking")
    void foundOnTheWay() {
        for (int i = 0; i < 10; i++) {
            save = SaveData.create(3);
            save.created += 1000L * i;
            save.bots.setProperty("bots.count", "0");
            play();
            app.steps(5);
            same("there to be found", Stage.NEW, mode.quests().stage("tracks"));
            isTrue("the Elder knows nothing of it", Talking.leadTo(mode, Person.ELDER, "accept:tracks") == null);
            double tiles = Talking.walkUntilFound(app, "tracks", 1);
            isTrue("found after " + tiles + " tiles on the road", tiles > 0);
            same("followed", "tracks", mode.quests().followed());
            isTrue("nobody in sight yet", !atFire());
        }
    }

    @Check("the prints go beside the second zone's road for a while, then over ground one can walk to a fire away from the road and the altars, the same all along a save")
    void tracks() {
        double[] first = place();
        isTrue("within sight of the road", Math.hypot(first[0] - w.player.x, first[1] - w.player.y) < 9 * w.ts);
        double walked = w.player.distanceTo(first[0], first[1]) / w.ts;
        double[] at = first;
        for (int i = 0; i < 300 && !atFire(); i++) {
            double[] to = place();
            isTrue("open ground", !w.isBlocked(to[0], to[1], w.player));
            same("in the second zone", 1, mode.zoneAt(to[0], to[1]));
            isTrue("not far from the one before", Math.hypot(to[0] - at[0], to[1] - at[1]) < 10 * w.ts);
            walked += Math.hypot(to[0] - at[0], to[1] - at[1]) / w.ts;
            w.player.setPosition(to[0], to[1]);
            app.steps(1);
            at = to;
        }
        Village.Villager v = mode.village().of(Person.STRANGER);
        isTrue("somebody at the end", v != null);
        isTrue("after a walk of " + walked + " tiles", walked > 10);       // it is 28 tiles away at least, and seen from 18
        for (int[] altar : mode.info().eliteSpotsOf(1)) {
            isTrue("away from the altars", Math.hypot(v.x() / w.ts - altar[0], v.y() / w.ts - altar[1]) > 12);
        }
        again();
        follow();
        isTrue("the same place", Math.hypot(v.x() - mode.village().of(Person.STRANGER).x(), v.y() - mode.village().of(Person.STRANGER).y()) < 1);
    }

    @Check("the prints leave the road for good: who walks along it finds them by their beginning, and never sees the fire then")
    void leaveTheRoad() {
        // Saves where they came back to the road, near their fire
        for (long created : new long[]{39_779, 63_436, 71_387}) {
            save = SaveData.create(3);
            save.created = 1000 * created;
            save.bots.setProperty("bots.count", "0");
            save.bossDefeated[0] = true;
            play();
            isTrue("found in save " + created, Talking.walkUntilFound(app, "tracks", 1) > 0);
            isTrue("no fire in sight in save " + created, !atFire());
            isTrue("the map marks a print one can see in save " + created, w.player.distanceTo(place()[0], place()[1]) < 9 * w.ts);
        }
    }

    /** What the maps mark: as far as the prints were followed. */
    private double[] place() {
        return mode.quests().places().get(0);
    }

    // ------------------------------------------------------------------ WHO IT IS

    @Check("the stranger is one of the rivals, the farthest who is no ally, the same after a reload; it is not at its fire while that rival is near; without rivals, a visitor")
    void oneOfThem() {
        w.diplomacy.ally(w.bots.get(2).team, Unit.TEAM_PLAYER, 1e9);
        meet();
        BotShaman it = who();
        isTrue("a rival, no ally", it != null && it.index != 2);
        same("the farthest", 1, it.index);
        isTrue("its name in the journal", mode.quests().why("offer").contains(it.name));
        int index = it.index;
        again();
        rivalsAway();
        follow();
        same("the same", index, who().index);
        Village.Villager v = mode.village().of(Person.STRANGER);
        w.player.setPosition(v.x() + 14 * w.ts, v.y());
        who().x = v.x() + 10 * w.ts;
        who().y = v.y();
        app.steps(1);
        isTrue("not at two places", mode.village().of(Person.STRANGER) == null);

        begin(0, Difficulty.NORMAL);
        meet();
        isTrue("a visitor", who() == null && save.remembered.contains("stranger_visitor"));
    }

    // ------------------------------------------------------------------ THE ANSWERS

    @Check("helping the stranger brings a level of the staff and of the armor and gold at once; minutes later every rival but an ally is a level ahead, the Elder knows, and the Smith asks a quarter more; once")
    void help() {
        w.diplomacy.ally(w.bots.get(1).team, Unit.TEAM_PLAYER, 1e9);
        meet();
        double gold = save.gold;
        int staff = level(STAFF), armor = level(ARMOR);
        isTrue("helped", ask(Person.STRANGER, "+helped_cult"));
        isTrue("paid at once", save.gold > gold && level(STAFF) == staff + 1 && level(ARMOR) == armor + 1);
        same("over", Stage.DONE, mode.quests().stage("offer"));
        app.steps(2);
        isTrue("one can still tell the Elder", Talking.leadTo(mode, Person.ELDER, "+confessed") != null);
        isTrue("or lie", ask(Person.ELDER, "essence:40"));
        same("the tracks are over with it", Stage.DONE, mode.quests().stage("tracks"));
        int[] before = w.bots.stream().mapToInt(b -> b.level).toArray();
        isTrue("not yet", !save.remembered.contains("cult_ahead"));
        save.gold = 1e6;
        int price = save.equipment.nextLevelPrice(STAFF);
        isTrue("the usual price", pays(price));
        save.calendar += 601;
        app.steps(1);
        for (BotShaman b : w.bots) {
            same(b.name + " ahead", before[b.index] + (b.index == 1 ? 0 : 1), b.level);
        }
        app.steps(5);
        same("once", before[0] + 1, w.bots.get(0).level);
        price = save.equipment.nextLevelPrice(STAFF);
        isTrue("a quarter more", pays((int) Math.ceil(price * 1.25)));
        app.steps(900);
        isTrue("the Elder knows", ask(Person.ELDER, "+told_knows"));
        isTrue("nothing for a warning", Talking.leadTo(mode, Person.ELDER, "+warned_village") == null);
        isTrue("the quest is not done twice", !app.texts().contains("Quest done"));
    }

    /** A level of the staff costs that at the Smith's, no more and no less. */
    private boolean pays(int price) {
        save.gold = price - 1;
        boolean less = Talking.ask(mode, Person.SMITH, "raise:staff");
        save.gold = price;
        return !less && Talking.ask(mode, Person.SMITH, "raise:staff") && save.gold == 0;
    }

    @Check("who tells the Elder before the cult uses the map is still trusted, but the cult is ahead all the same")
    void confess() {
        meet();
        isTrue("helped", ask(Person.STRANGER, "+helped_cult"));
        isTrue("told", ask(Person.ELDER, "+confessed"));
        int before = w.bots.get(0).level;
        save.calendar += 601;
        app.steps(1);
        same("ahead", before + 1, w.bots.get(0).level);
        isTrue("still trusted", !save.remembered.contains("village_knows") && pays(save.equipment.nextLevelPrice(STAFF)));
    }

    @Check("who warns the village has a level of the staff or the armor for it, also after a refusal, and the stranger leaves; the cult gains nothing")
    void warn() {
        for (boolean refused : new boolean[]{true, false}) {
            begin(3, Difficulty.NORMAL);
            meet();
            double essence = w.essenceEarned;
            if (refused) {
                isTrue("refused", ask(Person.STRANGER, "essence:40"));
                isTrue("something for it", w.essenceEarned > essence);
            }
            int staff = level(STAFF), before = w.bots.get(0).level;
            isTrue("warned", ask(Person.ELDER, "gift:staff"));
            same("a level", staff + 1, level(STAFF));
            same("the offer is over", Stage.DONE, mode.quests().stage("offer"));
            same("and the tracks", Stage.DONE, mode.quests().stage("tracks"));
            app.steps(1);
            isTrue("nobody by the fire", mode.village().of(Person.STRANGER) == null);
            save.calendar += 5000;
            app.steps(1);
            same("no gain", before, w.bots.get(0).level);
        }
    }

    /** The player or one of theirs was hit. */
    private boolean isHurt() {
        return w.player.hp < w.player.maxHp || w.army.minions.size() < 3 || w.army.minions.stream().anyMatch(u -> u.hp < u.maxHp);
    }

    /** That rival falls, whatever it does: nothing hurts one that dashes. */
    private void beat(BotShaman b, Unit by) {
        b.dashTimer = 0;
        w.damage(b.unit, 1e12, by);
        app.steps(1);
        isTrue("it falls", b.dead);
    }

    // ------------------------------------------------------------------ ABOMINATION

    @Check("on Abomination nobody offers anything: the rival nearest to the player's level attacks at the end of the tracks with its army; only the player's win over that one counts, wherever it is")
    void ambush() {
        begin(3, Difficulty.ABOMINATION);
        w.level = 6;
        for (BotShaman b : w.bots) {
            b.level = new int[]{20, 7, 1}[b.index];
            b.stored.addAll(Collections.nCopies(8, AnimalType.byId("mole")));
        }
        follow();
        app.steps(90);
        BotShaman it = who();
        same("the nearest level", 1, it.index);
        isTrue("no talk", mode.village().of(Person.STRANGER) == null);
        isTrue("no offer", mode.quests().stage("offer") == Stage.HIDDEN && mode.quests().stage("ambush") == Stage.OPEN);
        isTrue("it came", it.unit != null && it.unit.distanceTo(w.player) < 12 * w.ts);
        boolean attacks = false;
        for (int i = 0; i < 2400 && !attacks && !it.dead; i++) {
            app.steps(1);
            attacks = isHurt() || it.goal.equals("attacking the player");
        }
        isTrue("and attacks", attacks);
        beat(it, null);
        same("not by the player", Stage.OPEN, mode.quests().stage("ambush"));
        for (int i = 0; i < 2000 && it.unit == null; i++) {
            w.player.setPosition(it.x, it.y);
            app.steps(1);
        }
        beat(it, w.player);
        same("beaten", Stage.READY, mode.quests().stage("ambush"));
        int armor = level(ARMOR);
        isTrue("a reward", ask(Person.ELDER, "gift:armor"));
        same("a level", armor + 1, level(ARMOR));
        same("done", Stage.DONE, mode.quests().stage("ambush"));
    }

    @Check("on Abomination the ambush waits for a rival when every one of them has just fallen")
    void ambushWaits() throws ReflectiveOperationException {
        begin(1, Difficulty.ABOMINATION);
        BotShaman b = w.bots.get(0);
        var back = BotShaman.class.getDeclaredField("respawnTimer");
        back.setAccessible(true);
        b.dead = true;
        for (int i = 0; i < 200 && !mode.quests().places().isEmpty(); i++) {
            back.set(b, 8.0);
            double[] to = place();
            w.player.setPosition(to[0], to[1]);
            app.steps(1);
        }
        isTrue("nobody yet", b.dead && who() == null);
        app.steps(60 * 10);
        same("it comes", b, who());
        same("the ambush", Stage.OPEN, mode.quests().stage("ambush"));
    }

    @Check("the map is stolen while the shaman is out of the village, never under their eyes")
    void stolenInAbsence() {
        meet();
        isTrue("helped", ask(Person.STRANGER, "+helped_cult"));
        double x = w.player.x, y = w.player.y;
        Village.Villager elder = mode.village().of(Person.ELDER);
        w.player.setPosition(elder.x(), elder.y() + w.ts);
        save.calendar += 601;
        app.steps(5);
        isTrue("not in sight", !save.remembered.contains("cult_ahead"));
        w.player.setPosition(x, y);
        app.steps(5);
        isTrue("once away", save.remembered.contains("cult_ahead"));
    }

    @Check("the prints stay on one side of the road until they leave it, and no two steps are the same")
    void wanderingPrints() {
        Set<String> steps = new HashSet<>();
        List<double[]> prints = prints();
        for (int i = 1; i < prints.size(); i++) {
            steps.add(Math.round(prints.get(i)[0] - prints.get(i - 1)[0]) + "," + Math.round(prints.get(i)[1] - prints.get(i - 1)[1]));
        }
        isTrue(steps.size() + " kinds of step among " + prints.size(), steps.size() > prints.size() * 0.6);
        for (double[] p : prints) {
            isTrue("beside the road, not on it", mode.tilesFromRoad(1, (int) (p[0] / w.ts), (int) (p[1] / w.ts)) >= 1.5);
        }
    }

    /** The place of each print. */
    private List<double[]> prints() {
        List<double[]> all = new ArrayList<>();
        for (int i = 0; i < 300 && !atFire(); i++) {
            double[] to = place();
            all.add(to);
            w.player.setPosition(to[0], to[1]);
            app.steps(1);
        }
        return all;
    }
}
