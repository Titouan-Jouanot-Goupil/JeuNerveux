package com.example.app.game;

import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Motion;
import com.example.app.core.Palette;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;

/** Drawing of {@link Unit} (the rules keep no drawing; through {@code core.Gfx}, on every platform; FEATURE-PHONE.md). */
public final class UnitRenderer {
    private UnitRenderer() {
    }

    private static final Rgb SHADOW = Rgb.of(0, 0, 0, 60);
    private static final Rgb ALLY_SHADOW = Rgb.of(40, 200, 70, 70);
    private static final Rgb ALLY_RING = Rgb.of(90, 255, 120, 150);
    private static final Rgb HERO_RING = Rgb.of(255, 215, 60);
    private static final Rgb SILVER = Rgb.of(215, 220, 230);
    private static final Rgb SPIRIT_WING = Rgb.of(170, 240, 255, 150), SPIRIT_EDGE = Rgb.of(230, 255, 255, 220);
    private static final Rgb BAR_BACK = Rgb.of(20, 20, 20, 200);
    private static final Rgb BAR_ALLY = Rgb.of(80, 220, 90);
    private static final Rgb BAR_ENEMY = Rgb.of(230, 60, 50);
    private static final float HERO_STROKE = 2f;
    private static final float THIN = 1f;

    /** @param time the game's: what moves on its own stops with it */
    static void draw(Unit self, Gfx g2, double time) {
        int dpx = self.drawPx();
        int sx = self.viewX, sy = self.viewY;
        boolean moving = self.moveX != 0 || self.moveY != 0;
        int shadowW = (int) (dpx * 0.55 * (self.hover > 0 ? 0.8 : 1));
        int shadowH = Math.max(4, dpx / 7);
        drawShadow(self, g2, sx, sy, dpx, shadowW, shadowH);
        drawRings(self, g2, sx, sy, dpx, shadowW, shadowH);

        Motion motion = self.isPlayer ? g2.art().shamanMotion() : g2.art().motion(self.type);
        int variant = motion.flash && self.flashTimer > 0 ? Art.V_FLASH : Art.V_NORMAL;
        int frame = motion.now(self.attackAge, self.hurtTimer, moving, self.steps, self.animTime, time + self.animTime);
        Sprite image = self.isPlayer ? g2.art().shaman(self.facingLeft, variant, dpx, frame)
                : g2.art().animal(self.type, self.facingLeft, variant, dpx, frame);
        if (self.isDown()) {
            drawDown(self, g2, sx, sy, dpx, motion);
            return;
        }
        // Small hop while walking
        int bob = 0;
        if (moving && motion.hop && !self.isPlayer) {
            bob = (int) (Math.abs(Math.sin(self.animTime * 10)) * dpx * 0.03);
        }
        int lunge = 0;
        if (self.attackAnimTimer > 0 && motion.lunge && !self.isPlayer) {
            lunge = (int) (Math.sin(self.attackAnimTimer / 0.2 * Math.PI) * dpx * 0.12) * (self.facingLeft ? -1 : 1);
        }
        int iw = image.getWidth(), ih = image.getHeight();
        int lift = 0;
        if (self.hover > 0) {
            // Flying over water: hovering with a slow bob over its shadow
            lift = (int) (self.hover + Math.sin(time * 3 + self.x * 0.01) * self.hover * 0.18);
            if (self.isPlayer) {
                drawSpiritWings(self, g2, sx, sy - lift - (int) (ih * 0.5), time);
            }
        }
        int top = sy - (int) (ih * 0.95) - bob - lift;
        g2.drawImage(image, sx - iw / 2 + lunge, top);

        if (self.hero || (self.boss && self.team != Unit.TEAM_WILD)) {
            drawCrown(self, g2, sx, top);     // heroes gold, tamed bosses silver
        }
    }

    /** One thrown to the ground: as it falls when it dies, or flattened where there is no picture of that. */
    private static void drawDown(Unit self, Gfx g2, int sx, int sy, int dpx, Motion motion) {
        boolean falls = motion.has(Motion.State.DEATH);
        Sprite image = g2.art().animal(self.type, self.facingLeft, Art.V_NORMAL, dpx, falls ? motion.once(Motion.State.DEATH, self.downFor()) : 0);
        int width = image.getWidth(), height = falls ? image.getHeight() : image.getHeight() * 2 / 5;
        g2.drawImage(image, sx - width / 2, sy - (int) (height * 0.95), width, height);
    }

    /** The shadow: allies get a green marker
 so the army is easy to tell apart, a rival's side its colour. */
    private static void drawShadow(Unit self, Gfx g2, int sx, int sy, int dpx, int shadowW, int shadowH) {
        if (self.sideColor != null) {
            int sw = self.isPlayer ? shadowW + 10 : shadowW, sh = self.isPlayer ? shadowH + 4 : shadowH;
            g2.setColor(self.sideColor.red(), self.sideColor.green(), self.sideColor.blue(), 90);
            g2.fillOval(sx - sw / 2, sy - dpx / 14 - (sh - shadowH) / 2, sw, sh);
            g2.setColor(self.sideColor);
            g2.setStroke(self.isPlayer ? HERO_STROKE : THIN);
            g2.drawOval(sx - sw / 2, sy - dpx / 14 - (sh - shadowH) / 2, sw, sh);
        } else if (self.team == Unit.TEAM_PLAYER && !self.isPlayer) {
            g2.setColor(ALLY_SHADOW);
            g2.fillOval(sx - shadowW / 2, sy - dpx / 14, shadowW, shadowH);
            g2.setColor(ALLY_RING);
            g2.setStroke(THIN);
            g2.drawOval(sx - shadowW / 2, sy - dpx / 14, shadowW, shadowH);
        } else {
            g2.setColor(SHADOW);
            g2.fillOval(sx - shadowW / 2, sy - dpx / 14, shadowW, shadowH);
        }
    }

    /** War Cry's ring and a hero's aura. */
    private static void drawRings(Unit self, Gfx g2, int sx, int sy, int dpx, int shadowW, int shadowH) {
        // War Cry: a pulsing ember ring under the creature while the buff lasts, fading in its last second
        if (self.buffTimer > 0 && self.buffDmgMul > 1) {
            double pulse = 0.5 + 0.5 * Math.sin(self.buffTimer * 9);
            int grow = 3 + (int) Math.round(4 * pulse);
            g2.setColor(255, 110, 40, (int) ((90 + 130 * pulse) * Math.min(1, self.buffTimer)));
            g2.setStroke(HERO_STROKE);
            g2.drawOval(sx - shadowW / 2 - grow, sy - dpx / 14 - grow / 2, shadowW + 2 * grow, shadowH + grow);
        }
        if (self.hero) {
            g2.setColor(HERO_RING);
            g2.setStroke(HERO_STROKE);
            g2.drawOval(sx - shadowW / 2 - 3, sy - dpx / 14 - 2, shadowW + 6, shadowH + 4);
        }
    }


    /** Spectral wings of a flying shaman: two pale cyan wings that beat slowly. */
    private static void drawSpiritWings(Unit self, Gfx g2, int cx, int cy, double time) {
        double beat = Math.sin(time * 5);
        int span = (int) (self.drawPx() * 0.75), lift = (int) (beat * self.drawPx() * 0.22);
        Object old = g2.getComposite();
        float alpha = (float) Math.min(1, self.hover / (World.HOVER_TILES * 48)) * 0.75f;
        g2.setAlpha(Math.max(0, Math.min(1, alpha)));
        for (int side = -1; side <= 1; side += 2) {
            int[] xs = {cx + side * 4, cx + side * span, cx + side * (int) (span * 0.8), cx + side * (int) (span * 0.45), cx + side * 4};
            int[] ys = {cy, cy - span / 2 - lift, cy - lift / 3, cy + span / 5, cy + 6};
            g2.setColor(SPIRIT_WING);
            g2.fillPolygon(xs, ys, xs.length);
            g2.setColor(SPIRIT_EDGE);
            g2.setStroke(THIN);
            g2.drawPolygon(xs, ys, xs.length);
            // Feather lines
            for (int f = 1; f <= 3; f++) {
                double k = f / 4.0;
                g2.drawLine(cx + side * 4, cy + 2, cx + side * (int) (span * (0.35 + 0.6 * k)),
                        cy - (int) ((span / 2.0 + lift) * (1 - k)) + (int) (span * 0.15 * k));
            }
        }
        g2.setComposite(old);
    }

    private static void drawCrown(Unit self, Gfx g2, int cx, int top) {
        int dpx = self.drawPx();
        int w = Math.max(10, dpx / 4);
        int h = w / 2 + 2;
        int x0 = cx - w / 2;
        int y0 = top + dpx / 8;
        int[] xs = {x0, x0, x0 + w / 4, x0 + w / 2, x0 + 3 * w / 4, x0 + w, x0 + w};
        int[] ys = {y0 + h, y0, y0 + h / 2, y0, y0 + h / 2, y0, y0 + h};
        g2.setColor(self.hero ? HERO_RING : SILVER);
        g2.fillPolygon(xs, ys, xs.length);
        g2.setColor(self.hero ? Rgb.of(120, 80, 0) : Rgb.of(70, 70, 80));
        g2.setStroke(THIN);
        g2.drawPolygon(xs, ys, xs.length);
    }

    static void drawHealthBar(Unit self, Gfx g2, boolean always) {
        int dpx = self.drawPx();
        if (!always && self.hp >= self.maxHp) {
            return;
        }
        int w = Math.max(24, (int) (dpx * 0.6));
        int h = self.boss ? 6 : 4;
        int sx = self.viewX - w / 2;
        int sy = self.viewY - (int) (dpx * 0.95) - 8;
        g2.setColor(BAR_BACK);
        g2.fillRect(sx - 1, sy - 1, w + 2, h + 2);
        g2.setColor(self.sideColor != null ? self.sideColor : self.team == Unit.TEAM_PLAYER || self.isVillager() ? (self.hero ? HERO_RING : BAR_ALLY)
                : (self.elite ? Palette.ELITE : BAR_ENEMY));
        g2.fillRect(sx, sy, (int) (w * self.hpRatio()), h);
    }
}
