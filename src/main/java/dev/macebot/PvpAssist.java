package dev.macebot;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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

    public static boolean stunSlam = false;
    public static boolean swapMace = false;
    public static boolean swapReturn = true;
    public static int pearlGap = 2;
    public static String status = "READY";

    private static boolean registered = false;
    private static boolean pearlWasDown, stunWasDown, swapWasDown;

    private static boolean slamming = false;
    private static int slamCooldown = 0;
    private static int returnSlot = -1;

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
    }

    public static String keyName(InputUtil.Key key) {
        return key == null ? "None" : key.getLocalizedText().getString();
    }

    // Runs before the attack packet is sent
    private static void onAttack(ClientPlayerEntity p, Entity entity) {
        if (!swapMace || slamming || !(entity instanceof LivingEntity living)) return;

        int mace = find(p, stack -> stack.isOf(Items.MACE));
        int current = p.getInventory().getSelectedSlot();
        if (mace == -1 || mace == current) return;

        // Keep the axe for breaking a raised shield
        if (living.isBlocking() && isAxe(p.getMainHandStack())) return;

        p.getInventory().setSelectedSlot(mace);
        if (swapReturn) returnSlot = current;
    }

    private static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.interactionManager == null) {
            pearlStage = 0;
            returnSlot = -1;
            return;
        }

        boolean pearlDown = isDown(mc, pearlKey);
        boolean stunDown = isDown(mc, stunKey);
        boolean swapDown = isDown(mc, swapKey);

        if (mc.currentScreen == null) {
            if (returnSlot != -1) {
                p.getInventory().setSelectedSlot(returnSlot);
                returnSlot = -1;
            }

            if (stunDown && !stunWasDown) {
                stunSlam = !stunSlam;
                status = "STUN SLAM " + (stunSlam ? "ON" : "OFF");
            }
            if (swapDown && !swapWasDown) {
                swapMace = !swapMace;
                status = "SWAP MACE " + (swapMace ? "ON" : "OFF");
            }
            if (pearlDown && !pearlWasDown && pearlStage == 0) {
                startPearl(p);
            }

            if (slamCooldown > 0) slamCooldown--;

            if (pearlStage != 0) {
                tickPearl(mc, p);
            } else if (stunSlam) {
                tickStun(mc, p);
            }
        } else {
            pearlStage = 0;
        }

        pearlWasDown = pearlDown;
        stunWasDown = stunDown;
        swapWasDown = swapDown;
    }

    private static void tickStun(MinecraftClient mc, ClientPlayerEntity p) {
        if (slamCooldown > 0) return;
        if (!(mc.targetedEntity instanceof LivingEntity target)) return;
        if (!target.isAlive() || !target.isBlocking()) return;
        if (p.isOnGround() || p.isGliding() || p.getVelocity().y >= 0 || p.fallDistance <= 1.5F) return;

        double reach = p.getEntityInteractionRange();
        if (target.getBoundingBox().squaredMagnitude(p.getEyePos()) > reach * reach) return;

        int axe = find(p, PvpAssist::isAxe);
        int mace = find(p, stack -> stack.isOf(Items.MACE));
        if (axe == -1 || mace == -1) {
            status = "NEED AXE + MACE";
            return;
        }

        int before = p.getInventory().getSelectedSlot();
        slamming = true;

        p.getInventory().setSelectedSlot(axe);
        mc.interactionManager.attackEntity(p, target);
        p.swingHand(Hand.MAIN_HAND);

        p.getInventory().setSelectedSlot(mace);
        mc.interactionManager.attackEntity(p, target);
        p.swingHand(Hand.MAIN_HAND);

        slamming = false;
        slamCooldown = 10;
        if (swapReturn && before != mace) returnSlot = before;
        status = "STUN SLAM";
    }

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
            // Wait for the look-up and for sideways drift to stop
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
                aimAt(p, pearl);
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

    // Lead the pearl: find the first tick where a Wind Charge can reach it
    private static void aimAt(ClientPlayerEntity p, EnderPearlEntity pearl) {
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

    private static int find(ClientPlayerEntity p, Predicate<ItemStack> pred) {
        for (int i = 0; i < 9; i++) {
            if (pred.test(p.getInventory().getStack(i))) return i;
        }
        return -1;
    }
}
