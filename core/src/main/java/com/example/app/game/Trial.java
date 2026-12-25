package com.example.app.game;

import com.example.app.core.Palette;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A fight of the Trainer's: the shaman leads lent creatures of a class, with a lent staff and that class's first power, against foes that are
 * worth nothing. Its own creatures wait meanwhile; nobody falls for good. It ends with one side, or when the shaman walks away.
 */
public final class Trial {

    /** Who is lent, and who comes, for each class: like odds for both when they are led well. */
    private record Sides(String lent, int count, String foes, int many) {
    }

    private static final Sides WARRIOR = new Sides("mole", 5, "mole", 5), HUNTER = new Sides("squirrel", 6, "mole", 6);
    /** The level lent shooters are trained to, and that of the lent staff. */
    private static final double TRAINED = 5;
    private static final int STAFF_LEVEL = 5;
    /** The foes come from this far (tiles), after a moment. */
    static final double FOES_TILES = 8;
    private static final double READY_SECONDS = 2.5;
    /** The fight is left this far from the Trainer (tiles). */
    static final double LEFT_TILES = 14;

    public final ShamanClass of;
    /** The shaman's own creatures and bonus. */
    final List<Unit> kept;
    final ClassBonus own;
    private final List<Unit> keptHeroes;
    private final Equipment ownGear;
    /** The share of its health the shaman had. */
    final double ownHealth;
    /** Where the Trainer stands, and where the foes come from (pixels). */
    private final double[] trainer, foesFrom;

    private final World w;
    private final Sides sides;
    /** Null until they come. */
    private WildPack foes;
    private double ready = READY_SECONDS;
    private boolean won, spared, disturbed;

    Trial(World w, ShamanClass c, double[] trainer, double[] foesFrom) {
        this.w = w;
        this.trainer = trainer;
        this.foesFrom = foesFrom;
        of = c;
        sides = c == ShamanClass.WARRIOR ? WARRIOR : HUNTER;
        kept = new ArrayList<>(w.army.minions);
        keptHeroes = new ArrayList<>(w.army.heroes);
        own = w.bonus;
        ownGear = w.equipment;
        ownHealth = w.player.hp / w.player.maxHp;
        for (Unit u : ofItsOwn()) {
            w.takeOut(u);
        }
        w.army.minions.clear();
        w.army.heroes.clear();
        lend();
        System.out.printf(Locale.ROOT, "[TRIAL] a %s's army is lent: %d creatures wait%n", c.displayName, kept.size() + keptHeroes.size());
    }

    private List<Unit> ofItsOwn() {
        List<Unit> all = new ArrayList<>(kept);
        all.addAll(keptHeroes);
        return all;
    }

    private void lend() {
        Equipment gear = new Equipment();
        gear.copyFrom(ownGear);
        if (!gear.has(Equipment.Kind.STAFF)) {
            gear.buy(Equipment.Kind.STAFF, 0);
            gear.staffLevel = STAFF_LEVEL;
        }
        w.equip(new ClassBonus(w.army, Build.lent(of, TRAINED)), gear);
        w.army.cap = sides.count;
        for (int i = 0; i < sides.count; i++) {
            Unit m = w.addStartingMinion(AnimalType.byId(sides.lent));
            m.lent = true;
        }
        w.player.hp = w.player.maxHp;
        w.effects.ring(w.player.x, w.player.y, 8, w.ts * 3, of.color, 0.6);
    }

    private void callFoes() {
        foes = w.spawnPack(AnimalType.byId(sides.foes), foesFrom[0], foesFrom[1], sides.many, 2 * LEFT_TILES);
        foes.members.forEach(u -> u.lent = true);
        foes.angerAtShaman(w.time);
    }

    /** A blow just struck: the Trainer stops one of this fight that would bring the shaman down; one from outside ends the fight. */
    void onBlow(Unit victim, Unit attacker) {
        boolean ofThisFight = attacker == null || attacker.lent || attacker == w.player;
        disturbed |= !ofThisFight && (victim == w.player || victim.lent);
        if (victim == w.player && victim.hp <= 0 && ofThisFight) {
            victim.hp = 1;
            spared = true;
        }
    }

    /** One side is beaten, the shaman left, or somebody else struck: it meets that one with its own army. */
    boolean isOver(double dt) {
        if (w.player.dead) {
            return false;
        }
        ready -= dt;
        if (ready <= 0 && foes == null) {
            callFoes();
        }
        won = !spared && foes != null && foes.members.stream().allMatch(u -> u.dead);
        return won || spared || disturbed || w.player.distanceTo(trainer[0], trainer[1]) > LEFT_TILES * w.ts;
    }

    public boolean won() {
        return won;
    }

    /** All that was lent goes back, and the shaman has its own again, as they were. */
    void giveBack() {
        for (Unit m : new ArrayList<>(w.army.minions)) {
            w.effects.ring(m.x, m.y, 4, w.ts * 0.8, Palette.LIGHT_GRAY, 0.4);
            w.removeUnit(m);
        }
        if (foes != null) {
            w.removePack(foes);
        }
        w.army.minions.clear();
        w.army.heroes.clear();
        w.army.minions.addAll(kept);
        w.army.heroes.addAll(keptHeroes);
        for (Unit u : ofItsOwn()) {
            u.dead = false;
            u.target = null;
            u.setPosition(w.player.x, w.player.y);
            w.addUnit(u);
        }
        w.army.assignSlots();
        w.updateArmyCap();
        w.equip(own, ownGear);
        w.player.hp = Math.max(1, ownHealth * w.player.maxHp);
        System.out.printf("[TRIAL] over, %s%n", won ? "won" : "not won");
    }
}
