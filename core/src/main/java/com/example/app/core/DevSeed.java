package com.example.app.core;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Random;

/**
 * -Djn.seed=N: the same random draws in every run, so a bench run can be replayed exactly and an optimisation shown to change
 * nothing in the game. It seeds the generators behind Math.random() and Collections.shuffle(list), which the game uses
 * everywhere, and the bots' set-up; it needs the JVM flags --add-opens java.base/java.lang=ALL-UNNAMED --add-opens
 * java.base/java.util=ALL-UNNAMED. Without -Djn.seed (and always outside development) nothing changes: the same unseeded
 * generators as before.
 */
public final class DevSeed {
    /** The seed, or null: only with -Djn.dev=true. */
    public static final Long SEED = Boolean.getBoolean("jn.dev") ? Long.getLong("jn.seed") : null;

    private DevSeed() {
    }

    /** Called first thing in Main. */
    public static void install() {
        if (SEED != null && seed(SEED)) {
            System.out.println("[SEED] random draws seeded with " + SEED);
        }
    }

    /** The random draws from now on are those of this seed. False when Java does not let them be chosen. */
    public static boolean seed(long seed) {
        try {
            Class<?> holder = Class.forName("java.lang.Math$RandomNumberGeneratorHolder");
            Field math = holder.getDeclaredField("randomNumberGenerator");
            math.setAccessible(true);
            ((Random) math.get(null)).setSeed(seed);
            Field shuffle = Collections.class.getDeclaredField("r");
            shuffle.setAccessible(true);
            shuffle.set(null, new Random(seed * 31 + 7));
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.out.println("[SEED] not seeded (needs --add-opens java.base/java.lang=ALL-UNNAMED"
                    + " --add-opens java.base/java.util=ALL-UNNAMED): " + e);
            return false;
        }
    }

    /** A new generator: seeded with -Djn.seed, else unseeded like new Random(). */
    public static Random random() {
        return SEED != null ? new Random(SEED * 17 + 3) : new Random();
    }
}
