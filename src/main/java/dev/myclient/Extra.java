package dev.myclient;

/** HUD and quality-of-life modules. */
enum Extra {
    COORDS("Coordinates", "HUD", "Shows your position and facing"),
    FPS("FPS", "HUD", "Shows frames per second"),
    PING("Ping", "HUD", "Shows your latency to the server"),
    WORLD_TIME("World Time", "HUD", "Shows the in-game time"),
    ARMOR("Armor HUD", "HUD", "Shows armor and its durability"),
    TOTEMS("Totem Counter", "HUD", "Counts the totems you carry"),
    DURABILITY("Durability Warning", "Player", "Warns when the held item is nearly broken"),
    RESPAWN("Auto Respawn", "Player", "Respawns as soon as you die");

    final String label;
    final String category;
    final String description;
    boolean on;

    Extra(String label, String category, String description) {
        this.label = label;
        this.category = category;
        this.description = description;
    }
}
