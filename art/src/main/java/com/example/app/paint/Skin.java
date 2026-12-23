package com.example.app.paint;

/**
 * What a part is made of: its colour in six tones (deep shadow, shadow, half shadow, the colour itself, lit, brightest), its grain,
 * and how it meets the parts already there.
 *
 * @param shift  tones added everywhere (-1: the far side of the body)
 * @param round  how far from its edge the part curves, as a share of the picture
 * @param seam   a dark line where it covers another part; without it the two melt together
 * @param fringe how many squares its lower edge hangs in locks
 */
public record Skin(int[] tones, Grain grain, int shift, double round, boolean seam, int fringe) {

    public static final int BASE = 3, LAST = 5;

    public static Skin of(int rgb) {
        return new Skin(Tones.of(rgb), Grain.NONE, 0, 0.10, true, 0);
    }

    public Skin grain(Grain g) {
        return new Skin(tones, g, shift, round, seam, fringe);
    }

    public Skin far() {
        return new Skin(tones, grain, shift - 1, round, seam, fringe);
    }

    public Skin lift(int by) {
        return new Skin(tones, grain, shift + by, round, seam, fringe);
    }

    public Skin round(double r) {
        return new Skin(tones, grain, shift, r, seam, fringe);
    }

    public Skin soft() {
        return new Skin(tones, grain, shift, round, false, fringe);
    }

    public Skin fringe(int squares) {
        return new Skin(tones, grain, shift, round, seam, squares);
    }

    public Skin colour(int rgb) {
        return new Skin(Tones.of(rgb), grain, shift, round, seam, fringe);
    }
}
