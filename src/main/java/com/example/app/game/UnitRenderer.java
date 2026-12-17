package com.example.app.game;

import com.example.app.ui.AwtColor;

import java.awt.*;
import java.awt.image.BufferedImage;

/** Desktop drawing of {@link Unit} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class UnitRenderer {
    private UnitRenderer() {
    }

    private static final Color SHADOW = new Color(0, 0, 0, 60);
    private static final Color ALLY_SHADOW = new Color(40, 200, 70, 70);
    private static final Color ALLY_RING = new Color(90, 255, 120, 150);
    private static final Color HERO_RING = new Color(255, 215, 60);
    private static final Color SILVER = new Color(215, 220, 230);
    private static final Color SPIRIT_WING = new Color(170, 240, 255, 150), SPIRIT_EDGE = new Color(230, 255, 255, 220);
    private static final Color BAR_BACK = new Color(20, 20, 20, 200);
    private static final Color BAR_ALLY = new Color(80, 220, 90);
    private static final Color BAR_ENEMY = new Color(230, 60, 50);
    private static final Stroke HERO_STROKE = new BasicStroke(2f);
    private static final Stroke THIN = new BasicStroke(1f);

    public static void draw(Unit self, Graphics2D g2, int camX, int camY) {
        int dpx = self.drawPx();
        int sx = (int) self.x - camX;
        int sy = (int) self.y - camY;
        boolean moving = self.moveX != 0 || self.moveY != 0;

        // Shadow (allies get a green marker so the army is easy to tell apart)
        int shadowW = (int) (dpx * 0.55 * (self.hover > 0 ? 0.8 : 1));
        int shadowH = Math.max(4, dpx / 7);
        if (self.sideColor != null) {
            // A bot side: its colour under its shaman and its creatures
            int sw = self.isPlayer ? shadowW + 10 : shadowW, sh = self.isPlayer ? shadowH + 4 : shadowH;
            g2.setColor(new Color(self.sideColor.red(), self.sideColor.green(), self.sideColor.blue(), 90));
            g2.fillOval(sx - sw / 2, sy - dpx / 14 - (sh - shadowH) / 2, sw, sh);
            g2.setColor(AwtColor.of(self.sideColor));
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

        // War Cry: a pulsing ember ring under the creature while the buff lasts, fading in its last second (4.20.8,
        // the user, #16 "more animation for 2 nd ability")
        if (self.buffTimer > 0 && self.buffDmgMul > 1) {
            double pulse = 0.5 + 0.5 * Math.sin(self.buffTimer * 9);
            int grow = 3 + (int) Math.round(4 * pulse);
            g2.setColor(new Color(255, 110, 40, (int) ((90 + 130 * pulse) * Math.min(1, self.buffTimer))));
            g2.setStroke(HERO_STROKE);
            g2.drawOval(sx - shadowW / 2 - grow, sy - dpx / 14 - grow / 2, shadowW + 2 * grow, shadowH + grow);
        }

        // Hero aura
        if (self.hero) {
            g2.setColor(HERO_RING);
            g2.setStroke(HERO_STROKE);
            g2.drawOval(sx - shadowW / 2 - 3, sy - dpx / 14 - 2, shadowW + 6, Math.max(4, dpx / 7) + 4);
        }

        boolean flash = self.flashTimer > 0;
        BufferedImage image;
        if (self.isPlayer) {
            String frame;
            if (self.attackAnimTimer > 0) {
                frame = self.facingLeft ? "attack_left" : "attack_right";
            } else {
                int n = moving && ((int) (self.animTime * 6) % 2 == 1) ? 2 : 1;
                frame = (self.facingLeft ? "left" : "right") + n;
            }
            image = Assets.player(frame, dpx, flash);
        } else {
            int frame = moving && ((int) (self.animTime * 7) % 2 == 1) ? 1 : 0;
            image = Assets.animal(self.type, self.facingLeft, flash ? Assets.V_FLASH : Assets.V_NORMAL, dpx, frame);
        }

        // Small hop while walking (the animal sprites have a single frame)
        int bob = 0;
        if (moving && !self.isPlayer) {
            bob = (int) (Math.abs(Math.sin(self.animTime * 10)) * dpx * 0.03);
        }
        int lunge = 0;
        if (self.attackAnimTimer > 0 && !self.isPlayer) {
            lunge = (int) (Math.sin(self.attackAnimTimer / 0.2 * Math.PI) * dpx * 0.12) * (self.facingLeft ? -1 : 1);
        }
        int iw = image.getWidth(), ih = image.getHeight();
        int lift = 0;
        if (self.hover > 0) {
            // Flying over water: hovering with a slow bob over its shadow
            lift = (int) (self.hover + Math.sin(Unit.flightClock() * 3 + self.x * 0.01) * self.hover * 0.18);
            if (self.isPlayer) {
                drawSpiritWings(self, g2, sx, sy - lift - (int) (ih * 0.5));
            }
        }
        int top = sy - (int) (ih * 0.95) - bob - lift;
        g2.drawImage(image, sx - iw / 2 + lunge, top, null);

        if (self.hero || (self.boss && self.team != Unit.TEAM_WILD)) {
            drawCrown(self, g2, sx, top);     // heroes gold, tamed bosses silver
        }
    }

    /** Spectral wings of a flying shaman: two pale cyan wings that beat slowly. */
    private static void drawSpiritWings(Unit self, Graphics2D g2, int cx, int cy) {
        double t = Unit.flightClock();
        double beat = Math.sin(t * 5);
        int span = (int) (self.drawPx() * 0.75), lift = (int) (beat * self.drawPx() * 0.22);
        java.awt.Composite old = g2.getComposite();
        float alpha = (float) Math.min(1, self.hover / (World.HOVER_TILES * 48)) * 0.75f;
        g2.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, Math.max(0, Math.min(1, alpha))));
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
                g2.drawLine(cx + side * 4, cy + 2, cx + side * (int) (span * (0.35 + 0.6 * k)), cy - (int) ((span / 2.0 + lift) * (1 - k)) + (int) (span * 0.15 * k));
            }
        }
        g2.setComposite(old);
    }

    private static void drawCrown(Unit self, Graphics2D g2, int cx, int top) {
        int dpx = self.drawPx();
        int w = Math.max(10, dpx / 4);
        int h = w / 2 + 2;
        int x0 = cx - w / 2;
        int y0 = top + dpx / 8;
        int[] xs = {x0, x0, x0 + w / 4, x0 + w / 2, x0 + 3 * w / 4, x0 + w, x0 + w};
        int[] ys = {y0 + h, y0, y0 + h / 2, y0, y0 + h / 2, y0, y0 + h};
        g2.setColor(self.hero ? HERO_RING : SILVER);
        g2.fillPolygon(xs, ys, xs.length);
        g2.setColor(self.hero ? new Color(120, 80, 0) : new Color(70, 70, 80));
        g2.setStroke(THIN);
        g2.drawPolygon(xs, ys, xs.length);
    }

    public static void drawHealthBar(Unit self, Graphics2D g2, int camX, int camY, boolean always) {
        int dpx = self.drawPx();
        if (!always && self.hp >= self.maxHp) {
            return;
        }
        int w = Math.max(24, (int) (dpx * 0.6));
        int h = self.boss ? 6 : 4;
        int sx = (int) self.x - camX - w / 2;
        int sy = (int) self.y - camY - (int) (dpx * 0.95) - 8;
        g2.setColor(BAR_BACK);
        g2.fillRect(sx - 1, sy - 1, w + 2, h + 2);
        g2.setColor(self.sideColor != null ? AwtColor.of(self.sideColor) : self.team == Unit.TEAM_PLAYER ? (self.hero ? HERO_RING : BAR_ALLY) : (self.elite ? Assets.ELITE_TINT : BAR_ENEMY));
        g2.fillRect(sx, sy, (int) (w * self.hpRatio()), h);
    }
}
