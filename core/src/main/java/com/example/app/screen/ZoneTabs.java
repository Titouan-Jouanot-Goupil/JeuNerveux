package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Ui;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;
import com.example.app.game.World;

import java.util.function.IntFunction;

/**
 * One page per zone (the bestiary and the hero panel): fog of war, only the species already defeated are listed, and a zone's
 * tab opens with its first one.
 */
final class ZoneTabs {
    private static final int GAP = 4, H = 24;

    /** Species of each zone already defeated, and all of them. */
    final int[] known = new int[Progression.ZONES], total = new int[Progression.ZONES];

    ZoneTabs(World w) {
        for (AnimalType t : AnimalType.BY_ZONE) {
            if (t.zone >= 0 && t.zone < known.length) {
                total[t.zone]++;
                known[t.zone] += w.isDiscovered(t) ? 1 : 0;
            }
        }
    }

    /** The first zone with a known species, or `none`. */
    int first(int none) {
        for (int z = 0; z < known.length; z++) {
            if (known[z] > 0) {
                return z;
            }
        }
        return none;
    }

    /** Draws the tabs, centred in the panel (x, w); returns the page shown, another one when a tab is clicked. */
    int draw(App app, Gfx g, int x, int w, int y, int tabW, int page, IntFunction<String> label) {
        int left = x + (w - (known.length * tabW + (known.length - 1) * GAP)) / 2;
        for (int z = 0; z < known.length; z++) {
            if (Ui.button(g, app.keyH, left + z * (tabW + GAP), y, tabW, H, known[z] == 0 ? "?"
                    : label.apply(z), z != page && known[z] > 0)) {
                page = z;
            }
        }
        return page;
    }
}
