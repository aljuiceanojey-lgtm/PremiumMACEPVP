package dev.macebot;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public class CombatManager {

    public enum LaunchMode {
        SINGLE("Single TP"),
        DOUBLE("Double TP");

        public final String displayName;

        LaunchMode(String displayName) {
            this.displayName = displayName;
        }
    }

    private enum State {
        SEARCH,
        PREPARE,
        LAUNCH_READY,
        THROW_PEARL,
        THROW_WIND,
        CHECK_TELEPORT,
        SECOND_READY,
        SPEAR_V2_WIND_DOWN,
        SPEAR_V2_LUNGE,
        SPEAR_V2_SWAP,
        TAKEOFF,
        CLIMB,
        TRACK,
        SPEAR,
        LUNGE,
        GLIDE,
        DIVE,
        STRIKE,
        BURST,
        RISE,
        RECOVER
    }

    private static final double CLOSE = 3.8;
    private static final double MAX_FLIGHT = 320.0;
    private static final int MAX_SPEARS = 16;
    private static final int MAX_SPEAR_V2_LUNGES = 48;
    private static final int MAX_RELAUNCHES = 3;

    public static LaunchMode launchMode = LaunchMode.SINGLE;
    public static boolean projectileTracking = true;
    public static boolean momentumControl = true;
    public static boolean adaptivePrediction = true;
    public static boolean heightAdvantage = true;

    public static int confirmedTeleports = 0;
    public static int failedCombinations = 0;
    public static int lungeAttempts = 0;
    public static int heightRelaunches = 0;

    private static State state = State.SEARCH;
    private static LivingEntity target = null;
    private static int timer = 0;
    private static long lastActionMs = 0L;
    private static int spearCount = 0;
    private static int relaunchCount = 0;
    private static int tpStep = 1;
    private static double preLaunchY = 0.0;
    private static double launchStartY = 0.0;
    private static double prevDist = 999.0;
    private static int fullChargeTicks = 0;
    private static boolean lungeRetried = false;

    private static EnderPearlEntity trackedPearl = null;
    private static double prevPearlX, prevPearlY, prevPearlZ;
    private static boolean hasPrevPearl = false;

    private static double prevTargetX, prevTargetY, prevTargetZ;
    private static double motionX, motionY, motionZ;
    private static double prevMotionX, prevMotionZ;
    private static double accelerationX, accelerationZ;
    private static boolean hasPrevTarget = false;
    private static double predictedX, predictedY, predictedZ;

    private static boolean attackKeyOwned = false;
    private static boolean useKeyOwned = false;
    private static boolean jumpKeyOwned = false;
    private static boolean forwardOwned = false;
    private static boolean backOwned = false;
    private static boolean leftOwned = false;
    private static boolean rightOwned = false;

    public static void cycleLaunchMode() {
        LaunchMode[] values = LaunchMode.values();
        launchMode = values[(launchMode.ordinal() + 1) % values.length];
    }

    public static void toggle() {
        if (MaceBotClient.SETTINGS.enabled) {
            stop();
        } else {
            start();
        }
    }

    public static void start() {
        BotSettings s = MaceBotClient.SETTINGS;
        s.enabled = true;
        s.status = "SEARCHING";
        resetState();
    }

    public static void stop() {
        BotSettings s = MaceBotClient.SETTINGS;
        s.enabled = false;
        s.status = "STOPPED";
        MinecraftClient mc = MinecraftClient.getInstance();
        releaseAllKeys(mc);
        resetState();
    }

    private static void resetState() {
        state = State.SEARCH;
        target = null;
        timer = 0;
        spearCount = 0;
        relaunchCount = 0;
        tpStep = 1;
        fullChargeTicks = 0;
        lungeRetried = false;
        trackedPearl = null;
        hasPrevPearl = false;
        hasPrevTarget = false;
        motionX = motionY = motionZ = 0.0;
        prevMotionX = prevMotionZ = 0.0;
        accelerationX = accelerationZ = 0.0;
        prevDist = 999.0;
    }

    public static void tick(MinecraftClient mc) {
        BotSettings s = MaceBotClient.SETTINGS;
        if (!s.enabled || mc == null || mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }
        if (mc.currentScreen != null) {
            releaseAllKeys(mc);
            return;
        }

        ClientPlayerEntity p = mc.player;
        timer++;

        if (target != null && (!isValidTarget(mc, target, s))) {
            target = null;
            hasPrevTarget = false;
            releaseAllKeys(mc);
            state = State.SEARCH;
            s.status = "TARGET LOST";
            return;
        }

        if (target != null) {
            updateTracking(p, target);
        }

        switch (state) {
            case SEARCH -> doSearch(mc, p, s);
            case PREPARE -> doPrepare(mc, p, s);
            case LAUNCH_READY -> doLaunchReady(mc, p, s);
            case THROW_PEARL -> doThrowPearl(mc, p, s);
            case THROW_WIND -> doThrowWind(mc, p, s);
            case CHECK_TELEPORT -> doCheckTeleport(mc, p, s);
            case SECOND_READY -> doSecondReady(mc, p, s);
            case SPEAR_V2_WIND_DOWN -> doSpearV2WindDown(mc, p, s);
            case SPEAR_V2_LUNGE -> doSpearV2Lunge(mc, p, s);
            case SPEAR_V2_SWAP -> doSpearV2Swap(mc, p, s);
            case TAKEOFF -> doTakeoff(mc, p, s);
            case CLIMB -> doClimb(mc, p, s);
            case TRACK -> doTrack(mc, p, s);
            case SPEAR -> doSpear(mc, p, s);
            case LUNGE -> doLunge(mc, p, s);
            case GLIDE -> doGlide(mc, p, s);
            case DIVE -> doDive(mc, p, s);
            case STRIKE -> doStrike(mc, p, s);
            case BURST -> doBurst(mc, p, s);
            case RISE -> doRise(mc, p, s);
            case RECOVER -> doRecover(mc, p, s);
        }
    }

    private static void doSearch(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        releaseAllKeys(mc);
        LivingEntity found = findNearestTarget(mc, p, s);
        if (found == null) {
            s.status = "NO TARGET";
            return;
        }
        target = found;
        hasPrevTarget = false;
        updateTracking(p, target);
        state = State.PREPARE;
        timer = 0;
        s.status = "TARGET ACQUIRED";
    }

    private static void doPrepare(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        if (target == null) {
            state = State.SEARCH;
            return;
        }
        if (!hasGear(p, s)) {
            s.status = missingGearReason(p, s);
            return;
        }
        spearCount = 0;
        relaunchCount = 0;
        tpStep = 1;
        lungeRetried = false;
        fullChargeTicks = 0;
        prevDist = hDist(p, target);
        startCombat(mc, p, s);
    }

    private static void startCombat(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        double d = hDist(p, target);
        double h = p.getY() - target.getY();

        if (s.method == BotSettings.Method.SPEAR_V2) {
            ensureChestplate(p);
            if (h > 4.5 && d <= CLOSE + 1.5) {
                state = State.DIVE;
                timer = 0;
                s.status = "V2 DIVE";
                return;
            }
            if (d > s.spearDistance) {
                startFarSpearV2(mc, p, s);
                return;
            }
            if (d <= CLOSE && h > 3.0) {
                state = State.DIVE;
                timer = 0;
                s.status = "V2 DIVE";
                return;
            }
            if (s.usePearl && s.useWindCharge && hasPearlAndWind(p) && d <= CLOSE + 1.2) {
                preLaunchY = p.getY();
                launchStartY = p.getY();
                state = State.LAUNCH_READY;
                timer = 0;
                s.status = "V2 PEARL LAUNCH";
                return;
            }
            startFarSpearV2(mc, p, s);
            return;
        }

        if (s.method == BotSettings.Method.ELYTRA) {
            if (h > 5.0 && d <= CLOSE + 1.5 && p.getVelocity().y < 0) {
                ensureChestplate(p);
                state = State.DIVE;
                timer = 0;
                s.status = "DIVE";
            } else {
                ensureElytra(p);
                state = State.TAKEOFF;
                timer = 0;
                s.status = "TAKEOFF";
            }
            return;
        }

        if (h > 5.0 && d <= CLOSE + 1.5) {
            ensureChestplate(p);
            state = State.DIVE;
            timer = 0;
            s.status = "DIVE";
            return;
        }

        if (s.usesPearl() && s.usePearl && s.useWindCharge && hasPearlAndWind(p)) {
            ensureChestplate(p);
            preLaunchY = p.getY();
            launchStartY = p.getY();
            state = State.LAUNCH_READY;
            timer = 0;
            s.status = "LAUNCH READY";
        } else if (s.usesSpear() && hasItem(p, CombatManager::isSpear)) {
            ensureChestplate(p);
            state = State.SPEAR;
            timer = 0;
            s.status = "SPEAR APPROACH";
        } else {
            ensureChestplate(p);
            state = State.DIVE;
            timer = 0;
            s.status = "DIRECT DIVE";
        }
    }

    private static void startFarSpearV2(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        ensureChestplate(p);
        if (isWindChargeReady(p) && isNearGroundOrLow(p)) {
            state = State.SPEAR_V2_WIND_DOWN;
            timer = 0;
            s.status = "V2 WIND DOWN";
        } else {
            if (p.isOnGround()) {
                pressJump(mc);
            }
            state = State.SPEAR_V2_LUNGE;
            timer = 0;
            s.status = "V2 LUNGE";
        }
    }

    private static void doLaunchReady(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        releaseMoveKeys(mc);
        p.setPitch(-89.5F);
        double hSpeed = Math.hypot(p.getVelocity().x, p.getVelocity().z);
        if (!p.isOnGround() || hSpeed <= 0.03 || timer >= 10) {
            state = State.THROW_PEARL;
            timer = 0;
            s.status = "THROW PEARL";
        } else {
            s.status = "STABILIZING";
        }
    }

    private static void doThrowPearl(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        if (!hasItem(p, stack -> stack.isOf(Items.ENDER_PEARL))) {
            failedCombinations++;
            state = State.RECOVER;
            timer = 0;
            return;
        }
        p.setPitch(-89.5F);
        if (timer == 1) {
            selectItem(p, stack -> stack.isOf(Items.ENDER_PEARL));
            trackedPearl = null;
            hasPrevPearl = false;
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            p.swingHand(Hand.MAIN_HAND);
            s.launchCount++;
            state = State.THROW_WIND;
            timer = 0;
            s.status = "AIMING WIND";
        }
    }

    private static void doThrowWind(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        updateTrackedPearl(mc, p);

        int requiredDelay = Math.max(1, s.pearlDelayTicks);
        if (projectileTracking && trackedPearl == null && timer < requiredDelay + 3) {
            p.setPitch(-89.5F);
            s.status = "WAIT PEARL";
            return;
        }

        if (projectileTracking && trackedPearl != null) {
            aimPearl(p, trackedPearl);
        } else {
            p.setPitch(-88.5F);
        }

        if (timer >= requiredDelay) {
            if (isWindChargeReady(p)) {
                selectItem(p, stack -> stack.isOf(Items.WIND_CHARGE));
                mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
                p.swingHand(Hand.MAIN_HAND);
            }
            state = State.CHECK_TELEPORT;
            timer = 0;
            s.status = "CHECK TP " + tpStep;
        }
    }

    private static void doCheckTeleport(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        updateTrackedPearl(mc, p);
        double yGain = p.getY() - preLaunchY;
        boolean teleported = yGain > 4.0 || (p.getY() - launchStartY > 6.5 && p.getVelocity().y > 0.1);

        if (teleported) {
            confirmedTeleports++;
            if (launchMode == LaunchMode.DOUBLE && tpStep == 1 && hasPearlAndWind(p)) {
                tpStep = 2;
                preLaunchY = p.getY();
                state = State.SECOND_READY;
                timer = 0;
                s.status = "DOUBLE TP";
                return;
            }
            onLaunchComplete(mc, p, s);
            return;
        }

        if (timer >= 18) {
            failedCombinations++;
            if (s.method == BotSettings.Method.SPEAR_V2) {
                startFarSpearV2(mc, p, s);
            } else if (s.usesSpear() && hasItem(p, CombatManager::isSpear)) {
                state = State.SPEAR;
                timer = 0;
                s.status = "TP FAIL -> SPEAR";
            } else {
                state = State.RECOVER;
                timer = 0;
                s.status = "TP FAIL RECOVER";
            }
        }
    }

    private static void doSecondReady(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        p.setPitch(-89.5F);
        state = State.THROW_PEARL;
        timer = 0;
        s.status = "THROW PEARL 2";
    }

    private static void onLaunchComplete(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        double d = hDist(p, target);
        if (s.method == BotSettings.Method.SPEAR_V2) {
            if (d > s.spearDistance) {
                state = State.SPEAR_V2_LUNGE;
                timer = 0;
                s.status = "V2 LUNGE";
            } else {
                ensureChestplate(p);
                state = State.DIVE;
                timer = 0;
                s.status = "V2 DIVE";
            }
            return;
        }
        if (s.method == BotSettings.Method.SPEAR) {
            if (d > CLOSE + 1.0 && s.useSpear && hasItem(p, CombatManager::isSpear)) {
                state = State.SPEAR;
                timer = 0;
                s.status = "SPEAR CHASE";
            } else {
                ensureChestplate(p);
                state = State.DIVE;
                timer = 0;
                s.status = "DIVE";
            }
        } else if (s.method == BotSettings.Method.GLIDE) {
            if (d > s.glideDistance) {
                ensureElytra(p);
                if (!p.isGliding()) {
                    pressJump(mc);
                }
                state = State.GLIDE;
                timer = 0;
                s.status = "GLIDE";
            } else {
                ensureChestplate(p);
                state = State.DIVE;
                timer = 0;
                s.status = "DIVE";
            }
        } else {
            ensureChestplate(p);
            state = State.DIVE;
            timer = 0;
            s.status = "DIVE";
        }
    }

    // =========================================================================
    // SPEAR MACE V2: WIND CHARGE DOWN + RIGHT-CLICK LUNGE + SLOT 1 RESET LOOP
    // =========================================================================

    private static void doSpearV2WindDown(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        releaseMoveKeys(mc);
        if (!isWindChargeReady(p)) {
            state = State.SPEAR_V2_LUNGE;
            timer = 0;
            s.status = "V2 LUNGE";
            return;
        }

        double d = hDist(p, target);
        float aimYaw = yawTo(p, predictedX, predictedZ);
        p.setYaw(aimYaw);
        p.setPitch(89.0F);

        if (timer == 1) {
            if (p.isOnGround()) {
                pressJump(mc);
            }
            selectItem(p, stack -> stack.isOf(Items.WIND_CHARGE));
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            p.swingHand(Hand.MAIN_HAND);
            s.launchCount++;
            s.status = "WIND DOWN THROWN";
            return;
        }

        if (timer >= 2) {
            releaseJump(mc);
            if (p.getVelocity().y > 0.28 || timer >= 6) {
                if (d <= CLOSE + 1.0 && p.getY() - target.getY() > 2.5) {
                    ensureChestplate(p);
                    state = State.DIVE;
                    timer = 0;
                    s.status = "V2 DIVE";
                } else {
                    state = State.SPEAR_V2_LUNGE;
                    timer = 0;
                    s.status = "V2 LUNGE";
                }
            }
        }
    }

    private static void doSpearV2Lunge(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        if (!hasItem(p, CombatManager::isSpear)) {
            releaseUse(mc);
            releaseMoveKeys(mc);
            ensureChestplate(p);
            state = State.DIVE;
            timer = 0;
            s.status = "NO SPEAR -> DIVE";
            return;
        }

        double d = hDist(p, target);
        double h = p.getY() - target.getY();
        Vec3d vel = p.getVelocity();
        double nextHDist = Math.hypot((p.getX() + vel.x) - predictedX, (p.getZ() + vel.z) - predictedZ);

        // Ready to Mace smash on arrival!
        if ((d <= CLOSE + 1.2 || nextHDist <= CLOSE + 0.8) && h >= 1.8) {
            releaseUse(mc);
            if (p.isUsingItem()) {
                mc.interactionManager.stopUsingItem(p);
            }
            releaseMoveKeys(mc);
            ensureChestplate(p);
            selectItem(p, stack -> stack.isOf(Items.MACE));
            state = State.DIVE;
            timer = 0;
            s.status = "V2 ARRIVED -> DIVE";
            return;
        }

        // If already next to target on ground without height, launch up first
        if (d <= CLOSE + 0.6 && h < 1.8 && isNearGroundOrLow(p)) {
            releaseUse(mc);
            releaseMoveKeys(mc);
            if (s.usePearl && s.useWindCharge && hasPearlAndWind(p)) {
                preLaunchY = p.getY();
                launchStartY = p.getY();
                state = State.LAUNCH_READY;
                timer = 0;
                s.status = "V2 CLOSE LAUNCH";
            } else if (isWindChargeReady(p)) {
                state = State.SPEAR_V2_WIND_DOWN;
                timer = 0;
                s.status = "V2 CLOSE WIND";
            } else {
                pressJump(mc);
            }
            return;
        }

        // If we touched the ground while target is still far, bounce up again with Wind Down
        if (p.isOnGround() && d > s.spearDistance && isWindChargeReady(p) && timer > 1) {
            releaseUse(mc);
            releaseMoveKeys(mc);
            state = State.SPEAR_V2_WIND_DOWN;
            timer = 0;
            s.status = "V2 RE-WIND DOWN";
            return;
        }

        if (spearCount >= MAX_SPEAR_V2_LUNGES) {
            releaseUse(mc);
            releaseMoveKeys(mc);
            ensureChestplate(p);
            state = State.RECOVER;
            timer = 0;
            s.status = "V2 MAX LUNGES";
            return;
        }

        aimSpearV2(p, d);
        pressForward(mc);

        if (timer == 1) {
            selectItem(p, CombatManager::isSpear);
            pressUse(mc);
            lungeAttempts++;
            spearCount++;
            s.status = "V2 LUNGE #" + spearCount;
        }

        if (timer >= Math.max(1, s.spearV2LungeTicks) + 1) {
            releaseUse(mc);
            if (p.isUsingItem()) {
                mc.interactionManager.stopUsingItem(p);
            }
            int spearSlot = findItem(p, CombatManager::isSpear);
            selectNonSpearResetSlot(p, spearSlot);
            state = State.SPEAR_V2_SWAP;
            timer = 0;
            s.status = "V2 SLOT1 RESET";
        }
    }

    private static void doSpearV2Swap(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        releaseUse(mc);
        if (p.isUsingItem()) {
            mc.interactionManager.stopUsingItem(p);
        }

        double d = hDist(p, target);
        double h = p.getY() - target.getY();
        Vec3d vel = p.getVelocity();
        double nextHDist = Math.hypot((p.getX() + vel.x) - predictedX, (p.getZ() + vel.z) - predictedZ);

        if ((d <= CLOSE + 1.2 || nextHDist <= CLOSE + 0.8) && h >= 1.8) {
            releaseMoveKeys(mc);
            ensureChestplate(p);
            selectItem(p, stack -> stack.isOf(Items.MACE));
            state = State.DIVE;
            timer = 0;
            s.status = "V2 ARRIVED -> DIVE";
            return;
        }

        aimSpearV2(p, d);
        pressForward(mc);

        int spearSlot = findItem(p, CombatManager::isSpear);
        if (spearSlot == -1) {
            releaseMoveKeys(mc);
            ensureChestplate(p);
            state = State.DIVE;
            timer = 0;
            return;
        }

        if (timer >= Math.max(1, s.spearV2SwapDelay)) {
            selectItem(p, CombatManager::isSpear);
            pressUse(mc);
            lungeAttempts++;
            spearCount++;
            state = State.SPEAR_V2_LUNGE;
            timer = 1;
            s.status = "V2 LUNGE #" + spearCount;
        } else {
            selectNonSpearResetSlot(p, spearSlot);
        }
    }

    private static void aimSpearV2(ClientPlayerEntity p, double d) {
        double tLead = interceptTime(p, d, 1.45);
        double tx = predictedX + motionX * tLead * 0.45 + 0.5 * accelerationX * tLead * tLead * 0.25;
        double tz = predictedZ + motionZ * tLead * 0.45 + 0.5 * accelerationZ * tLead * tLead * 0.25;

        double h = p.getY() - target.getY();
        double targetAimY;
        if (h < 3.5 || p.getVelocity().y < -0.15) {
            // Aim slightly higher so lunge arcs upward over target's head for Mace dive
            targetAimY = predictedY + target.getHeight() + 3.8 + Math.min(2.5, d * 0.08);
        } else if (h > 10.0) {
            // Already high above target: angle slightly down toward overhead intercept
            targetAimY = predictedY + target.getHeight() + 1.6;
        } else {
            targetAimY = predictedY + target.getHeight() + 2.8;
        }

        p.setYaw(yawTo(p, tx, tz));
        p.setPitch(MathHelper.clamp(pitchTo(p, tx, targetAimY, tz), -55.0F, 55.0F));
    }

    private static void selectNonSpearResetSlot(ClientPlayerEntity p, int spearSlot) {
        // Hotbar slot 1 is index 0; if spear itself is in index 0, swap to Mace or index 1
        if (spearSlot != 0) {
            p.getInventory().setSelectedSlot(0);
            return;
        }
        int maceSlot = findItem(p, stack -> stack.isOf(Items.MACE));
        if (maceSlot != -1 && maceSlot != spearSlot) {
            p.getInventory().setSelectedSlot(maceSlot);
        } else {
            p.getInventory().setSelectedSlot(1);
        }
    }

    private static boolean isNearGroundOrLow(ClientPlayerEntity p) {
        if (p.isOnGround()) return true;
        if (target != null && p.getY() - target.getY() <= 2.2) return true;
        return p.fallDistance < 0.8 && p.getVelocity().y <= 0.12;
    }

    // =========================================================================
    // CLASSIC FIREWORK / PRO SPEAR / GLIDE ELYTRA / PEARL MACE
    // =========================================================================

    private static void doTakeoff(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        ensureElytra(p);
        if (p.isOnGround() && timer == 1) {
            pressJump(mc);
        } else if (!p.isGliding() && timer >= 2 && timer <= 6) {
            pressJump(mc);
        } else if (p.isGliding()) {
            releaseJump(mc);
            state = State.CLIMB;
            timer = 0;
            s.status = "CLIMBING";
            return;
        }
        if (timer > 14) {
            releaseJump(mc);
            state = State.CLIMB;
            timer = 0;
        }
    }

    private static void doClimb(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        ensureElytra(p);
        double desiredY = Math.min(MAX_FLIGHT, target.getY() + s.flightHeight);
        double d = hDist(p, target);

        p.setYaw(yawTo(p, predictedX, predictedZ));
        p.setPitch(-45.0F);

        if (p.getY() >= desiredY) {
            state = State.TRACK;
            timer = 0;
            s.status = "TRACKING";
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastActionMs >= s.fireworkDelay && hasItem(p, stack -> stack.isOf(Items.FIREWORK_ROCKET))) {
            if (!p.isGliding()) {
                pressJump(mc);
            } else {
                releaseJump(mc);
            }
            selectItem(p, stack -> stack.isOf(Items.FIREWORK_ROCKET));
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            p.swingHand(Hand.MAIN_HAND);
            lastActionMs = now;
        }

        if (timer > 80 && p.getY() > target.getY() + 5.0 && d < 20.0) {
            state = State.TRACK;
            timer = 0;
        }
    }

    private static void doTrack(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        if (heightAdvantage && targetIsHigher(p, target) && tryHeightRelaunch(mc, p, s)) {
            return;
        }

        double d = hDist(p, target);
        double tLead = interceptTime(p, d, 1.35);
        double tx = predictedX + motionX * tLead * 0.5;
        double tz = predictedZ + motionZ * tLead * 0.5;

        p.setYaw(yawTo(p, tx, tz));
        p.setPitch(MathHelper.clamp(pitchTo(p, tx, predictedY + target.getHeight() + 3.0, tz), -25.0F, 35.0F));

        if (d <= CLOSE + 2.0 && p.getY() > target.getY() + 3.5) {
            ensureChestplate(p);
            state = State.DIVE;
            timer = 0;
            s.status = "DIVE";
            return;
        }

        long now = System.currentTimeMillis();
        if (d > 14.0 && now - lastActionMs >= s.fireworkDelay && hasItem(p, stack -> stack.isOf(Items.FIREWORK_ROCKET))) {
            selectItem(p, stack -> stack.isOf(Items.FIREWORK_ROCKET));
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            p.swingHand(Hand.MAIN_HAND);
            lastActionMs = now;
        }
    }

    private static void doSpear(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        if (heightAdvantage && targetIsHigher(p, target) && tryHeightRelaunch(mc, p, s)) {
            return;
        }

        double d = hDist(p, target);
        double h = p.getY() - target.getY();

        if (d <= CLOSE || (!s.multiSpear && spearCount >= 1) || spearCount >= MAX_SPEARS || !hasItem(p, CombatManager::isSpear)) {
            releaseAttack(mc);
            releaseJump(mc);
            ensureChestplate(p);
            state = State.DIVE;
            timer = 0;
            s.status = "DIVE";
            return;
        }

        // Keep airborne with Elytra between spear lunges
        if (d > CLOSE + 0.5 && h > 4.0 && p.getVelocity().y < -0.20 && s.usesElytra() && hasItem(p, stack -> stack.isOf(Items.ELYTRA))) {
            ensureElytra(p);
            if (!p.isGliding()) {
                pressJump(mc);
            } else {
                releaseJump(mc);
            }
        } else if (p.isGliding()) {
            releaseJump(mc);
            ensureChestplate(p);
        }

        selectItem(p, CombatManager::isSpear);
        double tLead = interceptTime(p, d, 1.3);
        double tx = predictedX + motionX * tLead * 0.4;
        double tz = predictedZ + motionZ * tLead * 0.4;
        double ty = predictedY + target.getHeight() + 2.2;
        p.setYaw(yawTo(p, tx, tz));
        p.setPitch(MathHelper.clamp(pitchTo(p, tx, ty, tz), -45.0F, 45.0F));
        steer(p, s, tx, ty, tz, d);

        float charge = p.getAttackCooldownProgress(0.0F);
        if (charge >= 1.0F) {
            fullChargeTicks++;
        } else {
            fullChargeTicks = 0;
        }

        int pct = Math.min(100, (int) (charge * 100.0F));
        s.status = "SPEAR " + pct + "%";

        if (fullChargeTicks >= 2) {
            if (!hasLungeHunger(p)) {
                ensureChestplate(p);
                state = State.DIVE;
                timer = 0;
                s.status = "LOW HUNGER -> DIVE";
                return;
            }
            if (p.isGliding()) {
                ensureChestplate(p);
            }
            pressAttack(mc);
            lungeAttempts++;
            spearCount++;
            lungeRetried = false;
            prevDist = d;
            state = State.LUNGE;
            timer = 0;
            s.status = "LUNGE " + spearCount;
        }
    }

    private static void doLunge(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        if (timer >= 1) {
            releaseAttack(mc);
        }

        double d = hDist(p, target);
        float charge = p.getAttackCooldownProgress(0.0F);
        boolean swung = charge < 0.85F;
        double speed = Math.hypot(p.getVelocity().x, p.getVelocity().z);

        if (!swung && timer >= 3 && !lungeRetried && charge >= 1.0F) {
            pressAttack(mc);
            lungeRetried = true;
            s.status = "LUNGE RETRY";
            return;
        }

        if (swung || speed > 0.55 || prevDist - d > 0.8 || timer >= 6) {
            releaseAttack(mc);
            fullChargeTicks = 0;
            if (d <= CLOSE + 0.5 || !s.multiSpear || spearCount >= MAX_SPEARS) {
                ensureChestplate(p);
                state = State.DIVE;
                timer = 0;
                s.status = "DIVE";
            } else {
                state = State.SPEAR;
                timer = 0;
                s.status = "LUNGE CHECK";
            }
        }
    }

    private static void doGlide(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        if (heightAdvantage && targetIsHigher(p, target) && tryHeightRelaunch(mc, p, s)) {
            return;
        }

        ensureElytra(p);
        if (!p.isGliding() && p.getVelocity().y < -0.05) {
            pressJump(mc);
        } else {
            releaseJump(mc);
        }

        double d = hDist(p, target);
        double tLead = interceptTime(p, d, 1.15);
        double tx = predictedX + motionX * tLead * 0.45;
        double tz = predictedZ + motionZ * tLead * 0.45;
        p.setYaw(yawTo(p, tx, tz));
        p.setPitch((float) s.glidePitch);

        if (d <= s.glideDistance) {
            releaseJump(mc);
            ensureChestplate(p);
            state = State.DIVE;
            timer = 0;
            s.status = "GLIDE -> DIVE";
        } else if (p.isOnGround()) {
            releaseJump(mc);
            ensureChestplate(p);
            state = State.RECOVER;
            timer = 0;
        }
    }

    private static void doDive(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        releaseAttack(mc);
        releaseUse(mc);
        releaseJump(mc);

        if (p.isGliding()) {
            ensureChestplate(p);
        }

        if (heightAdvantage && targetIsHigher(p, target) && p.getY() <= target.getY() + 1.5) {
            if (tryHeightRelaunch(mc, p, s)) {
                return;
            }
        }

        double d = hDist(p, target);
        selectItem(p, stack -> stack.isOf(Items.MACE));

        double tLead = interceptTime(p, d, 1.0);
        double tx = predictedX + motionX * tLead * 0.25;
        double ty = predictedY + target.getHeight() * 0.5;
        double tz = predictedZ + motionZ * tLead * 0.25;
        steer(p, s, tx, ty, tz, d);

        // Aim slightly ahead by 1 tick of target motion for clean hit registration
        double aimX = target.getX() + motionX * 0.6;
        double aimY = target.getY() + target.getHeight() * 0.55 + motionY * 0.4;
        double aimZ = target.getZ() + motionZ * 0.6;
        p.setYaw(yawTo(p, aimX, aimZ));
        p.setPitch(pitchTo(p, aimX, aimY, aimZ));

        double boxDist = distanceToBox(target, p.getEyePos());
        Vec3d nextEye = p.getEyePos().add(p.getVelocity());
        double nextBoxDist = distanceToBox(target, nextEye);

        if (boxDist <= 4.5 || nextBoxDist <= 3.2) {
            state = State.STRIKE;
            timer = 0;
            s.status = "STRIKE";
            return;
        }

        if (p.isOnGround() && timer > 4) {
            state = State.RECOVER;
            timer = 0;
            s.status = "LANDED RECOVER";
        }
    }

    private static void doStrike(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        releaseMoveKeys(mc);
        if (p.isGliding()) {
            ensureChestplate(p);
        }
        selectItem(p, stack -> stack.isOf(Items.MACE));
        lockOn(p, target);

        long now = System.currentTimeMillis();
        boolean readyDelay = now - lastActionMs >= s.repeatDelay;

        if (!p.isGliding()
                && p.getMainHandStack().isOf(Items.MACE)
                && p.getVelocity().y < 0.0
                && p.fallDistance > 1.5F
                && p.canSee(target)
                && canHitTarget(p, target)
                && readyDelay) {
            mc.interactionManager.attackEntity(p, target);
            p.swingHand(Hand.MAIN_HAND);
            s.smashCount++;
            lastActionMs = now;
            state = State.BURST;
            timer = 0;
            s.status = "SMASH #" + s.smashCount;
            return;
        }

        if (p.isOnGround() && timer > 2) {
            state = State.RECOVER;
            timer = 0;
            s.status = "RECOVER";
        } else if (distanceToBox(target, p.getEyePos()) > 5.0 && timer > 4) {
            state = State.DIVE;
            timer = 0;
        }
    }

    private static void doBurst(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        if (p.getVelocity().y > 0.35) {
            s.chainCount++;
            if (!s.autoChain) {
                stop();
                return;
            }
            if (s.method == BotSettings.Method.ELYTRA) {
                ensureElytra(p);
                pressJump(mc);
            }
            state = State.RISE;
            timer = 0;
            s.status = "WIND BURST #" + s.chainCount;
            return;
        }

        if (timer >= 6) {
            if (p.isOnGround() || s.autoRecover) {
                state = State.RECOVER;
                timer = 0;
                s.status = "RECOVER";
            } else {
                state = State.DIVE;
                timer = 0;
            }
        }
    }

    private static void doRise(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        releaseJump(mc);
        double d = hDist(p, target);
        double h = p.getY() - target.getY();

        if (s.method == BotSettings.Method.ELYTRA) {
            ensureElytra(p);
            p.setYaw(yawTo(p, predictedX, predictedZ));
            p.setPitch(-35.0F);
            long now = System.currentTimeMillis();
            if (now - lastActionMs >= s.fireworkDelay && hasItem(p, stack -> stack.isOf(Items.FIREWORK_ROCKET))) {
                selectItem(p, stack -> stack.isOf(Items.FIREWORK_ROCKET));
                mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
                p.swingHand(Hand.MAIN_HAND);
                lastActionMs = now;
            }
            if (h >= s.burstHeight || timer >= 14) {
                state = State.TRACK;
                timer = 0;
                s.status = "CHAIN TRACK";
            }
            return;
        }

        if (s.method == BotSettings.Method.SPEAR_V2) {
            if (d > s.spearDistance) {
                state = State.SPEAR_V2_LUNGE;
                timer = 0;
                s.status = "V2 CHAIN LUNGE";
                return;
            }
            if (p.getVelocity().y < 0.05 || h >= s.burstHeight || timer >= 12) {
                ensureChestplate(p);
                state = State.DIVE;
                timer = 0;
                s.status = "V2 CHAIN DIVE";
            }
            return;
        }

        if (p.getVelocity().y < 0.05 || h >= s.burstHeight || timer >= 12) {
            if (d > CLOSE + 2.0 && s.method == BotSettings.Method.SPEAR && s.useSpear && hasItem(p, CombatManager::isSpear)) {
                state = State.SPEAR;
                timer = 0;
                s.status = "CHAIN SPEAR";
            } else {
                ensureChestplate(p);
                state = State.DIVE;
                timer = 0;
                s.status = "CHAIN DIVE";
            }
        }
    }

    private static void doRecover(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        releaseAllKeys(mc);
        if (!s.autoRecover) {
            stop();
            return;
        }
        spearCount = 0;
        tpStep = 1;
        fullChargeTicks = 0;
        lungeRetried = false;
        if (timer >= 2) {
            startCombat(mc, p, s);
        }
    }

    // =========================================================================
    // TRACKING, PREDICTION & HEIGHT ADVANTAGE
    // =========================================================================

    private static boolean targetIsHigher(ClientPlayerEntity p, LivingEntity t) {
        return t.getY() > p.getY() + 2.0;
    }

    private static boolean tryHeightRelaunch(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        if (relaunchCount >= MAX_RELAUNCHES) {
            return false;
        }
        relaunchCount++;
        heightRelaunches++;

        if (s.method == BotSettings.Method.ELYTRA) {
            ensureElytra(p);
            state = State.CLIMB;
            timer = 0;
            s.status = "RE-CLIMB #" + relaunchCount;
            return true;
        }

        if (s.method == BotSettings.Method.SPEAR_V2) {
            double d = hDist(p, target);
            if (d <= s.spearDistance && s.usePearl && s.useWindCharge && hasPearlAndWind(p)) {
                preLaunchY = p.getY();
                launchStartY = p.getY();
                tpStep = 1;
                state = State.LAUNCH_READY;
                timer = 0;
                s.status = "V2 RE-LAUNCH #" + relaunchCount;
                return true;
            }
            if (isWindChargeReady(p) && isNearGroundOrLow(p)) {
                state = State.SPEAR_V2_WIND_DOWN;
                timer = 0;
                s.status = "V2 WIND RE-LAUNCH";
                return true;
            }
            state = State.SPEAR_V2_LUNGE;
            timer = 0;
            s.status = "V2 UP LUNGE";
            return true;
        }

        if (s.usesPearl() && s.usePearl && s.useWindCharge && hasPearlAndWind(p)) {
            ensureChestplate(p);
            preLaunchY = p.getY();
            launchStartY = p.getY();
            tpStep = 1;
            state = State.LAUNCH_READY;
            timer = 0;
            s.status = "RE-LAUNCH #" + relaunchCount;
            return true;
        }
        return false;
    }

    private static void updateTracking(ClientPlayerEntity p, LivingEntity t) {
        if (!hasPrevTarget) {
            prevTargetX = t.getX();
            prevTargetY = t.getY();
            prevTargetZ = t.getZ();
            motionX = motionY = motionZ = 0.0;
            prevMotionX = prevMotionZ = 0.0;
            accelerationX = accelerationZ = 0.0;
            hasPrevTarget = true;
            predictedX = t.getX();
            predictedY = t.getY();
            predictedZ = t.getZ();
            return;
        }

        double rawX = t.getX() - prevTargetX;
        double rawY = t.getY() - prevTargetY;
        double rawZ = t.getZ() - prevTargetZ;

        prevTargetX = t.getX();
        prevTargetY = t.getY();
        prevTargetZ = t.getZ();

        double alpha = 0.55;
        if (adaptivePrediction) {
            boolean reversed = (rawX * motionX + rawZ * motionZ) < -0.002;
            boolean stopped = Math.hypot(rawX, rawZ) < 0.015;
            if (reversed) alpha = 0.85;
            else if (stopped) alpha = 0.72;
        }

        prevMotionX = motionX;
        prevMotionZ = motionZ;

        motionX = motionX * (1.0 - alpha) + rawX * alpha;
        motionY = motionY * (1.0 - alpha) + rawY * alpha;
        motionZ = motionZ * (1.0 - alpha) + rawZ * alpha;

        accelerationX = MathHelper.clamp(motionX - prevMotionX, -0.15, 0.15);
        accelerationZ = MathHelper.clamp(motionZ - prevMotionZ, -0.15, 0.15);

        double h = Math.max(0.0, p.getY() - t.getY());
        double tFall = estimateFallTime(h, p.getVelocity().y);

        predictedX = t.getX() + motionX * tFall * 0.65 + 0.5 * accelerationX * tFall * tFall * 0.25;
        predictedY = t.getY() + MathHelper.clamp(motionY * Math.min(tFall, 5.0) * 0.5, -2.5, 2.5);
        predictedZ = t.getZ() + motionZ * tFall * 0.65 + 0.5 * accelerationZ * tFall * tFall * 0.25;
    }

    private static double estimateFallTime(double height, double vy) {
        if (height <= 0.1) return 1.0;
        double fallVel = Math.max(0.35, -vy + 0.4);
        return MathHelper.clamp(height / fallVel, 1.0, 22.0);
    }

    private static double interceptTime(ClientPlayerEntity p, double d, double speed) {
        return MathHelper.clamp(d / Math.max(0.3, speed), 1.0, 20.0);
    }

    private static void steer(ClientPlayerEntity p, BotSettings s, double tx, double ty, double tz, double d) {
        releaseMoveKeys(MinecraftClient.getInstance());
        MinecraftClient mc = MinecraftClient.getInstance();

        double dx = tx - p.getX();
        double dz = tz - p.getZ();
        double dist = Math.hypot(dx, dz);
        if (dist < 0.2) return;

        double yawRad = Math.toRadians(p.getYaw());
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);

        double dirX = dx / dist;
        double dirZ = dz / dist;

        double dotFwd = dirX * fwdX + dirZ * fwdZ;
        double dotRight = dirX * rightX + dirZ * rightZ;

        if (momentumControl) {
            Vec3d v = p.getVelocity();
            double velFwd = v.x * fwdX + v.z * fwdZ;
            if (d < 2.2 && (p.getY() - ty) > 2.5 && velFwd > 0.25) {
                pressBack(mc);
                return;
            }
        }

        if (dotFwd > 0.2) pressForward(mc);
        else if (dotFwd < -0.25) pressBack(mc);

        if (dotRight > 0.25) pressRight(mc);
        else if (dotRight < -0.25) pressLeft(mc);
    }

    // =========================================================================
    // PEARL TRACKING & AIMING
    // =========================================================================

    private static void updateTrackedPearl(MinecraftClient mc, ClientPlayerEntity p) {
        if (trackedPearl != null && !trackedPearl.isRemoved()) {
            return;
        }
        trackedPearl = null;
        double bestDist = 9.0;
        for (Entity e : mc.world.getEntities()) {
            if (e instanceof EnderPearlEntity pearl) {
                Entity owner = ((ProjectileEntity) pearl).getOwner();
                if (owner != null && owner.getId() != p.getId()) continue;
                double d = pearl.squaredDistanceTo(p.getEyePos());
                if (d < bestDist) {
                    bestDist = d;
                    trackedPearl = pearl;
                }
            }
        }
    }

    private static void aimPearl(ClientPlayerEntity p, EnderPearlEntity pearl) {
        Vec3d pv = pearl.getVelocity();
        double px = pearl.getX();
        double py = pearl.getY();
        double pz = pearl.getZ();

        if (!hasPrevPearl) {
            prevPearlX = px;
            prevPearlY = py;
            prevPearlZ = pz;
            hasPrevPearl = true;
        } else {
            double vx = px - prevPearlX;
            double vy = py - prevPearlY;
            double vz = pz - prevPearlZ;
            prevPearlX = px;
            prevPearlY = py;
            prevPearlZ = pz;
            if (pv.lengthSquared() < 0.0001) {
                pv = new Vec3d(vx, vy, vz);
            }
        }

        double dist = p.getEyePos().distanceTo(new Vec3d(px, py, pz));
        double tHit = MathHelper.clamp(dist / 1.5, 1.0, 6.0);
        double fx = px + pv.x * tHit;
        double fy = py + pv.y * tHit - 0.5 * 0.03 * tHit * tHit;
        double fz = pz + pv.z * tHit;

        Vec3d own = p.getVelocity();
        fx -= own.x * tHit;
        fy -= own.y * tHit;
        fz -= own.z * tHit;

        p.setYaw(yawTo(p, fx, fz));
        p.setPitch(pitchTo(p, fx, fy, fz));
    }

    private static void lockOn(ClientPlayerEntity p, LivingEntity t) {
        Box box = t.getBoundingBox();
        double cx = MathHelper.clamp(t.getX() + motionX * 0.2, box.minX + 0.08, box.maxX - 0.08);
        double cy = MathHelper.clamp(t.getY() + t.getHeight() * 0.55, box.minY + 0.1, box.maxY - 0.1);
        double cz = MathHelper.clamp(t.getZ() + motionZ * 0.2, box.minZ + 0.08, box.maxZ - 0.08);
        p.setYaw(yawTo(p, cx, cz));
        p.setPitch(pitchTo(p, cx, cy, cz));
    }

    private static boolean canHitTarget(ClientPlayerEntity p, LivingEntity t) {
        double reach = p.getEntityInteractionRange();
        Vec3d start = p.getEyePos();
        Vec3d look = p.getRotationVec(1.0F);
        Vec3d end = start.add(look.multiply(reach));
        Optional<Vec3d> hit = t.getBoundingBox().expand(0.1).raycast(start, end);
        return hit.isPresent();
    }

    private static double distanceToBox(LivingEntity t, Vec3d point) {
        Box b = t.getBoundingBox();
        double dx = Math.max(0.0, Math.max(b.minX - point.x, point.x - b.maxX));
        double dy = Math.max(0.0, Math.max(b.minY - point.y, point.y - b.maxY));
        double dz = Math.max(0.0, Math.max(b.minZ - point.z, point.z - b.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // =========================================================================
    // INVENTORY, EQUIPMENT & TARGET SELECTION
    // =========================================================================

    private static LivingEntity findNearestTarget(MinecraftClient mc, ClientPlayerEntity p, BotSettings s) {
        LivingEntity best = null;
        double bestDist = s.detectionRange * s.detectionRange;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity living)) continue;
            if (!isValidTarget(mc, living, s)) continue;
            double d2 = living.squaredDistanceTo(p);
            if (d2 < bestDist) {
                bestDist = d2;
                best = living;
            }
        }
        return best;
    }

    private static boolean isValidTarget(MinecraftClient mc, LivingEntity e, BotSettings s) {
        if (e == null || e == mc.player || !e.isAlive() || e.isRemoved()) return false;
        if (mc.world.getEntityById(e.getId()) != e) return false;
        if (e.distanceTo(mc.player) > s.detectionRange + 12.0) return false;
        if (e instanceof PlayerEntity) {
            return s.targetMode == BotSettings.TargetMode.PLAYERS || s.targetMode == BotSettings.TargetMode.BOTH;
        }
        if (e instanceof MobEntity) {
            return s.targetMode == BotSettings.TargetMode.MOBS || s.targetMode == BotSettings.TargetMode.BOTH;
        }
        return false;
    }

    private static boolean hasGear(ClientPlayerEntity p, BotSettings s) {
        if (!hasItem(p, stack -> stack.isOf(Items.MACE))) return false;
        if (s.usesSpear() && !hasItem(p, CombatManager::isSpear)) return false;
        if ((s.method == BotSettings.Method.PEARL || s.method == BotSettings.Method.GLIDE || s.method == BotSettings.Method.SPEAR)
                && s.usePearl && !hasItem(p, stack -> stack.isOf(Items.ENDER_PEARL))) {
            return false;
        }
        return true;
    }

    private static String missingGearReason(ClientPlayerEntity p, BotSettings s) {
        if (!hasItem(p, stack -> stack.isOf(Items.MACE))) return "NO MACE IN HOTBAR";
        if (s.usesSpear() && !hasItem(p, CombatManager::isSpear)) return "NO SPEAR IN HOTBAR";
        if (!hasItem(p, stack -> stack.isOf(Items.ENDER_PEARL))) return "NO PEARLS IN HOTBAR";
        return "MISSING GEAR";
    }

    private static boolean hasPearlAndWind(ClientPlayerEntity p) {
        return hasItem(p, stack -> stack.isOf(Items.ENDER_PEARL)) && isWindChargeReady(p);
    }

    private static boolean isWindChargeReady(ClientPlayerEntity p) {
        int slot = findItem(p, stack -> stack.isOf(Items.WIND_CHARGE));
        if (slot == -1) return false;
        return !p.getItemCooldownManager().isCoolingDown(p.getInventory().getStack(slot));
    }

    private static boolean hasLungeHunger(ClientPlayerEntity p) {
        return p.isCreative() || p.getHungerManager().getFoodLevel() > 6;
    }

    private static boolean isSpear(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String path = Registries.ITEM.getId(stack.getItem()).getPath();
        return path.contains("spear");
    }

    private static boolean hasItem(ClientPlayerEntity p, Predicate<ItemStack> pred) {
        return findItem(p, pred) != -1;
    }

    private static int findItem(ClientPlayerEntity p, Predicate<ItemStack> pred) {
        for (int i = 0; i < 9; i++) {
            if (pred.test(p.getInventory().getStack(i))) {
                return i;
            }
        }
        return -1;
    }

    private static void selectItem(ClientPlayerEntity p, Predicate<ItemStack> pred) {
        int slot = findItem(p, pred);
        if (slot != -1) {
            p.getInventory().setSelectedSlot(slot);
        }
    }

    private static void ensureChestplate(ClientPlayerEntity p) {
        ItemStack chest = p.getEquippedStack(EquipmentSlot.CHEST);
        if (!chest.isEmpty() && !chest.isOf(Items.ELYTRA)) return;
        int slot = findItem(p, stack ->
                stack.isOf(Items.NETHERITE_CHESTPLATE)
                        || stack.isOf(Items.DIAMOND_CHESTPLATE)
                        || stack.isOf(Items.IRON_CHESTPLATE)
                        || stack.isOf(Items.GOLDEN_CHESTPLATE)
                        || stack.isOf(Items.CHAINMAIL_CHESTPLATE)
                        || stack.isOf(Items.LEATHER_CHESTPLATE));
        if (slot != -1 && MinecraftClient.getInstance().interactionManager != null) {
            MinecraftClient.getInstance().interactionManager.clickSlot(
                    p.playerScreenHandler.syncId, 6, slot, SlotActionType.SWAP, p);
        }
    }

    private static void ensureElytra(ClientPlayerEntity p) {
        ItemStack chest = p.getEquippedStack(EquipmentSlot.CHEST);
        if (chest.isOf(Items.ELYTRA)) return;
        int slot = findItem(p, stack -> stack.isOf(Items.ELYTRA));
        if (slot != -1 && MinecraftClient.getInstance().interactionManager != null) {
            MinecraftClient.getInstance().interactionManager.clickSlot(
                    p.playerScreenHandler.syncId, 6, slot, SlotActionType.SWAP, p);
        }
    }

    // =========================================================================
    // INPUT & MATH HELPERS
    // =========================================================================

    private static double hDist(Entity a, Entity b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    private static float yawTo(ClientPlayerEntity p, double tx, double tz) {
        double dx = tx - p.getX();
        double dz = tz - p.getZ();
        return (float) (MathHelper.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
    }

    private static float pitchTo(ClientPlayerEntity p, double tx, double ty, double tz) {
        Vec3d eye = p.getEyePos();
        double dx = tx - eye.x;
        double dy = ty - eye.y;
        double dz = tz - eye.z;
        double h = Math.hypot(dx, dz);
        return (float) (-(MathHelper.atan2(dy, h) * (180.0 / Math.PI)));
    }

    private static void pressAttack(MinecraftClient mc) {
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(mc.options.attackKey);
        KeyBinding.setKeyPressed(key, true);
        KeyBinding.onKeyPressed(key);
        attackKeyOwned = true;
    }

    private static void releaseAttack(MinecraftClient mc) {
        if (!attackKeyOwned) return;
        KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.attackKey), false);
        attackKeyOwned = false;
    }

    private static void pressUse(MinecraftClient mc) {
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(mc.options.useKey);
        KeyBinding.setKeyPressed(key, true);
        KeyBinding.onKeyPressed(key);
        useKeyOwned = true;
    }

    private static void releaseUse(MinecraftClient mc) {
        if (!useKeyOwned) return;
        KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.useKey), false);
        useKeyOwned = false;
    }

    private static void pressJump(MinecraftClient mc) {
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(mc.options.jumpKey);
        KeyBinding.setKeyPressed(key, true);
        KeyBinding.onKeyPressed(key);
        jumpKeyOwned = true;
    }

    private static void releaseJump(MinecraftClient mc) {
        if (!jumpKeyOwned) return;
        KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.jumpKey), false);
        jumpKeyOwned = false;
    }

    private static void pressForward(MinecraftClient mc) {
        KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.forwardKey), true);
        forwardOwned = true;
    }

    private static void pressBack(MinecraftClient mc) {
        KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.backKey), true);
        backOwned = true;
    }

    private static void pressLeft(MinecraftClient mc) {
        KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.leftKey), true);
        leftOwned = true;
    }

    private static void pressRight(MinecraftClient mc) {
        KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.rightKey), true);
        rightOwned = true;
    }

    private static void releaseMoveKeys(MinecraftClient mc) {
        if (mc == null) return;
        if (forwardOwned) {
            KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.forwardKey), false);
            forwardOwned = false;
        }
        if (backOwned) {
            KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.backKey), false);
            backOwned = false;
        }
        if (leftOwned) {
            KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.leftKey), false);
            leftOwned = false;
        }
        if (rightOwned) {
            KeyBinding.setKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.rightKey), false);
            rightOwned = false;
        }
    }

    private static void releaseAllKeys(MinecraftClient mc) {
        if (mc == null) return;
        releaseAttack(mc);
        releaseUse(mc);
        releaseJump(mc);
        releaseMoveKeys(mc);
    }
}
