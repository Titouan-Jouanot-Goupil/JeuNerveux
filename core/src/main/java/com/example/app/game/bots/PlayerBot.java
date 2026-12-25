package com.example.app.game.bots;

import com.example.app.core.Text;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Camp;
import com.example.app.game.Equipment;
import com.example.app.game.HeroRoster;
import com.example.app.game.Pickup;
import com.example.app.game.Power;
import com.example.app.game.SaveData;
import com.example.app.game.Shop;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.World;

import java.util.List;
import java.util.Locale;

/**
 * Plays the player's shaman the way a rival plays its own: the same brain, on the player's level, army, ranks, heroes and gear as
 * they stand. What it does goes through the player's own rules: it only says where to walk and when to dash, buys at the hut and from
 * the merchants with his essence and gold, and casts his abilities. Four things differ from a rival: potions lie on the ground, his
 * army fights rivals only on his order, an alliance is asked for by talking, and a zone has no camp for him before he beat the boss
 * on the way there.
 */
public final class PlayerBot extends BotShaman {

    /** Hurt below this share of its health, it walks to a potion this near (tiles). */
    private static final double THIRSTY = 0.6, POTION_TILES = 7;
    /** A hostile rival this near (tiles): his army has the order to fight it. */
    private static final double FIGHT_BACK_TILES = 16;
    /** Seconds between two talks with the rivals close by. */
    private static final double TALK_EVERY = 20;

    /** No rival has it (`-Djn.botTrace` takes a rival's, or this one). */
    private static final int INDEX = -2;

    private final SaveData save;
    private double moveX, moveY, talkTimer;
    private boolean dashes;

    public PlayerBot(World w, AdventureMode adv) {
        this(w, adv, SaveData.get());
    }

    private PlayerBot(World w, AdventureMode adv, SaveData save) {
        super(w, adv, INDEX, Unit.TEAM_PLAYER,
                new Belongings(w.army, save.upgrades, save.equipment, w.heroes.kills, save.bossDefeated, save.keys));
        this.save = save;
        name = "Player";
    }

    @Override
    public String summary() {
        return String.format(Locale.ROOT, "%s (Auto) lv %d, zone %d, army %d/%d, power %s, %s", name, level, zone + 1, armySize(), w.army.cap,
                Text.num(power()), goal);
    }

    /** Decides this step of the player's shaman, who is alive: then {@link #moveX}, {@link #moveY} and {@link #dashes} say what to do. */
    public void play(double dt) {
        read();
        noteGrowth(dt);
        meetRivals(dt);
        dashes = false;
        // The brain moves its unit itself: here only its wish is kept, the player's own rules move him
        double x0 = unit.moveX, y0 = unit.moveY, speed = unit.moveSpeedMul;
        Unit target = unit.target;
        boolean left = unit.facingLeft;
        unit.stop();
        unit.moveSpeedMul = 1;
        brain.update(dt);
        // Slower, for the creatures that trail behind: keys know one pace, so he stands still for that part of each second
        boolean walks = w.time % 1 < unit.moveSpeedMul;
        moveX = walks ? unit.moveX : 0;
        moveY = walks ? unit.moveY : 0;
        unit.moveX = x0;
        unit.moveY = y0;
        unit.moveSpeedMul = speed;
        unit.target = target;
        unit.facingLeft = left;
    }

    /** Where it wants to walk: a direction of length 1, or 0, 0. */
    public double moveX() {
        return moveX;
    }

    public double moveY() {
        return moveY;
    }

    /** It wants to dash now. */
    public boolean dashes() {
        return dashes;
    }

    /** The player as he stands. His army, ranks, heroes' kills, gear and beaten bosses are the same objects here. */
    private void read() {
        unit = w.player;
        x = unit.x;
        y = unit.y;
        changedZone();
        level = w.level;
        xp = w.xp;
        essence = w.essenceAtHut(save);
        gold = save.gold;
        deployed.clear();
        for (AnimalType t : AnimalType.values()) {
            if (w.heroes.deployed[t.ordinal()]) {
                deployed.add(t);
            }
        }
        dashTimer = w.dashTimer;
        dashCooldown = w.dashCooldown;
        System.arraycopy(w.abilities.cooldown, 0, abilityCooldown, 0, abilityCooldown.length);
    }

    /** The order to fight while a hostile rival is close, and an alliance with every rival who takes it: allies share their kills. */
    private void meetRivals(double dt) {
        boolean foe = false;
        for (BotShaman b : w.bots) {
            foe |= b.unit != null && !b.dead && w.diplomacy.hostile(b.team, team) && b.unit.distanceTo(unit) < w.ts * FIGHT_BACK_TILES;
        }
        w.attackRivals = foe;
        w.spareWild = false;     // it plays to grow
        if (adv.village().isAttacked()) {
            adv.village().order();
        }
        talkTimer -= dt;
        if (talkTimer > 0) {
            return;
        }
        for (BotShaman b : w.bots) {
            if (b.unit != null && !b.dead && b.unit.distanceTo(unit) < w.ts * Diplomacy.TALK_TILES && !w.diplomacy.allied(b.team, team)
                    && !w.diplomacy.hostile(b.team, team)) {
                talkTimer = TALK_EVERY;
                System.out.println("[BOT] The player offers an alliance to " + b.name + ": " + w.diplomacy.playerOffersAlliance(b));
            }
        }
    }

    // ------------------------------------------------------------------ what it does by the player's rules

    @Override
    void dash() {
        dashes = true;
        dashTimer = 0.2;        // until the player's own dash is read back
    }

    @Override
    void cast(int ability) {
        w.abilities.use(ability);
        abilityCooldown[ability] = w.abilities.cooldown[ability];
    }

    @Override
    void usePower() {
        w.usePower();
    }

    @Override
    double[] potionToFetch() {
        Pickup best = null;
        double near = w.ts * POTION_TILES;
        for (Pickup p : unit.hpRatio() < THIRSTY ? w.pickups : List.<Pickup>of()) {
            double d = unit.distanceTo(p.x, p.y);
            if (d < near && w.clearLine(unit.x, unit.y, p.x, p.y)) {
                near = d;
                best = p;
            }
        }
        return best == null ? null : new double[]{best.x, best.y};
    }

    /** Through a gate the rivals opened there would be no hut and no waystone for him: they come with his own victory. */
    @Override
    public boolean wantsNextZone() {
        return bossBeaten[zone] && super.wantsNextZone();
    }

    @Override
    List<double[]> camps() {
        return adv.huts();
    }

    @Override
    public void buyUpgrades() {
        if (save.build.hasToChoose()) {
            w.choosePower(Power.of(save.build.shamanClass()).get(0));
        }
        Upgrade u = nextPurchase();
        while (u != null && Camp.buyRank(save, u, w)) {
            System.out.printf("[BOT] The player bought %s rank %d%n", u.name(), rank(u));
            u = nextPurchase();
        }
        Equipment.Kind k = nextLevel();
        while (k != null && Camp.upgradePiece(w, save, k)) {
            gold = save.gold;
            k = nextLevel();
        }
        essence = w.essenceAtHut(save);
    }

    @Override
    public void buyPieces(int z) {
        for (Equipment.Kind k : Equipment.Kind.values()) {
            Shop.buyPiece(w, save, k, z);
        }
        gold = save.gold;
    }

    @Override
    public void deployHeroes() {
        if (!w.mode.canChangeHeroes()) {
            return;
        }
        HeroRoster heroes = w.heroes;
        var best = bestHeroes();
        for (AnimalType t : AnimalType.values()) {
            if (heroes.deployed[t.ordinal()] && !best.contains(t)) {
                heroes.recall(t);
            }
        }
        best.forEach(heroes::deploy);
    }
}
