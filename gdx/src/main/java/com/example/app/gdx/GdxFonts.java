package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.PixmapPacker;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.example.app.core.TextStyle;
import com.badlogic.gdx.utils.Array;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The game's texts on libGDX: the pixel font Press Start 2P (SIL Open Font License, fonts/OFL.txt). Its pixels are 1/8 of its
 * size, so it is made only at multiples of 8 to stay sharp: a text style of the game gets the size closest to its letter
 * height. The font has no bold: bold styles use the same letters. The letters are in the sprites' texture pages, so a text does
 * not switch textures (fewer draw calls).
 */
final class GdxFonts {
    private static final String FILE = "fonts/PressStart2P-Regular.ttf";
    private static final int SMALLEST = 8;

    private final FreeTypeFontGenerator generator = new FreeTypeFontGenerator(Gdx.files.classpath(FILE));
    private final GdxPages pages;
    private final Map<Integer, BitmapFont> bySize = new HashMap<>();
    private final Map<TextStyle, BitmapFont> byStyle = new IdentityHashMap<>();

    /** How much taller than wide the small letters are, and how many pixels of the frame make one of the view. */
    private final float tall;
    private final int detail;

    /**
     * tall: a phone shows the view's 8 pixels on less than a millimetre. Taller letters are read more easily and are no wider, so every
     * text keeps its place.
     */
    GdxFonts(GdxPages pages, float tall, int detail) {
        this.pages = pages;
        this.tall = tall;
        this.detail = detail;
    }

    /** Pixel size of the font for a desktop size: 13-17 -> 8, 20-24 -> 16, 30 -> 24, 46 -> 32 (menus, later). */
    static int pixelSize(int size) {
        return Math.max(SMALLEST, (int) Math.round(size * 0.7 / 8) * 8);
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
        p.size = px * detail;
        p.flip = true;          // the view's y goes down, like the desktop's
        p.mono = true;          // sharp pixels, no smoothing
        p.hinting = FreeTypeFontGenerator.Hinting.None;
        p.minFilter = Texture.TextureFilter.Nearest;
        p.magFilter = Texture.TextureFilter.Nearest;
        p.characters = FreeTypeFontGenerator.DEFAULT_CHARS + "éèêàâçùûôîïëœÉÈÊÀÂÇÙÛÔÎÏËŒ«»’…•×—–";
        // The letters packed on pictures of their own, then each one's used part copied into the texture pages
        PixmapPacker packer = new PixmapPacker(512, 512, Pixmap.Format.RGBA8888, 1, false);
        p.packer = packer;
        FreeTypeFontGenerator.FreeTypeBitmapFontData data = generator.generateData(p);
        Array<TextureRegion> regions = new Array<>();
        for (int page = 0; page < packer.getPages().size; page++) {
            int w = 1, h = 1;
            for (char c : p.characters.toCharArray()) {
                BitmapFont.Glyph gl = data.getGlyph(c);
                if (gl != null && gl.page == page) {
                    w = Math.max(w, gl.srcX + gl.width);
                    h = Math.max(h, gl.srcY + gl.height);
                }
            }
            Pixmap used = new Pixmap(w, h, Pixmap.Format.RGBA8888);
            used.setBlending(Pixmap.Blending.None);
            used.drawPixmap(packer.getPages().get(page).getPixmap(), 0, 0, 0, 0, w, h);
            regions.add(pages.place(used));
            used.dispose();
        }
        packer.dispose();
        BitmapFont f = new BitmapFont(data, regions, true);
        f.setUseIntegerPositions(true);
        if (detail > 1 || tall != 1) {
            f.getData().setScale(1f / detail, (px == SMALLEST ? tall : 1) / detail);
        }
        return f;
    }

    /** From the top the font is drawn at down to its baseline, in pixels (Java2D draws a text on its baseline). */
    float ascent(TextStyle style) {
        BitmapFont f = of(style);
        return Math.abs(f.getCapHeight()) + Math.abs(f.getAscent());     // flipped fonts: the top, then the ascent and the capitals
    }

    /** Height of the tails below the baseline (Java2D's descent). */
    float descent(TextStyle style) {
        return Math.abs(of(style).getDescent());
    }

    void dispose() {
        for (BitmapFont f : bySize.values()) {
            f.dispose();
        }
        generator.dispose();
    }
}
