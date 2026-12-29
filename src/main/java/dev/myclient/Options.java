package dev.myclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Per-module settings and keybinds, saved with the config. */
class Options {
    /** A setting whose step is 1 and range is 0 to 1 is shown as On/Off. */
    record Setting(String name, double min, double max, double def, double step) {}

    static final int[] PALETTE = {0, 0xFFFFFFFF, 0xFFFF4466, 0xFFFFAA30, 0xFF55FF66, 0xFF55DDFF, 0xFFB060FF};
    static final String[] COLOURS = {"Default", "White", "Red", "Orange", "Green", "Blue", "Purple"};
    static final Map<String, Double> values = new HashMap<>();
    private static final Set<String> held = new HashSet<>();

    private static Setting of(String name, double min, double max, double def, double step) {
        return new Setting(name, min, max, def, step);
    }

    private static Setting colour() {
        return of("Colour", 0, PALETTE.length - 1, 0, 1);
    }

    private static Setting delay(int def) {
        return of("Delay ticks", 1, 20, def, 1);
    }

    static List<Setting> of(String module) {
        for (Visual v : Visual.values()) {
            if (!v.label.equals(module)) continue;
            return switch (v) {
                case ORE_ESP -> List.of(colour(), of("Radius", 4, 32, 16, 1));
                case HOLE_ESP -> List.of(colour(), of("Radius", 3, 16, 8, 1));
                case BASE_FINDER -> List.of(colour(), of("Min storage", 2, 30, 5, 1));
                case TRACERS -> List.of(of("Thickness", 1, 3, 1, 1));
                case TARGET_HUD, MODULE_LIST -> List.of(colour());
                case NAMETAGS -> List.of(of("Range", 8, 128, 48, 8));
                default -> List.of(colour(), of("Range", 8, 128, 128, 8));
            };
        }
        for (Extra e : Extra.values()) {
            if (!e.label.equals(module)) continue;
            return switch (e) {
                case ARMOR -> List.of(of("Height", 20, 160, 76, 4));
                case CROSSHAIR -> List.of(colour(), of("Size", 1, 5, 1, 1));
                case DURABILITY -> List.of(of("Warn at percent", 1, 50, 10, 1));
                case RESPAWN -> List.of(of("Delay seconds", 0, 5, 0, 1));
                default -> List.of(colour());
            };
        }
        return switch (module) {
            case "Kill Aura" -> List.of(of("Range", 1, 6, 4, 0.1), of("Hit players", 0, 1, 1, 1), of("Hit mobs", 0, 1, 1, 1));
            case "Auto Hit" -> List.of(of("Hit players", 0, 1, 1, 1), of("Hit mobs", 0, 1, 1, 1));
            case "Fly" -> List.of(of("Speed", 0.5, 5, 1, 0.5));
            case "No Fall" -> List.of(of("Fall distance", 2, 6, 2.5, 0.5));
            case "Aim Assist" -> List.of(of("Range", 2, 6, 5, 0.5), of("Angle", 10, 180, 60, 5), of("Strength", 0.05, 1, 0.25, 0.05));
            case "Auto Totem" -> List.of(of("Health below", 2, 20, 20, 1));
            case "Auto Gap" -> List.of(of("Health below", 2, 18, 10, 1));
            case "Auto Weapon" -> List.of(of("Prefer axe", 0, 1, 0, 1));
            case "Auto Bow" -> List.of(of("Draw ticks", 5, 20, 20, 1));
            case "Crystal Aura", "Anchor Aura" -> List.of(of("Range", 3, 6, 6, 0.5), delay(5));
            case "Auto Web" -> List.of(of("Range", 2, 4.5, 4.5, 0.5), delay(4));
            case "Surround", "Self Trap", "Auto XP", "Auto Armor" -> List.of(delay(4));
            case "Auto Eat" -> List.of(of("Food below", 2, 19, 14, 1));
            case "Scaffold" -> List.of(of("Sneak", 0, 1, 1, 1));
            case "Speed" -> List.of(of("Speed", 0.2, 1, 0.42, 0.02));
            case "High Jump" -> List.of(of("Power", 0.45, 1.5, 0.7, 0.05));
            case "Long Jump" -> List.of(of("Power", 0.4, 2, 0.9, 0.1));
            case "Air Jump" -> List.of(of("Power", 0.3, 1, 0.42, 0.02));
            case "Step" -> List.of(of("Height", 1, 3, 1.1, 0.1));
            case "Spider" -> List.of(of("Speed", 0.1, 0.6, 0.25, 0.05));
            case "Fast Ladder" -> List.of(of("Speed", 0.2, 0.8, 0.3, 0.05));
            case "Glide" -> List.of(of("Fall speed", 0.02, 0.4, 0.1, 0.02));
            case "Fast Fall" -> List.of(of("Pull", 0.05, 0.8, 0.2, 0.05));
            case "Water Float" -> List.of(of("Rise speed", 0.02, 0.4, 0.1, 0.02));
            case "Fast Swim" -> List.of(of("Speed", 0.1, 0.8, 0.3, 0.05));
            case "Anti Void" -> List.of(of("Power", 0.5, 3, 1, 0.1));
            default -> List.of();
        };
    }

    static double get(String module, String name) {
        Double saved = values.get(module + "." + name);
        for (Setting s : of(module)) {
            if (s.name().equals(name)) return saved == null ? s.def() : Math.max(s.min(), Math.min(s.max(), saved));
        }
        return 0;
    }

    static boolean is(String module, String name) {
        return get(module, name) > 0.5;
    }

    /** The colour picked for a module, or the fallback when left on Default. */
    static int colour(String module, int fallback) {
        int i = (int) get(module, "Colour");
        return i == 0 ? fallback : PALETTE[i];
    }

    static int key(String module) {
        return values.getOrDefault(module + ".key", -1.0).intValue();
    }

    private static boolean pressed(Minecraft mc, String module) {
        int key = key(module);
        if (key < 0 || !InputConstants.isKeyDown(mc.getWindow().getWindow(), key)) {
            held.remove(module);
            return false;
        }
        return held.add(module);
    }

    /** Toggles modules whose keybind was just pressed. */
    static void tickKeys(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;
        for (Cheat c : Cheat.values()) if (pressed(mc, c.label)) c.on = !c.on && Gate.allowed(mc);
        for (Visual v : Visual.values()) if (pressed(mc, v.label)) v.on = !v.on && Gate.allowed(mc);
        for (Extra e : Extra.values()) if (pressed(mc, e.label)) e.on = !e.on;
    }
}
