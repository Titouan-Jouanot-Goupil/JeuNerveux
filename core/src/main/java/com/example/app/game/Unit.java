package com.example.app.game;

import com.example.app.core.Rgb;
import com.example.app.core.Steps;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Diplomacy;

/**
 * A creature of the world: the shaman (type == null) or an animal.
 * Position (x, y) is the point between the feet, in world pixels.
 */
public class Unit {

    public static final int TEAM_PLAYER = 0;
    public static final int TEAM_WILD = 1;
    /** Bot shamans use teams FIRST_BOT_TEAM, FIRST_BOT_TEAM + 1,... */
    public static final int FIRST_BOT_TEAM = 2;
    /** Those of the village, and those who stand alone outside it, whom the wild leaves in peace ({@link Resident}). */
    public static final int TEAM_VILLAGE = Diplomacy.TEAMS, TEAM_APART = TEAM_VILLAGE + 1;
    /** Bot shaman owning this unit (its shaman, army and heroes), or null. */
    public BotShaman bot;
    /** Colour of a bot side (feet ring, health bar), or null. */
    public Rgb sideColor;

    private static int nextId = 0;

    public final int id;
    public final AnimalType type;
    public final boolean isPlayer;
    public int team;

    // POSITION / MOVEMENT
    public double x, y;
    public double homeX, homeY;
    public double moveX, moveY;       // desired direction this frame (length <= 1)
    public double moveSpeedMul = 1;   // extra speed factor this frame (catching up...)
    /** Measured velocity in pixels a second, smoothed over about 0.1 s (shots lead their target). */
    public double velX, velY;
    public boolean facingLeft;
    /** This step it walks with its face to its target, whichever way it goes. */
    boolean backwards;

    // STATS
    /** Its health and the strength of its blows (dmg); see {@link Points} for what they are worth. */
    public double maxHp, hp, dmg, atkInterval, speed, reach, radius;
    public double baseMaxHp, baseDmg;     // before what its level, its shaman's gear or the cycle add
    /** Its defense and penetration, and those it has of itself. */
    public Points points = Points.NONE, ownPoints = Points.NONE;
    public int px;                    // sprite size in pixels
    public boolean elite, hero, boss;
    /** Of a fight of the Trainer's, on either side: gone with it. */
    boolean lent;

    // STATE
    public boolean dead;
    public double atkTimer;
    public Unit target;
    public double thinkTimer;
    public double combatTimer = 99;   // seconds since the unit last took or dealt damage
    public double hurtTimer = 99;     // seconds since the unit last took damage (a rival's foe its creatures never hurt)
    public double flashTimer;
    public double attackAnimTimer;
    /** Seconds since its last attack began, for its pictures. */
    double attackAge = 99;
    private double attackLeft;
    public double animTime;
    /** Its steps on the ground it covers, for its pictures. */
    public final Steps steps;
    public Unit lastAttacker;
    public WildPack pack;
    public int slot;
    /** Of a shaman's creatures: where it goes first on its way to its place ({@link ArmyWay}; null: straight on), and when it looks again. */
    double[] via;
    double looks;
    /** It is in a narrow place on that way, where its friends do not push it aside. */
    boolean squeezes;
    public double goalX, goalY;
    public boolean hasGoal;
    public double wanderTimer;
    public Unit killer;
    /** Of a wild creature: the health each side took from it, by team; null while none did. */
    private double[] takenBy;
    /** Of a wild creature without a pack: the last time it hurt the player's side (world time). */
    private double struckAt = Double.NEGATIVE_INFINITY;

    // BUFFS
    public double buffDmgMul = 1, buffSpeedMul = 1, buffTimer;

    // BEHAVIORS (see Behaviors): kind of creature, cooldowns and status effects
    public final int kind;
    public final boolean flying;
    /** Height over the ground in pixels (a party flying over water with Wind Feathers, see World.flight). */
    public double hover;
    public double specialTimer, healTimer;   // ability cooldowns
    public boolean charging;                 // toward its target, until it hits
    public boolean dashHit;
    /** Seconds it still lies on the ground, thrown down by a dash; below 0, how long ago it got up (see {@link #throwDown}). */
    private double down = -STEADY;
    public double poisonTime, poisonDps, poisonTick;
    public Unit poisonSource;
    public double fuse = -1;                 // exploder countdown (-1 = none)
    public double lifeTimer;                 // summoned: vanishes when it reaches 0
    public Unit summoner;                    // who called or split it
    public int summons;                      // summons of this unit still alive
    public boolean splitChild, enraged;
    public double breathTime = -1, breathAngle, breathFx;   // dragon fire breath
    /** Phoenix: seconds before its next flame nova; whether it already rose from its ashes in this fight. */
    public double novaTimer = 3;
    public boolean reborn;
    public double rewardMul = 1;             // summoned and split creatures give less

    // GRID (index of the next unit in the same cell) and separation push accumulated this tick
    int gridNext = -1;
    public boolean active = true;   // inside the simulated window around the player
    double sepX, sepY;

    /** Somebody of the village: neither an animal of the wild nor a shaman. */
    static Unit villager(double sizeTiles, boolean inside, int tileSize) {
        Unit u = new Unit(inside ? TEAM_VILLAGE : TEAM_APART);
        u.setSize(sizeTiles, tileSize);
        return u;
    }

    private Unit(int team) {
        id = -1;
        type = null;
        isPlayer = false;
        this.team = team;
        kind = Behaviors.kindOf(null);
        flying = false;
        steps = new Steps(0);
    }

    /** One of the village, or one who stands alone. */
    public boolean isVillager() {
        return team >= TEAM_VILLAGE;
    }

    public Unit(AnimalType type, int team, int tileSize) {
        id = nextId++;
        this.type = type;
        this.isPlayer = type == null;
        this.team = team;
        this.kind = Behaviors.kindOf(type);
        this.flying = kind == Behaviors.FLYER || kind == Behaviors.DRAGON || kind == Behaviors.PHOENIX;
        if (type != null) {
            // Tamed creatures (army, heroes) have their own strength correction, see AnimalType.fixTamed
            boolean tamed = team != TEAM_WILD;
            is(tamed ? type.tamedStats() : type.wildStats());
            atkInterval = type.atk;
            speed = type.speed;
            reach = type.reach * tileSize;
            boss = type.boss;
            elite = type.isElite();
            // A tamed boss or mini boss shrinks to a creature's size (its army copy and its hero)
            setSize(tamed ? type.tamedSize() : type.size, tileSize);
        }
        thinkTimer = Math.random() * 0.3;
        animTime = Math.random() * 10;
        steps = new Steps(animTime);
        atkTimer = Math.random() * 0.5;
    }

    /** World time when a shaman's side last struck it. */
    private double foughtAt = Double.NEGATIVE_INFINITY;

    /** That side took this much health from it, at that world time. */
    void hurtBy(int side, double health, double now) {
        foughtAt = now;
        if (takenBy == null) {
            takenBy = new double[Diplomacy.TEAMS];
        }
        takenBy[side] += health;
    }

    /** The health that side took from it. */
    public double takenBy(int side) {
        return takenBy == null ? 0 : takenBy[side];
    }

    /** A shaman's side is fighting it: its last blow is some seconds old. */
    boolean isFought(double now) {
        return now - foughtAt < 15;
    }

    /** It hurt the player's side, at that world time: its whole pack is at it. */
    void strikesPlayer(double now) {
        if (pack != null) {
            pack.struckAt = now;
        } else {
            struckAt = now;
        }
    }

    /** The last time it or one of its pack hurt the player's side. */
    double struckAt() {
        return pack != null ? pack.struckAt : struckAt;
    }

    /** Drawing scale: species strong for the zone the shaman is in look bigger (set by the world each frame). */
    public double drawScale = 1;
    /** Where its feet show in the view ({@link WorldRenderer}). */
    int viewX, viewY;

    /** Sprite size on screen (px times the drawing scale). */
    public int drawPx() {
        return (int) Math.round(px * drawScale);
    }

    public void setSize(double sizeTiles, int tileSize) {
        px = (int) Math.round(sizeTiles * tileSize);
        radius = px * 0.28;
    }

    /** What it has of itself; it stands unhurt. */
    public void is(Stats own) {
        points = ownPoints = new Points(own.defense(), own.penetration());
        baseMaxHp = maxHp = hp = own.health();
        baseDmg = dmg = own.strength();
    }

    /** That tough and with blows of that force of itself, its own defense and penetration kept; it stands unhurt. */
    public void measures(double toughness, double force) {
        is(Stats.of(toughness, force, ownPoints));
    }

    /** What makes it as tough as it is of itself, before its gear and the like: its health and its defense. */
    public double ownToughness() {
        return baseMaxHp * ownPoints.hard;
    }

    public double ownForce() {
        return baseDmg * ownPoints.sharp;
    }

    /** This many times as tough and as hard a hitter as it is of itself; the share of its health it has left stays. */
    public void rescale(double toughness, double force) {
        rescale(toughness, force, Points.NONE);
    }

    /** The same, so much of it in points. */
    public void rescale(double toughness, double force, Points more) {
        double ratio = maxHp > 0 ? hp / maxHp : 1;
        points = ownPoints.plus(more);
        maxHp = baseMaxHp * toughness / more.hard;
        hp = maxHp * ratio;
        dmg = baseDmg * force / more.sharp;
    }

    /** The health it has now, as if it had no defense. */
    public double toughness() {
        return hp * points.hard;
    }

    /** The same, unhurt. */
    public double maxToughness() {
        return maxHp * points.hard;
    }

    /** The strength of its blows as if it had no penetration, without what a War Cry adds. */
    public double force() {
        return dmg * points.sharp;
    }

    /** What a blow, or a heal, of that force is in its own health. */
    public double felt(double force) {
        return force / points.hard;
    }

    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public void setHome(double x, double y) {
        homeX = x;
        homeY = y;
    }

    public boolean isAlive() {
        return !dead && hp > 0;
    }

    public double hpRatio() {
        return Math.max(0, hp) / maxHp;
    }

    public double distanceTo(Unit other) {
        double dx = other.x - x;
        double dy = other.y - y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    public double distanceTo(double px, double py) {
        double dx = px - x;
        double dy = py - y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** Its reach times this now: a power may let it shoot farther. */
    public double reachMul = 1;

    public double effectiveReach() {
        return reach * reachMul;
    }

    /** True if the other unit is close enough to be hit. */
    public boolean inReach(Unit other) {
        return distanceTo(other) <= effectiveReach() + radius + other.radius;
    }

    public void moveToward(double tx, double ty) {
        double dx = tx - x;
        double dy = ty - y;
        double len = Math.sqrt(dx * dx + dy * dy);
        if (len > 0.001) {
            moveX = dx / len;
            moveY = dy / len;
        } else {
            moveX = 0;
            moveY = 0;
        }
    }

    public void stop() {
        moveX = 0;
        moveY = 0;
    }

    /** The force of its blow now. */
    public double blow() {
        return force() * buffDmgMul;
    }

    /** Seconds a creature thrown down lies there, and seconds after it got up in which it cannot be thrown down again. */
    static final double DOWN = 1.5, STEADY = 4;

    /** It lies on the ground: it neither walks nor fights. */
    public boolean isDown() {
        return down > 0;
    }

    /** Seconds since it was thrown down. */
    double downFor() {
        return DOWN - down;
    }

    /** Thrown to the ground, its own charge over; false for a shaman, a boss or a mini boss, and for one that has just got up. */
    boolean throwDown() {
        if (isPlayer || boss || down > -STEADY) {
            return false;
        }
        down = DOWN;
        charging = false;
        return true;
    }

    /** One step of its timers. */
    void tick(double dt) {
        down = Math.max(-STEADY, down - dt);
        atkTimer -= dt;
        flashTimer -= dt;
        attackAge = attackAnimTimer > attackLeft ? 0 : attackAge + dt;     // set again since the last step: a new attack
        attackAnimTimer -= dt;
        attackLeft = attackAnimTimer;
        combatTimer += dt;
        hurtTimer += dt;
        if (buffTimer > 0) {
            buffTimer -= dt;
            if (buffTimer <= 0) {
                buffDmgMul = 1;
                buffSpeedMul = 1;
            }
        }
    }

    public double effectiveSpeed() {
        return speed * buffSpeedMul * moveSpeedMul;
    }

    public String displayName() {
        if (type == null) {
            return "Shaman";
        }
        if (hero) {
            return "Hero " + type.displayName;
        }
        return type.displayName;
    }
}
