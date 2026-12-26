package com.example.app.tile;

import com.example.app.scenery.Ground;
import com.example.app.scenery.Scenery;
import com.example.app.utils.FileUtils;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * The tiles' pictures (src/main/resources/tiles), for the atlas: each tile as drawn by code or painted by hand ({@code painted}),
 * and where two grounds meet its border over a lower one ({@code edges}, {@code <tile>} over any ground, {@code <tile>+<other>}
 * over that one) and what a ground shows along those that cover it ({@code shores}). A border is one picture of 4 x 4 tiles that
 * holds each way four tiles can meet once, as the tile painter makes it: see-through is the ground beside, three colours are the
 * tile's own picture. Trees and rocks have larger pictures of their own ({@link Scenery}), and so has what lies about on the grounds
 * ({@link Ground}).
 */
public final class TilePictures {

    private static final int SIDE = 4, OWN = 0xFFFF00FF, OWN_DARKER = 0xFFC000C0, OWN_LIGHTER = 0xFFFF80FF;
    /** The tiles of a border's picture that are the tile itself (the tile painter's own map). */
    private static final String MAP = "..#." + "###." + ".###" + ".#..";
    private static final double SHADE = 0.22;
    /** What one walks along: its border waves no more on one side than on the other, straight on or slanted. */
    private static final Set<String> PATHS = Set.of("road", "gravel");

    /** The corners where a border goes straight on: a bit for each quarter that is the tile itself. */
    private static final int ABOVE = 3, LEFT = 5, RIGHT = 10, BELOW = 12, WHOLE = 15;
    /** The corners that are each other turned: straight on; one quarter, then all but one, which make a slanted border by turns. */
    private static final List<List<Integer>> TURNED = List.of(List.of(ABOVE, LEFT, RIGHT, BELOW), List.of(1, 2, 4, 8), List.of(14, 13, 11, 7));

    /** One look of a tile or of a border: its pictures in turn. */
    private record Strip(List<BufferedImage> frames, double speed, int share) {
    }

    private final int size;
    private final BiConsumer<String, BufferedImage> add;
    private final StringBuilder text;

    /**
     * @param size a tile's dots on screen
     * @param add  takes each picture with its key in the atlas
     * @param text gets the lines of {@link TileDress}
     */
    public TilePictures(int size, BiConsumer<String, BufferedImage> add, StringBuilder text) {
        this.size = size;
        this.add = add;
        this.text = text;
    }

    /** Every picture of a tile. */
    public void bake(int id) {
        String name = TileRegistry.ALL[id].file();
        List<Strip> looks = looks(id, name);
        for (int look = 0; look < looks.size(); look++) {
            say("tile " + id, looks.get(look), 1);
            for (int f = 0; f < looks.get(look).frames.size(); f++) {
                add.accept("t|" + id + "|" + look + "|" + f, looks.get(look).frames.get(f));
            }
        }
        int height = TileFile.GAME.height(name);
        if (height < 0) {
            standing(id, name);
            return;
        }
        text.append("height ").append(id).append(' ').append(height).append('\n');
        litter(id, name);
        List<BufferedImage> own = looks.getFirst().frames;
        for (int f = 0; f < own.size(); f++) {
            add.accept("m|" + id + "|" + f, middle(own.get(f)));
        }
        if (overAnother(height)) {
            border("edge " + id + " " + TileDress.ANY, "e|" + id + "|" + TileDress.ANY, Painting.of("tiles/edges", name), own, false);
        }
        for (int other = 1; other < TileRegistry.ALL.length; other++) {
            String beside = TileRegistry.ALL[other].file();
            Painting painted = Painting.of("tiles/edges", name + "+" + beside);
            boolean calm = painted == null && alongPath(name, beside);
            border("edge " + id + " " + other, "e|" + id + "|" + other, calm ? Painting.of("tiles/edges", name) : painted, own, calm);
        }
        border("shore " + id, "s|" + id, Painting.of("tiles/shores", name), own, false);
    }

    /** Does this ground cover a path, or this path a ground? Not one with a shore, which follows the waves of what covers it. */
    private static boolean alongPath(String name, String beside) {
        int under = TileFile.GAME.height(beside);
        return (PATHS.contains(name) || PATHS.contains(beside)) && under >= 0 && under < TileFile.GAME.height(name) && Painting.of("tiles/shores", beside) == null;
    }

    /** A tree or a rock nobody painted: the pictures {@link Groves} lays. A painted one stays in its square, as painted. */
    private void standing(int id, String name) {
        Scenery kind = Scenery.of(name);
        if (kind == null || Painting.of("tiles/painted", name) != null) {
            return;
        }
        text.append("stand ").append(id).append(' ').append(kind.family).append(' ').append(Scenery.LOOKS).append('\n');
        int side = (int) Math.round(Groves.SIDE * size);
        add.accept(key(id, Groves.Part.SHADE, 0), kind.shade(side));
        for (int look = 0; look < Scenery.LOOKS; look++) {
            add.accept(key(id, Groves.Part.AMID, look), Painting.sized(kind.picture(look, true), side));
            add.accept(key(id, Groves.Part.WHOLE, look), Painting.sized(kind.picture(look, false), side));
        }
    }

    /** What lies about on a ground nobody painted: the patches {@link Strewn} lays. A painted one shows as painted. */
    private void litter(int id, String name) {
        Ground kind = Ground.of(name);
        if (kind == null || kind.share == 0 || Painting.of("tiles/painted", name) != null) {
            return;
        }
        text.append("litter ").append(id).append(' ').append(Ground.PATCHES).append(' ').append(kind.share).append('\n');
        for (int look = 0; look < Ground.PATCHES; look++) {
            add.accept("l|" + id + "|" + look, Painting.sized(kind.patch(look), (int) Math.round(Strewn.SIDE * size)));
        }
    }

    private static String key(int id, Groves.Part part, int look) {
        return "g|" + id + "|" + part.ordinal() + "|" + look;
    }

    /** Is there a lower ground? The lowest one never spreads, whatever border it has. */
    private static boolean overAnother(int height) {
        for (int id = 1; id < TileRegistry.ALL.length; id++) {
            int other = TileFile.GAME.height(TileRegistry.ALL[id].file());
            if (other >= 0 && other < height) {
                return true;
            }
        }
        return false;
    }

    private void say(String what, Strip s, int own) {
        text.append(what).append(' ').append(s.frames.size()).append(' ').append(s.speed).append(' ').append(s.share).append(' ')
                .append(own).append('\n');
    }

    /** A tile's looks: those painted, else those drawn by code. */
    private List<Strip> looks(int id, String name) {
        Painting painted = Painting.of("tiles/painted", name), p = painted != null ? painted : Painting.of("tiles", name);
        if (p == null) {
            return List.of(new Strip(List.of(drawn(id)), 1, 100));
        }
        return strips(p).stream().map(s -> new Strip(s.frames.stream().map(i -> Painting.sized(i, size)).toList(), s.speed, s.share)).toList();
    }

    /** The strips of a painting that hold a picture: "look1", "look2"... The first takes the share the others leave. */
    private static List<Strip> strips(Painting p) {
        List<Strip> out = new ArrayList<>();
        int count = (int) p.text().keySet().stream().filter(k -> k.matches("look\\d")).count(), left = 100;
        for (Map.Entry<String, String> line : p.text().entrySet()) {
            if (!line.getKey().matches("look\\d")) {
                continue;
            }
            String[] f = line.getValue().split("\\s+");
            int first = Integer.parseInt(f[0]), n = Integer.parseInt(f[1]);
            p.holding(first + n);
            List<BufferedImage> frames = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                frames.add(p.picture(first + i));
            }
            int share = Integer.parseInt(p.text().getOrDefault("share." + line.getKey(), String.valueOf(100 / count)));
            left -= out.isEmpty() ? 0 : share;
            out.add(new Strip(frames, Double.parseDouble(f[2]), share));
        }
        if (out.isEmpty()) {
            throw new IllegalStateException("a tile's painting without a look");
        }
        out.set(0, new Strip(out.getFirst().frames, out.getFirst().speed, Math.max(0, left)));
        return out;
    }

    /** A picture without a text beside it, at the tile's size (a square of its colour when its file is missing). */
    private BufferedImage drawn(int id) {
        TileRegistry.Def def = TileRegistry.ALL[id];
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try (InputStream is = FileUtils.loadFile("tiles", def.file() + ".png")) {
            g.drawImage(ImageIO.read(is), 0, 0, size, size, null);
        } catch (IOException e) {
            g.setColor(new Color(def.overview()));
            g.fillRect(0, 0, size, size);
        }
        g.dispose();
        return out;
    }

    /** The tile between four of its own: its picture moved by half a tile, both ways. */
    private BufferedImage middle(BufferedImage own) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < size * size; i++) {
            out.setRGB(i % size, i / size, own.getRGB((i % size + size / 2) % size, (i / size + size / 2) % size));
        }
        return out;
    }

    /** The 14 corners of a border where the tile meets another, for each of its looks, its frames and those of the tile itself; calm: along a path. */
    private void border(String what, String key, Painting p, List<BufferedImage> own, boolean calm) {
        if (p == null) {
            return;
        }
        List<Strip> looks = strips(p);
        for (int look = 0; look < looks.size(); look++) {
            int owns = looks.get(look).frames.stream().anyMatch(TilePictures::showsTile) ? own.size() : 1;
            say(what, looks.get(look), owns);
            for (int f = 0; f < looks.get(look).frames.size(); f++) {
                for (int o = 0; o < owns; o++) {
                    for (int around = 1; around < 15; around++) {
                        add.accept(key + "|" + look + "|" + f + "|" + o + "|" + around, corner(looks.get(look).frames.get(f), own.get(o), around, calm));
                    }
                }
            }
        }
    }

    private static boolean showsTile(BufferedImage sheet) {
        for (int i = 0; i < sheet.getWidth() * sheet.getHeight(); i++) {
            int argb = sheet.getRGB(i % sheet.getWidth(), i / sheet.getWidth());
            if (argb == OWN || argb == OWN_DARKER || argb == OWN_LIGHTER) {
                return true;
            }
        }
        return false;
    }

    /**
     * One corner cut out of the border's picture, from the middle of a tile to the middle of the next. A calm one takes the line of the corner
     * that waves least among those that are this one turned: they all cross from tile to tile at the same place.
     */
    private BufferedImage corner(BufferedImage sheet, BufferedImage own, int around, boolean calm) {
        int fine = 2 * size;
        int line = calm ? calmest(sheet, around) : around;
        BufferedImage out = new BufferedImage(fine, fine, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < fine; y++) {
            for (int x = 0; x < fine; x++) {
                int[] at = turned(around, line, new int[]{x, y}, fine);
                int argb = square(sheet, line, at[0], at[1]);
                if (argb == OWN || argb == OWN_DARKER || argb == OWN_LIGHTER) {
                    int o = own.getRGB((x / 2 + size / 2) % size, (y / 2 + size / 2) % size);
                    argb = argb == OWN ? o : argb == OWN_DARKER ? mix(o, 0, SHADE) : mix(o, 255, SHADE);
                }
                out.setRGB(x, y, argb);
            }
        }
        return Painting.sized(out, size);
    }

    private int calmest(BufferedImage sheet, int around) {
        return TURNED.stream().filter(alike -> alike.contains(around)).findFirst()
                .map(alike -> alike.stream().min(Comparator.comparingInt(side -> waves(sheet, side))).orElseThrow()).orElse(around);
    }

    /** Where a place of one corner lies in another that is the same one turned. */
    private static int[] turned(int around, int line, int[] at, int fine) {
        if (around == line) {
            return at;
        }
        if (Integer.bitCount(around) == 2) {
            return fromGround(line, fromGround(around, at, fine), fine);
        }
        int across = lone(around) ^ lone(line);
        return new int[]{(across & 1) == 0 ? at[0] : fine - 1 - at[0], (across & 2) == 0 ? at[1] : fine - 1 - at[1]};
    }

    /** The quarter that is not like the three others. */
    private static int lone(int around) {
        return Integer.numberOfTrailingZeros(Integer.bitCount(around) == 1 ? around : WHOLE - around);
    }

    /**
     * How far from the ground's own side of a straight corner, and how far along it; and from these two back to a place of it. Opposite sides are
     * each other turned half round, so that a path keeps its width.
     */
    private static int[] fromGround(int around, int[] at, int fine) {
        int[] turned = around == LEFT || around == ABOVE ? at : new int[]{fine - 1 - at[0], fine - 1 - at[1]};
        return around == LEFT || around == RIGHT ? turned : new int[]{turned[1], turned[0]};
    }

    /** What the border's picture has there, in the corner where the tile lies so; x and y in half dots. */
    private int square(BufferedImage sheet, int around, int x, int y) {
        int at = 0, fine = 2 * size;
        while (around(at % SIDE, at / SIDE) != around) {
            at++;
        }
        double k = sheet.getWidth() / (double) (SIDE * fine);
        return sheet.getRGB((int) ((x + at % SIDE * fine + size + 0.5) * k) % sheet.getWidth(), (int) ((y + at / SIDE * fine + size + 0.5) * k) % sheet.getHeight());
    }

    /** How far a border strays from the line without waves: how much of the corner is on the wrong side of it. */
    private int waves(BufferedImage sheet, int around) {
        int astray = 0;
        for (int i = 0; i < 4 * size * size; i++) {
            int x = i % (2 * size), y = i / (2 * size);
            astray += within(around, x, y) == (square(sheet, around, x, y) >>> 24 == 0) ? 1 : 0;
        }
        return astray;
    }

    /** Would the tile be there without waves? A quarter alone is cut off from the middle of one side to the middle of the next. */
    private boolean within(int around, int x, int y) {
        if (Integer.bitCount(around) == 2) {
            return (around >> (y / size * 2 + x / size) & 1) == 1;
        }
        int last = 2 * size - 1, lone = lone(around), far = ((lone & 1) == 0 ? x : last - x) + ((lone & 2) == 0 ? y : last - y);
        return far < size == (Integer.bitCount(around) == 1);
    }

    private static int mix(int argb, int to, double by) {
        int out = argb & 0xFF000000;
        for (int b = 0; b < 24; b += 8) {
            int c = argb >> b & 255;
            out |= (int) Math.round(c + (to - c) * by) << b;
        }
        return out;
    }

    private static int around(int col, int row) {
        int out = 0;
        for (int i = 0; i < 4; i++) {
            out |= MAP.charAt((row + i / 2) % SIDE * SIDE + (col + i % 2) % SIDE) == '#' ? 1 << i : 0;
        }
        return out;
    }
}
