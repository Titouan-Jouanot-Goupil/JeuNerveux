package com.example.app.game;

import com.example.app.core.Palette;
import com.example.app.core.Rgb;

import java.awt.*;
import java.awt.geom.Arc2D;
import java.util.ArrayList;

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
    static final double PROJECTILE_SPEED = 7.5;     // tiles per second
    public static final double DASH_MIN = 2.2, DASH_MAX = 7, DASH_TIME = 0.5, DASH_SPEED = 3.2, DASH_DMG = 1.6;
    static final double DASH_COOLDOWN = 5;
    /** Public for the balance simulator (4.17.0: it counts the boss slam, summons and charge). */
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
    /** Phoenix: a flame nova around it (burns), every NOVA_COOLDOWN s (less when enraged). */
    public static final double NOVA_TILES = 2.6, NOVA_DMG = 0.5, NOVA_COOLDOWN = 8, NOVA_ENRAGED = 6;
    public static final int NOVA_TARGETS = 4;

    private static final Rgb HEAL_COLOR = Rgb.of(120, 255, 140);
    private static final Rgb VENOM_COLOR = Rgb.of(150, 230, 60);
    private static final Rgb FIRE_COLOR = Rgb.of(255, 140, 40);
    private static final Rgb BLAST_COLOR = Rgb.of(255, 170, 60);
    private static final Rgb ENRAGE_COLOR = Rgb.of(255, 80, 60);

    private final World w;
    private final int ts;
    public final ArrayList<Projectile> projectiles = new ArrayList<>();
    /** Test counters (autopilot [SHOTS] line): damage shots fired and hits, all and at shamans (4.14.0). */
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

    /** Teams this unit fights (bit mask, see World.hostileMask). */
    private int enemies(Unit u) {
        return w.hostileMask(u.team);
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
            u.enraged = true;
            u.atkInterval *= 0.75;
            u.speed *= 1.15;
            w.effects.text(u.x, u.y - u.px, "Enraged!", ENRAGE_COLOR, Effects.MEDIUM, 2);
            w.effects.ring(u.x, u.y, 6, ts * 3, ENRAGE_COLOR, 0.6);
        }

        // Exploders stand still while the fuse burns
        if (u.fuse >= 0) {
            u.stop();
            return;
        }

        switch (u.kind) {
            case RANGED, HEALER -> {
                if (u.kind == HEALER && u.healTimer <= 0) {
                    heal(u);
                }
                if (hasTarget && !u.boss) {
                    double d = u.distanceTo(t);
                    if (d < u.reach * KITE_SHARE && d > 1) {
                        u.moveX = (u.x - t.x) / d;
                        u.moveY = (u.y - t.y) / d;
                        u.moveSpeedMul = 0.85;
                    }
                }
            }
            case CHARGER -> charge(u, t, hasTarget);
            case SUMMONER -> {
                if (hasTarget && u.combatTimer < 6) {
                    summon(u, u.boss ? BOSS_SUMMON_COOLDOWN : SUMMON_COOLDOWN, u.boss ? BOSS_SUMMONS_AT_ONCE + (u.enraged ? 1 : 0) : 2, u.boss ? BOSS_SUMMONS_MAX : 4);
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

    private void charge(Unit u, Unit t, boolean hasTarget) {
        if (u.dashTime > 0) {
            if (!hasTarget) {
                u.dashTime = 0;
                return;
            }
            u.moveToward(t.x, t.y);
            u.moveSpeedMul = DASH_SPEED;
            if (u.inReach(t) && !u.dashHit) {
                u.dashHit = true;
                u.dashTime = 0;
                double dmg = u.effectiveDamage() * DASH_DMG;
                w.damage(t, dmg, u);
                onHit(u, t, dmg);
                if (u.boss) {
                    blastAround(u, t.x, t.y, ts * 1.5, dmg * 0.6, t, BOSS_CHARGE_TARGETS);
                }
                w.effects.ring(t.x, t.y, 4, ts * 1.2, Palette.WHITE, 0.3);
            }
            return;
        }
        if (hasTarget && u.specialTimer <= 0) {
            double d = u.distanceTo(t);
            if (d > ts * DASH_MIN && d < ts * DASH_MAX && w.hasLineOfSight(u, t)) {
                u.dashTime = DASH_TIME;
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
            double amount = Math.min(best.maxHp * HEAL_MAX_SHARE + u.effectiveDamage() * HEAL_DMG_MUL, best.maxHp * HEAL_CAP);
            projectiles.add(new Projectile(u, best, amount, ts * PROJECTILE_SPEED, HEAL_COLOR, ts * 0.12, false, true));
        }
    }

    private void slam(Unit u) {
        u.specialTimer = SLAM_COOLDOWN;
        u.attackAnimTimer = 0.3;
        blastAround(u, u.x, u.y, ts * SLAM_TILES, u.effectiveDamage() * SLAM_DMG, null, SLAM_TARGETS);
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
        for (Unit v : blastAround(u, u.x, u.y, r, u.effectiveDamage() * NOVA_DMG, null, NOVA_TARGETS)) {
            if (!v.dead) {
                poison(v, u, u.effectiveDamage() * BURN_SHARE, BURN_TIME);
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
        double dmg = u.effectiveDamage() * BREATH_DMG;
        for (Unit v : new ArrayList<>(scratch)) {
            double a = Math.atan2(v.y - hy, v.x - hx);
            double diff = Math.abs(Math.atan2(Math.sin(a - u.breathAngle), Math.cos(a - u.breathAngle)));
            if (diff <= BREATH_HALF_ANGLE && !v.dead) {
                w.damage(v, dmg, u);
                poison(v, u, u.effectiveDamage() * BURN_SHARE, BURN_TIME);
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
                double dmg = a.effectiveDamage();
                shots++;
                if (v.type == null) {
                    shamanShots++;
                }
                Rgb c = a.kind == HEALER ? Rgb.of(200, 230, 255) : colorOf(a);
                projectiles.add(new Projectile(a, v, dmg, ts * PROJECTILE_SPEED, c, ts * (a.boss ? 0.2 : 0.1), a.type.has("venom"), false));
                if (a.boss && a.type.has("multi")) {
                    // Many heads: extra shots at other enemies
                    w.grid.query(v.x, v.y, ts * 4, v.team, scratch);
                    int extra = 0;
                    for (Unit o : scratch) {
                        if (o != v && !o.dead && extra < 2) {
                            shots++;
                            projectiles.add(new Projectile(a, o, dmg * 0.7, ts * PROJECTILE_SPEED, c, ts * 0.16, a.type.has("venom"), false));
                            extra++;
                        }
                    }
                }
                return true;
            }
            case EXPLODER -> {
                if (a.team != Unit.TEAM_WILD && a.specialTimer > 0) {
                    // Tamed bombers between blasts: weak scratches
                    w.damage(v, a.effectiveDamage() * 0.3, a);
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

    /** After a successful hit (plain or projectile): venom. */
    public void onHit(Unit a, Unit v, double dmg) {
        if (a != null && a.type != null && a.type.has("venom") && !v.dead) {
            poison(v, a, dmg * POISON_SHARE, POISON_TIME);
        }
    }

    private void poison(Unit v, Unit source, double dps, double time) {
        v.poisonTime = Math.max(v.poisonTime, time);
        v.poisonDps = Math.max(v.poisonTime > 0 ? v.poisonDps : 0, dps);
        v.poisonSource = source;
    }

    private void explode(Unit u) {
        u.fuse = -1;
        double r = ts * BLAST_TILES + u.radius;
        blastAround(u, u.x, u.y, r, u.effectiveDamage(), null, BLAST_TARGETS);
        w.effects.ring(u.x, u.y, 6, r, BLAST_COLOR, 0.5);
        w.effects.ring(u.x, u.y, 2, r * 0.6, Palette.WHITE, 0.3);
        if (u.team == Unit.TEAM_WILD) {
            w.damage(u, u.hp + u.maxHp, null);     // gone in the blast: no reward
        } else {
            u.specialTimer = TAMED_BLAST_COOLDOWN;
        }
    }

    /** Damages the `max` nearest enemies of src within radius of (x, y) (rival wild species too, see World.isRival). */
    private ArrayList<Unit> blastAround(Unit src, double x, double y, double radius, double dmg, Unit skip, int max) {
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
        hit.removeIf(v -> v == skip || v.dead);
        if (hit.size() > max) {
            hit.sort(java.util.Comparator.comparingDouble(v -> (v.x - x) * (v.x - x) + (v.y - y) * (v.y - y)));
            hit.subList(max, hit.size()).clear();
        }
        for (Unit v : hit) {
            if (!v.dead) {
                w.damage(v, dmg, src);
                onHit(src, v, dmg);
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
        for (int i = 0; i < n; i++) {
            spawnHelper(u, type, type.size, wild ? type.hp : type.tamedHp, wild ? type.dmg : type.tamedDmg,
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
                Unit c = spawnHelper(v, v.type, size, v.baseMaxHp * SPLIT_HP, v.baseDmg * SPLIT_DMG,
                        v.team == Unit.TEAM_WILD ? 0 : TAMED_SUMMON_LIFE, SPLIT_REWARD * v.rewardMul);
                c.splitChild = true;
                c.summoner = null;
                v.summons = 0;
            }
            w.effects.ring(v.x, v.y, 4, ts, Rgb.ofRgb(v.type.light), 0.4);
        }
    }

    private Unit spawnHelper(Unit owner, AnimalType type, double sizeTiles, double baseHp, double baseDmg, double life, double reward) {
        Unit u = new Unit(type, owner.team, ts);
        u.setSize(sizeTiles, ts);
        u.baseMaxHp = baseHp;
        u.baseDmg = baseDmg;
        u.maxHp = 1;
        u.hp = 1;
        boolean wild = owner.team == Unit.TEAM_WILD;
        if (owner.bot != null) {
            u.bot = owner.bot;
            u.sideColor = owner.sideColor;
            u.rescale(owner.bot.minionHpMul(), owner.bot.minionDmgMul());
        } else {
            u.rescale(wild ? w.enemyMul : w.minionHpMul(), wild ? w.enemyMul : w.minionDmgMul());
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
            if (u.dead || !u.active) {
                continue;
            }
            if (u.poisonTime > 0) {
                u.poisonTime -= dt;
                u.poisonTick += dt;
                if (u.poisonTick >= 0.5) {
                    u.poisonTick -= 0.5;
                    w.damage(u, u.poisonDps * 0.5, u.poisonSource);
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
        for (Unit u : expired) {
            vanish(u);
        }

        for (int i = projectiles.size() - 1; i >= 0; i--) {
            Projectile p = projectiles.get(i);
            p.life -= dt;
            p.steer(dt);
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            if (p.life <= 0 || w.gc.tileM.isBlockedForFlyer(p.x, p.y + ts * 0.3)) {
                projectiles.remove(i);
                continue;
            }
            if (p.heal) {
                Unit a = p.target;
                if (a == null || a.dead) {
                    projectiles.remove(i);
                } else if (Math.hypot(a.x - p.x, a.y - a.px * 0.35 - p.y) < a.radius + p.radius + 6) {
                    a.hp = Math.min(a.maxHp, a.hp + p.damage);
                    if (com.example.app.debug.DevMode.numbers()) {
                        w.effects.text(a.x, a.y - a.px, "+" + com.example.app.ui.Gui.num(p.damage), HEAL_COLOR);
                    }
                    projectiles.remove(i);
                }
                continue;
            }
            Unit hit = null;
            Unit t = p.target;
            if (t != null && !t.dead && Math.hypot(t.x - p.x, t.y - t.px * 0.35 - p.y) < t.radius + p.radius + 6) {
                hit = t;
            } else {
                w.grid.queryIn(p.x, p.y + ts * 0.3, ts * 0.45, w.hostileMask(p.team), scratch);
                for (Unit o : scratch) {
                    if (!o.dead) {
                        hit = o;
                        break;
                    }
                }
            }
            if (hit != null) {
                hits++;
                if (hit.type == null) {
                    shamanHits++;
                }
                Unit src = p.source.dead ? null : p.source;
                w.damage(hit, p.damage, src != null ? src : p.source);
                if (p.venom) {
                    poison(hit, p.source, p.damage * POISON_SHARE, POISON_TIME);
                }
                projectiles.remove(i);
            }
        }
    }

    public void clear() {
        projectiles.clear();
    }

    // ------------------------------------------------------------------ DRAW

    public void draw(Graphics2D g2, int camX, int camY) {
        for (Projectile p : projectiles) {
            if (w.isOnScreen(p.x, p.y, ts)) {
                p.draw(g2, camX, camY);
            }
        }
        for (Unit u : w.units) {
            if (u.dead || (u.kind != DRAGON && u.kind != PHOENIX) || !w.isOnScreen(u.x, u.y, ts * 8)) {
                continue;
            }
            if (u.breathTime >= 0 || u.breathFx > 0) {
                double range = ts * BREATH_TILES + u.radius;
                double hx = u.x - camX, hy = u.y - u.px * 0.3 - camY;
                double start = -Math.toDegrees(u.breathAngle + BREATH_HALF_ANGLE);
                Arc2D cone = new Arc2D.Double(hx - range, hy - range, range * 2, range * 2, start,
                        Math.toDegrees(BREATH_HALF_ANGLE * 2), Arc2D.PIE);
                if (u.breathTime >= 0) {
                    double k = 1 - u.breathTime / BREATH_WARN;
                    g2.setColor(new Color(255, 80, 30, (int) (40 + 60 * k)));
                    g2.fill(cone);
                    g2.setColor(new Color(255, 200, 80, 160));
                    g2.setStroke(new BasicStroke(2f));
                    g2.draw(cone);
                } else {
                    float a = (float) Math.min(1, u.breathFx / 0.45);
                    g2.setColor(new Color(255, 150, 40, (int) (200 * a)));
                    g2.fill(cone);
                    Arc2D inner = new Arc2D.Double(hx - range * 0.6, hy - range * 0.6, range * 1.2, range * 1.2, start,
                            Math.toDegrees(BREATH_HALF_ANGLE * 2), Arc2D.PIE);
                    g2.setColor(new Color(255, 235, 140, (int) (220 * a)));
                    g2.fill(inner);
                }
            }
        }
    }
}
