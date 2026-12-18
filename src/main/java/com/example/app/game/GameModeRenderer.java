package com.example.app.game;

import com.example.app.core.Gfx;

/**
 * Drawing of {@link GameMode} (5.0.x, phone port step 1d: the rules keep no drawing; 5.1.0: through {@code core.Gfx},
 * on every platform; FEATURE-PHONE.md). The modes' draw hooks, dispatched by mode (only Adventure and Endless draw).
 */
public final class GameModeRenderer {
    private GameModeRenderer() {
    }

    /** Drawn on the ground, under the creatures (camera offsets in pixels). */
    public static void drawGround(GameMode self, Gfx g2, int camX, int camY) {
        if (self instanceof AdventureMode a) {
            AdventureModeRenderer.drawGround(a, g2, camX, camY);
        }
    }

    /** Drawn over the creatures, under the night (season tint and particles). */
    public static void drawWeather(GameMode self, Gfx g2, int camX, int camY) {
        if (self instanceof AdventureMode a) {
            AdventureModeRenderer.drawWeather(a, g2, camX, camY);
        }
    }

    /** Sky layer, over the night (flocks in flight). */
    public static void drawSky(GameMode self, Gfx g2, int camX, int camY) {
        if (self instanceof AdventureMode a) {
            AdventureModeRenderer.drawSky(a, g2, camX, camY);
        }
    }

}
