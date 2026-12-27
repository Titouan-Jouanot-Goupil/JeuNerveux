package com.example.app.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The game's texts in another language, from two files: whole texts with holes ({@code English => French}) and names with their article
 * ({@code Mole = une Taupe}). Most texts are put together while one plays ("Kills 12/50"): one that is not in the files is matched with
 * those that have holes, what is in a hole is told in its turn, and what is left is cut into sentences.
 */
public final class Phrases {

    /** So many texts are kept once told: every one on the screen is asked for at each picture. */
    private static final int KEPT = 6000;
    private static final Pattern HOLE = Pattern.compile("\\{(#?)\\}"), PLACE = Pattern.compile("\\{(?:(\\p{L}+) )?(\\d)\\}");
    private static final String NUMBER = "([-+x]?\\d(?:[\\d.,:/%-]*[\\d%])?(?:[A-Z][a-z]{0,2})?)";
    /** Where a text of several is cut: columns kept apart by spaces, sentences. */
    private static final Pattern CUT = Pattern.compile(" {2,}|(?<=[.!?]) (?=\\S)");
    /** A piece worth telling has two letters in a row: "E" and "12.3K" are the same everywhere. */
    private static final Pattern WORD = Pattern.compile("^(?!" + NUMBER + "$).*\\p{L}{2}");

    /** start: what stands before its first hole; weight: the letters it is known by, one with more is tried first. */
    private record Template(String start, Pattern english, String told, int weight) {
    }

    /** A name and its article: "un", "une" or "des". */
    private record Name(String article, String word) {

        private boolean isElided() {
            // An h is mute before o and y in the names there are (Homme, Hydre), and not before the others (Hibou, Harpie)
            return word.matches("(?i)([aeiouàâéèêëîïôöùûü]|h[oy]).*");
        }

        String with(String article) {
            boolean many = this.article.equals("des"), she = this.article.equals("une");
            return switch (article) {
                case "un" -> this.article + " " + word;
                case "le" -> (many ? "les " : isElided() ? "l'" : she ? "la " : "le ") + word;
                case "du" -> many ? "des " + word : isElided() || she ? "de " + with("le") : "du " + word;
                case "au" -> many ? "aux " + word : isElided() || she ? "à " + with("le") : "au " + word;
                default -> word;
            };
        }
    }

    private final Map<String, String> whole = new HashMap<>(), kept = new HashMap<>();
    /** Whatever its capitals: "The mole" is the Mole. */
    private final Map<String, Name> names = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final List<Template> templates = new ArrayList<>();
    /** What the files do not have, each said once on the console, whatever its numbers: for whoever mends them. */
    private final Set<String> missing = new TreeSet<>();

    public Phrases(String texts, String names) {
        lines(names, " = ").forEach((english, told) -> {
            int space = told.indexOf(' ');
            this.names.put(english, new Name(told.substring(0, space), told.substring(space + 1)));
        });
        lines(texts, " => ").forEach((english, told) -> {
            if (HOLE.matcher(english).find()) {
                templates.add(template(english, typeset(told)));
            } else {
                whole.put(english, typeset(told));
            }
        });
        templates.sort(Comparator.comparingInt(Template::weight).reversed());
    }

    private static Map<String, String> lines(String file, String between) {
        Map<String, String> lines = new LinkedHashMap<>();       // of two as well known, the first of the file is tried first
        for (String line : file.split("\\R")) {
            int at = line.startsWith("#") ? -1 : line.indexOf(between);
            if (at > 0) {
                lines.put(line.substring(0, at).trim(), line.substring(at + between.length()).trim());
            }
        }
        return lines;
    }

    private static Template template(String english, String told) {
        StringBuilder pattern = new StringBuilder();
        Matcher hole = HOLE.matcher(english);
        String start = english.substring(0, english.indexOf('{'));
        int from = 0;
        while (hole.find()) {
            pattern.append(Pattern.quote(english.substring(from, hole.start()))).append(hole.group(1).isEmpty() ? "(.+?)" : NUMBER);
            from = hole.end();
        }
        pattern.append(Pattern.quote(english.substring(from)));
        return new Template(start, Pattern.compile(pattern.toString()), told, (int) english.chars().filter(Character::isLetter).count());
    }

    /** French keeps the marks ! ? : ; with the word before them: no line is cut there. */
    public static String typeset(String told) {
        return told.replaceAll(" (?=[!?:;])", "\u00A0");
    }

    /** That text in the language of the files; itself when it is not known, or already told. */
    public String tell(String english) {
        String known = kept.get(english);
        if (known != null) {
            return known;
        }
        if (!WORD.matcher(english).find()) {
            return english;
        }
        String told = find(english);
        asIs(told);
        kept.put(english, told);
        return told;
    }

    /** A text of the language's own files. */
    public void own(String told) {
        whole.putIfAbsent(told, told);
    }

    /** That text, or that piece of one, is told already: it is not looked for while it is on the screen. */
    public void asIs(String told) {
        if (kept.size() > KEPT) {
            kept.clear();
        }
        kept.putIfAbsent(told, told);
    }

    private String find(String english) {
        String text = english.strip();
        if (!text.equals(english)) {
            return english.replace(text, tell(text));
        }
        String told = whole.get(text);
        if (told == null) {
            told = named(text);
        }
        if (told == null) {
            told = filled(text, 3, Integer.MAX_VALUE);
        }
        if (told == null) {
            told = cut(text);
        }
        if (told == null) {
            told = filled(text, 0, 2);
        }
        if (told == null) {
            if (missing.add(text.replaceAll("\\d+", "#"))) {
                System.out.println("[LANG] not told in the player's language: " + text);
            }
            return text;
        }
        return told;
    }

    /** "Mole" is "Taupe", "the Mole" is "la Taupe"; null when it is no name. */
    private String named(String text) {
        Name name = name(text);
        String first = text.contains(" ") ? text.substring(0, text.indexOf(' ')) : "";
        return name == null ? null : names.containsKey(text) ? name.word : switch (first) {
            case "the" -> name.with("le");
            case "The" -> capital(name.with("le"));
            default -> name.with("un");
        };
    }

    private Name name(String text) {
        Name name = names.get(text);
        return name != null ? name : names.get(text.replaceFirst("^([Tt]he|[Aa]n?) ", ""));
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** With the first text with holes that it is, among those known by so many letters; null when it is none. */
    private String filled(String text, int fewest, int most) {
        for (Template t : templates) {
            if (t.weight < fewest || t.weight > most || !text.startsWith(t.start)) {
                continue;
            }
            Matcher m = t.english.matcher(text);
            if (m.matches()) {
                Matcher place = PLACE.matcher(t.told);
                StringBuffer told = new StringBuffer();       // the only way Android before 14 has
                while (place.find()) {
                    place.appendReplacement(told, Matcher.quoteReplacement(put(m.group(Integer.parseInt(place.group(2)) + 1), place.group(1))));
                }
                return place.appendTail(told).toString();
            }
        }
        return null;
    }

    /** What was in a hole, told, with that article ("le", "Le", "du"...; null: none). */
    private String put(String english, String article) {
        if (article == null) {
            return tell(english);
        }
        Name name = name(english);
        if (name == null) {        // someone, by their own name
            Name own = new Name("", tell(english));
            return article.equals("du") ? own.isElided() ? "d'" + own.word : "de " + own.word : article.equals("au") ? "à " + own.word : own.word;
        }
        boolean first = Character.isUpperCase(article.charAt(0));
        String with = name.with(first ? Character.toLowerCase(article.charAt(0)) + article.substring(1) : article);
        return first ? capital(with) : with;
    }

    private String cut(String text) {
        Matcher m = CUT.matcher(text);
        StringBuilder told = new StringBuilder();
        int from = 0;
        while (m.find()) {
            told.append(tell(text.substring(from, m.start()))).append(m.group());
            from = m.end();
        }
        return from == 0 ? null : told.append(tell(text.substring(from))).toString();
    }
}
