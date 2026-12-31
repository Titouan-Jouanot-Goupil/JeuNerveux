package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Item;
import com.example.app.game.Merchants;
import com.example.app.game.Mistral;
import com.example.app.game.SaveData;
import com.example.app.game.Shop;
import com.example.app.game.Weather;
import com.example.app.game.World;

import java.util.HashSet;
import java.util.Set;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** Days, seasons and the sea wind, and what comes with them. */
final class SeasonsTest {

    private static final double SEASON = 48 * 60;

    private final HeadlessApp app;
    private final World w;
    private final AdventureMode mode;

    SeasonsTest() {
        SaveData save = SaveData.create(4);
        save.bots.setProperty("bots.count", "0");
        app = HeadlessApp.adventure(save);
        w = app.world();
        mode = (AdventureMode) w.mode;
    }

    @Check("a year has four seasons of 48 minutes of play, one after the other")
    void year() {
        for (int n = 0; n < 9; n++) {
            for (double at : new double[]{0, SEASON - 0.01}) {
                double calendar = n * SEASON + at;
                same("season " + n, n % 4, Weather.seasonOf(calendar));
                same("its year", 1 + n / 4, Weather.yearOf(calendar));
                near("what is left of it", SEASON - at, Weather.leftInSeason(calendar), 1e-6);
            }
        }
    }

    @Check("each merchant flock spends each season of a year in another zone, and every zone has one in the year")
    void flocks() {
        Set<Integer> all = new HashSet<>();
        for (int f = 0; f < Merchants.FLOCKS; f++) {
            Set<Integer> zones = new HashSet<>();
            for (int season = 0; season < 4; season++) {
                int[] roost = mode.merchants().roostOf(f, season);
                zones.add(roost[0]);
                same("its roost stands in that zone", roost[0], w.host.tileM.zoneAt(roost[2], roost[3]));
            }
            same("zones of the " + Merchants.NAMES[f], 4, zones.size());
            all.addAll(zones);
        }
        same("zones with merchants", 10, all.size());
    }

    @Check("a new pack is an elite at night only, one in fifty, far enough from the zone's entrance")
    void elitesAtNight() {
        int[] boss = mode.info().boss[0];
        double start = w.clockHours(), calendar = SaveData.get().calendar;
        for (int hour = 0; hour < 24; hour++) {
            SaveData.get().calendar = calendar + (hour + 0.25 - start + 24) % 24 * 60;
            near("the clock", hour + 0.25, w.clockHours(), 1e-6);
            boolean night = hour >= 20 || hour <= 6;
            same("night at " + hour, night, w.isNight());
            int elites = 0;
            for (int i = 0; i < 2000; i++) {
                AnimalType t = mode.pickType(0, boss[0], boss[1]);
                elites += t.isElite() ? 1 : 0;
            }
            isTrue(elites + " elites in 2000 at " + hour + " o'clock", night ? elites >= 12 && elites <= 80 : elites == 0);
        }
    }

    @Check("the sea wind blows over the open sea only, clockwise around the island")
    void seaWind() {
        Mistral wind = w.mistral;
        int cols = mode.info().cols, rows = mode.info().rows;
        isTrue("none on land", wind.at(w.player.x, w.player.y) == null);
        double[] north = wind.at(cols / 2.0 * w.ts, 5 * w.ts), south = wind.at(cols / 2.0 * w.ts, (rows - 5) * w.ts);
        double[] west = wind.at(5 * w.ts, rows / 2.0 * w.ts), east = wind.at((cols - 5) * w.ts, rows / 2.0 * w.ts);
        isTrue("east in the north", north[0] > 0 && Math.abs(north[1]) < north[0] / 2);
        isTrue("south in the east", east[1] > 0 && Math.abs(east[0]) < east[1] / 2);
        isTrue("west in the south", south[0] < 0 && Math.abs(south[1]) < -south[0] / 2);
        isTrue("north in the west", west[1] < 0 && Math.abs(west[0]) < -west[1] / 2);
        near("its speed", Mistral.SPEED_TILES * wind.gust() * w.ts, Math.hypot(north[0], north[1]), 1e-6);
    }

    @Check("a new season tells who had this season's Roost Chart that it is out of date, and says no such thing to the others")
    void chartOutOfDate() throws ReflectiveOperationException {
        isTrue("without one", !told().contains("Roost Chart"));
        SaveData.get().gold = 1e12;
        isTrue("one is bought", Shop.buy(w, SaveData.get(), Item.ROOST_CHART));
        isTrue("with one", told().contains("your Roost Chart is out of date"));
        isTrue("and none for the season after", !told().contains("Roost Chart"));
    }

    /** What the screen says as the next season begins. */
    private String told() throws ReflectiveOperationException {
        app.steps(2);
        SaveData.get().calendar += Weather.leftInSeason(SaveData.get().calendar) - 0.01;
        app.steps(2);
        var line = mode.getClass().getDeclaredField("bannerSub");
        line.setAccessible(true);
        return String.valueOf(line.get(mode));
    }
}
