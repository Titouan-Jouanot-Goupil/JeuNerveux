package com.example.app.game;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/**
 * Draws the sprites that have no PNG file (new animals, items) with vector shapes.
 * Sprites are drawn facing right on a 150x150 canvas (same as the animal PNGs);
 * "_left" variants are mirrored.
 */
public final class SpriteFactory {

    private static final int S = 150;
    private static final Color OUTLINE = new Color(40, 28, 22);

    private SpriteFactory() {
    }

    public static BufferedImage generate(String name) {
        boolean left = name.endsWith("_left");
        String base = name.replace("_left", "").replace("_right", "");
        BufferedImage image = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (base) {
            case "boar" -> drawBoar(g);
            case "deer" -> drawDeer(g);
            case "snake" -> drawSnake(g);
            default -> drawUnknown(g);
        }
        g.dispose();
        return left ? Assets.flipped(image) : image;
    }

    private static void fillOutlined(Graphics2D g, Shape shape, Color fill) {
        g.setColor(fill);
        g.fill(shape);
        g.setColor(OUTLINE);
        g.draw(shape);
    }

    private static void drawBoar(Graphics2D g) {
        Color fur = new Color(92, 62, 42);
        Color dark = new Color(62, 40, 28);
        // legs
        for (int x : new int[]{38, 58, 88, 106}) {
            fillOutlined(g, new RoundRectangle2D.Double(x, 92, 12, 34, 6, 6), dark);
        }
        // body
        fillOutlined(g, new Ellipse2D.Double(22, 52, 100, 58), fur);
        // mane
        Path2D mane = new Path2D.Double();
        mane.moveTo(40, 58);
        for (int i = 0; i < 7; i++) {
            mane.lineTo(46 + i * 10, 44 + (i % 2) * 8);
        }
        mane.lineTo(112, 62);
        mane.closePath();
        fillOutlined(g, mane, dark);
        // head
        fillOutlined(g, new Ellipse2D.Double(96, 62, 40, 36), fur);
        // snout
        fillOutlined(g, new RoundRectangle2D.Double(124, 76, 18, 16, 8, 8), new Color(200, 140, 130));
        g.setColor(OUTLINE);
        g.fillOval(132, 81, 3, 4);
        g.fillOval(137, 81, 3, 4);
        // tusk
        Path2D tusk = new Path2D.Double();
        tusk.moveTo(124, 90);
        tusk.quadTo(130, 100, 124, 104);
        tusk.lineTo(121, 92);
        tusk.closePath();
        fillOutlined(g, tusk, new Color(245, 240, 220));
        // ear + eye
        fillOutlined(g, new Polygon(new int[]{104, 112, 116}, new int[]{66, 52, 68}, 3), dark);
        g.setColor(Color.BLACK);
        g.fillOval(118, 72, 6, 6);
        // tail
        g.setColor(OUTLINE);
        g.draw(new QuadCurve2D.Double(22, 72, 10, 66, 16, 58));
    }

    private static void drawDeer(Graphics2D g) {
        Color fur = new Color(176, 120, 70);
        Color light = new Color(240, 220, 190);
        // legs
        for (int x : new int[]{42, 56, 92, 104}) {
            fillOutlined(g, new RoundRectangle2D.Double(x, 82, 9, 50, 4, 4), fur.darker());
        }
        // body
        fillOutlined(g, new Ellipse2D.Double(30, 56, 88, 42), fur);
        g.setColor(light);
        g.fillOval(50, 82, 50, 12);
        // neck
        Path2D neck = new Path2D.Double();
        neck.moveTo(96, 66);
        neck.lineTo(108, 30);
        neck.lineTo(124, 34);
        neck.lineTo(116, 74);
        neck.closePath();
        fillOutlined(g, neck, fur);
        // head
        fillOutlined(g, new Ellipse2D.Double(104, 20, 34, 22), fur);
        g.setColor(Color.BLACK);
        g.fillOval(124, 25, 5, 5);
        g.fillOval(135, 30, 4, 4);
        // ear
        fillOutlined(g, new Ellipse2D.Double(100, 18, 14, 8), fur);
        // antlers
        g.setColor(new Color(110, 80, 50));
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(114, 20, 108, 4));
        g.draw(new Line2D.Double(110, 10, 100, 6));
        g.draw(new Line2D.Double(120, 20, 126, 4));
        g.draw(new Line2D.Double(124, 10, 134, 6));
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        // tail
        fillOutlined(g, new Ellipse2D.Double(24, 58, 14, 10), light);
        // spots
        g.setColor(light);
        for (int[] p : new int[][]{{50, 64}, {64, 60}, {78, 66}, {58, 72}}) {
            g.fillOval(p[0], p[1], 6, 6);
        }
    }

    private static void drawSnake(Graphics2D g) {
        Color scale = new Color(70, 150, 60);
        Color belly = new Color(200, 210, 110);
        Path2D body = new Path2D.Double();
        body.moveTo(16, 118);
        body.curveTo(40, 80, 70, 140, 92, 104);
        body.curveTo(108, 78, 96, 60, 112, 52);
        g.setStroke(new BasicStroke(22f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(OUTLINE);
        g.draw(body);
        g.setStroke(new BasicStroke(16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(scale);
        g.draw(body);
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(belly);
        g.draw(body);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        // head
        fillOutlined(g, new Ellipse2D.Double(104, 38, 32, 22), scale);
        g.setColor(Color.YELLOW);
        g.fillOval(122, 42, 7, 7);
        g.setColor(Color.BLACK);
        g.fillRect(125, 43, 2, 5);
        // tongue
        g.setColor(new Color(220, 40, 40));
        g.draw(new Line2D.Double(136, 50, 146, 50));
        g.draw(new Line2D.Double(146, 50, 149, 46));
        g.draw(new Line2D.Double(146, 50, 149, 54));
    }

    private static void drawUnknown(Graphics2D g) {
        fillOutlined(g, new Ellipse2D.Double(35, 45, 80, 80), Color.MAGENTA);
    }
}
