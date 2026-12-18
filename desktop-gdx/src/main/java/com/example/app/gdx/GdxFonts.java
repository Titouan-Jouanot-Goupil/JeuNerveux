package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.example.app.core.TextStyle;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The game's texts on libGDX (5.2.0): the pixel font Press Start 2P (SIL Open Font License, fonts/OFL.txt), the user's
 * choice. Its pixels are 1/8 of its size, so it is made only at multiples of 8 to stay sharp: a text style of the game
 * gets the size closest to the desktop font's letter height. The font has no bold: bold styles use the same letters.
 */
final class GdxFonts {
    private static final String FILE = "fonts/PressStart2P-Regular.ttf";

    private final FreeTypeFontGenerator generator = new FreeTypeFontGenerator(Gdx.files.classpath(FILE));
    private final Map<Integer, BitmapFont> bySize = new HashMap<>();
    private final Map<TextStyle, BitmapFont> byStyle = new IdentityHashMap<>();

    /** Pixel size of the font for a desktop size: 13-17 -> 8, 20-24 -> 16, 30 -> 24, 46 -> 32 (menus, later). */
    static int pixelSize(int size) {
        return Math.max(8, (int) Math.round(size * 0.7 / 8) * 8);
    }

    BitmapFont of(TextStyle style) {
        BitmapFont f = byStyle.get(style);
        if (f == null) {
            int px = pixelSize(style.size);
            f = bySize.computeIfAbsent(px, this::make);
            byStyle.put(style, f);
        }
        return f;
    }

    private BitmapFont make(int px) {
        FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
        p.size = px;
        p.flip = true;          // the view's y goes down, like the desktop's
        p.mono = true;          // sharp pixels, no smoothing
        p.hinting = FreeTypeFontGenerator.Hinting.None;
        p.minFilter = Texture.TextureFilter.Nearest;
        p.magFilter = Texture.TextureFilter.Nearest;
        p.characters = FreeTypeFontGenerator.DEFAULT_CHARS + "éèêàâçùûôîïëœÉÈÀÇ’…•×—–";
        BitmapFont f = generator.generateFont(p);
        f.setUseIntegerPositions(true);
        return f;
    }

    /** From the top the font is drawn at down to its baseline, in pixels (Java2D draws a text on its baseline). */
    float ascent(TextStyle style) {
        BitmapFont f = of(style);
        return Math.abs(f.getCapHeight()) + Math.abs(f.getAscent());     // flipped fonts: the top, then the ascent and the capitals
    }

    void dispose() {
        for (BitmapFont f : bySize.values()) {
            f.dispose();
        }
        generator.dispose();
    }
}
