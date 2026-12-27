package com.example.app.game.bots;

import com.example.app.game.AnimalType;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.util.Arrays;

/**
 * A quick estimate of a fight between a bot's side and a group of wild creatures, used by a live bot to pick its prey. Both
 * sides hit one target at a time, the weakest (lowest health) first, as melee packs and creatures do when they swarm the
 * nearest; its shaman stays behind its creatures and is hit only once they have fallen. Unlike the Lanchester ratio (total
 * health x total damage), a single strong creature keeps all its damage until it falls, and a worn creature dies to one bite,
 * which is what live fights cost.
 */
final class FightSim {

    static final int MAX = 64;
    /** Its creatures (and heroes) and the foes: how tough each is and its force a second ({@link com.example.app.game.Points}). */
    final double[] myHp = new double[MAX], myDps = new double[MAX], myPow = new double[MAX], foeHp = new double[MAX],
            foeDps = new double[MAX];
    /** Health a foe gets back a second while it fights (World.FIGHT_REGEN). */
    private final double[] foeRegen = new double[MAX];
    final AnimalType[] foeType = new AnimalType[MAX];
    final boolean[] myHero = new boolean[MAX];
    int mine, foes;
    double shamanHp, shamanDps;

    /** Results of the last run: creatures and heroes lost, foes killed, shaman health lost, seconds, won. */
    int lost, heroesLost, killed;
    double shamanLoss, seconds;
    boolean won;
    /** Which of its creatures fell, and which foes. */
    final boolean[] myDead = new boolean[MAX], foeDead = new boolean[MAX];

    private final double[] mh = new double[MAX], fh = new double[MAX];

    void clear() {
        mine = 0;
        foes = 0;
    }

    void addMine(double hp, double dps, double power, boolean hero) {
        if (mine < MAX && hp > 0) {
            myPow[mine] = power;
            myHp[mine] = hp;
            myDps[mine] = dps;
            myHero[mine] = hero;
            mine++;
        }
    }

    void addFoe(Unit u) {
        if (foes < MAX && u.hp > 0) {
            foeType[foes] = u.type;
            foeHp[foes] = u.toughness();
            foeDps[foes] = u.force() / u.atkInterval;
            foeRegen[foes] = u.type != null ? u.maxToughness() * World.FIGHT_REGEN : 0;
            foes++;
        }
    }

    /** Runs the fight (steps of a quarter second, 90 s at most). */
    void run() {
        System.arraycopy(myHp, 0, mh, 0, mine);
        System.arraycopy(foeHp, 0, fh, 0, foes);
        Arrays.fill(myDead, 0, mine, false);
        Arrays.fill(foeDead, 0, foes, false);
        double sh = shamanHp;
        double dt = 0.25;
        seconds = 0;
        lost = heroesLost = killed = 0;
        while (seconds < 90) {
            double out = shamanDps, in = 0;
            for (int i = 0; i < mine; i++) {
                out += myDead[i] ? 0 : myDps[i];
            }
            for (int i = 0; i < foes; i++) {
                in += foeDead[i] ? 0 : foeDps[i];
            }
            if (in <= 0 || sh <= 0) {
                break;
            }
            // Ours: the weakest foe first, the overflow to the next
            double dmg = out * dt;
            while (dmg > 0) {
                int t = weakest(fh, foeDead, foes);
                if (t < 0) {
                    break;
                }
                double hit = Math.min(dmg, fh[t]);
                fh[t] -= hit;
                dmg -= hit;
                if (fh[t] <= 1e-9) {
                    foeDead[t] = true;
                    killed++;
                }
            }
            for (int i = 0; i < foes; i++) {
                if (!foeDead[i] && foeRegen[i] > 0) {
                    fh[i] = Math.min(Math.max(foeHp[i], foeType[i].toughness), fh[i] + foeRegen[i] * dt);
                }
            }
            // Theirs: the weakest creature first, its shaman once none is left
            dmg = in * dt;
            while (dmg > 0) {
                int t = weakest(mh, myDead, mine);
                if (t < 0) {
                    sh -= dmg;
                    break;
                }
                double hit = Math.min(dmg, mh[t]);
                mh[t] -= hit;
                dmg -= hit;
                if (mh[t] <= 1e-9) {
                    myDead[t] = true;
                    if (myHero[t]) {
                        heroesLost++;
                    } else {
                        lost++;
                    }
                }
            }
            seconds += dt;
        }
        shamanLoss = shamanHp - Math.max(0, sh);
        won = killed == foes && sh > 0;
    }

    private static int weakest(double[] hp, boolean[] dead, int n) {
        int best = -1;
        for (int i = 0; i < n; i++) {
            if (!dead[i] && (best < 0 || hp[i] < hp[best])) {
                best = i;
            }
        }
        return best;
    }
}
