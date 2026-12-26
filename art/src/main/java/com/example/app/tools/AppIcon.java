package com.example.app.tools;

import com.example.app.creature.Moment;
import com.example.app.creature.Shaman;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Dev tool: draws the game's icons, the shaman down to the belt for the phone, the shaman's head for the computer:
 * {@code java -cp art/build/libs/art.jar;core/build/libs/core.jar com.example.app.tools.AppIcon android/src/main/res/drawable-nodpi/icon.png desktop-gdx}
 * A phone cuts the icon to its own shape: only the middle, a circle of 66 parts of 108, is always seen. A computer shows it as
 * it is, down to 16 pixels, where only a face can still be made out.
 */
public final class AppIcon {

    private static final int SIDE = 432, SEEN = SIDE * 66 / 108, SQUARES = 64;
    /** The computer's icons, in pixels: those of the .exe, and among them the ones the window takes. */
    private static final int[] SIDES = {16, 24, 32, 48, 64, 128, 256}, WINDOW = {16, 32, 48, 128};
    /** Where the head starts in the drawing, in parts of 128 of its side. */
    private static final int HEAD_X = 28, HEAD_Y = 0;
    /** The ground behind the shaman, as on the phone (icon_ground), and its edge. */
    private static final Color GROUND = new Color(0x1E3B2A), EDGE = new Color(0xC9A24B);

    private AppIcon() {
    }

    public static void main(String[] args) throws IOException {
        phone(new File(args[0]));
        computer(new File(args[1]));
    }

    /** The .exe's icon in the folder of desktop-gdx, and the window's among the files the game takes along. */
    private static void computer(File folder) throws IOException {
        List<byte[]> pictures = new ArrayList<>();
        for (int side : SIDES) {
            pictures.add(png(head(side)));
        }
        write(new File(folder, "icon.ico"), ico(pictures));
        for (int side : WINDOW) {
            write(new File(folder, "src/main/resources/icon/" + side + ".png"), png(head(side)));
        }
    }

    /** The shaman's head on a square with cut corners; drawn small for the small icons rather than shrunk, so that its dots stay sharp. */
    private static BufferedImage head(int side) {
        int dots = side % 32 == 0 ? 32 : side % 24 == 0 ? 24 : 16, dot = side / dots;
        BufferedImage shaman = Shaman.draw(dots * 2, Moment.STILL), icon = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = icon.createGraphics();
        int left = dots * HEAD_X / 64, top = dots * HEAD_Y / 64;
        for (int y = 0; y < dots; y++) {
            for (int x = 0; x < dots; x++) {
                int across = Math.min(x, dots - 1 - x), down = Math.min(y, dots - 1 - y);
                if (across + down == 0) {
                    continue;       // a corner
                }
                g.setColor(across == 0 || down == 0 || across + down == 2 ? EDGE : GROUND);
                g.fillRect(x * dot, y * dot, dot, dot);
                if (across > 0 && down > 0) {
                    g.setColor(new Color(shaman.getRGB(left + x, top + y), true));
                    g.fillRect(x * dot, y * dot, dot, dot);
                }
            }
        }
        g.dispose();
        return icon;
    }

    /** Windows' icon file: a list of the pictures, then the pictures, each a PNG. */
    private static byte[] ico(List<byte[]> pictures) {
        int at = 6 + 16 * pictures.size();
        ByteBuffer file = ByteBuffer.allocate(at + pictures.stream().mapToInt(p -> p.length).sum()).order(ByteOrder.LITTLE_ENDIAN);
        file.putShort((short) 0).putShort((short) 1).putShort((short) pictures.size());
        for (int i = 0; i < SIDES.length; i++) {
            byte side = (byte) SIDES[i];       // 256 is written 0
            file.put(side).put(side).putShort((short) 0).putShort((short) 1).putShort((short) 32).putInt(pictures.get(i).length).putInt(at);
            at += pictures.get(i).length;
        }
        pictures.forEach(file::put);
        return file.array();
    }

    private static void phone(File to) throws IOException {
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
        write(to, png(icon));
    }

    private static byte[] png(BufferedImage icon) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (!ImageIO.write(icon, "png", bytes)) {
            throw new IOException("no way to write a PNG here");
        }
        return bytes.toByteArray();
    }

    private static void write(File to, byte[] bytes) throws IOException {
        Files.createDirectories(to.toPath().toAbsolutePath().getParent());
        Files.write(to.toPath(), bytes);
        System.out.println(to + ": " + bytes.length + " bytes");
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
