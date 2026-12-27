package com.example.app.game;

import com.example.app.core.Marked;
import com.example.app.core.Palette;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * The quests of the village (Adventure), as {@link Story}'s file tells them: who gives one, what it asks, where it leads. What this save did
 * of them is in its {@link QuestLog}. Accepted and handed in by talking ({@link Deeds}).
 */
public final class Quests {

    /** Where a quest stands for the player: not to be had yet, to be had, accepted, done but for telling so, over. */
    public enum Stage {
        HIDDEN, NEW, OPEN, READY, DONE, LOST
    }

    /** How far one is: that many out of so many. */
    record Count(int done, int wanted) {
    }

    private final AdventureMode mode;
    private final World w;
    private final SaveData save = SaveData.get();
    private final QuestLog log = save.quests;
    public final Riddle riddle;
    public final LostPet pet;
    public final Stranger stranger;
    private final Teller teller;
    private final List<String> toldReady = new ArrayList<>();

    Quests(AdventureMode mode) {
        this.mode = mode;
        w = mode.w;
        riddle = new Riddle(mode, this);
        pet = new LostPet(mode);
        stranger = new Stranger(mode, this);
        teller = new Teller(mode);
        toldReady.addAll(log.accepted().stream().filter(q -> stage(q) == Stage.READY).toList());
    }

    /** Every quest of the file, in its order. */
    static List<String> all() {
        return List.of(Story.text("quests").split(" "));
    }

    private static String text(String quest, String what) {
        String key = "quest." + quest + "." + what;
        return Story.has(key) ? Story.text(key) : "";
    }

    public static String name(String quest) {
        return text(quest, "name");
    }

    /** Who gives it, and hears that it is done; null: nobody, the shaman comes upon it, and it is over once its goal is reached. */
    public static Person from(String quest) {
        return Person.of(text(quest, "from"));
    }

    /** What the file says of them that cannot be followed, in words. */
    List<String> wrong() {
        List<String> wrong = new ArrayList<>();
        for (String q : all()) {
            for (String what : List.of("name", "why", "now", "ready", "done")) {
                if (text(q, what).isEmpty()) {
                    wrong.add("quest." + q + ": no ." + what);
                }
            }
            String goal = text(q, "goal"), where = text(q, "where"), after = text(q, "after");
            check(wrong, q + ".from", from(q) != null || text(q, "from").equals("found"));
            check(wrong, q + ".goal", goal.matches("army:\\d+|words:[a-z_0-9,]+|answer:") || goal.startsWith("with:") && AnimalType.byId(goal.substring(5)) != null);
            check(wrong, q + ".where", where.isEmpty() || where.matches("enclosures|pet|tracks|camp") || Person.of(where) != null
                    || where.startsWith("guard:") && AnimalType.byId(where.substring(6)) != null);
            check(wrong, q + ".after", conditions(after).stream().allMatch(teller::knowsCondition));
        }
        return wrong;
    }

    private static void check(List<String> wrong, String line, boolean right) {
        if (!right) {
            wrong.add("quest." + line + ": not known");
        }
    }

    // ------------------------------------------------------------------ WHERE IT STANDS

    public Stage stage(String quest) {
        QuestLog.State s = log.state(quest);
        if (s == null) {
            boolean toBeHad = from(quest) == null ? isTime(quest) : quest.equals(nextOf(from(quest)));
            return toBeHad ? Stage.NEW : Stage.HIDDEN;
        }
        if (s != QuestLog.State.OPEN) {
            return s == QuestLog.State.DONE ? Stage.DONE : Stage.LOST;
        }
        Count c = count(quest);
        return c.done >= c.wanted ? Stage.READY : Stage.OPEN;
    }

    /** One quest at a time from each: the first of theirs that can be had, none while another one goes on (null). */
    private String nextOf(Person giver) {
        List<String> theirs = all().stream().filter(q -> from(q) == giver && log.state(q) != QuestLog.State.DONE && log.state(q) != QuestLog.State.LOST).toList();
        boolean busy = theirs.stream().anyMatch(q -> log.state(q) == QuestLog.State.OPEN);
        return busy ? null : theirs.stream().filter(this::isTime).findFirst().orElse(null);
    }

    /** What must come before it is there. */
    private boolean isTime(String quest) {
        return teller.hold(conditions(text(quest, "after")));
    }

    private static List<String> conditions(String after) {
        return after.isEmpty() ? List.of() : List.of(after.split(" "));
    }

    /** What its goal counts: creatures that follow, one of a species that does, words the village knows, or an answer, given while one talks. */
    Count count(String quest) {
        String goal = text(quest, "goal"), what = goal.substring(0, goal.indexOf(':')), which = goal.substring(goal.indexOf(':') + 1);
        List<Unit> own = mode.village().ownCreatures();
        ToIntFunction<AnimalType> of = t -> (int) own.stream().filter(u -> t == null || u.type == t).count();
        return switch (what) {
            case "army" -> new Count(of.applyAsInt(null), Integer.parseInt(which));
            case "with" -> new Count(of.applyAsInt(AnimalType.byId(which)), 1);
            case "answer" -> new Count(0, 1);
            default -> {
                List<String> words = List.of(which.split(","));
                yield new Count((int) words.stream().filter(save.remembered::contains).count(), words.size());
            }
        };
    }

    /** The accepted ones: those that go on first, then those that are over. */
    public List<String> known() {
        List<String> known = new ArrayList<>(open());
        log.accepted().stream().filter(q -> log.state(q) != QuestLog.State.OPEN).forEach(known::add);
        return known;
    }

    public String why(String quest) {
        return teller.fill(text(quest, "why"));
    }

    /** What to do now, or how it ended. */
    public String now(String quest) {
        Stage s = stage(quest);
        return filled(quest, s == Stage.OPEN ? "now" : s == Stage.READY ? "ready" : s == Stage.LOST ? "lost" : "done");
    }

    private String filled(String quest, String what) {
        return teller.fill(filled(text(quest, what), count(quest)));
    }

    private static String filled(String text, Count c) {
        return text.replace("{done}", String.valueOf(Math.min(c.done, c.wanted))).replace("{wanted}", String.valueOf(c.wanted));
    }

    /** For one that goes on and can be had only once: that it is so, and how it is missed. Empty: it waits as long as one likes. */
    public String once(String quest) {
        String told = quest.equals(Riddle.QUEST) ? riddle.once() : text(quest, "once");
        return stage(quest) == Stage.OPEN ? teller.fill(told) : "";
    }

    /** How far it is: "2 of 3". */
    String counted(String quest) {
        return filled("{done} of {wanted}", count(quest));
    }

    /** What was found out on the way. */
    public List<String> notes(String quest) {
        return quest.equals(Riddle.QUEST) ? riddle.notes() : List.of();
    }

    // ------------------------------------------------------------------ WHAT HAPPENS TO IT

    void accept(String quest) {
        log.set(quest, QuestLog.State.OPEN, save.calendar);
        follow(quest);
        if (quest.equals(LostPet.QUEST)) {
            pet.runAway();
        }
        System.out.println("[QUEST] accepted: " + quest);
        save.saveSoon();
    }

    /** Once, and only one that goes on. */
    void finish(String quest) {
        if (log.state(quest) != QuestLog.State.OPEN) {
            return;
        }
        log.set(quest, QuestLog.State.DONE, save.calendar);
        next(quest);
        mode.banner(name(quest), "Quest done", 3);
        System.out.println("[QUEST] done: " + quest);
        save.saveSoon();
    }

    void lose(String quest, String why) {
        log.set(quest, QuestLog.State.LOST, save.calendar);
        next(quest);
        mode.bannerAfter(name(quest) + ": lost", why, 5);
        System.out.println("[QUEST] lost: " + quest);
        save.saveSoon();
    }

    /** The one followed is over: another that goes on is followed, if there is one. */
    private void next(String over) {
        if (log.followed().equals(over)) {
            log.follow(open().stream().findFirst().orElse(""));
        }
    }

    /** The one shown on the screen and on the maps, or null. */
    public String followed() {
        return log.state(log.followed()) == QuestLog.State.OPEN ? log.followed() : null;
    }

    /** Follows that one, or none when it was followed already. */
    public void follow(String quest) {
        log.follow(quest.equals(log.followed()) ? "" : quest);
        save.saveSoon();
    }

    /** Those that go on, in the order they were accepted. */
    public List<String> open() {
        return log.accepted().stream().filter(q -> log.state(q) == QuestLog.State.OPEN).toList();
    }

    /** Follows the next one that goes on, the first again after the last. */
    public void followNext() {
        List<String> open = open();
        if (!open.isEmpty()) {
            log.follow(open.get((open.indexOf(log.followed()) + 1) % open.size()));
            save.saveSoon();
        }
    }

    /** That one is remembered from now on; true the first time. */
    boolean remember(String word) {
        if (!save.remembered.add(word)) {
            return false;
        }
        save.saveSoon();
        return true;
    }

    void update(double dt) {
        riddle.update();
        pet.update(dt);
        stranger.update();
        for (String q : log.accepted()) {
            boolean ready = stage(q) == Stage.READY;
            if (ready && from(q) == null) {
                finish(q);
            } else if (ready && !toldReady.contains(q)) {
                toldReady.add(q);
                mode.bannerAfter(name(q), Marked.plain(now(q)), 4);
                w.effects.ring(w.player.x, w.player.y, 6, w.ts * 2, Palette.GOLD, 0.6);
            } else if (!ready) {
                toldReady.remove(q);
            }
        }
    }

    // ------------------------------------------------------------------ WHERE IT LEADS

    /** The places the one followed leads to (pixels), none when it has no place of its own. */
    public List<double[]> places() {
        String quest = followed();
        if (quest == null) {
            return List.of();
        }
        return stage(quest) == Stage.READY ? person(from(quest)) : placesOf(text(quest, "where"));
    }

    private List<double[]> person(Person p) {
        Village.Villager v = mode.village().of(p);
        return v == null ? List.of() : List.of(new double[]{v.x(), v.y()});
    }

    private List<double[]> placesOf(String where) {
        if (where.equals("enclosures")) {
            return riddle.enclosuresLeft();
        }
        if (where.equals("pet")) {
            return pet.isLost() ? List.of(new double[]{pet.x(), pet.y()}) : person(Person.KEEPER);
        }
        if (where.equals("tracks") || where.equals("camp")) {
            Trail trail = stranger.trail();
            Trail.Print to = trail == null ? null : where.equals("camp") ? trail.end() : trail.last();
            return to == null ? List.of() : List.of(new double[]{to.x(), to.y()});
        }
        if (where.startsWith("guard:")) {
            AnimalType t = AnimalType.byId(where.substring(6));
            int[] at = mode.guardSpot(t.zone, t);
            return at == null ? List.of() : List.of(new double[]{(at[1] + 0.5) * w.ts, (at[2] + 0.5) * w.ts});
        }
        return Person.of(where) != null ? person(Person.of(where)) : List.of();
    }

    // ------------------------------------------------------------------ WHO HAS SOMETHING TO SAY

    /** That one waits for the shaman: with a quest that is done, or a new one. */
    boolean calls(Person p, Stage stage) {
        return all().stream().anyMatch(q -> from(q) == p && stage(q) == stage);
    }
}
