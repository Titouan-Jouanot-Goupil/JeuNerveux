package com.example.app.game;

import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Motion;
import com.example.app.core.Sprite;

/** Drawing of {@link Effects} (the rules keep no drawing; through {@code core.Gfx}, on every platform; FEATURE-PHONE.md). */
public final class EffectsRenderer {
    private EffectsRenderer() {
    }

    /** Seconds a dead creature takes to fade after its last picture. */
    private static final double FADE = 0.6;

    public static void drawGround(Effects self, Gfx g2, int camX, int camY) {
        Object old = g2.getStroke();
        g2.setStroke(3f);
        for (Effects.Ring r : self.rings) {
            double k = 1 - r.life / r.maxLife;
            double radius = r.r0 + (r.r1 - r.r0) * k;
            int alpha = (int) (220 * (1 - k));
            g2.setColor(r.color.red(), r.color.green(), r.color.blue(), Math.max(0, alpha));
            g2.drawOval((int) (r.x - radius) - camX, (int) (r.y - radius * 0.6) - camY, (int) (radius * 2), (int) (radius * 1.2));
        }
        g2.setStroke(old);
    }

    /** The creatures that just died, for those with pictures of their death: played once, then fading. */
    public static void drawFallen(Effects self, Gfx g2, int camX, int camY) {
        for (Effects.Fallen f : self.fallen) {
            Motion m = g2.art().motion(f.type);
            double gone = f.age - m.seconds(Motion.State.DEATH);
            if (!m.has(Motion.State.DEATH) || gone >= FADE) {
                continue;
            }
            Sprite image = g2.art().animal(f.type, f.left, Art.V_NORMAL, f.px, m.once(Motion.State.DEATH, f.age));
            Object old = g2.getComposite();
            g2.setAlpha((float) Math.min(1, 1 - gone / FADE));
            g2.drawImage(image, (int) f.x - camX - image.getWidth() / 2, (int) f.y - camY - (int) (image.getHeight() * 0.95));
            g2.setComposite(old);
        }
    }

    public static void drawTop(Effects self, Gfx g2, int camX, int camY) {
        for (Effects.FloatText t : self.texts) {
            float a = (float) Math.min(1, t.life / (t.maxLife * 0.5));
            g2.setFont(t.style);
            int w = g2.stringWidth(t.text);
            int sx = (int) t.x - camX - w / 2;
            int sy = (int) t.y - camY;
            g2.setColor(0, 0, 0, (int) (180 * a));
            g2.drawString(t.text, sx + 1, sy + 1);
            g2.setColor(t.color.red(), t.color.green(), t.color.blue(), (int) (255 * a));
            g2.drawString(t.text, sx, sy);
        }
    }
}
