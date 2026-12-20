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
     * MACEPVP BOT V2.3
     * CLEAN COMBAT CONTROLLER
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

        APPROACH,
        SPEAR,
        SPEAR_CHECK,
        GLIDE,

        DIVE,
        HIT,

        BURST,
        RISE,

        RECOVER
    }

    private static State state = State.SEARCH;

    private static LivingEntity target;

    private static int ticks;
    private static int spearAttempts;
    private static int spearFailures;
    private static int spearWait;
    private static int spearHold;
    private static int failedLaunches;
    private static int approachTime;

    private static double launchY;
    private static double hitY;
    private static double previousSpeed;

    private static long lastHit;
    private static long lastRocket;

    private static boolean boosted;
    private static boolean chaining;
    private static boolean forward;
    private static boolean spearUnavailable;

    private static final double CLOSE = 4.0;

    private static final double MIN_HEIGHT = 4.5;

    private static final int MAX_SPEARS = 12;

    private static final int MAX_FAILURES = 3;

    /*
     * START AND STOP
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

        release(mc);

        s.enabled = true;

        target = null;

        ticks = 0;

        failedLaunches = 0;

        lastHit = 0;

        lastRocket = 0;

        chaining = false;

        boosted = false;

        resetSpear();

        state = State.SEARCH;

        s.status = "SEARCHING";
    }

    public static void stop() {

        release(MinecraftClient.getInstance());

        s.enabled = false;

        target = null;

        ticks = 0;

        chaining = false;

        boosted = false;

        resetSpear();

        state = State.SEARCH;

        s.status = "STOPPED";
    }

    private static void error(String message) {

        stop();

        s.status = message;
    }

    private static void change(State next) {

        release(MinecraftClient.getInstance());

        state = next;

        ticks = 0;
    }

    private static void resetSpear() {

        spearAttempts = 0;

        spearFailures = 0;

        spearWait = 0;

        spearHold = 0;

        approachTime = 0;

        previousSpeed = 0;

        spearUnavailable = false;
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

            error("PLAYER DEAD");

            return;
        }

        if (p.getHealth() <= 6.0F) {

            error("LOW HEALTH");

            return;
        }

        if (mc.currentScreen != null) {

            release(mc);

            s.status = "PAUSED";

            return;
        }

        ticks++;

        if (spearWait > 0) {

            spearWait--;
        }

        if (state != State.SEARCH
                && state != State.RECOVER) {

            if (!valid(mc, target)) {

                target = nearest(mc);

                resetSpear();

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

        if (!s.targetLock
                && target != null
                && state != State.HIT
                && state != State.BURST) {

            LivingEntity next = nearest(mc);

            if (next != null && next != target) {

                target = next;

                resetSpear();
            }
        }

        if (state == State.APPROACH
                || state == State.GLIDE
                || state == State.SPEAR
                || state == State.SPEAR_CHECK) {

            approachTime++;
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

            case APPROACH:
                approach(mc, p);
                break;

            case SPEAR:
                spear(mc, p);
                break;

            case SPEAR_CHECK:
                checkSpear(mc, p);
                break;

            case GLIDE:
                glide(mc, p);
                break;

            case DIVE:
                dive(mc, p);
                break;

            case HIT:
                hit(mc, p);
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
     * SEARCH FOR TARGET
     */

    private static void search(MinecraftClient mc) {

        s.status = "SEARCHING";

        target = nearest(mc);

        if (target == null) {

            return;
        }

        resetSpear();

        chaining = false;

        boosted = false;

        change(State.PREPARE);
    }

    private static LivingEntity nearest(
            MinecraftClient mc
    ) {

        if (mc.world == null || mc.player == null) {

            return null;
        }

        ClientPlayerEntity p = mc.player;

        LivingEntity best = null;

        double bestDistance = Double.MAX_VALUE;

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

            double distance = dx * dx + dz * dz;

            if (distance >
                    s.detectionRange * s.detectionRange) {

                continue;
            }

            if (distance < bestDistance) {

                bestDistance = distance;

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

        if (entity instanceof PlayerEntity) {

            PlayerEntity player =
                    (PlayerEntity) entity;

            if (player.isCreative()
                    || player.isSpectator()) {

                return false;
            }

            if (mc.player.isTeammate(player)) {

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
     * PREPARE COMBAT
     */

    private static void prepare(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "PREPARING";

        if (find(p, Items.MACE) < 0) {

            error("NEED MACE");

            return;
        }

        resetSpear();

        boosted = false;

        chaining = false;

        if (!p.isOnGround()) {

            change(State.APPROACH);

            return;
        }

        /*
         * CLASSIC METHOD
         */

        if (s.method == BotSettings.Method.ELYTRA) {

            if (!hasElytra(p)) {

                error("NEED ELYTRA");

                return;
            }

            if (s.fireworkBoost
                    && find(p, Items.FIREWORK_ROCKET)
                    < 0) {

                error("NEED ROCKETS");

                return;
            }

            launchY = p.getY();

            equipElytra(mc, p);

            change(State.TAKEOFF);

            return;
        }

        /*
         * PEARL METHODS
         */

        if (!s.autoPearl || !s.autoWindCharge) {

            error("ENABLE PEARL + WIND");

            return;
        }

        if (find(p, Items.ENDER_PEARL) < 0) {

            error("NEED PEARL");

            return;
        }

        if (find(p, Items.WIND_CHARGE) < 0) {

            error("NEED WIND CHARGE");

            return;
        }

        if (s.autoChestplate) {

            equipChest(mc, p);
        }

        change(State.PEARL);
    }

    /*
     * THROW PEARL STRAIGHT UP
     */

    private static void pearl(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        int slot = find(p, Items.ENDER_PEARL);

        if (slot < 0) {

            error("NO PEARL");

            return;
        }

        if (!p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        select(p, slot);

        p.setPitch(-90.0F);

        s.status = "PEARL UP";

        if (ticks < 4) {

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

        if (ticks > 60) {

            error("PEARL FAILED");
        }
    }

    /*
     * THROW WIND CHARGE UP
     */

    private static void wind(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        int slot = find(p, Items.WIND_CHARGE);

        if (slot < 0) {

            error("NO WIND CHARGE");

            return;
        }

        select(p, slot);

        p.setPitch(-90.0F);

        s.status = "WIND UP";

        if (ticks < Math.max(1, s.pearlDelayTicks)) {

            return;
        }

        if (!cooling(p, slot)) {

            if (use(mc, p, slot)) {

                change(State.WAIT_LAUNCH);

                return;
            }
        }

        if (ticks > 15) {

            change(State.WAIT_LAUNCH);
        }
    }

    /*
     * WAIT FOR AIRBORNE TELEPORT
     */

    private static void waitLaunch(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "WAIT LAUNCH";

        /*
         * Load spear early for distant targets.
         */

        if (s.method == BotSettings.Method.SPEAR
                && s.autoSpear
                && distance(p) > CLOSE) {

            int slot = findSpear(p);

            if (slot >= 0) {

                select(p, slot);
            }

        } else {

            mace(p);
        }

        if (!p.isOnGround()
                && p.getY() - launchY > 2.5) {

            failedLaunches = 0;

            s.launchCount++;

            change(State.APPROACH);

            return;
        }

        if (ticks > 100) {

            failedLaunches++;

            if (failedLaunches >= 2) {

                error("LAUNCH FAILED");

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

        face(p);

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

    /*
     * CLASSIC ROCKET CLIMB
     */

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

        face(p);

        if (s.combatMode
                == BotSettings.CombatMode.HIGH_DAMAGE) {

            p.setPitch(-70.0F);

        } else {

            p.setPitch(-55.0F);
        }

        if (!boosted && s.fireworkBoost) {

            if (rocket(mc, p)) {

                boosted = true;
            }
        }

        if (p.getY() - launchY >= s.flightHeight
                || ticks > 90) {

            change(State.DIVE);
        }
    }

    /*
     * CHOOSE COMBAT METHOD
     */

    private static void approach(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        double d = distance(p);

        double h = height(p);

        s.status = "TARGET " + (int) d + "M";

        if (approachTime > 220) {

            startDive(mc, p);

            return;
        }

        /*
         * METHOD 2
         */

        if (s.method == BotSettings.Method.PEARL) {

            startDive(mc, p);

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

                startDive(mc, p);
            }

            return;
        }

        /*
         * CLASSIC
         */

        if (s.method == BotSettings.Method.ELYTRA) {

            if (h > 4.0 && hasElytra(p)) {

                change(State.GLIDE);

            } else {

                startDive(mc, p);
            }

            return;
        }

        /*
         * METHOD 1 SMART SPEAR
         */

        if (closeEnough(p)) {

            startDive(mc, p);

            return;
        }

        if (canSpear(p)) {

            spearHold = 0;

            change(State.SPEAR);

            return;
        }

        if (s.smartElytra
                && hasElytra(p)
                && h > 5.0
                && d > s.glideDistance) {

            change(State.GLIDE);

        } else {

            startDive(mc, p);
        }
    }

    /*
     * SMART SPEAR DISTANCE
     */

    private static boolean closeEnough(
            ClientPlayerEntity p
    ) {

        double d = distance(p);

        if (d <= CLOSE) {

            return true;
        }

        if (height(p) <= MIN_HEIGHT
                && p.getVelocity().y <= 0) {

            return true;
        }

        /*
         * Existing momentum may already
         * carry us to the target.
         */

        double speed = towardSpeed(p);

        if (speed > 0.4
                && d - speed * 3.0 <= CLOSE) {

            return true;
        }

        return approachTime > 220;
    }

    private static boolean canSpear(
            ClientPlayerEntity p
    ) {

        return s.method == BotSettings.Method.SPEAR
                && s.autoSpear
                && !spearUnavailable
                && findSpear(p) >= 0
                && spearAttempts < MAX_SPEARS
                && spearFailures < MAX_FAILURES;
    }

    /*
     * SMART MULTI-SPEAR
     */

    private static void spear(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        if (closeEnough(p)) {

            startDive(mc, p);

            return;
        }

        if (!canSpear(p)) {

            spearUnavailable = true;

            change(State.APPROACH);

            return;
        }

        int slot = findSpear(p);

        if (slot < 0) {

            spearUnavailable = true;

            change(State.APPROACH);

            return;
        }

        select(p, slot);

        double d = distance(p);

        double h = height(p);

        face(p);

        float progress =
                p.getAttackCooldownProgress(0.0F);

        int percent = Math.min(
                100,
                (int) (progress * 100)
        );

        s.status = "SPEAR "
                + percent + "% "
                + (int) d + "M";

        boolean ready =
                progress >= 0.99F
                && !cooling(p, slot)
                && spearWait == 0;

        /*
         * Wait for actual spear recharge.
         */

        if (!ready) {

            spearHold = 0;

            if (d > s.spearDistance
                    && h > 6.0
                    && s.smartElytra
                    && hasElytra(p)
                    && p.getVelocity().y < 0) {

                release(mc);

                equipElytra(mc, p);

                requestGlide(p);

                if (p.isGliding()) {

                    glideAim(p);

                } else {

                    p.setPitch(5.0F);
                }

            } else {

                spearAim(p);

                steer(mc, p);
            }

            if (ticks > 80) {

                spearUnavailable = true;

                change(State.APPROACH);
            }

            return;
        }

        /*
         * Remove Elytra before spear action.
         */

        if (wearingElytra(p)) {

            if (!s.autoChestplate
                    || !equipChest(mc, p)) {

                spearUnavailable = true;

                change(State.APPROACH);

                return;
            }

            spearHold = 0;

            return;
        }

        if (p.isGliding()) {

            if (ticks > 80) {

                spearUnavailable = true;

                change(State.APPROACH);
            }

            return;
        }

        release(mc);

        spearAim(p);

        spearHold++;

        if (spearHold < 2) {

            return;
        }

        /*
         * Final distance check.
         * Never intentionally Lunge when close.
         */

        if (closeEnough(p)) {

            startDive(mc, p);

            return;
        }

        previousSpeed = towardSpeed(p);

        spearAttempts++;

        spearHold = 0;

        s.status = "LUNGE "
                + spearAttempts;

        /*
         * Normal attack key input.
         */

        KeyBinding.onKeyPressed(
                KeyBindingHelper.getBoundKeyOf(
                        mc.options.attackKey
                )
        );

        change(State.SPEAR_CHECK);
    }

    /*
     * CHECK SPEAR MOVEMENT
     */

    private static void checkSpear(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        if (closeEnough(p)) {

            startDive(mc, p);

            return;
        }

        spearAim(p);

        s.status = "CHECK LUNGE";

        double currentSpeed = towardSpeed(p);

        /*
         * Detect an apparent forward boost.
         */

        if (currentSpeed > previousSpeed + 0.20) {

            spearFailures = 0;

            spearWait = 4;

            change(State.APPROACH);

            return;
        }

        if (ticks >= 6) {

            spearFailures++;

            spearWait = 5;

            if (spearFailures >= MAX_FAILURES) {

                spearUnavailable = true;
            }

            change(State.APPROACH);
        }
    }

    /*
     * ELYTRA APPROACH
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

        if (s.method == BotSettings.Method.PEARL) {

            startDive(mc, p);

            return;
        }

        if (h < 4.0
                || ticks > 160
                || approachTime > 220) {

            startDive(mc, p);

            return;
        }

        s.status = "GLIDE "
                + (int) d + "M";

        if (s.method != BotSettings.Method.ELYTRA
                && d <= s.glideDistance) {

            startDive(mc, p);

            return;
        }

        if (!equipElytra(mc, p)) {

            startDive(mc, p);

            return;
        }

        if (!p.isGliding()) {

            face(p);

            p.setPitch(8.0F);

            requestGlide(p);

            if (ticks > 40) {

                startDive(mc, p);
            }

            return;
        }

        /*
         * CLASSIC DIVE
         */

        if (s.method == BotSettings.Method.ELYTRA) {

            aim(p, false);

            if (chaining
                    && s.fireworkBoost
                    && !boosted
                    && h > 5.0
                    && p.getPitch() > 15.0F) {

                if (rocket(mc, p)) {

                    boosted = true;
                }
            }

            if (d < 8.0
                    || h < 10.0
                    || ticks > 40) {

                change(State.DIVE);
            }

            return;
        }

        /*
         * METHOD 1 OR METHOD 3
         */

        glideAim(p);

        if (s.method == BotSettings.Method.SPEAR
                && canSpear(p)
                && !closeEnough(p)) {

            change(State.SPEAR);
        }
    }

    /*
     * SLOW ELYTRA APPROACH
     */

    private static void glideAim(
            ClientPlayerEntity p
    ) {

        face(p);

        Vec3d motion = p.getVelocity();

        double speed = Math.sqrt(
                motion.x * motion.x
                        + motion.z * motion.z
        );

        float pitch = s.glidePitch;

        if (speed > 1.1) {

            pitch = 3.0F;
        }

        if (speed > 1.5) {

            pitch = -8.0F;
        }

        if (height(p) < 6.0) {

            pitch = Math.min(
                    pitch,
                    5.0F
            );
        }

        p.setPitch(pitch);
    }

    /*
     * START MACE ATTACK
     */

    private static void startDive(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        release(mc);

        if (s.method != BotSettings.Method.ELYTRA
                && s.autoChestplate) {

            equipChest(mc, p);
        }

        mace(p);

        change(State.DIVE);
    }

    /*
     * MACE DIVE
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

        s.status = "DIVING "
                + (int) d + "M";

        /*
         * If opponent escapes,
         * allow another spear approach.
         */

        if (s.method == BotSettings.Method.SPEAR
                && canSpear(p)
                && d > s.spearDistance + 2
                && h > 9.0
                && towardSpeed(p) < 0.3
                && p.getVelocity().y > -0.7
                && approachTime < 180
                && ticks > 4) {

            change(State.SPEAR);

            return;
        }

        aim(p, false);

        double fallSpeed = Math.max(
                0,
                -p.getVelocity().y
        );

        double swapHeight = MathHelper.clamp(
                5.0 + fallSpeed * 2.5,
                5.0,
                14.0
        );

        if (s.autoChestplate
                && wearingElytra(p)
                && d < 7.0
                && h <= swapHeight) {

            equipChest(mc, p);
        }

        if (h < 16.0
                || s.method != BotSettings.Method.ELYTRA) {

            mace(p);
        }

        if (!p.isGliding()) {

            steer(mc, p);

        } else {

            release(mc);
        }

        if (d < 4.5
                && h < 5.0
                && p.getVelocity().y < 0) {

            change(State.HIT);

            return;
        }

        if (h < -2.0 || ticks > 200) {

            change(State.RECOVER);
        }
    }

    /*
     * MACE HIT
     */

    private static void hit(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        s.status = "AIMING SMASH";

        if (s.autoChestplate) {

            equipChest(mc, p);
        }

        mace(p);

        aim(p, true);

        if (p.isGliding()) {

            if (ticks > 15) {

                change(State.RECOVER);
            }

            return;
        }

        if (!p.getMainHandStack().isOf(Items.MACE)) {

            if (ticks > 15) {

                error("EQUIP MACE");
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

        if (!hitbox(p)) {

            if (ticks > 25 || height(p) < -1.5) {

                change(State.RECOVER);
            }

            return;
        }

        long now = System.currentTimeMillis();

        if (now - lastHit < s.repeatDelay) {

            return;
        }

        hitY = p.getY();

        mc.interactionManager.attackEntity(
                p,
                target
        );

        p.swingHand(Hand.MAIN_HAND);

        lastHit = now;

        s.smashCount++;

        s.status = "SMASH";

        change(State.BURST);
    }

    /*
     * WIND BURST DETECTION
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

            boosted = false;

            resetSpear();

            s.chainCount++;

            change(State.RISE);

            return;
        }

        if (p.isOnGround() || ticks > 15) {

            change(State.RECOVER);
        }
    }

    /*
     * WIND BURST RISE
     */

    private static void rise(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        double gained = p.getY() - hitY;

        s.status = "BURST "
                + (int) gained + "M";

        if (p.isOnGround()) {

            change(State.RECOVER);

            return;
        }

        /*
         * Prepare next weapon early.
         */

        if (s.method == BotSettings.Method.SPEAR
                && s.autoSpear
                && distance(p) > CLOSE
                && findSpear(p) >= 0) {

            select(p, findSpear(p));

            spearAim(p);

        } else {

            mace(p);

            face(p);
        }

        if (gained >= s.burstHeight
                || (ticks > 2
                && p.getVelocity().y <= 0)
                || ticks > 70) {

            change(State.APPROACH);
        }
    }

    /*
     * AUTOMATIC RECOVERY
     */

    private static void recover(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        release(mc);

        s.status = "RECOVERING";

        mace(p);

        if (!p.isOnGround()) {

            if (ticks > 200) {

                error("RECOVERY TIMEOUT");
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

        if (System.currentTimeMillis() - lastHit
                < s.repeatDelay) {

            return;
        }

        resetSpear();

        chaining = false;

        boosted = false;

        if (s.targetLock && valid(mc, target)) {

            change(State.PREPARE);

        } else {

            change(State.SEARCH);
        }
    }

    /*
     * DISTANCE CALCULATIONS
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

    private static double towardSpeed(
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

        Vec3d velocity = p.getVelocity();

        return (velocity.x * dx
                + velocity.z * dz) / d;
    }

    /*
     * SPEAR AIM
     */

    private static void spearAim(
            ClientPlayerEntity p
    ) {

        if (target == null) {

            return;
        }

        double d = distance(p);

        Vec3d velocity = target.getVelocity();

        double prediction = 0;

        if (s.prediction) {

            prediction = MathHelper.clamp(
                    d / 2.0,
                    1.0,
                    7.0
            );
        }

        double x = target.getX()
                + MathHelper.clamp(
                velocity.x * prediction,
                -4.0,
                4.0
        );

        double z = target.getZ()
                + MathHelper.clamp(
                velocity.z * prediction,
                -4.0,
                4.0
        );

        double dx = x - p.getX();

        double dz = z - p.getZ();

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        float pitch = 5.0F;

        if (d > 15.0) {

            pitch = 0.0F;

        } else if (d < 8.0) {

            pitch = 12.0F;
        }

        rotate(p, yaw, pitch, 150.0F);
    }

    /*
     * SMART MACE AIM
     */

    private static void aim(
            ClientPlayerEntity p,
            boolean hitting
    ) {

        if (target == null) {

            return;
        }

        Box box = target.getBoundingBox();

        Vec3d eye = p.getEyePos();

        Vec3d velocity = target.getVelocity();

        double x = (box.minX + box.maxX) / 2.0;

        double y = (box.minY + box.maxY) / 2.0;

        double z = (box.minZ + box.maxZ) / 2.0;

        if (s.prediction && !hitting) {

            double fall = Math.max(
                    0.35,
                    -p.getVelocity().y
            );

            double time = MathHelper.clamp(
                    Math.max(0, height(p)) / fall,
                    0.0,
                    6.0
            );

            if (distance(p) < 4.0) {

                time = Math.min(time, 1.0);
            }

            x += MathHelper.clamp(
                    velocity.x * time,
                    -3.0,
                    3.0
            );

            z += MathHelper.clamp(
                    velocity.z * time,
                    -3.0,
                    3.0
            );

            if (p.isGliding()) {

                x -= MathHelper.clamp(
                        p.getVelocity().x * 0.45,
                        -1.0,
                        1.0
                );

                z -= MathHelper.clamp(
                        p.getVelocity().z * 0.45,
                        -1.0,
                        1.0
                );
            }
        }

        if (hitting) {

            y = MathHelper.clamp(
                    eye.y,
                    box.minY + 0.05,
                    box.maxY - 0.05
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
                ? 120.0F
                : 45.0F;

        if (hitting) {

            speed = 180.0F;
        }

        rotate(p, yaw, pitch, speed);
    }

    private static void face(
            ClientPlayerEntity p
    ) {

        if (target == null) {

            return;
        }

        double dx = target.getX() - p.getX();

        double dz = target.getZ() - p.getZ();

        if (s.prediction) {

            dx += target.getVelocity().x * 2;

            dz += target.getVelocity().z * 2;
        }

        float yaw = (float) Math.toDegrees(
                Math.atan2(dz, dx)
        ) - 90.0F;

        rotate(
                p,
                yaw,
                p.getPitch(),
                120.0F
        );
    }

    private static void rotate(
            ClientPlayerEntity p,
            float yaw,
            float pitch,
            float speed
    ) {

        float delta = MathHelper.wrapDegrees(
                yaw - p.getYaw()
        );

        float yawMove = MathHelper.clamp(
                delta,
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
     * CHECK CROSSHAIR AND HITBOX
     */

    private static boolean hitbox(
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
     * MOVEMENT
     */

    private static void steer(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (target == null || p.isGliding()) {

            release(mc);

            return;
        }

        double d = distance(p);

        double speed = towardSpeed(p);

        if (d > 1.1
                && height(p) > 1.0
                && speed < d * 0.28) {

            if (!mc.options.forwardKey.isPressed()) {

                mc.options.forwardKey.setPressed(true);

                forward = true;
            }

        } else {

            release(mc);
        }
    }

    private static void release(
            MinecraftClient mc
    ) {

        if (forward
                && mc != null
                && mc.options != null) {

            mc.options.forwardKey.setPressed(false);
        }

        forward = false;
    }

    /*
     * HOTBAR SEARCH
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

    private static int findSpear(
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

            if (name.endsWith("_spear")
                    || name.equals("spear")) {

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

        ItemStack stack =
                p.getInventory().getStack(slot);

        return p.getItemCooldownManager()
                .isCoolingDown(stack);
    }

    /*
     * RIGHT CLICK ITEM
     */

    private static boolean use(
            MinecraftClient mc,
            ClientPlayerEntity p,
            int slot
    ) {

        if (mc.interactionManager == null
                || slot < 0
                || slot >= 9) {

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

        boolean result =
                mc.interactionManager.interactItem(
                        p,
                        Hand.MAIN_HAND
                ).isAccepted();

        if (result) {

            p.swingHand(Hand.MAIN_HAND);
        }

        return result;
    }

    /*
     * ELYTRA CHECK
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

    /*
     * EQUIP ELYTRA
     */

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

    /*
     * EQUIP CHESTPLATE
     */

    private static boolean equipChest(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        ItemStack current =
                p.getEquippedStack(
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

    /*
     * INVENTORY ARMOR SWAP
     */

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

        return true;
    }

    /*
     * START NORMAL ELYTRA GLIDING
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

        if (ticks % 3 != 0) {

            return;
        }

        p.networkHandler.sendPacket(
                new ClientCommandC2SPacket(
                        p,
                        ClientCommandC2SPacket.Mode
                                .START_FALL_FLYING
                )
        );
    }

    /*
     * FIREWORKS
     * ONLY CLASSIC METHOD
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
