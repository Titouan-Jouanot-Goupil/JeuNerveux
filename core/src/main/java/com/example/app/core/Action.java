package com.example.app.core;

/**
 * The player's actions. The desktop maps each one to keys (handler.Keybinds, Controls screen); a touch screen has a
 * button for most (screen.TouchControls). The order and names are those of the key mapping file (keys.properties): never reorder or rename.
 */
public enum Action {
    UP("Move up"),
    DOWN("Move down"),
    LEFT("Move left"),
    RIGHT("Move right"),
    DASH("Dash", "Dash"),
    RALLY("Rally (ability 1)", "Rally"),
    WAR_CRY("War Cry (ability 2)", "War Cry"),
    SPIRIT_BOLT("Spirit Bolt (ability 3)", "Spirit Bolt"),
    ITEM_1("Healing Draught (item 4)", "Draught"),
    ITEM_2("Taming Bell (item 5)", "Bell"),
    ITEM_3("Calming Incense (item 6)", "Incense"),
    INTERACT("Trade with merchants", "Trade"),
    TALK("Talk"),
    RIVALS("Army: attack rival shamans or not"),
    LEADERBOARD("Rival shamans (at a camp hut)", "Rivals"),
    HEROES("Hero panel", "Heroes"),
    CAMP("Camp upgrades (at a camp hut)", "Camp"),
    BESTIARY("Bestiary (species stats)", "Bestiary"),
    MAP("Minimap / world map", "Map"),
    MAP_ZOOM_IN("World map: zoom in"),
    MAP_ZOOM_OUT("World map: zoom out"),
    PAUSE("Pause / back (Esc always works)", "Pause"),
    MUSIC("Music on / off"),
    FULLSCREEN("Fullscreen on / off"),
    CLASS("Your class", "Class"),
    POWER("Your power", "Power"),
    JOURNAL("Journal (your quests)", "Journal"),
    NEXT_QUEST("Follow your next quest"),
    WILD("Army: attack the wild or not"),
    VILLAGE("Army: attack the village or not");

    public final String label;
    /** Its name on the button of a touch screen. */
    public final String button;

    Action(String label) {
        this(label, label);
    }

    Action(String label, String button) {
        this.label = label;
        this.button = button;
    }
}
