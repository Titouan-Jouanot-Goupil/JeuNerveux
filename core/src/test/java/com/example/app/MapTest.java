package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Gfx;
import com.example.app.game.AdventureMode;
import com.example.app.game.Minimap;
import com.example.app.game.Phoenix;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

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
}
