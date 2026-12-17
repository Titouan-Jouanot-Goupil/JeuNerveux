package com.example.app.ui;

import com.example.app.core.Rgb;

import java.awt.Color;

/** The desktop's colour for a rules colour (5.0.0, FEATURE-PHONE.md): made once, then kept in {@link Rgb#platform}. */
public final class AwtColor {
    private AwtColor() {
    }

    /** The java.awt.Color of c (null for null): the same red, green, blue and alpha. */
    public static Color of(Rgb c) {
        if (c == null) {
            return null;
        }
        if (c.platform instanceof Color awt) {
            return awt;
        }
        Color awt = new Color(c.argb, true);
        c.platform = awt;
        return awt;
    }
}
