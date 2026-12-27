package com.example.app.game;

import com.example.app.core.Palette;
import com.example.app.core.Rgb;
import com.example.app.core.Text;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * Creature behaviors (creatures.csv "behavior" column). They work for both teams, so tamed creatures keep them:
 * <ul>
 *   <li>melee: plain hits (bosses also slam the 6 nearest enemies around them);</li>
 *   <li>ranged: shoots homing projectiles and steps back when enemies come close;</li>
 *   <li>flyer: flies over water, bog and lava;</li>
 *   <li>charger: dashes at targets a few tiles away for a heavy hit;</li>
 *   <li>healer: heals the most wounded ally in range, shoots weak sparks otherwise;</li>
 *   <li>exploder: lights a fuse when close, then blasts the 4 nearest enemies (wild ones die in the blast);</li>
 *   <li>splitter: splits into two smaller copies when killed;</li>
 *   <li>summoner: calls helpers during fights (tamed summons are temporary);</li>
 *   <li>dragon: flies, breathes a cone of fire, summons whelps, enrages at low health.</li>
 * </ul>
 * The "venom" feature poisons on hit (damage over time). Every boss enrages below 30% health.
 */
public final class Behaviors {

    public static final int MELEE = 0, RANGED = 1, FLYER = 2, CHARGER = 3, HEALER = 4, EXPLODER = 5,
            SPLITTER = 6, SUMMONER = 7, DRAGON = 8, PHOENIX = 9;

    // Tuning
    static final double KITE_SHARE = 0.45;          // ranged step back when the enemy is closer than reach x this
    /** Their pace then; an army that shoots backwards (see ClassBonus) goes earlier, and at its full pace. */
    private static final double KITE_SPEED = 0.85, BACKWARDS_SHARE = 0.8;
    static final double PROJECTILE_SPEED = 7.5;     // tiles per second
    public static final double DASH_MIN = 2.2, DASH_MAX = 7, DASH_SPEED = 3.2, DASH_DMG = 1.6;
    static final double DASH_COOLDOWN = 5;
    /** Public for the balance simulator (it counts the boss slam, summons and charge). */
    public static final double BOSS_DASH_COOLDOWN = 4;
    static final double POISON_TIME = 4, POISON_SHARE = 0.125;     // dps = hit damage x share
    // Healers: a light heal (the army only really heals with Rally); public for the balance simulator
    public static final double HEAL_COOLDOWN = 2.4, HEAL_MAX_SHARE = 0.05, HEAL_DMG_MUL = 0.5, HEAL_CAP = 0.12;
    public static final double FUSE = 0.7, BLAST_TILES = 1.8, TAMED_BLAST_COOLDOWN = 6;
    /** Creatures hit by one blast, slam or boss charge (the nearest ones); the balance simulator uses the same. */
    public static final int BLAST_TARGETS = 4, SLAM_TARGETS = 6, BOSS_CHARGE_TARGETS = 3;
    public static final double SPLIT_HP = 0.35, SPLIT_DMG = 0.6, SPLIT_SIZE = 0.62, SPLIT_REWARD = 0.35;
    static final double SUMMON_COOLDOWN = 10, DRAGON_SUMMON_COOLDOWN = 14;
    public static final double BOSS_SUMMON_COOLDOWN = 9;
    /** Summons a boss keeps alive at most, and calls at once (one more when enraged). */
    public static final int BOSS_SUMMONS_MAX = 6, BOSS_SUMMONS_AT_ONCE = 2;
    static final double SUMMON_REWARD = 0.5;
    public static final double WILD_SUMMON_LIFE = 30, TAMED_SUMMON_LIFE = 18;
    public static final double SLAM_COOLDOWN = 7, SLAM_TILES = 2.4, SLAM_DMG = 1.3;
    static final double BREATH_COOLDOWN = 6, BREATH_ENRAGED = 4, BREATH_WARN = 0.9, BREATH_TILES = 5, BREATH_HALF_ANGLE = 0.62;
    public static final double BREATH_DMG = 1.4, BURN_TIME = 3, BURN_SHARE = 0.15;
    static final double ENRAGE_AT = 0.30;
    /** An enraged boss: the time between its attacks and its speed, times this. */
    private static final double RAGE_INTERVAL = 0.75, RAGE_SPEED = 1.15;
    /** Phoenix: a flame nova around it (burns), every NOVA_COOLDOWN s (less when enraged). */
    public static final double NOVA_TILES = 2.6, NOVA_DMG = 0.5, NOVA_COOLDOWN = 8, NOVA_ENRAGED = 6;
    public static final int NOVA_TARGETS = 4;
    /** A homing shot whose foe fell looks for another this near (tiles). */
    private static final double SEEK_TILES = 4;

    private static final Rgb HEAL_COLOR = Rgb.of(120, 255, 140);
    private static final Rgb VENOM_COLOR = Rgb.of(150, 230, 60);
    private static final Rgb FIRE_COLOR = Rgb.of(255, 140, 40);
    private static final Rgb BLAST_COLOR = Rgb.of(255, 170, 60);
    private static final Rgb ENRAGE_COLOR = Rgb.of(255, 80, 60);

    final World w;
    final int ts;

    public final ArrayList<Projectile> projectiles = new ArrayList<>();
    /** Test counters (autopilot [SHOTS] line): damage shots fired and hits, all and at shamans. */
    public long shots, hits, shamanShots, shamanHits;
    private final ArrayList<Unit> scratch = new ArrayList<>();
    private final ArrayList<Unit> expired = new ArrayList<>();

    public Behaviors(World w) {
        this.w = w;
        this.ts = w.ts;
    }

    public static int kindOf(AnimalType t) {
        if (t == null) {
            return MELEE;
        }
        return switch (t.behavior) {
            case "ranged" -> RANGED;
            case "flyer" -> FLYER;
            case "charger" -> CHARGER;
            case "healer" -> HEALER;
            case "exploder" -> EXPLODER;
            case "splitter" -> SPLITTER;
            case "summoner" -> SUMMONER;
            case "dragon" -> DRAGON;
            case "phoenix" -> PHOENIX;
            default -> MELEE;
        };
    }

    /** Teams this unit fights (bit mask, see World.strikeMask). */
    private int enemies(Unit u) {
        return w.strikeMask(u.team);
    }

    private static Rgb colorOf(Unit u) {
        if (u.type.has("fire")) {
            return FIRE_COLOR;
        }
        if (u.type.has("venom")) {
            return VENOM_COLOR;
        }
        return Rgb.ofRgb(u.type.accent);
    }

    // ------------------------------------------------------------------ THINK (after the AI picked a move)

    public void think(Unit u, double dt) {
        u.specialTimer -= dt;
        u.healTimer -= dt;
        Unit t = u.target;
        boolean hasTarget = t != null && !t.dead;
        if (u.boss && !u.enraged && u.hpRatio() < ENRAGE_AT) {
            enrage(u);
        } else if (u.enraged && u.hp >= u.maxHp) {
            calm(u);
        }
        // Exploders stand still while the fuse burns
        if (u.fuse >= 0) {
            u.stop();
            return;
        }
        switch (u.kind) {
            case RANGED -> stepBack(u, t, hasTarget);
            case HEALER -> {
                if (u.healTimer <= 0) {
                    heal(u);
                }
                kite(u, t, hasTarget, KITE_SHARE, KITE_SPEED);
            }
            case CHARGER -> charge(u, t, hasTarget);
            case SUMMONER -> {
                if (hasTarget && u.combatTimer < 6) {
                    summon(u, u.boss ? BOSS_SUMMON_COOLDOWN : SUMMON_COOLDOWN, u.boss
                            ? BOSS_SUMMONS_AT_ONCE + (u.enraged ? 1 : 0) : 2, u.boss ? BOSS_SUMMONS_MAX : 4);
                }
            }
            case DRAGON -> dragon(u, t, hasTarget, dt, true);
            case PHOENIX -> {
                u.novaTimer -= dt;
                if (hasTarget && u.novaTimer <= 0 && u.breathTime < 0 && u.distanceTo(t) < ts * NOVA_TILES + u.radius) {
                    flameNova(u);
                }
                dragon(u, t, hasTarget, dt, false);
            }
            case MELEE -> {
                if (u.boss && hasTarget && u.specialTimer <= 0 && u.distanceTo(t) < ts * 2.5) {
                    slam(u);
                }
            }
            default -> {
            }
        }
    }

    private void enrage(Unit u) {
        u.enraged = true;
        u.atkInterval *= RAGE_INTERVAL;
        u.speed *= RAGE_SPEED;
        w.effects.text(u.x, u.y - u.px, "Enraged!", ENRAGE_COLOR, Effects.MEDIUM, 2);
        w.effects.ring(u.x, u.y, 6, ts * 3, ENRAGE_COLOR, 0.6);
    }

    /** Healed to the full, or born again: its rage is over. */
    void calm(Unit u) {
        if (u.enraged) {
            u.enraged = false;
            u.atkInterval /= RAGE_INTERVAL;
            u.speed /= RAGE_SPEED;
        }
    }

    /** A shooter steps back from a target too close; one of a shaman whose army shoots backwards keeps shooting meanwhile. */
    private void stepBack(Unit u, Unit t, boolean hasTarget) {
        boolean backwards = w.bonusOf(u.team).shootsBackwards();
        if (kite(u, t, hasTarget, backwards ? BACKWARDS_SHARE : KITE_SHARE, backwards ? 1 : KITE_SPEED)) {
            u.backwards = backwards;
        }
    }

    /** One that fights from afar steps back when its target comes within that share of its reach (bosses stand their ground); true when it does. */
    private static boolean kite(Unit u, Unit t, boolean hasTarget, double share, double speed) {
        if (!hasTarget || u.boss) {
            return false;
        }
        double d = u.distanceTo(t);
        if (d >= u.reach * share || d <= 1) {
            return false;
        }
        u.moveX = (u.x - t.x) / d;
        u.moveY = (u.y - t.y) / d;
        u.moveSpeedMul = speed;
        return true;
    }

    /** A charge goes on until it hits or its target is gone: no time limit. */
    private void charge(Unit u, Unit t, boolean hasTarget) {
        if (u.charging) {
            if (!hasTarget) {
                u.charging = false;
                return;
            }
            u.moveToward(t.x, t.y);
            u.moveSpeedMul = DASH_SPEED;
            if (u.inReach(t) && !u.dashHit) {
                u.dashHit = true;
                u.charging = false;
                double force = u.blow() * DASH_DMG;
                w.damage(t, force, u);
                onHit(u, t, force);
                if (u.boss) {
                    blastAround(u, t.x, t.y, ts * 1.5, force * 0.6, t, BOSS_CHARGE_TARGETS);
                }
                if (w.bonusOf(u.team).knocksDown() && !t.dead && t.throwDown()) {
                    w.effects.text(t.x, t.y - t.px, "Down!", Palette.WHITE);
                }
                w.effects.ring(t.x, t.y, 4, ts * 1.2, Palette.WHITE, 0.3);
            }
            return;
        }
        if (hasTarget && u.specialTimer <= 0) {
            double d = u.distanceTo(t);
            if (d > ts * DASH_MIN && d < ts * DASH_MAX && w.hasLineOfSight(u, t)) {
                u.charging = true;
                u.dashHit = false;
                u.specialTimer = u.boss ? BOSS_DASH_COOLDOWN : DASH_COOLDOWN;
                w.effects.text(u.x, u.y - u.px, "!", Palette.WHITE);
            }
        }
    }

    private void heal(Unit u) {
        w.grid.query(u.x, u.y, u.reach + u.radius, u.team, scratch);
        Unit best = null;
        for (Unit a : scratch) {
            if (!a.dead && a.hp < a.maxHp * 0.9 && (best == null || a.hpRatio() < best.hpRatio())) {
                best = a;
            }
        }
        if (best != null) {
            u.healTimer = HEAL_COOLDOWN;
            u.attackAnimTimer = 0.2;
            u.facingLeft = best.x < u.x;
            double amount = Math.min(best.maxToughness() * HEAL_MAX_SHARE + u.blow() * HEAL_DMG_MUL, best.maxToughness() * HEAL_CAP);
            projectiles.add(new Projectile(u, best, amount, ts * PROJECTILE_SPEED, HEAL_COLOR, ts * 0.12, false, true));
        }
    }

    private void slam(Unit u) {
        u.specialTimer = SLAM_COOLDOWN;
        u.attackAnimTimer = 0.3;
        blastAround(u, u.x, u.y, ts * SLAM_TILES, u.blow() * SLAM_DMG, null, SLAM_TARGETS);
        w.effects.ring(u.x, u.y, 8, ts * SLAM_TILES, Rgb.of(200, 160, 110), 0.5);
    }

    private void dragon(Unit u, Unit t, boolean hasTarget, double dt, boolean summons) {
        u.breathFx -= dt;
        if (u.breathTime >= 0) {
            // Rearing up: stand still, then breathe
            u.stop();
            u.facingLeft = Math.cos(u.breathAngle) < 0;
            u.breathTime -= dt;
            if (u.breathTime < 0) {
                breathe(u);
            }
            return;
        }
        if (hasTarget && u.specialTimer <= 0 && u.distanceTo(t) < ts * (BREATH_TILES - 0.5)) {
            u.breathTime = BREATH_WARN;
            u.breathAngle = Math.atan2(t.y - u.y, t.x - u.x);
            u.specialTimer = (u.enraged ? BREATH_ENRAGED : BREATH_COOLDOWN) + BREATH_WARN;
            u.stop();
            return;
        }
        if (summons && hasTarget && u.combatTimer < 8) {
            summon(u, DRAGON_SUMMON_COOLDOWN, u.enraged ? 3 : 2, 5);
        }
    }

    /** Phoenix: a ring of fire around it, burning the nearest enemies. Public for the rebirth burst. */
    public void flameNova(Unit u) {
        u.novaTimer = u.enraged ? NOVA_ENRAGED : NOVA_COOLDOWN;
        u.attackAnimTimer = 0.35;
        double r = ts * NOVA_TILES + u.radius;
        for (Unit v : blastAround(u, u.x, u.y, r, u.blow() * NOVA_DMG, null, NOVA_TARGETS)) {
            if (!v.dead) {
                poison(v, u, u.blow() * BURN_SHARE, BURN_TIME);
            }
        }
        w.effects.ring(u.x, u.y, 8, r, FIRE_COLOR, 0.55);
        w.effects.ring(u.x, u.y, 4, r * 0.6, Rgb.of(255, 230, 120), 0.4);
    }

    private void breathe(Unit u) {
        u.breathFx = 0.45;
        u.attackAnimTimer = 0.4;
        double range = ts * BREATH_TILES + u.radius;
        double hx = u.x, hy = u.y - u.px * 0.3;
        w.grid.queryIn(hx, hy, range, enemies(u), scratch);
        double force = u.blow() * BREATH_DMG;
        for (Unit v : new ArrayList<>(scratch)) {
            double a = Math.atan2(v.y - hy, v.x - hx);
            double diff = Math.abs(Math.atan2(Math.sin(a - u.breathAngle), Math.cos(a - u.breathAngle)));
            if (diff <= BREATH_HALF_ANGLE && !v.dead && !w.spares(u.team, v)) {
                w.damage(v, force, u);
                poison(v, u, u.blow() * BURN_SHARE, BURN_TIME);
            }
        }
        for (int i = 1; i <= 4; i++) {
            double d = range * i / 4.5;
            w.effects.ring(hx + Math.cos(u.breathAngle) * d, hy + Math.sin(u.breathAngle) * d, 4, ts * (0.4 + i * 0.25), FIRE_COLOR, 0.4);
        }
    }

    // ------------------------------------------------------------------ ATTACKS

    /** Called instead of a plain hit; returns true when the behavior handled the attack. */
    public boolean onAttack(Unit a, Unit v) {
        if (a.type == null) {
            return false;
        }
        switch (a.kind) {
            case RANGED, HEALER -> {
                double force = a.blow();
                if (v.type == null) {
                    shamanShots++;
                }
                shoot(a, v, force, a.boss ? 0.2 : 0.1);
                if (a.boss && a.type.has("multi")) {
                    // Many heads: extra shots at other enemies
                    w.grid.query(v.x, v.y, ts * 4, v.team, scratch);
                    int extra = 0;
                    for (Unit o : scratch) {
                        if (o != v && !o.dead && extra < 2 && !w.spares(a.team, o)) {
                            shoot(a, o, force * 0.7, 0.16);
                            extra++;
                        }
                    }
                }
                return true;
            }
            case EXPLODER -> {
                if (a.team != Unit.TEAM_WILD && a.specialTimer > 0) {
                    // Tamed bombers between blasts: weak scratches
                    w.damage(v, a.blow() * 0.3, a);
                    return true;
                }
                if (a.fuse < 0) {
                    a.fuse = FUSE;
                    w.effects.text(a.x, a.y - a.px, "!!", BLAST_COLOR);
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** A shot at v, this large (tiles), with what its shaman's power gives a shooter's. */
    private void shoot(Unit a, Unit v, double force, double tiles) {
        shots++;
        Rgb c = a.kind == HEALER ? Rgb.of(200, 230, 255) : colorOf(a);
        Projectile shot = new Projectile(a, v, force, ts * PROJECTILE_SPEED, c, ts * tiles, a.type.has("venom"), false);
        PowerUse power = w.bonusOf(a.team).power;
        if (a.kind == RANGED && power.isOn(Power.PIERCING)) {
            shot.pierce();
        } else if (a.kind == RANGED && power.isOn(Power.HOMING)) {
            shot.home();
        }
        projectiles.add(shot);
    }

    /** The foe a homing shot looks for once its own fell: the nearest one it can still hit. */
    private Unit nextFoe(Projectile p) {
        w.grid.queryIn(p.x, p.y, ts * SEEK_TILES, w.strikeMask(p.team), scratch);
        return scratch.stream().filter(u -> p.mayHit(u) && !w.spares(p.team, u)).min(Comparator.comparingDouble(u -> u.distanceTo(p.x, p.y))).orElse(null);
    }

    /** After a successful hit (plain or projectile): venom. */
    public void onHit(Unit a, Unit v, double force) {
        if (a != null && a.type != null && a.type.has("venom") && !v.dead) {
            envenom(v, a, force);
        }
    }

    /** The venom of a blow of that force: part of a shell does not stop it. */
    private void envenom(Unit v, Unit source, double force) {
        poison(v, source, force * POISON_SHARE * throughShell(v), POISON_TIME);
    }

    static double throughShell(Unit v) {
        return v.type == null ? 1 : v.type.throughShell();
    }

    private void poison(Unit v, Unit source, double dps, double time) {
        // The strongest venom still at work counts; one that ran out does not
        v.poisonDps = v.poisonTime > 0 ? Math.max(v.poisonDps, dps) : dps;
        v.poisonTime = Math.max(v.poisonTime, time);
        v.poisonSource = source;
    }

    private void explode(Unit u) {
        u.fuse = -1;
        double r = ts * BLAST_TILES + u.radius;
        blastAround(u, u.x, u.y, r, u.blow(), null, BLAST_TARGETS);
        w.effects.ring(u.x, u.y, 6, r, BLAST_COLOR, 0.5);
        w.effects.ring(u.x, u.y, 2, r * 0.6, Palette.WHITE, 0.3);
        if (u.team == Unit.TEAM_WILD) {
            w.damage(u, u.toughness() + u.maxToughness(), null);     // gone in the blast: no reward
        } else {
            u.specialTimer = TAMED_BLAST_COOLDOWN;
        }
    }

    /** Damages the `max` nearest enemies of src within radius of (x, y) (rival wild species too, see World.isRival). */
    private ArrayList<Unit> blastAround(Unit src, double x, double y, double radius, double force, Unit skip, int max) {
        w.grid.queryIn(x, y, radius, enemies(src), scratch);
        ArrayList<Unit> hit = new ArrayList<>(scratch);
        if (src.team == Unit.TEAM_WILD) {
            w.grid.query(x, y, radius, Unit.TEAM_WILD, scratch);
            for (Unit o : scratch) {
                if (w.isRival(src, o)) {
                    hit.add(o);
                }
            }
        }
        hit.removeIf(v -> v == skip || v.dead || w.spares(src.team, v));
        if (hit.size() > max) {
            hit.sort(Comparator.comparingDouble(v -> (v.x - x) * (v.x - x) + (v.y - y) * (v.y - y)));
            hit.subList(max, hit.size()).clear();
        }
        for (Unit v : hit) {
            if (!v.dead) {
                w.damage(v, force, src);
                onHit(src, v, force);
            }
        }
        return hit;
    }

    // ------------------------------------------------------------------ SUMMONS AND SPLITS

    private void summon(Unit u, double cooldown, int count, int maxAlive) {
        if (u.specialTimer > 0 || u.summons >= maxAlive) {
            return;
        }
        AnimalType type = u.type.summonType() != null ? u.type.summonType() : u.type.baseType();
        if (type == null || type.boss) {
            return;
        }
        u.specialTimer = cooldown;
        u.attackAnimTimer = 0.3;
        int n = Math.min(count, maxAlive - u.summons);
        boolean wild = u.team == Unit.TEAM_WILD;
        double mul = u.type.helperMul(wild || u.hero);
        for (int i = 0; i < n; i++) {
            spawnHelper(u, type, type.size, (wild ? type.toughness : type.tamedToughness) * mul, (wild ? type.force : type.tamedForce) * mul,
                    wild ? WILD_SUMMON_LIFE : TAMED_SUMMON_LIFE, SUMMON_REWARD);
        }
        w.effects.ring(u.x, u.y, 4, ts * 1.6, Rgb.of(190, 140, 255), 0.5);
    }

    /** A creature died: splitters split, summon counters go down. Called before it leaves its pack. */
    public void onDeath(Unit v) {
        if (v.summoner != null) {
            v.summoner.summons = Math.max(0, v.summoner.summons - 1);
        }
        if (v.kind == SPLITTER && !v.splitChild && v.type != null) {
            double size = v.px / (double) ts * SPLIT_SIZE;
            for (int i = 0; i < 2; i++) {
                Unit c = spawnHelper(v, v.type, size, v.ownToughness() * SPLIT_HP, v.ownForce() * SPLIT_DMG,
                        v.team == Unit.TEAM_WILD ? 0 : TAMED_SUMMON_LIFE, SPLIT_REWARD * v.rewardMul);
                c.splitChild = true;
                c.summoner = null;
                v.summons = 0;
            }
            w.effects.ring(v.x, v.y, 4, ts, Rgb.ofRgb(v.type.light), 0.4);
        }
    }

    private Unit spawnHelper(Unit owner, AnimalType type, double sizeTiles, double toughness, double force, double life, double reward) {
        Unit u = new Unit(type, owner.team, ts);
        u.setSize(sizeTiles, ts);
        u.measures(toughness, force);
        boolean wild = owner.team == Unit.TEAM_WILD;
        if (owner.bot != null) {
            u.bot = owner.bot;
            u.sideColor = owner.sideColor;
            owner.bot.strengthen(u);
        } else {
            helperStrength(u, wild);
        }
        u.hp = u.maxHp;
        double angle = Math.random() * Math.PI * 2, r = owner.radius + ts * (0.4 + Math.random() * 0.6);
        double x = owner.x + Math.cos(angle) * r, y = owner.y + Math.sin(angle) * r;
        if (w.isBlocked(x, y, u)) {
            x = owner.x;
            y = owner.y;
        }
        u.setPosition(x, y);
        u.setHome(owner.pack != null ? owner.pack.homeX : x, owner.pack != null ? owner.pack.homeY : y);
        u.lifeTimer = life;
        u.summoner = owner;
        u.slot = owner.slot;
        u.rewardMul = reward;
        u.target = owner.target != null && !owner.target.dead ? owner.target : owner.lastAttacker;
        if (owner.pack != null) {
            u.pack = owner.pack;
            owner.pack.members.add(u);
        }
        owner.summons++;
        w.addUnit(u);
        return u;
    }

    /** As strong as the wild creatures of this cycle, or as the player's own. */
    private void helperStrength(Unit u, boolean wild) {
        if (wild) {
            u.rescale(w.enemyMul, w.enemyMul, Points.grown(w.enemyMul));
        } else {
            w.strengthen(u);
        }
    }

    private void vanish(Unit u) {
        u.dead = true;
        w.units.remove(u);
        if (u.summoner != null) {
            u.summoner.summons = Math.max(0, u.summoner.summons - 1);
        }
        if (u.pack != null) {
            u.pack.members.remove(u);
            if (u.pack.isEmpty()) {
                w.packs.remove(u.pack);
            }
        }
        w.effects.ring(u.x, u.y, 3, ts * 0.7, Rgb.of(190, 140, 255), 0.35);
    }

    // ------------------------------------------------------------------ UPDATE (status effects, projectiles)

    public void update(double dt) {
        expired.clear();
        for (int i = 0; i < w.units.size(); i++) {
            Unit u = w.units.get(i);
            if (!u.dead && u.active) {
                updateStatus(u, dt);
            }
        }
        for (Unit u : expired) {
            vanish(u);
        }
        for (int i = projectiles.size() - 1; i >= 0; i--) {
            if (flown(projectiles.get(i), dt)) {
                projectiles.remove(i);
            }
        }
    }

    /** Poison, an exploder's fuse, the time a summoned creature has left. */
    private void updateStatus(Unit u, double dt) {
        if (u.poisonTime > 0) {
            u.poisonTime -= dt;
            u.poisonTick += dt;
            if (u.poisonTick >= 0.5) {
                u.poisonTick -= 0.5;
                w.hurt(u, u.poisonDps * 0.5, u.poisonSource);
            }
        }
        if (u.fuse >= 0) {
            u.fuse -= dt;
            if ((int) (u.fuse * 8) % 2 == 0) {
                u.flashTimer = 0.05;
            }
            if (u.fuse < 0) {
                explode(u);
            }
        }
        if (u.lifeTimer > 0) {
            u.lifeTimer -= dt;
            if (u.lifeTimer <= 0 && !u.dead) {
                expired.add(u);
            }
        }
    }

    /** Moves a projectile and lets it act; true when it is spent (too old, against a wall, landed for good). */
    private boolean flown(Projectile p, double dt) {
        p.life -= dt;
        if (p.isLost()) {
            p.target = nextFoe(p);
        }
        p.steer(dt);
        p.x += p.vx * dt;
        p.y += p.vy * dt;
        if (p.life <= 0 || w.host.tileM.isBlockedForFlyer(p.x, p.y + ts * 0.3)) {
            return true;
        }
        if (p.heal) {
            return healed(p);
        }
        Unit hit = struck(p);
        if (hit == null) {
            return false;
        }
        hits++;
        if (hit.type == null) {
            shamanHits++;
        }
        w.damage(hit, p.forceOn(hit), p.source);
        if (p.venom) {
            envenom(hit, p.source, p.force);
        }
        return !p.goesThrough(hit);
    }

    /** A healing bolt: spent when its target is reached or gone. */
    private boolean healed(Projectile p) {
        Unit a = p.target;
        if (a == null || a.dead) {
            return true;
        }
        if (!reached(p, a)) {
            return false;
        }
        a.hp = Math.min(a.maxHp, a.hp + a.felt(p.force));
        if (Shown.is("show.heal_numbers", w)) {
            w.effects.text(a.x, a.y - a.px, "+" + Text.num(a.felt(p.force)), HEAL_COLOR);
        }
        return true;
    }

    /** Who it hits: its target, else the first enemy in its way. */
    private Unit struck(Projectile p) {
        Unit t = p.target;
        if (t != null && p.mayHit(t) && reached(p, t)) {
            return t;
        }
        w.grid.queryIn(p.x, p.y + ts * 0.3, ts * 0.45, w.strikeMask(p.team), scratch);
        for (Unit o : scratch) {
            if (p.mayHit(o) && !w.spares(p.team, o)) {
                return o;
            }
        }
        return null;
    }

    private static boolean reached(Projectile p, Unit t) {
        return Math.hypot(t.x - p.x, t.y - t.px * 0.35 - p.y) < t.radius + p.radius + 6;
    }

    public void clear() {
        projectiles.clear();
    }

    // ------------------------------------------------------------------ DRAW

}
