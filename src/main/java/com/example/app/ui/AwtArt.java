package com.example.app.ui;

import com.example.app.core.Art;
import com.example.app.core.Sprite;
import com.example.app.game.AnimalType;
import com.example.app.game.Assets;
import com.example.app.game.CampHutRenderer;
import com.example.app.game.SkyArt;

import java.awt.image.BufferedImage;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The world's sprites on Swing (5.1.0, phone port step 2, FEATURE-PHONE.md): the desktop's sprite makers, which keep
 * every picture made once; each picture gets one {@link Sprite} around it.
 */
public final class AwtArt implements Art {
    public static final AwtArt INSTANCE = new AwtArt();

    private final Map<BufferedImage, Sprite> sprites = new IdentityHashMap<>();

    private AwtArt() {
    }

    private Sprite of(BufferedImage image) {
        Sprite s = sprites.get(image);
        if (s == null) {
            s = new Sprite(image.getWidth(), image.getHeight(), image);
            sprites.put(image, s);
        }
        return s;
    }

    @Override
    public Sprite animal(AnimalType type, boolean left, int variant, int px, int frame) {
        return of(Assets.animal(type, left, variant, px, frame));
    }

    @Override
    public Sprite player(String frame, int px, boolean flash) {
        return of(Assets.player(frame, px, flash));
    }

    @Override
    public Sprite birdFlying(int flock, int frame, boolean left) {
        return of(SkyArt.flying(flock, frame, left));
    }

    @Override
    public Sprite birdGround(int flock, int pose, boolean left) {
        return of(SkyArt.ground(flock, pose, left));
    }

    @Override
    public Sprite phoenix(int frame, boolean left) {
        return of(SkyArt.phoenix(frame, left));
    }

    @Override
    public Sprite campHut() {
        return of(CampHutRenderer.image());
    }
}
