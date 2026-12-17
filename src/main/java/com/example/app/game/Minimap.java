package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.ui.AwtColor;
import com.example.app.handler.Keybinds;
import com.example.app.ui.Gui;
import com.example.app.world.WorldInfo;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * Minimap (bottom right) and world map. Key M cycles: minimap, world map, hidden.
 * The terrain picture is the map overview (re-read when tiles change). On huge streamed worlds the minimap
 * shows a window around the shaman; the world map shows the whole island with bosses and gates.
 * With a fog of war (Adventure) the explored parts are shown clear, the glimpsed band around them (3 times the sight,
 * 4.20.15, #25) darkened but visible with its gates, lairs, elite spots and bosses, the rest dark; zone names once entered.
 */
public final class Minimap {
    /** The minimap of a world (kept in its display slot, made on first use). */
    public static Minimap of(World w) {
        if (w.view instanceof Minimap m) {
            return m;
        }
        Minimap made = new Minimap();
        w.view = made;
        return made;
    }


    private static final int SMALL = 180;
    private static final int LOCAL_TILES = 320;
    private static final Color ARMY = new Color(90, 255, 120);
    private static final Color HERO = new Color(255, 215, 60);
    private static final Color BOSS = new Color(255, 50, 50);
    private static final Color ELITE = new Color(255, 190, 40);
    private static final Color VIEW = new Color(255, 255, 255, 140);
    private static final Color SIDE_GATE = new Color(80, 230, 255);
    private static final Color MINI_BOSS = new Color(255, 150, 70);

    private BufferedImage terrain;
    private int version = -1;
    // Fog of war: the terrain with the unexplored parts hidden (Adventure)
    private static final int FOG_DARK = 0x14161d, FOG_LIGHT = 0x1a1d26;
    private BufferedImage fogged;
    private int foggedVersion = -1;
    private FogMap foggedFrom;
    private int mode;           // 0 minimap, 1 world map, 2 hidden
    public boolean visible = true;

    public void cycle() {
        mode = (mode + 1) % 3;
        visible = mode != 2;
        recentre = true;     // the world map opens on the shaman
    }

    public boolean isWorldMap() {
        return mode == 1;
    }

    /** World map zoom: 1 shows the whole world, up to MAX_ZOOM. */
    public static final double MAX_ZOOM = 8;
    private double zoom = 1;
    private double viewCol, viewRow;     // centre of the world map view, in tiles
    private boolean recentre = true;
    // Frame of the last world map drawn (for zooming around the pointer)
    private int frameX, frameY, frameW, frameH;
    private double frameScale, frameCol0, frameRow0;

    /** Drag the zoomed world map: the view follows the pointer moving (dx, dy) screen pixels. */
    public void panBy(double dx, double dy) {
        if (frameScale <= 0) {
            return;
        }
        double halfW = frameW / frameScale / 2, halfH = frameH / frameScale / 2;
        double cols = frameW / (frameScale / zoom), rows = frameH / (frameScale / zoom);
        // Start from the view actually shown (it may be pushed inside the world), then move it
        double vc = frameCol0 + halfW - dx / frameScale, vr = frameRow0 + halfH - dy / frameScale;
        viewCol = Math.max(halfW, Math.min(cols - halfW, vc));
        viewRow = Math.max(halfH, Math.min(rows - halfH, vr));
    }

    /** Zoom the world map by a factor, keeping the point under (mx, my) in place (or the centre when outside the map). */
    public void zoomBy(double factor, int mx, int my) {
        double nz = Math.max(1, Math.min(MAX_ZOOM, zoom * factor));
        if (nz == zoom || frameScale <= 0) {
            zoom = nz;
            return;
        }
        if (mx >= frameX && mx < frameX + frameW && my >= frameY && my < frameY + frameH) {
            double ns = frameScale / zoom * nz;
            // The tile under the pointer stays under the pointer
            double tc = frameCol0 + (mx - frameX) / frameScale, tr = frameRow0 + (my - frameY) / frameScale;
            viewCol = tc - (mx - frameX) / ns + frameW / ns / 2;
            viewRow = tr - (my - frameY) / ns + frameH / ns / 2;
        }
        zoom = nz;
    }

    private int tilesPerPixel(World w) {
        if (w.gc.tileM.isStreamed()) {
            return w.gc.tileM.regions.info.overviewScale;
        }
        return 1;
    }

    private void refresh(World w) {
        var tm = w.gc.tileM;
        if (terrain == null || version != tm.getVersion()) {
            version = tm.getVersion();
            terrain = com.example.app.tile.TileRenderer.of(tm).renderOverview();
        }
    }

    /** The terrain picture to draw: fogged when the world has a fog of war. */
    private BufferedImage picture(World w) {
        FogMap fog = w.fog;
        if (fog == null) {
            return terrain;
        }
        int tpp = tilesPerPixel(w);
        if (fogged == null || foggedVersion != version || foggedFrom != fog
                || fogged.getWidth() != terrain.getWidth() || fogged.getHeight() != terrain.getHeight()) {
            fogged = new BufferedImage(terrain.getWidth(), terrain.getHeight(), BufferedImage.TYPE_INT_RGB);
            foggedVersion = version;
            foggedFrom = fog;
            fog.drainFresh(i -> { });
            paintFog(fog, tpp, 0, 0, terrain.getWidth(), terrain.getHeight());
        } else {
            boolean listed = fog.drainFresh(i -> {
                int cx = i % fog.cols, cy = i / fog.cols;
                int x0 = cx * FogMap.CELL / tpp, y0 = cy * FogMap.CELL / tpp;
                int x1 = ((cx + 1) * FogMap.CELL + tpp - 1) / tpp, y1 = ((cy + 1) * FogMap.CELL + tpp - 1) / tpp;
                paintFog(fog, tpp, x0, y0, x1, y1);
            });
            if (!listed) {
                paintFog(fog, tpp, 0, 0, terrain.getWidth(), terrain.getHeight());
            }
        }
        return fogged;
    }

    /**
     * Copy the terrain pixels of a rectangle (picture pixels): explored as they are, glimpsed darkened but visible (the
     * see-through fog, 4.20.15, #25), the rest dark.
     */
    private void paintFog(FogMap fog, int tpp, int x0, int y0, int x1, int y1) {
        x0 = Math.max(0, x0);
        y0 = Math.max(0, y0);
        x1 = Math.min(terrain.getWidth(), x1);
        y1 = Math.min(terrain.getHeight(), y1);
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        int width = x1 - x0;
        int[] row = new int[width];
        for (int y = y0; y < y1; y++) {
            terrain.getRGB(x0, y, width, 1, row, 0, width);
            int tileRow = y * tpp + tpp / 2;
            for (int x = x0; x < x1; x++) {
                int tileCol = x * tpp + tpp / 2;
                if (fog.isExploredTile(tileCol, tileRow)) {
                    continue;
                }
                if (fog.isGlimpsedTile(tileCol, tileRow)) {
                    row[x - x0] = seeThrough(row[x - x0]);
                    continue;
                }
                row[x - x0] = ((x >> 1) + (y >> 1) & 1) == 0 ? FOG_DARK : FOG_LIGHT;
            }
            fogged.setRGB(x0, y, width, 1, row, 0, width);
        }
    }

    /** Share of the terrain colour kept under the see-through fog (the rest is the fog's dark). */
    private static final int SEE_THROUGH = 45;

    /** A terrain pixel under the see-through fog. */
    private static int seeThrough(int rgb) {
        int r = (rgb >> 16 & 255) * SEE_THROUGH + 0x16 * (100 - SEE_THROUGH);
        int g = (rgb >> 8 & 255) * SEE_THROUGH + 0x18 * (100 - SEE_THROUGH);
        int b = (rgb & 255) * SEE_THROUGH + 0x22 * (100 - SEE_THROUGH);
        return (r / 100) << 16 | (g / 100) << 8 | b / 100;
    }

    /** A merchant flock shows on the minimap within this many tiles of the shaman. */
    private static final double NEAR_FLOCK_TILES = 40;

    /** A small bird (a "v" over a dot) for the merchant flocks. */
    /** Camp hut mark: a small brown house with a straw roof. */
    private static void drawHutMark(Graphics2D g2, int x, int y, int s) {
        g2.setColor(new Color(132, 88, 52));
        g2.fillRect(x - s, y - s / 2, s * 2, s + s / 2);
        g2.setColor(new Color(225, 185, 95));
        g2.fillPolygon(new int[]{x - s - 2, x, x + s + 2}, new int[]{y - s / 2, y - s * 2, y - s / 2}, 3);
        g2.setColor(Color.BLACK);
        g2.drawRect(x - s, y - s / 2, s * 2, s + s / 2);
    }

    /**
     * A shrine: two standing stones and their lintel in the kind's colour, its foot at (x, y + s). 4.20.25 (the user, #27:
     * "we should see their structures even when they are in the big circle fog"): elite spots were a 5 pixel square.
     */
    private static void drawShrineMark(Graphics2D g2, int x, int y, int s, Color c) {
        g2.setColor(Color.BLACK);
        g2.fillRect(x - s - 1, y - s - 1, 2 * s + 3, s / 2 + 3);
        g2.fillRect(x - s, y - s, s / 2 + 3, 2 * s + 2);
        g2.fillRect(x + s - s / 2 - 2, y - s, s / 2 + 3, 2 * s + 2);
        g2.setColor(c);
        g2.fillRect(x - s, y - s, 2 * s + 1, s / 2 + 1);
        g2.fillRect(x - s + 1, y - s, s / 2 + 1, 2 * s + 1);
        g2.fillRect(x + s - s / 2 - 1, y - s, s / 2 + 1, 2 * s + 1);
    }

    /**
     * The special spots once seen or glimpsed (the see-through fog, 4.20.15, #25): mini boss skulls until their first defeat,
     * elite shrines (always: back 5 minutes after a kill) and horned boss skulls, grey once beaten, with the zone's name on the world
     * map. The corner map has them too since 4.20.25 (the user, #27). A tile (col, row) is drawn at (ox + col * scale, ...).
     */
    private static void drawSpots(Graphics2D g2, World w, double ox, double oy, double scale, boolean names) {
        var tm = w.gc.tileM;
        WorldInfo info = tm.regions.info;
        if (names) {
            drawBosses(g2, w, ox, oy, scale, true);      // the zones' names, under every mark
        }
        for (java.util.List<WorldInfo.Gate> list : java.util.List.of(info.gates, info.lairs)) {
            for (WorldInfo.Gate g : list) {
                if (!g.route && g.guard != null && !tm.isGateOpen(g.id) && (w.fog == null || w.fog.isGlimpsedTile(g.guard[0], g.guard[1]))) {
                    drawMark(g2, MINI_MARK, (int) (ox + (g.guard[0] + 0.5) * scale), (int) (oy + (g.guard[1] + 0.5) * scale));
                }
            }
        }
        for (int z = 0; z < info.zones; z++) {
            for (int[] e : info.eliteSpotsOf(z)) {
                if (w.fog == null || w.fog.isGlimpsedTile(e[0], e[1])) {
                    drawShrineMark(g2, (int) (ox + e[0] * scale), (int) (oy + e[1] * scale), 4, ELITE);
                }
            }
        }
        drawBosses(g2, w, ox, oy, scale, false);
    }

    /** The bosses' skulls (see {@link #drawSpots}), or only their zones' names. */
    private static void drawBosses(Graphics2D g2, World w, double ox, double oy, double scale, boolean names) {
        WorldInfo info = w.gc.tileM.regions.info;
        SaveData save = SaveData.get();
        for (int z = 0; z < info.zones; z++) {
            int[] b = info.boss[z];
            if (b == null) {
                continue;
            }
            boolean beaten = z < save.bossDefeated.length && save.bossDefeated[z];
            if (w.fog != null && !beaten && !w.fog.isGlimpsedTile(b[0], b[1])) {
                continue;      // fog of war: bosses appear once their lair has been seen or glimpsed
            }
            int bx = (int) (ox + (b[0] + 0.5) * scale), by = (int) (oy + (b[1] + 0.5) * scale);
            if (!names) {
                drawMark(g2, beaten ? BEATEN_MARK : BOSS_MARK, bx, by);
            } else {
                boolean known = w.fog == null || (z < save.zoneSeen.length && save.zoneSeen[z]);
                Gui.text(g2, (z + 1) + ". " + (known ? info.names[z] : "???"), bx + 11, by + 4, Gui.SMALL_BOLD, beaten ? Gui.MUTED : Gui.TEXT);
            }
        }
    }

    // Bosses and mini bosses are skulls that grow with the danger (4.20.27, the user: "a better marker on the map for bosses and
    // mini bosses, we should understand that it is harder than elites spots"; small dots before). # outline, o skull, h horn, y eye
    private static final String[] MINI_SKULL = {
            "..#######..",
            ".#ooooooo#.",
            "#ooooooooo#",
            "#ooooooooo#",
            "#o###o###o#",
            "#o###o###o#",
            "#oooo#oooo#",
            ".#ooooooo#.",
            "..#o#o#o#..",
            "..#o#o#o#..",
            "..#######.."};
    private static final String[] BOSS_SKULL = {
            "#...............#",
            "##.............##",
            "#h#...........#h#",
            "#hh#.#######.#hh#",
            "#hhh#ooooooo#hhh#",
            ".#hhooooooooohh#.",
            "..##ooooooooo##..",
            "...#o###o###o#...",
            "...#o#y#o#y#o#...",
            "...#oooo#oooo#...",
            "....#ooooooo#....",
            ".....#o#o#o#.....",
            ".....#o#o#o#.....",
            ".....#######....."};
    private static final BufferedImage MINI_MARK = mark(MINI_SKULL, MINI_BOSS, null, null);
    private static final BufferedImage BOSS_MARK = mark(BOSS_SKULL, BOSS, new Color(250, 235, 195), new Color(255, 235, 90));
    private static final BufferedImage BEATEN_MARK = mark(BOSS_SKULL, Color.GRAY, Color.LIGHT_GRAY, Color.BLACK);

    private static BufferedImage mark(String[] rows, Color skull, Color horn, Color eye) {
        BufferedImage img = new BufferedImage(rows[0].length(), rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                Color c = switch (rows[y].charAt(x)) {
                    case '#' -> Color.BLACK;
                    case 'o' -> skull;
                    case 'h' -> horn;
                    case 'y' -> eye;
                    default -> null;
                };
                if (c != null) {
                    img.setRGB(x, y, c.getRGB());
                }
            }
        }
        return img;
    }

    /** A mark centred on (x, y). */
    private static void drawMark(Graphics2D g2, BufferedImage mark, int x, int y) {
        g2.drawImage(mark, x - mark.getWidth() / 2, y - mark.getHeight() / 2, null);
    }

    private static void drawBirdMark(Graphics2D g2, int x, int y, Color c, int s) {
        g2.setColor(Color.BLACK);
        g2.fillOval(x - s / 2 - 1, y - s / 2 - 1, s + 2, s + 2);
        g2.setColor(c);
        g2.fillOval(x - s / 2, y - s / 2, s, s);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawPolyline(new int[]{x - s, x - s / 3, x, x + s / 3, x + s}, new int[]{y - s, y - s - 2, y - s / 2 - 2, y - s - 2, y - s}, 5);
    }

    /** Wild creatures show on the map only while the shaman can see them. */
    /** A rival bot shaman's mark: a dot in its colour, ringed green for an ally or red when hostile, its name on the world map. */
    private static void drawRival(Graphics2D g2, World w, com.example.app.game.bots.BotShaman b, int x, int y, int r, boolean name) {
        g2.setColor(Color.BLACK);
        g2.fillOval(x - r - 1, y - r - 1, 2 * r + 3, 2 * r + 3);
        g2.setColor(AwtColor.of(b.color));
        g2.fillOval(x - r, y - r, 2 * r + 1, 2 * r + 1);
        boolean ally = w.diplomacy.allied(b.team, Unit.TEAM_PLAYER), hostile = w.diplomacy.hostile(b.team, Unit.TEAM_PLAYER);
        if (ally || hostile) {
            g2.setColor(ally ? new Color(130, 230, 140) : new Color(255, 90, 70));
            g2.drawOval(x - r - 3, y - r - 3, 2 * r + 6, 2 * r + 6);
        }
        if (name) {
            Gui.text(g2, b.name + " Lv " + b.level, x + r + 5, y + 4, Gui.SMALL, AwtColor.of(b.color));
        }
    }

    /** Debug mode with the overlays on (F10): every creature is on the minimap and the world map, whatever the fog. */
    public static boolean showAll() {
        return com.example.app.debug.DevMode.available() && com.example.app.debug.DevMode.overlays;
    }

    /** Wild creature dot on the debug layer. */
    private static final Color WILD = new Color(230, 230, 230);

    /**
     * Debug layer (4.20.6, the user, #10 "allow to see the place of every entities in the map"): every living creature
     * (wild light grey, elites gold, mini bosses orange, bosses red, rivals' creatures in their colour, your army green)
     * and every rival shaman with its name, at x0 + (tile - src) * scale. Reads only: no sighting is noted.
     */
    private static int drawAllUnits(Graphics2D g2, World w, int x0, int y0, double scale, double srcX, double srcY, boolean names) {
        int n = 0;
        for (Unit u : w.units) {
            if (u.dead || u.isPlayer) {
                continue;
            }
            int ux = x0 + (int) ((u.x / w.ts - srcX) * scale), uy = y0 + (int) ((u.y / w.ts - srcY) * scale);
            n++;
            if (u.boss) {
                g2.setColor(u.type != null && u.type.isZoneBoss() ? BOSS : MINI_BOSS);
                g2.fillOval(ux - 3, uy - 3, 7, 7);
            } else {
                g2.setColor(u.team == Unit.TEAM_PLAYER ? (u.hero ? HERO : ARMY) : u.bot != null ? AwtColor.of(u.bot.color) : u.elite ? ELITE : WILD);
                int s = u.elite ? 3 : 2;
                g2.fillRect(ux - 1, uy - 1, s, s);
            }
        }
        for (com.example.app.game.bots.BotShaman b : w.bots) {
            if (b.unit != null && !b.dead) {
                drawRival(g2, w, b, x0 + (int) ((b.unit.x / w.ts - srcX) * scale), y0 + (int) ((b.unit.y / w.ts - srcY) * scale), names ? 4 : 3, names);
            }
        }
        return n;
    }

    /** "40 s ago", "3 min ago", "2 h ago". */
    private static String ago(double seconds) {
        int s = (int) Math.max(0, seconds);
        return s < 60 ? s + " s ago" : s < 3600 ? s / 60 + " min ago" : s / 3600 + " h ago";
    }

    private static boolean inSight(World w, Unit u) {
        if (w.fog == null || w.player == null) {
            return true;
        }
        double r = FogMap.VISION * w.ts;
        double dx = u.x - w.player.x, dy = u.y - w.player.y;
        return dx * dx + dy * dy <= r * r;
    }

    public void draw(Graphics2D g2, World w) {
        var tm = w.gc.tileM;
        if (mode == 2 || tm.getMaxWorldCol() == 0) {
            return;
        }
        refresh(w);
        if (mode == 1) {
            drawWorldMap(g2, w);
            return;
        }
        int tpp = tilesPerPixel(w);
        boolean local = Math.max(tm.getMaxWorldCol(), tm.getMaxWorldRow()) > LOCAL_TILES;

        // Source rectangle (in tiles) shown in the minimap
        double srcX = 0, srcY = 0, srcW = tm.getMaxWorldCol(), srcH = tm.getMaxWorldRow();
        if (local && w.player != null) {
            srcW = LOCAL_TILES;
            srcH = LOCAL_TILES;
            srcX = Math.max(0, Math.min(tm.getMaxWorldCol() - srcW, w.player.x / w.ts - srcW / 2));
            srcY = Math.max(0, Math.min(tm.getMaxWorldRow() - srcH, w.player.y / w.ts - srcH / 2));
        }
        double scale = Math.min(SMALL / srcW, SMALL / srcH);
        int dw = (int) (srcW * scale), dh = (int) (srcH * scale);
        int x0 = w.gc.screenWidth - dw - 12;
        int y0 = w.gc.screenHeight - dh - 34;
        g2.setColor(Gui.PANEL);
        g2.fillRect(x0 - 4, y0 - 4, dw + 8, dh + 8);
        g2.drawImage(picture(w), x0, y0, x0 + dw, y0 + dh,
                (int) (srcX / tpp), (int) (srcY / tpp), (int) ((srcX + srcW) / tpp), (int) ((srcY + srcH) / tpp), null);
        g2.setColor(new Color(0, 0, 0, 60));
        g2.fillRect(x0, y0, dw, dh);
        g2.setColor(Gui.PANEL_BORDER);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRect(x0 - 4, y0 - 4, dw + 8, dh + 8);

        double k = scale / w.ts;
        Shape oldClip = g2.getClip();
        g2.clipRect(x0, y0, dw, dh);
        if (tm.isStreamed()) {
            drawSpots(g2, w, x0 - srcX * scale, y0 - srcY * scale, scale, false);
        }
        for (com.example.app.game.bots.BotShaman b : w.bots) {
            if (b.unit != null && !b.dead && inSight(w, b.unit)) {
                drawRival(g2, w, b, x0 + (int) ((b.unit.x / w.ts - srcX) * scale), y0 + (int) ((b.unit.y / w.ts - srcY) * scale), 3, false);
            }
        }
        for (Unit u : w.units) {
            if (u.dead || u.isPlayer) {
                continue;
            }
            int ux = x0 + (int) ((u.x / w.ts - srcX) * scale), uy = y0 + (int) ((u.y / w.ts - srcY) * scale);
            if (u.team == Unit.TEAM_PLAYER) {
                g2.setColor(u.hero ? HERO : ARMY);
                g2.fillRect(ux - 1, uy - 1, 2, 2);
            } else if (!inSight(w, u)) {
                continue;
            } else if (u.bot != null) {
                // A rival shaman's side in its colour: its shaman a bigger dot, ringed green (ally) or red (hostile)
                if (u.isPlayer) {
                    continue;
                }
                g2.setColor(AwtColor.of(u.bot.color));
                g2.fillRect(ux - 1, uy - 1, 2, 2);
            } else if (u.boss && u.type != null && !u.type.isLegend()) {
                // On its spot while it guards it, so it covers the mark already there (drawSpots)
                boolean guards = u.pack != null && !u.pack.roams && !u.pack.hunting && !u.pack.away;
                double bx = guards ? u.pack.homeX : u.x, by = guards ? u.pack.homeY : u.y;
                drawMark(g2, u.type.isZoneBoss() ? BOSS_MARK : MINI_MARK,
                        (int) (x0 + (bx / w.ts - srcX) * scale), (int) (y0 + (by / w.ts - srcY) * scale));
            } else if (u.boss) {
                g2.setColor(BOSS);
                g2.fillOval(ux - 3, uy - 3, 7, 7);
            } else if (u.elite) {
                g2.setColor(ELITE);
                g2.fillRect(ux - 1, uy - 1, 3, 3);
            }
        }
        if (w.mode instanceof AdventureMode adv) {
            for (double[] h : adv.huts()) {
                drawHutMark(g2, x0 + (int) ((h[0] / w.ts - srcX) * scale), y0 + (int) ((h[1] / w.ts - srcY) * scale), 3);
            }
        }
        if (w.mode instanceof AdventureMode adv && w.player != null) {
            // Merchant flocks close by (roosting or flying over)
            Merchants m = adv.merchants();
            for (int f = 0; f < Merchants.FLOCKS; f++) {
                if (!m.isPlaced(f) || w.player.distanceTo(m.x(f), m.y(f)) > NEAR_FLOCK_TILES * w.ts) {
                    continue;
                }
                int fx = x0 + (int) ((m.x(f) / w.ts - srcX) * scale), fy = y0 + (int) ((m.y(f) / w.ts - srcY) * scale);
                drawBirdMark(g2, fx, fy, AwtColor.of(Merchants.COLORS[f]), 4);
            }
            // The Ashborn Phoenix close by: a flame dot
            Phoenix ph = adv.phoenix();
            if (ph != null && ph.nearShaman(NEAR_FLOCK_TILES * w.ts)) {
                int fx = x0 + (int) ((ph.x() / w.ts - srcX) * scale), fy = y0 + (int) ((ph.y() / w.ts - srcY) * scale);
                g2.setColor(new Color(255, 120, 30));
                g2.fillOval(fx - 4, fy - 4, 9, 9);
                g2.setColor(new Color(255, 230, 120));
                g2.fillOval(fx - 2, fy - 2, 4, 4);
            }
        }
        if (showAll()) {
            drawAllUnits(g2, w, x0, y0, scale, srcX, srcY, false);
        }
        int camX = w.camera.getCameraWorldX(), camY = w.camera.getCameraWorldY();
        g2.setColor(VIEW);
        g2.drawRect(x0 + (int) ((camX / (double) w.ts - srcX) * scale), y0 + (int) ((camY / (double) w.ts - srcY) * scale),
                (int) (w.gc.screenWidth * k), (int) (w.gc.screenHeight * k));
        if (w.player != null && !w.player.dead) {
            int px = x0 + (int) ((w.player.x / w.ts - srcX) * scale), py = y0 + (int) ((w.player.y / w.ts - srcY) * scale);
            g2.setColor(Color.WHITE);
            g2.fillOval(px - 3, py - 3, 6, 6);
            g2.setColor(Color.BLACK);
            g2.drawOval(px - 3, py - 3, 6, 6);
        }
        g2.setClip(oldClip);
    }

    private void drawWorldMap(Graphics2D g2, World w) {
        var tm = w.gc.tileM;
        int sw = w.gc.screenWidth, sh = w.gc.screenHeight;
        Gui.dim(g2, sw, sh, 170);
        int maxW = sw - 60, maxH = sh - 90;
        int cols = tm.getMaxWorldCol(), rows = tm.getMaxWorldRow();
        double base = Math.min(maxW / (double) cols, maxH / (double) rows);
        int dw = (int) (cols * base), dh = (int) (rows * base);
        int x0 = (sw - dw) / 2, y0 = (sh - dh) / 2 + 10;
        // Zoom: the view is centred on viewCol / viewRow (the shaman when the map opens), kept inside the world
        if (recentre && w.player != null) {
            viewCol = w.player.x / w.ts;
            viewRow = w.player.y / w.ts;
        }
        recentre = false;
        double scale = base * zoom;
        double halfW = dw / scale / 2, halfH = dh / scale / 2;
        // The view kept inside the world (the wanted centre is kept, so zooming in again goes back to it)
        double vc = Math.max(halfW, Math.min(cols - halfW, viewCol)), vr = Math.max(halfH, Math.min(rows - halfH, viewRow));
        frameCol0 = vc - halfW;
        frameRow0 = vr - halfH;
        frameX = x0;
        frameY = y0;
        frameW = dw;
        frameH = dh;
        frameScale = scale;
        // Marks are placed at ox + col * scale, oy + row * scale
        int ox = x0 - (int) Math.round(frameCol0 * scale), oy = y0 - (int) Math.round(frameRow0 * scale);
        Shape oldClip = g2.getClip();
        g2.clipRect(x0, y0, dw, dh);
        g2.drawImage(picture(w), ox, oy, (int) Math.round(cols * scale), (int) Math.round(rows * scale), null);
        g2.setClip(oldClip);
        g2.setColor(Gui.PANEL_BORDER);
        g2.setStroke(new BasicStroke(2f));
        g2.drawRect(x0, y0, dw, dh);
        Gui.text(g2, "World map  [" + Keybinds.first(Action.MAP) + "]", x0, y0 - 8, Gui.H2, Gui.GOLD);
        String hint = String.format(java.util.Locale.ROOT, "Zoom x%.1f  (wheel, %s / %s, drag to move)", zoom,
                Keybinds.first(Action.MAP_ZOOM_IN), Keybinds.first(Action.MAP_ZOOM_OUT));
        Gui.text(g2, hint, x0 + dw - g2.getFontMetrics(Gui.SMALL).stringWidth(hint), y0 - 8, Gui.SMALL, Gui.MUTED);
        g2.clipRect(x0, y0, dw, dh);

        if (tm.isStreamed()) {
            WorldInfo info = tm.regions.info;
            SaveData save = SaveData.get();
            // Gates once seen or glimpsed (4.20.15, #25): route gold, side cyan, grey once open; a side gate's mini boss in orange until it opens
            for (WorldInfo.Gate g : info.gates) {
                if (g.center == null || (w.fog != null && !w.fog.isGlimpsedTile(g.center[0], g.center[1]))) {
                    continue;
                }
                boolean open = tm.isGateOpen(g.id);
                int gx = ox + (int) (g.center[0] * scale), gy = oy + (int) (g.center[1] * scale);
                g2.setColor(open ? Color.GRAY : g.route ? Gui.GOLD : SIDE_GATE);
                g2.fillRect(gx - 3, gy - 3, 7, 7);
                g2.setColor(Color.BLACK);
                g2.drawRect(gx - 3, gy - 3, 7, 7);
            }
            drawSpots(g2, w, ox, oy, scale, true);
            if (w.mode instanceof AdventureMode adv) {
                // Camp huts (heroes are changed there)
                for (double[] h : adv.huts()) {
                    drawHutMark(g2, ox + (int) (h[0] / w.ts * scale), oy + (int) (h[1] / w.ts * scale), 4);
                }
            }
            if (w.mode instanceof AdventureMode adv) {
                // Merchant roosts found this season (or shown by a Roost Chart)
                Merchants m = adv.merchants();
                long season = Weather.seasonIndex(save.calendar);
                for (int f = 0; f < Merchants.FLOCKS; f++) {
                    if (save.roostSeason != season || (save.roostSeen & (1 << f)) == 0) {
                        continue;
                    }
                    int[] r = m.roostOf(f, season);
                    if (r == null) {
                        continue;
                    }
                    int rx = ox + (int) (r[2] * scale), ry = oy + (int) (r[3] * scale);
                    drawBirdMark(g2, rx, ry, AwtColor.of(Merchants.COLORS[f]), 6);
                    Gui.text(g2, Merchants.NAMES[f] + (m.isFlying(f) ? " (on the way)" : ""), rx + 9, ry + 4, Gui.SMALL, AwtColor.of(Merchants.COLORS[f]));
                }
            }
        }
        // Rival shamans where they were last seen (live while in sight)
        java.util.List<int[]> labels = new java.util.ArrayList<>();
        for (com.example.app.game.bots.BotShaman b : w.bots) {
            boolean live = b.unit != null && !b.dead && inSight(w, b.unit);
            if (live) {
                b.noteSeen();
            }
            if (!Double.isNaN(b.seenX)) {
                int rx = ox + (int) (b.seenX / w.ts * scale), ry = oy + (int) (b.seenY / w.ts * scale), ly = ry;
                // Names of shamans standing together are stacked
                for (boolean moved = true; moved; ) {
                    moved = false;
                    for (int[] l : labels) {
                        if (Math.abs(l[0] - rx) < 90 && Math.abs(l[1] - ly) < 13) {
                            ly = l[1] + 13;
                            moved = true;
                        }
                    }
                }
                labels.add(new int[]{rx, ly});
                if (live) {
                    drawRival(g2, w, b, rx, ry, 4, false);
                    Gui.text(g2, b.name + " Lv " + b.level, rx + 9, ly + 4, Gui.SMALL, AwtColor.of(b.color));
                } else {
                    // An old sighting: a hollow, faded marker with its age
                    Color faded = new Color(b.color.red(), b.color.green(), b.color.blue(), 150);
                    g2.setColor(new Color(0, 0, 0, 150));
                    g2.drawOval(rx - 5, ry - 5, 10, 10);
                    g2.setColor(faded);
                    g2.drawOval(rx - 4, ry - 4, 8, 8);
                    g2.drawOval(rx - 3, ry - 3, 6, 6);
                    Gui.text(g2, b.name + " Lv " + b.seenLevel + ", seen " + ago(w.time - b.seenAt), rx + 9, ly + 4, Gui.SMALL, faded);
                }
            }
        }
        if (showAll()) {
            int shown = drawAllUnits(g2, w, ox, oy, scale, 0, 0, true);
            Gui.text(g2, "Debug (F10): all " + shown + " creatures shown", x0 + 8, y0 + 16, Gui.SMALL_BOLD, Gui.GOLD);
        }
        if (w.player != null && !w.player.dead) {
            int px = ox + (int) (w.player.x / w.ts * scale), py = oy + (int) (w.player.y / w.ts * scale);
            g2.setColor(Color.WHITE);
            g2.fillOval(px - 5, py - 5, 10, 10);
            g2.setColor(Color.BLACK);
            g2.drawOval(px - 5, py - 5, 10, 10);
        }
        g2.setClip(oldClip);
    }
}
