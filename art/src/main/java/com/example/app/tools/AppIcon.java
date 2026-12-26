package com.example.app.tools;

import com.example.app.creature.Moment;
import com.example.app.creature.Shaman;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Dev tool: draws the picture of the phone app's icon, the shaman's head and shoulders:
 * {@code java -cp art/build/libs/art.jar;core/build/libs/core.jar com.example.app.tools.AppIcon android/src/main/res/drawable-nodpi/icon.png}
 * A phone cuts the icon to its own shape: only the middle, a circle of 66 parts of 108, is always seen.
 */
public final class AppIcon {

    private static final int SIDE = 432, SEEN = SIDE * 66 / 108, SQUARES = 64;

    private AppIcon() {
    }

    public static void main(String[] args) throws IOException {
        BufferedImage shaman = Shaman.draw(SQUARES, Moment.STILL);
        int[] box = inked(shaman);
        int part = (box[3] - box[1]) * 72 / 100;       // down to the belt
        int dot = Math.max(1, SEEN / part);
        BufferedImage icon = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = icon.createGraphics();
        int middle = (box[0] + box[2]) / 2, left = SIDE / 2 - (middle - box[0]) * dot, top = (SIDE - part * dot) / 2;
        for (int y = box[1]; y < box[3]; y++) {
            for (int x = box[0]; x < box[2]; x++) {
                g.setColor(new Color(shaman.getRGB(x, y), true));
                g.fillRect(left + (x - box[0]) * dot, top + (y - box[1]) * dot, dot, dot);
            }
        }
        g.dispose();
        File to = new File(args[0]);
        to.getAbsoluteFile().getParentFile().mkdirs();
        if (!ImageIO.write(icon, "png", to)) {
            throw new IOException("no way to write a PNG here");
        }
        System.out.println(to + ": the shaman, " + dot + " pixels a dot");
    }

    /** The first and last columns and rows that hold something: left, top, right, bottom. */
    private static int[] inked(BufferedImage p) {
        int[] box = {p.getWidth(), p.getHeight(), 0, 0};
        for (int y = 0; y < p.getHeight(); y++) {
            for (int x = 0; x < p.getWidth(); x++) {
                if (p.getRGB(x, y) >>> 24 != 0) {
                    box = new int[]{Math.min(box[0], x), Math.min(box[1], y), Math.max(box[2], x + 1), Math.max(box[3], y + 1)};
                }
            }
        }
        return box;
    }
}
