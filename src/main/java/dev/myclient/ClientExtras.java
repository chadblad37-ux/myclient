package dev.myclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

class ClientExtras {
    static KeyMapping guiKey;
    private static boolean warned;

    static void init(MyClient client) {
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Open Menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "My Client"));
        Config.load(client);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (guiKey.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new ClickGui(client));
            }
            if (mc.player == null) return;
            if (Extra.RESPAWN.on && mc.screen instanceof DeathScreen) {
                mc.player.respawn();
                mc.setScreen(null);
            }
            if (Extra.DURABILITY.on) {
                ItemStack held = mc.player.getMainHandItem();
                boolean low = held.isDamageableItem()
                        && held.getMaxDamage() - held.getDamageValue() <= held.getMaxDamage() / 10;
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
        int y = 4;
        if (Extra.COORDS.on) {
            y = line(g, String.format("XYZ %d %d %d %s", mc.player.getBlockX(), mc.player.getBlockY(),
                    mc.player.getBlockZ(), mc.player.getDirection().getName()), y);
        }
        if (Extra.FPS.on) y = line(g, mc.getFps() + " FPS", y);
        if (Extra.PING.on && mc.getConnection() != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) y = line(g, info.getLatency() + " ms", y);
        }
        if (Extra.WORLD_TIME.on) {
            long t = (mc.level.getDayTime() + 6000) % 24000;
            y = line(g, String.format("Time %02d:%02d", t / 1000, (t % 1000) * 60 / 1000), y);
        }
        if (Extra.TOTEMS.on) {
            int count = 0;
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                ItemStack stack = mc.player.getInventory().getItem(i);
                if (stack.is(Items.TOTEM_OF_UNDYING)) count += stack.getCount();
            }
            y = line(g, "Totems " + count, y);
        }
        if (Extra.ARMOR.on) {
            int x = g.guiWidth() - 20;
            for (EquipmentSlot slot : new EquipmentSlot[]{
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = mc.player.getItemBySlot(slot);
                if (stack.isEmpty()) continue;
                g.renderItem(stack, x, y);
                g.renderItemDecorations(mc.font, stack, x, y);
                y += 18;
            }
        }
    }

    private static int line(GuiGraphics g, String text, int y) {
        Minecraft mc = Minecraft.getInstance();
        g.drawString(mc.font, text, g.guiWidth() - mc.font.width(text) - 4, y, ClickGui.ACCENTS[Config.accent]);
        return y + 10;
    }
}
