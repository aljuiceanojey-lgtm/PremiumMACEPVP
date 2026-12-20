package dev.macebot;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;

import net.minecraft.registry.Registries;

import net.minecraft.screen.slot.SlotActionType;

import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class CombatManager {

    private CombatManager() {
    }

    /*
     * MACEPVP BOT V3.0
     * PRO SPEAR CONTROLLER
     */

    private static final BotSettings s =
            MaceBotClient.SETTINGS;

    private enum State {

        SEARCH,
        PREPARE,

        PEARL,
        WIND,
        WAIT_LAUNCH,

        TAKEOFF,
        CLIMB,

        TRACK,
        SPEAR,
        LUNGE_CHECK,
        GLIDE,

        DIVE,
        STRIKE,

        BURST,
        RISE,

        RECOVER
    }

    private static State state = State.SEARCH;

    private static LivingEntity target;
    private static LivingEntity trackedTarget;

    private static int ticks;
    private static int flightTicks;

    private static int spearAttempts;
    private static int spearHoldTicks;
    private static int spearRetry;
    private static int spearBoosts;

    private static int failedLaunches;
    private static int glideCooldown;
    private static int swapCooldown;

    private static double launchY;
    private static double attackY;

    private static double previousSpeed;

    private static double lastTargetX;
    private static double lastTargetZ;

    private static double targetMotionX;
    private static double targetMotionZ;

    private static long lastAttack;
    private static long lastRocket;

    private static boolean chaining;
    private static boolean rocketUsed;
    private static boolean forwardControlled;

    private static final double CLOSE_RANGE = 3.8;

    private static final double MIN_LUNGE_HEIGHT = 3.0;

    private static final double GLIDE_HEIGHT = 5.5;

    private static final int MAX_FLIGHT_TICKS = 280;

    private static final int MAX_LUNGE_ATTEMPTS = 16;

    /*
     * PUBLIC CONTROLS
     */

    public static void toggle() {

        if (s.enabled) {
            stop();
        } else {
            start();
        }
    }

    public static void start() {

        MinecraftClient mc =
                MinecraftClient.getInstance();

        if (mc.player == null || mc.world == null) {
            return;
        }

        releaseForward(mc);

        s.enabled = true;

        target = null;
        trackedTarget = null;

        ticks = 0;

        failedLaunches = 0;

        lastAttack = 0;
        lastRocket = 0;

        chaining = false;

        resetFlight();

        state = State.SEARCH;

        s.status = "PRO SEARCH";
    }

    public static void stop() {

        releaseForward(MinecraftClient.getInstance());

        s.enabled = false;

        target = null;
        trackedTarget = null;

        resetFlight();

        state = State.SEARCH;

        ticks = 0;

        s.status = "STOPPED";
    }

    private static void fail(String message) {

        stop();

        s.status = message;
    }

    private static void resetFlight() {

        flightTicks = 0;

        spearAttempts = 0;
        spearHoldTicks = 0;
        spearRetry = 0;
        spearBoosts = 0;

        glideCooldown = 0;
        swapCooldown = 0;

        previousSpeed = 0;

        rocketUsed = false;
    }

    private static void change(State next) {

        releaseForward(
                MinecraftClient.getInstance()
        );

        state = next;

        ticks = 0;
    }

    /*
     * MAIN CONTROLLER
     */

    public static void tick(MinecraftClient mc) {

        if (!s.enabled) {
            return;
        }

        if (mc.player == null
                || mc.world == null
                || mc.interactionManager == null) {

            stop();

            return;
        }

        ClientPlayerEntity p = mc.player;

        if (!p.isAlive()) {

            fail("PLAYER DEAD");

            return;
        }

        if (p.getHealth() <= 6.0F) {

            fail("LOW HEALTH");

            return;
        }

        if (mc.currentScreen != null) {

            releaseForward(mc);

            s.status = "PAUSED";

            return;
        }

        ticks++;

        if (spearRetry > 0) {
            spearRetry--;
        }

        if (glideCooldown > 0) {
            glideCooldown--;
        }

        if (swapCooldown > 0) {
            swapCooldown--;
        }

        if (state != State.SEARCH
                && state != State.RECOVER) {

            if (!valid(mc, target)) {

                target = nearest(mc);

                if (target == null) {

                    if (p.isOnGround()) {

                        change(State.SEARCH);

                    } else {

                        change(State.RECOVER);
                    }

                    return;
                }
            }
        }

        /*
         * Reacquire only when target lock
         * is disabled.
         */

        if (!s.targetLock
                && target != null
                && ticks % 4 == 0
                && state != State.STRIKE
                && state != State.BURST
                && state != State.LUNGE_CHECK) {

            LivingEntity candidate = nearest(mc);

            if (candidate != null) {

                target = candidate;
            }
        }

        if (target != null) {

            updateTracking();
        }

        /*
         * Track actual time holding spear.
         */

        if (isSpear(p.getMainHandStack())) {

            spearHoldTicks++;

        } else {

            spearHoldTicks = 0;
        }

        if (state == State.TRACK
                || state == State.SPEAR
                || state == State.LUNGE_CHECK
                || state == State.GLIDE
                || state == State.DIVE) {

            flightTicks++;
        }

        switch (state) {

            case SEARCH:
                search(mc);
                break;

            case PREPARE:
                prepare(mc, p);
                break;

            case PEARL:
                pearl(mc, p);
                break;

            case WIND:
                wind(mc, p);
                break;

            case WAIT_LAUNCH:
                waitLaunch(mc, p);
                break;

            case TAKEOFF:
                takeoff(mc, p);
                break;

            case CLIMB:
                climb(mc, p);
                break;

            case TRACK:
                track(mc, p);
                break;

            case SPEAR:
                spear(mc, p);
                break;

            case LUNGE_CHECK:
                checkLunge(mc, p);
                break;

            case GLIDE:
                glide(mc, p);
                break;

            case DIVE:
                dive(mc, p);
                break;

            case STRIKE:
                strike(mc, p);
                break;

            case BURST:
                burst(mc, p);
                break;

            case RISE:
                rise(mc, p);
                break;

            case RECOVER:
                recover(mc, p);
                break;
        }
    }

    /*
     * TARGET SEARCH
     */

    private static void search(
            MinecraftClient mc
    ) {

        s.status = "FINDING TARGET";

        target = nearest(mc);

        if (target == null) {
            return;
        }

        updateTracking();

        chaining = false;

        resetFlight();

        change(State.PREPARE);
    }

    private static LivingEntity nearest(
            MinecraftClient mc
    ) {

        if (mc.player == null || mc.world == null) {
            return null;
        }

        ClientPlayerEntity p = mc.player;

        LivingEntity best = null;

        double bestScore = Double.MAX_VALUE;

        Box area = p.getBoundingBox().expand(
                s.detectionRange,
                80.0,
                s.detectionRange
        );

        for (LivingEntity entity :
                mc.world.getEntitiesByClass(
                        LivingEntity.class,
                        area,
                        e -> true
                )) {

            if (!valid(mc, entity)) {
                continue;
            }

            double dx = entity.getX() - p.getX();

            double dz = entity.getZ() - p.getZ();

            double horizontal = dx * dx + dz * dz;

            if (horizontal >
                    s.detectionRange * s.detectionRange) {

                continue;
            }

            double dy = entity.getY() - p.getY();

            double score = horizontal
                    + dy * dy * 0.20;

            if (score < bestScore) {

                bestScore = score;

                best = entity;
            }
        }

        return best;
    }

    private static boolean valid(
            MinecraftClient mc,
            LivingEntity entity
    ) {

        if (entity == null
                || mc.player == null
                || mc.world == null) {

            return false;
        }

        if (entity == mc.player
                || entity.isRemoved()
                || !entity.isAlive()
                || entity.isInvisible()) {

            return false;
        }

        if (mc.world.getEntityById(entity.getId())
                != entity) {

            return false;
        }

        if (mc.player.isTeammate(entity)) {

            return false;
        }

        if (entity instanceof PlayerEntity) {

            PlayerEntity player =
                    (PlayerEntity) entity;

            if (player.isCreative()
                    || player.isSpectator()) {

                return false;
            }

            return s.targetMode
                    != BotSettings.TargetMode.MOBS;
        }

        if (entity instanceof MobEntity) {

            return s.targetMode
                    != BotSettings.TargetMode.PLAYERS;
        }

        return false;
    }

    /*
     * SMOOTH MOVEMENT TRACKING
     */

    private static void updateTracking() {

        if (target == null) {
            return;
        }

        if (trackedTarget != target) {

            trackedTarget = target;

            lastTargetX = target.getX();
            lastTargetZ = target.getZ();

            targetMotionX = 0;
            targetMotionZ = 0;

            return;
        }

        double dx = target.getX() - lastTargetX;

        double dz = target.getZ() - lastTargetZ;

        lastTargetX = target.getX();

        lastTargetZ = target.getZ();

        /*
         * Ignore large teleport corrections.
         */

        if (Math.abs(dx) > 3.0
                || Math.abs(dz) > 3.0) {

            targetMotionX = 0;
            targetMotionZ = 0;

            return;
        }

        targetMotionX =
                targetMotionX * 0.55 + dx * 0.45;

        targetMotionZ =
                targetMotionZ * 0.55 + dz * 0.45;
    }

    /*
     * PREPARATION
     */

    private static void prepare(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "PREPARING";

        if (find(p, Items.MACE) < 0) {

            fail("NEED MACE");

            return;
        }

        resetFlight();

        if (!p.isOnGround()) {

            change(State.TRACK);

            return;
        }

        if (s.method == BotSettings.Method.ELYTRA) {

            if (!hasElytra(p)) {

                fail("NEED ELYTRA");

                return;
            }

            if (s.fireworkBoost
                    && find(p, Items.FIREWORK_ROCKET)
                    < 0) {

                fail("NEED ROCKETS");

                return;
            }

            launchY = p.getY();

            equipElytra(mc, p);

            change(State.TAKEOFF);

            return;
        }

        if (!s.autoPearl || !s.autoWindCharge) {

            fail("ENABLE PEARL WIND");

            return;
        }

        if (find(p, Items.ENDER_PEARL) < 0) {

            fail("NEED PEARL");

            return;
        }

        if (find(p, Items.WIND_CHARGE) < 0) {

            fail("NEED WIND CHARGE");

            return;
        }

        if (s.method == BotSettings.Method.SPEAR
                && s.autoSpear
                && distance(p) > CLOSE_RANGE
                && findSpear(p) < 0) {

            fail("NEED SPEAR");

            return;
        }

        if (s.autoChestplate) {

            equipChest(mc, p);
        }

        change(State.PEARL);
    }

    /*
     * UPWARD PEARL
     */

    private static void pearl(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        int slot = find(p, Items.ENDER_PEARL);

        if (slot < 0) {

            fail("NO PEARL");

            return;
        }

        if (!p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        faceTarget(p);

        p.setPitch(-90.0F);

        select(p, slot);

        s.status = "PEARL UP";

        if (ticks < 3) {
            return;
        }

        if (cooling(p, slot)) {

            s.status = "PEARL COOLDOWN";

            return;
        }

        launchY = p.getY();

        if (use(mc, p, slot)) {

            change(State.WIND);

            return;
        }

        if (ticks > 80) {

            fail("PEARL FAILED");
        }
    }

    /*
     * UPWARD WIND CHARGE
     */

    private static void wind(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        int slot = find(p, Items.WIND_CHARGE);

        if (slot < 0) {

            fail("NO WIND CHARGE");

            return;
        }

        p.setPitch(-90.0F);

        select(p, slot);

        s.status = "WIND UP";

        if (ticks < Math.max(
                1,
                s.pearlDelayTicks
        )) {

            return;
        }

        if (!cooling(p, slot)
                && use(mc, p, slot)) {

            change(State.WAIT_LAUNCH);

            return;
        }

        if (ticks > 15) {

            change(State.WAIT_LAUNCH);
        }
    }

    /*
     * EARLY SPEAR LOAD
     */

    private static void waitLaunch(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        double d = distance(p);

        if (s.method == BotSettings.Method.SPEAR
                && s.autoSpear
                && d > CLOSE_RANGE) {

            int slot = findSpear(p);

            if (slot >= 0) {

                select(p, slot);
            }

            aimSpear(p);

            s.status = "PRELOAD SPEAR";

        } else {

            mace(p);

            faceTarget(p);

            s.status = "WAIT LAUNCH";
        }

        if (!p.isOnGround()
                && p.getY() - launchY > 2.5) {

            failedLaunches = 0;

            s.launchCount++;

            change(State.TRACK);

            return;
        }

        if (ticks > 100) {

            failedLaunches++;

            if (failedLaunches >= 2) {

                fail("LAUNCH FAILED");

                return;
            }

            change(State.RECOVER);
        }
    }

    /*
     * CLASSIC TAKEOFF
     */

    private static void takeoff(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "TAKEOFF";

        equipElytra(mc, p);

        faceTarget(p);

        p.setPitch(-55.0F);

        if (p.isOnGround()) {

            if (ticks == 1 || ticks % 10 == 0) {

                p.jump();
            }

        } else {

            requestGlide(p);
        }

        if (p.isGliding()) {

            s.launchCount++;

            change(State.CLIMB);

            return;
        }

        if (ticks > 80) {

            change(State.RECOVER);
        }
    }

    private static void climb(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "CLIMBING";

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        if (!p.isGliding()) {

            requestGlide(p);

            if (ticks > 50) {

                change(State.RECOVER);
            }

            return;
        }

        faceTarget(p);

        if (s.combatMode
                == BotSettings.CombatMode.HIGH_DAMAGE) {

            p.setPitch(-70.0F);

        } else {

            p.setPitch(-55.0F);
        }

        if (!rocketUsed && s.fireworkBoost) {

            rocketUsed = rocket(mc, p);
        }

        if (p.getY() - launchY >= s.flightHeight
                || ticks > 90) {

            change(State.DIVE);
        }
    }

    /*
     * PRO TARGET TRACKING
     */

    private static void track(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        double d = distance(p);

        double h = height(p);

        s.status = "LOCK "
                + (int) d + "M";

        faceTarget(p);

        if (flightTicks > MAX_FLIGHT_TICKS) {

            change(State.RECOVER);

            return;
        }

        /*
         * METHOD 2
         */

        if (s.method == BotSettings.Method.PEARL) {

            beginDive(mc, p);

            return;
        }

        /*
         * METHOD 3
         */

        if (s.method == BotSettings.Method.GLIDE) {

            if (s.smartElytra
                    && d > s.glideDistance
                    && h > 4.0
                    && hasElytra(p)) {

                change(State.GLIDE);

            } else {

                beginDive(mc, p);
            }

            return;
        }

        /*
         * CLASSIC
         */

        if (s.method == BotSettings.Method.ELYTRA) {

            if (hasElytra(p) && h > 4.0) {

                change(State.GLIDE);

            } else {

                beginDive(mc, p);
            }

            return;
        }

        /*
         * PRO SPEAR
         */

        if (readyForMace(p)) {

            beginDive(mc, p);

            return;
        }

        if (canSpear(p)) {

            change(State.SPEAR);

            return;
        }

        if (s.smartElytra
                && hasElytra(p)
                && h > GLIDE_HEIGHT
                && d > CLOSE_RANGE) {

            change(State.GLIDE);

        } else {

            beginDive(mc, p);
        }
    }

    /*
     * SMART MACE DECISION
     */

    private static boolean readyForMace(
            ClientPlayerEntity p
    ) {

        double d = distance(p);

        if (d <= CLOSE_RANGE) {

            return true;
        }

        double speed = closingSpeed(p);

        /*
         * Only skip spear when the existing
         * motion is already carrying us close.
         */

        if (d < 7.0
                && speed > 0.55
                && d - speed * 2.5 < 3.0) {

            return true;
        }

        return false;
    }

    private static boolean canSpear(
            ClientPlayerEntity p
    ) {

        if (s.method != BotSettings.Method.SPEAR) {

            return false;
        }

        if (!s.autoSpear || findSpear(p) < 0) {

            return false;
        }

        if (spearAttempts >= MAX_LUNGE_ATTEMPTS) {

            return false;
        }

        if (flightTicks >= MAX_FLIGHT_TICKS) {

            return false;
        }

        if (height(p) < MIN_LUNGE_HEIGHT
                && p.getVelocity().y < 0) {

            return false;
        }

        return true;
    }

    /*
     * PRO MULTI-SPEAR
     */

    private static void spear(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        double d = distance(p);

        double h = height(p);

        if (readyForMace(p)) {

            beginDive(mc, p);

            return;
        }

        if (!canSpear(p)) {

            if (s.smartElytra
                    && hasElytra(p)
                    && h > GLIDE_HEIGHT
                    && d > CLOSE_RANGE
                    && flightTicks < MAX_FLIGHT_TICKS) {

                change(State.GLIDE);

            } else {

                beginDive(mc, p);
            }

            return;
        }

        int slot = findSpear(p);

        if (slot < 0) {

            change(State.TRACK);

            return;
        }

        /*
         * Do not repeatedly switch weapons.
         */

        if (!isSpear(p.getMainHandStack())) {

            select(p, slot);

            spearHoldTicks = 0;
        }

        aimSpear(p);

        float charge =
                p.getAttackCooldownProgress(0.0F);

        int percent = Math.min(
                100,
                (int) (charge * 100)
        );

        boolean loaded =
                charge >= 0.99F
                && spearHoldTicks >= 3
                && spearRetry == 0
                && !cooling(p, slot);

        s.status = "SPEAR "
                + percent + "% "
                + (int) d + "M";

        /*
         * GLIDE WHILE RECHARGING.
         * Never replace spear with mace
         * simply because charge is not ready.
         */

        if (!loaded) {

            if (d > s.spearDistance
                    && h > GLIDE_HEIGHT
                    && p.getVelocity().y < -0.25
                    && s.smartElytra
                    && s.autoChestplate
                    && hasElytra(p)
                    && glideCooldown == 0) {

                releaseForward(mc);

                equipElytra(mc, p);

                requestGlide(p);

                if (p.isGliding()) {

                    aimGlide(p);
                }

            } else if (!p.isGliding()) {

                steer(mc, p);
            }

            if (ticks > 100) {

                if (hasElytra(p)
                        && s.smartElytra
                        && h > GLIDE_HEIGHT) {

                    change(State.GLIDE);

                } else {

                    beginDive(mc, p);
                }
            }

            return;
        }

        /*
         * Loaded spear:
         * prepare a normal jab attempt.
         */

        releaseForward(mc);

        if (wearingElytra(p)) {

            if (!s.autoChestplate) {

                s.status = "ENABLE CHEST SWAP";

                if (ticks > 60) {

                    change(State.RECOVER);
                }

                return;
            }

            if (!equipChest(mc, p)) {

                if (findChest(p) < 0
                        && swapCooldown == 0) {

                    fail("NEED CHESTPLATE");
                }

                return;
            }

            glideCooldown = 8;

            return;
        }

        if (p.isGliding()) {

            if (ticks > 100) {

                change(State.RECOVER);
            }

            return;
        }

        /*
         * Keep the spear selected while
         * the armor swap completes.
         */

        if (swapCooldown > 0) {

            return;
        }

        if (!isSpear(p.getMainHandStack())) {

            return;
        }

        if (!aligned(p, 12.0F)) {

            s.status = "ALIGNING SPEAR";

            return;
        }

        if (readyForMace(p)) {

            beginDive(mc, p);

            return;
        }

        previousSpeed = closingSpeed(p);

        spearAttempts++;

        s.status = "LUNGE #"
                + spearAttempts;

        /*
         * Normal Minecraft jab input.
         * No cooldown bypass.
         */

        KeyBinding.onKeyPressed(
                KeyBindingHelper.getBoundKeyOf(
                        mc.options.attackKey
                )
        );

        spearRetry = 6;

        change(State.LUNGE_CHECK);
    }

    /*
     * CONTINUOUS LUNGE CHECK
     */

    private static void checkLunge(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        aimSpear(p);

        double d = distance(p);

        double speed = closingSpeed(p);

        s.status = "CHASE "
                + (int) d + "M";

        if (readyForMace(p)) {

            beginDive(mc, p);

            return;
        }

        /*
         * A speed increase is just an
         * indication, not proof of Lunge.
         */

        if (speed > previousSpeed + 0.18) {

            spearBoosts++;

            change(State.SPEAR);

            return;
        }

        /*
         * Do not permanently disable spear
         * after an unconfirmed attempt.
         */

        if (ticks >= 5) {

            change(State.SPEAR);
        }
    }

    /*
     * CONTROLLED ELYTRA APPROACH
     */

    private static void glide(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        double d = distance(p);

        double h = height(p);

        s.status = "GLIDE "
                + (int) d + "M";

        if (s.method == BotSettings.Method.PEARL) {

            beginDive(mc, p);

            return;
        }

        if (flightTicks > MAX_FLIGHT_TICKS
                || ticks > 180) {

            beginDive(mc, p);

            return;
        }

        if (h < 3.5) {

            beginDive(mc, p);

            return;
        }

        if (s.method == BotSettings.Method.SPEAR) {

            if (readyForMace(p)) {

                beginDive(mc, p);

                return;
            }

            int slot = findSpear(p);

            if (slot >= 0 && s.autoSpear) {

                select(p, slot);
            }

            if (canSpear(p)
                    && spearRetry == 0
                    && spearHoldTicks >= 3
                    && p.getAttackCooldownProgress(0.0F)
                    >= 0.99F
                    && !cooling(p, slot)) {

                change(State.SPEAR);

                return;
            }
        }

        if (s.method == BotSettings.Method.GLIDE
                && d <= s.glideDistance) {

            beginDive(mc, p);

            return;
        }

        if (!wearingElytra(p)) {

            equipElytra(mc, p);

            if (!hasElytra(p)) {

                beginDive(mc, p);

                return;
            }
        }

        if (!p.isGliding()) {

            faceTarget(p);

            p.setPitch(6.0F);

            requestGlide(p);

            if (ticks > 45) {

                beginDive(mc, p);
            }

            return;
        }

        /*
         * CLASSIC ELYTRA + FIREWORK
         */

        if (s.method == BotSettings.Method.ELYTRA) {

            aimMace(p, false);

            if (chaining
                    && s.fireworkBoost
                    && !rocketUsed
                    && h > 5.0
                    && p.getPitch() > 15.0F) {

                rocketUsed = rocket(mc, p);
            }

            if (d < 8.0
                    || h < 10.0
                    || ticks > 45) {

                change(State.DIVE);
            }

            return;
        }

        aimGlide(p);
    }

    /*
     * SWITCH TO MACE
     */

    private static void beginDive(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        releaseForward(mc);

        if (s.method != BotSettings.Method.ELYTRA
                && s.autoChestplate) {

            equipChest(mc, p);
        }

        mace(p);

        change(State.DIVE);
    }

    /*
     * PRO MACE APPROACH
     */

    private static void dive(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        double d = distance(p);

        double h = height(p);

        s.status = "MACE LOCK "
                + (int) d + "M";

        /*
         * Target escaped:
         * return to spear when possible.
         */

        if (s.method == BotSettings.Method.SPEAR
                && canSpear(p)
                && d > 6.5
                && h > 5.0
                && closingSpeed(p) < 0.4
                && ticks > 3) {

            change(State.SPEAR);

            return;
        }

        aimMace(p, false);

        double fallSpeed = Math.max(
                0.0,
                -p.getVelocity().y
        );

        double switchHeight = MathHelper.clamp(
                6.5 + fallSpeed * 2.8,
                6.5,
                16.0
        );

        if (s.autoChestplate
                && wearingElytra(p)) {

            if (s.method != BotSettings.Method.ELYTRA
                    || (d < 7.5 && h <= switchHeight)) {

                equipChest(mc, p);
            }
        }

        if (h < 18.0
                || s.method != BotSettings.Method.ELYTRA) {

            mace(p);
        }

        if (!p.isGliding()) {

            steer(mc, p);

        } else {

            releaseForward(mc);
        }

        if (d < 4.5
                && h < 5.5
                && p.getVelocity().y < 0) {

            change(State.STRIKE);

            return;
        }

        if (h < -2.0 || ticks > 220) {

            change(State.RECOVER);
        }
    }

    /*
     * FINAL MACE HIT
     */

    private static void strike(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        s.status = "SMASH LOCK";

        if (s.autoChestplate) {

            equipChest(mc, p);
        }

        mace(p);

        aimMace(p, true);

        if (distance(p) > 1.3) {

            steer(mc, p);

        } else {

            releaseForward(mc);
        }

        if (p.isGliding()) {

            if (ticks > 15) {

                change(State.RECOVER);
            }

            return;
        }

        if (!p.getMainHandStack().isOf(Items.MACE)) {

            if (ticks > 15) {

                fail("EQUIP MACE");
            }

            return;
        }

        if (distance(p) > 5.0) {

            change(State.DIVE);

            return;
        }

        if (p.getVelocity().y >= 0) {

            return;
        }

        if (p.fallDistance <= 1.5) {

            return;
        }

        if (!p.canSee(target)) {

            if (ticks > 25) {

                change(State.RECOVER);
            }

            return;
        }

        if (!canHit(p)) {

            if (ticks > 25 || height(p) < -1.5) {

                change(State.RECOVER);
            }

            return;
        }

        long now = System.currentTimeMillis();

        if (now - lastAttack < s.repeatDelay) {

            return;
        }

        releaseForward(mc);

        attackY = p.getY();

        mc.interactionManager.attackEntity(
                p,
                target
        );

        p.swingHand(Hand.MAIN_HAND);

        lastAttack = now;

        s.smashCount++;

        s.status = "MACE SMASH";

        change(State.BURST);
    }

    /*
     * WIND BURST III
     */

    private static void burst(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "CHECK BURST";

        if (s.windBurstChain
                && !p.isGliding()
                && p.getVelocity().y > 0.25) {

            chaining = true;

            resetFlight();

            s.chainCount++;

            change(State.RISE);

            return;
        }

        if (p.isOnGround() || ticks > 15) {

            change(State.RECOVER);
        }
    }

    private static void rise(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        double gained = p.getY() - attackY;

        double d = distance(p);

        s.status = "BURST "
                + (int) gained + "M";

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        /*
         * Track target immediately after
         * Wind Burst III launch.
         */

        if (s.method == BotSettings.Method.SPEAR
                && s.autoSpear
                && d > CLOSE_RANGE
                && findSpear(p) >= 0) {

            select(p, findSpear(p));

            aimSpear(p);

            s.status = "BURST PRELOAD";

        } else {

            mace(p);

            aimMace(p, false);
        }

        if (gained >= s.burstHeight
                || (ticks > 2
                && p.getVelocity().y <= 0)
                || ticks > 70) {

            change(State.TRACK);
        }
    }

    /*
     * RECOVERY
     */

    private static void recover(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        releaseForward(mc);

        s.status = "RECOVERING";

        mace(p);

        if (!p.isOnGround()) {

            if (ticks > 220) {

                fail("RECOVERY TIMEOUT");
            }

            return;
        }

        if (s.autoChestplate) {

            equipChest(mc, p);
        }

        if (!s.autoRepeat) {

            stop();

            return;
        }

        if (System.currentTimeMillis() - lastAttack
                < s.repeatDelay) {

            return;
        }

        chaining = false;

        resetFlight();

        if (s.targetLock && valid(mc, target)) {

            change(State.PREPARE);

        } else {

            change(State.SEARCH);
        }
    }

    /*
     * DISTANCE AND MOMENTUM
     */

    private static double distance(
            ClientPlayerEntity p
    ) {

        if (target == null) {

            return 999.0;
        }

        double dx = target.getX() - p.getX();

        double dz = target.getZ() - p.getZ();

        return Math.sqrt(dx * dx + dz * dz);
    }

    private static double height(
            ClientPlayerEntity p
    ) {

        if (target == null) {

            return 0;
        }

        return p.getY() - target.getY();
    }

    private static double closingSpeed(
            ClientPlayerEntity p
    ) {

        if (target == null) {

            return 0;
        }

        double d = distance(p);

        if (d < 0.001) {

            return 0;
        }

        double dx = target.getX() - p.getX();

        double dz = target.getZ() - p.getZ();

        Vec3d motion = p.getVelocity();

        double relativeX =
                motion.x - targetMotionX;

        double relativeZ =
                motion.z - targetMotionZ;

        return (relativeX * dx
                + relativeZ * dz) / d;
    }

    /*
     * PREDICTED TARGET COORDINATES
     */

    private static double predictedX(
            double time
    ) {

        if (!s.prediction) {

            return target.getX();
        }

        return target.getX()
                + MathHelper.clamp(
                targetMotionX * time,
                -5.0,
                5.0
        );
    }

    private static double predictedZ(
            double time
    ) {

        if (!s.prediction) {

            return target.getZ();
        }

        return target.getZ()
                + MathHelper.clamp(
                targetMotionZ * time,
                -5.0,
                5.0
        );
    }

    /*
     * LONG RANGE SPEAR AIM
     */

    private static void aimSpear(
            ClientPlayerEntity p
    ) {

        if (target == null) {

            return;
        }

        double d = distance(p);

        double h = height(p);

        double speed = Math.max(
                0.8,
                closingSpeed(p)
        );

        double lead = MathHelper.clamp(
                d / (speed + 1.0),
                1.0,
                10.0
        );

        double dx = predictedX(lead) - p.getX();

        double dz = predictedZ(lead) - p.getZ();

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        /*
         * Preserve horizontal momentum
         * at long distance.
         */

        float pitch;

        if (d > 25.0) {

            pitch = h < 9.0
                    ? -6.0F
                    : 0.0F;

        } else if (d > 15.0) {

            pitch = h < 7.0
                    ? -3.0F
                    : 3.0F;

        } else if (d > 8.0) {

            pitch = (float) MathHelper.clamp(
                    h * 0.55,
                    0.0,
                    10.0
            );

        } else {

            pitch = (float) MathHelper.clamp(
                    h * 1.2,
                    3.0,
                    18.0
            );
        }

        rotate(
                p,
                yaw,
                pitch,
                s.smartAim ? 180.0F : 65.0F
        );
    }

    /*
     * DIRECTION VALIDATION
     */

    private static boolean aligned(
            ClientPlayerEntity p,
            float tolerance
    ) {

        double d = distance(p);

        double speed = Math.max(
                0.8,
                closingSpeed(p)
        );

        double lead = MathHelper.clamp(
                d / (speed + 1.0),
                1.0,
                10.0
        );

        double dx = predictedX(lead) - p.getX();

        double dz = predictedZ(lead) - p.getZ();

        float desired = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        float error = MathHelper.wrapDegrees(
                desired - p.getYaw()
        );

        return Math.abs(error) <= tolerance;
    }

    /*
     * ELYTRA AIM
     */

    private static void aimGlide(
            ClientPlayerEntity p
    ) {

        double d = distance(p);

        double h = height(p);

        double lead = MathHelper.clamp(
                d / 2.0,
                1.0,
                9.0
        );

        double dx = predictedX(lead) - p.getX();

        double dz = predictedZ(lead) - p.getZ();

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        Vec3d velocity = p.getVelocity();

        double speed = Math.sqrt(
                velocity.x * velocity.x
                        + velocity.z * velocity.z
        );

        float pitch = s.glidePitch;

        if (s.method == BotSettings.Method.SPEAR) {

            pitch = d > 15.0 ? 3.0F : 10.0F;
        }

        if (speed > 1.2) {

            pitch = 0.0F;
        }

        if (speed > 1.6) {

            pitch = -8.0F;
        }

        if (h < 7.0 && d > 8.0) {

            pitch = Math.min(
                    pitch,
                    -3.0F
            );
        }

        rotate(p, yaw, pitch, 140.0F);
    }

    /*
     * PRO MACE AIM
     */

    private static void aimMace(
            ClientPlayerEntity p,
            boolean strike
    ) {

        if (target == null) {

            return;
        }

        Box box = target.getBoundingBox();

        Vec3d eye = p.getEyePos();

        double x = (box.minX + box.maxX) * 0.5;

        double y = (box.minY + box.maxY) * 0.5;

        double z = (box.minZ + box.maxZ) * 0.5;

        if (!strike && s.prediction) {

            double h = Math.max(
                    0.0,
                    height(p)
            );

            double fallSpeed = Math.max(
                    0.4,
                    -p.getVelocity().y
            );

            double time = MathHelper.clamp(
                    h / fallSpeed,
                    0.0,
                    7.0
            );

            if (distance(p) < 4.0) {

                time = Math.min(time, 1.5);
            }

            x = predictedX(time);

            z = predictedZ(time);

            if (p.isGliding()) {

                Vec3d own = p.getVelocity();

                x -= MathHelper.clamp(
                        own.x * 0.55,
                        -1.2,
                        1.2
                );

                z -= MathHelper.clamp(
                        own.z * 0.55,
                        -1.2,
                        1.2
                );
            }
        }

        if (strike) {

            /*
             * Aim inside the target hitbox,
             * not at the target's feet.
             */

            double insetX = Math.min(
                    0.08,
                    (box.maxX - box.minX) * 0.2
            );

            double insetZ = Math.min(
                    0.08,
                    (box.maxZ - box.minZ) * 0.2
            );

            double insetY = Math.min(
                    0.08,
                    (box.maxY - box.minY) * 0.2
            );

            x = MathHelper.clamp(
                    eye.x,
                    box.minX + insetX,
                    box.maxX - insetX
            );

            y = MathHelper.clamp(
                    eye.y,
                    box.minY + insetY,
                    box.maxY - insetY
            );

            z = MathHelper.clamp(
                    eye.z,
                    box.minZ + insetZ,
                    box.maxZ - insetZ
            );
        }

        double dx = x - eye.x;

        double dy = y - eye.y;

        double dz = z - eye.z;

        double horizontal = Math.sqrt(
                dx * dx + dz * dz
        );

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        float pitch = (float) -Math.toDegrees(
                Math.atan2(dy, horizontal)
        );

        float speed = s.smartAim
                ? 160.0F
                : 55.0F;

        if (strike) {

            speed = 180.0F;
        }

        rotate(p, yaw, pitch, speed);
    }

    private static void faceTarget(
            ClientPlayerEntity p
    ) {

        if (target == null) {

            return;
        }

        double dx = predictedX(2.0) - p.getX();

        double dz = predictedZ(2.0) - p.getZ();

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        rotate(
                p,
                yaw,
                p.getPitch(),
                s.smartAim ? 180.0F : 60.0F
        );
    }

    private static void rotate(
            ClientPlayerEntity p,
            float yaw,
            float pitch,
            float speed
    ) {

        float difference = MathHelper.wrapDegrees(
                yaw - p.getYaw()
        );

        float yawMove = MathHelper.clamp(
                difference,
                -speed,
                speed
        );

        float pitchMove = MathHelper.clamp(
                pitch - p.getPitch(),
                -speed,
                speed
        );

        p.setYaw(p.getYaw() + yawMove);

        p.setPitch(
                MathHelper.clamp(
                        p.getPitch() + pitchMove,
                        -90.0F,
                        90.0F
                )
        );
    }

    /*
     * NORMAL REACH VALIDATION
     */

    private static boolean canHit(
            ClientPlayerEntity p
    ) {

        if (target == null) {

            return false;
        }

        Vec3d eye = p.getEyePos();

        Box box = target.getBoundingBox();

        Vec3d direction = p.getRotationVec(1.0F);

        Vec3d end = eye.add(
                direction.multiply(
                        p.getEntityInteractionRange()
                )
        );

        return box.contains(eye)
                || box.raycast(eye, end).isPresent();
    }

    /*
     * MOMENTUM CONTROL
     */

    private static void steer(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (target == null || p.isGliding()) {

            releaseForward(mc);

            return;
        }

        double d = distance(p);

        double speed = closingSpeed(p);

        double desired;

        if (d > 15.0) {

            desired = 1.35;

        } else if (d > 8.0) {

            desired = 1.0;

        } else if (d > 4.0) {

            desired = 0.65;

        } else {

            desired = d * 0.18;
        }

        if (d > 0.9
                && height(p) > 0.5
                && speed < desired) {

            if (!mc.options.forwardKey.isPressed()) {

                mc.options.forwardKey.setPressed(true);

                forwardControlled = true;
            }

        } else {

            releaseForward(mc);
        }
    }

    private static void releaseForward(
            MinecraftClient mc
    ) {

        if (forwardControlled
                && mc != null
                && mc.options != null) {

            mc.options.forwardKey.setPressed(false);
        }

        forwardControlled = false;
    }

    /*
     * ITEM SEARCH
     */

    private static int find(
            ClientPlayerEntity p,
            Item item
    ) {

        for (int i = 0; i < 9; i++) {

            ItemStack stack =
                    p.getInventory().getStack(i);

            if (stack.isOf(item)) {

                return i;
            }
        }

        return -1;
    }

    private static boolean isSpear(
            ItemStack stack
    ) {

        if (stack == null || stack.isEmpty()) {

            return false;
        }

        String name = Registries.ITEM
                .getId(stack.getItem())
                .getPath();

        return name.endsWith("_spear")
                || name.equals("spear");
    }

    private static int findSpear(
            ClientPlayerEntity p
    ) {

        for (int i = 0; i < 9; i++) {

            if (isSpear(
                    p.getInventory().getStack(i)
            )) {

                return i;
            }
        }

        return -1;
    }

    private static int findChest(
            ClientPlayerEntity p
    ) {

        for (int i = 0; i < 9; i++) {

            ItemStack stack =
                    p.getInventory().getStack(i);

            if (stack.isEmpty()) {

                continue;
            }

            String name = Registries.ITEM
                    .getId(stack.getItem())
                    .getPath();

            if (name.endsWith("_chestplate")) {

                return i;
            }
        }

        return -1;
    }

    private static void select(
            ClientPlayerEntity p,
            int slot
    ) {

        if (slot >= 0 && slot < 9) {

            p.getInventory().setSelectedSlot(slot);
        }
    }

    private static void mace(
            ClientPlayerEntity p
    ) {

        if (!s.autoMace) {

            return;
        }

        if (p.getMainHandStack().isOf(Items.MACE)) {

            return;
        }

        int slot = find(p, Items.MACE);

        if (slot >= 0) {

            select(p, slot);
        }
    }

    /*
     * ITEM COOLDOWN
     */

    private static boolean cooling(
            ClientPlayerEntity p,
            int slot
    ) {

        if (slot < 0 || slot >= 9) {

            return true;
        }

        return p.getItemCooldownManager()
                .isCoolingDown(
                        p.getInventory().getStack(slot)
                );
    }

    /*
     * ITEM INTERACTION
     */

    private static boolean use(
            MinecraftClient mc,
            ClientPlayerEntity p,
            int slot
    ) {

        if (slot < 0
                || slot >= 9
                || mc.interactionManager == null) {

            return false;
        }

        ItemStack stack =
                p.getInventory().getStack(slot);

        if (stack.isEmpty()) {

            return false;
        }

        if (stack.isOf(Items.FIREWORK_ROCKET)
                && s.method
                != BotSettings.Method.ELYTRA) {

            return false;
        }

        if (cooling(p, slot)) {

            return false;
        }

        select(p, slot);

        boolean accepted =
                mc.interactionManager.interactItem(
                        p,
                        Hand.MAIN_HAND
                ).isAccepted();

        if (accepted) {

            p.swingHand(Hand.MAIN_HAND);
        }

        return accepted;
    }

    /*
     * ELYTRA AND ARMOR
     */

    private static boolean wearingElytra(
            ClientPlayerEntity p
    ) {

        return p.getEquippedStack(
                EquipmentSlot.CHEST
        ).isOf(Items.ELYTRA);
    }

    private static boolean hasElytra(
            ClientPlayerEntity p
    ) {

        return wearingElytra(p)
                || find(p, Items.ELYTRA) >= 0;
    }

    private static boolean equipElytra(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (s.method == BotSettings.Method.PEARL) {

            return false;
        }

        if (wearingElytra(p)) {

            return true;
        }

        int slot = find(p, Items.ELYTRA);

        if (slot < 0) {

            return false;
        }

        return swap(mc, p, slot);
    }

    private static boolean equipChest(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        ItemStack current = p.getEquippedStack(
                EquipmentSlot.CHEST
        );

        if (!current.isEmpty()) {

            String name = Registries.ITEM
                    .getId(current.getItem())
                    .getPath();

            if (name.endsWith("_chestplate")) {

                return true;
            }
        }

        int slot = findChest(p);

        if (slot < 0) {

            return false;
        }

        return swap(mc, p, slot);
    }

    private static boolean swap(
            MinecraftClient mc,
            ClientPlayerEntity p,
            int slot
    ) {

        if (slot < 0
                || slot >= 9
                || mc.interactionManager == null) {

            return false;
        }

        if (swapCooldown > 0) {

            return false;
        }

        if (p.currentScreenHandler
                != p.playerScreenHandler) {

            return false;
        }

        mc.interactionManager.clickSlot(
                p.playerScreenHandler.syncId,
                6,
                slot,
                SlotActionType.SWAP,
                p
        );

        swapCooldown = 2;

        return true;
    }

    /*
     * NORMAL ELYTRA GLIDE
     */

    private static void requestGlide(
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()
                || p.isGliding()
                || !wearingElytra(p)
                || p.getVelocity().y >= 0) {

            return;
        }

        if (glideCooldown > 0) {

            return;
        }

        p.networkHandler.sendPacket(
                new ClientCommandC2SPacket(
                        p,
                        ClientCommandC2SPacket.Mode
                                .START_FALL_FLYING
                )
        );

        glideCooldown = 3;
    }

    /*
     * CLASSIC FIREWORK BOOST
     */

    private static boolean rocket(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (s.method != BotSettings.Method.ELYTRA
                || !s.fireworkBoost
                || !p.isGliding()) {

            return false;
        }

        long now = System.currentTimeMillis();

        if (now - lastRocket < s.fireworkDelay) {

            return false;
        }

        int slot = find(
                p,
                Items.FIREWORK_ROCKET
        );

        if (slot < 0) {

            return false;
        }

        if (use(mc, p, slot)) {

            lastRocket = now;

            return true;
        }

        return false;
    }
}
