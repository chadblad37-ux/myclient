package dev.myclient;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** ESP and finders. They only run in a world you host (solo or LAN). */
enum Visual {
    PLAYER_ESP("Player ESP", "Boxes around players"),
    MOB_ESP("Monster ESP", "Boxes around hostile mobs"),
    ANIMAL_ESP("Animal ESP", "Boxes around animals"),
    ITEM_ESP("Item ESP", "Boxes around dropped items"),
    CRYSTAL_ESP("Crystal ESP", "Boxes around end crystals"),
    CHEST_ESP("Chest ESP", "Shows chests through walls"),
    ENDER_ESP("Ender Chest ESP", "Shows ender chests"),
    SHULKER_ESP("Shulker ESP", "Shows shulker boxes"),
    BARREL_ESP("Barrel ESP", "Shows barrels"),
    HOPPER_ESP("Hopper ESP", "Shows hoppers"),
    FURNACE_ESP("Furnace ESP", "Shows furnaces"),
    SPAWNER_ESP("Spawner ESP", "Shows mob spawners"),
    ORE_ESP("Ore ESP", "Diamonds and ancient debris within 16 blocks"),
    HOLE_ESP("Hole ESP", "Safe crystal holes nearby"),
    BASE_FINDER("Base Finder", "Lists loaded chunks full of storage"),
    TRACERS("Tracers", "Lines to whatever an ESP is showing"),
    NAMETAGS("Nametags", "Name and health above mobs and players"),
    TARGET_HUD("Target HUD", "Health of what you aim at"),
    MODULE_LIST("Module List", "Lists the hacks you have on");

    final String label;
    final String description;
    boolean on;

    Visual(String label, String description) {
        this.label = label;
        this.description = description;
    }

    private record Mark(AABB box, int colour) {}

    private static final List<Mark> blocks = new ArrayList<>();
    private static final List<String> bases = new ArrayList<>();
    private static int ticks;

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || !Gate.allowed(mc)) {
            for (Visual v : values()) v.on = false;
            blocks.clear();
            bases.clear();
            return;
        }
        if (++ticks % 20 == 0) scan(mc);
    }

    private static int colourOf(BlockEntity be) {
        Visual v = moduleOf(be);
        if (v == null || !v.on) return 0;
        return Options.colour(v.label, switch (v) {
            case ENDER_ESP -> 0xFFB040FF;
            case CHEST_ESP -> 0xFFFFAA30;
            case SHULKER_ESP -> 0xFFFF55CC;
            case BARREL_ESP -> 0xFFC08040;
            case HOPPER_ESP -> 0xFF999999;
            case FURNACE_ESP -> 0xFFFF5533;
            default -> 0xFF44FF88;
        });
    }

    private static void scan(Minecraft mc) {
        blocks.clear();
        bases.clear();
        int cx = mc.player.blockPosition().getX() >> 4, cz = mc.player.blockPosition().getZ() >> 4;
        for (int x = cx - 8; x <= cx + 8; x++) {
            for (int z = cz - 8; z <= cz + 8; z++) {
                LevelChunk chunk = mc.level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                int storage = 0;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof BaseContainerBlockEntity || be instanceof EnderChestBlockEntity) storage++;
                    int colour = colourOf(be);
                    if (colour != 0 && blocks.size() < 300 && inRange(mc, be)) blocks.add(new Mark(new AABB(be.getBlockPos()), colour));
                }
                if (BASE_FINDER.on && storage >= Options.get("Base Finder", "Min storage") && bases.size() < 6) {
                    bases.add("Base? " + (x * 16 + 8) + " " + (z * 16 + 8) + " (" + storage + ")");
                }
            }
        }
        BlockPos here = mc.player.blockPosition();
        if (ORE_ESP.on) {
            int r = (int) Options.get("Ore ESP", "Radius");
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(-r, -r, -r), here.offset(r, r, r))) {
                BlockState state = mc.level.getBlockState(pos);
                int colour = state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE) ? 0xFF40F0FF
                        : state.is(Blocks.ANCIENT_DEBRIS) ? 0xFFB07050 : 0;
                if (colour != 0 && blocks.size() < 400) blocks.add(new Mark(new AABB(pos), Options.colour("Ore ESP", colour)));
            }
        }
        if (HOLE_ESP.on) {
            int r = (int) Options.get("Hole ESP", "Radius");
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(-r, -4, -r), here.offset(r, 3, r))) {
                if (mc.level.isEmptyBlock(pos) && mc.level.isEmptyBlock(pos.above()) && safe(mc, pos.below())
                        && safe(mc, pos.north()) && safe(mc, pos.south()) && safe(mc, pos.east()) && safe(mc, pos.west())) {
                    blocks.add(new Mark(new AABB(pos).contract(0, 0.9, 0), Options.colour("Hole ESP", 0xFF55FF55)));
                }
            }
        }
    }

    private static boolean safe(Minecraft mc, BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        return state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK);
    }

    private static boolean inRange(Minecraft mc, BlockEntity be) {
        Visual v = moduleOf(be);
        return v != null && Math.sqrt(mc.player.blockPosition().distSqr(be.getBlockPos())) <= Options.get(v.label, "Range");
    }

    private static Visual moduleOf(BlockEntity be) {
        if (be instanceof EnderChestBlockEntity) return ENDER_ESP;
        if (be instanceof ChestBlockEntity) return CHEST_ESP;
        if (be instanceof ShulkerBoxBlockEntity) return SHULKER_ESP;
        if (be instanceof BarrelBlockEntity) return BARREL_ESP;
        if (be instanceof HopperBlockEntity) return HOPPER_ESP;
        if (be instanceof AbstractFurnaceBlockEntity) return FURNACE_ESP;
        if (be instanceof SpawnerBlockEntity) return SPAWNER_ESP;
        return null;
    }

    private static int colourOf(Entity e) {
        Visual v = e instanceof Player ? PLAYER_ESP : e instanceof Enemy ? MOB_ESP : e instanceof Animal ? ANIMAL_ESP
                : e instanceof ItemEntity ? ITEM_ESP : e instanceof EndCrystal ? CRYSTAL_ESP : null;
        if (v == null || !v.on || Minecraft.getInstance().player.distanceTo(e) > Options.get(v.label, "Range")) return 0;
        return Options.colour(v.label, switch (v) {
            case PLAYER_ESP -> 0xFFFF4466;
            case MOB_ESP -> 0xFFFF8833;
            case ANIMAL_ESP -> 0xFF66FF66;
            case ITEM_ESP -> 0xFF55DDFF;
            default -> 0xFFDD66FF;
        });
    }

    /** Screen position of a world point, or null when it is behind the camera. */
    private static float[] project(Minecraft mc, GuiGraphics g, Vec3 point) {
        Camera camera = mc.gameRenderer.getMainCamera();
        Vector3f rel = point.subtract(camera.getPosition()).toVector3f();
        float depth = rel.dot(camera.getLookVector());
        if (depth < 0.1f) return null;
        double fov = mc.options.fov().get() * mc.player.getFieldOfViewModifier(
                mc.options.getCameraType().isFirstPerson(), mc.options.fovEffectScale().get().floatValue());
        double focal = g.guiHeight() / 2.0 / Math.tan(Math.toRadians(fov) / 2);
        return new float[]{(float) (g.guiWidth() / 2.0 - rel.dot(camera.getLeftVector()) / depth * focal),
                (float) (g.guiHeight() / 2.0 - rel.dot(camera.getUpVector()) / depth * focal)};
    }

    private static void box(Minecraft mc, GuiGraphics g, AABB box, int colour, String name) {
        float left = 1e9f, top = 1e9f, right = -1e9f, bottom = -1e9f;
        for (int i = 0; i < 8; i++) {
            float[] p = project(mc, g, new Vec3((i & 1) == 0 ? box.minX : box.maxX,
                    (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ));
            if (p == null) return;
            left = Math.min(left, p[0]);
            right = Math.max(right, p[0]);
            top = Math.min(top, p[1]);
            bottom = Math.max(bottom, p[1]);
        }
        if (right < 0 || bottom < 0 || left > g.guiWidth() || top > g.guiHeight()) return;
        int x = (int) left, y = (int) top, w = Math.max(2, (int) (right - left)), h = Math.max(2, (int) (bottom - top));
        g.fill(x, y, x + w, y + h, colour & 0x22FFFFFF);
        g.renderOutline(x, y, w, h, colour);
        if (name != null) g.drawCenteredString(mc.font, name, x + w / 2, y - 10, 0xFFFFFFFF);
        if (TRACERS.on) {
            float fromX = g.guiWidth() / 2f, fromY = g.guiHeight() / 2f;
            float dx = x + w / 2f - fromX, dy = y + h / 2f - fromY;
            int thick = (int) Options.get("Tracers", "Thickness");
            int steps = (int) Math.min(600, Math.max(Math.abs(dx), Math.abs(dy)));
            for (int i = 0; i < steps; i += 2) {
                int px = (int) (fromX + dx * i / steps), py = (int) (fromY + dy * i / steps);
                g.fill(px, py, px + thick, py + thick, colour);
            }
        }
    }

    static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || !Gate.allowed(mc)) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        for (Mark mark : blocks) box(mc, g, mark.box, mark.colour, null);
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player) continue;
            int colour = colourOf(e);
            boolean tag = NAMETAGS.on && e instanceof LivingEntity && mc.player.distanceTo(e) < Options.get("Nametags", "Range");
            if (colour == 0 && !tag) continue;
            AABB box = e.getBoundingBox().move(e.getPosition(partial).subtract(e.position()));
            String name = tag ? String.format("%s %.0f", e.getName().getString(), ((LivingEntity) e).getHealth()) : null;
            box(mc, g, box, colour == 0 ? 0x00FFFFFF : colour, name);
        }
        int y = g.guiHeight() / 2 - 30;
        for (String base : bases) {
            g.drawString(mc.font, base, 4, y, Options.colour("Base Finder", 0xFFFFCC55));
            y += 10;
        }
        if (TARGET_HUD.on && mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity t) {
            int x = g.guiWidth() / 2 + 12, ty = g.guiHeight() / 2 + 12;
            g.fill(x, ty, x + 110, ty + 28, 0xD00B0B14);
            g.drawString(mc.font, t.getName().getString(), x + 5, ty + 5, 0xFFFFFFFF);
            g.fill(x + 5, ty + 18, x + 105, ty + 22, 0xFF333344);
            g.fill(x + 5, ty + 18, x + 5 + (int) (100 * Math.min(1, t.getHealth() / t.getMaxHealth())), ty + 22,
                    Options.colour("Target HUD", ClickGui.ACCENTS[Config.accent]));
        }
        if (MODULE_LIST.on) {
            int ly = 4 + 10 * MyClient.Module.values().length;
            for (Cheat c : Cheat.values()) {
                if (c.on && ly < g.guiHeight() - 40) {
                    g.drawString(mc.font, c.label, 4, ly, Options.colour("Module List", ClickGui.ACCENTS[Config.accent]));
                    ly += 10;
                }
            }
        }
    }
}
