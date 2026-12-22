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

import java.util.HashSet;
import java.util.Set;

public final class CombatManager {

    private CombatManager() {
    }

    /*
     * MACEPVP BOT V4.2
     * FIXED LUNGE & PEARL-WIND INTERCEPT
     */

    private static final BotSettings s =
            MaceBotClient.SETTINGS;

    public enum LaunchMode {
        SINGLE,
        DOUBLE
    }

    public static LaunchMode launchMode =
            LaunchMode.SINGLE;

    public static boolean projectileTracking = true;

    public static boolean momentumControl = true;

    public static boolean adaptivePrediction = true;

    public static boolean heightAdvantage = true;

    public static int confirmedTeleports = 0;

    public static int failedCombinations = 0;

    public static int lungeAttempts = 0;

    public static int heightRelaunches = 0;

    public static void cycleLaunchMode() {

        if (s.enabled) {
            stop();
        }

        launchMode = launchMode == LaunchMode.SINGLE
                ? LaunchMode.DOUBLE
                : LaunchMode.SINGLE;
    }

    private enum State {

        SEARCH,
        PREPARE,

        LAUNCH_READY,
        THROW_PEARL,
        THROW_WIND,
        CHECK_TELEPORT,

        SECOND_READY,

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

    private static State state = State.SEARCH;

    private static LivingEntity target;
    private static LivingEntity previousTarget;

    private static Entity trackedPearl;

    private static final Set<Integer> oldPearls =
            new HashSet<>();

    private static int timer;
    private static int airborneTicks;

    private static int launchNumber;
    private static int failedLaunches;
    private static int relaunchCount;

    private static int spearAttempts;
    private static int spearHold;
    private static int fullChargeTicks;
    private static int spearRetry;

    private static int glideDelay;
    private static int swapDelay;

    private static int alignedTicks;

    private static long lastAttack;
    private static long lastRocket;

    private static double launchY;
    private static double attackY;
    private static double previousPlayerY;

    private static double lastX;
    private static double lastY;
    private static double lastZ;

    private static double motionX;
    private static double motionY;
    private static double motionZ;

    private static double accelerationX;
    private static double accelerationZ;

    private static double previousClosingSpeed;

    private static boolean chaining;
    private static boolean rocketUsed;
    private static boolean airborneRelaunch;
    private static boolean attackKeyOwned;
    private static boolean lungeRetried;

    private static boolean forwardOwned;
    private static boolean leftOwned;
    private static boolean rightOwned;
    private static boolean backOwned;

    private static final double CLOSE = 3.8;

    private static final int MAX_FLIGHT = 320;

    private static final int MAX_SPEARS = 16;

    private static final int MAX_RELAUNCHES = 3;

    /*
     * CONTROLS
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

        releaseMovement(mc);
        releaseAttack(mc);

        target = null;
        previousTarget = null;
        trackedPearl = null;

        oldPearls.clear();

        s.enabled = true;

        timer = 0;
        failedLaunches = 0;
        launchNumber = 0;
        relaunchCount = 0;

        lastAttack = 0;
        lastRocket = 0;

        previousPlayerY = mc.player.getY();

        chaining = false;
        airborneRelaunch = false;

        resetFlight();

        state = State.SEARCH;

        s.status = "SEARCHING";
    }

    public static void stop() {

        MinecraftClient mc =
                MinecraftClient.getInstance();

        releaseMovement(mc);
        releaseAttack(mc);

        s.enabled = false;

        target = null;
        previousTarget = null;
        trackedPearl = null;

        oldPearls.clear();

        resetFlight();

        timer = 0;
        relaunchCount = 0;
        airborneRelaunch = false;

        state = State.SEARCH;

        s.status = "STOPPED";
    }

    private static void fail(String reason) {

        stop();

        s.status = reason;
    }

    private static void change(State next) {

        releaseMovement(
                MinecraftClient.getInstance()
        );

        state = next;

        timer = 0;

        alignedTicks = 0;
    }

    private static void resetFlight() {

        airborneTicks = 0;

        spearAttempts = 0;
        spearHold = 0;
        fullChargeTicks = 0;
        spearRetry = 0;

        glideDelay = 0;
        swapDelay = 0;

        alignedTicks = 0;

        previousClosingSpeed = 0;

        rocketUsed = false;
        lungeRetried = false;
    }

    /*
     * MAIN TICK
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

            releaseMovement(mc);
            releaseAttack(mc);

            previousPlayerY = p.getY();

            s.status = "PAUSED";

            return;
        }

        timer++;

        if (spearRetry > 0) {
            spearRetry--;
        }

        if (glideDelay > 0) {
            glideDelay--;
        }

        if (swapDelay > 0) {
            swapDelay--;
        }

        if (isSpear(p.getMainHandStack())) {

            spearHold++;

            if (p.getAttackCooldownProgress(0.0F) >= 1.0F) {
                fullChargeTicks++;
            } else {
                fullChargeTicks = 0;
            }

        } else {

            spearHold = 0;
            fullChargeTicks = 0;
        }

        if (state != State.SEARCH
                && state != State.RECOVER) {

            if (!valid(mc, target)) {

                target = nearest(mc);

                if (target == null) {

                    releaseAttack(mc);

                    if (p.isOnGround()) {
                        change(State.SEARCH);
                    } else {
                        change(State.RECOVER);
                    }

                    previousPlayerY = p.getY();

                    return;
                }
            }
        }

        if (!s.targetLock
                && target != null
                && timer % 4 == 0
                && state != State.STRIKE
                && state != State.BURST) {

            LivingEntity candidate = nearest(mc);

            if (candidate != null) {
                target = candidate;
            }
        }

        if (target != null) {

            updateTracking();
        }

        if (state == State.TRACK
                || state == State.SPEAR
                || state == State.LUNGE
                || state == State.GLIDE
                || state == State.DIVE) {

            airborneTicks++;
        }

        switch (state) {

            case SEARCH:
                search(mc);
                break;

            case PREPARE:
                prepare(mc, p);
                break;

            case LAUNCH_READY:
                launchReady(mc, p);
                break;

            case THROW_PEARL:
                throwPearl(mc, p);
                break;

            case THROW_WIND:
                throwWind(mc, p);
                break;

            case CHECK_TELEPORT:
                checkTeleport(mc, p);
                break;

            case SECOND_READY:
                secondReady(mc, p);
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

            case LUNGE:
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

        previousPlayerY = p.getY();
    }

    /*
     * TARGET SEARCH
     */

    private static void search(MinecraftClient mc) {

        s.status = "SEARCHING";

        target = nearest(mc);

        if (target == null) {
            return;
        }

        updateTracking();

        resetFlight();

        relaunchCount = 0;

        chaining = false;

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

        double bestDistance = Double.MAX_VALUE;

        Box area = p.getBoundingBox().expand(
                s.detectionRange,
                120.0,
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

            double d = dx * dx + dz * dz;

            if (d > s.detectionRange
                    * s.detectionRange) {

                continue;
            }

            if (d < bestDistance) {

                bestDistance = d;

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
                || !entity.isAlive()
                || entity.isRemoved()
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

        if (entity instanceof PlayerEntity player) {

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
     * ADVANCED TARGET TRACKING
     */

    private static void updateTracking() {

        if (target == null) {
            return;
        }

        if (previousTarget != target) {

            previousTarget = target;

            lastX = target.getX();
            lastY = target.getY();
            lastZ = target.getZ();

            motionX = 0;
            motionY = 0;
            motionZ = 0;

            accelerationX = 0;
            accelerationZ = 0;

            return;
        }

        double dx = target.getX() - lastX;

        double dy = target.getY() - lastY;

        double dz = target.getZ() - lastZ;

        lastX = target.getX();
        lastY = target.getY();
        lastZ = target.getZ();

        if (Math.abs(dx) > 4.0
                || Math.abs(dz) > 4.0
                || Math.abs(dy) > 5.0) {

            motionX = 0;
            motionY = 0;
            motionZ = 0;

            accelerationX = 0;
            accelerationZ = 0;

            return;
        }

        double oldX = motionX;

        double oldZ = motionZ;

        double alignment = dx * motionX
                + dz * motionZ;

        double smoothing = 0.48;

        if (adaptivePrediction) {

            if (alignment < 0) {
                smoothing = 0.85;
            }

            if (dx * dx + dz * dz < 0.0001) {
                smoothing = 0.72;
            }
        }

        motionX += (dx - motionX) * smoothing;

        motionZ += (dz - motionZ) * smoothing;

        motionY += (dy - motionY) * 0.65;

        accelerationX = MathHelper.clamp(
                motionX - oldX,
                -0.05,
                0.05
        );

        accelerationZ = MathHelper.clamp(
                motionZ - oldZ,
                -0.05,
                0.05
        );
    }

    /*
     * INTERCEPTION CALCULATION
     */

    private static double interceptTime(
            ClientPlayerEntity p,
            double speed
    ) {

        if (!s.prediction || target == null) {
            return 0;
        }

        double dx = target.getX() - p.getX();

        double dz = target.getZ() - p.getZ();

        double a = motionX * motionX
                + motionZ * motionZ
                - speed * speed;

        double b = 2.0 * (
                dx * motionX + dz * motionZ
        );

        double c = dx * dx + dz * dz;

        double time = Math.sqrt(c)
                / Math.max(0.3, speed);

        if (Math.abs(a) > 0.00001) {

            double discriminant = b * b - 4 * a * c;

            if (discriminant >= 0) {

                double root = Math.sqrt(discriminant);

                double t1 = (-b - root) / (2 * a);

                double t2 = (-b + root) / (2 * a);

                if (t1 > 0 && t2 > 0) {

                    time = Math.min(t1, t2);

                } else if (t1 > 0) {

                    time = t1;

                } else if (t2 > 0) {

                    time = t2;
                }
            }
        } else if (Math.abs(b) > 0.00001) {

            double t = -c / b;

            if (t > 0) {
                time = t;
            }
        }

        return MathHelper.clamp(
                time,
                0.0,
                14.0
        );
    }

    private static double estimateFallTime(
            ClientPlayerEntity p
    ) {

        if (!s.prediction || target == null) {
            return 0;
        }

        double h = Math.max(0.0, height(p));

        double downward = Math.max(
                0.0,
                -p.getVelocity().y
        );

        double time = (
                Math.sqrt(
                        downward * downward
                                + 0.16 * h
                ) - downward
        ) / 0.08;

        time = MathHelper.clamp(
                time,
                0.0,
                12.0
        );

        if (p.isGliding()) {

            Vec3d v = p.getVelocity();

            double speed = Math.sqrt(
                    v.x * v.x + v.z * v.z
            );

            time = interceptTime(
                    p,
                    Math.max(0.8, speed)
            );
        }

        if (distance(p) < 4.0) {

            time = Math.min(time, 2.0);
        }

        return time;
    }

    private static double predictedX(double time) {

        if (!s.prediction) {
            return target.getX();
        }

        double offset = motionX * time;

        if (adaptivePrediction) {

            double t = Math.min(time, 3.0);

            offset += accelerationX * t * t * 0.25;
        }

        return target.getX()
                + MathHelper.clamp(
                offset,
                -7.0,
                7.0
        );
    }

    private static double predictedZ(double time) {

        if (!s.prediction) {
            return target.getZ();
        }

        double offset = motionZ * time;

        if (adaptivePrediction) {

            double t = Math.min(time, 3.0);

            offset += accelerationZ * t * t * 0.25;
        }

        return target.getZ()
                + MathHelper.clamp(
                offset,
                -7.0,
                7.0
        );
    }

    private static double predictedY(double time) {

        if (!s.prediction) {
            return target.getY();
        }

        double limit = target.isGliding() || motionY > 0.12
                ? 4.0
                : 1.5;

        return target.getY()
                + MathHelper.clamp(
                motionY * Math.min(time, 5.0),
                -limit,
                limit
        );
    }

    /*
     * HEIGHT ADVANTAGE CHECKS
     */

    private static boolean targetIsHigher(
            ClientPlayerEntity p,
            double minMargin
    ) {

        if (target == null) {
            return false;
        }

        double expectedTargetY = predictedY(4.0);

        double margin = minMargin;

        if (target.isGliding() || motionY > 0.12) {

            margin += 2.0;
        }

        if (p.getY() >= expectedTargetY + margin) {

            return false;
        }

        if (distance(p) < 3.4
                && p.getY() >= target.getY() + 1.8
                && p.fallDistance > 1.5
                && p.getVelocity().y < -0.25) {

            return false;
        }

        return true;
    }

    private static boolean tryHeightRelaunch(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (!heightAdvantage || target == null) {
            return false;
        }

        if (p.isOnGround()) {
            return false;
        }

        if (s.method == BotSettings.Method.ELYTRA) {

            if (!targetIsHigher(p, 4.0)) {
                return false;
            }

            if (!hasElytra(p)
                    || !s.fireworkBoost
                    || find(p, Items.FIREWORK_ROCKET) < 0) {

                return false;
            }

            equipElytra(mc, p);

            launchY = p.getY();

            rocketUsed = false;

            relaunchCount++;

            heightRelaunches++;

            s.status = "CLIMB ABOVE";

            change(State.CLIMB);

            return true;
        }

        if (!s.usesPearl()
                || !s.autoPearl
                || !s.autoWindCharge) {

            return false;
        }

        if (relaunchCount >= MAX_RELAUNCHES) {
            return false;
        }

        if (!targetIsHigher(p, 3.0)) {
            return false;
        }

        /*
         * If falling fast in mid-air, Wind Charge
         * inherits more downward speed than Pearl.
         */

        if (p.getVelocity().y < -0.40) {
            return false;
        }

        int pearl = find(p, Items.ENDER_PEARL);

        int wind = find(p, Items.WIND_CHARGE);

        if (pearl < 0 || wind < 0) {
            return false;
        }

        if (cooling(p, pearl) || cooling(p, wind)) {
            return false;
        }

        if (s.autoChestplate && wearingElytra(p)) {

            if (!equipChest(mc, p)) {
                return false;
            }
        }

        airborneRelaunch = true;

        launchNumber = 0;

        relaunchCount++;

        heightRelaunches++;

        s.status = "RELAUNCH UP";

        change(State.THROW_PEARL);

        return true;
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

        launchNumber = 0;

        relaunchCount = 0;

        airborneRelaunch = false;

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

        int needed = launchMode == LaunchMode.DOUBLE
                ? 2 : 1;

        if (count(p, Items.ENDER_PEARL) < needed) {

            fail("NEED " + needed + " PEARLS");

            return;
        }

        if (count(p, Items.WIND_CHARGE) < needed) {

            fail("NEED " + needed + " WIND");

            return;
        }

        if (s.autoChestplate) {

            equipChest(mc, p);
        }

        change(State.LAUNCH_READY);
    }

    /*
     * PEARL COMBINATION
     */

    private static void launchReady(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        releaseMovement(mc);

        int pearl = find(p, Items.ENDER_PEARL);

        int wind = find(p, Items.WIND_CHARGE);

        if (pearl < 0 || wind < 0) {

            if (airborneRelaunch) {

                airborneRelaunch = false;

                change(State.TRACK);

            } else {

                fail("MISSING PEARL WIND");
            }

            return;
        }

        if (!airborneRelaunch
                && launchNumber == 0
                && !p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        if ((airborneRelaunch || launchNumber > 0)
                && p.isOnGround()) {

            airborneRelaunch = false;

            change(State.RECOVER);

            return;
        }

        if (wearingElytra(p) && s.autoChestplate) {

            equipChest(mc, p);
        }

        select(p, pearl);

        p.setPitch(-90.0F);

        s.status = (airborneRelaunch ? "AIR TP " : "TP ")
                + (launchNumber + 1)
                + " READY";

        if (cooling(p, pearl)
                || cooling(p, wind)) {

            s.status = "ITEM COOLDOWN";

            if ((airborneRelaunch || launchNumber > 0)
                    && (timer > 45 || height(p) < 2.0)) {

                airborneRelaunch = false;

                change(State.TRACK);
            }

            return;
        }

        /*
         * Wait for ground movement to settle so
         * the Pearl doesn't inherit horizontal drift.
         */

        if (p.isOnGround()) {

            Vec3d v = p.getVelocity();

            double horizontalSpeed = Math.sqrt(
                    v.x * v.x + v.z * v.z
            );

            if (horizontalSpeed > 0.03 && timer < 10) {
                return;
            }
        }

        if (timer >= 2) {

            change(State.THROW_PEARL);
        }
    }

    private static void throwPearl(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        releaseMovement(mc);

        int pearl = find(p, Items.ENDER_PEARL);

        int wind = find(p, Items.WIND_CHARGE);

        if (pearl < 0 || wind < 0) {

            if (airborneRelaunch) {

                airborneRelaunch = false;

                change(State.TRACK);

            } else {

                fail("MISSING COMBO ITEMS");
            }

            return;
        }

        p.setPitch(-90.0F);

        select(p, pearl);

        if (cooling(p, pearl)
                || cooling(p, wind)) {

            change(State.LAUNCH_READY);

            return;
        }

        if ((airborneRelaunch || launchNumber > 0)
                && p.isOnGround()) {

            airborneRelaunch = false;

            change(State.RECOVER);

            return;
        }

        oldPearls.clear();

        trackedPearl = null;

        for (Entity entity :
                mc.world.getEntitiesByClass(
                        Entity.class,
                        p.getBoundingBox().expand(40.0),
                        e -> true
                )) {

            if (ownPearl(entity, p)) {

                oldPearls.add(entity.getId());
            }
        }

        launchY = p.getY();

        s.status = "PEARL UP "
                + (launchNumber + 1);

        if (use(mc, p, pearl)) {

            change(State.THROW_WIND);

            return;
        }

        if (timer > 15) {

            if (airborneRelaunch) {

                airborneRelaunch = false;

                change(State.TRACK);

            } else {

                fail("PEARL FAILED");
            }
        }
    }

    private static boolean ownPearl(
            Entity entity,
            ClientPlayerEntity p
    ) {

        if (entity == null || entity.isRemoved()) {

            return false;
        }

        String id = Registries.ENTITY_TYPE
                .getId(entity.getType())
                .getPath();

        if (!id.equals("ender_pearl")) {

            return false;
        }

        if (entity instanceof ProjectileEntity projectile) {

            return projectile.getOwner() == p;
        }

        return false;
    }

    private static Entity locatePearl(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        Entity best = null;

        double closest = Double.MAX_VALUE;

        for (Entity entity :
                mc.world.getEntitiesByClass(
                        Entity.class,
                        p.getBoundingBox().expand(
                                12.0,
                                55.0,
                                12.0
                        ),
                        e -> true
                )) {

            if (!ownPearl(entity, p)) {
                continue;
            }

            if (oldPearls.contains(entity.getId())) {
                continue;
            }

            if (entity.getY() <= p.getEyePos().y - 0.5) {
                continue;
            }

            double dx = entity.getX() - p.getX();

            double dz = entity.getZ() - p.getZ();

            double d = dx * dx + dz * dz;

            if (d < closest) {

                closest = d;

                best = entity;
            }
        }

        return best;
    }

    private static void aimPearl(
            ClientPlayerEntity p,
            Entity pearl
    ) {

        if (pearl == null || pearl.isRemoved()) {

            p.setPitch(-90.0F);

            return;
        }

        Vec3d eye = p.getEyePos();

        Vec3d motion = pearl.getVelocity();

        Vec3d own = p.getVelocity();

        double dyNow = pearl.getY() - eye.y;

        double closingY = Math.max(
                0.15,
                1.5 + own.y - motion.y
        );

        double estTime = MathHelper.clamp(
                dyNow / closingY + 1.5,
                2.0,
                10.0
        );

        double futureX = pearl.getX() + motion.x * estTime;

        double futureY = pearl.getY()
                + motion.y * estTime
                - 0.5 * 0.03 * estTime * estTime;

        double futureZ = pearl.getZ() + motion.z * estTime;

        double desiredVx =
                (futureX - eye.x) / estTime - own.x;

        double desiredVy =
                (futureY - eye.y) / estTime - own.y;

        double desiredVz =
                (futureZ - eye.z) / estTime - own.z;

        if (desiredVy <= 0.1) {

            p.setPitch(-90.0F);

            return;
        }

        double horizontal = Math.sqrt(
                desiredVx * desiredVx + desiredVz * desiredVz
        );

        if (horizontal < 0.01) {

            p.setPitch(-90.0F);

            return;
        }

        float yaw = (float) Math.toDegrees(
                Math.atan2(desiredVz, desiredVx)
        ) - 90.0F;

        float pitch = (float) -Math.toDegrees(
                Math.atan2(desiredVy, horizontal)
        );

        pitch = MathHelper.clamp(
                pitch,
                -90.0F,
                -68.0F
        );

        rotate(p, yaw, pitch, 180.0F);
    }

    private static void throwWind(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        releaseMovement(mc);

        int slot = find(p, Items.WIND_CHARGE);

        if (slot < 0) {

            if (airborneRelaunch) {

                airborneRelaunch = false;

                change(State.TRACK);

            } else {

                fail("NEED WIND CHARGE");
            }

            return;
        }

        select(p, slot);

        if (projectileTracking) {

            if (trackedPearl == null
                    || trackedPearl.isRemoved()) {

                trackedPearl = locatePearl(mc, p);
            }

            aimPearl(p, trackedPearl);

        } else {

            p.setPitch(-90.0F);
        }

        s.status = trackedPearl != null
                ? "PEARL TRACKED"
                : "WIND UP";

        int requiredDelay = Math.max(1, s.pearlDelayTicks);

        if (airborneRelaunch || launchNumber > 0) {

            requiredDelay = 1;
        }

        if (timer < requiredDelay) {

            return;
        }

        /*
         * Give client up to 3 extra ticks to receive
         * the Pearl entity before shooting Wind Charge.
         */

        if (projectileTracking
                && trackedPearl == null
                && timer < requiredDelay + 3) {

            s.status = "WAITING PEARL";

            return;
        }

        if (cooling(p, slot)) {

            if (timer > 14) {

                change(State.CHECK_TELEPORT);
            }

            return;
        }

        if (use(mc, p, slot)) {

            change(State.CHECK_TELEPORT);

            return;
        }

        if (timer > 14) {

            change(State.CHECK_TELEPORT);
        }
    }

    /*
     * CONFIRM UPWARD TELEPORT
     */

    private static void checkTeleport(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        double gain = p.getY() - launchY;

        double jump = p.getY() - previousPlayerY;

        s.status = "CHECK TP "
                + (launchNumber + 1);

        if (s.method == BotSettings.Method.SPEAR
                && s.autoSpear
                && distance(p) > CLOSE) {

            int slot = findSpear(p);

            if (slot >= 0) {

                select(p, slot);
            }

            aimSpear(p);

        } else {

            mace(p);

            faceTarget(p);
        }

        boolean upwardTeleport =
                !p.isOnGround()
                && (jump > 2.2
                || (gain > 2.5 && jump > 1.5)
                || gain > 5.5);

        if (upwardTeleport) {

            launchNumber++;

            confirmedTeleports++;

            failedLaunches = 0;

            trackedPearl = null;

            oldPearls.clear();

            if (launchMode == LaunchMode.DOUBLE
                    && launchNumber == 1
                    && (!airborneRelaunch
                    || targetIsHigher(p, 3.0))) {

                change(State.SECOND_READY);

                return;
            }

            airborneRelaunch = false;

            s.launchCount++;

            change(State.TRACK);

            return;
        }

        if (timer > 90
                || ((airborneRelaunch || launchNumber > 0)
                && p.isOnGround()
                && timer > 10)) {

            failedCombinations++;

            failedLaunches++;

            if ((airborneRelaunch || launchNumber > 0)
                    && !p.isOnGround()) {

                airborneRelaunch = false;

                s.launchCount++;

                change(State.TRACK);

                return;
            }

            airborneRelaunch = false;

            if (failedLaunches >= 2) {

                fail("TP COMBO FAILED");

                return;
            }

            change(State.RECOVER);
        }
    }

    /*
     * DOUBLE TP UP
     */

    private static void secondReady(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        releaseMovement(mc);

        s.status = "DOUBLE TP READY";

        int pearl = find(p, Items.ENDER_PEARL);

        int wind = find(p, Items.WIND_CHARGE);

        if (p.isOnGround()) {

            airborneRelaunch = false;

            change(State.RECOVER);

            return;
        }

        if (pearl < 0 || wind < 0) {

            airborneRelaunch = false;

            s.launchCount++;

            change(State.TRACK);

            return;
        }

        if (p.getVelocity().y < -0.45) {

            airborneRelaunch = false;

            s.launchCount++;

            change(State.TRACK);

            return;
        }

        p.setPitch(-90.0F);

        select(p, pearl);

        if (cooling(p, pearl)
                || cooling(p, wind)) {

            s.status = "TP 2 COOLDOWN";

            if (timer > 45) {

                airborneRelaunch = false;

                s.launchCount++;

                change(State.TRACK);
            }

            return;
        }

        /*
         * Fire Pearl #2 immediately without extra delay
         * so fall velocity doesn't make Wind #2 slower.
         */

        change(State.THROW_PEARL);
    }

    /*
     * CLASSIC ELYTRA + FIREWORK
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

            if (timer == 1 || timer % 10 == 0) {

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

        if (timer > 80) {

            change(State.RECOVER);
        }
    }

    private static void climb(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        if (!p.isGliding()) {

            s.status = "OPENING ELYTRA";

            equipElytra(mc, p);

            requestGlide(p);

            if (timer > 50) {

                change(State.RECOVER);
            }

            return;
        }

        faceTarget(p);

        p.setPitch(
                s.combatMode
                        == BotSettings.CombatMode.HIGH_DAMAGE
                        ? -70.0F
                        : -58.0F
        );

        double aboveMargin = Math.max(
                8.0,
                s.flightHeight * 0.65
        );

        if (target != null && (target.isGliding() || motionY > 0.12)) {

            aboveMargin = Math.max(
                    aboveMargin,
                    s.flightHeight
            );
        }

        double targetTopGoal = target != null
                ? predictedY(6.0) + aboveMargin
                : launchY + s.flightHeight;

        double goalY = Math.max(
                launchY + s.flightHeight,
                targetTopGoal
        );

        s.status = p.getY() < predictedY(4.0) + 4.0
                ? "CLIMB ABOVE"
                : "CLIMBING";

        if (s.fireworkBoost) {

            if (!rocketUsed) {

                rocketUsed = rocket(mc, p);

            } else if (p.getY() < goalY
                    && (p.getVelocity().y < 0.35 || timer > 22)) {

                rocket(mc, p);
            }
        }

        boolean reachedGoal =
                p.getY() >= goalY && timer > 8;

        boolean outOfRockets =
                find(p, Items.FIREWORK_ROCKET) < 0
                && p.getVelocity().y < -0.05
                && timer > 20;

        if (reachedGoal
                || outOfRockets
                || timer > 140) {

            change(State.DIVE);
        }
    }

    /*
     * CHOOSE APPROACH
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

        s.status = "TRACK "
                + (int) d + "M";

        faceTarget(p);

        if (airborneTicks > MAX_FLIGHT) {

            change(State.RECOVER);

            return;
        }

        if (tryHeightRelaunch(mc, p)) {
            return;
        }

        if (s.method == BotSettings.Method.PEARL) {

            beginDive(mc, p);

            return;
        }

        if (s.method == BotSettings.Method.GLIDE) {

            if (s.smartElytra
                    && d > s.glideDistance
                    && h > 3.0
                    && hasElytra(p)) {

                change(State.GLIDE);

            } else {

                beginDive(mc, p);
            }

            return;
        }

        if (s.method == BotSettings.Method.ELYTRA) {

            if (hasElytra(p) && h > 4.0) {

                change(State.GLIDE);

            } else {

                beginDive(mc, p);
            }

            return;
        }

        if (readyMace(p)) {

            beginDive(mc, p);

            return;
        }

        if (canSpear(p)) {

            change(State.SPEAR);

            return;
        }

        if (s.smartElytra
                && hasElytra(p)
                && h > 4.0
                && d > CLOSE) {

            change(State.GLIDE);

        } else {

            beginDive(mc, p);
        }
    }

    /*
     * SPEAR DECISIONS
     */

    private static boolean readyMace(
            ClientPlayerEntity p
    ) {

        double d = distance(p);

        if (d <= CLOSE) {

            return true;
        }

        double closing = closingSpeed(p);

        return d < 5.5
                && closing > 0.70
                && d - closing * 2.5 < 2.8;
    }

    private static boolean hasLungeHunger(
            ClientPlayerEntity p
    ) {

        return p.isCreative()
                || p.getHungerManager().getFoodLevel() > 6;
    }

    private static boolean canSpear(
            ClientPlayerEntity p
    ) {

        return s.method == BotSettings.Method.SPEAR
                && s.autoSpear
                && findSpear(p) >= 0
                && hasLungeHunger(p)
                && spearAttempts < MAX_SPEARS
                && airborneTicks < MAX_FLIGHT
                && (height(p) > 2.5
                || p.getVelocity().y >= 0);
    }

    /*
     * PREDICTIVE MULTI-SPEAR
     */

    private static void spear(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        if (!hasLungeHunger(p)) {

            s.status = "LOW HUNGER";

            beginDive(mc, p);

            return;
        }

        if (tryHeightRelaunch(mc, p)) {
            return;
        }

        if (readyMace(p)) {

            beginDive(mc, p);

            return;
        }

        if (!canSpear(p)) {

            change(State.TRACK);

            return;
        }

        int slot = findSpear(p);

        select(p, slot);

        aimSpear(p);

        double d = distance(p);

        double h = height(p);

        float charge =
                p.getAttackCooldownProgress(0.0F);

        boolean ready =
                isSpear(p.getMainHandStack())
                && charge >= 1.0F
                && fullChargeTicks >= 2
                && spearRetry == 0
                && !cooling(p, slot);

        s.status = "SPEAR "
                + (int) (charge * 100)
                + "% "
                + (int) d + "M";

        if (!ready) {

            /*
             * Stay airborne with Elytra while Spear loads,
             * even at medium distance so we don't hit ground.
             */

            if (s.smartElytra
                    && s.autoChestplate
                    && hasElytra(p)
                    && d > CLOSE + 0.5
                    && h > 4.0
                    && p.getVelocity().y < -0.20
                    && glideDelay == 0) {

                releaseMovement(mc);

                equipElytra(mc, p);

                requestGlide(p);

                if (p.isGliding()) {

                    aimGlide(p);
                }

            } else if (!p.isGliding()) {

                steer(mc, p);
            }

            return;
        }

        releaseMovement(mc);

        if (wearingElytra(p)) {

            if (!s.autoChestplate) {

                change(State.GLIDE);

                return;
            }

            if (equipChest(mc, p)) {

                glideDelay = 6;

            } else if (findChest(p) < 0
                    && swapDelay == 0) {

                fail("NEED CHESTPLATE");
            }

            return;
        }

        if (p.isGliding() || swapDelay > 0) {

            return;
        }

        aimSpear(p);

        alignedTicks++;

        if (alignedTicks < 2) {

            return;
        }

        if (readyMace(p)) {

            beginDive(mc, p);

            return;
        }

        previousClosingSpeed = closingSpeed(p);

        spearAttempts++;

        lungeAttempts++;

        lungeRetried = false;

        s.status = "LUNGE "
                + spearAttempts;

        pressAttack(mc);

        spearRetry = 6;

        change(State.LUNGE);
    }

    private static void checkLunge(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (timer >= 1) {

            releaseAttack(mc);
        }

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        aimSpear(p);

        if (readyMace(p)) {

            beginDive(mc, p);

            return;
        }

        s.status = "LUNGE CHECK "
                + (int) distance(p) + "M";

        float charge = p.getAttackCooldownProgress(0.0F);

        boolean swung = charge < 0.85F;

        boolean speedBoosted =
                closingSpeed(p) > previousClosingSpeed + 0.18;

        if (!swung && !lungeRetried && timer >= 3) {

            lungeRetried = true;

            pressAttack(mc);

            return;
        }

        if (speedBoosted || (swung && timer >= 4) || timer >= 7) {

            change(State.SPEAR);
        }
    }

    /*
     * PREDICTIVE GLIDE
     */

    private static void glide(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        if (s.method == BotSettings.Method.PEARL) {

            beginDive(mc, p);

            return;
        }

        if (tryHeightRelaunch(mc, p)) {
            return;
        }

        double d = distance(p);

        double h = height(p);

        s.status = "GLIDE "
                + (int) d + "M";

        if (h < 3.0
                || timer > 180
                || airborneTicks > MAX_FLIGHT) {

            beginDive(mc, p);

            return;
        }

        if (s.method == BotSettings.Method.SPEAR) {

            if (readyMace(p)) {

                beginDive(mc, p);

                return;
            }

            if (canSpear(p)
                    && s.autoChestplate
                    && spearRetry == 0) {

                int slot = findSpear(p);

                select(p, slot);

                if (p.getAttackCooldownProgress(0.0F) >= 1.0F
                        && fullChargeTicks >= 2
                        && !cooling(p, slot)) {

                    change(State.SPEAR);

                    return;
                }
            }
        }

        if (s.method == BotSettings.Method.GLIDE
                && (d <= s.glideDistance
                || (d < 7.0
                && closingSpeed(p) > 1.1))) {

            beginDive(mc, p);

            return;
        }

        if (!hasElytra(p)) {

            beginDive(mc, p);

            return;
        }

        equipElytra(mc, p);

        if (!p.isGliding()) {

            faceTarget(p);

            p.setPitch(8.0F);

            requestGlide(p);

            if (timer > 45) {

                beginDive(mc, p);
            }

            return;
        }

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
                    || timer > 45) {

                change(State.DIVE);
            }

            return;
        }

        aimGlide(p);
    }

    /*
     * MACE DIVE
     */

    private static void beginDive(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        releaseMovement(mc);

        if (s.method != BotSettings.Method.ELYTRA
                && s.autoChestplate) {

            equipChest(mc, p);
        }

        mace(p);

        change(State.DIVE);
    }

    private static void dive(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        if (tryHeightRelaunch(mc, p)) {
            return;
        }

        double d = distance(p);

        double h = height(p);

        s.status = "DIVE "
                + (int) d + "M";

        if (s.method == BotSettings.Method.SPEAR
                && canSpear(p)
                && d > 6.5
                && h > 5.0
                && closingSpeed(p) < 0.4
                && timer > 3) {

            change(State.SPEAR);

            return;
        }

        double boxDist = distanceToBox(p, p.getEyePos());

        aimMace(p, boxDist <= 5.5);

        double falling = Math.max(
                0,
                -p.getVelocity().y
        );

        double switchHeight = MathHelper.clamp(
                6.5 + falling * 2.8,
                6.5,
                16.0
        );

        if (s.autoChestplate && wearingElytra(p)) {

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
        }

        Vec3d nextEye = p.getEyePos().add(p.getVelocity());

        double nextBoxDist = distanceToBox(p, nextEye);

        if ((boxDist <= 4.5 || nextBoxDist <= 3.2)
                && p.getVelocity().y < 0) {

            change(State.STRIKE);

            return;
        }

        if (h < -2.0 || timer > 220) {

            change(State.RECOVER);
        }
    }

    /*
     * HITBOX VALIDATION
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

        if (distance(p) > 0.85) {

            steer(mc, p);

        } else {

            releaseMovement(mc);
        }

        if (distanceToBox(p, p.getEyePos()) > 5.2
                && distance(p) > 4.5) {

            change(State.DIVE);

            return;
        }

        if (timer > 45 || height(p) < -1.5) {

            change(State.RECOVER);

            return;
        }

        if (p.isGliding()) {
            return;
        }

        if (!p.getMainHandStack().isOf(Items.MACE)) {
            return;
        }

        if (p.getVelocity().y >= 0) {
            return;
        }

        if (p.fallDistance <= 1.5) {
            return;
        }

        if (!p.canSee(target)) {
            return;
        }

        if (!canHit(p)) {
            return;
        }

        long now = System.currentTimeMillis();

        if (now - lastAttack < s.repeatDelay) {

            return;
        }

        releaseMovement(mc);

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

            relaunchCount = 0;

            resetFlight();

            s.chainCount++;

            change(State.RISE);

            return;
        }

        if (p.isOnGround() || timer > 15) {

            change(State.RECOVER);
        }
    }

    private static void rise(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        double gained = p.getY() - attackY;

        s.status = "BURST "
                + (int) gained + "M";

        if (s.method == BotSettings.Method.SPEAR
                && s.autoSpear
                && distance(p) > CLOSE
                && findSpear(p) >= 0) {

            select(p, findSpear(p));

            aimSpear(p);

        } else {

            mace(p);

            aimMace(p, false);
        }

        if (gained >= s.burstHeight
                || (timer > 2
                && p.getVelocity().y <= 0)
                || timer > 70) {

            change(State.TRACK);
        }
    }

    private static void recover(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        releaseMovement(mc);
        releaseAttack(mc);

        s.status = "RECOVERING";

        mace(p);

        if (!p.isOnGround()) {

            if (timer > 220) {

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

        resetFlight();

        relaunchCount = 0;

        airborneRelaunch = false;

        chaining = false;

        if (s.targetLock && valid(mc, target)) {

            change(State.PREPARE);

        } else {

            change(State.SEARCH);
        }
    }

    /*
     * DISTANCE
     */

    private static double distance(
            ClientPlayerEntity p
    ) {

        if (target == null) {
            return 999;
        }

        double dx = target.getX() - p.getX();

        double dz = target.getZ() - p.getZ();

        return Math.sqrt(dx * dx + dz * dz);
    }

    private static double distanceToBox(
            ClientPlayerEntity p,
            Vec3d from
    ) {

        if (target == null) {
            return 999;
        }

        Box box = target.getBoundingBox();

        double cx = MathHelper.clamp(from.x, box.minX, box.maxX);
        double cy = MathHelper.clamp(from.y, box.minY, box.maxY);
        double cz = MathHelper.clamp(from.z, box.minZ, box.maxZ);

        double dx = cx - from.x;
        double dy = cy - from.y;
        double dz = cz - from.z;

        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double height(
            ClientPlayerEntity p
    ) {

        return target == null
                ? 0
                : p.getY() - target.getY();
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

        Vec3d v = p.getVelocity();

        return ((v.x - motionX) * dx
                + (v.z - motionZ) * dz) / d;
    }

    /*
     * SPEAR AIM
     */

    private static void aimSpear(
            ClientPlayerEntity p
    ) {

        if (target == null) {
            return;
        }

        double d = distance(p);

        double lead = interceptTime(
                p,
                Math.max(1.5, closingSpeed(p) + 1.1)
        );

        Vec3d eye = p.getEyePos();

        double tx = predictedX(lead);

        double tz = predictedZ(lead);

        Box box = target.getBoundingBox();

        double targetHeight = box.maxY - box.minY;

        double aimHeightOffset = d > 7.0
                ? targetHeight + 1.8
                : targetHeight * 0.65;

        double ty = predictedY(lead) + aimHeightOffset;

        double dx = tx - eye.x;

        double dy = ty - eye.y;

        double dz = tz - eye.z;

        double horizontal = Math.sqrt(
                dx * dx + dz * dz
        );

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        float pitch = (float) -Math.toDegrees(
                Math.atan2(dy, Math.max(0.1, horizontal))
        );

        pitch = MathHelper.clamp(
                pitch,
                -25.0F,
                22.0F
        );

        rotate(
                p,
                yaw,
                pitch,
                s.smartAim ? 180.0F : 65.0F
        );
    }

    /*
     * PREDICTIVE ELYTRA AIM
     */

    private static void aimGlide(
            ClientPlayerEntity p
    ) {

        Vec3d velocity = p.getVelocity();

        double speed = Math.sqrt(
                velocity.x * velocity.x
                        + velocity.z * velocity.z
        );

        double lead = interceptTime(
                p,
                Math.max(0.7, speed)
        );

        double x = predictedX(lead);

        double z = predictedZ(lead);

        if (momentumControl) {

            x -= MathHelper.clamp(
                    velocity.x * 0.65,
                    -1.5,
                    1.5
            );

            z -= MathHelper.clamp(
                    velocity.z * 0.65,
                    -1.5,
                    1.5
            );
        }

        double dx = x - p.getX();

        double dz = z - p.getZ();

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        float pitch = s.glidePitch;

        if (s.method == BotSettings.Method.SPEAR) {

            pitch = distance(p) > 15
                    ? 3.0F
                    : 10.0F;
        }

        if (speed > 1.2) {
            pitch = 0.0F;
        }

        if (speed > 1.6) {
            pitch = -8.0F;
        }

        if (height(p) < 7.0 && distance(p) > 8.0) {

            pitch = Math.min(pitch, -3.0F);
        }

        rotate(p, yaw, pitch, 150.0F);
    }

    /*
     * MACE PREDICTION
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

        Vec3d velocity = p.getVelocity();

        double x = (box.minX + box.maxX) * 0.5;

        double y = (box.minY + box.maxY) * 0.5;

        double z = (box.minZ + box.maxZ) * 0.5;

        if (!strike) {

            double time = estimateFallTime(p);

            x = predictedX(time);

            z = predictedZ(time);

            y = predictedY(time)
                    + (box.maxY - box.minY) * 0.5;

            if (momentumControl && p.isGliding()) {

                x -= MathHelper.clamp(
                        velocity.x * 0.55,
                        -1.2,
                        1.2
                );

                z -= MathHelper.clamp(
                        velocity.z * 0.55,
                        -1.2,
                        1.2
                );
            }

        } else {

            double ix = (box.maxX - box.minX) * 0.15;

            double iy = (box.maxY - box.minY) * 0.08;

            double iz = (box.maxZ - box.minZ) * 0.15;

            x = MathHelper.clamp(
                    eye.x,
                    box.minX + ix,
                    box.maxX - ix
            );

            y = MathHelper.clamp(
                    eye.y,
                    box.minY + iy,
                    box.maxY - iy
            );

            z = MathHelper.clamp(
                    eye.z,
                    box.minZ + iz,
                    box.maxZ - iz
            );
        }

        double dx = x - eye.x;

        double dy = y - eye.y;

        double dz = z - eye.z;

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        float pitch = (float) -Math.toDegrees(
                Math.atan2(
                        dy,
                        Math.sqrt(dx * dx + dz * dz)
                )
        );

        float speed = strike
                ? 180.0F
                : s.smartAim ? 160.0F : 55.0F;

        rotate(p, yaw, pitch, speed);
    }

    private static void faceTarget(
            ClientPlayerEntity p
    ) {

        if (target == null) {
            return;
        }

        double time = interceptTime(p, 1.8);

        double dx = predictedX(time) - p.getX();

        double dz = predictedZ(time) - p.getZ();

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

        p.setYaw(
                p.getYaw() + MathHelper.clamp(
                        difference,
                        -speed,
                        speed
                )
        );

        float nextPitch = p.getPitch()
                + MathHelper.clamp(
                pitch - p.getPitch(),
                -speed,
                speed
        );

        p.setPitch(
                MathHelper.clamp(
                        nextPitch,
                        -90.0F,
                        90.0F
                )
        );
    }

    private static boolean canHit(
            ClientPlayerEntity p
    ) {

        Vec3d eye = p.getEyePos();

        Box box = target.getBoundingBox();

        Vec3d end = eye.add(
                p.getRotationVec(1.0F)
                        .multiply(
                                p.getEntityInteractionRange()
                        )
        );

        return box.contains(eye)
                || box.raycast(eye, end).isPresent();
    }

    /*
     * ATTACK KEY INPUT
     */

    private static void pressAttack(
            MinecraftClient mc
    ) {

        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(
                mc.options.attackKey
        );

        KeyBinding.setKeyPressed(key, true);
        KeyBinding.onKeyPressed(key);

        attackKeyOwned = true;
    }

    private static void releaseAttack(
            MinecraftClient mc
    ) {

        if (attackKeyOwned
                && mc != null
                && mc.options != null) {

            InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(
                    mc.options.attackKey
            );

            KeyBinding.setKeyPressed(key, false);
        }

        attackKeyOwned = false;
    }

    /*
     * ADAPTIVE AIR STEERING
     */

    private static void steer(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (target == null || p.isGliding()) {

            releaseMovement(mc);

            return;
        }

        double d = distance(p);

        double lead = state == State.DIVE || state == State.STRIKE
                ? estimateFallTime(p)
                : MathHelper.clamp(d / 1.5, 0.5, 6.0);

        double dx = predictedX(lead) - p.getX();

        double dz = predictedZ(lead) - p.getZ();

        Vec3d velocity = p.getVelocity();

        if (momentumControl) {

            dx -= velocity.x * 2.0;

            dz -= velocity.z * 2.0;
        }

        double yaw = Math.toRadians(p.getYaw());

        double forward = -Math.sin(yaw) * dx
                + Math.cos(yaw) * dz;

        double side = Math.cos(yaw) * dx
                + Math.sin(yaw) * dz;

        boolean goForward =
                forward > 0.5
                && height(p) > 0.2;

        boolean goBack =
                momentumControl
                && forward < -0.75
                && d < 7.0;

        boolean goLeft =
                momentumControl
                && side > 0.4
                && d > 0.45;

        boolean goRight =
                momentumControl
                && side < -0.4
                && d > 0.45;

        forwardOwned = controlKey(
                mc.options.forwardKey,
                goForward,
                forwardOwned
        );

        backOwned = controlKey(
                mc.options.backKey,
                goBack,
                backOwned
        );

        leftOwned = controlKey(
                mc.options.leftKey,
                goLeft,
                leftOwned
        );

        rightOwned = controlKey(
                mc.options.rightKey,
                goRight,
                rightOwned
        );
    }

    private static boolean controlKey(
            KeyBinding key,
            boolean wanted,
            boolean owned
    ) {

        if (wanted) {

            if (!key.isPressed()) {

                key.setPressed(true);

                return true;
            }

            return owned;
        }

        if (owned) {

            key.setPressed(false);
        }

        return false;
    }

    private static void releaseMovement(
            MinecraftClient mc
    ) {

        if (mc != null && mc.options != null) {

            if (forwardOwned) {
                mc.options.forwardKey.setPressed(false);
            }

            if (backOwned) {
                mc.options.backKey.setPressed(false);
            }

            if (leftOwned) {
                mc.options.leftKey.setPressed(false);
            }

            if (rightOwned) {
                mc.options.rightKey.setPressed(false);
            }
        }

        forwardOwned = false;
        backOwned = false;
        leftOwned = false;
        rightOwned = false;
    }

    /*
     * HOTBAR
     */

    private static int find(
            ClientPlayerEntity p,
            Item item
    ) {

        for (int i = 0; i < 9; i++) {

            if (p.getInventory()
                    .getStack(i)
                    .isOf(item)) {

                return i;
            }
        }

        return -1;
    }

    private static int count(
            ClientPlayerEntity p,
            Item item
    ) {

        int total = 0;

        for (int i = 0; i < 9; i++) {

            ItemStack stack =
                    p.getInventory().getStack(i);

            if (stack.isOf(item)) {

                total += stack.getCount();
            }
        }

        return total;
    }

    private static boolean isSpear(
            ItemStack stack
    ) {

        if (stack == null || stack.isEmpty()) {

            return false;
        }

        String id = Registries.ITEM
                .getId(stack.getItem())
                .getPath();

        return id.endsWith("_spear")
                || id.equals("spear");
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

            String id = Registries.ITEM
                    .getId(stack.getItem())
                    .getPath();

            if (id.endsWith("_chestplate")) {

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

        int slot = find(p, Items.MACE);

        if (slot >= 0) {

            select(p, slot);
        }
    }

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

        if (stack.isEmpty() || cooling(p, slot)) {

            return false;
        }

        if (stack.isOf(Items.FIREWORK_ROCKET)
                && s.method
                != BotSettings.Method.ELYTRA) {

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
     * ARMOR SWITCHING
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

        return swap(
                mc,
                p,
                find(p, Items.ELYTRA)
        );
    }

    private static boolean equipChest(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        ItemStack current = p.getEquippedStack(
                EquipmentSlot.CHEST
        );

        if (!current.isEmpty()) {

            String id = Registries.ITEM
                    .getId(current.getItem())
                    .getPath();

            if (id.endsWith("_chestplate")) {

                return true;
            }
        }

        return swap(mc, p, findChest(p));
    }

    private static boolean swap(
            MinecraftClient mc,
            ClientPlayerEntity p,
            int slot
    ) {

        if (slot < 0
                || slot >= 9
                || mc.interactionManager == null
                || swapDelay > 0) {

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

        swapDelay = 1;

        return true;
    }

    /*
     * ELYTRA GLIDE
     */

    private static void requestGlide(
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()
                || p.isGliding()
                || !wearingElytra(p)
                || p.getVelocity().y >= 0
                || glideDelay > 0) {

            return;
        }

        p.networkHandler.sendPacket(
                new ClientCommandC2SPacket(
                        p,
                        ClientCommandC2SPacket.Mode
                                .START_FALL_FLYING
                )
        );

        glideDelay = 3;
    }

    /*
     * CLASSIC FIREWORK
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
