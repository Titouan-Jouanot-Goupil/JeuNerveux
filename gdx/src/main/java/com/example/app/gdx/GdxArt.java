package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.LongMap;
import com.example.app.core.Art;
import com.example.app.core.Motion;
import com.example.app.core.Pixels;
import com.example.app.core.Sprite;
import com.example.app.game.AnimalType;
import com.example.app.game.Building;
import com.example.app.game.Person;
import com.example.app.tile.Groves;
import com.example.app.tile.TileDress;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * The world's sprites on libGDX, from the sprite atlas baked at build time (tools.AtlasBake): each picture is copied on first use
 * into the texture pages, a species at its size on screen, one made of blocks of dots enlarged by the graphics card; facing left is the same region mirrored, the white flash of a hit is made from the picture. Nothing is drawn at run
 * time. A creature size the atlas lacks (the Tune tab's) comes from its nearest baked size.
 */
final class GdxArt implements Art {
    /** A picture of the atlas: its file page, place and size there, and how many times it is enlarged. */
    private record Entry(int page, int x, int y, int w, int h, int scale) {
    }

    private final GdxPages pages;
    private final Map<String, Entry> atlas = new HashMap<>();
    /** The atlas pages; a live re-bake of some species' looks adds its own (debug mode). */
    private final List<Pixmap> files = new ArrayList<>();
    private int placed;
    /** Creatures: per species and canvas (made when first drawn), by frame, flash and facing. */
    private final Map<AnimalType, Sprite[][]> animals = new IdentityHashMap<>();
    /** How the pictures of each species, and of the {@link #SHAMAN}, follow each other. */
    private final Map<String, Motion> motions = new HashMap<>();
    private static final int CANVASES = 256;
    private static final String SHAMAN = "shaman";
    private final Map<Integer, Sprite[]> shamans = new HashMap<>();
    private final Sprite[][][] flying = new Sprite[4][Art.GLIDE + 1][2], ground = new Sprite[4][4][2];
    private final Sprite[][] phoenix = new Sprite[Art.PHOENIX_GLIDE + 1][2];
    private Sprite hut;
    private final Sprite[][][] people = new Sprite[Person.values().length][VILLAGER_POSES + VILLAGER_STEPS][];
    private final Map<Building, Sprite> buildings = new EnumMap<>(Building.class);
    private final Map<Person, Sprite> portraits = new EnumMap<>(Person.class);
    /** How the tiles show and meet, and their pictures by {@link #tileName}. */
    private TileDress dress;
    private final LongMap<TextureRegion> tiles = new LongMap<>();
    private final Set<String> missed = new HashSet<>();
    // Pictures of pixels (the minimap's): opaque or not, and the big ones in their own texture
    private final Map<Sprite, Boolean> opaque = new IdentityHashMap<>();
    private final Map<Sprite, Texture> own = new IdentityHashMap<>();
    /** Pictures this size or smaller go into the pages. */
    private static final int SMALL = 256;

    GdxArt(GdxPages pages) {
        this.pages = pages;
        int count = entries(Gdx.files.classpath("atlas/sprites.txt").readString("UTF-8"), atlas);
        motions(Gdx.files.classpath("atlas/motions.txt").readString("UTF-8"), motions);
        // The atlas files are read now, all at once, so no frame of the game waits for one
        files.addAll(IntStream.range(0, count).parallel().mapToObj(i -> new Pixmap(Gdx.files.classpath("atlas/sprites" + i + ".png"))).toList());
        dress = new TileDress(Gdx.files.classpath("atlas/tiles.txt").readString("UTF-8"));
    }

    /** The index of an atlas: a picture a line. Gives how many page files it names. */
    private static int entries(String index, Map<String, Entry> into) {
        int count = 0;
        for (String line : index.split("\n")) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] f = line.trim().split(" ");
            Entry e = new Entry(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]),
                    Integer.parseInt(f[5]), Integer.parseInt(f[6]));
            into.put(f[0], e);
            count = Math.max(count, e.page + 1);
        }
        return count;
    }

    /** How the creatures move, by species: a line a value, "id name value". */
    private static void motions(String text, Map<String, Motion> into) {
        Map<String, Map<String, String>> values = new HashMap<>();
        for (String line : text.split("\n")) {
            String[] f = line.trim().split(" ", 3);
            if (f.length == 3) {
                values.computeIfAbsent(f[0], k -> new HashMap<>()).put(f[1], f[2]);
            }
        }
        values.forEach((id, v) -> into.put(id, new Motion(v)));
    }

    /** Pictures of some species, or of the tiles, baked again (a live save), read off the game thread; the tiles' text or an empty one. */
    private record Loaded(Map<String, Entry> entries, Map<String, Motion> motions, String tiles, List<Pixmap> files) {
    }

    @Override
    public Object loadSpecies(Path dir) throws IOException {
        Map<String, Entry> entries = new HashMap<>();
        int count = entries(Files.readString(dir.resolve("sprites.txt"), StandardCharsets.UTF_8), entries);
        Map<String, Motion> moves = new HashMap<>();
        motions(Files.readString(dir.resolve("motions.txt"), StandardCharsets.UTF_8), moves);
        List<Pixmap> read = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            // Decoding a picture touches no graphics card: done here, not between two frames
            read.add(new Pixmap(new FileHandle(dir.resolve("sprites" + i + ".png").toFile())));
        }
        return new Loaded(entries, moves, Files.readString(dir.resolve("tiles.txt"), StandardCharsets.UTF_8), read);
    }

    @Override
    public void useSpecies(Object loaded, Collection<AnimalType> types) {
        Loaded l = (Loaded) loaded;
        int first = files.size();
        files.addAll(l.files);
        for (AnimalType t : types) {
            String prefix = "a|" + t.id + "|";
            atlas.keySet().removeIf(k -> k.startsWith(prefix));
            missed.removeIf(k -> k.startsWith(prefix));
            animals.remove(t);     // its sprites are made again from the new pictures when next drawn
            motions.remove(t.id);
        }
        for (Map.Entry<String, Entry> me : l.entries.entrySet()) {
            Entry e = me.getValue();
            atlas.put(me.getKey(), new Entry(first + e.page, e.x, e.y, e.w, e.h, e.scale));
        }
        motions.putAll(l.motions);
        if (!l.tiles.isEmpty()) {
            dress = new TileDress(l.tiles);
            redrawTiles();
        }
        freeOldFiles();
    }

    /** Files no picture is read from any more, all baked again since: save after save takes no more memory. */
    private void freeOldFiles() {
        Set<Integer> read = new HashSet<>();
        for (Entry e : atlas.values()) {
            read.add(e.page);
        }
        for (int i = 0; i < files.size(); i++) {
            if (files.get(i) != null && !read.contains(i)) {
                files.get(i).dispose();
                files.set(i, null);
            }
        }
    }

    /** The tiles in use take their new pictures where they are in the texture pages, so save after save takes no more memory. */
    private void redrawTiles() {
        LongMap.Entries<TextureRegion> all = new LongMap.Entries<>(tiles);
        while (all.hasNext()) {
            LongMap.Entry<TextureRegion> t = all.next();
            Entry e = atlas.get(tileName(t.key));
            TextureRegion r = t.value;
            if (e != null && Math.abs(r.getRegionWidth()) == e.w && Math.abs(r.getRegionHeight()) == e.h) {
                Pixmap pm = pixmap(e);
                Texture page = r.getTexture();
                int x = Math.round(Math.min(r.getU(), r.getU2()) * page.getWidth()), y = Math.round(Math.min(r.getV(), r.getV2()) * page.getHeight());
                page.draw(pm, x, y);
                pm.dispose();
            } else {
                all.remove();
            }
        }
    }

    /** A creature of px pixels in blocks of 3 dots: the size its pictures are named by (AtlasBake.canvas). */
    static int canvas(int px) {
        return Math.max(8, Math.round(px / 3f));
    }

    /** The picture of an atlas file, alone. */
    private Pixmap pixmap(Entry e) {
        Pixmap pm = new Pixmap(e.w, e.h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        pm.drawPixmap(files.get(e.page), 0, 0, e.x, e.y, e.w, e.h);
        return pm;
    }

    /** The same as colours, to change them. */
    private Pixels pixels(Entry e) {
        Pixmap pm = pixmap(e);
        ByteBuffer rgba = pm.getPixels();
        Pixels p = new Pixels(e.w, e.h);
        for (int i = 0; i < p.rgb.length; i++) {
            p.rgb[i] = Integer.rotateRight(rgba.getInt(4 * i), 8);
        }
        pm.dispose();
        return p;
    }

    private TextureRegion region(Entry e) {
        return region(pixmap(e));
    }

    /** A picture placed in the texture pages, flipped for the view's downward y. */
    private TextureRegion region(Pixmap pm) {
        TextureRegion r = pages.add(pm);
        pm.dispose();
        placed++;
        return r;
    }

    /** A picture facing right and left, w x h on screen. */
    private Sprite[] pair(TextureRegion right, int w, int h) {
        TextureRegion left = new TextureRegion(right);
        left.flip(true, false);
        return new Sprite[]{new Sprite(w, h, right), new Sprite(w, h, left)};
    }

    private Sprite[] pair(String key, boolean flash) {
        Entry e = atlas.get(key);
        if (e == null) {
            throw new IllegalStateException("not in the sprite atlas: " + key);
        }
        return pair(flash ? region(pixels(e).flash()) : region(e), e.w * e.scale, e.h * e.scale);
    }

    private TextureRegion region(Pixels p) {
        return region(GdxPages.pixmap(p, 0, 0, p.width, p.height, false));
    }

    int count() {
        return placed;
    }

    @Override
    public Motion motion(AnimalType type) {
        return motions.get(type.id);
    }

    @Override
    public Sprite animal(AnimalType type, boolean left, int variant, int px, int frame) {
        boolean flash = variant == V_FLASH;
        int c = canvas(px), frames = motion(type).pictures;
        if (c >= CANVASES || frame < 0 || frame >= frames) {
            return make(type, c, frame, flash)[left ? 1 : 0];
        }
        Sprite[][] sizes = animals.get(type);
        if (sizes == null) {
            sizes = new Sprite[CANVASES][];
            animals.put(type, sizes);
        }
        Sprite[] all = sizes[c];
        if (all == null) {
            all = new Sprite[frames * 4];
            sizes[c] = all;
        }
        int i = (frame * 2 + (flash ? 1 : 0)) * 2;
        if (all[i] == null) {
            Sprite[] p = make(type, c, frame, flash);
            all[i] = p[0];
            all[i + 1] = p[1];
        }
        return all[i + (left ? 1 : 0)];
    }

    private Sprite[] make(AnimalType type, int c, int frame, boolean flash) {
        String key = key(type, c, frame);
        Entry e = atlas.get(key);
        if (e == null) {
            // Not baked (a size from the Tune tab): the nearest baked canvas, enlarged or shrunk to this size
            for (int d = 1; e == null && d < CANVASES; d++) {
                e = atlas.getOrDefault(key(type, c - d, frame), atlas.get(key(type, c + d, frame)));
            }
            if (e == null) {
                throw new IllegalStateException("not in the sprite atlas: " + key);
            }
            if (missed.add(key)) {
                System.out.println("[ART] not in the atlas: " + key + ", drawn from canvas " + e.w);
            }
        }
        Pixels p = pixels(e).sized(3 * c);
        return pair(region(flash ? p.flash() : p), 3 * c, 3 * c);
    }

    private static String key(AnimalType type, int c, int frame) {
        return "a|" + type.id + "|" + c + "|" + frame;
    }

    @Override
    public Motion shamanMotion() {
        return motions.get(SHAMAN);
    }

    @Override
    public Sprite shaman(boolean left, int variant, int px, int frame) {
        boolean flash = variant == V_FLASH;
        int c = canvas(px);
        Sprite[] all = shamans.computeIfAbsent(c, k -> new Sprite[shamanMotion().pictures * 4]);
        int i = (frame * 2 + (flash ? 1 : 0)) * 2;
        if (all[i] == null) {
            Sprite[] p = pair("p|" + c + "|" + frame, flash);
            all[i] = p[0];
            all[i + 1] = p[1];
        }
        return all[i + (left ? 1 : 0)];
    }

    @Override
    public Sprite birdFlying(int flock, int frame, boolean left) {
        Sprite[] p = flying[flock][frame];
        if (p[0] == null) {
            Sprite[] made = pair("bf|" + flock + "|" + frame, false);
            p[0] = made[0];
            p[1] = made[1];
        }
        return p[left ? 1 : 0];
    }

    @Override
    public Sprite birdGround(int flock, int pose, boolean left) {
        Sprite[] p = ground[flock][pose];
        if (p[0] == null) {
            Sprite[] made = pair("bg|" + flock + "|" + pose, false);
            p[0] = made[0];
            p[1] = made[1];
        }
        return p[left ? 1 : 0];
    }

    @Override
    public Sprite phoenix(int frame, boolean left) {
        Sprite[] p = phoenix[frame];
        if (p[0] == null) {
            Sprite[] made = pair("ph|" + frame, false);
            p[0] = made[0];
            p[1] = made[1];
        }
        return p[left ? 1 : 0];
    }

    @Override
    public Sprite campHut() {
        if (hut == null) {
            hut = pair("hut", false)[0];
        }
        return hut;
    }

    @Override
    public Sprite villager(Person who, int pose, boolean left) {
        Sprite[] made = people[who.ordinal()][pose];
        if (made == null) {
            made = pair("v|" + who + "|" + pose, false);
            people[who.ordinal()][pose] = made;
        }
        return made[left ? 1 : 0];
    }

    @Override
    public Sprite portrait(Person who) {
        return portraits.computeIfAbsent(who, p -> pair("vf|" + p, false)[0]);
    }

    @Override
    public Sprite building(Building what) {
        return buildings.computeIfAbsent(what, b -> pair("b|" + b, false)[0]);
    }

    TileDress dress() {
        return dress;
    }

    /** A look of a tile, at one of its frames. */
    TextureRegion tile(int id, int look, int frame) {
        return tile(0, id, 0, look, frame, 0, 0);
    }

    /** A ground between four of its own tiles. */
    TextureRegion middle(int id, int frame) {
        return tile(1, id, 0, 0, frame, 0, 0);
    }

    /** A corner of a tile's border over another ground (TileDress.ANY: over any). */
    TextureRegion edge(int id, int beside, int look, int frame, int own, int around) {
        return tile(2, id, beside, look, frame, own, around);
    }

    /** A corner of what a ground shows along those that cover it. */
    TextureRegion shore(int id, int look, int frame, int own, int around) {
        return tile(3, id, 0, look, frame, own, around);
    }

    /** A tree, a rock or a piece of many, larger than its tile. */
    TextureRegion scenery(int id, Groves.Part part, int look) {
        return tile(4, id, part.ordinal(), look, 0, 0, 0);
    }

    /** What lies about on a ground, larger than its tile. */
    TextureRegion litter(int id, int look) {
        return tile(5, id, 0, look, 0, 0, 0);
    }

    private TextureRegion tile(int part, int id, int beside, int look, int frame, int own, int around) {
        long key = ((((((long) part << 8 | id) << 8 | beside) << 4 | look) << 8 | frame) << 8 | own) << 4 | around;
        TextureRegion r = tiles.get(key);
        if (r == null) {
            Entry e = atlas.get(tileName(key));
            if (e == null) {
                throw new IllegalStateException("not in the sprite atlas: " + tileName(key));
            }
            r = region(e);
            tiles.put(key, r);
        }
        return r;
    }

    /** The atlas name (AtlasBake, TilePictures) of a tile's picture. */
    private static String tileName(long key) {
        long around = key & 15, own = key >> 4 & 255, frame = key >> 12 & 255, look = key >> 20 & 15, beside = key >> 24 & 255, id = key >> 32 & 255;
        return switch ((int) (key >> 40)) {
            case 0 -> "t|" + id + "|" + look + "|" + frame;
            case 1 -> "m|" + id + "|" + frame;
            case 2 -> "e|" + id + "|" + beside + "|" + look + "|" + frame + "|" + own + "|" + around;
            case 3 -> "s|" + id + "|" + look + "|" + frame + "|" + own + "|" + around;
            case 4 -> "g|" + id + "|" + beside + "|" + look;
            default -> "l|" + id + "|" + look;
        };
    }

    @Override
    public Sprite picture(Pixels pixels, boolean opaque) {
        Pixmap pm = GdxPages.pixmap(pixels, 0, 0, pixels.width, pixels.height, opaque);
        TextureRegion r;
        Texture t = null;
        if (pixels.width <= SMALL && pixels.height <= SMALL) {
            r = pages.add(pm);
        } else {
            t = new Texture(pm);
            t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            r = new TextureRegion(t);
            r.flip(false, true);
        }
        pm.dispose();
        Sprite s = new Sprite(pixels.width, pixels.height, r);
        this.opaque.put(s, opaque);
        if (t != null) {
            own.put(s, t);
        }
        return s;
    }

    @Override
    public void repaint(Sprite picture, Pixels pixels, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        TextureRegion r = (TextureRegion) picture.platform;
        Texture t = r.getTexture();
        // The picture's top left corner in its texture (the region is flipped: v is its bottom)
        int tx = Math.round(Math.min(r.getU(), r.getU2()) * t.getWidth()), ty = Math.round(Math.min(r.getV(), r.getV2()) * t.getHeight());
        Pixmap pm = GdxPages.pixmap(pixels, x, y, w, h, Boolean.TRUE.equals(opaque.get(picture)));
        t.draw(pm, tx + x, ty + y);
        pm.dispose();
    }

    @Override
    public void forget(Sprite picture) {
        opaque.remove(picture);
        Texture t = own.remove(picture);
        if (t != null) {
            t.dispose();
        }
    }

    /** Textures of the big pictures still kept. */
    int ownTextures() {
        return own.size();
    }

    void dispose() {
        for (Pixmap p : files) {
            if (p != null && !p.isDisposed()) {
                p.dispose();
            }
        }
    }
}
