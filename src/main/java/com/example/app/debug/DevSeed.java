package com.example.app.debug;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Random;

/**
 * -Djn.seed=N (development, 4.20.58, the user's #15): the same random draws in every run, so a bench run can be
 * replayed exactly and an optimisation shown to change nothing in the game (the user's rule: "optimisation never
 * touches gameplay"). It seeds the generators behind Math.random() and Collections.shuffle(list), which the game
 * uses everywhere, and the bots' set-up; it needs the JVM flags
 * --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED.
 * Without -Djn.seed (and always outside development) nothing changes: the same unseeded generators as before.
 */
public final class DevSeed {
    /** The seed, or null: only with -Djn.dev=true. */
    public static final Long SEED = Boolean.getBoolean("jn.dev") ? Long.getLong("jn.seed") : null;

    private DevSeed() {
    }

    /** Called first thing in Main. */
    public static void install() {
        if (SEED == null) {
            return;
        }
        try {
            Class<?> holder = Class.forName("java.lang.Math$RandomNumberGeneratorHolder");
            Field math = holder.getDeclaredField("randomNumberGenerator");
            math.setAccessible(true);
            ((Random) math.get(null)).setSeed(SEED);
            Field shuffle = Collections.class.getDeclaredField("r");
            shuffle.setAccessible(true);
            shuffle.set(null, new Random(SEED * 31 + 7));
            System.out.println("[SEED] random draws seeded with " + SEED);
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.out.println("[SEED] not seeded (needs --add-opens java.base/java.lang=ALL-UNNAMED"
                    + " --add-opens java.base/java.util=ALL-UNNAMED): " + e);
        }
    }

    /** A new generator: seeded with -Djn.seed, else unseeded like new Random(). */
    public static Random random() {
        return SEED != null ? new Random(SEED * 17 + 3) : new Random();
    }
}
