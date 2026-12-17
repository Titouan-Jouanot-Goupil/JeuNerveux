package com.example.app.game;

import java.awt.*;

/** Desktop drawing of {@link Weather} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class WeatherRenderer {
    private WeatherRenderer() {
    }

    private static final Color[] TINT = {new Color(255, 190, 225, 12), new Color(255, 225, 120, 16),
            new Color(225, 125, 40, 26), new Color(190, 215, 255, 38)};
    public static final Color[] TEXT = {new Color(255, 170, 210), new Color(255, 215, 90), new Color(240, 150, 70), new Color(185, 220, 255)};

    /** The season's tint (under the night overlay). */
    public static void drawUnder(Weather self, Graphics2D g2, int sw, int sh) {
        if (self.season < 0) {
            return;
        }
        g2.setColor(TINT[self.season]);
        g2.fillRect(0, 0, sw, sh);
    }

    /** Falling particles and fireflies, over the night overlay (dimmed at night so they stay faint; fireflies glow). */
    public static void drawOver(Weather self, Graphics2D g2, double darkness) {
        if (self.season < 0) {
            return;
        }
        float dim = (float) (1 - 0.55 * darkness);
        for (int i = 0; i < self.count; i++) {
            int px = (int) self.x[i], py = (int) self.y[i];
            switch (self.kind[i]) {
                case Weather.PETAL -> {
                    g2.setColor(shade(self.color[i], dim));
                    boolean flat = Math.sin(self.phase[i] * 3) > 0;
                    g2.fillRect(px, py, flat ? 4 : 3, flat ? 2 : 3);
                }
                case Weather.LEAF -> {
                    g2.setColor(shade(self.color[i], dim));
                    double turn = Math.sin(self.phase[i] * 4);
                    int lw = 2 + (int) Math.round(Math.abs(turn) * 3);
                    g2.fillRect(px, py, lw, 3);
                    g2.setColor(shade(self.color[i], dim * 0.7f));
                    g2.fillRect(px + lw / 2, py + 3, 1, 1);
                }
                case Weather.SNOW -> {
                    g2.setColor(new Color(255, 255, 255, (int) (220 * dim)));
                    int s = self.color[i] == 2 ? 4 : 3;
                    g2.fillRect(px, py, s, s);
                }
                case Weather.POLLEN -> {
                    g2.setColor(new Color(255, 245, 190, (int) (150 * dim)));
                    g2.fillRect(px, py, 2, 2);
                }
                default -> drawFirefly(self, g2, i);
            }
        }
    }

    private static Color shade(int rgb, float k) {
        return new Color((int) (((rgb >> 16) & 255) * k), (int) (((rgb >> 8) & 255) * k), (int) ((rgb & 255) * k));
    }

    private static void drawFirefly(Weather self, Graphics2D g2, int i) {
        double blink = 0.5 + 0.5 * Math.sin(self.phase[i] * 2.4 + i);
        if (blink < 0.25) {
            return;
        }
        int px = (int) self.x[i], py = (int) self.y[i];
        g2.setColor(new Color(200, 255, 120, (int) (blink * 90)));
        g2.fillOval(px - 4, py - 4, 9, 9);
        g2.setColor(new Color(240, 255, 170, (int) (blink * 255)));
        g2.fillRect(px, py, 2, 2);
    }
}
