package dev.myclient;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/** Extra combat and movement modules. They only run in a world you host (solo or LAN). */
enum Cheat {
    AIM_ASSIST("Aim Assist", "Combat", "Gently turns you toward a target in view"),
    AUTO_TOTEM("Auto Totem", "Combat", "Keeps a totem in your offhand"),
    AUTO_GAP("Auto Gap", "Combat", "Eats a hotbar golden apple at low health"),
    AUTO_WEAPON("Auto Weapon", "Combat", "Picks a sword or axe when aiming at a target"),
    AUTO_PEARL("Auto Pearl", "Combat", "Throws a pearl where you look, then turns off"),
    AUTO_BOW("Auto Bow", "Combat", "Releases the bow when fully drawn"),
    CRYSTAL_AURA("Crystal Aura", "Combat", "Places and hits crystals on obsidian near targets"),
    ANCHOR_AURA("Anchor Aura", "Combat", "Places, charges and pops anchors near targets"),

    AUTO_WEB("Auto Web", "Combat", "Webs the nearest target"),
    SURROUND("Surround", "Combat", "Puts obsidian around your feet"),
    SELF_TRAP("Self Trap", "Combat", "Puts obsidian above your head"),
    AUTO_XP("Auto XP", "Combat", "Throws XP bottles from your hotbar"),
    AUTO_ARMOR("Auto Armor", "Player", "Fills empty armor slots"),
    AUTO_EAT("Auto Eat", "Player", "Eats hotbar food when hungry"),
    AUTO_TOOL("Auto Tool", "Player", "Picks the fastest tool while mining"),
    SCAFFOLD("Scaffold", "Player", "Sneaks and places blocks under your feet"),

    SPEED("Speed", "Movement", "Move faster on the ground"),
    HIGH_JUMP("High Jump", "Movement", "Jump higher"),
    LONG_JUMP("Long Jump", "Movement", "Sprint jumps go further"),
    AIR_JUMP("Air Jump", "Movement", "Jump again in mid air"),
    BUNNY_HOP("Bunny Hop", "Movement", "Keeps jumping while you move"),
    PARKOUR("Parkour", "Movement", "Jumps at block edges"),
    STEP("Step", "Movement", "Walk up full blocks"),
    SPIDER("Spider", "Movement", "Climb walls"),
    FAST_LADDER("Fast Ladder", "Movement", "Climb ladders faster"),
    GLIDE("Glide", "Movement", "Fall slowly"),
    FAST_FALL("Fast Fall", "Movement", "Fall quickly"),
    JESUS("Water Float", "Movement", "Rise to the water surface"),
    FAST_SWIM("Fast Swim", "Movement", "Swim faster"),
    AUTO_SWIM("Auto Swim", "Movement", "Sprint swims in water"),
    AUTO_WALK("Auto Walk", "Movement", "Holds forward for you"),
    ANTI_VOID("Anti Void", "Movement", "Lifts you if you fall into the void");

    final String label;
    final String category;
    final String description;
    boolean on;
    private boolean wasOn;

    Cheat(String label, String category, String description) {
        this.label = label;
        this.category = category;
        this.description = description;
    }

    private static int ticks;
    private static boolean jumpWasDown;
    private static int slotBeforeGap = -1;

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;
        boolean hosting = Gate.allowed(mc);
        for (Cheat c : values()) {
            if (!hosting) c.on = false;
            if (c.wasOn && !c.on) c.disable(mc);
            c.wasOn = c.on;
        }
        if (!hosting) return;
        ticks++;
        move(mc);
        if (mc.screen == null && !mc.player.isSpectator()) utility(mc);
        if (mc.screen == null && !mc.player.isSpectator()) combat(mc);
        jumpWasDown = mc.options.keyJump.isDown();
    }

    private void disable(Minecraft mc) {
        if (this == STEP) setStep(mc, 0.6);
        if (this == SCAFFOLD) mc.options.keyShift.setDown(false);
        if (this == AUTO_WALK) mc.options.keyUp.setDown(false);
        if (this == AUTO_GAP) stopEating(mc);
        if (this == AUTO_EAT && eating) {
            mc.options.keyUse.setDown(false);
            eating = false;
        }
    }

    private static void setStep(Minecraft mc, double height) {
        var attribute = mc.player.getAttribute(Attributes.STEP_HEIGHT);
        if (attribute != null) attribute.setBaseValue(height);
    }

    private static void move(Minecraft mc) {
        var p = mc.player;
        boolean forward = mc.options.keyUp.isDown();
        boolean jump = mc.options.keyJump.isDown();
        boolean flying = p.getAbilities().flying;
        if (STEP.on) setStep(mc, Options.get("Step", "Height"));
        if (AUTO_WALK.on && mc.screen == null) mc.options.keyUp.setDown(true);
        if (flying || p.isPassenger()) return;

        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 v = p.getDeltaMovement();
        if (SPEED.on && forward && p.onGround()) v = new Vec3(look.x * Options.get("Speed", "Speed"), v.y, look.z * Options.get("Speed", "Speed"));
        if (BUNNY_HOP.on && forward && p.onGround() && !jump) {
            p.jumpFromGround();
            v = p.getDeltaMovement();
        }
        if (PARKOUR.on && forward && p.onGround() && !jump && !p.isShiftKeyDown()
                && mc.level.noCollision(p, p.getBoundingBox().move(0, -0.5, 0).inflate(-0.001, 0, -0.001))) {
            p.jumpFromGround();
            v = p.getDeltaMovement();
        }
        boolean pressed = jump && !jumpWasDown;
        if (HIGH_JUMP.on && jump && p.onGround()) v = new Vec3(v.x, Options.get("High Jump", "Power"), v.z);
        if (LONG_JUMP.on && pressed && p.onGround() && forward) {
            v = new Vec3(look.x * Options.get("Long Jump", "Power"), Math.max(v.y, 0.42), look.z * Options.get("Long Jump", "Power"));
        }
        if (AIR_JUMP.on && pressed && !p.onGround() && !p.isInWater()) v = new Vec3(v.x, Options.get("Air Jump", "Power"), v.z);
        if (SPIDER.on && p.horizontalCollision) v = new Vec3(v.x, Options.get("Spider", "Speed"), v.z);
        if (FAST_LADDER.on && p.onClimbable() && (p.horizontalCollision || jump)) v = new Vec3(v.x, Options.get("Fast Ladder", "Speed"), v.z);
        if (GLIDE.on && !p.onGround() && !p.isInWater() && v.y < -Options.get("Glide", "Fall speed")) v = new Vec3(v.x, -Options.get("Glide", "Fall speed"), v.z);
        if (FAST_FALL.on && !GLIDE.on && !p.onGround() && !p.isInWater() && v.y < 0 && v.y > -1.5) {
            v = v.add(0, -Options.get("Fast Fall", "Pull"), 0);
        }
        if (p.isInWater()) {
            if (JESUS.on && !p.isShiftKeyDown()) v = new Vec3(v.x, Options.get("Water Float", "Rise speed"), v.z);
            if (AUTO_SWIM.on && forward) p.setSprinting(true);
            if (FAST_SWIM.on && forward) v = new Vec3(look.x * Options.get("Fast Swim", "Speed"), v.y, look.z * Options.get("Fast Swim", "Speed"));
        }
        if (ANTI_VOID.on && p.getY() < mc.level.getMinY()) v = new Vec3(v.x, Options.get("Anti Void", "Power"), v.z);
        p.setDeltaMovement(v);
    }

    private static boolean isTarget(Minecraft mc, Entity e) {
        return e != mc.player && e instanceof LivingEntity living && living.isAlive() && !e.isSpectator()
                && !(e instanceof ArmorStand);
    }

    private static LivingEntity nearest(Minecraft mc, double range) {
        LivingEntity best = null;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (isTarget(mc, e) && mc.player.distanceTo(e) <= range) {
                best = (LivingEntity) e;
                range = mc.player.distanceTo(e);
            }
        }
        return best;
    }

    private static int hotbar(Minecraft mc, Predicate<ItemStack> wanted) {
        for (int i = 0; i < 9; i++) if (wanted.test(mc.player.getInventory().getItem(i))) return i;
        return -1;
    }

    private static int hotbar(Minecraft mc, Item item) {
        return hotbar(mc, stack -> stack.is(item));
    }

    private static void select(Minecraft mc, int slot) {
        mc.player.getInventory().selected = slot;
    }

    private static void use(Minecraft mc, int slot, BlockPos pos, Direction side) {
        select(mc, slot);
        Vec3 hit = Vec3.atCenterOf(pos).add(side.getStepX() * 0.5, side.getStepY() * 0.5, side.getStepZ() * 0.5);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, side, pos, false));
    }

    private static void stopEating(Minecraft mc) {
        if (slotBeforeGap < 0) return;
        mc.options.keyUse.setDown(false);
        select(mc, slotBeforeGap);
        slotBeforeGap = -1;
    }

    private static boolean eating;

    private static boolean due(Cheat c) {
        return c.on && ticks % (int) Options.get(c.label, "Delay ticks") == 0;
    }

    private static void place(Minecraft mc, Item item, BlockPos pos) {
        int slot = hotbar(mc, item);
        if (slot >= 0) place(mc, slot, pos);
    }

    private static void place(Minecraft mc, int slot, BlockPos pos) {
        if (!mc.level.getBlockState(pos).canBeReplaced()) return;
        for (Direction side : Direction.values()) {
            BlockPos neighbour = pos.relative(side);
            if (mc.level.getBlockState(neighbour).canBeReplaced()) continue;
            int old = mc.player.getInventory().selected;
            use(mc, slot, neighbour, side.getOpposite());
            select(mc, old);
            return;
        }
    }

    private static void utility(Minecraft mc) {
        var p = mc.player;
        if (SCAFFOLD.on) {
            mc.options.keyShift.setDown(Options.is("Scaffold", "Sneak"));
            int slot = hotbar(mc, s -> s.getItem() instanceof BlockItem);
            if (slot >= 0) place(mc, slot, BlockPos.containing(p.getX(), p.getY() - 0.5, p.getZ()));
        }
        if (AUTO_TOOL.on && mc.options.keyAttack.isDown() && mc.hitResult instanceof BlockHitResult hit) {
            BlockState state = mc.level.getBlockState(hit.getBlockPos());
            int best = p.getInventory().selected;
            for (int i = 0; i < 9; i++) {
                if (p.getInventory().getItem(i).getDestroySpeed(state)
                        > p.getInventory().getItem(best).getDestroySpeed(state)) best = i;
            }
            select(mc, best);
        }
        if (AUTO_EAT.on) {
            int food = hotbar(mc, s -> s.has(DataComponents.FOOD) && !s.is(Items.GOLDEN_APPLE));
            boolean hungry = p.getFoodData().getFoodLevel() <= Options.get("Auto Eat", "Food below") && food >= 0;
            if (hungry) {
                select(mc, food);
                mc.options.keyUse.setDown(true);
                eating = true;
            } else if (eating) {
                mc.options.keyUse.setDown(false);
                eating = false;
            }
        }
        if (p.isUsingItem()) return;
        BlockPos feet = p.blockPosition();
        if (due(SURROUND) && p.onGround()) {
            for (Direction side : Direction.Plane.HORIZONTAL) place(mc, Items.OBSIDIAN, feet.relative(side));
        }
        if (due(SELF_TRAP)) place(mc, Items.OBSIDIAN, feet.above(2));
        LivingEntity target = due(AUTO_WEB) ? nearest(mc, Options.get("Auto Web", "Range")) : null;
        if (target != null) place(mc, Items.COBWEB, target.blockPosition());
        if (due(AUTO_XP)) {
            int bottle = hotbar(mc, Items.EXPERIENCE_BOTTLE);
            if (bottle >= 0) {
                int old = p.getInventory().selected;
                select(mc, bottle);
                mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
                select(mc, old);
            }
        }
        if (due(AUTO_ARMOR) && p.containerMenu == p.inventoryMenu) {
            for (int i = 0; i < 36; i++) {
                var worn = p.getInventory().getItem(i).get(DataComponents.EQUIPPABLE);
                if (worn == null || worn.slot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR
                        || !p.getItemBySlot(worn.slot()).isEmpty()) continue;
                mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, i < 9 ? i + 36 : i, 0,
                        ClickType.QUICK_MOVE, p);
                break;
            }
        }
    }

    private static void combat(Minecraft mc) {
        var p = mc.player;
        if (AIM_ASSIST.on) aim(mc);
        if (AUTO_TOTEM.on && p.getHealth() <= Options.get("Auto Totem", "Health below") && !p.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && p.containerMenu == p.inventoryMenu) {
            for (int i = 0; i < 36; i++) {
                if (!p.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) continue;
                // Inventory menu numbers the hotbar 36-44; button 40 swaps with the offhand
                mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, i < 9 ? i + 36 : i, 40,
                        ClickType.SWAP, p);
                break;
            }
        }
        if (AUTO_GAP.on) {
            int gap = hotbar(mc, Items.GOLDEN_APPLE);
            if (p.getHealth() <= Options.get("Auto Gap", "Health below") && gap >= 0 && slotBeforeGap < 0) slotBeforeGap = p.getInventory().selected;
            if (slotBeforeGap >= 0) {
                if (p.getHealth() > Options.get("Auto Gap", "Health below") + 4 || gap < 0) {
                    stopEating(mc);
                } else {
                    select(mc, gap);
                    mc.options.keyUse.setDown(true);
                    return;
                }
            }
        }
        if (AUTO_PEARL.on) {
            int pearl = hotbar(mc, Items.ENDER_PEARL);
            if (pearl >= 0) {
                int old = p.getInventory().selected;
                select(mc, pearl);
                mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
                select(mc, old);
            }
            AUTO_PEARL.on = false;
        }
        if (AUTO_BOW.on && p.isUsingItem() && p.getUseItem().is(Items.BOW) && p.getTicksUsingItem() >= Options.get("Auto Bow", "Draw ticks")) {
            mc.gameMode.releaseUsingItem(p);
        }
        if (AUTO_WEAPON.on && mc.hitResult instanceof EntityHitResult hit && isTarget(mc, hit.getEntity())) {
            boolean axe = Options.is("Auto Weapon", "Prefer axe");
            int weapon = hotbar(mc, s -> axe ? s.getItem() instanceof AxeItem : s.getItem() instanceof SwordItem);
            if (weapon < 0) weapon = hotbar(mc, s -> s.getItem() instanceof SwordItem || s.getItem() instanceof AxeItem);
            if (weapon >= 0) select(mc, weapon);
        }
        if (p.isUsingItem()) return;
        int old = p.getInventory().selected;
        if (due(CRYSTAL_AURA)) {
            LivingEntity target = nearest(mc, Options.get("Crystal Aura", "Range"));
            if (target != null) crystal(mc, target);
        }
        if (due(ANCHOR_AURA) && !mc.level.dimensionType().respawnAnchorWorks()) {
            LivingEntity target = nearest(mc, Options.get("Anchor Aura", "Range"));
            if (target != null) anchor(mc, target);
        }
        select(mc, old);
    }

    /** Turns part of the way each tick toward the nearest visible target within 60 degrees. */
    private static void aim(Minecraft mc) {
        var p = mc.player;
        Vec3 eyes = p.getEyePosition();
        float bestYaw = 0, bestPitch = 0;
        double best = Options.get("Aim Assist", "Range");
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!isTarget(mc, e) || p.distanceTo(e) > best || !p.hasLineOfSight(e)) continue;
            Vec3 to = e.getBoundingBox().getCenter().subtract(eyes);
            float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90 - p.getYRot());
            if (Math.abs(yaw) > Options.get("Aim Assist", "Angle")) continue;
            bestYaw = yaw;
            bestPitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))) - p.getXRot();
            best = p.distanceTo(e);
        }
        float strength = (float) Options.get("Aim Assist", "Strength");
        p.setYRot(p.getYRot() + bestYaw * strength);
        p.setXRot(p.getXRot() + bestPitch * strength);
    }

    private static void crystal(Minecraft mc, LivingEntity target) {
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof EndCrystal && e.distanceTo(target) < 6 && mc.player.distanceTo(e) < 4.5) {
                mc.gameMode.attack(mc.player, e);
                mc.player.swing(InteractionHand.MAIN_HAND);
                return;
            }
        }
        int slot = hotbar(mc, Items.END_CRYSTAL);
        if (slot < 0) return;
        BlockPos pos = find(mc, target, spot -> {
            BlockState base = mc.level.getBlockState(spot);
            return (base.is(Blocks.OBSIDIAN) || base.is(Blocks.BEDROCK)) && mc.level.isEmptyBlock(spot.above())
                    && mc.level.getEntities((Entity) null, new AABB(spot.above())).isEmpty();
        });
        if (pos != null) use(mc, slot, pos, Direction.UP);
    }

    private static void anchor(Minecraft mc, LivingEntity target) {
        BlockPos existing = find(mc, target, spot -> mc.level.getBlockState(spot).is(Blocks.RESPAWN_ANCHOR));
        if (existing != null) {
            boolean charged = mc.level.getBlockState(existing).getValue(RespawnAnchorBlock.CHARGE) > 0;
            // Glowstone charges it; any other item sets it off
            int slot = charged ? hotbar(mc, s -> !s.is(Items.GLOWSTONE)) : hotbar(mc, Items.GLOWSTONE);
            if (slot >= 0) use(mc, slot, existing, Direction.UP);
            return;
        }
        int slot = hotbar(mc, Items.RESPAWN_ANCHOR);
        if (slot < 0 || hotbar(mc, Items.GLOWSTONE) < 0) return;
        BlockPos ground = find(mc, target, spot -> !mc.level.getBlockState(spot).canBeReplaced()
                && mc.level.getBlockState(spot.above()).canBeReplaced()
                && mc.level.getEntities((Entity) null, new AABB(spot.above())).isEmpty());
        if (ground != null) use(mc, slot, ground, Direction.UP);
    }

    /** Closest matching block to the target that you can reach and are not standing next to. */
    private static BlockPos find(Minecraft mc, LivingEntity target, Predicate<BlockPos> wanted) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(target.blockPosition().offset(-2, -2, -2),
                target.blockPosition().offset(2, 1, 2))) {
            Vec3 center = Vec3.atCenterOf(pos);
            double distance = target.position().distanceToSqr(center);
            if (distance < bestDistance && mc.player.getEyePosition().distanceTo(center) <= 4.5
                    && mc.player.position().distanceTo(center) > 2.5 && wanted.test(pos)) {
                best = pos.immutable();
                bestDistance = distance;
            }
        }
        return best;
    }
}
