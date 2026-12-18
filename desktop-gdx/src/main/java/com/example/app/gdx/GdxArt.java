package com.example.app.gdx;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.example.app.core.Art;
import com.example.app.core.Sprite;
import com.example.app.game.AnimalType;
import com.example.app.ui.AwtArt;

import java.awt.image.BufferedImage;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The world's sprites on libGDX (5.2.0): for now the desktop's sprite makers draw them (Java2D, in memory), and each picture
 * goes once into the texture pages. The sprite atlas baked at build time (the user's choice for phones) replaces the makers
 * later (FEATURE-PHONE.md).
 */
final class GdxArt implements Art {
    private final GdxPages pages;
    private final Map<BufferedImage, Sprite> sprites = new IdentityHashMap<>();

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
}
