package com.example.app.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Fights played on paper, without a map: two sides in reach of each other, with their health, damage, attack speed, size and
 * behaviors, not their movement speed. Live rivals ask it their odds before a boss, the debug panel shows them, and the
 * balance tool (tools.BalanceSim) measures and tunes the creatures with it. Changes nothing of the game.
 * <p>
 * Each side attacks the other; melee attackers need a free slot around their target, ranged ones do not; bosses cleave (not the
 * ranged ones: many-headed ones shoot two more) and enrage, and (as live) melee bosses slam, summoner bosses call their escort,
 * charger bosses charge again; exploders blast and die, splitters split, healers heal, chargers hit hard first, venom adds
 * damage over time. Potions, regular species' summons and dash are left out.
 * <p>
 * An object keeps its own random draws: the same seed and the same calls give the same answers, whoever else fights.
 */
public final class Brawl {

    /** One creature or shaman of a fight. */
    public static final class Brawler {
        public AnimalType type;
        public String name;
        /** How tough it is (what it has left, unhurt) and the force of its blows ({@link Points}), and the seconds between them. */
        public double hp, maxHp, dmg, atk;
        public int slots;
        public boolean boss, shaman, hero, wild;
        /** The shaman's abilities it owns. */
        public boolean warCry, bolt;
        double cd, healCd;
        int busy;
        boolean ranged, bomber, healer, splitter, charger, venom, child, charged, enraged;
        /** The Ashborn Phoenix: a flame nova every few seconds and one rebirth at half health. */
        boolean legend, reborn;
        double novaCd = 3;
        /** War Cry left on a creature (seconds). */
        double buff;
        /**
         * Melee bosses slam, summoner bosses call their escort, charger bosses
         * charge again (every 4 s, at a new target), many-headed ranged bosses shoot two more foes. Wild or tamed alike.
         */
        boolean slammer, multi;
        AnimalType summonType;
        double specialCd;
        int summons;
        /** A summoned creature: its summoner, and the seconds it has left. */
        Brawler summoner;
        double life;
        double rallyCd, cryCd, boltCd;
        Brawler target;

        public boolean alive() {
            return hp > 0;
        }
    }

    /**
     * -Dsim.weakestFirst=true, to compare: wild bosses and mini bosses attack the weakest creature first (they fight the
     * nearest, like other species).
     */
    private static final boolean WEAKEST_FIRST = Boolean.getBoolean("sim.weakestFirst");
    /** Share of a pack's creatures inside the Spirit Bolt's 3 tiles (the shaman stands behind its army); elites, mini
     * bosses and bosses, the heart of their fight, are always in it. */
    private static final double BOLT_REACH = 0.5;
    /** The army's health share under which the shaman casts Rally (live bots: 60%), and its own (50%). */
    private static final double RALLY_ARMY_BELOW = 0.6, RALLY_SELF_BELOW = 0.5;
    /** One step of a fight, seconds. */
    private static final double STEP = 0.05;

    /**
     * Luck of a real fight: sim fights are nearly sure (a big army against at most 10 foes flips from won to lost within a few
     * percent of strength), real ones are not. Every fight with an elite, mini boss or boss draws the foes' health and damage x
     * e^N(LUCK_SHIFT, LUCK). Measured by luckcal on the luck run LE (1553 live fights, bots fighting their chosen specials out,
     * lost fights counted, the live boss attacks in the sim): real fights won half where the sim's margin was +0.16, spread
     * 0.35, for elites, mini bosses and bosses alike, so the sim's specials are drawn that much stronger on average. (had
     * -0.37, 0.28: fights the bots left with their army wiped were not counted, and the sim lacked the boss attacks.)
     * -Dsim.luck / -Dsim.luckShift (natural logs of a stat multiplier) override them.
     */
    public static final double LUCK = Double.parseDouble(System.getProperty("sim.luck", "0.35")),
            LUCK_SHIFT = Double.parseDouble(System.getProperty("sim.luckShift", "0.16"));
    /** Longest fight (s): one still on after it is lost. -Dsim.maxTime (dev). */
    public static final double MAX_TIME = Double.parseDouble(System.getProperty("sim.maxTime", "240"));
    /**
     * Melee attackers a creature can take at once: (3 + 3 x its size) x this (2; was 1). With 1, most of a big army stood idle
     * around a lone elite, and real fights were won far more often than the sim's (luckcal: the gap halved with 2). The Phoenix
     * keeps 1. -Dsim.slotsMul overrides it.
     */
    static final double SLOTS_MUL = Double.parseDouble(System.getProperty("sim.slotsMul", "2"));
    public final Random rnd;
    /** Fights without luck (the balance tool's luckcal replays live fights). */
    public boolean luckOff;
    /** Fights cut by MAX_TIME and all fights. */
    public long timeouts, fights;

    public Brawl(long seed) {
        rnd = new Random(seed);
    }

    // ------------------------------------------------------------------ THE SIDES

    /** A creature of a species: wild, or tamed (army copy or hero), its health and damage x mul. */
    public Brawler animal(AnimalType t, boolean wild, double mul, boolean hero, double heroPower) {
        Brawler u = new Brawler();
        u.type = t;
        u.name = t.id;
        u.wild = wild;
        u.hero = hero;
        double m = mul * (hero ? heroPower : 1);
        u.maxHp = u.hp = (wild ? t.toughness : hero ? t.heroToughness : t.tamedToughness) * m;
        u.dmg = (wild ? t.force : hero ? t.heroForce : t.tamedForce) * m;
        u.atk = t.atk;
        u.boss = t.boss;
        u.legend = t.isLegend() && wild;
        u.ranged = t.reach >= 2;
        u.bomber = t.behavior.equals("exploder");
        u.healer = t.behavior.equals("healer");
        u.splitter = t.behavior.equals("splitter");
        u.charger = t.behavior.equals("charger");
        u.venom = t.has("venom");
        if (t.boss && !u.legend) {
            u.slammer = t.behavior.equals("melee");
            u.multi = u.ranged && t.has("multi");
            AnimalType s = t.behavior.equals("summoner") ? escort(t) : null;
            u.summonType = s != null && !s.boss ? s : null;
        }
        if (u.bomber && !wild) {
            u.atk = Behaviors.TAMED_BLAST_COOLDOWN;      // tamed exploders blast every 6 s and survive
        }
        u.cd = rnd.nextDouble() * u.atk;
        double size = wild ? t.size : t.tamedSize() * (hero ? HeroRoster.SIZE_MUL : 1);
        u.slots = (int) Math.round((3 + size * 3) * (t.isLegend() ? 1 : SLOTS_MUL));
        return u;
    }

    /** A plain melee creature, one hit every 0.9 s, with that health and damage. */
    public Brawler skirmisher(double hp, double dmg, boolean wild) {
        Brawler u = new Brawler();
        u.name = "reference";
        u.wild = wild;
        u.maxHp = u.hp = hp;
        u.dmg = dmg;
        u.atk = 0.9;
        u.cd = rnd.nextDouble() * u.atk;
        u.slots = 6;
        return u;
    }

    /** A shaman with that health and damage. */
    public static Brawler shaman(double hp, double dmg, boolean warCry, boolean bolt) {
        Brawler u = new Brawler();
        u.name = "Shaman";
        u.shaman = true;
        u.maxHp = u.hp = hp;
        u.dmg = dmg;
        u.atk = 0.6;
        u.slots = 6;
        u.warCry = warCry;
        u.bolt = bolt;
        return u;
    }

    /** The species that fights beside a boss. */
    public static AnimalType escort(AnimalType boss) {
        return boss.summonType() != null ? boss.summonType() : boss.baseType();
    }

    /** A fighter of winChance: its species (null: the shaman), its full toughness, its force and the seconds between its attacks in the game. */
    public record Fighter(AnimalType type, boolean hero, double maxHp, double dmg, double atk) {
    }

    /**
     * The debug panel's win chance: this side (the shaman first) against `count` wild foes x foeMul and, for a mini boss or a
     * boss, its escorts. Returns {win ratio, then over the fights won: share of the creatures and heroes left, seconds,
     * share of the creatures' power left}.
     */
    public double[] winChance(List<Fighter> army, boolean warCry, boolean bolt, AnimalType foe, int count, int escorts,
            double foeMul, int trials) {
        AnimalType escort = escorts > 0 ? escort(foe) : null;
        double wins = 0, left = 0, seconds = 0, power = 0;
        for (int i = 0; i < trials; i++) {
            List<Brawler> side = new ArrayList<>(), foes = new ArrayList<>();
            for (Fighter f : army) {
                side.add(brawler(f, warCry, bolt));
            }
            for (int k = 0; k < count; k++) {
                foes.add(animal(foe, true, foeMul, false, 1));
            }
            for (int k = 0; k < escorts && escort != null && !escort.boss; k++) {
                foes.add(animal(escort, true, foeMul, false, 1));
            }
            List<Brawler> creatures = side.stream().filter(u -> !u.shaman).toList();
            double[] r = fight(side, foes);
            if (r[3] > 0) {
                wins++;
                left += creatures.isEmpty() ? 1 : creatures.stream().filter(Brawler::alive).count() / (double) creatures.size();
                seconds += r[0];
                power += powerLeft(creatures);
            }
        }
        return new double[]{wins / trials, wins > 0 ? left / wins : 0, wins > 0 ? seconds / wins : 0, wins > 0 ? power / wins : 0};
    }

    /** Share of the power of these creatures that still stands (its heroes come back by themselves: not counted). */
    private static double powerLeft(List<Brawler> creatures) {
        double all = 0, left = 0;
        for (Brawler u : creatures) {
            double p = u.hero ? 0 : Progression.power(u.maxHp, u.dmg / u.atk);
            all += p;
            left += u.alive() ? p : 0;
        }
        return all > 0 ? left / all : 1;
    }

    private Brawler brawler(Fighter f, boolean warCry, boolean bolt) {
        if (f.type == null) {
            Brawler s = shaman(f.maxHp, f.dmg, warCry, bolt);
            s.atk = f.atk;
            return s;
        }
        Brawler u = animal(f.type, false, 1, f.hero, 1);
        u.maxHp = u.hp = f.maxHp;
        u.dmg = f.dmg;
        if (!u.bomber) {
            u.atk = f.atk;
        }
        return u;
    }

    // ------------------------------------------------------------------ THE FIGHT

    /** Returns {seconds, playerSurvivorsRatio, shamanHpRatio, won(1/0)}; the player's shaman stands first. */
    public double[] fight(List<Brawler> player, List<Brawler> enemy) {
        drawLuck(enemy);
        double t = 0;
        Brawler shaman = player.get(0);
        int start = player.size();
        fights++;
        while (t < MAX_TIME) {
            t += STEP;
            if (shaman.alive()) {
                abilities(shaman, player, enemy, t);
            }
            step(player, enemy);
            step(enemy, player);
            for (Brawler u : enemy) {
                if (u.legend && !u.reborn && !u.alive()) {
                    u.reborn = true;
                    u.hp = u.maxHp * Phoenix.REBIRTH_HP;
                    u.enraged = false;
                }
            }
            if (!shaman.alive() || !anyAlive(enemy)) {
                break;
            }
        }
        if (Boolean.getBoolean("sim.trace") && enemy.stream().anyMatch(u -> u.boss)) {
            Brawler b = enemy.stream().filter(u -> u.boss).findFirst().get();
            System.out.printf(Locale.ROOT, "  %s: %.0f s, boss hp %.0f%%, army alive %d/%d, shaman %s%n", b.name, t,
                    100 * Math.max(0, b.hp) / b.maxHp, player.stream().filter(Brawler::alive).count(), player.size(), shaman.alive());
        }
        if (t >= MAX_TIME) {
            timeouts++;
        }
        long alive = player.stream().filter(Brawler::alive).count();
        boolean won = shaman.alive() && !anyAlive(enemy);
        return new double[]{t, alive / (double) start, Math.max(0, shaman.hp) / shaman.maxHp, won ? 1 : 0};
    }

    /** 1 when side a wins (b wiped out, or more health left after 240 s), 0 when it loses; no shaman on either side. */
    public double duel(List<Brawler> a, List<Brawler> b) {
        for (double t = 0; t < 240; t += STEP) {
            step(a, b);
            step(b, a);
            boolean aAlive = anyAlive(a);
            if (!aAlive || !anyAlive(b)) {
                return aAlive ? 1 : 0;
            }
        }
        return healthLeft(a) > healthLeft(b) ? 1 : 0;
    }

    private static double healthLeft(List<Brawler> side) {
        return side.stream().filter(Brawler::alive).mapToDouble(u -> u.hp).sum();
    }

    /** Luck only in fights with an elite, mini boss or zone boss: it was measured on those (not the Phoenix). */
    private void drawLuck(List<Brawler> enemy) {
        if (luckOff || LUCK <= 0 && LUCK_SHIFT == 0
                || enemy.stream().noneMatch(e -> e.type != null && (e.type.isElite() || e.type.isMiniBoss() || e.type.isZoneBoss()))) {
            return;
        }
        double m = Math.exp(LUCK_SHIFT + LUCK * rnd.nextGaussian());
        for (Brawler e : enemy) {
            e.maxHp *= m;
            e.hp *= m;
            e.dmg *= m;
        }
    }

    /**
     * The shaman's abilities, as bots cast them: War Cry as the fight starts, Spirit Bolt as soon as foes are near (BOLT_REACH
     * of a pack, always the special kinds), Rally when its army or itself is hurt.
     */
    private void abilities(Brawler s, List<Brawler> side, List<Brawler> foes, double t) {
        s.rallyCd -= STEP;
        s.cryCd -= STEP;
        s.boltCd -= STEP;
        if (s.warCry && s.cryCd <= 0 && t >= 0.5) {
            s.cryCd = Abilities.COOLDOWN[Abilities.WAR_CRY];
            for (Brawler u : side) {
                if (u.alive() && !u.shaman) {
                    u.buff = Abilities.WAR_CRY_TIME;
                }
            }
        }
        if (s.bolt && s.boltCd <= 0 && t >= 1) {
            s.boltCd = Abilities.COOLDOWN[Abilities.SPIRIT_BOLT];
            for (Brawler f : foes) {
                if (f.alive() && (f.boss || (f.type != null && !f.type.isRegular()) || rnd.nextDouble() < BOLT_REACH)) {
                    f.hp -= s.maxHp * Abilities.BOLT_SHAMAN_HP_SHARE;
                }
            }
        }
        if (s.rallyCd <= 0 && (s.hp < s.maxHp * RALLY_SELF_BELOW || armyHurt(side))) {
            s.rallyCd = Abilities.COOLDOWN[Abilities.RALLY];
            for (Brawler u : side) {
                if (u.alive()) {
                    u.hp = Math.min(u.maxHp, u.hp + u.maxHp * (u.shaman ? Abilities.RALLY_SELF_HEAL : Abilities.RALLY_ARMY_HEAL));
                }
            }
        }
    }

    private static boolean armyHurt(List<Brawler> side) {
        double hp = 0, max = 0;
        for (Brawler u : side) {
            if (!u.shaman && u.alive()) {
                hp += u.hp;
                max += u.maxHp;
            }
        }
        return max > 0 && hp < max * RALLY_ARMY_BELOW;
    }

    /** One side's turn. */
    private void step(List<Brawler> side, List<Brawler> foes) {
        for (Brawler f : foes) {
            f.busy = 0;
        }
        for (Brawler u : side) {
            if (u.alive() && !u.ranged && !u.hero && u.target != null && u.target.alive()) {
                u.target.busy++;
            }
        }
        long guards = 0;
        for (Brawler f : foes) {
            if (f.alive() && !f.shaman) {
                guards++;
            }
        }
        List<Brawler> summoned = new ArrayList<>(0);
        for (Brawler u : side) {
            if (stillThere(u)) {
                act(u, side, foes, guards, summoned);
            }
        }
        split(foes);
        side.addAll(summoned);
    }

    private static boolean stillThere(Brawler u) {
        if (u.summoner != null && u.alive() && (u.life -= STEP) <= 0) {
            u.hp = 0;    // a summon's time is up
        }
        if (!u.alive() && u.summoner != null) {
            u.summoner.summons--;
            u.summoner = null;
        }
        return u.alive();
    }

    private void act(Brawler u, List<Brawler> side, List<Brawler> foes, long guards, List<Brawler> summoned) {
        if (u.wild && u.type != null) {
            u.hp = Math.min(u.maxHp, u.hp + u.maxHp * World.FIGHT_REGEN * STEP);    // the user, #34, #35
        }
        boolean newTarget = false;
        if (u.target == null || !u.target.alive()) {
            u.target = pickTarget(u, foes, guards);
            newTarget = u.target != null;
        }
        u.cd -= STEP * (u.buff > 0 ? Abilities.WAR_CRY_SPEED : 1);
        u.buff -= STEP;
        u.healCd -= STEP;
        u.specialCd -= STEP;
        if (u.boss && u.target != null && u.specialCd <= 0) {
            bossAttack(u, foes, newTarget, summoned);
        }
        if (u.legend) {
            flameNova(u, foes);
        }
        if (u.healer && u.healCd <= 0) {
            healOne(u, side);
        }
        if (u.target != null && u.cd <= 0) {
            u.cd = u.atk;
            strike(u, foes);
        }
    }

    private void bossAttack(Brawler u, List<Brawler> foes, boolean newTarget, List<Brawler> summoned) {
        if (u.slammer) {
            // Slam: the creatures around it (not the shaman, who stays behind) take 1.3 hits, every 7 s
            u.specialCd = Behaviors.SLAM_COOLDOWN;
            splash(foes, null, Behaviors.SLAM_TARGETS, u.dmg * (u.buff > 0 ? Abilities.WAR_CRY_DMG : 1) * Behaviors.SLAM_DMG);
        } else if (u.summonType != null && u.summons < Behaviors.BOSS_SUMMONS_MAX) {
            // Summons: two of its escort (three when enraged) every 9 s, at most six alive, for 30 s (tamed 18 s)
            u.specialCd = Behaviors.BOSS_SUMMON_COOLDOWN;
            int n = Math.min(Behaviors.BOSS_SUMMONS_AT_ONCE + (u.enraged ? 1 : 0), Behaviors.BOSS_SUMMONS_MAX - u.summons);
            for (int k = 0; k < n; k++) {
                Brawler c = animal(u.summonType, u.wild, u.type.helperMul(u.wild || u.hero), false, 1);
                c.summoner = u;
                c.life = u.wild ? Behaviors.WILD_SUMMON_LIFE : Behaviors.TAMED_SUMMON_LIFE;
                u.summons++;
                summoned.add(c);
            }
        } else if (u.charger && u.charged && newTarget) {
            // A boss charges again at its next target (every 4 s)
            u.specialCd = Behaviors.BOSS_DASH_COOLDOWN;
            u.charged = false;
        }
    }

    /** The Phoenix's flame nova: the nearest creatures (random here) take its damage and the burn that follows. */
    private void flameNova(Brawler u, List<Brawler> foes) {
        u.novaCd -= STEP;
        if (u.novaCd <= 0) {
            u.novaCd = u.enraged ? Behaviors.NOVA_ENRAGED : Behaviors.NOVA_COOLDOWN;
            splash(foes, null, Behaviors.NOVA_TARGETS, u.dmg * Behaviors.NOVA_DMG * (1 + Behaviors.BURN_SHARE * Behaviors.BURN_TIME));
        }
    }

    /** A healer heals the most hurt of its side. */
    private static void healOne(Brawler u, List<Brawler> side) {
        Brawler hurt = null;
        for (Brawler a : side) {
            if (a.alive() && a.hp < a.maxHp * 0.9 && (hurt == null || a.hp / a.maxHp < hurt.hp / hurt.maxHp)) {
                hurt = a;
            }
        }
        if (hurt != null) {
            u.healCd = Behaviors.HEAL_COOLDOWN;
            u.cd = Math.max(u.cd, 0.6);
            double heal = hurt.maxHp * Behaviors.HEAL_MAX_SHARE + u.dmg * Behaviors.HEAL_DMG_MUL;
            hurt.hp = Math.min(hurt.maxHp, hurt.hp + Math.min(heal, hurt.maxHp * Behaviors.HEAL_CAP));
        }
    }

    private void strike(Brawler u, List<Brawler> foes) {
        double venom = u.venom ? 0.5 * (u.target.type == null ? 1 : u.target.type.throughShell()) : 0;
        double dmg = u.dmg * (1 + venom) * (u.buff > 0 ? Abilities.WAR_CRY_DMG : 1);
        boolean charge = u.charger && !u.charged;
        if (charge) {
            u.charged = true;
            dmg *= Behaviors.DASH_DMG;
        }
        u.target.hp -= dmg;
        if (charge && u.boss) {
            // A boss's charge hits the target and blasts three more around it (0.6 of the charge); no cleave
            u.specialCd = Behaviors.BOSS_DASH_COOLDOWN;
            splash(foes, u.target, Behaviors.BOSS_CHARGE_TARGETS, dmg * 0.6);
        } else if (u.bomber) {
            // Blast: the target and up to 3 creatures around it
            splash(foes, u.target, Behaviors.BLAST_TARGETS - 1, dmg);
            if (u.wild) {
                u.hp = 0;
            }
        } else if (u.boss) {
            // Cleave: two more creatures next to the target (the shaman stays behind); ranged bosses shoot instead (live: no
            // cleave), the many-headed ones two more foes at 0.7
            double share = u.ranged ? (u.multi ? 0.7 : 0) : 0.6;
            splash(foes, u.target, share > 0 ? 2 : 0, dmg * share);
            if (!u.enraged && u.hp < u.maxHp * 0.3) {
                u.enraged = true;
                u.atk *= 0.75;
            }
        }
    }

    /** Hits up to that many creatures around (random ones; not the shaman, who stands behind, nor `skip`). */
    private void splash(List<Brawler> foes, Brawler skip, int targets, double dmg) {
        if (targets <= 0) {
            return;
        }
        List<Brawler> near = new ArrayList<>();
        for (Brawler f : foes) {
            if (f != skip && f.alive() && !f.shaman) {
                near.add(f);
            }
        }
        for (int k = 0; k < targets && !near.isEmpty(); k++) {
            near.remove(rnd.nextInt(near.size())).hp -= dmg;
        }
    }

    /** Splitters split when they die. */
    private static void split(List<Brawler> foes) {
        for (int i = 0, n = foes.size(); i < n; i++) {
            Brawler f = foes.get(i);
            if (!f.splitter || f.child || f.alive()) {
                continue;
            }
            f.splitter = false;
            for (int k = 0; k < 2; k++) {
                Brawler c = new Brawler();
                c.type = f.type;
                c.name = f.name;
                c.wild = f.wild;
                c.child = true;
                c.maxHp = c.hp = f.maxHp * Behaviors.SPLIT_HP;
                c.dmg = f.dmg * Behaviors.SPLIT_DMG;
                c.atk = f.atk;
                c.cd = f.atk;
                c.slots = f.slots;
                foes.add(c);
            }
        }
    }

    /**
     * Whether one of them is still alive: a loop, not a stream, called every tick of every fight (the rivals' odds of a boss
     * fight run 32 of them in the game).
     */
    private static boolean anyAlive(List<Brawler> units) {
        for (Brawler u : units) {
            if (u.alive()) {
                return true;
            }
        }
        return false;
    }

    /** Melee attackers need a target with a free slot, but for heroes, who strike over the others; the shaman is only reached when few guards are left. */
    private Brawler pickTarget(Brawler u, List<Brawler> foes, long guards) {
        List<Brawler> free = new ArrayList<>();
        for (Brawler f : foes) {
            if (f.alive() && (u.ranged || u.hero || f.busy < f.slots) && (guards < 3 || !f.shaman)) {
                free.add(f);
            }
        }
        if (free.isEmpty()) {
            return null;
        }
        if (u.boss && u.wild && WEAKEST_FIRST) {
            // Wild bosses and mini bosses go for the weakest creatures first (lowest health)
            double low = free.stream().mapToDouble(f -> f.maxHp).min().getAsDouble();
            free.removeIf(f -> f.maxHp > low * 1.001);
        }
        Brawler t = free.get(rnd.nextInt(free.size()));
        if (!u.ranged && !u.hero) {
            t.busy++;
        }
        return t;
    }
}
