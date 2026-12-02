package com.example.app.game;

import com.example.app.utils.FileUtils;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads every image once and keeps pre-scaled / tinted copies in a cache,
 * so drawing never scales an image at runtime (the main cost of the old renderer).
 */
public final class Assets {

    public static final int V_NORMAL = 0;
    public static final int V_ELITE = 1;
    public static final int V_FLASH = 2;

    public static final Color ELITE_TINT = new Color(255, 200, 40);

    /** -Djn.classicArt=true uses the original PNG illustrations instead of the pixel art. */
    public static final boolean CLASSIC = Boolean.getBoolean("jn.classicArt");

    private static final Map<String, BufferedImage> RAW = new HashMap<>();
    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    private Assets() {
    }

    /** Load "directory/name.png" from the resources (or the user folder). Missing images are generated. */
    private static final java.util.Map<String, Boolean> HAS_RAW = new java.util.HashMap<>();

    /** True if an original PNG exists (classic art only covers the first animals). */
    public static boolean hasRaw(String directory, String name) {
        return HAS_RAW.computeIfAbsent(directory + "/" + name, k -> {
            try (InputStream is = FileUtils.loadFile(directory, name + ".png")) {
                return is != null;
            } catch (Exception e) {
                return false;
            }
        });
    }

    public static BufferedImage raw(String directory, String name) {
        String key = directory + "/" + name;
        BufferedImage image = RAW.get(key);
        if (image == null) {
            try (InputStream is = FileUtils.loadFile(directory, name + ".png")) {
                image = ImageIO.read(is);
            } catch (Exception e) {
                image = SpriteFactory.generate(name);
            }
            RAW.put(key, image);
        }
        return image;
    }

    /** Animal sprite, facing left or right, scaled to px * px. */
    public static BufferedImage animal(AnimalType type, boolean left, int variant, int px) {
        return animal(type, left, variant, px, 0);
    }

    /** Animal sprite, walk frame 0 or 1 (pixel art, or the original PNGs with -Djn.classicArt=true). */
    public static BufferedImage animal(AnimalType type, boolean left, int variant, int px, int frame) {
        if (CLASSIC) {
            frame = 0;
        }
        String key = "a|" + type.name() + "|" + left + "|" + variant + "|" + px + "|" + frame;
        BufferedImage image = CACHE.get(key);
        if (image == null) {
            BufferedImage base;
            if (variant == V_FLASH) {
                base = flash(animal(type, left, V_NORMAL, px, frame));
            } else {
                if (CLASSIC && hasRaw("entities/animals", type.sprite + "_right")) {
                    BufferedImage src = raw("entities/animals", type.sprite + (left ? "_left" : "_right"));
                    base = scaled(src, px, px);
                } else {
                    BufferedImage right = PixelSprites.animal(type, px, frame);
                    base = left ? flipped(right) : right;
                }
                if (type.tint != null) {
                    base = tinted(base, type.tint, 0.45f);
                }
                if (variant == V_ELITE) {
                    base = tinted(base, ELITE_TINT, 0.40f);
                }
            }
            image = base;
            CACHE.put(key, image);
        }
        return image;
    }

    /** Player frame ("left1", "right2", "attack_left"...), scaled. */
    public static BufferedImage player(String frame, int px, boolean flash) {
        String key = "p|" + frame + "|" + px + "|" + flash;
        BufferedImage image = CACHE.get(key);
        if (image == null) {
            if (flash) {
                image = flash(player(frame, px, false));
            } else if (CLASSIC) {
                image = scaled(raw("entities/player", "shaman_" + frame), px, px);
            } else {
                boolean left = frame.contains("left");
                String f = frame.startsWith("attack") ? "attack" : (frame.endsWith("2") ? "walk1" : "walk0");
                BufferedImage right = PixelSprites.shaman(f, px);
                image = left ? flipped(right) : right;
            }
            CACHE.put(key, image);
        }
        return image;
    }

    /** Any image scaled once and cached. */
    public static BufferedImage scaledCached(String directory, String name, int w, int h) {
        String key = "s|" + directory + "/" + name + "|" + w + "|" + h;
        BufferedImage image = CACHE.get(key);
        if (image == null) {
            image = scaled(raw(directory, name), w, h);
            CACHE.put(key, image);
        }
        return image;
    }

    public static BufferedImage createImage(int w, int h, boolean transparent) {
        if (!GraphicsEnvironment.isHeadless()) {
            GraphicsConfiguration gcfg = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration();
            return gcfg.createCompatibleImage(w, h, transparent ? Transparency.TRANSLUCENT : Transparency.OPAQUE);
        }
        return new BufferedImage(w, h, transparent ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
    }

    public static BufferedImage scaled(BufferedImage src, int w, int h) {
        BufferedImage out = createImage(Math.max(1, w), Math.max(1, h), true);
        Graphics2D g = out.createGraphics();
        boolean pixelArt = src.getWidth() <= 32;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, pixelArt
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                : RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        if (!pixelArt && (src.getWidth() > w * 2)) {
            // Progressive downscale keeps details on big illustrations
            BufferedImage step = src;
            int sw = src.getWidth();
            int sh = src.getHeight();
            while (sw / 2 >= w) {
                sw /= 2;
                sh /= 2;
                BufferedImage tmp = new BufferedImage(sw, sh, BufferedImage.TYPE_INT_ARGB);
                Graphics2D tg = tmp.createGraphics();
                tg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                tg.drawImage(step, 0, 0, sw, sh, null);
                tg.dispose();
                step = tmp;
            }
            g.drawImage(step, 0, 0, w, h, null);
        } else {
            g.drawImage(src, 0, 0, w, h, null);
        }
        g.dispose();
        return out;
    }

    public static BufferedImage tinted(BufferedImage src, Color color, float alpha) {
        BufferedImage out = createImage(src.getWidth(), src.getHeight(), true);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_ATOP, alpha));
        g.setColor(color);
        g.fillRect(0, 0, src.getWidth(), src.getHeight());
        g.dispose();
        return out;
    }

    public static BufferedImage flash(BufferedImage src) {
        return tinted(src, Color.WHITE, 0.75f);
    }

    public static BufferedImage flipped(BufferedImage src) {
        BufferedImage out = createImage(src.getWidth(), src.getHeight(), true);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, new AffineTransform(-1, 0, 0, 1, src.getWidth(), 0), null);
        g.dispose();
        return out;
    }
}
