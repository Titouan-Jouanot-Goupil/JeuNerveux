package com.example.app.game;

import com.example.app.core.Marked;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A talk with one of the village: what they say now, and the answers there are. Written in {@link Story}'s file, which says how; what a
 * condition holds to and what an answer does is the {@link Teller}'s.
 */
public final class Talk {

    /** No more answers than that to one thing said: one story at a time, few choices. */
    public static final int ANSWERS = 3;
    /** [conditions] the answer > what is said next {what it does}: only the answer and the > are needed. */
    private static final Pattern LINE = Pattern.compile("(?:\\[([^\\]]*)\\]\\s*)?([^>]*?)\\s*>\\s*(\\w*)\\s*(?:\\{([^}]*)\\})?");

    /** An answer as the file writes it. */
    public record Line(List<String> conditions, String text, String next, List<String> does) {

        /** Null when it is not written as it should. */
        static Line read(String written) {
            Matcher m = LINE.matcher(written);
            return m.matches() ? new Line(words(m.group(1)), m.group(2), m.group(3), words(m.group(4))) : null;
        }

        private static List<String> words(String s) {
            return s == null || s.isBlank() ? List.of() : List.of(s.trim().split("\\s+"));
        }
    }

    /**
     * An answer the shaman can give; one it cannot now (not enough gold) shows, but does nothing. worth: what the first thing it brings is, or
     * null.
     */
    public record Answer(String text, boolean may, Line line, Rank worth) {

        /** Between stars in the file: the one that brings more than the others, to be seen at once. */
        public boolean best() {
            return line.text.startsWith("*");
        }
    }

    public final Person who;
    private final Teller teller;
    private String at;
    private String says;
    /** Which page of it is read, from 0. */
    private int page;
    private List<Answer> answers;

    Talk(Person who, Teller teller) {
        this.who = who;
        this.teller = teller;
        say(first());
    }

    /** What they say first: the first of the list whose conditions hold. */
    private String first() {
        for (String way : Story.text(key("start")).split("\\|")) {
            Line line = Line.read(way.trim() + " >");
            if (line != null && teller.hold(line.conditions)) {
                return line.text;
            }
        }
        return "start";
    }

    private String key(String said) {
        return "talk." + who.id() + "." + said;
    }

    private void say(String said) {
        at = said;
        page = 0;
        says = teller.fill(Story.text(key(at)));
        answers = new ArrayList<>();
        for (int i = 1; i <= 9; i++) {
            Line line = Story.has(key(at + "." + i)) ? Line.read(Story.text(key(at + "." + i))) : null;
            if (line != null && teller.hold(line.conditions)) {
                answers.add(new Answer(Marked.plain(teller.fill(line.text)), line.does.stream().allMatch(teller.deeds::may), line, worth(line)));
            }
        }
    }

    private Rank worth(Line line) {
        return line.does.stream().map(teller.deeds::rank).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** What is said, its important words between stars ({@link Marked}). */
    public String says() {
        return says;
    }

    public int page() {
        return page;
    }

    public void turnPage() {
        page++;
    }

    public List<Answer> answers() {
        return answers;
    }

    /** Gives that answer (from 0); false when the talk is over. One that cannot be given changes nothing. */
    public boolean answer(int i) {
        if (i < 0 || i >= answers.size() || !answers.get(i).may) {
            return true;
        }
        Line line = answers.get(i).line;
        System.out.printf("[TALK] %s, %s: %s%n", who.id(), at, answers.get(i).text);
        line.does.forEach(teller.deeds::does);
        teller.deeds.showReceived();
        if (line.next.isEmpty()) {
            return false;
        }
        say(line.next);
        return true;
    }

    /** Every line of the file that is not written as it should, in words: a thing said that is not there, a condition or a deed unknown. */
    static List<String> wrong(Teller teller) {
        List<String> wrong = new ArrayList<>();
        for (Person p : Person.values()) {
            String of = "talk." + p.id() + ".";
            Story.keys(of).forEach(key -> {
                boolean start = key.equals(of + "start");
                if (start || key.matches(".*\\.\\d")) {
                    for (String way : start ? Story.text(key).split("\\|") : new String[]{Story.text(key)}) {
                        wrong.addAll(wrongLine(key, Line.read(start ? way.trim() + " >" : way), start, of, teller));
                    }
                }
            });
        }
        return wrong;
    }

    private static List<String> wrongLine(String key, Line line, boolean start, String of, Teller teller) {
        if (line == null) {
            return List.of(key + ": not written as an answer");
        }
        List<String> wrong = new ArrayList<>();
        String next = start ? line.text : line.next;
        if (!next.isEmpty() && !Story.has(of + next)) {
            wrong.add(key + ": nothing is said under " + next);
        }
        line.conditions.stream().filter(c -> !teller.knowsCondition(c)).forEach(c -> wrong.add(key + ": unknown condition " + c));
        line.does.stream().filter(d -> !teller.deeds.knows(d)).forEach(d -> wrong.add(key + ": unknown deed " + d));
        return wrong;
    }

    @Override
    public String toString() {
        return who.id() + " " + at + " " + Arrays.toString(answers.toArray());
    }
}
