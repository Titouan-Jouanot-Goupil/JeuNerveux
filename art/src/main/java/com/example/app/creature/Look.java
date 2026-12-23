package com.example.app.creature;

import com.example.app.paint.Tones;

import java.util.Set;

/**
 * What a creature's picture is made from: its body plan, its four colours, its look words (a species' features) and the moment it
 * is drawn at. Two species of the same words still differ a little by their seed.
 */
public record Look(String body, int main, int light, int dark, int accent, Set<String> words, Moment at, int seed) {

    /** The same creature, its four colours drawn towards another one. */
    public Look tinted(int rgb, double part) {
        return new Look(body, Tones.mix(main, rgb, part), Tones.mix(light, rgb, part), Tones.mix(dark, rgb, part), Tones.mix(accent, rgb, part), words, at, seed);
    }

    /** The same creature at another moment. */
    public Look at(Moment moment) {
        return new Look(body, main, light, dark, accent, words, moment, seed);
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

    /** A value at rest, that goes to another one and back as the creature breathes, steps or strikes. */
    double pose(double rest, double far) {
        return rest + (far - rest) * at.part();
    }

    /** One of two values in turn, from a picture to the next: wings too quick to follow. */
    double flutter(double one, double other) {
        return at.flicker() % 2 == 0 ? one : other;
    }

    /** Where a foot is from its place at rest: one of Gait's legs. */
    Moment.Step foot(int leg) {
        return at.foot(leg);
    }

    /** How far the mouth, the claws or the weapon go in a blow: 0 when there is none, 1 when it hits. */
    double bite() {
        return at.bite();
    }

    /** The wings, for this moment. */
    Beat beat() {
        return Beat.of(at);
    }
}
