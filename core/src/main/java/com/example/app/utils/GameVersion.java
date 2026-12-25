package com.example.app.utils;

import java.io.InputStream;
import java.util.Properties;

/** The game's name, and its version (build.gradle), written into resources/version.properties by the build. */
public final class GameVersion {

    /** What the player reads: the window, the title screen, a report. */
    public static final String NAME = "The Dark Cult's Hope";

    private static String value;

    private GameVersion() {
    }

    /** "3.8.1", or "dev" when the resources were not processed by Gradle. */
    public static String get() {
        if (value == null) {
            value = "dev";
            try (InputStream in = GameVersion.class.getResourceAsStream("/version.properties")) {
                if (in != null) {
                    Properties p = new Properties();
                    p.load(in);
                    String v = p.getProperty("version", "");
                    if (!v.isBlank() && !v.contains("$")) {
                        value = v.trim();
                    }
                }
            } catch (Exception ignored) {
                // keep "dev"
            }
        }
        return value;
    }
}
