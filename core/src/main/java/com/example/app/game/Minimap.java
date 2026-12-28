package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Pixels;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.bots.BotShaman;
import com.example.app.world.WorldInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Minimap (bottom right) and world map. Key M cycles: minimap, world map, hidden. The terrain picture is the map overview
 * (re-read when tiles change). On huge streamed worlds the minimap shows a window around the shaman; the world map shows the
 * whole island with bosses and gates. With a fog of war (Adventure) the explored parts are shown clear, the glimpsed band
 * around them (3 times the sight) darkened but visible, the rest dark; the interest points ({@link Landmarks}) of the zones
 * entered are marked everywhere, by a question mark in the dark; zone names once entered. Drawn through {@code core.Gfx}: the terrain and fog are pixels the platform makes into its own picture, so
 * every platform shows the same maps.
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
    /** Its side while it shows a zone just won, and as a share of the screen's height at most. */
    private static final int WON = 340;
    private static final double WON_SHARE = 0.5;
    private static final Rgb ARMY = Rgb.of(90, 255, 120);
    private static final Rgb HERO = Rgb.of(255, 215, 60);
    private static final Rgb BOSS = Rgb.of(255, 50, 50);
    private static final Rgb ELITE = Rgb.of(255, 190, 40);
    private static final Rgb QUEST = Rgb.of(255, 235, 110);
    private static final Rgb VIEW = Rgb.of(255, 255, 255, 140);
    private static final Rgb SIDE_GATE = Rgb.of(80, 230, 255);
    private static final Rgb MINI_BOSS = Rgb.of(255, 150, 70);
    private static final Map<Landmarks.Kind, Rgb> KIND_COLOURS = Map.of(Landmarks.Kind.GATE, SIDE_GATE, Landmarks.Kind.MINI_BOSS, MINI_BOSS,
            Landmarks.Kind.ELITE, ELITE, Landmarks.Kind.BOSS, BOSS);

    private Pixels terrain;
    // The platform's pictures of the terrain (no fog of war) and of the fogged terrain, made on first use
    private Sprite terrainPicture, foggedPicture;
    private int version = -1;
    // Fog of war: the terrain with the unexplored parts hidden (Adventure)
    private static final int FOG_DARK = 0x14161d, FOG_LIGHT = 0x1a1d26;
    private Pixels fogged;
    private int foggedVersion = -1;
    private FogMap foggedFrom;
    public boolean visible = true;
    private int mode;           // 0 minimap, 1 world map, 2 hidden

    /** What the maps mark, by the rules of ui.properties (Shown); read once a picture. */
    private boolean marksArmy, marksRivals, marksHuts, marksMerchants;

    private void readRules(World w) {
        marksArmy = Shown.is("show.map_army", w);
        marksRivals = Shown.is("show.map_rivals", w);
        marksHuts = Shown.is("show.map_huts", w);
        marksMerchants = Shown.is("show.map_merchants", w);
    }

    /** Minimap, world map (when it may show), nothing. */
    public void cycle(boolean worldMap) {
        mode = mode == 0 && !worldMap ? 2 : (mode + 1) % 3;
        visible = mode != 2;
        recentre = true;     // the world map opens on the shaman
    }

    public void closeWorldMap() {
        mode = 0;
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
        // Nothing to do for a pointer that did not move: the view shown is the last picture's, older than a move of the step before
        if (frameScale <= 0 || dx == 0 && dy == 0) {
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
        if (w.host.tileM.isStreamed()) {
            return w.host.tileM.regions.info.overviewScale;
        }
        return 1;
    }

    /** Its pictures freed (a platform calls it when the world goes; they are made again if it is drawn again). */
    public void dispose(Art art) {
        for (Sprite s : new Sprite[]{terrainPicture, foggedPicture}) {
            if (s != null) {
                art.forget(s);
            }
        }
        terrainPicture = null;
        foggedPicture = null;
        fogged = null;
    }

    /** The platform lost every picture (a phone whose graphics card was given to another game): all are made again. */
    public static void picturesLost(World w) {
        Arrays.fill(MARKS, null);
        if (w != null) {
            Minimap map = of(w);
            map.terrainPicture = map.foggedPicture = null;
            map.fogged = null;
        }
    }

    private void refresh(Gfx g, World w) {
        var tm = w.host.tileM;
        if (terrain == null || version != tm.getVersion()) {
            version = tm.getVersion();
            terrain = g.overview(tm);
            if (terrain == null) {
                terrain = new Pixels(1, 1, new int[]{0xFF000000});
                w.event("The map's picture cannot be read: the map stays black", Rgb.of(235, 90, 80));
            }
            if (terrainPicture != null) {
                g.art().forget(terrainPicture);
                terrainPicture = null;
            }
        }
    }

    /** The terrain picture to draw: fogged when the world has a fog of war. */
    private Sprite picture(Gfx g, World w) {
        FogMap fog = w.fog;
        if (fog == null) {
            if (terrainPicture == null) {
                terrainPicture = g.art().picture(terrain, true);
            }
            return terrainPicture;
        }
        int tpp = tilesPerPixel(w);
        if (fogged == null || foggedVersion != version || foggedFrom != fog
                || fogged.width != terrain.width || fogged.height != terrain.height) {
            fogged = new Pixels(terrain.width, terrain.height);
            if (foggedPicture != null) {
                g.art().forget(foggedPicture);
                foggedPicture = null;
            }
            foggedVersion = version;
            foggedFrom = fog;
            fog.drainFresh(i -> { });
            paintFog(g, fog, tpp, 0, 0, terrain.width, terrain.height);
            foggedPicture = g.art().picture(fogged, true);
        } else {
            boolean listed = fog.drainFresh(i -> {
                int cx = i % fog.cols, cy = i / fog.cols;
                int x0 = cx * FogMap.CELL / tpp, y0 = cy * FogMap.CELL / tpp;
                int x1 = ((cx + 1) * FogMap.CELL + tpp - 1) / tpp, y1 = ((cy + 1) * FogMap.CELL + tpp - 1) / tpp;
                paintFog(g, fog, tpp, x0, y0, x1, y1);
            });
            if (!listed) {
                paintFog(g, fog, tpp, 0, 0, terrain.width, terrain.height);
            }
        }
        return foggedPicture;
    }

    /**
     * Copy the terrain pixels of a rectangle (picture pixels): explored as they are, glimpsed darkened but visible (the
     * see-through fog), the rest dark.
     */
    private void paintFog(Gfx g, FogMap fog, int tpp, int x0, int y0, int x1, int y1) {
        x0 = Math.max(0, x0);
        y0 = Math.max(0, y0);
        x1 = Math.min(terrain.width, x1);
        y1 = Math.min(terrain.height, y1);
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        int width = x1 - x0;
        int[] row = new int[width];
        for (int y = y0; y < y1; y++) {
            System.arraycopy(terrain.rgb, x0 + y * terrain.width, row, 0, width);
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
            System.arraycopy(row, 0, fogged.rgb, x0 + y * fogged.width, width);
        }
        if (foggedPicture != null) {
            g.art().repaint(foggedPicture, fogged, x0, y0, width, y1 - y0);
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

    /** Camp hut mark: a small brown house with a straw roof. */
    private static void drawHutMark(Gfx g, int x, int y, int s) {
        g.setColor(132, 88, 52);
        g.fillRect(x - s, y - s / 2, s * 2, s + s / 2);
        g.setColor(225, 185, 95);
        g.fillPolygon(new int[]{x - s - 2, x, x + s + 2}, new int[]{y - s / 2, y - s * 2, y - s / 2}, 3);
        g.setColor(Ui.BLACK);
        g.drawRect(x - s, y - s / 2, s * 2, s + s / 2);
    }

    /**
     * A shrine: two standing stones and their lintel in the kind's colour, its foot at (x, y + s). Elite spots were a 5 pixel
     * square.
     */
    private static void drawShrineMark(Gfx g, int x, int y, int s, Rgb c) {
        g.setColor(Ui.BLACK);
        g.fillRect(x - s - 1, y - s - 1, 2 * s + 3, s / 2 + 3);
        g.fillRect(x - s, y - s, s / 2 + 3, 2 * s + 2);
        g.fillRect(x + s - s / 2 - 2, y - s, s / 2 + 3, 2 * s + 2);
        g.setColor(c);
        g.fillRect(x - s, y - s, 2 * s + 1, s / 2 + 1);
        g.fillRect(x - s + 1, y - s, s / 2 + 1, 2 * s + 1);
        g.fillRect(x + s - s / 2 - 1, y - s, s / 2 + 1, 2 * s + 1);
    }

    /**
     * The island's interest points the player knows of: elite shrines, mini boss skulls and horned boss skulls (grey once
     * beaten), and the gates on the world map, which has the zones' names too. In the dark each is a question mark in its colour.
     * A tile (col, row) is drawn at (ox + col * scale,...).
     */
    private static void drawSpots(Gfx g, World w, double ox, double oy, double scale, boolean worldMap) {
        List<Landmarks.Spot> spots = Landmarks.of(w);
        if (worldMap && Shown.is("show.map_zone_names", w)) {
            for (Landmarks.Spot s : spots) {      // under every mark
                if (s.kind() == Landmarks.Kind.BOSS && Landmarks.found(w, s)) {
                    drawZoneName(g, w, s, (int) (ox + (s.col() + 0.5) * scale), (int) (oy + (s.row() + 0.5) * scale));
                }
            }
        }
        Set<Landmarks.Kind> marked = EnumSet.noneOf(Landmarks.Kind.class);
        for (Landmarks.Kind k : Landmarks.Kind.values()) {
            if (Shown.is(k.shown, w) && (worldMap || k != Landmarks.Kind.GATE)) {
                marked.add(k);
            }
        }
        boolean beaten = Shown.is("show.map_beaten", w);
        for (Landmarks.Spot s : spots) {
            Landmarks.Known known = marked.contains(s.kind()) ? Landmarks.known(w, s) : Landmarks.Known.NO;
            boolean guard = s.kind() == Landmarks.Kind.MINI_BOSS || s.kind() == Landmarks.Kind.BOSS;
            if (known != Landmarks.Known.NO && (beaten || !s.beaten() || !guard)) {
                drawSpot(g, s, known, (int) (ox + (s.col() + 0.5) * scale), (int) (oy + (s.row() + 0.5) * scale));
            }
        }
    }

    private static void drawSpot(Gfx g, Landmarks.Spot s, Landmarks.Known known, int x, int y) {
        if (known == Landmarks.Known.HINTED) {
            Ui.text(g, "?", x - g.stringWidth(TextStyle.H2, "?") / 2, y + 7, TextStyle.H2,
                    s.beaten() ? Ui.GRAY : s.route() ? Ui.GOLD : KIND_COLOURS.get(s.kind()));
            return;
        }
        switch (s.kind()) {
            case ELITE -> drawShrineMark(g, x, y, 4, ELITE);
            case MINI_BOSS -> drawMark(g, s.beaten() ? BEATEN_MINI_MARK : MINI_MARK, x, y);
            case BOSS -> drawMark(g, s.beaten() ? BEATEN_MARK : BOSS_MARK, x, y);
            case GATE -> {
                g.setColor(s.beaten() ? Ui.GRAY : s.route() ? Ui.GOLD : SIDE_GATE);
                g.fillRect(x - 3, y - 3, 7, 7);
                g.setColor(Ui.BLACK);
                g.drawRect(x - 3, y - 3, 7, 7);
            }
        }
    }

    private static void drawZoneName(Gfx g, World w, Landmarks.Spot boss, int x, int y) {
        int z = boss.zone();
        SaveData save = SaveData.get();
        boolean known = w.fog == null || z < save.zoneSeen.length && save.zoneSeen[z];
        boolean dark = w.mode instanceof AdventureMode adv && adv.darkPath().isDark(z);
        Ui.text(g, (z + 1) + ". " + (known ? w.host.tileM.regions.info.names[z] : "???") + (dark ? ", in the shadow" : ""), x + 11, y + 4, TextStyle.SMALL_BOLD,
                dark ? DarkPath.COLOR : boss.beaten() ? Ui.MUTED : Ui.TEXT);
    }

    // Bosses and mini bosses are skulls that grow with the danger. # outline, o skull, h horn, y eye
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
    private static final int MINI_MARK = 0, BOSS_MARK = 1, BEATEN_MARK = 2, BEATEN_MINI_MARK = 3;
    private static final Pixels[] MARK_PIXELS = {mark(MINI_SKULL, MINI_BOSS, null, null),
            mark(BOSS_SKULL, BOSS, Rgb.of(250, 235, 195), Rgb.of(255, 235, 90)), mark(BOSS_SKULL, Ui.GRAY, Ui.LIGHT_GRAY, Ui.BLACK),
            mark(MINI_SKULL, Ui.GRAY, null, null)};
    /** The marks as the platform's pictures, made on first use. */
    private static final Sprite[] MARKS = new Sprite[MARK_PIXELS.length];

    private static Pixels mark(String[] rows, Rgb skull, Rgb horn, Rgb eye) {
        Pixels img = new Pixels(rows[0].length(), rows.length);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                Rgb c = switch (rows[y].charAt(x)) {
                    case '#' -> Ui.BLACK;
                    case 'o' -> skull;
                    case 'h' -> horn;
                    case 'y' -> eye;
                    default -> null;
                };
                if (c != null) {
                    img.set(x, y, c.argb);
                }
            }
        }
        return img;
    }

    /** A mark centred on (x, y). */
    private static void drawMark(Gfx g, int kind, int x, int y) {
        Sprite mark = MARKS[kind];
        if (mark == null) {
            mark = MARKS[kind] = g.art().picture(MARK_PIXELS[kind], false);
        }
        g.drawImage(mark, x - mark.getWidth() / 2, y - mark.getHeight() / 2);
    }

    /** A small bird (a "v" over a dot) for the merchant flocks. */
    private static void drawBirdMark(Gfx g, int x, int y, Rgb c, int s) {
        g.setColor(Ui.BLACK);
        g.fillOval(x - s / 2 - 1, y - s / 2 - 1, s + 2, s + 2);
        g.setColor(c);
        g.fillOval(x - s / 2, y - s / 2, s, s);
        g.setStroke(1.5f);
        g.drawPolyline(new int[]{x - s, x - s / 3, x, x + s / 3, x + s}, new int[]{y - s, y - s - 2, y - s / 2 - 2, y - s - 2, y - s}, 5);
    }

    /** A rival bot shaman's mark: a dot in its colour, ringed green for an ally or red when hostile, its name on the world map. */
    private static void drawRival(Gfx g, World w, BotShaman b, int x, int y, int r, boolean name) {
        g.setColor(Ui.BLACK);
        g.fillOval(x - r - 1, y - r - 1, 2 * r + 3, 2 * r + 3);
        g.setColor(b.color);
        g.fillOval(x - r, y - r, 2 * r + 1, 2 * r + 1);
        boolean ally = w.diplomacy.allied(b.team, Unit.TEAM_PLAYER), hostile = w.diplomacy.hostile(b.team, Unit.TEAM_PLAYER);
        if (ally || hostile) {
            g.setColor(ally ? Rgb.of(130, 230, 140) : Rgb.of(255, 90, 70));
            g.drawOval(x - r - 3, y - r - 3, 2 * r + 6, 2 * r + 6);
        }
        if (name) {
            Ui.text(g, b.name + " Lv " + b.level, x + r + 5, y + 4, TextStyle.SMALL, b.color);
        }
    }

    /** Debug mode with the overlays on (F10): every creature is on the minimap and the world map, whatever the fog. */
    public static boolean showAll() {
        return Shown.is("show.map_all_creatures", null);
    }

    /** Wild creature dot on the debug layer. */
    private static final Rgb WILD = Rgb.of(230, 230, 230);
    private static final Rgb FLAME = Rgb.of(255, 170, 60);

    /**
     * Debug layer: every living creature (wild light grey, elites gold, mini bosses orange, bosses red, rivals' creatures in
     * their colour, your army green), every rival shaman with its name, the merchant flocks and the phoenix, at x0 + (tile - src)
     * * scale. Reads only: no sighting is noted. Returns how many creatures.
     */
    private static int drawAllUnits(Gfx g, World w, int x0, int y0, double scale, double srcX, double srcY, boolean names) {
        int n = 0;
        for (Unit u : w.units) {
            if (u.dead || u.isPlayer) {
                continue;
            }
            int ux = x0 + (int) ((u.x / w.ts - srcX) * scale), uy = y0 + (int) ((u.y / w.ts - srcY) * scale);
            n++;
            if (u.boss) {
                g.setColor(u.type != null && u.type.isZoneBoss() ? BOSS : MINI_BOSS);
                g.fillOval(ux - 3, uy - 3, 7, 7);
            } else {
                g.setColor(u.team == Unit.TEAM_PLAYER ? (u.hero ? HERO : ARMY) : u.bot != null ? u.bot.color : u.elite ? ELITE : WILD);
                int s = u.elite ? 3 : 2;
                g.fillRect(ux - 1, uy - 1, s, s);
            }
        }
        for (BotShaman b : w.bots) {
            if (b.unit != null && !b.dead) {
                drawRival(g, w, b, x0 + (int) ((b.unit.x / w.ts - srcX) * scale), y0 + (int) ((b.unit.y / w.ts - srcY) * scale),
                        names ? 4 : 3, names);
            }
        }
        return w.mode instanceof AdventureMode adv ? n + drawAllFlyers(g, w, adv, new View(x0, y0, srcX, srcY, scale, w.ts), names) : n;
    }

    /** The merchant flocks and the phoenix wherever they are: they live outside the world's units. Returns the creatures not counted yet. */
    private static int drawAllFlyers(Gfx g, World w, AdventureMode adv, View v, boolean names) {
        Merchants m = adv.merchants();
        for (int f = 0; f < Merchants.FLOCKS; f++) {
            if (m.isPlaced(f)) {
                drawBirdMark(g, v.x(m.x(f)), v.y(m.y(f)), Merchants.COLORS[f], 4);
            }
        }
        Phoenix ph = adv.phoenix();
        if (ph.state() == Phoenix.State.DEAD) {
            return 0;
        }
        int x = v.x(ph.x()), y = v.y(ph.y());
        drawFlameMark(g, x, y);
        if (names) {
            Ui.text(g, ph.type.displayName + (ph.state() == Phoenix.State.FLYING ? ", flying" : ", perched"), x + 9, y + 4, TextStyle.SMALL, FLAME);
        }
        return ph.unit() == null ? 1 : 0;      // close to the shaman it is one of the units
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

    /** Where the map drawn shows a place: a part of the world from tile (col0, row0) at (x0, y0), `scale` pixels a tile of ts. */
    private record View(int x0, int y0, double col0, double row0, double scale, int ts) {
        double right(double worldX) {
            return (worldX / ts - col0) * scale;
        }

        double down(double worldY) {
            return (worldY / ts - row0) * scale;
        }

        int x(double worldX) {
            return x0 + (int) right(worldX);
        }

        int y(double worldY) {
            return y0 + (int) down(worldY);
        }
    }

    /** The zone just won, while the small map shows it. */
    private static ZoneReveal won(World w) {
        return w.mode instanceof AdventureMode adv && Shown.is("show.map_zone_won", w) ? adv.exploration().reveal(w.time) : null;
    }

    /** The side of the small map, pixels: larger while it shows a zone just won. */
    int side(World w) {
        ZoneReveal won = mode == 0 ? won(w) : null;
        return SMALL + (won == null ? 0 : (int) (won.open(w.time) * Math.max(0, Math.min(WON, w.host.screenHeight * WON_SHARE) - SMALL)));
    }

    /** The part of the world the small map shows {first column, first row, columns, rows}: all of it when it is small, or around the shaman. */
    private static double[] aroundShaman(World w) {
        var tm = w.host.tileM;
        if (Math.max(tm.getMaxWorldCol(), tm.getMaxWorldRow()) <= LOCAL_TILES || w.player == null) {
            return new double[]{0, 0, tm.getMaxWorldCol(), tm.getMaxWorldRow()};
        }
        return inside(w, new double[]{w.player.x / w.ts - LOCAL_TILES / 2.0, w.player.y / w.ts - LOCAL_TILES / 2.0, LOCAL_TILES, LOCAL_TILES});
    }

    /** That part of the world, cut and pushed so that it does not go past the world's edges. */
    private static double[] inside(World w, double[] part) {
        double cols = w.host.tileM.getMaxWorldCol(), rows = w.host.tileM.getMaxWorldRow();
        double width = Math.min(cols, part[2]), height = Math.min(rows, part[3]);
        return new double[]{Math.max(0, Math.min(cols - width, part[0])), Math.max(0, Math.min(rows - height, part[1])), width, height};
    }

    public void draw(Gfx g, World w) {
        var tm = w.host.tileM;
        if (mode == 2 || tm.getMaxWorldCol() == 0) {
            return;
        }
        refresh(g, w);
        readRules(w);
        if (mode == 1) {
            drawWorldMap(g, w);
            return;
        }
        ZoneReveal won = won(w);
        double[] part = won == null ? aroundShaman(w) : inside(w, won.window(aroundShaman(w), w.time));
        double srcX = part[0], srcY = part[1], srcW = part[2], srcH = part[3];
        double scale = Math.min(side(w) / srcW, side(w) / srcH);
        int tpp = tilesPerPixel(w), dw = (int) (srcW * scale), dh = (int) (srcH * scale);
        int x0 = w.host.screenWidth - dw - 12, y0 = w.host.screenHeight - dh - 34;
        g.setColor(Ui.PANEL);
        g.fillRect(x0 - 4, y0 - 4, dw + 8, dh + 8);
        g.drawImage(picture(g, w), x0, y0, x0 + dw, y0 + dh,
                (int) (srcX / tpp), (int) (srcY / tpp), (int) ((srcX + srcW) / tpp), (int) ((srcY + srcH) / tpp));
        g.setColor(0, 0, 0, 60);
        g.fillRect(x0, y0, dw, dh);
        g.setColor(Ui.PANEL_BORDER);
        g.setStroke(1.5f);
        g.drawRect(x0 - 4, y0 - 4, dw + 8, dh + 8);

        View v = new View(x0, y0, srcX, srcY, scale, w.ts);
        Object oldClip = g.getClip();
        g.clipRect(x0, y0, dw, dh);
        if (tm.isStreamed()) {
            drawSpots(g, w, x0 - srcX * scale, y0 - srcY * scale, scale, false);
        }
        for (BotShaman b : w.bots) {
            if (marksRivals && b.unit != null && !b.dead && inSight(w, b.unit)) {
                drawRival(g, w, b, v.x(b.unit.x), v.y(b.unit.y), 3, false);
            }
        }
        for (Unit u : w.units) {
            if (!u.dead && !u.isPlayer && (u.team == Unit.TEAM_PLAYER || inSight(w, u))) {
                drawUnit(g, w, u, v);
            }
        }
        if (w.mode instanceof AdventureMode adv) {
            drawHuts(g, adv, v, 3);
            drawNewQuests(g, w, adv, v);
            if (w.player != null && marksMerchants) {
                drawFlyers(g, w, adv, v);
            }
        }
        if (showAll()) {
            drawAllUnits(g, w, x0, y0, scale, srcX, srcY, false);
        }
        if (won != null) {
            won.draw(g, x0 - srcX * scale, y0 - srcY * scale, scale, w.time);
        }
        g.setColor(VIEW);
        g.drawRect(v.x(w.camera.getCameraWorldX()), v.y(w.camera.getCameraWorldY()),
                (int) (w.host.screenWidth * (scale / w.ts)), (int) (w.host.screenHeight * (scale / w.ts)));
        drawKnownFlock(g, w, v, new int[]{x0, y0, dw, dh});
        drawQuest(g, w, v, x0, y0, dw, dh);
        drawPlayer(g, w, v, 3);
        g.setClip(oldClip);
    }

    private static boolean marksGuard(World w, Unit u) {
        return Shown.is((u.elite ? Landmarks.Kind.ELITE : u.type != null && u.type.isZoneBoss() ? Landmarks.Kind.BOSS : Landmarks.Kind.MINI_BOSS).shown, w);
    }

    /** A creature on the minimap: the player's side, a rival's in its colour, wild bosses and elites. */
    private void drawUnit(Gfx g, World w, Unit u, View v) {
        int x = v.x(u.x), y = v.y(u.y);
        if (u.isVillager() || u.team == Unit.TEAM_PLAYER ? !marksArmy : u.bot != null ? !marksRivals : !marksGuard(w, u)) {
            return;
        }
        if (u.team == Unit.TEAM_PLAYER || u.bot != null) {
            g.setColor(u.team != Unit.TEAM_PLAYER ? u.bot.color : u.hero ? HERO : ARMY);
            g.fillRect(x - 1, y - 1, 2, 2);
        } else if (u.boss && u.type != null && !u.type.isLegend()) {
            // On its spot while it guards it, so it covers the mark already there (drawSpots)
            boolean guards = u.pack != null && !u.pack.roams && !u.pack.hunting && !u.pack.away;
            drawMark(g, u.type.isZoneBoss() ? BOSS_MARK : MINI_MARK,
                    (int) (v.x0 + v.right(guards ? u.pack.homeX : u.x)), (int) (v.y0 + v.down(guards ? u.pack.homeY : u.y)));
        } else if (u.boss) {
            g.setColor(BOSS);
            g.fillOval(x - 3, y - 3, 7, 7);
        } else if (u.elite) {
            g.setColor(ELITE);
            g.fillRect(x - 1, y - 1, 3, 3);
        }
    }

    /** Camp huts (heroes are changed there). */
    private void drawHuts(Gfx g, AdventureMode adv, View v, int size) {
        for (double[] h : marksHuts ? adv.huts() : List.<double[]>of()) {
            drawHutMark(g, v.x(h[0]), v.y(h[1]), size);
        }
    }

    /** A ! over a village of a zone the player knows, while somebody there has a quest to give. */
    private static void drawNewQuests(Gfx g, World w, AdventureMode adv, View v) {
        double[] hut = adv.huts().get(0);
        if (Shown.is("show.map_new_quests", w) && adv.village().calls() && SaveData.get().zoneSeen[Math.max(0, adv.zoneAt(hut[0], hut[1]))]) {
            Ui.textCentered(g, "!", v.x(hut[0]), v.y(hut[1]) - 8, TextStyle.H2, QUEST);
        }
    }

    /** Merchant flocks close by (roosting or flying over), and the Ashborn Phoenix close by, a flame dot. */
    private void drawFlyers(Gfx g, World w, AdventureMode adv, View v) {
        Merchants m = adv.merchants();
        for (int f = 0; f < Merchants.FLOCKS; f++) {
            if (f != Merchants.ALWAYS_KNOWN && m.isPlaced(f) && w.player.distanceTo(m.x(f), m.y(f)) <= NEAR_FLOCK_TILES * w.ts) {
                drawBirdMark(g, v.x(m.x(f)), v.y(m.y(f)), Merchants.COLORS[f], 4);
            }
        }
        Phoenix ph = adv.phoenix();
        if (ph != null && ph.nearShaman(NEAR_FLOCK_TILES * w.ts)) {
            drawFlameMark(g, v.x(ph.x()), v.y(ph.y()));
        }
    }

    /** The flock that is always known, at the edge of the map when it is farther. */
    private void drawKnownFlock(Gfx g, World w, View v, int[] at) {
        int f = Merchants.ALWAYS_KNOWN;
        if (marksMerchants && w.player != null && w.mode instanceof AdventureMode adv && adv.merchants().isPlaced(f)) {
            int x = Math.clamp(v.x(adv.merchants().x(f)), at[0] + 8, at[0] + at[2] - 8), y = Math.clamp(v.y(adv.merchants().y(f)), at[1] + 9, at[1] + at[3] - 6);
            drawBirdMark(g, x, y, Merchants.COLORS[f], 4);
        }
    }

    /** Where the quest followed leads, a diamond; at the edge of the map drawn there when it is farther. */
    private static void drawQuest(Gfx g, World w, View v, int left, int top, int width, int height) {
        if (!(w.mode instanceof AdventureMode adv) || !Shown.is("show.map_quest", w)) {
            return;
        }
        int r = 6 + (int) Math.round(Math.sin(w.time * 4));
        for (double[] at : adv.quests().places()) {
            drawDiamond(g, Math.clamp(v.x(at[0]), left + 9, left + width - 9), Math.clamp(v.y(at[1]), top + 9, top + height - 9), r);
        }
    }

    private static void drawDiamond(Gfx g, int x, int y, int r) {
        g.setColor(Ui.BLACK);
        g.fillPolygon(new int[]{x - r - 2, x, x + r + 2, x}, new int[]{y, y - r - 2, y, y + r + 2}, 4);
        g.setColor(QUEST);
        g.fillPolygon(new int[]{x - r, x, x + r, x}, new int[]{y, y - r, y, y + r}, 4);
    }

    /** The phoenix. */
    private static void drawFlameMark(Gfx g, int x, int y) {
        g.setColor(255, 120, 30);
        g.fillOval(x - 4, y - 4, 9, 9);
        g.setColor(255, 230, 120);
        g.fillOval(x - 2, y - 2, 4, 4);
    }

    private static void drawPlayer(Gfx g, World w, View v, int r) {
        if (w.player == null || w.player.dead) {
            return;
        }
        int x = v.x(w.player.x), y = v.y(w.player.y);
        g.setColor(Ui.WHITE);
        g.fillOval(x - r, y - r, 2 * r, 2 * r);
        g.setColor(Ui.BLACK);
        g.drawOval(x - r, y - r, 2 * r, 2 * r);
    }

    private void drawWorldMap(Gfx g, World w) {
        var tm = w.host.tileM;
        Ui.dim(g, w.host.screenWidth, w.host.screenHeight, 170);
        frameMap(w);
        double scale = frameScale;
        int x0 = frameX, y0 = frameY;
        // Marks are placed at ox + col * scale, oy + row * scale
        int ox = x0 - (int) Math.round(frameCol0 * scale), oy = y0 - (int) Math.round(frameRow0 * scale);
        View v = new View(ox, oy, 0, 0, scale, w.ts);
        Object oldClip = g.getClip();
        g.clipRect(x0, y0, frameW, frameH);
        g.drawImage(picture(g, w), ox, oy, (int) Math.round(tm.getMaxWorldCol() * scale), (int) Math.round(tm.getMaxWorldRow() * scale));
        g.setClip(oldClip);
        g.setColor(Ui.PANEL_BORDER);
        g.setStroke(2f);
        g.drawRect(x0, y0, frameW, frameH);
        mapTitle(g, w);
        g.clipRect(x0, y0, frameW, frameH);
        if (tm.isStreamed()) {
            drawSpots(g, w, ox, oy, scale, true);
            if (w.mode instanceof AdventureMode adv) {
                drawHuts(g, adv, v, 4);
                drawNewQuests(g, w, adv, v);
                if (marksMerchants) {
                    drawRoosts(g, adv.merchants(), ox, oy, scale);
                }
            }
        }
        if (marksRivals) {
            drawRivals(g, w, v);
        }
        if (showAll()) {
            int shown = drawAllUnits(g, w, ox, oy, scale, 0, 0, true);
            Ui.text(g, "Debug (F10): all " + shown + " creatures shown", x0 + 8, y0 + 16, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        drawQuest(g, w, v, x0, y0, frameW, frameH);
        drawPlayer(g, w, v, 5);
        g.setClip(oldClip);
    }

    /** Where the world map stands on the screen and which part of the world it shows (frameX... frameScale). */
    private void frameMap(World w) {
        int cols = w.host.tileM.getMaxWorldCol(), rows = w.host.tileM.getMaxWorldRow();
        double base = Math.min((w.host.screenWidth - 60) / (double) cols, (w.host.screenHeight - 90) / (double) rows);
        frameW = (int) (cols * base);
        frameH = (int) (rows * base);
        frameX = (w.host.screenWidth - frameW) / 2;
        frameY = (w.host.screenHeight - frameH) / 2 + 10;
        // Zoom: the view is centred on viewCol / viewRow (the shaman when the map opens), kept inside the world
        if (recentre && w.player != null) {
            viewCol = w.player.x / w.ts;
            viewRow = w.player.y / w.ts;
        }
        recentre = false;
        frameScale = base * zoom;
        double halfW = frameW / frameScale / 2, halfH = frameH / frameScale / 2;
        // The view kept inside the world (the wanted centre is kept, so zooming in again goes back to it)
        frameCol0 = Math.max(halfW, Math.min(cols - halfW, viewCol)) - halfW;
        frameRow0 = Math.max(halfH, Math.min(rows - halfH, viewRow)) - halfH;
    }

    private void mapTitle(Gfx g, World w) {
        String title = w.host.input.touch ? "World map" : "World map  [" + w.host.input.name(Action.MAP) + "]";
        String hint = String.format(Locale.ROOT, w.host.input.touch ? "Zoom x%.1f  (two fingers, one to move)"
                : "Zoom x%.1f  (wheel, %s / %s, drag to move)", zoom, w.host.input.name(Action.MAP_ZOOM_IN), w.host.input.name(Action.MAP_ZOOM_OUT));
        Ui.text(g, title, frameX, frameY - 8, TextStyle.H2, Ui.GOLD);
        if (Shown.is("show.map_hint", w)) {       // to the map's right edge, or past it in a small window: never on the title
            int fromRight = frameX + frameW - g.stringWidth(TextStyle.SMALL, hint), afterTitle = frameX + g.stringWidth(TextStyle.H2, title) + 14;
            Ui.text(g, hint, Math.max(fromRight, afterTitle), frameY - 8, TextStyle.SMALL, Ui.MUTED);
        }
    }

    /** Merchant roosts found this season (or shown by a Roost Chart). */
    private void drawRoosts(Gfx g, Merchants m, int ox, int oy, double scale) {
        SaveData save = SaveData.get();
        long season = Weather.seasonIndex(save.calendar);
        for (int f = 0; f < Merchants.FLOCKS; f++) {
            boolean found = f == Merchants.ALWAYS_KNOWN || save.roostSeason == season && (save.roostSeen & (1 << f)) != 0;
            int[] r = found ? m.roostOf(f, season) : null;
            if (r != null) {
                int x = ox + (int) (r[2] * scale), y = oy + (int) (r[3] * scale);
                drawBirdMark(g, x, y, Merchants.COLORS[f], 6);
                Ui.text(g, Merchants.NAMES[f] + (m.isFlying(f) ? " (on the way)" : ""), x + 9, y + 4, TextStyle.SMALL, Merchants.COLORS[f]);
            }
        }
    }

    /** Rival shamans where they were last seen (live while in sight). */
    private void drawRivals(Gfx g, World w, View v) {
        List<int[]> labels = new ArrayList<>();
        for (BotShaman b : w.bots) {
            boolean live = b.unit != null && !b.dead && inSight(w, b.unit);
            if (live) {
                b.noteSeen();
            }
            if (Double.isNaN(b.seenX)) {
                continue;
            }
            int x = v.x(b.seenX), y = v.y(b.seenY), labelY = freeLine(labels, x, y);
            labels.add(new int[]{x, labelY});
            if (live) {
                drawRival(g, w, b, x, y, 4, false);
                Ui.text(g, b.name + " Lv " + b.level, x + 9, labelY + 4, TextStyle.SMALL, b.color);
            } else {
                // An old sighting: a hollow, faded marker with its age
                Rgb faded = Rgb.of(b.color.red(), b.color.green(), b.color.blue(), 150);
                g.setColor(0, 0, 0, 150);
                g.drawOval(x - 5, y - 5, 10, 10);
                g.setColor(faded);
                g.drawOval(x - 4, y - 4, 8, 8);
                g.drawOval(x - 3, y - 3, 6, 6);
                Ui.text(g, b.name + " Lv " + b.seenLevel + ", seen " + ago(w.time - b.seenAt), x + 9, labelY + 4, TextStyle.SMALL, faded);
            }
        }
    }

    /** Names of shamans standing together are stacked: the first line from y on with no other name beside it. */
    private static int freeLine(List<int[]> labels, int x, int y) {
        for (boolean moved = true; moved; ) {
            moved = false;
            for (int[] l : labels) {
                if (Math.abs(l[0] - x) < 90 && Math.abs(l[1] - y) < 13) {
                    y = l[1] + 13;
                    moved = true;
                }
            }
        }
        return y;
    }
}
