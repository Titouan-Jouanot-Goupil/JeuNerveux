package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Keys;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Building;
import com.example.app.game.Equipment;
import com.example.app.game.HeroRoster;
import com.example.app.game.Person;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.Story;
import com.example.app.game.Talk;
import com.example.app.game.Unit;
import com.example.app.game.Village;
import com.example.app.game.WildPack;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The village around the first camp hut: its people, what they say and remember, the Smith's work and the Trainer's fights. */
final class VillageTest {

    private static final AnimalType RAT = AnimalType.byId("rat"), KING = AnimalType.byId("rat_king");

    private final SaveData save = SaveData.create(3);
    private final HeadlessApp app;
    private final World w;
    private final AdventureMode mode;

    VillageTest() {
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
        mode = (AdventureMode) w.mode;
    }

    private void standBy(Person p) {
        Village.Villager v = mode.village().of(p);
        w.player.setPosition(v.x(), v.y() + w.ts);
        app.steps(1);
    }

    /** A talk with that one, led to where an answer does that (whatever the texts say); null when there is no way to it. */
    private Talk leadTo(Person p, String deed) {
        for (int tries = 0; tries < 300; tries++) {
            Talk talk = mode.talkTo(p);
            for (int said = 0; said < 8; said++) {
                if (at(talk, deed) >= 0) {
                    return talk;
                }
                int i = (int) (Math.random() * talk.answers().size());
                boolean onlyWords = talk.answers().get(i).line().does().stream().allMatch(d -> d.startsWith("+"));
                if (onlyWords && !talk.answer(i)) {
                    break;
                }
            }
        }
        return null;
    }

    private static int at(Talk talk, String deed) {
        for (int i = 0; i < talk.answers().size(); i++) {
            if (talk.answers().get(i).line().does().contains(deed)) {
                return i;
            }
        }
        return -1;
    }

    /** That is asked of them, and they do it. */
    private void ask(Person p, String deed) {
        Talk talk = leadTo(p, deed);
        isTrue(deed + " can be asked", talk != null && talk.answers().get(at(talk, deed)).may());
        talk.answer(at(talk, deed));
    }

    /** The number of the first answer to what that one says first that goes on, or ends the talk. */
    private int number(Person p, boolean ends) {
        List<Talk.Answer> answers = mode.talkTo(p).answers();
        return IntStream.range(0, answers.size()).filter(i -> answers.get(i).line().next().isEmpty() == ends).findFirst().orElseThrow();
    }

    // ------------------------------------------------------------------ WHERE THEY ARE

    @Check("everyone and everything of the village stands on open ground beside the first camp hut, where no pack ever comes")
    void places() {
        same("people", Person.values().length, mode.village().people.size());
        same("buildings", Building.values().length, mode.village().places.size());
        double x = (mode.info().startCol + 0.5) * w.ts, y = (mode.info().startRow + 0.8) * w.ts;
        for (Village.Villager v : mode.village().people) {
            isTrue(v.who() + " on open ground", !w.isBlocked(v.x(), v.y(), w.player));
            isTrue(v.who() + " near", Math.hypot(v.x() - x, v.y() - y) < 11 * w.ts);
        }
        mode.village().places.forEach(p -> isTrue(p.what() + " near", Math.hypot(p.x() - x, p.y() - y) < 11 * w.ts));
        app.steps(1200);
        for (WildPack p : w.packs) {
            isTrue("no pack in the village", Math.hypot(p.homeX - x, p.homeY - y) > 11 * w.ts);
        }
    }

    // ------------------------------------------------------------------ TALKS

    @Check("T beside one of the village opens a talk, the numbers answer, the game waits; it ends with an answer that leads nowhere, with T, or with Esc")
    void talkKeys() {
        w.player.setPosition(w.player.x, w.player.y + 12 * w.ts);
        app.steps(1);
        app.press(Keys.VK_T);
        same("nobody near", "NONE", app.menu());
        standBy(Person.ELDER);
        app.press(Keys.VK_T);
        same("a talk", "PEOPLE", app.menu());
        isTrue("it says who", app.texts().contains(Person.ELDER.displayName()));
        double time = w.stats.time;
        app.steps(30);
        near("the game waits", time, w.stats.time, 1e-9);
        String first = app.texts();
        app.press(Keys.VK_1 + number(Person.ELDER, false));
        isTrue("something else is said", !first.equals(app.texts()));
        same("still talking", "PEOPLE", app.menu());
        app.press(Keys.VK_T);
        same("T leaves", "NONE", app.menu());
        app.press(Keys.VK_T);
        app.press(Keys.VK_1 + number(Person.ELDER, true));
        same("nothing more is said", "NONE", app.menu());
        app.press(Keys.VK_T);
        app.press(Keys.VK_ESCAPE);
        same("Esc leaves", "NONE", app.menu());
    }

    @Check("each line of the talks can be followed: what it leads to, asks and does is there, and everyone has a name, something to do and to say")
    void lines() {
        same("wrong lines", List.of(), mode.wrongLines());
        for (Person p : Person.values()) {
            isTrue(p + " named", Story.has("person." + p.id() + ".name") && Story.has("person." + p.id() + ".role"));
            Talk talk = mode.talkTo(p);
            isTrue(p + " speaks", Story.has("talk." + p.id() + ".start") && !talk.says().startsWith("talk.") && !talk.answers().isEmpty());
        }
    }

    @Check("the village remembers a shaman it met, also after the game is closed, after a death and in the next cycle")
    void remembers() {
        String first = mode.talkTo(Person.ELDER).says();
        same("nothing said yet", first, mode.talkTo(Person.ELDER).says());
        ask(Person.ELDER, "+met_elder");
        String then = mode.talkTo(Person.ELDER).says();
        isTrue("another welcome", !first.equals(then));
        save.save();
        isTrue("read again", SaveData.peek(3).remembered.contains("met_elder"));
        save.cycleWon = true;
        w.damage(w.player, 1e9, null);
        app.steps(400);
        same("the next cycle", 1, SaveData.peek(3).cycle);
        isTrue("after a death, and in the next cycle", SaveData.peek(3).remembered.contains("met_elder"));
    }

    @Check("what is said depends on the bosses beaten and on what is worn")
    void conditions() {
        ask(Person.ELDER, "+met_elder");
        String before = mode.talkTo(Person.ELDER).says();
        save.bossDefeated[0] = true;
        isTrue("the first boss counts", !before.equals(mode.talkTo(Person.ELDER).says()));
        isTrue("no staff to make stronger", leadTo(Person.SMITH, "raise:staff") == null);
    }

    // ------------------------------------------------------------------ THE SMITH

    @Check("the Smith makes a staff and an armor of the zones the shaman has seen, and a level more of each, at the merchants' and the camp hut's prices; without the gold nothing happens")
    void smith() {
        save.gold = 0;
        Talk talk = leadTo(Person.SMITH, "make:staff");
        isTrue("not enough gold", !talk.answers().get(at(talk, "make:staff")).may());
        isTrue("still talking", talk.answer(at(talk, "make:staff")));
        isTrue("nothing made", !save.equipment.has(Equipment.Kind.STAFF));

        int price = Equipment.buyPrice(0);
        save.gold = price;
        ask(Person.SMITH, "make:staff");
        isTrue("made", save.equipment.has(Equipment.Kind.STAFF) && save.equipment.zone(Equipment.Kind.STAFF) == 0);
        near("paid", 0, save.gold, 1e-9);

        int more = save.equipment.nextLevelPrice(Equipment.Kind.STAFF);
        save.gold = more - 1;
        talk = leadTo(Person.SMITH, "raise:staff");
        isTrue("a coin is missing", !talk.answers().get(at(talk, "raise:staff")).may());
        save.gold = more + 5;
        ask(Person.SMITH, "raise:staff");
        same("a level more", 1, save.equipment.level(Equipment.Kind.STAFF));
        near("at the camp hut's price", 5, save.gold, 1e-9);
        isTrue("worn at once", w.minionDmgMul() > 1);

        save.gold = 1e9;
        isTrue("not of a land it has not seen", leadTo(Person.SMITH, "make:staff") == null);
        save.zoneSeen[1] = true;
        ask(Person.SMITH, "make:armor");
        same("the best it can make", 1, save.equipment.zone(Equipment.Kind.ARMOR));
    }

    // ------------------------------------------------------------------ THE TRAINER'S FIGHTS

    /** The shaman's own army: three rats and the hero of the Rat King, one of them hurt. */
    private List<Unit> ownArmy() {
        w.heroes.kills[KING.ordinal()] = HeroRoster.killsForLevel(KING, 3);
        w.heroes.deploy(KING);
        for (int i = 0; i < 3; i++) {
            w.addStartingMinion(RAT);
        }
        app.steps(1);
        w.army.minions.getFirst().hp *= 0.5;
        List<Unit> own = new ArrayList<>(w.army.minions);
        own.addAll(w.army.heroes);
        same("a hero too", 1, w.army.heroes.size());
        return own;
    }

    private void begin(ShamanClass c) {
        standBy(Person.TRAINER);
        ask(Person.TRAINER, "try:" + c.name().toLowerCase(Locale.ROOT));
        app.steps(1);
        isTrue("it goes on", mode.trial() != null);
    }

    private List<Unit> foes() {
        return w.units.stream().filter(u -> u.team == Unit.TEAM_WILD && u.pack != null && u.pack.angryAtPlayer).toList();
    }

    @Check("a fight of the Trainer's lends an army of the class with its first power, and its foes come; the shaman's own creatures and heroes wait")
    void lent() {
        for (ShamanClass c : ShamanClass.values()) {
            List<Unit> own = c == ShamanClass.WARRIOR ? ownArmy() : new ArrayList<>(w.army.minions);
            begin(c);
            isTrue("none of its own fights", own.stream().noneMatch(w.units::contains));
            isTrue("all of the class's family", w.army.size() >= 4 && w.army.minions.stream().allMatch(u -> c.leads(u.type)));
            isTrue("that class fights", w.bonus.build().shamanClass() == c && w.bonus.build().power() != null);
            isTrue("its own class stays", save.build.shamanClass() == null);
            app.steps(200);
            isTrue("foes come", !foes().isEmpty());
            app.press(Keys.VK_X);
            isTrue("the power works", w.bonus.power.isOn(w.bonus.build().power()));
            w.player.setPosition(w.player.x, w.player.y + 16 * w.ts);
            app.steps(2);
            isTrue("over", mode.trial() == null);
        }
    }

    @Check("beaten foes of the Trainer's end the fight and are worth nothing: no level, gold, essence, kill or creature; the shaman has its own army again, as it was")
    void wins() {
        List<Unit> own = ownArmy();
        double[] health = own.stream().mapToDouble(u -> u.hp).toArray();
        double shaman = w.player.hp = 0.7 * w.player.maxHp;
        begin(ShamanClass.WARRIOR);
        double[] worth = {w.level, w.xp, save.gold, w.essenceEarned, w.stats.kills, w.stats.captures, w.heroes.kills[AnimalType.byId("mole").ordinal()]};
        app.steps(200);
        Unit passing = new Unit(RAT, Unit.TEAM_WILD, w.ts);
        passing.setPosition(w.player.x, w.player.y);
        w.addUnit(passing);
        w.damage(passing, 1e9, w.player);
        for (Unit u : foes()) {
            w.damage(u, 1e9, w.army.minions.getFirst());
        }
        app.steps(3);
        isTrue("over", mode.trial() == null && save.remembered.contains("won_warrior"));
        double[] now = {w.level, w.xp, save.gold, w.essenceEarned, w.stats.kills, w.stats.captures, w.heroes.kills[AnimalType.byId("mole").ordinal()]};
        isTrue("nothing earned: " + Arrays.toString(now), Arrays.equals(worth, now));
        List<Unit> back = new ArrayList<>(w.army.minions);
        back.addAll(w.army.heroes);
        same("its own army", own, back);
        isTrue("they walk again", own.stream().allMatch(u -> !u.dead && w.units.contains(u)));
        isTrue("nobody else", w.units.stream().filter(u -> u.team == Unit.TEAM_PLAYER).count() == own.size() + 1);
        for (int i = 0; i < health.length; i++) {
            near("as it was", health[i], own.get(i).hp, 0.05 * own.get(i).maxHp);
        }
        near("the shaman too", shaman, w.player.hp, 0.02 * w.player.maxHp);
        isTrue("its own gear and class", w.equipment == save.equipment && w.bonus.build() == save.build);
        isTrue("room for its army again", w.army.cap > 5 || w.army.cap == 3 + w.level);
    }

    @Check("a hero on its way back waits too: it does not come in the middle of a fight of the Trainer's")
    void heroWaits() {
        ownArmy();
        w.damage(w.army.heroes.getFirst(), 1e9, null);
        app.steps(1);
        double left = w.heroes.respawnLeft(KING);
        isTrue("it comes back in a while", left > 5);
        begin(ShamanClass.HUNTER);
        app.steps(100);
        near("it waits", left, w.heroes.respawnLeft(KING), 0.1);
    }

    @Check("nobody falls in a fight of the Trainer's: a blow that would bring the shaman down ends it, and so does walking away")
    void spared() {
        List<Unit> own = ownArmy();
        begin(ShamanClass.HUNTER);
        app.steps(200);
        w.damage(w.player, 1e9, foes().getFirst());
        app.steps(2);
        isTrue("alive, the fight over", !w.player.dead && mode.trial() == null);
        isTrue("tried, not won", save.remembered.contains("tried_hunter") && !save.remembered.contains("won_hunter"));
        isTrue("its army is back", w.units.containsAll(own) && foes().isEmpty());
        begin(ShamanClass.WARRIOR);
        w.player.setPosition(w.player.x, w.player.y + 16 * w.ts);
        app.steps(2);
        isTrue("left", mode.trial() == null && !save.remembered.contains("won_warrior"));
    }

    @Check("whoever else strikes during a fight of the Trainer's ends it: the shaman meets them with its own army, and may fall")
    void disturbed() {
        List<Unit> own = ownArmy();
        begin(ShamanClass.WARRIOR);
        Unit stranger = new Unit(RAT, Unit.TEAM_WILD, w.ts);
        stranger.setPosition(w.player.x, w.player.y);
        w.addUnit(stranger);
        w.damage(w.army.minions.getFirst(), 1, stranger);
        app.steps(2);
        isTrue("over", mode.trial() == null && w.units.containsAll(own));
        begin(ShamanClass.WARRIOR);
        w.damage(w.player, 1e9, stranger);
        app.steps(1);
        isTrue("no mercy from others", w.player.dead);
    }

    @Check("a save during a fight of the Trainer's keeps the shaman's own army and health, and nothing changes at the camp hut meanwhile")
    void saved() {
        ownArmy();
        w.player.hp = 0.6 * w.player.maxHp;
        begin(ShamanClass.HUNTER);
        mode.saveRun();
        SaveData read = SaveData.peek(3);
        same("three rats", List.of("rat", "rat", "rat"), read.run.minions.stream().map(m -> m.type().id).toList());
        near("its health", 0.6, read.run.hpRatio, 0.02);
        isTrue("the hero is kept", read.heroDeployed[KING.ordinal()]);
        isTrue("no class from it", read.build.shamanClass() == null);
        w.player.setPosition((mode.info().startCol + 0.5) * w.ts, (mode.info().startRow + 0.8) * w.ts);
        isTrue("not now", mode.nearestHutTiles() < 3 && !mode.atCampHut() && !mode.canChangeHeroes());
    }

}
