package com.example.app.game;

import com.example.app.core.Text;
import com.example.app.game.bots.BotShaman;
import com.example.app.world.WorldInfo;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The keys of the gates. The boss of a zone holds the key of the gate to the next one, a mini boss that of its side gate. The shaman whose
 * side beats it gets the key; allies who beat it together get an equal part each, and beat it again for the rest. Whoever walks up to a
 * shut gate with its whole key opens it for everyone and for good: every key of that gate, whole or not, is then gone.
 */
public final class GateKeys {

    /** Three thirds, however a computer adds them up. */
    private static final double WHOLE = 1 - 1e-6;
    /** Tiles from a gate at which a shaman opens it. */
    private static final int REACH = 3;

    private final World w;
    private final AdventureMode adv;

    GateKeys(World w, AdventureMode adv) {
        this.w = w;
        this.adv = adv;
    }

    /** What a side holds of each gate's key, by gate id: 1 a whole key. */
    private double[] keysOf(int team) {
        return team == Unit.TEAM_PLAYER ? SaveData.get().keys : w.botOfTeam(team).keys;
    }

    private boolean shut(WorldInfo.Gate gate) {
        return !w.host.tileM.isGateOpen(gate.id);
    }

    /** The boss of a zone fell to that side. The last one keeps no gate. */
    public void onBossFell(int team, int zone) {
        if (zone < adv.info().zones - 1) {
            onGuardFell(team, adv.info().gateById(zone));
        }
    }

    /** The guard of that gate fell to that side: a part of the key for its shaman and for each ally beside it. */
    public void onGuardFell(int team, WorldInfo.Gate gate) {
        if (gate == null || gate.lair || !shut(gate)) {
            return;
        }
        List<Integer> group = w.allies.group(team);
        for (int side : group) {
            double[] keys = keysOf(side);
            keys[gate.id] = Math.min(1, keys[gate.id] + 1.0 / group.size());
            System.out.printf("[KEY] %s has %s of the key of gate %d%n", w.diplomacy.name(side), Text.fraction(keys[gate.id]), gate.id);
            if (side == Unit.TEAM_PLAYER) {
                tellPlayer(gate, keys[gate.id]);
            }
        }
    }

    private void tellPlayer(WorldInfo.Gate gate, double part) {
        if (part >= WHOLE) {
            adv.banner("You have the key!", "Walk up to the gate to " + behind(gate), 5);
        } else {
            adv.banner(Text.fraction(part) + " of a key", "Beat it again for the rest: the gate to " + behind(gate), 5);
        }
        SaveData.get().saveSoon();
    }

    /** The name of the zone a gate leads the player to. */
    String behind(WorldInfo.Gate gate) {
        int here = w.player == null ? gate.a : adv.zoneAt(w.player.x, w.player.y);
        return adv.info().names[here == gate.b ? gate.a : gate.b];
    }

    /** Where each of these gates leads the player; of two that lead to one zone, the number of the one they start from too. */
    public List<String> places(List<WorldInfo.Gate> gates) {
        List<String> to = gates.stream().map(this::behind).toList();
        String[] names = adv.info().names;
        return gates.stream().map(gate -> {
            String place = behind(gate);
            return Collections.frequency(to, place) < 2 ? place : place + " from zone " + (1 + (place.equals(names[gate.a]) ? gate.b : gate.a));
        }).toList();
    }

    /** The shut gate of that zone whose whole key is among these, the one to the next zone first; null when there is none. */
    public WorldInfo.Gate toOpen(double[] keys, int zone) {
        for (WorldInfo.Gate gate : adv.info().gates) {
            if (gate.a == zone && keys[gate.id] >= WHOLE && shut(gate)) {
                return gate;
            }
        }
        return null;
    }

    /** Every shaman that stands by a gate it has the key of opens it. */
    void update() {
        openBeside(w.player, SaveData.get().keys, null);
        for (BotShaman b : w.bots) {
            openBeside(b.unit, b.keys, b);
        }
    }

    private void openBeside(Unit shaman, double[] keys, BotShaman rival) {
        if (shaman == null || shaman.dead) {
            return;
        }
        for (WorldInfo.Gate gate : adv.info().gates) {
            if (keys[gate.id] >= WHOLE && shut(gate) && beside(shaman, gate)) {
                open(gate, rival);
            }
        }
    }

    private boolean beside(Unit shaman, WorldInfo.Gate gate) {
        int col = (int) (shaman.x / w.ts), row = (int) (shaman.y / w.ts);
        for (int r = row - REACH; r <= row + REACH; r++) {
            for (int c = col - REACH; c <= col + REACH; c++) {
                if (w.host.tileM.gateAt(c, r) == gate.id) {
                    return true;
                }
            }
        }
        return false;
    }

    /** That rival (null: the player) opens a gate with its key. Not once the run is over: it is saved, and the gate would stay open in the next cycle. */
    public void open(WorldInfo.Gate gate, BotShaman rival) {
        if (w.ending) {
            return;
        }
        w.host.tileM.openGate(gate.id);
        SaveData save = SaveData.get();
        save.gateOpen[gate.id] = true;
        save.keys[gate.id] = 0;
        for (BotShaman b : w.bots) {
            b.keys[gate.id] = 0;
        }
        String who = rival == null ? "the player" : rival.name;
        System.out.printf("[KEY] %s opened gate %d (zones %d-%d)%n", who, gate.id, gate.a + 1, gate.b + 1);
        adv.onGateOpened(gate, rival);
        if (rival == null && !gate.route) {
            Achievements.onPlayerGate(w, adv.miniOf(gate));
        }
        save.saveSoon();
    }

    // ------------------------------------------------------------------ save

    /** The keys held, as "gate:part,gate:part". */
    public static String write(double[] keys) {
        StringBuilder s = new StringBuilder();
        for (int id = 0; id < keys.length; id++) {
            if (keys[id] > 0) {
                s.append(id).append(':').append(keys[id]).append(',');
            }
        }
        return s.toString();
    }

    /** Reads what {@link #write} wrote; a damaged entry is a key less, not a save less. */
    public static void read(String saved, double[] keys) {
        Arrays.fill(keys, 0);
        for (String key : saved.split(",")) {
            String[] part = key.split(":");
            try {
                if (part.length == 2) {
                    keys[Integer.parseInt(part[0])] = Math.max(0, Math.min(1, Double.parseDouble(part[1])));
                }
            } catch (NumberFormatException | IndexOutOfBoundsException e) {
                System.err.println("[KEY] unreadable key in the save: " + key);
            }
        }
    }
}
