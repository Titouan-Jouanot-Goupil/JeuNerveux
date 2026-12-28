package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.UiFile;
import com.example.app.game.Achievements;
import com.example.app.game.AdventureMode;
import com.example.app.game.Exploration;
import com.example.app.game.FogMap;
import com.example.app.game.Merchants;
import com.example.app.game.Minimap;
import com.example.app.game.ModeHud;
import com.example.app.game.Person;
import com.example.app.game.Phoenix;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.ZoneReveal;
import com.example.app.world.WorldInfo;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** What the maps mark. */
final class MapTest {

    private final HeadlessApp app = HeadlessApp.adventure(SaveData.create(6));
    private final World w = app.world();

    @Check("a map whose picture cannot be read stays black and says so, one time")
    void unreadableMap() {
        Drawn drawn = new Drawn();       // its overview gives no picture
        w.events.clear();
        Minimap.of(w).draw(drawn.gfx, w);
        Minimap.of(w).draw(drawn.gfx, w);
        same("told", 1L, w.events.stream().filter(e -> e.text().contains("map")).count());
        isTrue("drawn all the same", drawn.calls.stream().anyMatch(c -> c.startsWith("drawImage")));
    }

    @Check("a damaged file of the island is told to the player: his beaten zones stay in the fog for that reason")
    void damagedIsland() throws Exception {
        AdventureMode adv = (AdventureMode) w.mode;
        Path dir = Files.createTempDirectory("island");
        WorldInfo damaged = new WorldInfo(dir);
        damaged.cols = damaged.rows = 256;
        damaged.zones = 1;
        Files.write(dir.resolve("r_0_0.bin"), new byte[]{1, 2, 3});
        var made = Exploration.class.getDeclaredConstructor(FogMap.class, WorldInfo.class);
        made.setAccessible(true);
        Exploration unread = made.newInstance(w.fog, damaged);
        var kept = AdventureMode.class.getDeclaredField("exploration");
        kept.setAccessible(true);
        kept.set(adv, unread);
        boolean told = false;
        for (int i = 0; i < 400 && !told; i++) {
            Thread.sleep(5);
            app.steps(1);
            told = hud().contains("island is damaged");
        }
        isTrue("told", told);
    }

    /** The marks the world map draws, zoomed out: how many of each kind of call, whatever the place. */
    private Drawn worldMap() {
        Drawn drawn = new Drawn();
        Minimap map = Minimap.of(w);
        map.closeWorldMap();
        map.cycle(true);
        map.draw(drawn.gfx, w);
        return drawn;
    }

    private static long hints(Drawn drawn) {
        return drawn.calls.stream().filter(c -> c.startsWith("drawString ?")).count() / 2;     // the mark and its shadow
    }

    private int landmarks(int zone) {
        WorldInfo info = ((AdventureMode) w.mode).info();
        int n = 1 + info.eliteSpotsOf(zone).length;
        for (WorldInfo.Gate g : info.gates) {
            n += (g.a == zone || g.b == zone ? 1 : 0) + (g.a == zone && !g.route ? 1 : 0);
        }
        for (WorldInfo.Gate g : info.lairs) {
            n += g.a == zone ? 1 : 0;
        }
        return n;
    }

    private void darken(boolean... entered) {
        WorldInfo info = ((AdventureMode) w.mode).info();
        w.fog = new FogMap(info.cols, info.rows, info.layoutHash);
        boolean[] seen = SaveData.get().zoneSeen;
        Arrays.fill(seen, false);
        System.arraycopy(entered, 0, seen, 0, entered.length);
    }

    @Check("each interest point of a zone entered is on the map, a question mark in the dark; none of the others")
    void hintsOfTheZonesEntered() {
        darken(true);
        same("zone 1 entered", (long) landmarks(0), hints(worldMap()));
        darken();
        same("no zone entered", 0L, hints(worldMap()));
    }

    @Check("both maps show a ! at the village while somebody there has a quest to give, no longer once all are given")
    void newQuests() {
        AdventureMode mode = (AdventureMode) w.mode;
        double[] hut = mode.huts().get(0);
        w.player.setPosition(hut[0] + w.ts, hut[1] + w.ts);
        app.steps(2);
        same("the world map", 1L, news(worldMap()));
        same("the minimap", 1L, news(minimap()));
        isTrue("given", Talking.ask(mode, Person.ELDER, "accept:friends") && Talking.ask(mode, Person.TRAINER, "accept:trials") && Talking.ask(mode, Person.KEEPER, "accept:button"));
        app.steps(2);
        same("all given", 0L, news(worldMap()));
        same("nor here", 0L, news(minimap()));
    }

    private Drawn minimap() {
        Drawn drawn = new Drawn();
        Minimap map = Minimap.of(w);
        map.closeWorldMap();
        map.draw(drawn.gfx, w);
        return drawn;
    }

    private static long news(Drawn drawn) {
        return drawn.calls.stream().filter(c -> c.startsWith("drawString ! ")).count() / 2;     // the mark and its shadow
    }

    @Check("where the maps mark each kind of point is the UI file's choice: nothing in the dark, or every zone's")
    void groundsOfTheMarks() {
        darken(true);
        UiFile.apply(Map.of("map.elites", "explored|glimpsed", "map.gates", "never", "map.mini_bosses", "never"));
        same("the boss alone", 1L, hints(worldMap()));
        UiFile.apply(Map.of("map.elites", "never", "map.gates", "never", "map.mini_bosses", "never", "map.bosses", "anywhere"));
        same("the boss of every zone", (long) ((AdventureMode) w.mode).info().zones, hints(worldMap()));
        UiFile.apply(Map.of("show.map_bosses", "never", "show.map_elites", "never", "show.map_mini_bosses", "never", "show.map_gates", "never"));
        same("no mark at all", 0L, hints(worldMap()));
        UiFile.apply(Map.of());
    }

    @Check("the zones' names are on the world map wherever the bosses are marked, for the zones the player knows")
    void namesWithoutTheMarks() {
        darken(true);
        String[] names = ((AdventureMode) w.mode).info().names;
        for (String bosses : List.of("entered", "never")) {
            UiFile.apply(Map.of("map.bosses", bosses));
            String map = String.join("\n", worldMap().calls);
            isTrue("bosses " + bosses, map.contains(names[0]) && !map.contains(names[1]));
        }
        UiFile.apply(Map.of());
    }

    @Check("the panel of the gates' keys leaves the world map alone")
    void noKeysOverTheMap() {
        SaveData.get().keys[((AdventureMode) w.mode).info().gates.getFirst().id] = 0.5;
        isTrue("beside the minimap", hud().contains("1/2 to "));
        while (!Minimap.of(w).isWorldMap()) {
            Minimap.of(w).cycle(true);
        }
        isTrue("not over the world map", !hud().contains("1/2 to "));
    }

    @Check("the keys of two side gates to one zone do not read the same")
    void twoKeysToOneZone() {
        AdventureMode mode = (AdventureMode) w.mode;
        List<WorldInfo.Gate> toPeaks = mode.info().gates.stream().filter(g -> !g.route && g.b == 5).toList();
        same("side gates to zone 6", 2, toPeaks.size());
        String[] names = mode.info().names;
        same("places", toPeaks.stream().map(g -> names[5] + " from zone " + (g.a + 1)).toList(), mode.keys().places(toPeaks));
        same("one alone", List.of(names[5]), mode.keys().places(toPeaks.subList(0, 1)));
    }

    private String hud() {
        Drawn drawn = new Drawn();
        ModeHud.drawHud(w.mode, drawn.gfx);
        return String.join("\n", drawn.calls);
    }

    @Check("a beaten mini boss and a beaten boss stay on the map")
    void beatenStay() {
        darken(true);
        long before = hints(worldMap());
        SaveData.get().bossDefeated[0] = true;
        ((AdventureMode) w.mode).debugOpenGates();
        same("as many marks as before", before, hints(worldMap()));
    }

    @Check("when the player beats a zone's boss, the whole zone is glimpsed, and only glimpsed")
    void zoneOfABeatenBoss() throws InterruptedException {
        AdventureMode mode = (AdventureMode) w.mode;
        WorldInfo info = mode.info();
        waitForZones();
        w.player.setPosition((info.boss[0][0] + 4) * w.ts, info.boss[0][1] * w.ts);
        app.steps(60);
        Unit boss = w.units.stream().filter(u -> u.type != null && u.type.isZoneBoss() && !u.dead).findFirst().orElseThrow();
        int[] far = info.eliteSpotsOf(0)[0], other = info.boss[1];
        isTrue("dark before", !w.fog.isGlimpsedTile(far[0], far[1]) && !w.fog.isGlimpsedTile(other[0], other[1]));
        w.damage(boss, 2 * boss.maxToughness(), w.player);
        app.steps(1);
        isTrue("glimpsed", w.fog.isGlimpsedTile(far[0], far[1]));
        isTrue("not explored", !w.fog.isExploredTile(far[0], far[1]));
        isTrue("the next zone stays dark", !w.fog.isGlimpsedTile(other[0], other[1]));
    }

    @Check("the small map shows it: the whole zone, its fog lifting from the boss outwards, then the shaman again")
    void fogOfAZoneWon() throws InterruptedException {
        AdventureMode mode = (AdventureMode) w.mode;
        waitForZones();
        w.player.setPosition((mode.info().boss[0][0] + 4) * w.ts, mode.info().boss[0][1] * w.ts);
        app.steps(60);
        isTrue("nothing before", mode.exploration().reveal(w.time) == null);
        Unit boss = w.units.stream().filter(u -> u.type != null && u.type.isZoneBoss() && !u.dead).findFirst().orElseThrow();
        w.damage(boss, 2 * boss.maxToughness(), w.player);
        app.steps(1);
        ZoneReveal shown = mode.exploration().reveal(w.time);
        same("all of its dark is still there", 1.0, shown.left(w.time));
        app.steps(60 * 2);
        double left = shown.left(w.time);
        isTrue("some is gone: " + left, left > 0.05 && left < 0.95);
        app.steps(60 * 2);
        same("then none", 0.0, shown.left(w.time));
        app.steps((int) (60 * ZoneReveal.SECONDS));
        isTrue("over", mode.exploration().reveal(w.time) == null);
    }

    private void waitForZones() throws InterruptedException {
        AdventureMode mode = (AdventureMode) w.mode;
        w.fog.reveal(w.player.x / w.ts, w.player.y / w.ts, FogMap.VISION);
        for (int i = 0; i < 1000 && mode.exploration().explored() == 0; i++) {
            Thread.sleep(10);       // the zones are read on their own thread
        }
        isTrue("the zones are read", mode.exploration().explored() > 0);
    }

    @Check("the explorer's achievements: the whole island seen through the fog, then all of it explored")
    void explorer() throws InterruptedException {
        AdventureMode mode = (AdventureMode) w.mode;
        waitForZones();
        app.steps(70);
        isTrue("not from the start", !Achievements.get().has(Achievements.Id.ALL_GLIMPSED));
        w.fog.glimpse(w.fog.cols * 2.0, w.fog.rows * 2.0, w.fog.cols * 4.0);
        app.steps(70);
        isTrue("seen", Achievements.get().has(Achievements.Id.ALL_GLIMPSED));
        isTrue("not explored yet", !Achievements.get().has(Achievements.Id.ALL_EXPLORED) && mode.exploration().explored() < 0.1);
        w.fog.reveal(w.fog.cols * 2.0, w.fog.rows * 2.0, w.fog.cols * 4.0);
        app.steps(70);
        isTrue("explored", Achievements.get().has(Achievements.Id.ALL_EXPLORED));
    }

    /** The debug layer of the world map, a pixel a tile: the texts it writes ("text @x,y"), then how many creatures it counts. */
    private List<String> allCreatures() throws ReflectiveOperationException {
        List<String> said = new ArrayList<>();
        Gfx g = (Gfx) Proxy.newProxyInstance(Gfx.class.getClassLoader(), new Class<?>[]{Gfx.class}, (map, method, a) -> {
            if (method.getName().equals("drawString")) {
                said.add(a[0] + " @" + a[1] + "," + a[2]);
            }
            return method.getReturnType() == int.class ? 0 : null;
        });
        var layer = Minimap.class.getDeclaredMethod("drawAllUnits", Gfx.class, World.class, int.class, int.class, double.class, double.class,
                double.class, boolean.class);
        layer.setAccessible(true);
        said.add("creatures " + layer.invoke(null, g, w, 0, 0, 1.0, 0.0, 0.0, true));
        return said;
    }

    private int creatures() {
        int n = 0;
        for (Unit u : w.units) {
            n += u.dead || u.isPlayer ? 0 : 1;
        }
        return n;
    }

    @Check("the debug layer of the maps shows the phoenix far from the shaman, perched, then moving as it flies")
    void phoenixOnTheMap() throws ReflectiveOperationException {
        Phoenix phoenix = ((AdventureMode) w.mode).phoenix();
        phoenix.perchNow(0, 1);
        isTrue("far from the shaman, not one of the units", phoenix.unit() == null);
        List<String> perched = allCreatures();
        int col = (int) (phoenix.x() / w.ts), row = (int) (phoenix.y() / w.ts);
        isTrue("perched where it is", perched.contains("Ashborn Phoenix, perched @" + (col + 9) + "," + (row + 4)));
        same("counted with the others", "creatures " + (creatures() + 1), perched.getLast());
        app.steps(60 * 20);
        same("it took off", Phoenix.State.FLYING, phoenix.state());
        int far = (int) (phoenix.x() / w.ts), low = (int) (phoenix.y() / w.ts);
        isTrue("it moved on the map", Math.hypot(far - col, low - row) > 100);
        isTrue("flying where it is", allCreatures().contains("Ashborn Phoenix, flying @" + (far + 9) + "," + (low + 4)));
    }

    @Check("the merchant birds of the first zones are on the world map wherever they are, the other flocks only once found")
    void birdsOfTheFirstZones() {
        SaveData.get().roostSeen = 0;
        List<String> calls = worldMap().calls;
        same("the first flock", 1L, marks(calls, Merchants.COLORS[0]));
        for (int f = 1; f < Merchants.FLOCKS; f++) {
            same("flock " + f, 0L, marks(calls, Merchants.COLORS[f]));
        }
    }

    private static long marks(List<String> calls, Rgb c) {
        long n = 0;
        for (int i = 1; i < calls.size(); i++) {
            n += calls.get(i).startsWith("fillOval") && calls.get(i - 1).equals("setColor " + c) ? 1 : 0;
        }
        return n;
    }

    @Check("a zone entered tells how dangerous it is in gold stars, one more each zone")
    void stars() {
        AdventureMode adv = (AdventureMode) w.mode;
        for (int zone : new int[]{1, 4}) {
            int[] at = adv.entrance(zone);
            w.player.setPosition((at[0] + 0.5) * w.ts, (at[1] + 0.5) * w.ts);
            app.steps(5);
            Drawn drawn = new Drawn();
            ModeHud.drawHud(adv, drawn.gfx);
            same("stars of zone " + (zone + 1), zone + 1L, drawn.calls.stream().filter(c -> c.startsWith("fillPolygon")).count() / 2);
            isTrue("no star written", drawn.calls.stream().noneMatch(c -> c.startsWith("drawString") && c.contains("*")));
        }
    }
}
