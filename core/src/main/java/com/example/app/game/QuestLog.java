package com.example.app.game;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/** What a save knows of its quests: those accepted, done and lost, since when, and the one that is followed. What they ask is in {@link Quests}. */
public final class QuestLog {

    /** Where an accepted quest stands. */
    public enum State {
        OPEN, DONE, LOST
    }

    private record Entry(State state, double since) {
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private String followed = "";

    /** Null: never accepted. */
    State state(String quest) {
        Entry e = entries.get(quest);
        return e == null ? null : e.state;
    }

    /** The save's clock (its calendar) when it came to where it stands. */
    double since(String quest) {
        return entries.containsKey(quest) ? entries.get(quest).since : 0;
    }

    /** Those accepted once, the oldest first. */
    List<String> accepted() {
        return List.copyOf(entries.keySet());
    }

    void set(String quest, State state, double now) {
        entries.put(quest, new Entry(state, now));
    }

    /** The one shown on the screen and on the maps; empty: none. */
    String followed() {
        return followed;
    }

    void follow(String quest) {
        followed = quest;
    }

    void load(Properties p) {
        followed = p.getProperty("quests.followed", "");
        for (String written : p.getProperty("quests", "").split(";")) {
            String[] part = written.split(" ");
            try {
                if (part.length == 3) {
                    entries.put(part[0], new Entry(State.valueOf(part[1].toUpperCase(Locale.ROOT)), Double.parseDouble(part[2])));
                }
            } catch (IllegalArgumentException e) {
                System.out.println("[QUEST] not read: " + written);
            }
        }
    }

    void save(Properties p) {
        StringBuilder all = new StringBuilder();
        entries.forEach((quest, e) -> all.append(all.length() == 0 ? "" : ";").append(quest).append(' ').append(e.state.name().toLowerCase(Locale.ROOT)).append(' ')
                .append(String.format(Locale.ROOT, "%.1f", e.since)));
        p.setProperty("quests", all.toString());
        p.setProperty("quests.followed", followed);
    }
}
