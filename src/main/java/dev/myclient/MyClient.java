package dev.myclient;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public class MyClient implements ClientModInitializer {
    enum Module {
        KILL_AURA("Kill Aura", GLFW.GLFW_KEY_R, true),
        AUTO_HIT("Auto Hit", GLFW.GLFW_KEY_Y, true),
        SPRINT("Auto Sprint", GLFW.GLFW_KEY_H, false),
        FLY("Fly", GLFW.GLFW_KEY_G, false),
        NO_FALL("No Fall", GLFW.GLFW_KEY_N, false),
        FULLBRIGHT("Full Bright", GLFW.GLFW_KEY_B, false);

        final String label;
        final int defaultKey;
        final boolean ownWorldOnly;
        boolean on;
        KeyMapping key;

        Module(String label, int defaultKey, boolean ownWorldOnly) {
            this.label = label;
            this.defaultKey = defaultKey;
            this.ownWorldOnly = ownWorldOnly;
        }
    }

    double range = 4.0;

    @Override
    public void onInitializeClient() {
        for (Module m : Module.values()) {
            m.key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    m.label, InputConstants.Type.KEYSYM, m.defaultKey, "Rekt Client"));
        }

        // Set kill aura range in chat: /range 5
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(ClientCommandManager.literal("range")
                        .then(ClientCommandManager.argument("blocks", DoubleArgumentType.doubleArg(1, 6))
                                .executes(ctx -> {
                                    range = DoubleArgumentType.getDouble(ctx, "blocks");
                                    Options.values.put("Kill Aura.Range", range);
                                    Config.save(this);
                                    ctx.getSource().sendFeedback(Component.literal("Kill Aura range: " + range));
                                    return 1;
                                }))));

        ClientExtras.init(this);

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);

        HudRenderCallback.EVENT.register((graphics, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            int y = 4;
            for (Module m : Module.values()) {
                if (!m.on) continue;
                String text = m == Module.KILL_AURA ? m.label + " [" + range + "]" : m.label;
                graphics.drawString(mc.font, text, 4, y, 0xFF55FF55);
                y += 10;
            }
        });
    }

    private void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;

        for (Module m : Module.values()) {
            while (m.key.consumeClick()) toggle(mc, m);
            if (m.ownWorldOnly && !Gate.allowed(mc)) m.on = false;
            if (m == Module.KILL_AURA) range = Options.get("Kill Aura", "Range");
        }

        if (mc.screen == null) combat(mc);

        if (Module.SPRINT.on && mc.options.keyUp.isDown() && !mc.player.horizontalCollision) {
            mc.player.setSprinting(true);
        }
        if (Module.FLY.on) {
            mc.player.getAbilities().setFlyingSpeed((float) (0.05 * Options.get("Fly", "Speed")));
        }
        if (Module.FLY.on && !mc.player.getAbilities().mayfly) {
            mc.player.getAbilities().mayfly = true;
            mc.player.onUpdateAbilities();
        }
        if (Module.NO_FALL.on && mc.player.fallDistance > Options.get("No Fall", "Fall distance")) {
            mc.player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(true, mc.player.horizontalCollision));
        }
        if (Module.FULLBRIGHT.on) {
            mc.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false));
        }
    }

    void toggle(Minecraft mc, Module m) {
        if (m.ownWorldOnly && !Gate.allowed(mc)) {
            mc.player.displayClientMessage(Component.literal(m.label + " needs your own world or operator"), true);
            return;
        }
        m.on = !m.on;

        if (!m.on && m == Module.FLY) mc.player.getAbilities().setFlyingSpeed(0.05f);
        if (!m.on && m == Module.FLY && !mc.player.isCreative() && !mc.player.isSpectator()) {
            mc.player.getAbilities().mayfly = false;
            mc.player.getAbilities().flying = false;
            mc.player.onUpdateAbilities();
        }
        if (!m.on && m == Module.FULLBRIGHT) mc.player.removeEffect(MobEffects.NIGHT_VISION);

        mc.player.displayClientMessage(Component.literal(m.label + (m.on ? " ON" : " OFF")), true);
    }

    private void combat(Minecraft mc) {
        // Wait for the attack cooldown so every hit does full damage
        if (mc.player.getAttackStrengthScale(0.5f) < 1.0f || mc.player.isSpectator()) return;

        Entity target = null;
        if (Module.KILL_AURA.on) {
            double best = range;
            for (Entity e : mc.level.entitiesForRendering()) {
                double distance = mc.player.distanceTo(e);
                if (distance <= best && valid(mc, e) && wanted("Kill Aura", e)) {
                    target = e;
                    best = distance;
                }
            }
        }
        if (target == null && Module.AUTO_HIT.on
                && mc.hitResult instanceof EntityHitResult hit && valid(mc, hit.getEntity())
                && wanted("Auto Hit", hit.getEntity())) {
            target = hit.getEntity();
        }
        if (target != null) {
            mc.gameMode.attack(mc.player, target);
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    private boolean wanted(String module, Entity e) {
        return Options.is(module, e instanceof net.minecraft.world.entity.player.Player ? "Hit players" : "Hit mobs");
    }

    private boolean valid(Minecraft mc, Entity e) {
        return e != mc.player && e instanceof LivingEntity living && living.isAlive()
                && !(e instanceof ArmorStand) && !e.isSpectator() && mc.player.hasLineOfSight(e);
    }
}
