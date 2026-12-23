package com.example.app.tools;

import com.example.app.core.Art;
import com.example.app.game.AnimalType;
import com.example.app.game.Assets;
import com.example.app.game.Behaviors;
import com.example.app.game.CampHutRenderer;
import com.example.app.game.HeroRoster;
import com.example.app.game.Merchants;
import com.example.app.game.PaintedCreature;
import com.example.app.game.SkyArt;
import com.example.app.game.Tuning;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.tile.TilePictures;
import com.example.app.tile.TileRegistry;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The game's sprite atlas, baked at build time: the sprite makers draw every picture the game can ask for (creatures at each
 * size their data gives, the shaman, the merchant birds, the phoenix, the camp hut, the tiles) and each one is stored at its
 * own pixel size: the makers draw on a small canvas and enlarge it 3 times with nearest neighbour, so the atlas keeps the small
 * canvas and the graphics card enlarges it (the same pixels, 9 times less memory). Run by desktop-gdx's {@code bakeAtlas} task:
 * {@code AtlasBake <folder>} writes {@code <folder>/atlas/sprites.txt} (one picture a line: key, page, x, y, width, height,
 * scale), {@code motions.txt} (the painted creatures), {@code tiles.txt} (how the tiles show and meet) and
 * {@code sprites<N>.png}. Facing left is the picture mirrored (checked here); the build fails on any picture
 * the atlas could not give back exactly.
 */
public final class AtlasBake {
    /** Page size of the atlas files (the game packs the pictures it uses into its own texture pages). */
    static final int PAGE = 1024;
    /** The game's tile size: creature sizes are in tiles. */
    static final int TS = 48;
    /** The shaman's size in tiles (World and BotShaman: setSize(1.6)). */
    static final double SHAMAN = 1.6;

    private record Entry(String key, BufferedImage small, int scale) {
    }

    private final List<Entry> entries = new ArrayList<>();
    private int mirrored;
    /** The painted creatures: a line a value, "id name value" (core.Motion). */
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
        bake.shaman();
        bake.sky();
        bake.tiles();
        bake.write(Path.of(args[0], "atlas"));
    }

    /** The makers' canvas for a creature of px pixels (PixelSprites.animal). */
    static int canvas(int px) {
        return Math.max(8, Math.round(px / 3f));
    }

    /** The shaman's canvas (PixelSprites.shaman). */
    static int shamanCanvas(int px) {
        return Math.max(12, Math.round(px / 3f));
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

    /** Every creature (or those of `only`) at every size its data gives: wild, tamed, hero, a splitter's copies, the panels' icons. */
    private void creatures(Set<String> only) {
        for (AnimalType t : AnimalType.values()) {
            if (only != null && !only.contains(t.id)) {
                continue;
            }
            TreeSet<Integer> unit = new TreeSet<>(), icon = new TreeSet<>();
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
            // Icons: the HUD's heroes (18 px), the bestiary (26 px at most), the hero panel (44 px)
            for (int px : new int[]{18, 25, 26, 44}) {
                icon.add(canvas(px));
            }
            TreeSet<Integer> all = new TreeSet<>(unit);
            all.addAll(icon);
            PaintedCreature painted = PaintedCreature.of(t.id);
            if (painted != null) {
                painted(t, painted, unit, all);
                continue;
            }
            for (int c : all) {
                for (int frame = 0; frame < 2; frame++) {
                    animal(t, Art.V_NORMAL, c, frame);
                    if (unit.contains(c)) {
                        animal(t, Art.V_FLASH, c, frame);
                    }
                }
            }
        }
    }

    /** A creature painted by hand: each of its pictures at each size, dot by dot, and how they follow each other. */
    private void painted(AnimalType t, PaintedCreature p, Set<Integer> unit, Set<Integer> all) {
        for (int c : all) {
            for (int i = 0; i < p.pictures; i++) {
                BufferedImage image = p.picture(i, 3 * c);
                add("a|" + t.id + "|" + Art.V_NORMAL + "|" + c + "|" + i, image, Assets.flipped(image), 1);
                if (unit.contains(c)) {
                    BufferedImage flash = Assets.flash(image);
                    add("a|" + t.id + "|" + Art.V_FLASH + "|" + c + "|" + i, flash, Assets.flipped(flash), 1);
                }
            }
        }
        p.text().forEach((k, v) -> motions.append(t.id).append(" ").append(k).append(" ").append(v).append("\n"));
    }

    private void animal(AnimalType t, int variant, int c, int frame) {
        BufferedImage right = Assets.animal(t, false, variant, 3 * c, frame);
        BufferedImage left = Assets.animal(t, true, variant, 3 * c, frame);
        if (right.getWidth() != 3 * c || right.getHeight() != 3 * c) {
            throw new IllegalStateException(t.id + " at canvas " + c + ": " + right.getWidth() + "x" + right.getHeight());
        }
        add("a|" + t.id + "|" + variant + "|" + c + "|" + frame, right, left, 3);
    }

    /** The shaman (the player and the rival shamans): walk frames and attack, flashing or not. */
    private void shaman() {
        int px = (int) Math.round(SHAMAN * TS);
        int c = shamanCanvas(px);
        String[] right = {"right1", "right2", "attack_right"}, left = {"left1", "left2", "attack_left"},
                name = {"walk0", "walk1", "attack"};
        for (int i = 0; i < right.length; i++) {
            for (boolean flash : new boolean[]{false, true}) {
                add("p|" + name[i] + "|" + c + "|" + flash, Assets.player(right[i], px, flash), Assets.player(left[i], px, flash), 3);
            }
        }
    }

    /** The merchant birds, the phoenix and the camp hut (fixed sizes). */
    private void sky() {
        for (int flock = 0; flock < Merchants.FLOCKS; flock++) {
            for (int frame = 0; frame <= Art.GLIDE; frame++) {
                add("bf|" + flock + "|" + frame, SkyArt.flying(flock, frame, false), SkyArt.flying(flock, frame, true), 0);
            }
            for (int pose = 0; pose <= SkyArt.FLAP; pose++) {
                add("bg|" + flock + "|" + pose, SkyArt.ground(flock, pose, false), SkyArt.ground(flock, pose, true), 0);
            }
        }
        for (int frame = 0; frame <= Art.PHOENIX_GLIDE; frame++) {
            add("ph|" + frame, SkyArt.phoenix(frame, false), SkyArt.phoenix(frame, true), 0);
        }
        add("hut", CampHutRenderer.image(), null, 0);
    }

    /** Every tile at the game's tile size: its looks, its movement, its borders. */
    private void tiles() {
        TilePictures pictures = new TilePictures(TS, (key, image) -> add(key, image, null, 0), tiles);
        for (int id = 1; id < TileRegistry.ALL.length; id++) {
            pictures.bake(id);
        }
    }

    /**
     * Stores a picture at its pixel size (its blocks of scale x scale equal pixels as one); scale 0: the biggest of 3 and 2
     * that gives it back exactly, else 1. Left, if given, must be the picture mirrored.
     */
    private void add(String key, BufferedImage image, BufferedImage left, int scale) {
        int w = image.getWidth(), h = image.getHeight();
        int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
        if (left != null) {
            int[] l = left.getRGB(0, 0, w, h, null, 0, w);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if (l[y * w + x] != argb[y * w + (w - 1 - x)]) {
                        throw new IllegalStateException(key + ": facing left is not the picture mirrored");
                    }
                }
            }
            mirrored++;
        }
        if (scale == 0) {
            scale = blocks(argb, w, h, 3) ? 3 : blocks(argb, w, h, 2) ? 2 : 1;
        } else if (!blocks(argb, w, h, scale)) {
            throw new IllegalStateException(key + ": not " + scale + " times a smaller picture");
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
        for (Entry e : order) {
            int w = e.small.getWidth(), h = e.small.getHeight();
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
            page.setRGB(x, y, w, h, e.small.getRGB(0, 0, w, h, null, 0, w), 0, w);
            index.append(e.key).append(' ').append(pages.size() - 1).append(' ').append(x).append(' ').append(y).append(' ')
                    .append(w).append(' ').append(h).append(' ').append(e.scale).append('\n');
            x += w + 1;
            shelf = Math.max(shelf, h);
            pixels += w * h;
        }
        try (var files = Files.list(dir)) {
            for (Path old : files.toList()) {
                Files.delete(old);
            }
        }
        for (int i = 0; i < pages.size(); i++) {
            BufferedImage p = crop ? pages.get(i).getSubimage(0, 0, PAGE, Math.max(1, used.get(i))) : pages.get(i);
            ImageIO.write(p, "png", dir.resolve("sprites" + i + ".png").toFile());
        }
        Files.writeString(dir.resolve("sprites.txt"), index, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("motions.txt"), motions, StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("tiles.txt"), tiles, StandardCharsets.UTF_8);
        System.out.printf("[ATLAS] %d pictures (%d checked mirrored), %d pixels, %d pages of %d%n",
                entries.size(), mirrored, pixels, pages.size(), PAGE);
    }
}
