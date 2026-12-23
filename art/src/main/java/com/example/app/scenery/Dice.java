package com.example.app.scenery;

import com.example.app.utils.Scatter;

/** The chance in one picture: always the same throws for the same kind and look. */
final class Dice {

    private final int kind, look;
    private int thrown;

    Dice(int kind, int look) {
        this.kind = kind;
        this.look = look;
    }

    double next() {
        return Scatter.at(kind, look, ++thrown);
    }

    /** Around a middle, at most this far from it. */
    double near(double middle, double far) {
        return middle + (next() * 2 - 1) * far;
    }

    /** The colour of this look. */
    int of(int[] colours) {
        return colours[look % colours.length];
    }

    int any(int[] colours) {
        return colours[(int) (next() * colours.length)];
    }
}
