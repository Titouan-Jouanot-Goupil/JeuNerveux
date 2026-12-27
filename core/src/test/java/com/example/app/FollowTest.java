package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Army;
import com.example.app.game.HeroRoster;
import com.example.app.game.NearPath;
import com.example.app.game.SaveData;
import com.example.app.game.SharedPath;
import com.example.app.game.Unit;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** How an army finds its way to its shaman, the player's and a rival's. */
final class FollowTest {

    // ------------------------------------------------------------------ THE PATH

    private static final String[] LAND = {
            "..........",
            ".########.",
            ".#......#.",
            ".#.####.#.",
            ".#.#..#.#.",
            "...#..#...",
            ".#########",
            ".........."};

    private static boolean isWall(int col, int row) {
        return row < 0 || row >= LAND.length || col < 0 || col >= LAND[row].length() || LAND[row].charAt(col) == '#';
    }

    /** How many steps it is from there to the end of the path. */
    private static int steps(SharedPath path, int col, int row) {
        int n = 0;
        int[] at = {col, row};
        for (int[] next = path.next(col, row); !Arrays.equals(next, at); next = path.next(at[0], at[1])) {
            same("one tile further", 1, Math.abs(next[0] - at[0]) + Math.abs(next[1] - at[1]));
            isTrue("no wall on it", !isWall(next[0], next[1]));
            at = next;
            n++;
        }
        return n;
    }

    @Check("one path leads from the farthest creature to the shaman, the shortest one, and whoever stands beside it has its own from there")
    void path() {
        SharedPath path = new SharedPath();
        int[] shaman = {0, 7}, farthest = {7, 5}, onWay = {2, 2}, elsewhere = {5, 0};
        NearPath.Walls walls = FollowTest::isWall;
        isTrue("there is one", path.search(shaman, List.of(farthest, onWay, elsewhere), walls));
        same("the farthest one's", 15, steps(path, 7, 5));
        same("the one's on its way", 7, steps(path, 2, 2));
        same("the one's further on", 12, steps(path, 5, 0));
        same("the shaman's own", 0, steps(path, 0, 7));
        isTrue("none for who is shut in", !path.search(shaman, List.of(new int[]{4, 4}, onWay), walls) && !path.knows(4, 4));
        same("but for the others", 7, steps(path, 2, 2));
        isTrue("who stands in a wall gets out of it", path.search(shaman, List.of(new int[]{1, 3}), walls));
        same("out of the wall", 5, steps(path, 1, 3));
    }

    // ------------------------------------------------------------------ THE ARMY

    private static final AnimalType RAT = AnimalType.byId("rat"), MOSQUITO = AnimalType.byId("mosquito");

    private final HeadlessApp app;
    private final World w;
    private final AdventureMode mode;
    /** The rival whose army it is; null: the player's. */
    private final BotShaman rival;
    private final Map<Unit, double[]> before = new HashMap<>();
    /** Who moved over three tiles in one step; less than that is a crowd that pushes itself apart. */
    private int jumps;

    FollowTest() {
        this(0);
    }

    private FollowTest(int rivals) {
        SaveData save = SaveData.create(3);
        save.bots.setProperty("bots.count", "" + rivals);
        save.bots.setProperty("bots.personalities", "KIND");
        save.bots.setProperty("bots.maxStartZone", "1");
        app = HeadlessApp.adventure(save);
        w = app.world();
        mode = (AdventureMode) w.mode;
        rival = rivals == 0 ? null : w.bots.get(0);
        w.player.baseMaxHp = w.player.maxHp = w.player.hp = 1e12;
        w.army.cap = 30;
        new ArrayList<>(w.army.minions).forEach(w::removeUnit);
    }

    private List<Unit> all() {
        Army army = rival == null ? w.army : rival.army;
        return Stream.concat(army.heroes.stream(), army.minions.stream()).toList();
    }

    private Unit shaman() {
        return rival == null ? w.player : rival.unit;
    }

    private double[] middle(int col, int row) {
        isTrue("open ground at " + col + "," + row + ": else the island changed, look for another place", !app.tileM.isSolidTile(col, row));
        return new double[]{(col + 0.5) * w.ts, (row + 0.8) * w.ts};
    }

    /** The army there, those who fly a little further away, its shaman elsewhere. */
    private void apart(double[] army, double[] shaman) {
        app.steps(1);
        double further = 1 + 2 * w.ts / Math.hypot(army[0] - shaman[0], army[1] - shaman[1]);
        all().forEach(u -> u.setPosition(army[0], army[1]));
        all().stream().filter(u -> u.flying && all().size() > 1)
                .forEach(u -> u.setPosition(shaman[0] + further * (army[0] - shaman[0]), shaman[1] + further * (army[1] - shaman[1])));
        w.player.setPosition(shaman[0], shaman[1]);
        shaman().setPosition(shaman[0], shaman[1]);
        before.clear();
        jumps = 0;
    }

    /** That many seconds without anybody of the wild, or until the whole army is that near (tiles). */
    private void pass(double seconds, double near) {
        double[] stays = {shaman().x, shaman().y};
        for (int i = 0; i < seconds * 60 && !all().stream().allMatch(u -> u.distanceTo(shaman()) < near * w.ts); i++) {
            new ArrayList<WildPack>(w.packs).forEach(w::removePack);
            app.steps(1);
            shaman().setPosition(stays[0], stays[1]);       // a rival would walk on, to its prey
            for (Unit u : all()) {
                double[] was = before.put(u, new double[]{u.x, u.y});
                jumps += was != null && Math.hypot(was[0] - u.x, was[1] - u.y) > 3 * w.ts ? 1 : 0;
            }
        }
    }

    private String behind() {
        return all().stream().filter(u -> u.distanceTo(shaman()) >= 6 * w.ts).map(u -> u.type.id).collect(Collectors.joining(" "));
    }

    /** Thirty of a zone, who walk and who fly, and the five largest heroes. */
    private void crowd(int zone) {
        new ArrayList<>(w.army.minions).forEach(w::removeUnit);
        Stream.of(AnimalType.values()).forEach(w.heroes::recall);
        List<AnimalType> kinds = AnimalType.ofZone(zone).stream().filter(t -> !t.boss).toList();
        for (int i = 0; i < 30; i++) {
            w.addStartingMinion(kinds.get(i % kinds.size()));
        }
        Stream.of(AnimalType.values()).sorted(Comparator.comparingDouble((AnimalType t) -> -t.tamedSize())).limit(5).forEach(t -> {
            w.heroes.kills[t.ordinal()] = HeroRoster.killsForLevel(t, 3);
            w.heroes.deploy(t);
        });
    }

    @Check("an army left behind rocks and water finds its way round them to its shaman, the largest heroes too, through gaps one tile wide; nobody jumps there")
    void comes() {
        int[][] places = {{2, 751, 1223, 702, 1263}, {2, 675, 1018, 667, 1052}, {7, 1464, 675, 1504, 709}, {9, 1420, 1327, 1404, 1386}};
        for (int[] p : places) {
            crowd(p[0]);
            apart(middle(p[1], p[2]), middle(p[3], p[4]));
            same("the whole army", 35, all().size());
            isTrue("no straight way", !w.clearLine(all().get(0).x, all().get(0).y, w.player.x, w.player.y));
            pass(40, 6);
            same("still behind in zone " + (p[0] + 1), "", behind());
            same("jumps", 0, jumps);
        }
    }

    @Check("a rival's army finds its way round them to its own shaman as well, the largest creatures too, and jumps no more than the player's")
    void rivalComes() {
        new FollowTest(1).comesToRival();
    }

    private void comesToRival() {
        List<AnimalType> kinds = AnimalType.ofZone(2).stream().filter(t -> !t.boss).toList();
        for (int[] p : new int[][]{{751, 1223, 702, 1263}, {675, 1018, 667, 1052}, {1420, 1327, 1404, 1386}}) {
            double[] there = middle(p[2], p[3]);
            w.player.setPosition(there[0], there[1]);
            if (rival.unit == null) {
                app.steps(90);                                          // before that no rival stands in the world
                rival.stored.clear();
                IntStream.range(0, 9).forEach(i -> rival.stored.add(kinds.get(i % kinds.size())));
                Stream.of(AnimalType.values()).sorted(Comparator.comparingDouble(t -> -t.tamedSize())).limit(3).forEach(rival.stored::add);
            }
            rival.x = there[0];
            rival.y = there[1];
            if (rival.unit == null) {
                app.steps(1);
                rival.unit.baseMaxHp = rival.unit.maxHp = rival.unit.hp = 1e12;
            }
            rival.unit.setPosition(there[0], there[1]);
            apart(middle(p[0], p[1]), there);
            same("its whole army", 12, all().size());
            all().forEach(u -> before.put(u, new double[]{u.x, u.y}));      // the first step counts: so few hardly push each other
            isTrue("no straight way", !w.clearLine(all().get(0).x, all().get(0).y, rival.unit.x, rival.unit.y));
            pass(40, 6);
            same("still behind", "", behind());
            same("jumps", 0, jumps);
        }
    }

    @Check("the largest hero of any shaman passes where one tile is open, a rival's as well as the player's; a wild creature that large does not")
    void gap() {
        int col = 0, row = 1300;
        for (int i = 0; !isGap(col, row); i++) {
            isTrue("a gap between two rocks, else the island changed", i < 400 * 400);
            col = 1200 + i % 400;
            row = 1100 + i / 400;
        }
        AnimalType largest = Stream.of(AnimalType.values()).filter(t -> !new Unit(t, 0, w.ts).flying).max(Comparator.comparingDouble(AnimalType::tamedSize)).orElseThrow();
        double[] there = middle(col, row);
        for (int team : new int[]{Unit.TEAM_PLAYER, Unit.TEAM_WILD, Unit.TEAM_WILD + 1}) {
            Unit u = new Unit(largest, team, w.ts);
            u.setSize(largest.tamedSize() * HeroRoster.SIZE_MUL, w.ts);
            same("in the way, team " + team, team == Unit.TEAM_WILD, w.isBlocked(there[0], there[1], u));
        }
    }

    /** One open tile between a rock on its left and one on its right. */
    private boolean isGap(int col, int row) {
        return app.tileM.isSolidGround(col - 1, row) && app.tileM.isSolidGround(col + 1, row) && !app.tileM.isSolidTile(col, row)
                && !app.tileM.isSolidTile(col, row - 1);
    }

    @Check("no creature is caught between two rocks that touch by a corner: it goes round them")
    void corner() {
        w.addStartingMinion(MOSQUITO);
        int col = 247, row = 1592;                                      // where the two rocks touch
        isTrue("two rocks, else the island changed", app.tileM.isSolidGround(col - 1, row - 1) && app.tileM.isSolidGround(col, row));
        double foot = 0.8 * all().get(0).radius;
        for (double beside : new double[]{0.13, 0.17, 0.21, 0.25}) {
            double x = (col + beside) * w.ts, y = (row - beside) * w.ts + foot / 2;
            apart(new double[]{x, y}, middle(col - 6, row + 5));
            pass(30, 4);
            same("still behind", "", behind());
            same("jumps", 0, jumps);
        }
    }

    /** On the main land, over 25 tiles from that islet, on the way to the middle of the island. */
    private double[] across(int[] islet) {
        double dx = mode.info().cols / 2.0 - islet[0], dy = mode.info().rows / 2.0 - islet[1], far = Math.hypot(dx, dy);
        for (int k = 26; k < 70; k++) {
            int col = (int) (islet[0] + dx / far * k), row = (int) (islet[1] + dy / far * k);
            if (!app.tileM.isSolidTile(col, row) && app.tileM.zoneAt(col, row) >= 0) {
                return middle(col, row);
            }
        }
        return null;
    }

    @Check("who has no way at all to its shaman is brought to his side when it is over 20 tiles away; so is one so far that nothing moves there")
    void brought() {
        w.addStartingMinion(RAT);
        int[] islet = mode.info().islands.stream().filter(i -> across(i) != null).findFirst().orElseThrow();
        apart(new double[]{(islet[0] + 0.5) * w.ts, (islet[1] + 0.8) * w.ts}, across(islet));
        pass(3, 4);
        same("from an islet of the sea", "", behind());
        same("at once", 1, jumps);
        apart(middle(751, 1223), across(islet));
        pass(3, 4);
        same("from the other end of the island", "", behind());
    }
}
