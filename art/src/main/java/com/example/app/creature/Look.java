package com.example.app.creature;

import java.util.Set;

/**
 * What a creature's picture is made from: its body plan, its four colours, its look words (a species' features) and which of its
 * two pictures (0 at rest, 1 in mid-step). Two species of the same words still differ a little by their seed.
 */
public record Look(String body, int main, int light, int dark, int accent, Set<String> words, int frame, int seed) {

    /** The same creature, its four colours drawn towards another one. */
    public Look tinted(int rgb, double part) {
        return new Look(body, Tones.mix(main, rgb, part), Tones.mix(light, rgb, part), Tones.mix(dark, rgb, part), Tones.mix(accent, rgb, part), words, frame, seed);
    }

    boolean has(String word) {
        return words.contains(word);
    }

    /** One of these words at least. */
    boolean any(String... some) {
        for (String w : some) {
            if (words.contains(w)) {
                return true;
            }
        }
        return false;
    }

    /** Mid-step. */
    boolean step() {
        return frame == 1;
    }

    /** A value at rest, another in mid-step. */
    double pose(double rest, double step) {
        return frame == 1 ? step : rest;
    }
}
