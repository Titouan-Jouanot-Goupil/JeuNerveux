package com.example.app.tools;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * Dev tool: draws an example color-coded map picture in the palette expected by {@link ImageMapConverter}
 * (circular island: meadow, forest and peaks around a central bear den, joined by a spiral road and gates).
 * Anti-aliasing and color noise imitate a picture made by an image AI.
 *   java -cp build/classes/java/main com.example.app.tools.SampleMapImage out.png
 */
public final class SampleMapImage {

    private static final Color MEADOW = new Color(0x7CCB5A), FOREST = new Color(0x1F6B2A), PEAKS = new Color(0x8C8C8C),
            DEN = new Color(0x5A2E1E), SEA = new Color(0x2F6FD6), WALL = Color.BLACK, GATE = new Color(0xFF8C00),
            ROAD = new Color(0xE8D29A);

    public static void main(String[] args) throws Exception {
        int s = 1024;
        double cx = s / 2.0, cy = s / 2.0, outer = 470, inner = 130;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(SEA);
        g.fillRect(0, 0, s, s);

        // Zones as sectors of the island (angles in degrees, clockwise on screen, 0 = east)
        sector(g, cx, cy, outer, 30, 120, MEADOW);   // bottom
        sector(g, cx, cy, outer, 150, 120, FOREST);  // left and top-left
        sector(g, cx, cy, outer, 270, 120, PEAKS);   // top-right and right
        g.setColor(DEN);
        g.fill(new Ellipse2D.Double(cx - inner, cy - inner, inner * 2, inner * 2));

        // Lakes
        g.setColor(SEA);
        g.fill(new Ellipse2D.Double(cx - 210, cy + 250, 150, 90));
        g.fill(new Ellipse2D.Double(cx - 350, cy - 120, 70, 110));
        g.fill(new Ellipse2D.Double(cx + 250, cy - 260, 60, 50));

        // Walls: radial walls between sectors and the ring around the den
        g.setColor(WALL);
        g.setStroke(new BasicStroke(16f));
        for (double a : new double[]{30, 150, 270}) {
            double r = Math.toRadians(a);
            g.draw(new Line2D.Double(cx + Math.cos(r) * inner, cy + Math.sin(r) * inner, cx + Math.cos(r) * (outer + 5), cy + Math.sin(r) * (outer + 5)));
        }
        g.draw(new Ellipse2D.Double(cx - inner, cy - inner, inner * 2, inner * 2));

        // Spiral road: from the meadow, clockwise, inward, into the den
        Path2D road = new Path2D.Double();
        double a0 = 55, a1 = 378;
        for (int i = 0; i <= 200; i++) {
            double a = a0 + (a1 - a0) * i / 200.0;
            double r = 390 - (a - a0) / (a1 - a0) * 240;
            double x = cx + Math.cos(Math.toRadians(a)) * r, y = cy + Math.sin(Math.toRadians(a)) * r;
            if (i == 0) {
                road.moveTo(x, y);
            } else {
                road.lineTo(x, y);
            }
        }
        road.lineTo(cx + 30, cy + 10);
        g.setColor(ROAD);
        g.setStroke(new BasicStroke(20f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(road);

        // Gates where the road crosses a wall
        g.setColor(GATE);
        gate(g, cx, cy, 150, 390 - (150 - a0) / (a1 - a0) * 240);
        gate(g, cx, cy, 270, 390 - (270 - a0) / (a1 - a0) * 240);
        double denGateAngle = 372;
        gate(g, cx, cy, denGateAngle, inner);

        // Start (white) and boss (red) dots
        dot(g, cx, cy, 52, 392, Color.WHITE);
        dot(g, cx, cy, 128, 335, Color.RED);
        dot(g, cx, cy, 250, 262, Color.RED);
        dot(g, cx, cy, 352, 205, Color.RED);
        g.setColor(Color.RED);
        g.fill(new Ellipse2D.Double(cx - 30, cy - 20, 22, 22));
        g.dispose();

        // Color noise like an AI picture
        Random rnd = new Random(5);
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                int rgb = img.getRGB(x, y);
                int n = rnd.nextInt(25) - 12;
                int r = clamp(((rgb >> 16) & 255) + n), gg = clamp(((rgb >> 8) & 255) + n), b = clamp((rgb & 255) + n);
                img.setRGB(x, y, (r << 16) | (gg << 8) | b);
            }
        }
        ImageIO.write(img, "png", new File(args[0]));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static void sector(Graphics2D g, double cx, double cy, double r, double start, double extent, Color c) {
        g.setColor(c);
        // Arc2D angles are counter-clockwise from east: convert from screen (clockwise) degrees
        g.fill(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, -start - extent, extent, Arc2D.PIE));
    }

    private static void gate(Graphics2D g, double cx, double cy, double angleDeg, double radius) {
        double a = Math.toRadians(angleDeg);
        double x = cx + Math.cos(a) * radius, y = cy + Math.sin(a) * radius;
        AffineTransform old = g.getTransform();
        g.translate(x, y);
        g.rotate(a);
        g.fill(new Rectangle2D.Double(-14, -24, 28, 48));
        g.setTransform(old);
    }

    private static void dot(Graphics2D g, double cx, double cy, double angleDeg, double radius, Color c) {
        double a = Math.toRadians(angleDeg);
        g.setColor(c);
        g.fill(new Ellipse2D.Double(cx + Math.cos(a) * radius - 11, cy + Math.sin(a) * radius - 11, 22, 22));
    }
}
