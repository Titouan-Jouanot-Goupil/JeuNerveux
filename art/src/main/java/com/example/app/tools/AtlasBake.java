package com.example.app.tools;

import com.example.app.core.Art;
import com.example.app.core.Motion;
import com.example.app.creature.Gait;
import com.example.app.creature.Moment;
import com.example.app.creature.Moves;
import com.example.app.game.AnimalType;
import com.example.app.game.Behaviors;
import com.example.app.game.CreatureArt;
import com.example.app.game.HeroRoster;
import com.example.app.game.Merchants;
import com.example.app.game.PaintedCreature;
import com.example.app.game.Tuning;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.scenery.Hut;
import com.example.app.tile.Painting;
import com.example.app.tile.TilePictures;
import com.example.app.tile.TileRegistry;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

/**
 * The game's sprite atlas, baked at build time: the sprite makers draw every picture the game can ask for (creatures at each
 * size their data gives, the shaman, the merchant birds, the phoenix, the camp hut, the tiles). A species is stored with one dot a
 * square, and the game brings it to its size on screen when it first shows it; the others are stored as they show, but for the
 * pictures made of blocks of dots (the camp hut), which the graphics card enlarges. Run by desktop-gdx's {@code bakeAtlas} task:
 * {@code AtlasBake <folder>} writes {@code <folder>/atlas/sprites.txt} (one picture a line: key, page, x, y, width, height,
 * scale), {@code motions.txt} (how the creatures move), {@code tiles.txt} (how the tiles show and meet) and
 * {@code sprites<N>.png}. Facing left is the picture mirrored, made by the game; the build
 * fails on a species that shows nothing or does not move, and on a movement with the same picture twice.
 */
public final class AtlasBake {
    /** Page size of the atlas files (the game packs the pictures it uses into its own texture pages). */
    static final int PAGE = 1024;
    /** The game's tile size: creature sizes are in tiles. */
    static final int TS = 48;
    /** The shaman's size in tiles (World and BotShaman: setSize(1.6)). */
    static final double SHAMAN = 1.6;
    /** The least time a round of the shaman's steps, left and right, takes at its usual speed, in seconds. */
    private static final double ROUND = 0.4;
    /** The camp hut's size on screen, in dots. */
    private static final int HUT_WIDE = 102, HUT_HIGH = 90;

    private record Entry(String key, BufferedImage small, int scale) {
    }

    private final List<Entry> entries = new ArrayList<>();
    /** How the creatures move: a line a value, "id name value" (core.Motion). */
    private final StringBuilder motions = new StringBuilder();
    /** How the tiles show and meet (tile.TileDress). */
    private final StringBuilder tiles = new StringBuilder();
    /** Pages cut below their last shelf (the species of a live save: small files for the running game to read). */
    private boolean crop;

    public static void main(String[] args) throws IOException {
        System.setProperty("java.awt.headless", "true");     // as the libGDX build ran the makers
        AtlasBake bake = new AtlasBake();
        if (args.length == 3 && args[0].equals("--species")) {
            // Debug mode: the running game asks for the pictures of the species whose looks a live save of creatures.csv
            // changed (-Djn.creatures=<the file>)
            bake.creatures(Set.of(args[1].split(",")));
            bake.crop = true;
            bake.write(Path.of(args[2], "atlas"));
            return;
        }
        if (args.length == 2 && args[0].equals("--tiles")) {
            // The same for the tiles (a save in the tile painter)
            bake.tiles();
            bake.crop = true;
            bake.write(Path.of(args[1], "atlas"));
            return;
        }
        bake.creatures(null);
        bake.others();
        bake.tiles();
        bake.write(Path.of(args[0], "atlas"));
    }

    /** A creature of px pixels in blocks of 3 dots: the size its pictures are named by; one drawn by code has twice as many squares. */
    static int canvas(int px) {
        return Math.max(8, Math.round(px / 3f));
    }

    private static int drawPx(AnimalType t, double sizeTiles, TreeSet<Integer> out, boolean split) {
        Unit u = new Unit(t, Unit.TEAM_WILD, TS);
        u.setSize(sizeTiles, TS);
        u.drawScale = World.drawScale(u);
        out.add(canvas(u.drawPx()));
        if (split) {
            // Behaviors: a splitter's two copies, from the splitter's own size
            drawPx(t, u.px / (double) TS * Behaviors.SPLIT_SIZE, out, false);
        }
        return u.px;
    }

    /** Every creature, or those of `only`: drawn at the same time, kept in the table's order. */
    private void creatures(Set<String> only) {
        List<AtlasBake> parts = Arrays.stream(AnimalType.values()).parallel().filter(t -> only == null || only.contains(t.id)).map(t -> {
            AtlasBake part = new AtlasBake();
            part.creature(t);
            return part;
        }).toList();
        for (AtlasBake part : parts) {
            entries.addAll(part.entries);
            motions.append(part.motions);
        }
    }

    /** A creature at every size its data gives: wild, tamed, hero, a splitter's copies, the panels' icons. */
    private void creature(AnimalType t) {
        TreeSet<Integer> unit = units(t), all = new TreeSet<>(unit);
        // Icons: the HUD's heroes (18 px), the bestiary (26 px at most), the hero panel (44 px)
        for (int px : new int[]{18, 25, 26, 44}) {
            all.add(canvas(px));
        }
        PaintedCreature painted = PaintedCreature.of(t.id);
        if (painted != null) {
            painted(t, painted, all);
            return;
        }
        Moves moves = CreatureArt.moves(t);
        firm(t.id, moves);
        for (int c : all) {
            // The panels' icons stay still
            moving("a|" + t.id + "|" + c, unit.contains(c) ? moves.pictures() : List.of(Moment.STILL), at -> CreatureArt.draw(t, 2 * c, at));
        }
        motion(t.id, moves.text());
    }

    /** The sizes a creature has in the world. */
    private static TreeSet<Integer> units(AnimalType t) {
        TreeSet<Integer> unit = new TreeSet<>();
        boolean split = Behaviors.kindOf(t) == Behaviors.SPLITTER;
        double tamedRatio = t.tamedSize() / t.size;
        // The tuned size and creatures.csv's (a game folder's tuning.csv may differ from the build's)
        for (double s : new double[]{t.size, t.size / Tuning.mul(t, Tuning.SIZE)}) {
            drawPx(t, s, unit, split);
            drawPx(t, s * tamedRatio, unit, split);
            drawPx(t, s * tamedRatio * HeroRoster.SIZE_MUL, unit, split);
            if (Behaviors.kindOf(t) == Behaviors.PHOENIX) {
                unit.add(canvas((int) (s * TS)));     // PhoenixRenderer: perched, not a unit
            }
        }
        return unit;
    }

    /** A foot on the ground must go back under the body as far as the body goes forward: refused when it slides. */
    private static void firm(String id, Moves moves) {
        double stride = new Motion(moves.text()).stride;
        List<Moment> round = moves.pictures().stream().filter(m -> m.act() == Moment.Act.GOING).toList();
        for (int i = 1; i < round.size(); i++) {
            Gait g = round.get(i).gait();
            double from = round.get(i - 1).turn(), to = round.get(i).turn();
            for (int leg = 0; leg < 4; leg++) {
                double back = g.foot(leg, from) - g.foot(leg, to);
                if (g.down(leg, from) && g.down(leg, to) && Math.abs(back - (to - from) * stride) > 0.002) {
                    throw new IllegalStateException(id + ": foot " + leg + " slides at picture " + i + " of its steps");
                }
            }
        }
    }

    /** The shaman is looked at all the time: refused when its feet go faster than those of someone who runs at its speed. */
    private static void unhurried(Moves shaman) {
        double round = new Motion(shaman.text()).seconds(Motion.State.WALK);
        if (round < ROUND) {
            throw new IllegalStateException(String.format(Locale.ROOT, "shaman: a round of its steps in %.2f s, too quick for its speed", round));
        }
    }

    /** How the pictures of a creature follow each other. */
    private void motion(String id, Map<String, String> text) {
        text.forEach((k, v) -> motions.append(id).append(" ").append(k).append(" ").append(v).append("\n"));
    }

    /** What a creature drawn by code shows, refused when it shows nothing or when a picture is the same as the one before: it would seem to stop. */
    private void moving(String name, List<Moment> moments, Function<Moment, BufferedImage> drawing) {
        IntBuffer before = null;
        for (int i = 0; i < moments.size(); i++) {
            BufferedImage image = drawing.apply(moments.get(i));
            IntBuffer dots = dots(image);
            long painted = Arrays.stream(dots.array()).filter(argb -> argb >>> 24 == 255).count();
            if (painted < dots.capacity() / 12) {
                throw new IllegalStateException(name + "|" + i + ": " + painted + " dots painted");
            }
            if (dots.equals(before) && moments.get(i).act() == moments.get(i - 1).act()) {
                throw new IllegalStateException(name + "|" + i + ": the same picture as the one before it");
            }
            before = dots;
            add(name + "|" + i, image, 1);
        }
    }

    /** A picture's dots, equal to those of the same picture. */
    private static IntBuffer dots(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        return IntBuffer.wrap(image.getRGB(0, 0, w, h, null, 0, w));
    }

    /** A creature painted by hand: each of its pictures at each size, dot by dot, and how they follow each other. */
    private void painted(AnimalType t, PaintedCreature p, Set<Integer> all) {
        for (int c : all) {
            for (int i = 0; i < p.pictures; i++) {
                add("a|" + t.id + "|" + c + "|" + i, p.picture(i, 3 * c), 1);
            }
        }
        motion(t.id, p.text());
    }

    /** The shaman (the player and the rivals), the merchant birds, the phoenix and the camp hut: one size each. */
    private void others() {
        int c = canvas((int) Math.round(SHAMAN * TS));
        Moves shaman = CreatureArt.shamanMoves(3 * c);
        firm("shaman", shaman);
        unhurried(shaman);
        moving("p|" + c, shaman.pictures(), at -> CreatureArt.shaman(at, 3 * c));
        motion("shaman", shaman.text());
        for (int f = 0; f < Merchants.FLOCKS; f++) {
            int flock = f;
            moving(Art.GLIDE + 1, i -> "bf|" + flock + "|" + i, i -> CreatureArt.flying(flock, i));
            moving(Merchants.FLAP + 1, i -> "bg|" + flock + "|" + i, i -> CreatureArt.ground(flock, i));
        }
        moving(Art.PHOENIX_GLIDE + 1, i -> "ph|" + i, CreatureArt::phoenix);
        add("hut", Painting.sized(Hut.draw(), HUT_WIDE).getSubimage(0, HUT_WIDE - HUT_HIGH, HUT_WIDE, HUT_HIGH), 0);
    }

    /** The pictures of one movement, refused when two of them are the same: it would seem to stop. */
    private void moving(int count, IntFunction<String> key, IntFunction<BufferedImage> picture) {
        Set<IntBuffer> seen = new HashSet<>();
        for (int i = 0; i < count; i++) {
            BufferedImage image = picture.apply(i);
            if (!seen.add(dots(image))) {
                throw new IllegalStateException(key.apply(i) + ": the same picture as one before it");
            }
            add(key.apply(i), image, 1);
        }
    }

    /** Every tile at the game's tile size: its looks, its movement, its borders. */
    private void tiles() {
        TilePictures pictures = new TilePictures(TS, (key, image) -> add(key, image, 0), tiles);
        for (int id = 1; id < TileRegistry.ALL.length; id++) {
            pictures.bake(id);
        }
    }

    /**
     * Stores a picture at its pixel size (its blocks of scale x scale equal pixels as one); scale 0: the biggest of 3 and 2
     * that gives it back exactly, else 1.
     */
    private void add(String key, BufferedImage image, int scale) {
        int w = image.getWidth(), h = image.getHeight();
        int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
        if (scale == 0) {
            scale = blocks(argb, w, h, 3) ? 3 : blocks(argb, w, h, 2) ? 2 : 1;
        }
        BufferedImage small = new BufferedImage(w / scale, h / scale, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < small.getHeight(); y++) {
            for (int x = 0; x < small.getWidth(); x++) {
                small.setRGB(x, y, argb[y * scale * w + x * scale]);
            }
        }
        entries.add(new Entry(key, small, scale));
    }

    /** Whether the picture is made of k x k blocks of one colour each. */
    private static boolean blocks(int[] argb, int w, int h, int k) {
        if (w % k != 0 || h % k != 0) {
            return false;
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (argb[y * w + x] != argb[(y - y % k) * w + (x - x % k)]) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void page(BufferedImage page, Path file) {
        try {
            ImageIO.write(page, "png", file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Pages of PAGE x PAGE, pictures on shelves (tallest first), and the index. */
    private void write(Path dir) throws IOException {
        Files.createDirectories(dir);
        List<Entry> order = new ArrayList<>(entries);
        order.sort(Comparator.comparingInt((Entry e) -> -e.small.getHeight()).thenComparing(Entry::key));
        List<BufferedImage> pages = new ArrayList<>();
        List<Integer> used = new ArrayList<>();
        StringBuilder index = new StringBuilder("# key page x y width height scale (AtlasBake, 5.2.4)\n");
        BufferedImage page = null;
        int x = 0, y = 0, shelf = 0, pixels = 0;
        Map<IntBuffer, String> placed = new HashMap<>();
        for (Entry e : order) {
            int w = e.small.getWidth(), h = e.small.getHeight();
            IntBuffer dots = dots(e.small);
            String same = placed.get(dots);
            if (same != null && same.contains(" " + w + " " + h + " ")) {
                index.append(e.key).append(same);     // kept once
                continue;
            }
            if (page != null && x + w > PAGE) {
                y += shelf + 1;
                x = 0;
                shelf = 0;
            }
            if (page == null || y + h > PAGE) {
                page = new BufferedImage(PAGE, PAGE, BufferedImage.TYPE_INT_ARGB);
                pages.add(page);
                used.add(0);
                x = 0;
                y = 0;
                shelf = 0;
            }
            used.set(pages.size() - 1, Math.max(used.getLast(), y + h));
            page.setRGB(x, y, w, h, dots.array(), 0, w);
            String place = " " + (pages.size() - 1) + " " + x + " " + y + " " + w + " " + h + " " + e.scale + "\n";
            placed.put(dots, place);
            index.append(e.key).append(place);
            x += w + 1;
            shelf = Math.max(shelf, h);
            pixels += w * h;
        }
        try (var files = Files.list(dir)) {
            for (Path old : files.toList()) {
                Files.delete(old);
            }
        }
        IntStream.range(0, pages.size()).parallel().forEach(i -> page(crop ? pages.get(i).getSubimage(0, 0, PAGE, Math.max(1, used.get(i))) : pages.get(i),
                dir.resolve("sprites" + i + ".png")));
        Files.writeString(dir.resolve("sprites.txt"), index, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("motions.txt"), motions, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("tiles.txt"), tiles, StandardCharsets.UTF_8);
        System.out.printf("[ATLAS] %d pictures, %d pixels, %d pages of %d%n",
                entries.size(), pixels, pages.size(), PAGE);
    }
}
