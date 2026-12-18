package com.example.app.gdx;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.example.app.core.Art;
import com.example.app.core.Pixels;
import com.example.app.core.Sprite;
import com.example.app.game.AnimalType;
import com.example.app.ui.AwtArt;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The world's sprites on libGDX (5.2.0): for now the desktop's sprite makers draw them (Java2D, in memory), and each picture
 * goes once into the texture pages. The sprite atlas baked at build time (the user's choice for phones) replaces the makers
 * later (FEATURE-PHONE.md).
 */
final class GdxArt implements Art {
    private final GdxPages pages;
    private final Map<BufferedImage, Sprite> sprites = new IdentityHashMap<>();
    // Pictures of pixels (5.2.1, the minimap's): opaque or not, and the big ones in their own texture
    private final Map<Sprite, Boolean> opaque = new IdentityHashMap<>();
    private final Map<Sprite, Texture> own = new IdentityHashMap<>();
    /** Pictures this size or smaller go into the pages. */
    private static final int SMALL = 256;

    GdxArt(GdxPages pages) {
        this.pages = pages;
    }

    private Sprite of(Sprite awt) {
        BufferedImage image = (BufferedImage) awt.platform;
        Sprite s = sprites.get(image);
        if (s == null) {
            TextureRegion r = pages.add(image);
            s = new Sprite(image.getWidth(), image.getHeight(), r);
            sprites.put(image, s);
        }
        return s;
    }

    int count() {
        return sprites.size();
    }

    @Override
    public Sprite animal(AnimalType type, boolean left, int variant, int px, int frame) {
        return of(AwtArt.INSTANCE.animal(type, left, variant, px, frame));
    }

    @Override
    public Sprite player(String frame, int px, boolean flash) {
        return of(AwtArt.INSTANCE.player(frame, px, flash));
    }

    @Override
    public Sprite birdFlying(int flock, int frame, boolean left) {
        return of(AwtArt.INSTANCE.birdFlying(flock, frame, left));
    }

    @Override
    public Sprite birdGround(int flock, int pose, boolean left) {
        return of(AwtArt.INSTANCE.birdGround(flock, pose, left));
    }

    @Override
    public Sprite phoenix(int frame, boolean left) {
        return of(AwtArt.INSTANCE.phoenix(frame, left));
    }

    @Override
    public Sprite campHut() {
        return of(AwtArt.INSTANCE.campHut());
    }

    @Override
    public Sprite picture(Pixels pixels, boolean opaque) {
        Pixmap pm = GdxPages.pixmap(pixels, 0, 0, pixels.width, pixels.height, opaque);
        TextureRegion r;
        Texture t = null;
        if (pixels.width <= SMALL && pixels.height <= SMALL) {
            r = pages.add(pm);
        } else {
            t = new Texture(pm);
            t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            r = new TextureRegion(t);
            r.flip(false, true);
        }
        pm.dispose();
        Sprite s = new Sprite(pixels.width, pixels.height, r);
        this.opaque.put(s, opaque);
        if (t != null) {
            own.put(s, t);
        }
        return s;
    }

    @Override
    public void repaint(Sprite picture, Pixels pixels, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        TextureRegion r = (TextureRegion) picture.platform;
        Texture t = r.getTexture();
        // The picture's top left corner in its texture (the region is flipped: v is its bottom)
        int tx = Math.round(Math.min(r.getU(), r.getU2()) * t.getWidth()), ty = Math.round(Math.min(r.getV(), r.getV2()) * t.getHeight());
        Pixmap pm = GdxPages.pixmap(pixels, x, y, w, h, Boolean.TRUE.equals(opaque.get(picture)));
        t.draw(pm, tx + x, ty + y);
        pm.dispose();
    }

    @Override
    public void forget(Sprite picture) {
        opaque.remove(picture);
        Texture t = own.remove(picture);
        if (t != null) {
            t.dispose();
        }
    }

    /** Textures of the big pictures still kept. */
    int ownTextures() {
        return own.size();
    }
}
