package com.example.app.music;

import com.example.app.utils.FileUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A piece of music written as text: its instruments, then its bars, one a line, a chord and the notes of the lead over it
 * ({@code Am | E4:4 A4:4 C5:2 B4:2 A4:4}, each note with its length in steps, R for a rest). README-LARGE.md, "Music", has the whole
 * format. A line that makes no sense stops the reading with its number: a score is never played wrong.
 */
public final class Score {

    /** A chord: the root of the bass and the notes of the arpeggio (MIDI numbers, the root first). */
    record Chord(int bass, int[] tones) {
    }

    /** A note of the lead: its MIDI number (REST: none) and its length in steps. */
    record Note(int midi, int steps) {
    }

    record Bar(Chord chord, List<Note> lead) {
    }

    /** An instrument: the share of its pulse wave that is up (0: a triangle wave), its loudness, what it plays in a bar. */
    record Part(double duty, double volume, String pattern) {
    }

    static final int REST = -1;
    private static final String NAMES = "C D EF G A B";
    /** The lowest bass note, a D: every chord's root is in the octave above it. */
    private static final int LOWEST_BASS = 38;

    /** Beats a minute (a beat is 4 steps), and steps in a bar. */
    int tempo = 120, steps = 16;
    /** The echo of the lead: steps behind it (0: none) and how loud. */
    int echoSteps;
    double echo;
    final Map<String, Part> parts = new HashMap<>();
    /** The bars in the order they are played, before the piece starts again. */
    final List<Bar> bars = new ArrayList<>();

    private final Map<String, List<Bar>> sections = new HashMap<>();
    private List<Bar> section;

    private Score() {
    }

    public static Score load(Track track) throws IOException {
        try (InputStream in = FileUtils.loadFile("music", track.name() + ".txt")) {
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    public static Score parse(String text) throws IOException {
        Score s = new Score();
        int n = 0;
        for (String raw : text.split("\n")) {
            n++;
            String line = (raw.contains("//") ? raw.substring(0, raw.indexOf("//")) : raw).trim();
            try {
                if (!line.isEmpty()) {
                    s.read(line);
                }
            } catch (RuntimeException e) {
                throw new IOException("line " + n + ", \"" + line + "\": " + e.getMessage(), e);
            }
        }
        if (s.bars.isEmpty()) {
            throw new IOException("no \"play\" line: nothing to play");
        }
        return s;
    }

    private void read(String line) {
        String[] word = line.split("\\s+");
        if (line.contains("|")) {
            section.add(bar(line));
            return;
        }
        switch (word[0]) {
            case "tempo" -> tempo = Integer.parseInt(word[1]);
            case "steps" -> steps = Integer.parseInt(word[1]);
            case "echo" -> {
                echoSteps = Integer.parseInt(word[1]);
                echo = Double.parseDouble(word[2]);
            }
            case "lead", "pad" -> parts.put(word[0], new Part(wave(word[1]), Double.parseDouble(word[2]), ""));
            case "arp", "bass" -> parts.put(word[0], new Part(wave(word[1]), Double.parseDouble(word[2]), pattern(word[3])));
            case "kick", "snare", "hat" -> parts.put(word[0], new Part(0, Double.parseDouble(word[1]), pattern(word[2])));
            case "section" -> sections.put(word[1], section = new ArrayList<>());
            case "play" -> {
                for (int i = 1; i < word.length; i++) {
                    bars.addAll(sections.get(word[i]));
                }
            }
            default -> throw new IllegalArgumentException("unknown word " + word[0]);
        }
    }

    /** triangle, or pulse and the percent of the wave that is up: pulse12, pulse25, pulse50. */
    private static double wave(String name) {
        return name.equals("triangle") ? 0 : Integer.parseInt(name.replace("pulse", "")) / 100.0;
    }

    private String pattern(String p) {
        if (p.length() != steps) {
            throw new IllegalArgumentException(p.length() + " steps, a bar has " + steps);
        }
        return p;
    }

    private Bar bar(String line) {
        String[] half = line.split("\\|");
        List<Note> lead = new ArrayList<>();
        int sum = 0;
        for (String token : half[1].trim().split("\\s+")) {
            String[] t = token.split(":");
            Note note = new Note(t[0].equals("R") ? REST : midi(t[0]), Integer.parseInt(t[1]));
            lead.add(note);
            sum += note.steps();
        }
        if (sum != steps) {
            throw new IllegalArgumentException("its notes last " + sum + " steps, a bar has " + steps);
        }
        return new Bar(chord(half[0].trim()), lead);
    }

    /** The key of a note name in its octave, 0 (C) to 11 (B): C, F#, Bb. */
    private static int key(String name) {
        int k = NAMES.indexOf(name.charAt(0));
        if (k < 0) {
            throw new IllegalArgumentException("unknown note " + name);
        }
        return (k + (name.contains("#") ? 1 : name.indexOf('b') > 0 ? 11 : 0)) % 12;
    }

    private static int midi(String note) {
        int octave = note.charAt(note.length() - 1) - '0';
        return key(note.substring(0, note.length() - 1)) + 12 * (octave + 1);
    }

    /** A major chord (C), minor (Cm), or with a seventh (C7, Cm7). */
    private static Chord chord(String name) {
        int letters = name.length() > 1 && (name.charAt(1) == '#' || name.charAt(1) == 'b') ? 2 : 1;
        String kind = name.substring(letters);
        int bass = LOWEST_BASS + (key(name.substring(0, letters)) + 12 - LOWEST_BASS % 12) % 12, root = bass + 12;
        int third = root + (kind.startsWith("m") ? 3 : 4), fifth = root + 7;
        return switch (kind) {
            case "", "m" -> new Chord(bass, new int[]{root, third, fifth, root + 12, third + 12, fifth + 12});
            case "7", "m7" -> new Chord(bass, new int[]{root, third, fifth, root + 10, root + 12, third + 12});
            default -> throw new IllegalArgumentException("unknown chord " + name);
        };
    }
}
