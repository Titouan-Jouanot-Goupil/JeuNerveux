package com.example.app;

import com.example.app.core.DebugFlags;
import com.example.app.core.DevSeed;
import com.example.app.core.Pixels;

import java.io.File;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Runs the rules' tests: every method marked {@link Check} of every class named ...Test (gradlew ruleTests). No test library:
 * nothing to download. Each class gets a new instance a test; the saves and the built world stay in the folders of -Djn.saves
 * and -Duser.home, never the player's. Each test has dice of its own, the same at every run whatever the tests around it; -Djn.luck=N
 * throws others, to see that a test does not hold by luck.
 */
public final class Checks {

    /** A test: its name says the rule. */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    public @interface Check {
        String value();
    }

    private static final long LUCK = Long.getLong("jn.luck", 1);
    private static final double BOSS_RESPAWN = DebugFlags.bossRespawn;

    private Checks() {
    }

    public static void main(String[] args) throws Exception {
        String saves = System.getProperty("jn.saves");
        String[] there = saves == null ? null : new File(saves).list();
        if (there == null || there.length > 0) {
            throw new IllegalStateException("-Djn.saves must be an empty folder: the tests never touch the player's saves");
        }
        Pixels.png = new TestPng();
        List<String> failed = new ArrayList<>();
        int run = 0;
        for (Class<?> c : testClasses()) {
            for (Method m : testsOf(c)) {
                run++;
                String name = c.getSimpleName() + ": " + m.getAnnotation(Check.class).value();
                isTrue("the dice can be chosen", DevSeed.seed(LUCK * 1_000_003 + (c.getSimpleName() + '.' + m.getName()).hashCode()));
                DebugFlags.bossRespawn = BOSS_RESPAWN;       // a test may have changed it for itself
                long start = System.nanoTime();
                try {
                    var made = c.getDeclaredConstructor();
                    made.setAccessible(true);
                    m.setAccessible(true);
                    m.invoke(made.newInstance());
                    System.out.printf("  ok    %s (%d ms)%n", name, (System.nanoTime() - start) / 1_000_000);
                } catch (InvocationTargetException e) {
                    failed.add(name);
                    System.out.println("  FAIL  " + name);
                    e.getCause().printStackTrace(System.out);
                }
            }
        }
        System.out.println(run + " tests, " + failed.size() + " failed");
        failed.forEach(f -> System.out.println("  " + f));
        System.exit(failed.isEmpty() && run > 0 ? 0 : 1);       // no test found: nothing was checked
    }

    /** The tests of a class, always in the same order: Java promises none. */
    private static List<Method> testsOf(Class<?> c) {
        return Stream.of(c.getDeclaredMethods()).filter(m -> m.isAnnotationPresent(Check.class)).sorted(Comparator.comparing(Method::getName)).toList();
    }

    /** Every class named ...Test beside this one, so that none is forgotten. */
    private static List<Class<?>> testClasses() throws Exception {
        Path tests = Path.of(Checks.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        List<Class<?>> all = new ArrayList<>();
        try (Stream<Path> files = Files.walk(tests)) {
            for (Path f : files.filter(f -> f.toString().endsWith("Test.class")).sorted().toList()) {
                String name = tests.relativize(f).toString().replaceAll("[/\\\\]", ".");
                all.add(Class.forName(name.substring(0, name.length() - ".class".length())));
            }
        }
        return all;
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
