package com.example.app.game;

/**
 * Wild animals. Roaming packs walk around behind their leader (see {@link World#roamPack}), chase what they can see
 * up to SIGHT_TILES away with no leash (into other zones too), look for a lost target where they last saw it,
 * then roam on from there. In Adventure, aggressive species also attack other species' roaming packs they meet
 * (see {@link World#isRival}). A boss and its escort wander around their home and go back to it (healing) when
 * dragged past their leash.
 */
final class WildBehaviour {

    private static final double THINK = 0.25;
    private final World w;

    WildBehaviour(World w) {
        this.w = w;
    }

    /** One step of a wild creature: who it fights (4 times a second), then where it walks. */
    void act(Unit u, double dt) {
        WildPack pack = u.pack;
        if (u.thinkTimer <= 0) {
            u.thinkTimer = THINK;
            if (pack != null && pack.returning) {
                u.target = null;
            } else {
                think(u, pack);
            }
            if (pack != null && pack.aggro && u.target == null) {
                calmDown(pack);
            }
        }
        if (pack != null && pack.returning) {
            goHome(u, pack);
        } else if (!fight(u) && (pack == null || !walkWithPack(u, pack))) {
            wander(u, pack, dt);
        }
    }

    private static boolean roams(WildPack pack) {
        return pack != null && pack.roams && !pack.hunting;
    }

    // ---------------------------------------------------------------- who it fights

    /**
     * Its target: the nearest foe it notices. 4.20.12 (the user, #29: "focus the nearest entity (like other species)"): bosses
     * and mini bosses no longer cut through the army's weakest creatures first (3.4.2 to 4.20.11).
     */
    private void think(Unit u, WildPack pack) {
        Unit t = keepsTarget(u, pack) ? u.target : null;
        if (t == null) {
            t = findTarget(u, pack);
            if (t != null && pack != null) {
                pack.aggro = true;
                if (t.team != Unit.TEAM_WILD && !pack.angryAtPlayer) {
                    pack.angerAtShaman(w.time);
                }
            }
        } else if (t.team != Unit.TEAM_WILD && !u.inReach(t)) {
            t = closerThan(u, t);
        }
        u.target = t;
        if (pack != null && pack.angryAtPlayer && !pack.hunting && (!pack.type.boss || pack.away)) {
            w.forgetShaman(u, pack);
        }
        if (pack != null && !pack.hunting && !pack.roams
                && u.distanceTo(pack.homeX, pack.homeY) > (pack.away ? World.HUNT_AWAY_TILES * w.ts : pack.leash)) {
            startReturning(pack);
        }
    }

    /** (A species that became too weak for the one it fights stops too: it would bite it for ever.) */
    private boolean keepsTarget(Unit u, WildPack pack) {
        Unit t = u.target;
        double chase = pack != null && pack.hunting ? World.HUNT_TILES : roams(pack) ? World.SIGHT_TILES : World.CHASE_TILES;
        return t != null && !t.dead && u.distanceTo(t) <= chase * w.ts && !w.ignores(u, t) && !(t.team == Unit.TEAM_WILD && w.ignores(t, u))
                && w.hasLineOfSight(u, t);
    }

    private Unit findTarget(Unit u, WildPack pack) {
        int ts = w.ts;
        boolean hunting = pack != null && pack.hunting, roams = roams(pack);
        // A pack angry at another species only (not at the shaman's side) keeps its usual alertness
        boolean angry = pack != null && pack.aggro && pack.angryAtPlayer;
        Unit t = null;
        if ((hunting || angry || u.type.aggressive || w.isHungry(pack)) && !w.calmed(u)) {
            double range = hunting ? World.HUNT_TILES * ts
                    : angry ? (roams ? World.SIGHT_TILES : World.CHASE_TILES * 0.8) * ts
                    : pack != null && pack.gaveUp ? World.FORGET_TILES * ts + 2 * u.radius : World.AGGRO_TILES * ts;
            t = w.nearestVisibleIn(u, u.boss ? range * 1.3 : range, w.noticedMask(u), null, 0);
        }
        if (t == null && pack != null && w.mode.wildInfighting()
                && (roams && (u.type.aggressive || pack.aggro) || pack.prey != null || pack.away && pack.aggro)) {
            // Another species' pack nearby: fight it (passive species and guards only once their pack is angry or after
            // their prey)
            t = w.nearestRival(u, (pack.aggro || pack.prey != null ? World.RIVAL_ANGRY_TILES : World.RIVAL_TILES) * ts);
        }
        return t;
    }

    /**
     * Fight the nearest of the party: switch when another one is clearly closer than the current target (the shaman, who often
     * leads and is hit first, is no longer chased through his army).
     */
    private Unit closerThan(Unit u, Unit t) {
        double d = u.distanceTo(t);
        Unit near = w.nearestVisibleIn(u, d, w.noticedMask(u), null, 0);
        return near != null && near != t && u.distanceTo(near) < d * 0.75 - w.ts * 0.3 ? near : t;
    }

    /** Leash (bosses and their escort): the whole pack goes home and heals. */
    private void startReturning(WildPack pack) {
        pack.returning = true;
        pack.prey = null;
        pack.aggro = false;
        pack.angryAtPlayer = false;
        Unit lead = pack.leader();
        pack.returnStart = w.time;
        pack.returnHp = lead != null ? lead.hp / lead.maxHp : 0;
        System.out.printf("[LEASH] %s walks home past its leash (%.0f%% health)%n", pack.type.id, pack.returnHp * 100);
        for (Unit m : pack.members) {
            m.target = null;
        }
    }

    /**
     * Nobody left to fight nearby (a roaming pack first looks where it last saw its target). 4.20.10 (the user, #28 "they should
     * forgot shaman and their army quickly if they abandon fight", then "as soon as you are too far away from them they forget
     * you"): a pack angry at a shaman's side forgets it as soon as none of that side is within its chase range, without
     * searching where it last saw it (a pack fighting another species still searches).
     */
    private void calmDown(WildPack pack) {
        for (Unit m : pack.members) {
            if (m.target != null) {
                return;
            }
        }
        if (roams(pack) && pack.searchTimer > 0 && !pack.angryAtPlayer) {
            return;
        }
        pack.gaveUp |= pack.angryAtPlayer && (!pack.type.boss || pack.away) && !pack.hunting;
        pack.aggro = false;
        pack.angryAtPlayer = false;
    }

    // ---------------------------------------------------------------- where it walks

    private void goHome(Unit u, WildPack pack) {
        u.moveToward(pack.homeX, pack.homeY);
        u.moveSpeedMul = 1.2;
        if (u.distanceTo(pack.homeX, pack.homeY) >= w.ts * 1.5) {
            return;
        }
        u.stop();
        for (Unit m : pack.members) {
            if (m.distanceTo(pack.homeX, pack.homeY) > w.ts * 2) {
                return;
            }
        }
        pack.returning = false;
        Unit lead = pack.leader();
        System.out.printf("[LEASH] %s back at its spot after %.1f s: %.0f%% -> %.0f%% health%n", pack.type.id,
                w.time - pack.returnStart, pack.returnHp * 100, lead != null ? lead.hp / lead.maxHp * 100 : 0);
    }

    private static boolean fight(Unit u) {
        Unit t = u.target;
        if (t == null || t.dead) {
            return false;
        }
        if (u.inReach(t)) {
            u.stop();
            u.facingLeft = t.x < u.x;
        } else {
            u.moveToward(t.x, t.y);
        }
        return true;
    }

    /** Its pack goes somewhere, and it with it; false when it is free to wander. */
    private boolean walkWithPack(Unit u, WildPack pack) {
        // Hunters with nobody in sight walk toward the shaman
        if (pack.hunting && w.player != null && !w.player.dead) {
            u.moveToward(w.player.x, w.player.y);
            return true;
        }
        // Hungry: after its prey; a guard that hunted walks back to its spot
        Unit prey = pack.prey != null && !pack.aggro ? pack.prey.leader() : null;
        if (prey != null) {
            u.moveToward(prey.x, prey.y);
            return true;
        }
        double home = u.distanceTo(pack.homeX, pack.homeY);
        if (pack.away && !pack.aggro && home > w.ts * 1.5) {
            u.moveToward(pack.homeX, pack.homeY);
            return true;
        }
        return roams(pack) && roam(u, pack, home);
    }

    private boolean roam(Unit u, WildPack pack, double home) {
        if (pack.aggro) {
            // Lost sight of the target: go where it was last seen
            if (u.distanceTo(pack.lastSeenX, pack.lastSeenY) > w.ts * 0.8) {
                u.moveToward(pack.lastSeenX, pack.lastSeenY);
            } else {
                u.stop();
            }
            return true;
        }
        if (u == pack.leader()) {
            if (pack.hasRoamGoal) {
                u.moveToward(pack.roamX, pack.roamY);
                u.moveSpeedMul = World.ROAM_SPEED;
            } else {
                u.stop();
            }
            return true;
        }
        if (home <= w.ts * 3.5) {
            return false;
        }
        // Keep up with the leader
        u.moveToward(pack.homeX, pack.homeY);
        u.moveSpeedMul = pack.hasRoamGoal ? World.ROAM_SPEED * 1.6 : 0.7;
        return true;
    }

    /** Around home (a roaming pack's home is its leader). */
    private void wander(Unit u, WildPack pack, double dt) {
        u.wanderTimer -= dt;
        if (u.wanderTimer <= 0) {
            u.wanderTimer = 2 + Math.random() * 4;
            u.hasGoal = Math.random() >= 0.35;
            if (u.hasGoal) {
                double angle = Math.random() * Math.PI * 2, r = Math.random() * w.ts * 3;
                u.goalX = (pack != null ? pack.homeX : u.homeX) + Math.cos(angle) * r;
                u.goalY = (pack != null ? pack.homeY : u.homeY) + Math.sin(angle) * r;
            }
        }
        if (u.hasGoal && u.distanceTo(u.goalX, u.goalY) > w.ts * 0.3) {
            u.moveToward(u.goalX, u.goalY);
            u.moveSpeedMul = 0.45;
        } else {
            u.hasGoal = false;
            u.stop();
        }
    }
}
