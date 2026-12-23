package com.example.app.creature;

/** Four-legged beasts: which family of animals the look words describe. */
final class Beasts {

    private Beasts() {
    }

    static void draw(Plate p, Look k) {
        if (k.has("sitting") || k.has("ears_long")) {
            Low.hare(p, k);
        } else if (k.has("trunk")) {
            Giants.mammoth(p, k);
        } else if (k.has("scales") || k.has("tail_long")) {
            if (k.has("hump")) {
                Scaly.turtle(p, k);
            } else {
                Scaly.lizard(p, k);
            }
        } else if (k.has("short_legs")) {
            low(p, k);
        } else if (k.any("antlers", "horns", "hump", "long_legs", "beard")) {
            hooves(p, k);
        } else {
            paws(p, k);
        }
    }

    private static void low(Plate p, Look k) {
        if (k.has("tusks") && !k.any("mane", "ears_pointy")) {
            Giants.walrus(p, k);
        } else if (k.has("tusks")) {
            Hooves.boar(p, k);
        } else if (k.has("stripe_head")) {
            Paws.bear(p, k);
        } else if (k.has("spikes")) {
            Low.hedgehog(p, k);
        } else if (k.has("claws")) {
            Low.mole(p, k);
        } else {
            Low.rat(p, k);
        }
    }

    private static void hooves(Plate p, Look k) {
        if (k.has("horns")) {
            if (k.has("hump")) {
                Hooves.ox(p, k);
            } else {
                Hooves.sheep(p, k);
            }
        } else if (k.has("hump")) {
            Hooves.camel(p, k);
        } else {
            Hooves.deer(p, k);
        }
    }

    private static void paws(Plate p, Look k) {
        if (k.has("ears_round") && k.has("tail_short")) {
            Paws.bear(p, k);
        } else if (k.has("ears_round") || k.has("tail_up") && k.has("ears_pointy")) {
            Paws.cat(p, k);
        } else {
            Paws.dog(p, k);
        }
    }
}
