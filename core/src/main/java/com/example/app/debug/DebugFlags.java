package com.example.app.debug;

/**
 * The game's debug switches, changeable at run time from the debug panel (F12). Each starts from its -D launch flag,
 * so the old command lines keep working.
 */
public final class DebugFlags {

    private DebugFlags() {
    }

    /** -Djn.god: the shaman takes no damage (the road travel test turns it on too). */
    public static boolean god = Boolean.getBoolean("jn.god") || "travel".equals(System.getProperty("jn.autopilot.mode"));
    /**
     * -Djn.shamanAttack=N: the shaman's hits do N times their damage (4.20.20, the user: "In the debug mode I want to be
     * able to increase its attack"). The player's shaman only; Spirit Bolt follows his health and does not change.
     */
    public static double shamanAttack = Double.parseDouble(System.getProperty("jn.shamanAttack", "1"));
    /** -Djn.weakGuards: side gate mini bosses spawn at 2% strength. */
    public static boolean weakGuards = Boolean.getBoolean("jn.weakGuards");
    /** -Djn.weakPhoenix: the Ashborn Phoenix spawns very weak. */
    public static boolean weakPhoenix = Boolean.getBoolean("jn.weakPhoenix");
    /** -Djn.infight=false: wild species stop fighting each other. */
    public static boolean infighting = !"false".equals(System.getProperty("jn.infight"));
    /** -Djn.feathers: every run starts with the Wind Feathers. */
    public static boolean feathers = Boolean.getBoolean("jn.feathers");
    /** -Djn.openGates: every zone and side gate opens when a run starts. */
    public static boolean openGates = Boolean.getBoolean("jn.openGates");
    /** -Djn.respawn: seconds before a beaten boss or mini boss comes back. */
    public static double bossRespawn = Double.parseDouble(System.getProperty("jn.respawn", "300"));
    /** -Djn.phoenixRespawn: seconds before the phoenix comes back. */
    public static double phoenixRespawn = Double.parseDouble(System.getProperty("jn.phoenixRespawn", "300"));
    /** Hold C to move 4 times faster (the debug panel's toggle; -Djn.fastMove=true from the start). */
    public static boolean fastMove = Boolean.getBoolean("jn.fastMove");
    /** -Djn.bots=false: no bot shamans in Adventure (read when a run starts). */
    public static boolean bots = !"false".equals(System.getProperty("jn.bots"));
    /** Game speed of the debug panel (4.20.44, #39): 0 freezes the world, 0.5 slow motion, 2 and 4 faster. */
    public static double gameSpeed = 1;
    /** Seconds added to the clock of the day (the World tab's clock). */
    public static double clockShift;
}
