package com.example.app.core;

import java.util.Locale;

/** Text helpers of the rules. */
public final class Text {
    private Text() {
    }

    /** A count that allies share, as shown and compared: the whole ones. Three thirds are one, whatever a computer adds them up to. */
    public static int whole(double count) {
        return (int) Math.floor(count + 1e-6);
    }

    /** What allies who share a thing hold of it, as a fraction: 1/2, 5/6. Up to six of them, so 60 parts are always enough. */
    public static String fraction(double part) {
        for (int n = 1; n <= 60; n++) {
            long k = Math.round(part * n);
            if (k > 0 && Math.abs(part * n - k) < 1e-6) {
                return n == 1 ? String.valueOf(k) : k + "/" + n;
            }
        }
        return Math.round(part * 100) + "%";
    }

    private static final String[] NUM_SUFFIX = {"", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc", "Ud", "Dd",
            "Td", "Qad", "Qid", "Sxd", "Spd", "Ocd", "Nod", "Vg"};

    /** Compact number for health and damage, which grow x2 per creature rung: 950, 12.3K, 4.56M, 7.8T... */
    public static String num(double v) {
        if (Double.isNaN(v)) {
            return "0";
        }
        String sign = v < 0 ? "-" : "";
        double a = Math.abs(v);
        if (a < 10_000) {
            return sign + Math.round(a);
        }
        int k = 0;
        while (a >= 1000 && k < NUM_SUFFIX.length - 1) {
            a /= 1000;
            k++;
        }
        String digits = a >= 100 ? String.valueOf((long) a)
                : a >= 10 ? String.format(Locale.ROOT, "%.1f", Math.floor(a * 10) / 10)
                : String.format(Locale.ROOT, "%.2f", Math.floor(a * 100) / 100);
        return sign + digits + NUM_SUFFIX[k];
    }
}
