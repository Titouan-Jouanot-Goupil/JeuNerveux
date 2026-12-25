package com.example.app.game;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;

/** The sign of a power, 32 pixels wide: an arrow through a foe, an arrow that turns, a shout, thorns. */
public final class PowerIcon {

    private PowerIcon() {
    }

    /** Around its middle. */
    public static void draw(Gfx g, Power p, int cx, int cy, Rgb color) {
        g.setColor(color);
        g.setStrokeRound(3f);
        switch (p) {
            case PIERCING -> {
                g.drawOval(cx - 7, cy - 8, 14, 16);
                g.drawLine(cx - 16, cy, cx + 12, cy);
                head(g, cx + 16, cy);
            }
            case HOMING -> {
                g.drawArc(cx - 14, cy - 9, 24, 20, 90, 180);
                g.drawLine(cx - 2, cy - 9, cx + 8, cy - 9);
                head(g, cx + 13, cy - 9);
                g.fillOval(cx + 6, cy + 5, 9, 9);
            }
            case TAUNT -> {
                g.fillPolygon(new int[]{cx - 14, cx - 6, cx + 2, cx + 2, cx - 6, cx - 14}, new int[]{cy - 4, cy - 4, cy - 11, cy + 11, cy + 4, cy + 4}, 6);
                g.drawArc(cx - 1, cy - 6, 10, 12, -70, 140);
                g.drawArc(cx - 2, cy - 11, 18, 22, -60, 120);
            }
            case THORNS -> {
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI * k / 4;
                    double nx = -Math.sin(a) * 4, ny = Math.cos(a) * 4;
                    int bx = cx + (int) (Math.cos(a) * 7), by = cy + (int) (Math.sin(a) * 7);
                    g.fillPolygon(new int[]{(int) (bx + nx), cx + (int) (Math.cos(a) * 17), (int) (bx - nx)},
                            new int[]{(int) (by + ny), cy + (int) (Math.sin(a) * 17), (int) (by - ny)}, 3);
                }
                g.drawOval(cx - 7, cy - 7, 14, 14);
            }
        }
    }

    /** The head of an arrow that flies right, its tip at (x, y). */
    private static void head(Gfx g, int x, int y) {
        g.fillPolygon(new int[]{x, x - 8, x - 8}, new int[]{y, y - 6, y + 6}, 3);
    }
}
