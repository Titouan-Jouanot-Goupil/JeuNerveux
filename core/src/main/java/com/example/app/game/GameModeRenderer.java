package com.example.app.game;

import com.example.app.core.Gfx;

/**
 * Drawing of {@link GameMode} (the rules keep no drawing; through {@code core.Gfx}, on every platform; FEATURE-PHONE.md). The
 * modes' draw hooks, dispatched by mode (only Adventure and Endless draw).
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

    /** Those of the village who stand between these two heights of the land, among the creatures. */
    static void drawPeople(GameMode self, Gfx g2, int camX, int camY, double from, double to) {
        if (self instanceof AdventureMode a) {
            VillageRenderer.drawPeople(a.village(), a.w, g2, camX, camY, from, to);
        }
    }

    /** What is read over them. */
    static void drawNames(GameMode self, Gfx g2, int camX, int camY) {
        if (self instanceof AdventureMode a) {
            VillageRenderer.drawArrows(a.village(), a.w, g2, camX, camY);
            VillageRenderer.drawNames(a.village(), a.quests(), a.w, g2, camX, camY);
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
