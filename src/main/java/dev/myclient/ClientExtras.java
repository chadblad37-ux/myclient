package dev.myclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

class ClientExtras {
    static KeyMapping guiKey;
    private static boolean warned;
    private static int deadTicks;
    static String lastDeath;

    static void init(MyClient client) {
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Open Menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Veltrix Client"));
        Config.load(client);
        ClientTickEvents.END_CLIENT_TICK.register(Cheat::tick);
        ClientTickEvents.END_CLIENT_TICK.register(Options::tickKeys);
        ClientTickEvents.END_CLIENT_TICK.register(Visual::tick);
        HudRenderCallback.EVENT.register((graphics, delta) -> Visual.hud(graphics));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (guiKey.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new ClickGui(client));
            }
            if (mc.player == null) return;
            if (mc.player.isDeadOrDying()) {
                lastDeath = String.format("Died at %d %d %d", mc.player.getBlockX(),
                        mc.player.getBlockY(), mc.player.getBlockZ());
            }
            deadTicks = mc.screen instanceof DeathScreen ? deadTicks + 1 : 0;
            if (Extra.RESPAWN.on && deadTicks > 20 * Options.get("Auto Respawn", "Delay seconds")) {
                mc.player.respawn();
                mc.setScreen(null);
            }
            if (Extra.DURABILITY.on) {
                ItemStack held = mc.player.getMainHandItem();
                boolean low = held.isDamageableItem()
                        && held.getMaxDamage() - held.getDamageValue() <= held.getMaxDamage() * Options.get("Low Tool Alert", "Warn at percent") / 100;
                if (low && !warned) {
                    mc.player.displayClientMessage(Component.literal("Your held item is about to break!"), true);
                }
                warned = low;
            }
        });

        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics));
    }

    private static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        int y = 4, column = 0;
        for (Extra e : Extra.values()) {
            if (!e.on || e.text == null) continue;
            String text = e.text.apply(mc);
            if (text == null) continue;
            if (y > g.guiHeight() - 90) {
                y = 4;
                column += 110;
            }
            y = line(g, text, y, column, Options.colour(e.label, ClickGui.ACCENTS[Config.accent]));
        }
        if (Extra.CROSSHAIR.on && mc.screen == null) {
            int x = g.guiWidth() / 2, cy = g.guiHeight() / 2;
            int size = (int) Options.get("Crosshair Dot", "Size");
            g.fill(x - size, cy - size, x + size, cy + size,
                    Options.colour("Crosshair Dot", ClickGui.ACCENTS[Config.accent]));
        }
        if (Extra.ARMOR.on) {
            // Bottom right, clear of the text lines
            int x = g.guiWidth() - 20, armorY = g.guiHeight() - (int) Options.get("Armor HUD", "Height");
            for (EquipmentSlot slot : new EquipmentSlot[]{
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = mc.player.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    g.renderItem(stack, x, armorY);
                    g.renderItemDecorations(mc.font, stack, x, armorY);
                }
                armorY += 18;
            }
        }
    }

    private static int line(GuiGraphics g, String text, int y, int column, int colour) {
        Minecraft mc = Minecraft.getInstance();
        g.drawString(mc.font, text, g.guiWidth() - mc.font.width(text) - 4 - column, y, colour);
        return y + 10;
    }
}
