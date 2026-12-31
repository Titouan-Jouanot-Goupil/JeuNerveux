package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.core.DebugFlags;
import com.example.app.core.Host;
import com.example.app.core.Palette;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.game.bots.Allies;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Diplomacy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * The simulation: units, AI, movement, combat, captures.
 * Rules that depend on the game mode (map, spawns, victory) live in {@link GameMode}.
 */
public class World {

    public final Host host;
    public final int ts;
    public final GameMode mode;
    private final WildBehaviour wild = new WildBehaviour(this);

    public final ArrayList<Unit> units = new ArrayList<>();
    private final ArrayList<Unit> toAdd = new ArrayList<>();
    private final ArrayList<Unit> deaths = new ArrayList<>();

    private final ArrayList<Unit> scratch = new ArrayList<>();
    public final ArrayList<WildPack> packs = new ArrayList<>();

    public final SpatialGrid grid;
    public final Camera camera;
    public final Effects effects = new Effects();
    public final Army army = new Army();

    /** The display's own state for this world (the desktop's minimap); the rules never read it. */
    public Object view;

    public final Abilities abilities = new Abilities(this);
    public final ArrayList<Pickup> pickups = new ArrayList<>();
    public double potionChance = POTION_CHANCE;
    public Unit player;
    /** Bot shamans sharing the world (Adventure). */
    public final ArrayList<BotShaman> bots = new ArrayList<>();
    /** Relations between the shamans (the player and the bots). */
    public final Diplomacy diplomacy = new Diplomacy(this);
    /** What allied shamans share. */
    public final Allies allies = new Allies(this);
    /** The player's order: his shaman, army and heroes attack the rival bot shamans near him (off: they ignore every bot). */
    public boolean attackRivals;
    /** Rival bot shamans the player defeated in this run (leaderboard). */
    public int rivalsBeaten;
    /** The player's order [G]: his side leaves the wild alone, but for those that hurt it (see {@link #spares}). */
    public boolean spareWild;
    /** A pack that hurt the player's side is fought for this long after its last blow. */
    private static final double STRUCK_SECONDS = 8;

    /** Recent news of the world (rival shamans), shown above the minimap for a few seconds. */
    public record Event(String text, Rgb color, double time) {
    }

    public final ArrayDeque<Event> events = new ArrayDeque<>();

    public void event(String text, Rgb color) {
        events.addLast(new Event(text, color, time));
        while (events.size() > 5) {
            events.removeFirst();
        }
        System.out.println("[EVENT] " + text);
    }

    public final RunStats stats = new RunStats();
    public double time;
    public boolean paused;

    // END OF RUN
    public boolean ending;
    public boolean victory;
    public String endTitle;
    private double endTimer;

    // DASH
    public double dashTimer, dashCooldown;
    public double dashCooldownMax = DASH_COOLDOWN;
    public static final double DASH_COOLDOWN = 4.0;
    public final double[] tmp = new double[2];

    // Tunables
    public static final double MINION_ENGAGE_TILES = 5.5;   // minions look for enemies this far
    public static final double MINION_LEASH_TILES = 8.5;    // ...but only near the shaman
    // This far from its place (tiles) a creature goes this many times as fast as its shaman; near it, at most this many times its own speed
    private static final double FAR_BEHIND = 8, CATCHES_UP = 1.2, NEAR_PACE = 1.3;
    /** How the player's army reaches him. */
    private final ArmyWays toShaman = new ArmyWays(this);
    public static final double AGGRO_TILES = 5.0;           // aggressive animals notice you
    public static final double CHASE_TILES = 11.0;          // pack keeps chasing this far from its target
    public static final double HUNT_TILES = 60.0;           // endless waves hunt you anywhere
    /** Roaming packs chase what they can see this far (no leash) and look for it this long once it is out of sight. */
    public static final double SIGHT_TILES = 12.0, SEARCH_SECONDS = 4.0;
    // A pack forgets a shaman's side this far out of its attack reach, checked over FORGET_SECONDS (every member thinks 4 times
    // a second)
    public static final double FORGET_TILES = Double.parseDouble(System.getProperty("jn.forget", "2")), FORGET_SECONDS = 0.6;
    /** Roaming packs walk to a spot this far away every so often, at this share of their speed. */
    public static final double ROAM_MIN_TILES = 6, ROAM_MAX_TILES = 14, ROAM_SPEED = 0.45;
    /**
     * Wild species fight each other (Adventure): an aggressive creature attacks another species' roaming pack this
     * close; a pack already fighting looks for more of them a bit farther (passive species only fight back).
     */
    public static final double RIVAL_TILES = 5.0, RIVAL_ANGRY_TILES = 8.0;

    // Day and night
    /** A full day lasts 24 minutes of run time (1 game minute per second); a run starts at START_HOUR (-Djn.clock). */
    public static final double DAY_SECONDS = 24 * 60;
    public static final double START_HOUR = Double.parseDouble(System.getProperty("jn.clock", "8"));
    /** Elite packs are this many times more common at night (not in Adventure, see {@link #naturalEliteChance}). */
    public static double NIGHT_ELITE_MUL;
    /** Share of new packs that are an elite species (1 in 25; Endless, see {@link #eliteChance}). */
    public static double ELITE_PACK_CHANCE;
    /** Adventure: share of new packs at night that are a roaming elite. Elite spots and Endless have their own. */
    public static double NIGHT_ELITE_CHANCE;

    static {
        balance();
    }

    /**
     * The elite numbers of balance.properties: at the start, and again at a live save of the creature designer (debug mode): the
     * next pack drawn uses them.
     */
    static void balance() {
        NIGHT_ELITE_MUL = Balance.number("elite.endless_night_mul", 2, 0, 20);
        ELITE_PACK_CHANCE = Balance.number("elite.endless_chance", 0.04, 0, 1);
        NIGHT_ELITE_CHANCE = Balance.number("elite.adventure_night_chance", 0.02, 0, 1);
    }
    static final int NIGHT_ALPHA = 195;
    private int nightState = -1;
    public static final double REGEN_DELAY = 7.0;           // seconds without combat before regen
    public static final double REGEN_RATE = 0.015;          // fraction of max hp per second
    public static final double HUT_HEAL_RATE = 0.10;       // camp hut: fraction of max hp per second
    /**
     * Every wild creature always heals FIGHT_REGEN of its max health a second, and elites, mini bosses and bosses (the Phoenix
     * too) CALM_REGEN in all while not in combat. Not in combat: no target and neither hit nor been hit for CALM_SECONDS (the
     * slowest attack interval is 1.6 s), on their walk home and at their spot. A creature ignores whoever cannot outdo
     * FIGHT_REGEN (see {@link #ignores}).
     */
    public static final double FIGHT_REGEN = 0.01, CALM_REGEN = 0.10, CALM_SECONDS = 2.0;
    /** A shaman this close to a hut heals its party: wherever the camp hut's prompt shows. */
    public static final double HUT_HEAL_TILES = CampHut.REACH_TILES;

    // Progression tunables
    // XP curve: packs of the level's weakest species needed per level (5 at level 1, +12.5 per level, at most 75).
    // A species below the shaman's level gives half the XP per level of difference, so the shaman stays near the
    // level of the species he can beat: one level above them takes minutes, two levels above is a long grind.
    // Levels only raise the shaman's health (Progression.shamanToughness) and the army size, never the army's strength.
    public static final double PACKS_FIRST_LEVEL = 5, PACKS_PER_LEVEL_GROWTH = 12.5, PACKS_PER_LEVEL_MAX = 75;
    /** XP of a species below the shaman's level: times this for each level of difference. */
    public static final double XP_BELOW_LEVEL = 0.5;
    public static final int BASE_ARMY = 3;              // army cap = 3 + level (+ camp bonus)
    /** Leadership ranks for one more creature below LEADERSHIP_LEVEL. */
    public static final int LEADERSHIP_RANKS = 2;
    /**
     * Most creatures in an army, heroes not counted; the rivals too. 30, reached at zone 10's entrance: see {@link #armyCap}.
     */
    public static final int MAX_ARMY = 30;
    /** The army limit below LEADERSHIP_LEVEL (zones 1-2). */
    public static final int EARLY_ARMY = 12;
    /** From this level (zone 3's entrance) Leadership, not the level, grows the army. */
    public static final int LEADERSHIP_LEVEL = 9;
    /** Level at which the limit reaches MAX_ARMY: zone 10's entrance (Progression.entryLevel(9)). */
    public static final int FULL_ARMY_LEVEL = 37;

    /**
     * The army limit at a level: EARLY_ARMY up to LEADERSHIP_LEVEL, then rising evenly with the level to MAX_ARMY at
     * FULL_ARMY_LEVEL, about +2.6 a zone (12, 15, 17, 20, 22, 25, 27, 30 at the entrances of zones 3 to 10).
     */
    public static int armyLimit(int level) {
        if (level <= LEADERSHIP_LEVEL) {
            return EARLY_ARMY;
        }
        double step = (MAX_ARMY - EARLY_ARMY) / (double) (FULL_ARMY_LEVEL - LEADERSHIP_LEVEL);
        return (int) Math.min(MAX_ARMY, Math.round(EARLY_ARMY + (level - LEADERSHIP_LEVEL) * step));
    }

    /**
     * Creatures an army holds at a level with `leadership` Leadership ranks, the player's and the rivals'. Below
     * LEADERSHIP_LEVEL as before: 3 + level + 1 every 2 ranks, EARLY_ARMY at most. From it: 12, plus 1 for each rank past the
     * 2nd, up to {@link #armyLimit}: 20 ranks fill the 30 of zone 10. Leadership's prices (Upgrade) are set so that 20 minutes
     * of each zone's essence keep up with the limit.
     */
    public static int armyCap(int level, int leadership) {
        if (level < LEADERSHIP_LEVEL) {
            return Math.min(EARLY_ARMY, BASE_ARMY + level + leadership / LEADERSHIP_RANKS);
        }
        return Math.min(armyLimit(level), EARLY_ARMY + Math.max(0, leadership - 2));
    }
    public static final double POTION_CHANCE = 0.035;   // potion drop chance per wild kill
    public static final double CAPTURE_CHANCE = 0.50;   // taming chance (+5% per Taming rank); elites, mini bosses and bosses: always

    // Progression state (upgrade multipliers are set by the mode from the save file)
    public int level = 1;
    public double xp;
    public double hpUpgradeMul = 1, xpMul = 1;
    public int capBonus;
    public double essenceMul = 1;
    public double captureChance = CAPTURE_CHANCE;
    public double enemyMul = 1, rewardMul = 1;   // harder cycles / endless waves
    public double essenceEarned;
    private boolean committed;
    /** Gear ranks (index = Item.ordinal, consumables 0), set by {@link #applyGear}. */
    public final int[] gear = new int[Item.values().length];
    /** The shaman's armor and staff: the save's in Adventure, none elsewhere. */
    public Equipment equipment = new Equipment();
    /** The shaman's class and what it gives the party: the save's in Adventure, none elsewhere. */
    public ClassBonus bonus = new ClassBonus(army, new Build());
    /** A shaman's walk on open ground, in pixels a second. */
    public static final double SHAMAN_SPEED = 215;
    /** Party speed (Swift Sandals) and night light (Spirit Lantern) multipliers. */
    public double partySpeedMul = 1, lanternMul = 1;
    /** Wind Feathers: the shaman, the army and the heroes cross water (and the sea wind carries them). */
    public boolean partyFlight;
    /** The sea wind (Adventure), null elsewhere. */
    public Mistral mistral;
    private double windLogTimer;
    /** Height of a flying party over water, in pixels. */
    public static final double HOVER_TILES = 0.35;
    /** Taming Bell: creatures still sure to join; Calming Incense: seconds left. */
    public int sureTames;
    public double calmTimer;

    // Fog of war: species known by this run (Adventure shares the save's array), explored map (Adventure only)
    public boolean[] discovered = new boolean[AnimalType.count()];
    /** Creatures of each species tamed (the save's counts in Adventure, this run's in Endless). */
    public int[] tamed = new int[AnimalType.count()];
    public FogMap fog;
    public final HeroRoster heroes;
    public final Behaviors behaviors;

    private static final Rgb CAPTURE_TEXT = Rgb.of(140, 255, 150);
    private static final Rgb LEVEL_TEXT = Rgb.of(255, 225, 90);
    private static final Rgb ESCAPED_TEXT = Rgb.of(170, 170, 180);
    private static final Rgb DISCOVERY_TEXT = Rgb.of(150, 210, 255);
    private static final Rgb POTION_TEXT = Rgb.of(255, 120, 140);
    private static final Rgb DMG_TAKEN = Rgb.of(255, 90, 80);
    private static final Rgb DMG_DEALT = Rgb.of(255, 245, 210), DMG_OTHERS = Rgb.of(170, 175, 185);

    public World(Host host, GameMode mode) {
        this.host = host;
        this.ts = host.tileSize;
        this.mode = mode;
        this.grid = new SpatialGrid(ts * 2);
        this.camera = new Camera(host);
        this.heroes = new HeroRoster(this);
        this.behaviors = new Behaviors(this);
        host.tracked = camera;
        mode.attach(this);
    }

    public void start() {
        mode.start();
        debugSpawn();
        flushAdds();
        if (player != null) {
            camera.snapTo(player.x, player.y);
        }
    }

    /** Debug: -Djn.spawn=ember_dragon or -Djn.spawn=goblin_archer:4,bee:3 spawns packs next to the shaman. */
    private void debugSpawn() {
        String spec = System.getProperty("jn.spawn");
        if (spec == null || player == null) {
            return;
        }
        int i = 0;
        for (String part : spec.split(",")) {
            String[] kv = part.trim().split(":");
            AnimalType t = AnimalType.byId(kv[0]);
            int n = kv.length > 1 ? Integer.parseInt(kv[1]) : 1;
            double angle = i++ * 1.3;
            WildPack p = spawnPack(t, player.x + Math.cos(angle) * ts * 7, player.y + Math.sin(angle) * ts * 7, n, 12);
            p.angerAtShaman(time + 3);
        }
    }

    // ------------------------------------------------------------------ SPAWNING

    public void addUnit(Unit u) {
        toAdd.add(u);
    }

    private void flushAdds() {
        if (!toAdd.isEmpty()) {
            units.addAll(toAdd);
            toAdd.clear();
        }
    }

    public Unit spawnPlayer(double x, double y, double maxHp, double dmg) {
        Unit p = new Unit(null, Unit.TEAM_PLAYER, ts);
        p.setSize(1.6, ts);
        p.radius = ts * 0.32;
        p.baseMaxHp = maxHp;
        p.baseDmg = dmg;
        p.maxHp = maxHp;
        p.hp = maxHp;
        p.dmg = dmg;
        p.atkInterval = 0.6;
        p.speed = SHAMAN_SPEED;
        p.reach = ts * 1.0;
        p.setPosition(x, y);
        player = p;
        addUnit(p);
        refreshPlayerStats();
        p.hp = p.maxHp;
        updateArmyCap();
        return p;
    }

    public WildPack spawnPack(AnimalType type, double x, double y, int count, double leashTiles) {
        WildPack pack = new WildPack(type, x, y, leashTiles * ts);
        pack.fedAt = time - Math.random() * HUNGER_SECONDS;      // some are nearly hungry, most are not
        addToPack(pack, type, count);
        packs.add(pack);
        return pack;
    }

    /** Add wild animals around the home of an existing pack (boss escorts...). */
    public void addToPack(WildPack pack, AnimalType type, int count) {
        double x = pack.homeX, y = pack.homeY;
        for (int i = 0; i < count; i++) {
            Unit u = new Unit(type, Unit.TEAM_WILD, ts);
            u.rescale(enemyMul, enemyMul, Points.grown(enemyMul));
            u.hp = u.maxHp;
            double angle = Math.random() * Math.PI * 2;
            double r = (pack.members.isEmpty()) ? 0 : ts * (0.6 + Math.random() * (0.8 + u.px / (double) ts));
            double px = x + Math.cos(angle) * r;
            double py = y + Math.sin(angle) * r;
            if (isBlocked(px, py, u)) {
                px = x;
                py = y;
            }
            u.setPosition(px, py);
            u.setHome(x, y);
            u.pack = pack;
            pack.members.add(u);
            addUnit(u);
        }
    }

    /** Random walkable spot inside the tile rectangle, at least minDist pixels away from the shaman. -1 if none found. */
    public boolean randomSpotIn(int col0, int row0, int col1, int row1, double minDistFromPlayer, double[] out) {
        for (int attempt = 0; attempt < 40; attempt++) {
            int col = col0 + (int) (Math.random() * (col1 - col0 + 1));
            int row = row0 + (int) (Math.random() * (row1 - row0 + 1));
            if (host.tileM.isSolidTile(col, row)) {
                continue;
            }
            // Avoid spawning glued to walls (big animals)
            if (host.tileM.isSolidTile(col + 1, row) || host.tileM.isSolidTile(col - 1, row)
                    || host.tileM.isSolidTile(col, row - 1)) {
                continue;
            }
            double x = col * ts + ts / 2.0;
            double y = row * ts + ts * 0.8;
            if (player != null && player.distanceTo(x, y) < minDistFromPlayer) {
                continue;
            }
            out[0] = x;
            out[1] = y;
            return true;
        }
        return false;
    }

    /** Finish the run: the world keeps animating a moment, then the end screen shows. */
    public void endRun(boolean victory, String title) {
        if (ending) {
            return;
        }
        ending = true;
        this.victory = victory;
        this.endTitle = title;
        endTimer = victory ? 3.0 : 2.2;
        commitRun();
    }

    public boolean isOnScreen(double x, double y, double margin) {
        int camX = camera.getCameraWorldX();
        int camY = camera.getCameraWorldY();
        return x > camX - margin && x < camX + host.screenWidth + margin
                && y > camY - margin && y < camY + host.screenHeight + margin;
    }

    // ------------------------------------------------------------------ UPDATE

    public void update(double dt) {
        if (paused) {
            return;
        }
        time += dt;
        flushAdds();
        if (runOver(dt)) {
            return;
        }
        rebuildActiveWindow();
        if (player != null && !player.dead) {
            playerInput(dt);
        }
        for (int i = 0; i < bots.size(); i++) {
            bots.get(i).update(dt);
        }
        diplomacy.update(dt);
        think(dt);
        move(dt);
        fight(dt);
        if (mistral != null) {
            mistral.update(dt);
        }
        behaviors.update(dt);
        calmTimer = Math.max(0, calmTimer - dt);
        if (DebugFlags.god && player != null && !player.dead) {
            player.hp = player.maxHp;
        }
        processDeaths();
        if (mode.trial() == null) {      // the shaman's own wait
            heroes.update(dt);
        }
        abilities.update(dt);
        bonus.power.update(dt);
        updatePickups(dt);
        mode.update(dt);
        flushAdds();
        effects.update(dt);
        Unit watched = WATCH_BOT >= 0 && WATCH_BOT < bots.size() ? bots.get(WATCH_BOT).unit : null;
        if (watched != null) {
            camera.follow(watched.x, watched.y, dt);   // dev tests: -Djn.watchBot=<bot index>, the camera follows it
        } else if (player != null) {
            camera.follow(player.x, player.y, dt);
        }
    }

    /** The run's clock, night and day; true once a run that ended has shown its end. */
    private boolean runOver(double dt) {
        if (ending) {
            endTimer -= dt;
            if (endTimer <= 0) {
                host.display.runEnded(this);
            }
            return endTimer <= 0;
        }
        stats.time += dt;
        stats.maxArmy = Math.max(stats.maxArmy, army.size());
        int n = isNight() ? 1 : 0;
        if (n != nightState) {
            if (nightState >= 0) {
                mode.onNightChange(n == 1);
            }
            nightState = n;
        }
        return false;
    }

    /** Every creature near a simulation centre decides who it fights and where it walks. */
    private void think(double dt) {
        countSideDamage();
        toShaman.update();
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            if (u.dead || u.isPlayer || u.isVillager() || !u.active) {
                continue;
            }
            u.thinkTimer -= dt;
            if (u.isDown()) {
                u.stop();
                continue;
            }
            if (u.team != Unit.TEAM_WILD) {
                followerBehaviour(u, dt);
            } else {
                wild.act(u, dt);
            }
            behaviors.think(u, dt);
        }
        for (int i = 0; i < packs.size(); i++) {
            hunt(packs.get(i), dt);
            roamPack(packs.get(i), dt);
        }
    }

    /** Movement, with soft separation between creatures. */
    private void move(double dt) {
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            u.sepX = 0;
            u.sepY = 0;
            if (!u.dead && u.active && !u.isVillager()) {
                grid.separate(u, 0.35, u.isPlayer || u.squeezes ? friendsOf(u.team) : 0);
            }
        }
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            if (!u.dead && u.active) {
                move(u, dt);
            }
        }
    }

    /** This side and its allies, as a bit mask (bit t = team t). */
    private int friendsOf(int team) {
        int friends = 1 << team | (diplomacy.allied(team, Unit.TEAM_PLAYER) ? 1 << Unit.TEAM_PLAYER : 0);
        for (BotShaman b : bots) {
            friends |= diplomacy.allied(team, b.team) ? 1 << b.team : 0;
        }
        return friends;
    }

    private void move(Unit u, double dt) {
        double sp = u.effectiveSpeed() * dt * (u.team == Unit.TEAM_PLAYER ? partySpeedMul : 1);
        double dx = u.moveX * sp + u.sepX, dy = u.moveY * sp + u.sepY;
        if (u.backwards && u.target != null) {
            u.facingLeft = u.target.x < u.x;
        } else if (u.moveX < -0.1) {
            u.facingLeft = true;
        } else if (u.moveX > 0.1) {
            u.facingLeft = false;
        }
        double ox = u.x, oy = u.y;
        if (dx != 0 || dy != 0) {
            moveWithCollisions(u, dx, dy);
        }
        if (u.team == Unit.TEAM_PLAYER) {
            flight(u, dt);
        }
        // Measured velocity, smoothed (a shot aims where its target is heading)
        double vk = Math.min(1, dt * 10);
        u.velX += ((u.x - ox) / dt - u.velX) * vk;
        u.velY += ((u.y - oy) / dt - u.velY) * vk;
        if (u.moveX != 0 || u.moveY != 0) {
            u.animTime += dt;
            // Only the ground it covers its own way: pushed aside or held by a wall, its feet do not run
            double along = (u.x - ox) * u.moveX + (u.y - oy) * u.moveY;
            u.steps.cover(Math.max(0, along) / Math.hypot(u.moveX, u.moveY) / Math.max(1, u.drawPx()), dt);
        }
        u.moveSpeedMul = 1;
        u.backwards = false;
    }

    /** Timers, healing and attacks. */
    private void fight(double dt) {
        boolean[] hutHeal = hutHealingTeams();
        Village village = mode.village();
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            if (u.dead || !u.active) {
                continue;
            }
            u.tick(dt);
            if (u.hp < u.maxHp) {
                Boolean byVillage = village == null ? null : village.camp.heals(u);
                heal(u, dt, byVillage != null ? byVillage : u.team >= 0 && u.team < hutHeal.length && hutHeal[u.team]);
            }
            Unit t = u.target;
            if (u != player && t != null && !t.dead && u.atkTimer <= 0 && !u.isDown() && u.inReach(t) && hasLineOfSight(u, t)) {
                attack(u, t);
            }
        }
    }

    /**
     * The shaman heals out of combat, wild creatures and the people of the village always (elites, mini bosses and bosses more out of combat); the army heals
     * with Rally, tamed healers, at a camp hut and where it waits outside the village.
     */
    private static void heal(Unit u, double dt, boolean atHut) {
        if (u.isPlayer || u.team == Unit.TEAM_WILD || u.isVillager()) {
            double rate = u.isPlayer ? (u.combatTimer > REGEN_DELAY ? REGEN_RATE : 0)
                    : (u.elite || u.boss) && u.target == null && u.combatTimer > CALM_SECONDS ? CALM_REGEN : FIGHT_REGEN;
            u.hp = Math.min(u.maxHp, u.hp + u.maxHp * rate * dt);
        }
        if (atHut) {
            u.hp = Math.min(u.maxHp, u.hp + u.maxHp * HUT_HEAL_RATE * dt);
        }
    }

    /** Dev tests: the camera follows this bot while it is live (-Djn.watchBot=<index>), -1 for the player. */
    private static final int WATCH_BOT = Integer.getInteger("jn.watchBot", -1);

    // Active window: only this square around each simulation centre is simulated (huge worlds)
    public static final int ACTIVE_TILES = 160;

    /**
     * Simulation centres: the player, then every bot shaman with a live unit. Each centre gets the player's whole world around
     * it: the same active window, the same packs, bosses and map regions.
     */
    public final ArrayList<double[]> centres = new ArrayList<>();

    private void rebuildActiveWindow() {
        centres.clear();
        centres.add(new double[]{player != null ? player.x : camera.getWorldX(), player != null ? player.y : camera.getWorldY()});
        for (BotShaman b : bots) {
            if (b.unit != null && !b.unit.dead) {
                centres.add(new double[]{b.unit.x, b.unit.y});
            }
        }
        int worldW = host.tileM.getWorldWidth(), worldH = host.tileM.getWorldHeight();
        int win = ACTIVE_TILES * ts;
        ArrayList<double[]> rects = new ArrayList<>(centres.size());
        for (double[] c : centres) {
            double ox = 0, oy = 0;
            int w = worldW, h = worldH;
            if (worldW > win) {
                ox = Math.max(0, Math.min(worldW - win, c[0] - win / 2.0));
                w = win;
            }
            if (worldH > win) {
                oy = Math.max(0, Math.min(worldH - win, c[1] - win / 2.0));
                h = win;
            }
            rects.add(new double[]{ox, oy, w, h});
            host.tileM.prefetch((int) (c[0] / ts), (int) (c[1] / ts));
        }
        grid.rebuild(units, rects);
    }


    private void playerInput(double dt) {
        Unit p = player;
        double[] way = host.input.way();
        p.moveX = way[0];
        p.moveY = way[1];
        boolean stands = way[0] == 0 && way[1] == 0;
        if (DebugFlags.fastMove && host.input.boostHeld()) {
            p.moveSpeedMul = 4;
        }

        // Abilities
        if (host.input.isPressed(Action.RALLY)) {
            abilities.use(Abilities.RALLY);
        }
        if (host.input.isPressed(Action.WAR_CRY)) {
            abilities.use(Abilities.WAR_CRY);
        }
        if (host.input.isPressed(Action.SPIRIT_BOLT)) {
            abilities.use(Abilities.SPIRIT_BOLT);
        }
        if (host.input.isPressed(Action.POWER)) {
            usePower();
        }
        if (mode.hasEconomy()) {
            Action[] items = {Action.ITEM_1, Action.ITEM_2, Action.ITEM_3};
            for (int i = 0; i < items.length; i++) {
                if (host.input.isPressed(items[i])) {
                    useItem(i);
                }
            }
        }

        // Dash (short burst, invulnerable while dashing)
        dashCooldown -= dt;
        if (dashTimer > 0) {
            dashTimer -= dt;
            if (stands) {
                p.moveX = p.facingLeft ? -1 : 1;
                p.moveY = 0;
            }
            p.moveSpeedMul *= 3.2;
        } else if (host.input.isPressed(Action.DASH) && dashCooldown <= 0) {
            dashTimer = 0.2;
            dashCooldown = dashCooldownMax;
            effects.ring(p.x, p.y, 4, ts * 0.9, Rgb.of(200, 230, 255), 0.3);
        }

        // Auto attack the nearest enemy in reach
        if (p.atkTimer <= 0) {
            Unit t = nearestVisibleIn(p, p.reach + ts * 1.2, strikeMask(p.team), null, 0);
            if (t != null && p.inReach(t)) {
                p.facingLeft = t.x < p.x;
                attack(p, t);
            }
        }
    }

    /** Creatures and heroes: fight enemies near the shaman, otherwise keep formation. */
    private void followerBehaviour(Unit u, double dt) {
        ArmyCamp camp = mode.village() == null ? null : mode.village().camp;
        Unit player = leaderOf(u, camp);
        if (player == null || player.dead) {
            u.stop();
            return;
        }
        if (camp != null && camp.rests(u)) {
            u.target = null;
            keepFormation(u, player);
            return;
        }
        u.reachMul = u.kind == Behaviors.RANGED ? bonusOf(u.team).shotReach() : 1;
        if (u.thinkTimer <= 0) {
            u.thinkTimer = 0.25;
            double engage = MINION_ENGAGE_TILES * ts * u.reachMul;
            Unit t = u.target;
            boolean keep = t != null && !t.dead && t.distanceTo(player) < MINION_LEASH_TILES * ts
                    && u.distanceTo(t) < engage * 1.5 && (u.bot == null || !ignores(t, u)) && mayFight(u, t)
                    && hasLineOfSight(u, t);
            if (!keep) {
                u.target = u.bot != null ? nearestFoe(u, engage, strikeMask(u.team), player, MINION_LEASH_TILES * ts)
                        : nearestVisibleIn(u, engage, strikeMask(u.team), player, MINION_LEASH_TILES * ts);
            }
            u.target = facing(u, u.target);
        }

        if (camp != null && u.target != null && camp.leaves(u, u.target)) {
            u.target = null;
        }
        Unit t = u.target;
        if (t != null && !t.dead && goesBack(u, t, player)) {
            keepFormation(u, player);
            u.backwards = true;
            return;
        }
        if (t != null && !t.dead) {
            if (u.inReach(t)) {
                u.stop();
                u.facingLeft = t.x < u.x;
            } else {
                u.moveToward(t.x, t.y);
                u.moveSpeedMul = 1.1;
            }
            return;
        }
        keepFormation(u, player);
    }

    /** Whom it stands around: its shaman, or the fire of the camp outside the village. */
    private Unit leaderOf(Unit u, ArmyCamp camp) {
        return camp != null ? camp.leaderOf(u) : u.bot != null ? u.bot.unit : player;
    }

    /** A shooter of a shaman whose army shoots backwards: it goes with him when he walks away from its target, and shoots on. */
    private boolean goesBack(Unit u, Unit t, Unit shaman) {
        return u.kind == Behaviors.RANGED && shaman.moveX * (t.x - shaman.x) + shaman.moveY * (t.y - shaman.y) < 0
                && bonusOf(u.team).shootsBackwards();
    }

    /** To its place around the shaman at once. */
    void bring(Unit u, Unit shaman) {
        Army.slotOffset(u.slot, ts, tmp);
        boolean blocked = isBlocked(shaman.x + tmp[0], shaman.y + tmp[1], u);
        u.setPosition(shaman.x + (blocked ? 0 : tmp[0]), shaman.y + (blocked ? 0 : tmp[1]));
        u.target = null;
        u.via = null;
    }

    /** To its place around the shaman. */
    private void keepFormation(Unit u, Unit shaman) {
        Army.slotOffset(u.slot, ts, tmp);
        double[] place = {shaman.x + tmp[0], shaman.y + tmp[1]};
        ArmyCamp camp = mode.village() == null ? null : mode.village().camp;
        ArmyWay toCamp = null;
        if (camp != null) {
            place = camp.place(u, place[0], place[1]);
            toCamp = camp.ways(u);
        }
        double[] first = (toCamp != null ? toCamp : toShaman.of(u.bot)).first(u, shaman, place);
        double d = u.distanceTo(place[0], place[1]) / ts;
        if (d > 0.4) {
            u.moveToward(first[0], first[1]);
            // Far behind it goes a little faster than he does, whatever its own speed: a slow creature would never catch up. Not on
            // the way to the camp, where nobody walks before it
            double asHim = shaman.effectiveSpeed() / Math.max(1, u.speed);
            u.moveSpeedMul = d > FAR_BEHIND ? toCamp != null ? NEAR_PACE : CATCHES_UP * asHim : Math.max(Math.min(NEAR_PACE, 0.8 + d / 3), asHim * (d > 1.5 ? CATCHES_UP : 0.9));
        } else {
            u.stop();
        }
    }

    /**
     * Hunger: HUNGER_SECONDS after its last meal a wild pack is hungry. It then ignores nobody, not even packs and shamans'
     * sides too weak for it, peaceful species included, and goes after the nearest weaker pack within HUNT_PACK_TILES. One kill
     * feeds the whole pack, GUARD_MEALS a boss's or a mini boss's ("when a boss has eaten enough species not to be hungry
     * anymore it go back to its spot"). Adventure only: Endless waves hunt anyway.
     */
    public static final double HUNGER_SECONDS = Double.parseDouble(System.getProperty("jn.hunger", "720"));
    public static final int GUARD_MEALS = 3;
    /** How far a hungry pack looks for prey (a guard: from its spot), and how far from its spot a hunting guard may go. */
    public static final double HUNT_PACK_TILES = 16, HUNT_AWAY_TILES = 22;
    /** A guard hunts only packs under this share of its strength: it must come back to its spot alive. */
    private static final double GUARD_CAUTION = 0.7;
    /** Seconds a pack keeps after the same prey, and between two looks for one. */
    private static final double HUNT_SECONDS = 40, HUNT_RETRY = 8;

    public boolean isHungry(WildPack pack) {
        return pack != null && !pack.hunting && !pack.shutIn && time - pack.fedAt >= HUNGER_SECONDS && mode.wildInfighting();
    }

    /** Choose and follow a hungry pack's prey; a guard back at its spot gets its leash again. */
    private void hunt(WildPack pack, double dt) {
        Unit lead = pack.leader();
        if (pack.hunting || lead == null || !lead.active) {
            return;
        }
        if (!isHungry(pack)) {
            pack.prey = null;
        }
        if (pack.away && pack.prey == null && !pack.aggro && lead.distanceTo(pack.homeX, pack.homeY) < ts * 2) {
            pack.away = false;
            pack.gaveUp &= !pack.type.boss;      // at its spot a boss notices as far as ever
            System.out.printf("[HUNGER] %s is back at its spot (t=%.0f s)%n", pack.type.id, stats.time);
        }
        if (pack.returning || !isHungry(pack)) {
            return;
        }
        pack.huntTimer -= dt;
        if (pack.prey != null && (pack.prey.leader() == null || pack.huntTimer <= 0 && !pack.aggro)) {
            pack.prey = null;
            pack.huntTimer = HUNT_RETRY;
        }
        if (pack.prey == null && pack.huntTimer <= 0 && !pack.aggro) {
            pack.prey = pickPrey(pack, lead);
            pack.huntTimer = pack.prey != null ? HUNT_SECONDS : HUNT_RETRY;
            if (pack.prey != null && !pack.roams) {
                if (!pack.away) {
                    System.out.printf("[HUNGER] %s leaves its spot to hunt %s (t=%.0f s)%n", pack.type.id, pack.prey.type.id, stats.time);
                }
                pack.away = true;
            }
        }
    }

    /** The nearest weaker pack of another species that this one can walk straight to, or null. */
    private WildPack pickPrey(WildPack pack, Unit lead) {
        double power = packPower(pack) * (pack.roams ? 1 : GUARD_CAUTION), best = HUNT_PACK_TILES * ts;
        WildPack prey = null;
        for (int i = 0; i < packs.size(); i++) {
            WildPack p = packs.get(i);
            Unit q = p.leader();
            if (q == null || p.type == pack.type || !isRival(lead, q)) {
                continue;
            }
            double d = pack.roams ? lead.distanceTo(q) : q.distanceTo(pack.homeX, pack.homeY);
            if (d < best && packPower(p) < power && !ignores(q, lead) && !mode.isSafeArea(q.x, q.y)
                    && clearLine(lead.x, lead.y, q.x, q.y)) {
                best = d;
                prey = p;
            }
        }
        return prey;
    }

    /** What a pack can do before it dies: each member strikes as long as the health of those that fall before it lasts. */
    private static double packPower(WildPack pack) {
        double hp = 0, power = 0;
        for (Unit m : pack.members) {
            if (!m.dead) {
                hp += m.toughness();
                power += hp * damagePerSecond(m);
            }
        }
        return power;
    }

    /** A creature of this pack killed something: it feeds the whole pack (GUARD_MEALS kills when a guard is hungry). */
    private void feed(WildPack pack) {
        boolean hungry = isHungry(pack);
        if (hungry && ++pack.meals < (pack.type.boss ? GUARD_MEALS : 1)) {
            return;
        }
        pack.fedAt = time;
        pack.meals = 0;
        pack.prey = null;
        if (hungry && !pack.roams) {
            // Enough: a guard leaves the other wild creatures and walks home (it still answers whoever attacks it)
            pack.aggro = pack.angryAtPlayer;
            for (Unit m : pack.members) {
                if (m.target != null && m.target.team == Unit.TEAM_WILD) {
                    m.target = null;
                }
            }
            System.out.printf("[HUNGER] %s has eaten enough (t=%.0f s)%n", pack.type.id, stats.time);
        }
    }

    /** Damage a second of each side (by team), all its creatures, heroes and its shaman added up; see {@link #ignores}. */
    private final double[] sideDps = new double[Integer.SIZE];

    /** Damage a second of one creature: its hits (War Cry while it lasts) and the poison they leave. */
    private static double damagePerSecond(Unit u) {
        double hit = u.blow();
        return hit / u.atkInterval + (u.type != null && u.type.has("venom") ? hit * Behaviors.POISON_SHARE : 0);
    }

    private void countSideDamage() {
        Arrays.fill(sideDps, 0);
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            if (u.dead || u.team == Unit.TEAM_WILD) {
                continue;
            }
            sideDps[u.team] += damagePerSecond(u);
            boolean bolt = u == player ? abilities.unlocked[Abilities.SPIRIT_BOLT]
                    : u.bot != null && u == u.bot.unit && u.bot.rank(Upgrade.SPIRIT_BOLT) > 0;
            if (bolt) {
                sideDps[u.team] += u.maxToughness() * Abilities.BOLT_SHAMAN_HP_SHARE / Abilities.COOLDOWN[Abilities.SPIRIT_BOLT];
            }
        }
        for (int team = 0; team < Diplomacy.TEAMS; team++) {
            sideDps[team] *= allies.strength(team);
        }
    }

    /**
     * Too strong to care: true when everything foe's side (or its wild pack) deals a second, added up, is less than the wild
     * creature u heals in a second (FIGHT_REGEN). It then does not notice them, attack them, nor react to their hits. Endless
     * waves and hungry packs hunt whoever is there; nobody is too strong for a village.
     */
    public boolean ignores(Unit u, Unit foe) {
        if (u.team != Unit.TEAM_WILD || foe.isVillager() || (u.pack != null && u.pack.hunting) || isHungry(u.pack)) {
            return false;
        }
        double dps = 0;
        if (foe.team != Unit.TEAM_WILD) {
            dps = sideDps[foe.team];
        } else if (foe.pack == null) {
            dps = damagePerSecond(foe);
        } else {
            for (Unit m : foe.pack.members) {
                dps += m.dead ? 0 : damagePerSecond(m);
            }
        }
        return dps < u.maxToughness() * FIGHT_REGEN;
    }

    /** The sides the wild creature u notices: the village, and every shaman's side but those it ignores. */
    int noticedMask(Unit u) {
        int mask = strikeMask(Unit.TEAM_WILD);
        if (u.pack != null && u.pack.hunting || isHungry(u.pack)) {
            return mask;
        }
        for (int t = 0; t < Diplomacy.TEAMS; t++) {
            if ((mask >> t & 1) != 0 && sideDps[t] < u.maxToughness() * FIGHT_REGEN) {
                mask ^= 1 << t;
            }
        }
        return mask;
    }

    /**
     * Packs give up a chase quickly: once one of a shaman's side has been within FORGET_TILES of the attack reach of a member,
     * the pack forgets that side as soon as all of it is farther than that from every member (before, while the pack comes at
     * what it noticed or at who hit it, farther than AGGRO_TILES + FORGET_TILES). It then ignores that side until attacked or
     * within FORGET_TILES of it. Bosses, mini bosses and their escorts keep their leash, Endless waves hunt. Called by each
     * member when it thinks.
     */
    void forgetShaman(Unit u, WildPack pack) {
        Unit t = u.target;
        if (t != null && t.team != Unit.TEAM_WILD) {
            double d = u.distanceTo(t);
            if (d - u.reach - u.radius - t.radius <= FORGET_TILES * ts) {
                pack.closedIn = true;
                pack.nearTime = Math.max(pack.nearTime, time);
            } else if (!pack.closedIn && d <= (AGGRO_TILES + FORGET_TILES) * ts) {
                pack.nearTime = Math.max(pack.nearTime, time);
            }
        }
        if (time - pack.nearTime <= FORGET_SECONDS) {
            return;
        }
        pack.angryAtPlayer = false;
        pack.gaveUp = true;
        pack.aggro = false;
        for (Unit m : pack.members) {
            if (m.target != null && m.target.team != Unit.TEAM_WILD) {
                m.target = null;
            }
            pack.aggro |= m.target != null;      // still fighting another species
        }
    }

    /**
     * Roaming packs: the home follows the leader, who walks to a new spot ROAM_MIN_TILES to ROAM_MAX_TILES away (in a
     * straight line it can walk) and rests a few seconds in between; an angry pack remembers where it last saw its
     * target and looks for it SEARCH_SECONDS.
     */
    void roamPack(WildPack pack, double dt) {
        if (!pack.roams || pack.hunting) {
            return;
        }
        Unit leader = pack.leader();
        if (leader == null || !leader.active) {
            return;
        }
        if (pack.aggro) {
            boolean seen = false;
            for (Unit m : pack.members) {
                if (!m.dead && m.target != null && !m.target.dead) {
                    pack.lastSeenX = m.target.x;
                    pack.lastSeenY = m.target.y;
                    seen = true;
                    break;
                }
            }
            pack.searchTimer = seen ? SEARCH_SECONDS : pack.searchTimer - dt;
            pack.hasRoamGoal = false;
            pack.roamTimer = 1 + Math.random() * 2;
            return;
        }
        pack.homeX = leader.x;
        pack.homeY = leader.y;
        pack.roamTimer -= dt;
        if (pack.hasRoamGoal) {
            pack.stuckTimer += dt;
            if (pack.stuckTimer >= 2.5) {
                if (leader.distanceTo(pack.stuckX, pack.stuckY) < ts * 0.5) {
                    pack.roamTimer = 0;      // blocked: pick another spot
                }
                pack.stuckX = leader.x;
                pack.stuckY = leader.y;
                pack.stuckTimer = 0;
            }
            if (leader.distanceTo(pack.roamX, pack.roamY) < ts * 0.7) {
                pack.hasRoamGoal = false;
                pack.roamTimer = 2 + Math.random() * 6;      // rest a moment
            }
        }
        if (pack.roamTimer <= 0) {
            pack.hasRoamGoal = false;
            pack.roamTimer = 1.5;
            pickRoamGoal(pack, leader);
        }
    }

    private void pickRoamGoal(WildPack pack, Unit leader) {
        for (int attempt = 0; attempt < 6; attempt++) {
            double a = Math.random() * Math.PI * 2;
            double r = (ROAM_MIN_TILES + Math.random() * (ROAM_MAX_TILES - ROAM_MIN_TILES)) * ts;
            double gx = leader.x + Math.cos(a) * r, gy = leader.y + Math.sin(a) * r;
            int col = (int) Math.floor(gx / ts), row = (int) Math.floor(gy / ts);
            if (host.tileM.isSolidTile(col, row) || host.tileM.isSolidTile(col, row - 1) || mode.isSafeArea(gx, gy)
                    || !clearLine(leader.x, leader.y, gx, gy)) {
                continue;
            }
            pack.roamTo(gx, gy, 25);
            return;
        }
    }

    // ------------------------------------------------------------------ DAY AND NIGHT

    /**
     * Seconds on the clock since day 1 at 0:00: START_HOUR at the start, one game minute per second of play. Adventure keeps it
     * in the save across runs and deaths (the season calendar); other modes count the run time.
     */
    private double clockSeconds() {
        double t = mode != null ? mode.clockTime() : stats.time;
        return START_HOUR / 24 * DAY_SECONDS + t + DebugFlags.clockShift;
    }

    /** Time of day in hours (0 to 24). */
    public double clockHours() {
        return (clockSeconds() % DAY_SECONDS) / DAY_SECONDS * 24;
    }

    /** Day on the clock (1 for the first one). */
    public int day() {
        return 1 + (int) (clockSeconds() / DAY_SECONDS);
    }

    /** The mornings there have been on the clock, a day begins for people when it is light. */
    int mornings() {
        return (int) Math.floor((clockSeconds() - MORNING_HOUR / 24 * DAY_SECONDS) / DAY_SECONDS);
    }

    private static final double MORNING_HOUR = 7;

    /** 0 by day, 1 at night: dusk from 19:00 to 20:00, dawn from 6:00 to 7:00 (always day without the cycle). */
    public double darkness() {
        if (mode == null || !mode.hasDayNight()) {
            return 0;
        }
        double h = clockHours();
        if (h >= 7 && h < 19) {
            return 0;
        }
        if (h >= 19 && h < 20) {
            return h - 19;
        }
        if (h >= 6 && h < 7) {
            return 7 - h;
        }
        return 1;
    }

    /** Night: from 19:30 to 6:30 (10 minutes of every 24). */
    public boolean isNight() {
        return darkness() >= 0.5;
    }

    /** Share of new packs that are an elite species: 1 in 25 by day, twice that at night (Adventure: {@link #naturalEliteChance}). */
    public double eliteChance() {
        return ELITE_PACK_CHANCE * (isNight() ? NIGHT_ELITE_MUL : 1);
    }

    /**
     * Adventure: share of new packs that are a roaming elite: 1 in 50 at night, none by day. Each elite spot keeps its elite
     * day and night.
     */
    public double naturalEliteChance() {
        return isNight() ? NIGHT_ELITE_CHANCE : 0;
    }


    private void updatePickups(double dt) {
        for (int i = pickups.size() - 1; i >= 0; i--) {
            Pickup pk = pickups.get(i);
            pk.life -= dt;
            if (player != null && !player.dead && player.distanceTo(pk.x, pk.y) < ts * 0.9) {
                // Potions heal the shaman only (the army heals with Rally)
                player.hp = Math.min(player.maxHp, player.hp + player.maxHp * Pickup.SELF_HEAL);
                effects.ring(player.x, player.y, 4, ts * 1.5, POTION_TEXT, 0.4);
                if (Shown.is("show.heal_numbers", this)) {
                    effects.text(player.x, player.y - player.px, "+" + Text.num(player.maxHp * Pickup.SELF_HEAL), POTION_TEXT);
                }
                pickups.remove(i);
            } else if (pk.life <= 0) {
                pickups.remove(i);
            }
        }
    }

    // ------------------------------------------------------------------ LINE OF SIGHT

    /** True if no blocking tile lies between the two units (walls, gates, trees, water). */
    public boolean hasLineOfSight(Unit a, Unit b) {
        boolean overWater = (partyFlight && (a.team == Unit.TEAM_PLAYER || b.team == Unit.TEAM_PLAYER));
        return clearLine(a.x, a.y, b.x, b.y, overWater);
    }

    /** True if no blocking tile lies on the straight line between two points (feet positions). */
    public boolean clearLine(double ax, double ay, double bx, double by) {
        return clearLine(ax, ay, bx, by, false);
    }

    /** Like clearLine; overWater: water, bog and lava do not hide (a flying party sees over the sea). */
    public boolean clearLine(double ax, double ay, double bx, double by, boolean overWater) {
        double x0 = ax, y0 = ay - ts * 0.2;
        double x1 = bx, y1 = by - ts * 0.2;
        double dist = Math.hypot(x1 - x0, y1 - y0);
        int steps = (int) (dist / (ts * 0.33));
        int lastCol = -1, lastRow = -1;
        for (int i = 1; i < steps; i++) {
            double t = i / (double) steps;
            int col = (int) ((x0 + (x1 - x0) * t) / ts);
            int row = (int) ((y0 + (y1 - y0) * t) / ts);
            if (col == lastCol && row == lastRow) {
                continue;
            }
            lastCol = col;
            lastRow = row;
            if (host.tileM.isSolidGround(col, row) && !(overWater && host.tileM.isWaterTile(col, row))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Party flight (Wind Feathers): over water the party hovers (a bob and a ground shadow, see Unit.hover) and the
     * sea wind carries it over the open sea.
     */
    private void flight(Unit u, double dt) {
        boolean over = partyFlight && host.tileM.isWaterTile((int) (u.x / ts), (int) ((u.y - 2) / ts));
        double target = over ? HOVER_TILES * ts : 0;
        u.hover += (target - u.hover) * Math.min(1, dt * 5);
        if (u.hover < 0.5 && !over) {
            u.hover = 0;
        }
        if (!over || mistral == null) {
            return;
        }
        double[] v = mistral.at(u.x, u.y);
        if (v != null) {
            moveWithCollisions(u, v[0] * dt, v[1] * dt);
            if (u == player && (windLogTimer -= dt) <= 0) {
                windLogTimer = 5;
                System.out.printf(Locale.ROOT, "[WIND] drift %.2f,%.2f tiles/s (gust x%.2f) at tile %d,%d%n",
                        v[0] / ts, v[1] / ts, mistral.gust(), (int) (u.x / ts), (int) (u.y / ts));
            }
        }
    }

    private Unit losRefUnit;
    private final Comparator<Unit> byDistance = (u1, u2) ->
            Double.compare(losRefUnit.distanceTo(u1), losRefUnit.distanceTo(u2));

    /**
     * A shaman's creatures fight another shaman's only while their sides are at war: the player's on the player's order [R]
     * alone, even one that attacks them; a rival's no longer once peace is made.
     */
    private boolean mayFight(Unit u, Unit foe) {
        return u.team == Unit.TEAM_WILD || !u.isVillager() && (strikeMask(u.team) & 1 << foe.team) != 0 && !spares(u.team, foe);
    }

    /** That side leaves this wild creature alone, on the player's order: none of its pack hurt it lately. Not in a fight of the Trainer's. */
    boolean spares(int team, Unit foe) {
        return spareWild && team == Unit.TEAM_PLAYER && foe.team == Unit.TEAM_WILD && time - foe.struckAt() > STRUCK_SECONDS && mode.trial() == null;
    }

    /**
     * Teams a unit of this team fights, as a bit mask (bit t = team t): wild creatures fight every shaman side; a
     * shaman side fights the wild creatures and the sides it is hostile to, the player's also those of his order (see
     * bots.Diplomacy).
     */
    public int hostileMask(int team) {
        if (team == Unit.TEAM_WILD) {
            int m = 1 << Unit.TEAM_PLAYER;
            for (int i = 0; i < bots.size(); i++) {
                m |= 1 << bots.get(i).team;
            }
            return m;
        }
        int m = 1 << Unit.TEAM_WILD;
        if (team != Unit.TEAM_PLAYER && diplomacy.hostile(team, Unit.TEAM_PLAYER)) {
            m |= 1 << Unit.TEAM_PLAYER;
        }
        if (team == Unit.TEAM_PLAYER && !attackRivals) {
            return m;       // the player's side fights a bot only on his order
        }
        for (int i = 0; i < bots.size(); i++) {
            int t = bots.get(i).team;
            if (t != team && (diplomacy.hostile(team, t) || team == Unit.TEAM_PLAYER && diplomacy.ordered(t))) {
                m |= 1 << t;
            }
        }
        return m;
    }

    /** Those that the creatures of this team strike: whom it fights, and the village when it is at it. A rival's own plans leave the village out. */
    int strikeMask(int team) {
        return hostileMask(team) | mode.villageMask(team);
    }

    /** Bot shaman of a team, or null (the player, the wild). */
    public BotShaman botOfTeam(int team) {
        for (int i = 0; i < bots.size(); i++) {
            if (bots.get(i).team == team) {
                return bots.get(i);
            }
        }
        return null;
    }

    /**
     * Wild species fight each other (when the mode allows it): a creature of another species from another roaming pack. Bosses,
     * mini bosses, their escorts and the elites of the elite spots (they keep their leash) stay out of it but when hunger takes
     * them away from their spot, Endless hunters always.
     */
    public boolean isRival(Unit a, Unit b) {
        return a.team == Unit.TEAM_WILD && b.team == Unit.TEAM_WILD && a.type != b.type
                && a.pack != null && b.pack != null && a.pack != b.pack
                && (a.pack.roams || a.pack.away || isHungry(a.pack)) && (b.pack.roams || b.pack.away) && !a.pack.hunting
                        && !b.pack.hunting && mode.wildInfighting();
    }

    /** Nearest rival (see {@link #isRival}) within range that can be seen; not one that ignores it or that it ignores. */
    Unit nearestRival(Unit from, double range) {
        grid.query(from.x, from.y, range, Unit.TEAM_WILD, scratch);
        Unit best = null;
        double bestD = Double.MAX_VALUE;
        // A guard out of its spot and a peaceful species only go for their prey and for who fights them
        boolean any = from.pack.roams && (from.type.aggressive || from.pack.aggro && from.pack.prey == null);
        for (Unit c : scratch) {
            if (!c.dead && isRival(from, c) && (any || c.pack == from.pack.prey || c.target != null && c.target.pack == from.pack)) {
                double d = from.distanceTo(c);
                if (d < bestD && !ignores(from, c) && !ignores(c, from) && hasLineOfSight(from, c)) {
                    best = c;
                    bestD = d;
                }
            }
        }
        return best;
    }

    /** {@link #nearestVisibleIn} for a rival bot's side: not the wild creatures that ignore it, it cannot hurt them. */
    public Unit nearestFoe(Unit from, double range, int teamMask, Unit anchor, double leash) {
        Unit best = nearestVisibleIn(from, range, teamMask, anchor, leash);
        return best == null || !ignores(best, from) ? best : nearestSeen(from, range, teamMask, anchor, leash, u -> !ignores(u, from));
    }

    /** Nearest unit whose team is in the mask within range that can be seen (optionally within leash of an anchor unit). */
    public Unit nearestVisibleIn(Unit from, double range, int teamMask, Unit anchor, double leash) {
        if (spareWild && from.team == Unit.TEAM_PLAYER) {
            return nearestSeen(from, range, teamMask, anchor, leash, u -> !spares(from.team, u));
        }
        Unit best = grid.nearestIn(from.x, from.y, range, teamMask,
                anchor != null ? anchor.x : 0, anchor != null ? anchor.y : 0, anchor != null ? leash : -1);
        if (best == null || hasLineOfSight(from, best)) {
            return best;
        }
        // The nearest one is hidden
        return nearestSeen(from, range, teamMask, anchor, leash, u -> true);
    }

    /** The nearest of those that can be seen, from the closest to the farthest. */
    private Unit nearestSeen(Unit from, double range, int teamMask, Unit anchor, double leash, Predicate<Unit> which) {
        grid.queryIn(from.x, from.y, range, teamMask, scratch);
        losRefUnit = from;
        scratch.sort(byDistance);
        for (Unit u : scratch) {
            if (!u.dead && (anchor == null || u.distanceTo(anchor) <= leash) && which.test(u) && hasLineOfSight(from, u)) {
                return u;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ COLLISIONS

    /** On its way there; when a fence is between the two, through one of its gates for who does not fly. */
    void walkTo(Unit u, double x, double y) {
        double[] gate = u.flying ? null : mode.throughGate(u.x, u.y, x, y);
        u.moveToward(gate == null ? x : gate[0], gate == null ? y : gate[1]);
    }

    private void moveWithCollisions(Unit u, double dx, double dy) {
        boolean stuck = isBlocked(u.x, u.y, u);
        if (dx != 0) {
            double nx = u.x + dx;
            if (stuck || !isBlocked(nx, u.y, u)) {
                u.x = nx;
            }
        }
        if (dy != 0) {
            double ny = u.y + dy;
            if (stuck || !isBlocked(u.x, ny, u)) {
                u.y = ny;
            }
        }
        // Keep inside the world
        u.x = Math.max(1, Math.min(host.tileM.getWorldWidth() - 1, u.x));
        u.y = Math.max(1, Math.min(host.tileM.getWorldHeight() - 1, u.y));
    }

    /**
     * The ground changed under the creatures (a run continued on a newer world; debug mode, a map saved while it shows): each
     * one inside the map and off blocking tiles, moved to the nearest tile it can stand on (maxTiles around at most, else only
     * kept inside). Returns how many moved.
     */
    public int unstick(int maxTiles) {
        flushAdds();
        int moved = 0;
        double ww = host.tileM.getWorldWidth(), wh = host.tileM.getWorldHeight();
        for (Unit u : units) {
            double x = Math.max(1, Math.min(ww - 1, u.x)), y = Math.max(1, Math.min(wh - 1, u.y));
            if (x == u.x && y == u.y && !isBlocked(x, y, u)) {
                continue;
            }
            u.x = x;
            u.y = y;
            int c0 = (int) (x / ts), r0 = (int) (y / ts);
            search:
            for (int d = 0; d <= maxTiles; d++) {
                for (int i = -d; i <= d; i++) {
                    // the ring at distance d: top and bottom rows, then the sides
                    if (standOn(u, c0 + i, r0 - d, ww, wh) || standOn(u, c0 + i, r0 + d, ww, wh)
                            || (Math.abs(i) < d && (standOn(u, c0 - d, r0 + i, ww, wh) || standOn(u, c0 + d, r0 + i, ww, wh)))) {
                        break search;
                    }
                }
            }
            moved++;
        }
        return moved;
    }

    /** unstick: puts u on this tile if it can stand there. */
    private boolean standOn(Unit u, int col, int row, double ww, double wh) {
        double x = col * ts + ts / 2.0, y = row * ts + ts * 0.8;
        if (x < 1 || y < 1 || x > ww - 1 || y > wh - 1 || isBlocked(x, y, u)) {
            return false;
        }
        u.x = x;
        u.y = y;
        return true;
    }

    /** The creatures of a shaman all pass where one tile is open, the largest heroes too: half as wide at most (tiles). */
    private static final double SQUEEZED = 0.4;

    /** Foot box (width ~ radius*1.6, height ~ radius*0.8) against blocking tiles. */
    public boolean isBlocked(double x, double y, Unit u) {
        boolean tamed = !u.isVillager() && (u.team != Unit.TEAM_WILD || u.lent);
        double hw = tamed ? Math.min(u.radius * 0.8, SQUEEZED * ts) : u.radius * 0.8;
        double top = y - hw;
        var tm = host.tileM;
        if (u.flying || (partyFlight && u.team == Unit.TEAM_PLAYER)) {
            // Flyers (and a party with Wind Feathers) cross water, bog and lava
            return tm.isBlockedForFlyer(x - hw, top) || tm.isBlockedForFlyer(x + hw, top)
                    || tm.isBlockedForFlyer(x - hw, y) || tm.isBlockedForFlyer(x + hw, y);
        }
        // Tamed creatures leap over a fence, with their shaman already on the other side of it
        boolean leaps = u.type != null && (u.team != Unit.TEAM_WILD || u.lent);
        if (isSolid(x - hw, top, leaps) || isSolid(x + hw, top, leaps) || isSolid(x - hw, y, leaps) || isSolid(x + hw, y, leaps)) {
            return true;
        }
        // Big creatures: also test the middle of the edges
        return hw * 2 > ts * 0.9 && (isSolid(x, top, leaps) || isSolid(x, y, leaps));
    }

    private boolean isSolid(double x, double y, boolean leaps) {
        return leaps ? host.tileM.isSolidGroundAt(x, y) : host.tileM.isSolidAt(x, y);
    }

    // ------------------------------------------------------------------ THE SHAMAN'S CLASS

    /** What that side's shaman gets from its class. */
    public ClassBonus bonusOf(int team) {
        return team == Unit.TEAM_PLAYER ? bonus : ClassBonus.NONE;
    }

    /** Who u fights when it goes for t: a shaman whose army holds the line, or taunts, is reached only once none of it stands there. */
    Unit facing(Unit u, Unit t) {
        if (t == null || !t.isPlayer || !bonusOf(t.team).holdsTheLine() && !bonusOf(t.team).power.isOn(Power.TAUNT)) {
            return t;
        }
        Unit nearest = null;
        for (Unit m : bonusOf(t.team).line(t, ts)) {
            if ((nearest == null || u.distanceTo(m) < u.distanceTo(nearest)) && hasLineOfSight(u, m)) {
                nearest = m;
            }
        }
        return nearest != null ? nearest : t;
    }

    /** The player's shaman calls out its power. */
    public void usePower() {
        if (player == null || player.dead || !bonus.power.use()) {
            return;
        }
        Power p = bonus.build().power();
        effects.ring(player.x, player.y, 8, ts * (p == Power.TAUNT ? Power.tauntTiles : 4), p.color, 0.6);
        effects.text(player.x, player.y - player.px - 6, p.displayName() + "!", p.color, Effects.MEDIUM, 1.2);
        if (p == Power.TAUNT) {
            taunt();
        }
    }

    /** Every wild creature that hears it and sees the shaman comes for its party, the peaceful ones apart. */
    private void taunt() {
        grid.query(player.x, player.y, Power.tauntTiles * ts, Unit.TEAM_WILD, scratch);
        for (Unit u : scratch) {
            if (u.pack != null && !u.pack.returning && (u.type.aggressive || u.pack.aggro) && hasLineOfSight(u, player)) {
                u.pack.aggro = true;
                u.pack.angerAtShaman(time);
                u.target = player;       // then the nearest of its army, at the creature's next thought
            }
        }
    }

    /** The player's shaman takes that power along; it is told to the save. */
    public boolean choosePower(Power p) {
        return mode.canChangeHeroes() && bonus.build().choose(p);
    }

    /** The player's shaman is of this class from now on (null: of none). */
    public void become(ShamanClass c) {
        double walked = bonus.shamanWalk();
        bonus.build().become(c);
        bonus.power.stop();
        if (player != null) {
            player.speed *= bonus.shamanWalk() / walked;
        }
        refreshPlayerStats();
        refreshArmy();
    }

    /** The player's shaman fights with this class and this gear from now on: its own, or what is lent to it. */
    void equip(ClassBonus with, Equipment gear) {
        double walked = bonus.shamanWalk();
        bonus = with;
        equipment = gear;
        player.speed *= bonus.shamanWalk() / walked;
        refreshPlayerStats();
        refreshArmy();
    }

    /** The shaman's armor and staff, and its class's training, on every creature and hero of the army. */
    private void refreshArmy() {
        for (Unit m : army.minions) {
            if (!m.dead) {
                strengthen(m);
            }
        }
        heroes.refreshAll();
    }

    /** That creature of the player's side with its armor, its staff and its class's training. */
    void strengthen(Unit m) {
        double trained = bonus.build().trained(m.type, level);
        m.rescale(minionToughness() * trained, minionForce() * trained, equipment.armyPoints().plus(Points.grown(trained)));
    }

    // ------------------------------------------------------------------ COMBAT

    public void attack(Unit attacker, Unit victim) {
        attacker.atkTimer = attacker.atkInterval / bonusOf(attacker.team).attackSpeed();
        attacker.attackAnimTimer = attacker.isPlayer ? 0.25 : 0.2;
        if (behaviors.onAttack(attacker, victim)) {
            return;
        }
        damage(victim, attacker.blow(), attacker);
        behaviors.onHit(attacker, victim, attacker.blow());
        if (attacker.boss) {
            // Bosses cleave: hit up to two more enemies around the main target
            grid.query(victim.x, victim.y, ts * 1.2, victim.team, scratch);
            int extra = 0;
            for (Unit o : scratch) {
                if (attacker.team == victim.team && !isRival(attacker, o)) {
                    continue;       // a guard hunting another species spares its escort and itself
                }
                if (o != victim && extra < 2 && !spares(attacker.team, o)) {
                    damage(o, attacker.blow() * 0.6, attacker);
                    extra++;
                }
            }
        }
    }

    /** A blow of that force: what it hits may bite back. */
    public void damage(Unit victim, double force, Unit attacker) {
        boolean stood = !victim.dead;
        hurt(victim, force, attacker);
        if (stood && attacker != null && !attacker.dead && attacker.team != victim.team && !victim.isPlayer && bonusOf(victim.team).power.isOn(Power.THORNS)) {
            // As hard as its own attack, for a whole blow; a part of one brings that part
            double blow = Math.min(1, force / Math.max(1e-9, attacker.blow()));
            hurt(attacker, victim.blow() * Power.thornsShare * blow, victim);
        }
    }

    /** Health lost to that force: a blow, what it brings back, or venom. */
    void hurt(Unit victim, double force, Unit attacker) {
        if (victim.dead || victim == player && (dashTimer > 0 || DebugFlags.god)
                || victim.bot != null && victim == victim.bot.unit && victim.bot.dashTimer > 0) {   // a bot shaman dashing
            return;
        }
        // Allies keep a share of their power only: they deal less, and their health holds less
        double amount = victim.felt(force) * (attacker == null ? 1 : allies.strength(attacker.team)) / allies.strength(victim.team) * bonusOf(victim.team).damageTaken();
        if (victim.isVillager()) {
            mode.onVillagerHurt(attacker);
        } else if (victim.team == Unit.TEAM_WILD && attacker != null && attacker.team != Unit.TEAM_WILD && !attacker.isVillager()) {
            victim.hurtBy(attacker.team, Math.min(amount, victim.hp), time);
        } else if (victim.team == Unit.TEAM_PLAYER && attacker != null && attacker.team == Unit.TEAM_WILD) {
            attacker.strikesPlayer(time);
        }
        victim.hp -= amount;
        if (mode.trial() != null) {
            mode.trial().onBlow(victim, attacker);
        }
        showDamage(victim, amount, attacker);
        victim.flashTimer = 0.1;
        victim.combatTimer = 0;
        victim.hurtTimer = 0;
        victim.lastAttacker = attacker;
        if (attacker != null) {
            attacker.combatTimer = 0;
        }
        answer(victim, attacker);
        if (victim.hp > 0) {
            return;
        }
        if (!victim.reborn && victim.team == Unit.TEAM_WILD && victim.type != null && victim.type.isLegend()) {
            rebirth(victim);
            return;
        }
        victim.dead = true;
        victim.killer = attacker;
        deaths.add(victim);
    }

    /** Every blow in sight says what it took: from the player's side in red, by it in white, among the others in grey. */
    private void showDamage(Unit victim, double amount, Unit attacker) {
        boolean seen = player != null && Math.abs(victim.x - player.x) < host.screenWidth && Math.abs(victim.y - player.y) < host.screenHeight;
        if (!seen || amount <= 0 || !Shown.is("show.damage_numbers", this)) {
            return;
        }
        boolean own = victim.team == Unit.TEAM_PLAYER;
        Rgb color = own ? DMG_TAKEN : attacker != null && attacker.team == Unit.TEAM_PLAYER ? DMG_DEALT : DMG_OTHERS;
        // Beside one another when several blows fall together, without a throw of the dice: what is drawn changes no fight
        double aside = Math.sin(time * 40 + amount) * 12;
        effects.text(victim.x + aside, victim.y - victim.px * (own ? 1 : 0.9), (own ? "-" : "") + Text.num(amount), color);
    }

    /** A hit is answered: its pack gets angry, its side becomes hostile, and it fights back when it had no target. */
    private void answer(Unit victim, Unit attacker) {
        boolean ignored = attacker != null && ignores(victim, attacker);
        if (victim.team == Unit.TEAM_WILD && victim.pack != null && !victim.pack.returning && !ignored) {
            victim.pack.aggro = true;
            if (attacker != null && attacker.team != Unit.TEAM_WILD) {
                victim.pack.angerAtShaman(time);
            }
        }
        if (attacker != null && attacker.team != victim.team && attacker.team != Unit.TEAM_WILD && victim.team != Unit.TEAM_WILD) {
            diplomacy.onAttack(attacker.team, victim.team);
        }
        boolean rests = mode.village() != null && mode.village().camp.rests(victim);
        if (victim.target == null && attacker != null && !victim.isPlayer && !ignored && !rests && mayFight(victim, attacker)) {
            victim.target = attacker;
        }
    }

    /** The Ashborn Phoenix rises from its ashes once per fight, at half health, in a burst of flames. */
    private void rebirth(Unit phoenix) {
        phoenix.reborn = true;
        behaviors.calm(phoenix);
        phoenix.hp = phoenix.maxHp * Phoenix.REBIRTH_HP;
        phoenix.poisonTime = 0;
        effects.text(phoenix.x, phoenix.y - phoenix.px, "Reborn from its ashes!", Rgb.of(255, 170, 60), Effects.LARGE, 2.5);
        effects.ring(phoenix.x, phoenix.y, 12, ts * 4, Rgb.of(255, 120, 30), 1.0);
        behaviors.flameNova(phoenix);
        System.out.printf("[PHOENIX] rebirth at %.0f health (t=%.0f s)%n", phoenix.hp, stats.time);
    }

    /** Wild creatures killed by another species this run (debug log). */
    public int rivalKills;

    private void processDeaths() {
        if (deaths.isEmpty()) {
            return;
        }
        for (Unit v : deaths) {
            behaviors.onDeath(v);
            effects.fall(v);
            units.remove(v);
            if (v.killer != null && v.killer.team == Unit.TEAM_WILD && v.killer.pack != null) {
                feed(v.killer.pack);
            }
            if (v.pack != null) {
                v.pack.members.remove(v);
                if (v.pack.isEmpty()) {
                    packs.remove(v.pack);
                }
            }
            if (v.isVillager()) {
                mode.onVillagerDeath(v);
            } else if (v.bot != null) {
                v.bot.onUnitDeath(v);
            } else if (v.team == Unit.TEAM_PLAYER) {
                if (v == player) {
                    diplomacy.onShamanDeath(Unit.TEAM_PLAYER);
                    mode.onPlayerDeath();
                } else {
                    if (v.hero) {
                        heroes.onHeroDeath(v);
                    }
                    army.remove(v);
                    army.assignSlots();
                }
            } else if (v.killer != null && v.killer.team == Unit.TEAM_PLAYER) {
                allies.onKill(Unit.TEAM_PLAYER, v);
                mode.onWildKilled(v, v.killer);
            } else if (v.killer != null && v.killer.bot != null && v.team == Unit.TEAM_WILD) {
                allies.onKill(v.killer.team, v);
                mode.onWildKilledByBot(v, v.killer.bot);
            } else if (v.killer != null && v.killer.team == Unit.TEAM_WILD) {
                rivalKills++;
                mode.onWildKilledByWild(v);
            } else if (v.killer != null && v.killer.isVillager()) {
                mode.onWildKilledByWild(v);
            }
        }
        deaths.clear();
        // Clear dangling targets
        for (Unit u : units) {
            if (u.target != null && u.target.dead) {
                u.target = null;
            }
        }
    }

    // ------------------------------------------------------------------ PROGRESSION

    /**
     * What a wild creature that fell to the player's side, or to an ally's, brings him in every mode: his share of it (1 with no ally
     * there), and a try to tame it when it is his to tame.
     */
    public void reward(Unit v, double share, boolean tames) {
        if (mode.trial() != null) {      // beaten with what is lent: nothing is earned
            return;
        }
        stats.kills += share;
        discover(v.type);
        double worth = rewardMul * v.rewardMul * share;
        gainXp(v.type.xp * worth * (mode.quickLeveling() ? 1 : xpLevelMul(levelOf(v.type), level)));
        addEssence(v.type.essence * worth);
        addGold(v.type.gold * worth);
        heroes.onKill(v.type, share);
        if (bonus.build().onKill(v.type, share, level)) {
            refreshArmy();
        }
        Unit m = tames ? tryCapture(v) : null;
        if (m != null) {
            effects.text(m.x, m.y - m.px, "+" + m.displayName(), CAPTURE_TEXT);
        }
        int drops = byChance((v.boss ? 3 : potionChance) * share);
        Unit at = whereItFell(v, player);
        for (int i = 0; i < drops; i++) {
            pickups.add(new Pickup(at.x + (i - drops / 2) * ts * 0.6, at.y));
            mode.onPotion();
        }
    }

    /** That many on average: the whole ones for sure, one more by chance. */
    private static int byChance(double average) {
        int sure = (int) average;
        return average > sure && Math.random() < average - sure ? sure + 1 : sure;
    }

    /** Tiles between a shaman and a creature it tames past which only an ally can have killed it. */
    private static final double JOIN_TILES = 30;

    /** That shaman is close enough to (x, y) to take part in a fight there. */
    boolean near(Unit shaman, double x, double y) {
        return shaman.distanceTo(x, y) <= ts * JOIN_TILES;
    }

    /** Where what a creature leaves its new owner is found: where it fell; killed by an ally far away, beside that shaman. */
    private Unit whereItFell(Unit victim, Unit shaman) {
        return shaman == null || near(shaman, victim.x, victim.y) ? victim : shaman;
    }

    /** A tamed creature joins its new shaman. */
    public void joinWhereItFell(Unit tamed, Unit victim, Unit shaman) {
        Unit at = whereItFell(victim, shaman);
        tamed.setPosition(at.x, at.y);
    }

    public void addEssence(double amount) {
        essenceEarned += amount * essenceMul;
        stats.essence = (int) essenceEarned;
    }

    /** Apply the permanent upgrades bought in the Shaman Camp. Call after spawnPlayer. */
    public void applyUpgrades(SaveData s) {
        applyUpgrades(s.upgrades);
    }

    /** Apply camp upgrade ranks (indexed by Upgrade.ordinal; all zero for a fresh Endless run). */
    public void applyUpgrades(int[] ranks) {
        applyRankStats(ranks);
        int swift = ranks[Upgrade.SWIFTNESS.ordinal()];
        if (player != null) {
            player.speed *= (1 + 0.05 * swift) * bonus.shamanWalk();
            refreshPlayerStats();
            player.hp = player.maxHp;
        }
        updateArmyCap();
        for (int i = 0; i < ranks[Upgrade.COMPANIONS.ordinal()]; i++) {
            addStartingMinion(companionType());
        }
    }

    /** The run's values of the camp ranks (no shaman speed, health or companions). */
    private void applyRankStats(int[] ranks) {
        ToIntFunction<Upgrade> s = u -> ranks[u.ordinal()];
        hpUpgradeMul = 1 + 0.12 * s.applyAsInt(Upgrade.VITALITY);
        captureChance = Math.min(1, CAPTURE_CHANCE + 0.05 * s.applyAsInt(Upgrade.TAMING));
        capBonus = s.applyAsInt(Upgrade.LEADERSHIP);
        xpMul = 1 + 0.10 * s.applyAsInt(Upgrade.WISDOM);
        essenceMul = 1 + 0.10 * s.applyAsInt(Upgrade.FORTUNE);
        abilities.unlocked[Abilities.WAR_CRY] = s.applyAsInt(Upgrade.WAR_CRY) > 0;
        abilities.unlocked[Abilities.SPIRIT_BOLT] = s.applyAsInt(Upgrade.SPIRIT_BOLT) > 0;
        potionChance = POTION_CHANCE + 0.02 * s.applyAsInt(Upgrade.HERBALISM);
        dashCooldownMax = DASH_COOLDOWN * (1 - 0.08 * s.applyAsInt(Upgrade.SWIFTNESS));
    }

    /**
     * A camp rank bought during the run at a camp hut: it applies at once (Vitality keeps the shaman's health ratio), but
     * Companions, which only fill the army at a run's start, from the next run. {@code oldRank} is the rank before the
     * purchase.
     */
    public void applyBoughtRank(int[] ranks, Upgrade u, int oldRank) {
        applyRankStats(ranks);
        if (player != null) {
            if (u == Upgrade.SWIFTNESS) {
                player.speed *= (1 + 0.05 * ranks[u.ordinal()]) / (1 + 0.05 * oldRank);
            }
            refreshPlayerStats();
        }
        updateArmyCap();
        System.out.printf("[CAMP] %s rank %d bought at a camp hut during the run%n", u.displayName, ranks[u.ordinal()]);
    }

    /**
     * Essence that can be spent at a camp hut during the run: the camp's plus this run's. {@link #spendRunEssence}
     * spends this run's first.
     */
    public int essenceAtHut(SaveData save) {
        return save.essence + (int) essenceEarned;
    }

    /** Moves up to {@code cost} of this run's essence into the camp's, so that the camp can pay it (see buy). */
    public void spendRunEssence(SaveData save, int cost) {
        int take = Math.min(cost, (int) essenceEarned);
        if (take > 0) {
            essenceEarned -= take;
            stats.essence = (int) essenceEarned;
            save.essence += take;
            save.totalEssence += take;
        }
    }

    /** Zone whose previous zone gives the starting companions (waystone starts); 0 = the zone 1 species of the shaman's level. */
    public int companionZone;

    /**
     * Starting companions: at the world's start the strongest zone 1 species of the shaman's level, at a waystone the strongest
     * species of the zone before ({@link Progression#startCompanion}).
     */
    public AnimalType companionType() {
        return Progression.startCompanion(Math.max(0, companionZone), level);
    }

    /** A tamed animal next to the shaman at the start of a run. */
    public Unit addStartingMinion(AnimalType type) {
        if (player == null || army.isFull()) {
            return null;
        }
        Unit m = new Unit(type, Unit.TEAM_PLAYER, ts);
        strengthen(m);
        m.hp = m.maxHp;
        double angle = Math.random() * Math.PI * 2;
        m.setPosition(player.x + Math.cos(angle) * ts, player.y + Math.sin(angle) * ts * 0.6);
        if (isBlocked(m.x, m.y, m)) {
            m.setPosition(player.x, player.y);
        }
        army.minions.add(m);
        army.assignSlots();
        addUnit(m);
        return m;
    }

    /** Fog of war: a species is known once one of its creatures has been killed. */
    public boolean isDiscovered(AnimalType t) {
        return t != null && discovered[t.ordinal()];
    }

    /** Name of a species, or "???" while it is undiscovered. */
    public String nameOf(AnimalType t) {
        return isDiscovered(t) ? t.displayName : "???";
    }

    private void discover(AnimalType t) {
        if (t == null) {
            return;
        }
        if (!discovered[t.ordinal()]) {
            discovered[t.ordinal()] = true;
            if (player != null && mode.announcesDiscoveries()) {
                effects.text(player.x, player.y - player.px - 34, "New species: " + t.displayName, DISCOVERY_TEXT, Effects.LARGE, 2.2);
            }
        }
    }

    /** Marks a species as known (seen without being defeated, like the Ashborn Phoenix). */
    public void discoverType(AnimalType t) {
        discover(t);
    }

    /** A tamed creature of a saved run, next to the shaman. */
    public Unit restoreMinion(SaveData.Minion s) {
        if (player == null || army.isFull()) {
            return null;
        }
        Unit m = new Unit(s.type(), Unit.TEAM_PLAYER, ts);
        m.setSize(s.size(), ts);
        m.measures(s.toughness(), s.force());
        strengthen(m);
        m.hp = Math.max(1, m.maxHp * s.hpRatio());
        if (!m.type.boss) {     // a boss's copy saved while enraged comes back calm, at its species' pace
            m.atkInterval = s.atkInterval();
            m.speed = s.speed();
        }
        double angle = Math.random() * Math.PI * 2;
        m.setPosition(player.x + Math.cos(angle) * ts, player.y + Math.sin(angle) * ts * 0.6);
        if (isBlocked(m.x, m.y, m)) {
            m.setPosition(player.x, player.y);
        }
        army.minions.add(m);
        army.assignSlots();
        addUnit(m);
        return m;
    }

    /** Hand the run's rewards to the mode exactly once (end of run, quit, window closed). */
    public void commitRun() {
        if (committed) {
            return;
        }
        committed = true;
        mode.onRunEnd(victory);
    }

    /** XP share of a kill of a creature of this level at the shaman's level: 1 when it is at least his, XP_BELOW_LEVEL per level below. */
    public static double xpLevelMul(int creatureLevel, int level) {
        return Math.pow(XP_BELOW_LEVEL, Math.max(0, level - creatureLevel));
    }

    /** Level of a wild creature of species t in this run: its species level, higher when enemies are stronger (cycles, Endless). */
    public int levelOf(AnimalType t) {
        double shift = enemyMul > 1 ? Math.log(enemyMul) / Math.log(Progression.RUNG_STAT) : 0;
        return (int) Math.floor(Progression.levelAtRung(t.wildRung() + shift) + 1e-6);
    }

    /** Experience needed to go from `level` to the next one: packs of the weakest species of that level. */
    public static double xpToNext(int level) {
        double packs = Math.min(PACKS_PER_LEVEL_MAX, PACKS_FIRST_LEVEL + PACKS_PER_LEVEL_GROWTH * (level - 1));
        return packs * AnimalType.PACK_XP * Progression.rungMul(Progression.rungAtLevel(level));
    }

    /**
     * Experience this run needs for the next level: xpToNext, or in modes whose waves set the pace (Endless) the
     * quick curve (2.5 packs at level 1, +0.25 per level, at most 8) with no cut for creatures below the level.
     */
    public double xpForNext() {
        if (mode.quickLeveling()) {
            double packs = Math.min(8, 2.5 + 0.25 * (level - 1));
            return packs * AnimalType.PACK_XP * Progression.rungMul(Progression.rungAtLevel(level));
        }
        return xpToNext(level);
    }

    public void gainXp(double amount) {
        if (player == null || player.dead) {
            return;
        }
        xp += amount * xpMul;
        boolean leveled = false;
        while (xp >= xpForNext()) {
            xp -= xpForNext();
            level++;
            leveled = true;
        }
        if (leveled) {
            stats.level = level;
            addEssence(level);
            refreshPlayerStats();
            player.hp = player.maxHp;
            updateArmyCap();
            refreshArmy();      // of its training a class gives no more than the level allows
            effects.text(player.x, player.y - player.px - 10, "LEVEL " + level + "!", LEVEL_TEXT, Effects.LARGE, 1.8);
            effects.ring(player.x, player.y, 6, ts * 2.5, LEVEL_TEXT, 0.6);
        }
    }

    /**
     * Health multiplier of minions and heroes: levels never make the army stronger, only the shaman's armor does (heroes also
     * level up with their kills, see {@link HeroRoster#levelOf}).
     */
    public double minionToughness() {
        return equipment.armyToughness();
    }

    /** Damage multiplier of minions and heroes: the shaman's staff. */
    public double minionForce() {
        return equipment.armyForce();
    }

    /** Debug panel: the shaman gets this level, up or down, with full health and no experience towards the next. */
    public void setLevel(int to) {
        level = Math.max(1, Math.min(200, to));
        xp = 0;
        stats.level = level;
        refreshPlayerStats();
        if (player != null && !player.dead) {
            player.hp = player.maxHp;
        }
        updateArmyCap();
        refreshArmy();
    }

    /** Debug panel: the game speed is at 0: nothing moves, but what the panel adds appears. */
    public void whileFrozen() {
        if (!paused) {
            flushAdds();
            processDeaths();
        }
    }

    /**
     * Levels raise the shaman's health only (it follows the creatures' damage). His armor adds health and his staff damage
     * (until then his damage never grew).
     */
    public void refreshPlayerStats() {
        if (player == null) {
            return;
        }
        player.rescale(Progression.shamanToughness(level) * hpUpgradeMul * equipment.shamanToughness() * bonus.shamanHealth(), equipment.shamanForce() / AdventureMode.SHAMAN_DMG * DebugFlags.shamanAttack, equipment.shamanPoints(level));
    }

    /**
     * Gear ranks bought from the merchants (Adventure; all zero elsewhere). Rescales the shaman, the army and the
     * heroes (keeping their health ratio). Gear is a pure bonus: nothing wild changes.
     */
    public void applyGear(int[] ranks) {
        for (Item it : Item.values()) {
            gear[it.ordinal()] = it.isGear() ? ranks[it.ordinal()] : 0;
        }
        partySpeedMul = 1 + 0.06 * gear[Item.SWIFT_SANDALS.ordinal()];
        lanternMul = gear[Item.SPIRIT_LANTERN.ordinal()] > 0 ? 2 : 1;
        partyFlight = gear[Item.WIND_FEATHERS.ordinal()] > 0;
        refreshPlayerStats();
        refreshArmy();
        if (player != null) {
            System.out.printf(Locale.ROOT,
                    "[GEAR] army and heroes health x%.2f damage x%.2f, shaman health %.0f damage %.0f, speed x%.2f, night light x%.0f, flight %s%n",
                    minionToughness(), minionForce(), player.maxHp, player.dmg, partySpeedMul, lanternMul, partyFlight);
        }
    }

    /** Gold for a kill (modes with an economy). */
    public void addGold(double amount) {
        if (amount <= 0 || !mode.hasEconomy()) {
            return;
        }
        stats.gold += amount;
        mode.onGold(amount);
    }

    // ------------------------------------------------------------------ ITEMS

    private static final Rgb DRAUGHT = Rgb.of(255, 120, 140), BELL = Rgb.of(255, 215, 120), INCENSE = Rgb.of(200, 170, 255);

    /** Use the consumable of a key slot (4, 5, 6): false when none is carried or it would do nothing. */
    public boolean useItem(int slot) {
        Item it = Item.ofSlot(slot);
        if (it == null || !mode.hasEconomy() || player == null || player.dead) {
            return false;
        }
        SaveData save = SaveData.get();
        if (save.count(it) <= 0) {
            effects.text(player.x, player.y - player.px - 20, "No " + it.displayName, Palette.MUTED);
            return false;
        }
        switch (it) {
            case HEALING_DRAUGHT -> {
                player.hp = Math.min(player.maxHp, player.hp + player.maxHp * 0.6);
                for (List<Unit> side : List.of(army.minions, army.heroes)) {
                    for (Unit m : side) {
                        if (!m.dead) {
                            m.hp = Math.min(m.maxHp, m.hp + m.maxHp * 0.3);
                        }
                    }
                }
                effects.ring(player.x, player.y, 6, ts * 3, DRAUGHT, 0.6);
            }
            case TAMING_BELL -> {
                sureTames = 3;
                effects.ring(player.x, player.y, 6, ts * 3, BELL, 0.6);
            }
            case CALMING_INCENSE -> {
                calmTimer = 30;
                for (WildPack pack : packs) {
                    if (!pack.type.boss && pack.aggro) {
                        pack.aggro = false;
                        pack.angryAtPlayer = false;
                        for (Unit m : pack.members) {
                            if (m.target != null && m.target.team == Unit.TEAM_PLAYER) {
                                m.target = null;
                            }
                        }
                    }
                }
                effects.ring(player.x, player.y, 6, ts * 5, INCENSE, 0.9);
            }
            default -> {
                return false;
            }
        }
        save.items[it.ordinal()]--;
        effects.text(player.x, player.y - player.px - 20, it.displayName + "!", Rank.of(it).color(), Effects.MEDIUM, 1.6);
        System.out.printf("[ITEM] %s used (%d left)%n", it.name(), save.count(it));
        return true;
    }

    /**
     * Camp huts heal: a shaman within {@link #HUT_HEAL_TILES} of a hut (the start or an opened waystone) heals its whole party,
     * itself, its army and its heroes, by {@link #HUT_HEAL_RATE} of max health a second, in a fight or not (packs keep out of
     * the huts' safe area). Rival shamans too. Returns, per team, whether its party heals now.
     */
    private boolean[] hutHealingTeams() {
        int n = Unit.FIRST_BOT_TEAM;
        for (BotShaman b : bots) {
            n = Math.max(n, b.team + 1);
        }
        if (hutHeals.length != n) {
            hutHeals = new boolean[n];
        }
        Arrays.fill(hutHeals, false);
        if (mode instanceof AdventureMode adv && !adv.huts().isEmpty()) {
            hutHeals[Unit.TEAM_PLAYER] = nearHut(adv, player);
            for (BotShaman b : bots) {
                hutHeals[b.team] = !b.dead && nearHut(adv, b.unit);
            }
        }
        for (int t = 0; t < n; t++) {
            boolean was = t < hutHealsBefore.length && hutHealsBefore[t];
            if (hutHeals[t] != was) {
                logHutHeal(t, hutHeals[t]);
            }
        }
        hutHealsBefore = hutHeals.clone();
        return hutHeals;
    }

    private boolean[] hutHeals = new boolean[0];
    private boolean[] hutHealsBefore = new boolean[0];

    /** [HUT] log: a party starts or stops healing at a camp hut, with its wounded creatures and their mean health. */
    private void logHutHeal(int team, boolean starts) {
        int all = 0, wounded = 0;
        double sum = 0;
        for (Unit u : units) {
            if (!u.dead && u.team == team) {
                all++;
                sum += u.hpRatio();
                wounded += u.hp < u.maxHp ? 1 : 0;
            }
        }
        BotShaman b = botOfTeam(team);
        System.out.printf(Locale.ROOT, "[HUT] %s %s healing at a camp hut: %d creatures, %d wounded, mean health %.0f%%%n",
                team == Unit.TEAM_PLAYER ? "You" : b != null ? b.name : "team " + team, starts ? "start" : "stop", all, wounded,
                all == 0 ? 100 : 100 * sum / all);
    }

    private boolean nearHut(AdventureMode adv, Unit shaman) {
        if (shaman == null || shaman.dead) {
            return false;
        }
        double r = HUT_HEAL_TILES * ts;
        for (double[] h : adv.huts()) {
            double dx = shaman.x - h[0], dy = shaman.y - h[1];
            if (dx * dx + dy * dy <= r * r) {
                return true;
            }
        }
        return false;
    }

    /** True while Calming Incense keeps this wild creature from noticing the party (not bosses, not packs hit since). */
    boolean calmed(Unit u) {
        return calmTimer > 0 && !u.boss && (u.pack == null || !u.pack.angryAtPlayer);
    }

    public void updateArmyCap() {
        army.cap = armyCap(level, capBonus);
    }

    /** Takes a unit out of the world, also one added in this step: no death, no rewards. */
    public void takeOut(Unit u) {
        u.dead = true;
        units.remove(u);
        toAdd.remove(u);
    }

    /** Remove a whole wild pack without rewards (despawned far from the shaman). */
    public void removePack(WildPack pack) {
        for (Unit m : pack.members) {
            takeOut(m);
        }
        pack.members.clear();
        packs.remove(pack);
    }

    /** Remove a living unit without killing it (recalled hero, replaced minion). */
    public void removeUnit(Unit u) {
        takeOut(u);
        army.remove(u);
        army.assignSlots();
    }

    /** Turn a killed wild animal into a minion if there is room (or if it beats the weakest one). */
    public Unit tryCapture(Unit victim) {
        if (victim.type == null) {
            return null;
        }
        // Taming is not guaranteed (the Taming upgrade raises the chance); elites, mini bosses and bosses always join
        boolean bossKind = victim.type.boss, always = victim.type.alwaysTamed;
        boolean bell = !always && sureTames > 0;
        if (!bell && !always && Math.random() >= captureChance + bonus.taming(victim.type)) {
            effects.text(victim.x, victim.y - victim.px * 0.6, "fled", ESCAPED_TEXT);
            return null;
        }
        Unit m = new Unit(victim.type, Unit.TEAM_PLAYER, ts);
        if (!bossKind) {
            m.setSize(victim.px / (double) ts, ts);     // split copies stay small (a tamed boss shrinks, see Unit)
        }
        // Keeps the split share of the wild creature, with the tamed strength correction (a boss: its army copy)
        m.measures(victim.ownToughness() * victim.type.tamedToughness / victim.type.toughness, victim.ownForce() * victim.type.tamedForce / victim.type.force);
        strengthen(m);
        m.hp = m.maxHp;
        if (!bossKind) {
            m.atkInterval = victim.atkInterval;
            m.speed = victim.speed;       // (an enraged boss's speed is not kept)
        }
        joinWhereItFell(m, victim, player);

        if (army.isFull()) {
            // A full army swaps out its weakest creature for a stronger one, its class's family counting for more; who always joins gets in
            Unit weakest = army.least(bonus::worth);
            if (weakest == null || !army.alwaysTakes(victim.type) && bonus.worth(weakest) >= bonus.worth(m)) {
                return null;
            }
            removeUnit(weakest);
            if (always) {
                event(victim.type.displayName + " joins you, " + weakest.type.displayName + " leaves: your army was full", Rgb.of(255, 205, 90));
            }
            effects.ring(weakest.x, weakest.y, 4, ts * 0.8, Palette.LIGHT_GRAY, 0.4);
        }
        if (bell) {
            sureTames--;     // Taming Bell: this one joined for sure
        }
        army.minions.add(m);
        army.assignSlots();
        addUnit(m);
        if (always) {
            System.out.printf("[TAME] %s army copy joined (army %d/%d)%n", m.type.id, army.size(), army.cap);
        }
        stats.captures++;
        tamed[m.type.ordinal()]++;
        if (bossKind && SaveData.get().remembered.add("lone_wolf")) {
            event(m.type.displayName + " is a lone wolf: only as a hero does it give all its strength", Rgb.of(255, 205, 90));
        }
        effects.ring(m.x, m.y, 4, ts, Rgb.of(120, 255, 140), 0.45);
        return m;
    }

    // ------------------------------------------------------------------ DRAW

    /** Size of strength on screen: 0.8 for the weakest species of its zone, 1.2 for its strongest (0.7 - 1.35 beyond). */
    public static final double SCALE_WEAKEST = 0.8, SCALE_STRONGEST = 1.2, SCALE_MIN = 0.7, SCALE_MAX = 1.35;

    /**
     * Drawing scale of a creature: where its species sits on the ladder of its own zone (the zone it lives in), so a species
     * keeps the same size wherever it is met.
     */
    public static double drawScale(Unit u) {
        if (u.isPlayer || u.boss || u.type == null || u.type.zone < 0) {
            return 1;
        }
        int tier = Math.min(u.type.zone, Progression.ZONES - 1);
        double base = Progression.baseRung(tier), span = Math.max(1, Progression.topRung(tier) - base);
        double rel = (u.type.rung - base) / span;
        return Math.max(SCALE_MIN, Math.min(SCALE_MAX, SCALE_WEAKEST + (SCALE_STRONGEST - SCALE_WEAKEST) * rel));
    }

}
