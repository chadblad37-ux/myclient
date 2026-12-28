package dev.myclient;

import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;

/** HUD and quality-of-life modules. Those with a text function add lines to the HUD. */
enum Extra {
    COORDS("Coordinates", "HUD", "Shows your position", mc -> String.format("XYZ %d %d %d",
            mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ())),
    DIRECTION("Direction", "HUD", "Shows where you face", mc -> "Facing " + mc.player.getDirection().getName()),
    NETHER("Nether Coords", "HUD", "Converts between Overworld and Nether", mc -> {
        boolean nether = mc.level.dimension() == net.minecraft.world.level.Level.NETHER;
        double f = nether ? 8 : 0.125;
        return String.format("%s %d %d", nether ? "Overworld" : "Nether",
                (int) Math.floor(mc.player.getX() * f), (int) Math.floor(mc.player.getZ() * f));
    }),
    SPEEDOMETER("Speed Meter", "HUD", "Blocks per second", mc -> String.format("%.1f b/s",
            Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 20)),
    BIOME("Biome", "HUD", "Current biome", mc -> mc.level.getBiome(mc.player.blockPosition()).unwrapKey()
            .map(k -> k.location().getPath()).orElse("unknown")),
    LIGHT("Light Level", "HUD", "Light where you stand",
            mc -> "Light " + mc.level.getMaxLocalRawBrightness(mc.player.blockPosition())),
    FPS("FPS", "HUD", "Frames per second", mc -> mc.getFps() + " FPS"),
    PING("Ping", "HUD", "Latency to the server", mc -> {
        var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info == null ? null : info.getLatency() + " ms";
    }),
    SERVER("Server Address", "HUD", "Server you are on",
            mc -> mc.getCurrentServer() == null ? null : mc.getCurrentServer().ip),
    MEMORY("Memory", "HUD", "Memory used by the game", mc -> {
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB";
    }),

    WORLD_TIME("World Time", "Info", "In-game time", mc -> {
        long t = (mc.level.getDayTime() + 6000) % 24000;
        return String.format("Time %02d:%02d", t / 1000, (t % 1000) * 60 / 1000);
    }),
    DAY("Day Counter", "Info", "Days passed in the world", mc -> "Day " + mc.level.getDayTime() / 24000),
    CLOCK("Real Clock", "Info", "Your device time",
            mc -> LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))),
    SESSION("Play Timer", "Info", "Time since the game started", mc -> {
        long s = java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
        return String.format("Played %d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }),
    SATURATION("Saturation", "Info", "Hidden food saturation",
            mc -> String.format("Saturation %.1f", mc.player.getFoodData().getSaturationLevel())),
    POTIONS("Potion Timers", "Info", "Time left on your effects", mc -> {
        StringBuilder out = new StringBuilder();
        for (MobEffectInstance e : mc.player.getActiveEffects()) {
            if (e.isInfiniteDuration() || !e.isVisible()) continue;
            if (!out.isEmpty()) out.append(", ");
            out.append(e.getEffect().value().getDisplayName().getString())
                    .append(' ').append(e.getDuration() / 20).append('s');
        }
        return out.isEmpty() ? null : out.toString();
    }),
    TOTEMS("Totem Counter", "Info", "Totems you carry", mc -> "Totems " + count(mc, Items.TOTEM_OF_UNDYING)),
    GAPPLES("Gapple Counter", "Info", "Golden apples you carry", mc -> "Gapples "
            + (count(mc, Items.GOLDEN_APPLE) + count(mc, Items.ENCHANTED_GOLDEN_APPLE))),
    PEARLS("Pearl Counter", "Info", "Ender pearls you carry", mc -> "Pearls " + count(mc, Items.ENDER_PEARL)),
    ARROWS("Arrow Counter", "Info", "Arrows you carry", mc -> "Arrows " + (count(mc, Items.ARROW)
            + count(mc, Items.SPECTRAL_ARROW) + count(mc, Items.TIPPED_ARROW))),
    ROCKETS("Rocket Counter", "Info", "Firework rockets you carry",
            mc -> "Rockets " + count(mc, Items.FIREWORK_ROCKET)),
    HELD("Held Count", "Info", "Total of the item you hold", mc -> {
        ItemStack held = mc.player.getMainHandItem();
        return held.isEmpty() ? null : held.getHoverName().getString() + " x" + count(mc, held.getItem());
    }),

    ARMOR("Armor HUD", "Player", "Armor and its durability", null),
    CROSSHAIR("Crosshair Dot", "Player", "Adds a dot to your crosshair", null),
    DEATH("Death Coords", "Player", "Remembers where you last died", mc -> ClientExtras.lastDeath),
    DURABILITY("Low Tool Alert", "Player", "Warns when the held item is nearly broken", null),
    RESPAWN("Auto Respawn", "Player", "Respawns as soon as you die", null);

    final String label;
    final String category;
    final String description;
    final Function<Minecraft, String> text;
    boolean on;

    Extra(String label, String category, String description, Function<Minecraft, String> text) {
        this.label = label;
        this.category = category;
        this.description = description;
        this.text = text;
    }

    private static int count(Minecraft mc, Item item) {
        int total = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }
}
