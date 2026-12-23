package com.example.app;

import com.example.app.core.Pixels;
import com.example.app.world.SharesTest;

import java.io.File;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs the rules' tests: every method marked {@link Check} of the classes below, in this order (gradlew ruleTests). No test
 * library: nothing to download. Each class gets a new instance a test; the saves and the built world stay in the folders of
 * -Djn.saves and -Duser.home, never the player's.
 */
public final class Checks {

    /** A test: its name says the rule. */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    public @interface Check {
        String value();
    }

    private static final Class<?>[] ALL = {SafeFileTest.class, SaveDataTest.class, SpeciesTest.class, FightRulesTest.class,
            CycleTest.class, DiplomacyTest.class, MenuTest.class,
            ShownTest.class, MotionTest.class, PixelsTest.class, MapTest.class, GrowthTest.class, WorldTest.class,
            TileTest.class, GrovesTest.class, StrewnTest.class, PaceTest.class, GraphicsTest.class, ViewTest.class, SharesTest.class, GuardsTest.class, ReplayTest.class};

    private Checks() {
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        String saves = System.getProperty("jn.saves");
        String[] there = saves == null ? null : new File(saves).list();
        if (there == null || there.length > 0) {
            throw new IllegalStateException("-Djn.saves must be an empty folder: the tests never touch the player's saves");
        }
        Pixels.png = new TestPng();
        List<String> failed = new ArrayList<>();
        int run = 0;
        for (Class<?> c : ALL) {
            for (Method m : c.getDeclaredMethods()) {
                Check check = m.getAnnotation(Check.class);
                if (check == null) {
                    continue;
                }
                run++;
                String name = c.getSimpleName() + ": " + check.value();
                try {
                    var made = c.getDeclaredConstructor();
                    made.setAccessible(true);
                    m.setAccessible(true);
                    m.invoke(made.newInstance());
                    System.out.println("  ok    " + name);
                } catch (InvocationTargetException e) {
                    failed.add(name);
                    System.out.println("  FAIL  " + name);
                    e.getCause().printStackTrace(System.out);
                }
            }
        }
        System.out.println(run + " tests, " + failed.size() + " failed");
        failed.forEach(f -> System.out.println("  " + f));
        System.exit(failed.isEmpty() ? 0 : 1);
    }

    public static void isTrue(String what, boolean ok) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }

    public static void same(String what, Object expected, Object found) {
        if (!expected.equals(found)) {
            throw new AssertionError(what + ": expected " + expected + ", found " + found);
        }
    }

    public static void near(String what, double expected, double found, double margin) {
        if (Math.abs(expected - found) > margin) {
            throw new AssertionError(what + ": expected " + expected + " +-" + margin + ", found " + found);
        }
    }
}
