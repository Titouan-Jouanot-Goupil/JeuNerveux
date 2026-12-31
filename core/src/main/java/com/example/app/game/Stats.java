package com.example.app.game;

import com.example.app.core.Text;

/** The four numbers of a creature, as the screens tell them: see {@link Points} for what they are worth. */
public record Stats(double health, double defense, double strength, double penetration) {

    /** Those of a body that tough, whose blows have that force, with these points. */
    public static Stats of(double toughness, double force, Points points) {
        return new Stats(toughness / points.hard, points.defense, force / points.sharp, points.penetration);
    }

    /**
     * All four in one number: the square root of health x defense, times strength, times penetration, times the blows a second; defense and
     * penetration count as what they multiply by.
     */
    public double power(double secondsBetweenBlows) {
        return Progression.power(health * Points.factor(defense), strength * Points.factor(penetration) / secondsBetweenBlows);
    }

    /** All of it but the health in one short line, that much room between them. */
    public String line(String gap) {
        return "Def " + Points.told(defense) + gap + "Str " + told(strength) + gap + "Pen " + Points.told(penetration);
    }

    /** The same where there is room for one letter each: "D 754  S 864  P 754". */
    public String letters() {
        return "D " + Points.told(defense) + "  S " + told(strength) + "  P " + Points.told(penetration);
    }

    /** The same where there is little room. */
    public String tight() {
        return "D" + Points.told(defense) + " S" + told(strength) + " P" + Points.told(penetration);
    }

    /** A strength as the screens tell it: 5.4, 210, 12.3K. */
    public static String told(double strength) {
        return strength < 10 ? Points.told(strength) : Text.num(strength);
    }

    /** What a creature alive has now, unhurt. */
    public static Stats of(Unit u) {
        return new Stats(u.maxHp, u.points.defense, u.dmg * u.buffDmgMul, u.points.penetration);
    }
}
