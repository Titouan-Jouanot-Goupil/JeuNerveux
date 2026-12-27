package com.example.app;

import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Lang;
import com.example.app.core.Motion;
import com.example.app.core.Sprite;
import com.example.app.game.AnimalType;
import com.example.app.tile.TileManager;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** What a screen draws, written down call by call in place of a picture. */
final class Drawn {

    private static final Motion MOVES = new Motion(Map.of("idle", "0 4 3", "walk", "4 8 16", "stride", "0.8", "attack", "12 4 16"));

    final List<String> calls = new ArrayList<>();
    /** Of every letter, in pixels: 0 unless a test is about what fits. */
    int wide, tall;
    private final Art art = proxy(Art.class, this::picture);
    final Gfx gfx = proxy(Gfx.class, this::call);

    private static <T> T proxy(Class<T> type, InvocationHandler what) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, what));
    }

    /** A picture is its name: the species, the size and which one of its pictures. */
    private Object picture(Object self, Method method, Object[] of) {
        return method.getReturnType() == Motion.class ? MOVES : new Sprite(48, 48, method.getName() + words(of));
    }

    private Object call(Object self, Method method, Object[] with) {
        if (method.getReturnType() == Art.class) {
            return art;
        }
        if (method.getReturnType() != void.class) {
            return method.getReturnType() != int.class ? null : method.getName().equals("ascent") ? (Object) tall
                    : method.getName().equals("stringWidth") ? wide * Lang.tell((String) with[with.length - 1]).length() : 0;
        }
        if (with != null && with[with.length - 1] instanceof Gfx.Land land) {
            land.draw((int) with[0], (int) with[1]);
        }
        if (method.getName().equals("drawString")) {
            with[0] = Lang.tell((String) with[0]);
        }
        calls.add(method.getName() + words(with));
        return null;
    }

    /** Of the last such call, the number so many places before its end (0: the last). */
    int number(String call, int fromEnd) {
        String[] said = calls.stream().filter(c -> c.startsWith(call)).reduce((a, b) -> b).orElseThrow().split(" ");
        return Integer.parseInt(said[said.length - 1 - fromEnd]);
    }

    private static String words(Object[] of) {
        StringBuilder out = new StringBuilder();
        for (Object o : of == null ? new Object[0] : of) {
            out.append(' ').append(switch (o) {
                case null -> "none";
                case Sprite s -> s.platform;
                case AnimalType t -> t.id;
                case int[] line -> Arrays.toString(line);
                case float[] line -> Arrays.toString(line);
                case Object[] many -> Arrays.toString(many);
                case Gfx.Land l -> "";
                case TileManager t -> "";
                default -> o;
            });
        }
        return out.toString();
    }
}
