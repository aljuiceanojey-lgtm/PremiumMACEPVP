package dev.macebot;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

public class PvpAssist {

    public static InputUtil.Key pearlKey = null;
    public static InputUtil.Key stunKey = null;
    public static InputUtil.Key swapKey = null;
    public static InputUtil.Key autoKey = null;
    public static InputUtil.Key aimKey = null;

    public static boolean stunSlam = false;
    public static boolean swapMace = false;
    public static boolean swapReturn = true;
    public static boolean autoMace = false;
    public static boolean autoAlways = true;
    public static boolean aimbot = false;
    public static int pearlGap = 2;
    public static String status = "READY";

    private static boolean registered = false;
    private static boolean pearlWasDown, stunWasDown, swapWasDown, autoWasDown, aimWasDown;

    private static boolean ownAttack = false;
    private static int slamCooldown = 0;
    private static int hitCooldown = 0;
    private static int returnSlot = -1;
    private static int returnTimer = 0;

    // Aimbot is armed only by a launch
    private static boolean armed = false;
    private static boolean leftGround = false;
    private static int armedTicks = 0;
    private static LivingEntity aimTarget = null;
    private static Vec3d lastTargetPos = null;
    private static Vec3d targetMotion = Vec3d.ZERO;

    // 0 idle, 1 stabilize, 2 aim wind, 3 restore view
    private static int pearlStage = 0;
    private static int timer = 0;
    private static float oldPitch = 0.0F;
    private static int oldSlot = 0;
    private static final Set<Integer> oldPearls = new HashSet<>();

    public static void init() {
        if (registered) return;
        registered = true;
        ClientTickEvents.START_CLIENT_TICK.register(PvpAssist::tick);

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (world.isClient() && player == mc.player) {
                onAttack(mc.player, entity);
            }
            return ActionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            // Wind Charge thrown steeply down, or steeply up (pearl launch)
            if (world.isClient() && player == mc.player
                    && player.getStackInHand(hand).isOf(Items.WIND_CHARGE)
                    && Math.abs(player.getPitch()) >= 55.0F) {
                armed = true;
                leftGround = false;
                armedTicks = 0;
            }
            return ActionResult.PASS;
        });
    }

    public static String keyName(InputUtil.Key key) {
        return key == null ? "None" : key.getLocalizedText().getString();
    }

    // Manual click: tell the server about the mace BEFORE the hit packet
    private static void onAttack(ClientPlayerEntity p, Entity entity) {
        if (!swapMace || ownAttack || !(entity instanceof LivingEntity living)) return;

        int mace = find(p, stack -> stack.isOf(Items.MACE));
        if (mace == -1) return;
        if (living.isBlocking() && isAxe(p.getMainHandStack())) return;
        if (p.getInventory().getSelectedSlot() == mace) return;

        equip(p, mace, 3);
        p.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(mace));
    }

    private static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.interactionManager == null) {
            pearlStage = 0;
            returnSlot = -1;
            disarm();
            return;
        }

        boolean pearlDown = isDown(mc, pearlKey);
        boolean stunDown = isDown(mc, stunKey);
        boolean swapDown = isDown(mc, swapKey);
        boolean autoDown = isDown(mc, autoKey);
        boolean aimDown = isDown(mc, aimKey);

        if (mc.currentScreen == null) {
            if (returnTimer > 0 && --returnTimer == 0) {
                if (swapReturn && returnSlot != -1) p.getInventory().setSelectedSlot(returnSlot);
                returnSlot = -1;
            }

            if (stunDown && !stunWasDown) {
                stunSlam = !stunSlam;
                status = "STUN SLAM " + onOff(stunSlam);
            }
            if (swapDown && !swapWasDown) {
                swapMace = !swapMace;
                status = "SWAP MACE " + onOff(swapMace);
            }
            if (autoDown && !autoWasDown) {
                autoMace = !autoMace;
                status = "AUTO MACE " + onOff(autoMace);
            }
            if (aimDown && !aimWasDown) {
                aimbot = !aimbot;
                status = "AIMBOT " + onOff(aimbot);
            }
            if (pearlDown && !pearlWasDown && pearlStage == 0) {
                startPearl(p);
            }

            if (slamCooldown > 0) slamCooldown--;
            if (hitCooldown > 0) hitCooldown--;
            updateArmed(p);

            if (pearlStage != 0) {
                tickPearl(mc, p);
            } else if (!MaceBotClient.SETTINGS.enabled) {
                if (aimbot && armed && !p.isOnGround()) {
                    tickAim(mc, p);
                } else {
                    aimTarget = null;
                }
                if (swapMace) preSwap(mc, p);
                if (stunSlam) tickStun(mc, p);
                if (autoMace) tickAutoMace(mc, p);
            }
        } else {
            pearlStage = 0;
        }

        pearlWasDown = pearlDown;
        stunWasDown = stunDown;
        swapWasDown = swapDown;
        autoWasDown = autoDown;
        aimWasDown = aimDown;
    }

    // ---------------- aimbot prediction ----------------

    private static void updateArmed(ClientPlayerEntity p) {
        if (!armed) return;
        armedTicks++;
        if (!p.isOnGround()) {
            leftGround = true;
        } else if (leftGround || armedTicks > 60) {
            disarm();
        }
    }

    private static void disarm() {
        armed = false;
        leftGround = false;
        armedTicks = 0;
        aimTarget = null;
    }

    private static void tickAim(MinecraftClient mc, ClientPlayerEntity p) {
        if (aimTarget == null || !valid(mc, p, aimTarget)) {
            aimTarget = null;
            double best = Double.MAX_VALUE;
            for (Entity e : mc.world.getEntities()) {
                if (e instanceof LivingEntity living && valid(mc, p, living) && p.canSee(living)) {
                    double d = living.squaredDistanceTo(p);
                    if (d < best) {
                        best = d;
                        aimTarget = living;
                    }
                }
            }
            lastTargetPos = null;
            targetMotion = Vec3d.ZERO;
        }
        if (aimTarget == null) return;

        Vec3d pos = new Vec3d(aimTarget.getX(), aimTarget.getY(), aimTarget.getZ());
        if (lastTargetPos != null) {
            targetMotion = targetMotion.multiply(0.4).add(pos.subtract(lastTargetPos).multiply(0.6));
        }
        lastTargetPos = pos;

        Vec3d eye = p.getEyePos();
        double lead = MathHelper.clamp(eye.distanceTo(pos) / Math.max(0.6, p.getVelocity().length()), 0.0, 12.0);

        double dx = pos.x + targetMotion.x * lead - eye.x;
        double dy = pos.y + aimTarget.getHeight() * 0.6 - eye.y;
        double dz = pos.z + targetMotion.z * lead - eye.z;
        double h = Math.hypot(dx, dz);

        p.setYaw((float) (MathHelper.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F);
        p.setPitch((float) (-(MathHelper.atan2(dy, h) * (180.0 / Math.PI))));
        status = "AIM " + (int) h + "m";
    }

    // ---------------- mace ----------------

    private static boolean falling(ClientPlayerEntity p) {
        return !p.isOnGround() && !p.isGliding() && p.getVelocity().y < 0 && p.fallDistance > 1.5F;
    }

    private static boolean inReach(ClientPlayerEntity p, LivingEntity t, double extra) {
        double reach = p.getEntityInteractionRange() + extra;
        return t.getBoundingBox().squaredMagnitude(p.getEyePos()) <= reach * reach && p.canSee(t);
    }

    private static LivingEntity pickTarget(MinecraftClient mc, ClientPlayerEntity p, double extra) {
        if (aimTarget != null && valid(mc, p, aimTarget) && inReach(p, aimTarget, extra)) {
            return aimTarget;
        }
        if (mc.targetedEntity instanceof LivingEntity t && valid(mc, p, t) && inReach(p, t, extra)) {
            return t;
        }
        return null;
    }

    // Hold the mace just before you get in reach
    private static void preSwap(MinecraftClient mc, ClientPlayerEntity p) {
        if (!falling(p)) return;
        LivingEntity t = pickTarget(mc, p, 2.0);
        if (t == null || t.isBlocking()) return;
        int mace = find(p, stack -> stack.isOf(Items.MACE));
        if (mace != -1) equip(p, mace, 4);
    }

    private static void tickAutoMace(MinecraftClient mc, ClientPlayerEntity p) {
        if (hitCooldown > 0 || p.isUsingItem()) return;

        boolean smash = falling(p);
        if (!smash) {
            if (!autoAlways) return;
            // Do not waste the hit while still rising
            if (!p.isOnGround()) return;
            if (p.getAttackCooldownProgress(0.5F) < 1.0F) return;
        }

        LivingEntity t = pickTarget(mc, p, 0.0);
        if (t == null || (t.isBlocking() && stunSlam)) return;

        int mace = find(p, stack -> stack.isOf(Items.MACE));
        if (mace == -1) {
            status = "NO MACE";
            return;
        }

        // Ground hits wait for the mace to charge after swapping
        if (!smash && p.getInventory().getSelectedSlot() != mace) {
            equip(p, mace, 40);
            return;
        }

        equip(p, mace, 3);
        attack(mc, p, t);
        hitCooldown = 10;
        status = smash ? "AUTO SMASH" : "AUTO HIT";
    }

    private static void tickStun(MinecraftClient mc, ClientPlayerEntity p) {
        if (slamCooldown > 0 || !falling(p)) return;
        LivingEntity target = pickTarget(mc, p, 0.0);
        if (target == null || !target.isBlocking()) return;

        int axe = find(p, PvpAssist::isAxe);
        int mace = find(p, stack -> stack.isOf(Items.MACE));
        if (axe == -1 || mace == -1) {
            status = "NEED AXE + MACE";
            return;
        }

        equip(p, axe, 3);
        attack(mc, p, target);
        equip(p, mace, 3);
        attack(mc, p, target);

        slamCooldown = 10;
        hitCooldown = 10;
        status = "STUN SLAM";
    }

    private static void attack(MinecraftClient mc, ClientPlayerEntity p, LivingEntity t) {
        ownAttack = true;
        mc.interactionManager.attackEntity(p, t);
        p.swingHand(Hand.MAIN_HAND);
        ownAttack = false;
    }

    private static void equip(ClientPlayerEntity p, int slot, int ticks) {
        int current = p.getInventory().getSelectedSlot();
        if (returnSlot == -1 && current != slot) returnSlot = current;
        p.getInventory().setSelectedSlot(slot);
        returnTimer = ticks;
    }

    // ---------------- pearl assist ----------------

    private static void startPearl(ClientPlayerEntity p) {
        if (MaceBotClient.SETTINGS.enabled) {
            status = "STOP COMBAT BOT FIRST";
            return;
        }
        int pearl = find(p, stack -> stack.isOf(Items.ENDER_PEARL));
        int wind = find(p, stack -> stack.isOf(Items.WIND_CHARGE));
        if (pearl == -1 || wind == -1) {
            status = "NEED PEARL + WIND";
            return;
        }
        if (p.getItemCooldownManager().isCoolingDown(p.getInventory().getStack(pearl))
                || p.getItemCooldownManager().isCoolingDown(p.getInventory().getStack(wind))) {
            status = "ITEM COOLDOWN";
            return;
        }
        oldPitch = p.getPitch();
        oldSlot = p.getInventory().getSelectedSlot();
        returnSlot = -1;
        returnTimer = 0;
        pearlStage = 1;
        timer = 0;
        status = "PEARL ASSIST";
    }

    private static void tickPearl(MinecraftClient mc, ClientPlayerEntity p) {
        timer++;

        if (pearlStage == 1) {
            stopMoving(mc);
            p.setPitch(-90.0F);
            double speed = Math.hypot(p.getVelocity().x, p.getVelocity().z);
            if (timer >= 2 && (speed < 0.01 || timer >= 12)) {
                int slot = find(p, stack -> stack.isOf(Items.ENDER_PEARL));
                if (slot == -1) {
                    finishPearl(p, "NO PEARL");
                    return;
                }
                oldPearls.clear();
                for (Entity e : mc.world.getEntities()) {
                    if (e instanceof EnderPearlEntity) oldPearls.add(e.getId());
                }
                p.getInventory().setSelectedSlot(slot);
                mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
                p.swingHand(Hand.MAIN_HAND);
                pearlStage = 2;
                timer = 0;
            }
            return;
        }

        if (pearlStage == 2) {
            stopMoving(mc);
            if (timer < pearlGap) return;

            EnderPearlEntity pearl = findNewPearl(mc, p);
            if (pearl == null && timer < pearlGap + 4) return;

            int slot = find(p, stack -> stack.isOf(Items.WIND_CHARGE));
            if (slot == -1) {
                finishPearl(p, "NO WIND");
                return;
            }
            if (pearl != null) {
                aimAtPearl(p, pearl);
            } else {
                p.setPitch(-90.0F);
            }
            p.getInventory().setSelectedSlot(slot);
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            p.swingHand(Hand.MAIN_HAND);
            pearlStage = 3;
            timer = 0;
            return;
        }

        if (timer >= 4) {
            finishPearl(p, "PEARL THROWN");
        }
    }

    private static void finishPearl(ClientPlayerEntity p, String message) {
        p.setPitch(oldPitch);
        p.getInventory().setSelectedSlot(oldSlot);
        pearlStage = 0;
        status = message;
    }

    private static EnderPearlEntity findNewPearl(MinecraftClient mc, ClientPlayerEntity p) {
        EnderPearlEntity best = null;
        double bestDist = 144.0;
        for (Entity e : mc.world.getEntities()) {
            if (e instanceof EnderPearlEntity pearl && !oldPearls.contains(e.getId())) {
                double d = pearl.squaredDistanceTo(p.getEyePos());
                if (d < bestDist) {
                    bestDist = d;
                    best = pearl;
                }
            }
        }
        return best;
    }

    private static void aimAtPearl(ClientPlayerEntity p, EnderPearlEntity pearl) {
        Vec3d eye = p.getEyePos();
        Vec3d pos = new Vec3d(pearl.getX(), pearl.getY(), pearl.getZ());
        Vec3d vel = pearl.getVelocity();

        for (int t = 1; t <= 20; t++) {
            pos = pos.add(vel);
            vel = vel.multiply(0.99).add(0.0, -0.03, 0.0);
            if (pos.distanceTo(eye) <= 1.5 * t) break;
        }

        double dx = pos.x - eye.x;
        double dy = pos.y - eye.y;
        double dz = pos.z - eye.z;
        double h = Math.hypot(dx, dz);
        if (h > 0.05) {
            p.setYaw((float) (MathHelper.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F);
        }
        float pitch = (float) (-(MathHelper.atan2(dy, h) * (180.0 / Math.PI)));
        p.setPitch(MathHelper.clamp(pitch, -90.0F, -60.0F));
    }

    // ---------------- helpers ----------------

    private static boolean valid(MinecraftClient mc, ClientPlayerEntity p, LivingEntity e) {
        BotSettings s = MaceBotClient.SETTINGS;
        if (e == p || !e.isAlive() || e.isRemoved()) return false;
        if (mc.world.getEntityById(e.getId()) != e) return false;
        if (e.distanceTo(p) > s.detectionRange) return false;
        if (e instanceof PlayerEntity player) {
            return !player.isSpectator() && !player.isCreative()
                    && s.targetMode != BotSettings.TargetMode.MOBS;
        }
        return e instanceof MobEntity && s.targetMode != BotSettings.TargetMode.PLAYERS;
    }

    private static void stopMoving(MinecraftClient mc) {
        KeyBinding[] keys = {
                mc.options.forwardKey, mc.options.backKey, mc.options.leftKey,
                mc.options.rightKey, mc.options.jumpKey, mc.options.sprintKey
        };
        for (KeyBinding key : keys) {
            KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(key), false);
        }
    }

    private static boolean isDown(MinecraftClient mc, InputUtil.Key key) {
        if (key == null) return false;
        if (key.getCategory() == InputUtil.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key.getCode()) == GLFW.GLFW_PRESS;
        }
        return InputUtil.isKeyPressed(mc.getWindow(), key.getCode());
    }

    private static boolean isAxe(ItemStack stack) {
        return !stack.isEmpty() && Registries.ITEM.getId(stack.getItem()).getPath().endsWith("_axe");
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    private static int find(ClientPlayerEntity p, Predicate<ItemStack> pred) {
        for (int i = 0; i < 9; i++) {
            if (pred.test(p.getInventory().getStack(i))) return i;
        }
        return -1;
    }
}
