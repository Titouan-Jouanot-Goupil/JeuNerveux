package com.example.app.game;

/** Editor helper: walk on the currently loaded map without enemies. */
public class FreeRoamMode extends GameMode {

    @Override
    public void start() {
        int tile = w.gc.tileM.randomSpawnableTile();
        if (tile >= 0) {
            w.tileToWorld(tile, w.tmp);
        } else {
            w.tmp[0] = w.ts;
            w.tmp[1] = w.ts;
        }
        w.spawnPlayer(w.tmp[0], w.tmp[1], 100000, 20);
    }

    @Override
    public void onPlayerDeath() {
        w.player.dead = false;
        w.player.hp = w.player.maxHp;
        w.addUnit(w.player);
    }

    @Override
    public boolean showHud() {
        return false;
    }

    @Override
    public boolean hasDayNight() {
        return false;
    }

    @Override
    public GameMode freshCopy() {
        return new FreeRoamMode();
    }

    @Override
    public String name() {
        return "Free roam";
    }
}
