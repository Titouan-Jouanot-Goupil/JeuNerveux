package com.example.app.game;

import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;

import java.util.ArrayList;

/** Short-lived visual feedback: floating texts and expanding rings. */
public final class Effects {

    private static final int MAX_TEXTS = 80;

    static final class FloatText {
        double x, y, life, maxLife;
        String text;
        Rgb color;
        TextStyle style;
    }

    static final class Ring {
        double x, y, r0, r1, life, maxLife;
        Rgb color;
    }

    /** A creature that just died, for the pictures of its death. */
    static final class Fallen {
        AnimalType type;
        double x, y, age;
        int px;
        boolean left;
    }

    private static final int MAX_FALLEN = 60;
    /** How long the longest death may last. */
    static final double FALLEN_SECONDS = 5;
    final ArrayList<Fallen> fallen = new ArrayList<>();
    final ArrayList<FloatText> texts = new ArrayList<>();
    final ArrayList<Ring> rings = new ArrayList<>();

    // Text sizes of floating texts
    public static final TextStyle SMALL = TextStyle.bold(13);
    public static final TextStyle MEDIUM = TextStyle.bold(17);
    public static final TextStyle LARGE = TextStyle.bold(24);

    public void text(double x, double y, String text, Rgb color, TextStyle style, double life) {
        if (texts.size() >= MAX_TEXTS) {
            texts.remove(0);
        }
        FloatText t = new FloatText();
        t.x = x;
        t.y = y;
        t.text = text;
        t.color = color;
        t.style = style;
        t.life = life;
        t.maxLife = life;
        texts.add(t);
    }

    public void text(double x, double y, String text, Rgb color) {
        text(x, y, text, color, SMALL, 0.9);
    }

    public void ring(double x, double y, double r0, double r1, Rgb color, double life) {
        Ring r = new Ring();
        r.x = x;
        r.y = y;
        r.r0 = r0;
        r.r1 = r1;
        r.color = color;
        r.life = life;
        r.maxLife = life;
        rings.add(r);
    }

    /** A creature died here. */
    void fall(Unit u) {
        if (u.type == null) {
            return;
        }
        if (fallen.size() >= MAX_FALLEN) {
            fallen.remove(0);
        }
        Fallen f = new Fallen();
        f.type = u.type;
        f.x = u.x;
        f.y = u.y;
        u.drawScale = World.drawScale(u);     // a creature never drawn yet has none
        f.px = u.drawPx();
        f.left = u.facingLeft;
        fallen.add(f);
    }

    public void clear() {
        fallen.clear();
        texts.clear();
        rings.clear();
    }

    public void update(double dt) {
        fallen.forEach(f -> f.age += dt);
        fallen.removeIf(f -> f.age > FALLEN_SECONDS);
        for (int i = texts.size() - 1; i >= 0; i--) {
            FloatText t = texts.get(i);
            t.life -= dt;
            t.y -= 28 * dt;
            if (t.life <= 0) {
                texts.remove(i);
            }
        }
        for (int i = rings.size() - 1; i >= 0; i--) {
            Ring r = rings.get(i);
            r.life -= dt;
            if (r.life <= 0) {
                rings.remove(i);
            }
        }
    }


}
