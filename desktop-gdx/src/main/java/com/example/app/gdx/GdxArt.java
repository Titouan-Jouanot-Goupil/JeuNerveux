package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.example.app.core.Art;
import com.example.app.core.Pixels;
import com.example.app.core.Sprite;
import com.example.app.game.AnimalType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The world's sprites on libGDX, from the sprite atlas baked at build time (5.2.4, the user's choice for phones,
 * FEATURE-PHONE.md; tools.AtlasBake): each picture is stored at its own pixel size (the sprite makers enlarge a small canvas
 * 3 times), copied on first use into the texture pages and drawn enlarged, so it shows the makers' very pixels; facing left
 * is the same region mirrored. No picture is made at run time. A creature size the atlas lacks (the Tune tab's) is drawn
 * from its nearest baked size.
 */
final class GdxArt implements Art {
    /** A picture of the atlas: its file page, place and size there, and how many times it is enlarged. */
    private record Entry(int page, int x, int y, int w, int h, int scale) {
    }

    private final GdxPages pages;
    private final Map<String, Entry> atlas = new HashMap<>();
    /** The atlas pages; a live re-bake of some species' looks adds its own (5.4.5, debug mode). */
    private final List<Pixmap> files = new ArrayList<>();
    private int placed;
    /** Creatures: per species, by canvas, frame, flash and facing. */
    private final Map<AnimalType, Sprite[]> animals = new IdentityHashMap<>();
    private static final int CANVASES = 256;
    private final Map<Integer, Sprite[]> shamans = new HashMap<>();
    private final Sprite[][][] flying = new Sprite[4][Art.GLIDE + 1][2], ground = new Sprite[4][4][2];
    private final Sprite[][] phoenix = new Sprite[Art.PHOENIX_GLIDE + 1][2];
    private Sprite hut;
    private final TextureRegion[] tiles;
    private final Set<String> missed = new HashSet<>();
    // Pictures of pixels (5.2.1, the minimap's): opaque or not, and the big ones in their own texture
    private final Map<Sprite, Boolean> opaque = new IdentityHashMap<>();
    private final Map<Sprite, Texture> own = new IdentityHashMap<>();
    /** Pictures this size or smaller go into the pages. */
    private static final int SMALL = 256;

    GdxArt(GdxPages pages) {
        this.pages = pages;
        int count = 0, tileCount = 0;
        for (String line : Gdx.files.classpath("atlas/sprites.txt").readString("UTF-8").split("\n")) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] f = line.trim().split(" ");
            Entry e = new Entry(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]),
                    Integer.parseInt(f[5]), Integer.parseInt(f[6]));
            atlas.put(f[0], e);
            count = Math.max(count, e.page + 1);
            if (f[0].startsWith("t|")) {
                tileCount = Math.max(tileCount, Integer.parseInt(f[0].substring(2)) + 1);
            }
        }
        // The atlas files are read now, so no frame of the game waits for one
        for (int i = 0; i < count; i++) {
            files.add(new Pixmap(Gdx.files.classpath("atlas/sprites" + i + ".png")));
        }
        tiles = new TextureRegion[tileCount];
    }

    /** Pictures of some species baked again (a live save of creatures.csv), read off the game thread. */
    private record Loaded(Map<String, Entry> entries, List<Pixmap> files) {
    }

    @Override
    public Object loadSpecies(java.nio.file.Path dir) throws java.io.IOException {
        Map<String, Entry> entries = new HashMap<>();
        int count = 0;
        for (String line : java.nio.file.Files.readAllLines(dir.resolve("sprites.txt"), java.nio.charset.StandardCharsets.UTF_8)) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] f = line.trim().split(" ");
            Entry e = new Entry(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]),
                    Integer.parseInt(f[5]), Integer.parseInt(f[6]));
            entries.put(f[0], e);
            count = Math.max(count, e.page + 1);
        }
        List<Pixmap> read = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            // Decoding a picture touches no graphics card: done here, not between two frames
            read.add(new Pixmap(new FileHandle(dir.resolve("sprites" + i + ".png").toFile())));
        }
        return new Loaded(entries, read);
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
        }
        for (Map.Entry<String, Entry> me : l.entries.entrySet()) {
            Entry e = me.getValue();
            atlas.put(me.getKey(), new Entry(first + e.page, e.x, e.y, e.w, e.h, e.scale));
        }
    }

    /** The makers' canvas for a creature of px pixels (PixelSprites.animal, AtlasBake.canvas). */
    static int canvas(int px) {
        return Math.max(8, Math.round(px / 3f));
    }

    /** The atlas picture copied into the texture pages, flipped for the view's downward y. */
    private TextureRegion region(Entry e) {
        Pixmap file = files.get(e.page);
        Pixmap pm = new Pixmap(e.w, e.h, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        pm.drawPixmap(file, 0, 0, e.x, e.y, e.w, e.h);
        TextureRegion r = pages.add(pm);
        pm.dispose();
        placed++;
        return r;
    }

    /** A picture of the atlas facing right and left, w x h on screen. */
    private Sprite[] pair(Entry e, int w, int h) {
        TextureRegion right = region(e), left = new TextureRegion(right);
        left.flip(true, false);
        return new Sprite[]{new Sprite(w, h, right), new Sprite(w, h, left)};
    }

    private Sprite[] pair(String key) {
        Entry e = atlas.get(key);
        if (e == null) {
            throw new IllegalStateException("not in the sprite atlas: " + key);
        }
        return pair(e, e.w * e.scale, e.h * e.scale);
    }

    int count() {
        return placed;
    }

    @Override
    public Sprite animal(AnimalType type, boolean left, int variant, int px, int frame) {
        int c = canvas(px), flash = variant == V_FLASH ? 1 : 0;
        if (c >= CANVASES || frame < 0 || frame > 1) {
            return make(type, c, frame, flash)[left ? 1 : 0];
        }
        Sprite[] all = animals.get(type);
        if (all == null) {
            all = new Sprite[CANVASES * 8];
            animals.put(type, all);
        }
        int i = ((c * 2 + frame) * 2 + flash) * 2;
        if (all[i] == null) {
            Sprite[] p = make(type, c, frame, flash);
            all[i] = p[0];
            all[i + 1] = p[1];
        }
        return all[i + (left ? 1 : 0)];
    }

    private Sprite[] make(AnimalType type, int c, int frame, int flash) {
        String key = key(type, flash, c, frame);
        Entry e = atlas.get(key);
        if (e == null) {
            // Not baked (a size from the Tune tab): the nearest baked canvas, enlarged or shrunk to this size
            for (int d = 1; e == null && d < CANVASES; d++) {
                for (int f = flash; e == null && f >= 0; f--) {
                    e = atlas.get(key(type, f, c - d, frame));
                    if (e == null) {
                        e = atlas.get(key(type, f, c + d, frame));
                    }
                }
            }
            if (e == null) {
                throw new IllegalStateException("not in the sprite atlas: " + key);
            }
            if (missed.add(key)) {
                System.out.println("[ART] not in the atlas: " + key + ", drawn from canvas " + e.w);
            }
        }
        return pair(e, 3 * c, 3 * c);
    }

    private static String key(AnimalType type, int flash, int c, int frame) {
        return "a|" + type.id + "|" + (flash == 1 ? V_FLASH : V_NORMAL) + "|" + c + "|" + frame;
    }

    @Override
    public Sprite player(String frame, int px, boolean flash) {
        int f = frame.startsWith("attack") ? 2 : frame.endsWith("2") ? 1 : 0;
        int c = Math.max(12, Math.round(px / 3f));     // PixelSprites.shaman
        Sprite[] all = shamans.get(c);
        if (all == null) {
            all = new Sprite[12];
            shamans.put(c, all);
        }
        int i = (f * 2 + (flash ? 1 : 0)) * 2;
        if (all[i] == null) {
            Sprite[] p = pair("p|" + (f == 2 ? "attack" : "walk" + f) + "|" + c + "|" + flash);
            all[i] = p[0];
            all[i + 1] = p[1];
        }
        return all[i + (frame.contains("left") ? 1 : 0)];
    }

    @Override
    public Sprite birdFlying(int flock, int frame, boolean left) {
        Sprite[] p = flying[flock][frame];
        if (p[0] == null) {
            Sprite[] made = pair("bf|" + flock + "|" + frame);
            p[0] = made[0];
            p[1] = made[1];
        }
        return p[left ? 1 : 0];
    }

    @Override
    public Sprite birdGround(int flock, int pose, boolean left) {
        Sprite[] p = ground[flock][pose];
        if (p[0] == null) {
            Sprite[] made = pair("bg|" + flock + "|" + pose);
            p[0] = made[0];
            p[1] = made[1];
        }
        return p[left ? 1 : 0];
    }

    @Override
    public Sprite phoenix(int frame, boolean left) {
        Sprite[] p = phoenix[frame];
        if (p[0] == null) {
            Sprite[] made = pair("ph|" + frame);
            p[0] = made[0];
            p[1] = made[1];
        }
        return p[left ? 1 : 0];
    }

    @Override
    public Sprite campHut() {
        if (hut == null) {
            hut = pair("hut")[0];
        }
        return hut;
    }

    /** A tile's picture (drawn at the tile size: the atlas keeps it at its own pixel size). */
    TextureRegion tile(int id) {
        TextureRegion r = tiles[id];
        if (r == null) {
            Entry e = atlas.get("t|" + id);
            if (e == null) {
                throw new IllegalStateException("not in the sprite atlas: tile " + id);
            }
            r = region(e);
            tiles[id] = r;
        }
        return r;
    }

    int tileCount() {
        return tiles.length;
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
            p.dispose();
        }
    }
}
