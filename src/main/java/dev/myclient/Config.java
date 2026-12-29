package dev.myclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Saved to config/myclient.json. */
class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("myclient.json");

    private static class Data {
        Set<String> enabled = new HashSet<>();
        double range = 4.0;
        int accent = 0;
        java.util.Map<String, Double> options = new java.util.HashMap<>();
    }

    static int accent;

    static void load(MyClient client) {
        if (!Files.exists(FILE)) return;
        try {
            Data data = GSON.fromJson(Files.readString(FILE), Data.class);
            if (data == null || data.enabled == null) return;
            if (data.options != null) Options.values.putAll(data.options);
            for (Extra e : Extra.values()) e.on = data.enabled.contains(e.name());
            client.range = Math.max(1, Math.min(6, data.range));
            accent = Math.floorMod(data.accent, ClickGui.ACCENTS.length);
        } catch (IOException | RuntimeException ex) {
            System.err.println("[myclient] Could not read config: " + ex.getMessage());
        }
    }

    static void save(MyClient client) {
        Data data = new Data();
        for (Extra e : Extra.values()) if (e.on) data.enabled.add(e.name());
        data.range = client.range;
        data.accent = accent;
        data.options.putAll(Options.values);
        try {
            Files.writeString(FILE, GSON.toJson(data));
        } catch (IOException ex) {
            System.err.println("[myclient] Could not save config: " + ex.getMessage());
        }
    }
}
