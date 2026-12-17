package com.example.app.ui;

import com.example.app.core.TextStyle;

import java.awt.Font;

/** The desktop's font for a rules text style (5.0.1, FEATURE-PHONE.md): made once, then kept in {@link TextStyle#platform}. */
public final class AwtFont {
    private AwtFont() {
    }

    /** The java.awt.Font of s (null for null): the same family, weight and size. */
    public static Font of(TextStyle s) {
        if (s == null) {
            return null;
        }
        if (s.platform instanceof Font f) {
            return f;
        }
        Font f = new Font(s.family, s.bold ? Font.BOLD : Font.PLAIN, s.size);
        s.platform = f;
        return f;
    }
}
