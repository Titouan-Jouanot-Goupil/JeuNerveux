package com.example.app.core;

/** Text helpers of the rules (5.0.x, phone port step 1c: was in ui.Gui, which still offers num). */
public final class Text {
    private Text() {
    }

    private static final String[] NUM_SUFFIX = {"", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc", "Ud", "Dd", "Td", "Qad", "Qid", "Sxd", "Spd", "Ocd", "Nod", "Vg"};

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
                : a >= 10 ? String.format(java.util.Locale.ROOT, "%.1f", Math.floor(a * 10) / 10)
                : String.format(java.util.Locale.ROOT, "%.2f", Math.floor(a * 100) / 100);
        return sign + digits + NUM_SUFFIX[k];
    }
}
