package com.example.app.core;

/**
 * The player's actions. The desktop maps each one to keys (handler.Keybinds, Controls screen); a phone build would map them to
 * touch controls. The order and names are those of the key mapping file (keys.properties): never reorder or rename.
 */
public enum Action {
    UP("Move up"),
    DOWN("Move down"),
    LEFT("Move left"),
    RIGHT("Move right"),
    DASH("Dash"),
    RALLY("Rally (ability 1)"),
    WAR_CRY("War Cry (ability 2)"),
    SPIRIT_BOLT("Spirit Bolt (ability 3)"),
    ITEM_1("Healing Draught (item 4)"),
    ITEM_2("Taming Bell (item 5)"),
    ITEM_3("Calming Incense (item 6)"),
    INTERACT("Trade with merchants"),
    TALK("Talk"),
    RIVALS("Army: attack rival shamans or not"),
    LEADERBOARD("Rival shamans (at a camp hut)"),
    HEROES("Hero panel"),
    CAMP("Camp upgrades (at a camp hut)"),
    BESTIARY("Bestiary (species stats)"),
    MAP("Minimap / world map"),
    MAP_ZOOM_IN("World map: zoom in"),
    MAP_ZOOM_OUT("World map: zoom out"),
    PAUSE("Pause / back (Esc always works)"),
    MUSIC("Music on / off"),
    FULLSCREEN("Fullscreen on / off"),
    CLASS("Your class"),
    POWER("Your power"),
    JOURNAL("Journal (your quests)"),
    NEXT_QUEST("Follow your next quest"),
    WILD("Army: attack the wild or not"),
    VILLAGE("Army: attack the village or not");

    public final String label;

    Action(String label) {
        this.label = label;
    }
}
