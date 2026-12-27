package com.example.app.core;

/**
 * The language of the screens. The rules write their texts in English; they are told in the player's language where they are drawn or
 * measured, so that no rule has to know of it. Whoever cuts a text (in lines, or to fit) tells it first: a piece alone is not known.
 */
public final class Lang {
    private static Phrases phrases;

    private Lang() {
    }

    /** From now on in that language; null: in English. */
    public static void speak(Phrases language) {
        phrases = language;
    }

    /** That text as the player reads it. */
    public static String tell(String english) {
        return phrases == null ? english : phrases.tell(english);
    }

    /** That text comes from a file in the player's language: it is never looked for. */
    public static String own(String told) {
        if (phrases != null) {
            phrases.own(told);
        }
        return told;
    }

    /** That text, just put together or cut, is in the player's language already. */
    public static String asIs(String told) {
        if (phrases != null) {
            phrases.asIs(told);
        }
        return told;
    }
}
