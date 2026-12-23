package com.example.app.paint;

/** Colours: the six tones of one, and mixes. Shadows turn a little blue and highlights a little warm, as in daylight. */
public final class Tones {

    public static final int BLACK = 0x14101A, WHITE = 0xFFFFFF, BONE = 0xEFE4C8, WOOD = 0x7A5230, GOLD = 0xF2C230, STEEL = 0xB8C0CC, FLAME = 0xF06A1E, SPARK = 0xFFD860;
    private static final int NIGHT = 0x1C1430, SUN = 0xFFFAEC;

    private Tones() {
    }

    public static int[] of(int rgb) {
        // A colour near white has no room above it: it is its own lit tone
        int base = light(rgb) > 0.86 ? mix(rgb, 0x8C98B0, 0.16) : rgb;
        double up = light(base) < 0.25 ? 0.75 : 1;
        return new int[]{mix(times(base, 0.46), NIGHT, 0.30), mix(times(base, 0.64), NIGHT, 0.16), mix(times(base, 0.83), NIGHT, 0.05), base,
                mix(base, SUN, 0.20 * up), mix(base, SUN, 0.42 * up)};
    }

    /** From 0, black, to 1, white. */
    public static double light(int rgb) {
        return ((rgb >> 16 & 255) * 0.3 + (rgb >> 8 & 255) * 0.59 + (rgb & 255) * 0.11) / 255;
    }

    public static int mix(int a, int b, double part) {
        int out = 0;
        for (int s = 0; s <= 16; s += 8) {
            out |= (int) Math.round((a >> s & 255) * (1 - part) + (b >> s & 255) * part) << s;
        }
        return out;
    }

    public static int times(int rgb, double k) {
        int out = 0;
        for (int s = 0; s <= 16; s += 8) {
            out |= (int) Math.min(255, Math.round((rgb >> s & 255) * k)) << s;
        }
        return out;
    }
}
