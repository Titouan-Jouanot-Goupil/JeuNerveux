package com.example.app.creature;

import com.example.app.paint.Plate;

import java.util.function.BiConsumer;

/** Four-legged beasts: which family of animals the look words describe, how far its feet swing and who draws it. */
enum Beasts {

    HARE(0.130, Low::hare), MAMMOTH(0.150, Giants::mammoth), TURTLE(0.090, Scaly::turtle), LIZARD(0.115, Scaly::lizard),
    WALRUS(0.080, Giants::walrus), BOAR(0.115, Hooves::boar), BADGER(0.110, Paws::bear), HEDGEHOG(0.085, Low::hedgehog), MOLE(0.100, Low::mole), RAT(0.110, Low::rat),
    OX(0.135, Hooves::ox), SHEEP(0.135, Hooves::sheep), CAMEL(0.165, Hooves::camel), DEER(0.175, Hooves::deer),
    BEAR(0.150, Paws::bear), CAT(0.165, Paws::cat), DOG(0.175, Paws::dog);

    private final double reach;
    private final BiConsumer<Plate, Look> drawing;

    Beasts(double reach, BiConsumer<Plate, Look> drawing) {
        this.reach = reach;
        this.drawing = drawing;
    }

    static void draw(Plate p, Look k) {
        of(k).drawing.accept(p, k);
    }

    /** Hares leap, a walrus heaves itself forward, the others go on four legs. */
    static Gait gait(Look k, double speed, double rounds) {
        Beasts b = of(k);
        return b == HARE ? Gait.leaps(b.reach, 0.11, speed, rounds) : b == WALRUS ? Gait.leaps(b.reach, 0.03, speed, rounds) : Gait.paces(b.reach, speed, rounds);
    }

    private static Beasts of(Look k) {
        if (k.has("sitting") || k.has("ears_long")) {
            return HARE;
        }
        if (k.has("trunk")) {
            return MAMMOTH;
        }
        if (k.has("scales") || k.has("tail_long")) {
            return k.has("hump") ? TURTLE : LIZARD;
        }
        if (k.has("short_legs")) {
            return low(k);
        }
        return k.any("antlers", "horns", "hump", "long_legs", "beard") ? hooves(k) : paws(k);
    }

    private static Beasts low(Look k) {
        if (k.has("tusks")) {
            return k.any("mane", "ears_pointy") ? BOAR : WALRUS;
        }
        if (k.has("stripe_head")) {
            return BADGER;
        }
        return k.has("spikes") ? HEDGEHOG : k.has("claws") ? MOLE : RAT;
    }

    private static Beasts hooves(Look k) {
        if (k.has("horns")) {
            return k.has("hump") ? OX : SHEEP;
        }
        return k.has("hump") ? CAMEL : DEER;
    }

    private static Beasts paws(Look k) {
        if (k.has("ears_round") && k.has("tail_short")) {
            return BEAR;
        }
        return k.has("ears_round") || k.has("tail_up") && k.has("ears_pointy") ? CAT : DOG;
    }
}
