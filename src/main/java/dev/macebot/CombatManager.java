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

    private static final BotSettings s =
            MaceBotClient.SETTINGS;

    /*
     * MACEPVP BOT
     * V2.2 SMART MULTI-SPEAR
     */

    private enum Stage {

        SEARCH,
        PREPARE,

        PEARL_AIM,
        PEARL_THROW,
        WIND_THROW,
        WAIT_LAUNCH,

        TAKEOFF,
        CLIMB,

        APPROACH,
        GLIDE,

        SPEAR_PREPARE,
        SPEAR_ATTACK,
        SPEAR_VERIFY,
        SPEAR_RELOAD,

        DIVE,
        STRIKE,

        CHECK_BURST,
        BURST_RISE,

        RECOVER
    }

    private static Stage stage = Stage.SEARCH;

    private static LivingEntity target;

    private static int timer;
    private static int cooldown;
    private static int failedLaunches;

    private static int spearAttempts;
    private static int spearBoosts;
    private static int spearFailures;
    private static int spearReadyTicks;
    private static int spearRetryTicks;
    private static int approachTicks;

    private static long lastAttack;
    private static long lastRocket;

    private static double launchY;
    private static double attackY;

    private static double spearSpeedBefore;
    private static double spearDistanceBefore;

    private static boolean chainActive;
    private static boolean rocketUsed;
    private static boolean forwardControlled;
    private static boolean spearDisabled;

    /*
     * SMART SPEAR SETTINGS
     */

    private static final double CLOSE_DISTANCE = 4.0;

    private static final double MIN_SPEAR_HEIGHT = 5.0;

    private static final double MIN_GLIDE_HEIGHT = 5.5;

    private static final double MAX_APPROACH_TICKS = 240;

    private static final int MAX_FAILED_SPEARS = 3;

    private static final int MAX_SPEAR_ATTEMPTS = 12;

    private static final int SPEAR_RETRY_DELAY = 5;

    private static final int SPEAR_VERIFY_TIME = 5;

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

        timer = 0;
        cooldown = 0;
        failedLaunches = 0;

        lastAttack = 0;
        lastRocket = 0;

        chainActive = false;
        rocketUsed = false;

        resetSpear();

        stage = Stage.SEARCH;

        s.status = "SEARCHING";
    }

    public static void stop() {

        MinecraftClient mc =
                MinecraftClient.getInstance();

        releaseForward(mc);

        s.enabled = false;

        target = null;

        timer = 0;
        cooldown = 0;

        chainActive = false;
        rocketUsed = false;

        resetSpear();

        stage = Stage.SEARCH;

        s.status = "STOPPED";
    }

    private static void stopWith(String reason) {

        stop();

        s.status = reason;
    }

    private static void resetSpear() {

        spearAttempts = 0;
        spearBoosts = 0;
        spearFailures = 0;

        spearReadyTicks = 0;
        spearRetryTicks = 0;

        spearSpeedBefore = 0;
        spearDistanceBefore = 0;

        spearDisabled = false;

        approachTicks = 0;
    }

    private static void change(Stage next) {

        if (next != Stage.DIVE
                && next != Stage.APPROACH
                && next != Stage.SPEAR_PREPARE
                && next != Stage.SPEAR_RELOAD) {

            releaseForward(
                    MinecraftClient.getInstance()
            );
        }

        stage = next;

        timer = 0;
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

            stopWith("PLAYER DEAD");
            return;
        }

        if (p.getHealth() <= 6.0F) {

            stopWith("LOW HEALTH");
            return;
        }

        if (mc.currentScreen != null) {

            releaseForward(mc);

            s.status = "PAUSED";

            return;
        }

        timer++;

        if (spearRetryTicks > 0) {
            spearRetryTicks--;
        }

        if (cooldown > 0) {

            cooldown--;

            return;
        }

        if (stage != Stage.SEARCH
                && stage != Stage.RECOVER
                && !validTarget(mc, target)) {

            target = findTarget(mc);

            if (target == null) {

                releaseForward(mc);

                if (p.isOnGround()) {

                    change(Stage.SEARCH);

                } else {

                    change(Stage.RECOVER);
                }

                return;
            }

            resetSpear();
        }

        if (!s.targetLock
                && target != null
                && stage != Stage.STRIKE
                && stage != Stage.CHECK_BURST
                && stage != Stage.SPEAR_VERIFY) {

            LivingEntity nearest = findTarget(mc);

            if (nearest != null && nearest != target) {

                target = nearest;

                resetSpear();
            }
        }

        if (stage == Stage.APPROACH
                || stage == Stage.GLIDE
                || stage == Stage.SPEAR_PREPARE
                || stage == Stage.SPEAR_ATTACK
                || stage == Stage.SPEAR_VERIFY
                || stage == Stage.SPEAR_RELOAD) {

            approachTicks++;
        }

        switch (stage) {

            case SEARCH -> search(mc, p);

            case PREPARE -> prepare(mc, p);

            case PEARL_AIM -> pearlAim(mc, p);

            case PEARL_THROW -> pearlThrow(mc, p);

            case WIND_THROW -> windThrow(mc, p);

            case WAIT_LAUNCH -> waitLaunch(mc, p);

            case TAKEOFF -> takeoff(mc, p);

            case CLIMB -> climb(mc, p);

            case APPROACH -> approach(mc, p);

            case GLIDE -> glide(mc, p);

            case SPEAR_PREPARE -> spearPrepare(mc, p);

            case SPEAR_ATTACK -> spearAttack(mc, p);

            case SPEAR_VERIFY -> spearVerify(mc, p);

            case SPEAR_RELOAD -> spearReload(mc, p);

            case DIVE -> dive(mc, p);

            case STRIKE -> strike(mc, p);

            case CHECK_BURST -> checkBurst(mc, p);

            case BURST_RISE -> burstRise(mc, p);

            case RECOVER -> recover(mc, p);
        }
    }

    /*
     * TARGET SEARCH
     */

    private static void search(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "SEARCHING";

        releaseForward(mc);

        target = findTarget(mc);

        if (target == null) {
            return;
        }

        resetSpear();

        chainActive = false;
        rocketUsed = false;

        change(Stage.PREPARE);
    }

    private static LivingEntity findTarget(
            MinecraftClient mc
    ) {

        if (mc.player == null || mc.world == null) {
            return null;
        }

        ClientPlayerEntity p = mc.player;

        LivingEntity best = null;

        double bestDistance = Double.MAX_VALUE;

        Box searchBox = p.getBoundingBox().expand(
                s.detectionRange,
                Math.max(64.0, s.detectionRange),
                s.detectionRange
        );

        for (LivingEntity entity :
                mc.world.getEntitiesByClass(
                        LivingEntity.class,
                        searchBox,
                        candidate -> true
                )) {

            if (!validTarget(mc, entity)) {
                continue;
            }

            double dx = entity.getX() - p.getX();

            double dz = entity.getZ() - p.getZ();

            double distance = dx * dx + dz * dz;

            if (distance
                    > s.detectionRange * s.detectionRange) {

                continue;
            }

            if (distance < bestDistance) {

                bestDistance = distance;

                best = entity;
            }
        }

        return best;
    }

    private static boolean validTarget(
            MinecraftClient mc,
            LivingEntity entity
    ) {

        if (mc.player == null
                || mc.world == null
                || entity == null) {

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
     * EQUIPMENT PREPARATION
     */

    private static void prepare(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "PREPARING";

        releaseForward(mc);

        if (findItem(p, Items.MACE) == -1) {

            stopWith("NEED MACE");

            return;
        }

        if (!p.isOnGround()) {

            change(Stage.APPROACH);

            return;
        }

        resetSpear();

        chainActive = false;

        rocketUsed = false;

        if (s.usesPearl()) {

            if (!s.autoPearl) {

                stopWith("ENABLE PEARL");

                return;
            }

            if (!s.autoWindCharge) {

                stopWith("ENABLE WIND");

                return;
            }

            if (findItem(p, Items.ENDER_PEARL) == -1) {

                stopWith("NEED PEARL");

                return;
            }

            if (findItem(p, Items.WIND_CHARGE) == -1) {

                stopWith("NEED WIND CHARGE");

                return;
            }

            /*
             * A spear is no longer required
             * when the target is close.
             */

            if (s.usesSpear()
                    && findSpear(p) == -1) {

                spearDisabled = true;
            }

            if (s.autoChestplate) {

                equipChestplate(mc, p);
            }

            change(Stage.PEARL_AIM);

            return;
        }

        if (!hasElytra(p)) {

            stopWith("NEED ELYTRA");

            return;
        }

        if (s.fireworkBoost
                && findItem(p, Items.FIREWORK_ROCKET)
                == -1) {

            stopWith("NEED FIREWORKS");

            return;
        }

        launchY = p.getY();

        if (!equipElytra(mc, p)) {

            stopWith("ELYTRA FAILED");

            return;
        }

        change(Stage.TAKEOFF);
    }

    /*
     * PEARL + WIND LAUNCH
     */

    private static void pearlAim(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "AIMING UP";

        releaseForward(mc);

        int slot = findItem(
                p,
                Items.ENDER_PEARL
        );

        if (slot == -1) {

            stopWith("NEED PEARL");

            return;
        }

        select(p, slot);

        p.setPitch(-90.0F);

        if (!p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        if (itemCooling(p, slot)) {

            s.status = "PEARL COOLDOWN";

            return;
        }

        if (timer >= 3) {

            change(Stage.PEARL_THROW);
        }
    }

    private static void pearlThrow(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "THROWING PEARL";

        p.setPitch(-90.0F);

        int slot = findItem(
                p,
                Items.ENDER_PEARL
        );

        if (slot == -1) {

            stopWith("NEED PEARL");

            return;
        }

        if (itemCooling(p, slot)) {

            change(Stage.PEARL_AIM);

            return;
        }

        launchY = p.getY();

        if (use(mc, p, slot)) {

            change(Stage.WIND_THROW);

        } else if (timer > 20) {

            stopWith("PEARL FAILED");
        }
    }

    private static void windThrow(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "WIND UP";

        p.setPitch(-90.0F);

        int slot = findItem(
                p,
                Items.WIND_CHARGE
        );

        if (slot == -1) {

            stopWith("NEED WIND CHARGE");

            return;
        }

        select(p, slot);

        if (timer < Math.max(1, s.pearlDelayTicks)) {

            return;
        }

        if (itemCooling(p, slot)) {

            if (timer > 15) {

                change(Stage.WAIT_LAUNCH);
            }

            return;
        }

        if (use(mc, p, slot)) {

            change(Stage.WAIT_LAUNCH);

        } else if (timer > 15) {

            change(Stage.WAIT_LAUNCH);
        }
    }

    private static void waitLaunch(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "WAITING LAUNCH";

        /*
         * Start preparing the spear early,
         * but only for a distant target.
         */

        if (s.usesSpear()
                && s.autoSpear
                && !spearDisabled
                && horizontal(p) > CLOSE_DISTANCE) {

            int spear = findSpear(p);

            if (spear != -1) {

                select(p, spear);
            }

        } else if (s.autoMace) {

            equipMace(p);
        }

        if (!p.isOnGround()
                && p.getY() - launchY > 2.5) {

            failedLaunches = 0;

            s.launchCount++;

            approachTicks = 0;

            change(Stage.APPROACH);

            return;
        }

        if (timer > 100) {

            failedLaunches++;

            if (failedLaunches >= 2) {

                stopWith("LAUNCH FAILED");

                return;
            }

            if (p.isOnGround()) {

                change(Stage.PREPARE);

            } else {

                change(Stage.RECOVER);
            }
        }
    }

    /*
     * CLASSIC ELYTRA + FIREWORK
     */

    private static void takeoff(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "TAKEOFF";

        if (!wearingElytra(p)) {

            if (!equipElytra(mc, p)) {

                stopWith("NEED ELYTRA");

                return;
            }
        }

        faceHorizontal(p);

        p.setPitch(-55.0F);

        if (p.isOnGround()) {

            if (timer <= 2 || timer % 10 == 0) {

                p.jump();
            }

        } else if (!p.isGliding()
                && p.getVelocity().y < 0) {

            requestGlide(p);
        }

        if (p.isGliding()) {

            s.launchCount++;

            change(Stage.CLIMB);

            return;
        }

        if (timer > 80) {

            change(Stage.RECOVER);
        }
    }

    private static void climb(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        s.status = "CLIMBING";

        if (p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        if (!p.isGliding()) {

            requestGlide(p);

            if (timer > 50) {

                change(Stage.RECOVER);
            }

            return;
        }

        faceHorizontal(p);

        if (s.combatMode
                == BotSettings.CombatMode.HIGH_DAMAGE) {

            p.setPitch(-70.0F);

        } else {

            p.setPitch(-55.0F);
        }

        if (s.fireworkBoost && !rocketUsed) {

            if (fireRocket(mc, p)) {

                rocketUsed = true;
            }
        }

        double gained = p.getY() - launchY;

        if (gained >= s.flightHeight
                || timer > 90
                || (timer > 20
                && gained > 5
                && p.getVelocity().y < 0)) {

            change(Stage.DIVE);
        }
    }

    /*
     * SMART APPROACH
     */

    private static void approach(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        double distance = horizontal(p);

        double height = height(p);

        s.status = "APPROACH "
                + (int) distance + "M";

        if (approachTicks > MAX_APPROACH_TICKS) {

            beginDive(mc, p);

            return;
        }

        /*
         * METHOD 2
         * PEARL + WIND + MACE ONLY
         */

        if (s.method == BotSettings.Method.PEARL) {

            if (s.autoChestplate) {

                equipChestplate(mc, p);
            }

            if (s.autoMace) {

                equipMace(p);
            }

            change(Stage.DIVE);

            return;
        }

        /*
         * METHOD 3
         * PEARL + WIND + ELYTRA
         */

        if (s.method == BotSettings.Method.GLIDE) {

            if (s.smartElytra
                    && distance > s.glideDistance
                    && height > 4.0
                    && hasElytra(p)) {

                equipElytra(mc, p);

                change(Stage.GLIDE);

            } else {

                beginDive(mc, p);
            }

            return;
        }

        /*
         * CLASSIC ELYTRA
         */

        if (s.method == BotSettings.Method.ELYTRA) {

            if (hasElytra(p) && height > 4.0) {

                equipElytra(mc, p);

                change(Stage.GLIDE);

            } else {

                beginDive(mc, p);
            }

            return;
        }

        /*
         * METHOD 1
         * SMART MULTI-SPEAR
         */

        if (shouldFinishSpear(p)) {

            beginDive(mc, p);

            return;
        }

        if (!canUseSpear(p)) {

            if (s.smartElytra
                    && hasElytra(p)
                    && distance > s.glideDistance
                    && height > MIN_GLIDE_HEIGHT) {

                equipElytra(mc, p);

                change(Stage.GLIDE);

            } else {

                beginDive(mc, p);
            }

            return;
        }

        int slot = findSpear(p);

        if (slot != -1) {

            select(p, slot);
        }

        change(Stage.SPEAR_PREPARE);
    }

    /*
     * SMART SPEAR DECISIONS
     */

    private static boolean canUseSpear(
            ClientPlayerEntity p
    ) {

        return s.usesSpear()
                && s.autoSpear
                && !spearDisabled
                && findSpear(p) != -1
                && spearAttempts < MAX_SPEAR_ATTEMPTS
                && spearFailures < MAX_FAILED_SPEARS
                && approachTicks < MAX_APPROACH_TICKS;
    }

    private static boolean shouldFinishSpear(
            ClientPlayerEntity p
    ) {

        double distance = horizontal(p);

        double height = height(p);

        if (distance <= CLOSE_DISTANCE) {

            return true;
        }

        if (height < MIN_SPEAR_HEIGHT
                && p.getVelocity().y <= 0) {

            return true;
        }

        /*
         * Do not dash again if existing
         * momentum should carry us close.
         */

        double forwardSpeed = towardSpeed(p);

        double projectedDistance =
                distance - Math.max(0, forwardSpeed) * 3.0;

        if (forwardSpeed > 0.45
                && projectedDistance <= CLOSE_DISTANCE) {

            return true;
        }

        if (approachTicks > MAX_APPROACH_TICKS) {

            return true;
        }

        return false;
    }

    private static boolean spearReady(
            ClientPlayerEntity p,
            int slot
    ) {

        if (slot < 0) {

            return false;
        }

        if (!isSpear(p.getMainHandStack())) {

            return false;
        }

        if (itemCooling(p, slot)) {

            return false;
        }

        if (p.getAttackCooldownProgress(0.0F)
                < 0.99F) {

            return false;
        }

        return spearRetryTicks <= 0;
    }

    /*
     * SPEAR PREPARATION
     */

    private static void spearPrepare(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        if (shouldFinishSpear(p)) {

            beginDive(mc, p);

            return;
        }

        if (!canUseSpear(p)) {

            fallbackApproach(mc, p);

            return;
        }

        int slot = findSpear(p);

        if (slot == -1) {

            fallbackApproach(mc, p);

            return;
        }

        select(p, slot);

        double distance = horizontal(p);

        double height = height(p);

        aimSpear(p);

        double progress =
                p.getAttackCooldownProgress(0.0F);

        int percent = Math.min(
                100,
                (int) (progress * 100.0)
        );

        s.status = "SPEAR "
                + percent + "% "
                + (int) distance + "M";

        /*
         * Long distance:
         * glide during spear preparation
         * to conserve altitude.
         */

        if (!spearReady(p, slot)) {

            spearReadyTicks = 0;

            if (s.smartElytra
                    && distance > s.spearDistance
                    && height > MIN_GLIDE_HEIGHT
                    && hasElytra(p)
                    && p.getVelocity().y < 0) {

                equipElytra(mc, p);

                if (!p.isGliding()) {

                    if (timer % 3 == 0) {

                        requestGlide(p);
                    }
                }

                if (p.isGliding()) {

                    slowGlideAim(p);
                }

                releaseForward(mc);

            } else if (!p.isGliding()) {

                steerForward(mc, p);
            }

            if (timer > 80) {

                spearDisabled = true;

                fallbackApproach(mc, p);
            }

            return;
        }

        /*
         * The spear has finished charging.
         */

        if (p.isGliding() || wearingElytra(p)) {

            if (!s.autoChestplate
                    || !equipChestplate(mc, p)) {

                fallbackApproach(mc, p);

                return;
            }

            spearReadyTicks = 0;

            return;
        }

        spearReadyTicks++;

        if (spearReadyTicks < 2) {

            return;
        }

        releaseForward(mc);

        change(Stage.SPEAR_ATTACK);
    }

    /*
     * SPEAR LUNGE
     */

    private static void spearAttack(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        if (shouldFinishSpear(p)) {

            beginDive(mc, p);

            return;
        }

        if (!canUseSpear(p)) {

            fallbackApproach(mc, p);

            return;
        }

        int slot = findSpear(p);

        if (slot == -1) {

            fallbackApproach(mc, p);

            return;
        }

        select(p, slot);

        if (!spearReady(p, slot)
                || p.isGliding()) {

            change(Stage.SPEAR_PREPARE);

            return;
        }

        aimSpear(p);

        s.status = "LUNGE "
                + (spearAttempts + 1);

        /*
         * Give the new aim one client tick
         * before sending attack input.
         */

        if (timer < 2) {

            return;
        }

        if (horizontal(p) <= CLOSE_DISTANCE) {

            beginDive(mc, p);

            return;
        }

        spearSpeedBefore = towardSpeed(p);

        spearDistanceBefore = horizontal(p);

        spearAttempts++;

        spearReadyTicks = 0;

        releaseForward(mc);

        /*
         * Use normal Minecraft attack input.
         * Does not bypass the spear cooldown.
         */

        KeyBinding.onKeyPressed(
                KeyBindingHelper.getBoundKeyOf(
                        mc.options.attackKey
                )
        );

        change(Stage.SPEAR_VERIFY);
    }

    /*
     * CHECK FOR SPEAR MOVEMENT
     */

    private static void spearVerify(
            MinecraftClient mc,
            ClientPlayerEntity p
    ) {

        if (p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        double distance = horizontal(p);

        if (distance <= CLOSE_DISTANCE) {

            beginDive(mc, p);

            return;
        }

        if (height(p) < MIN_SPEAR_HEIGHT
                && p.getVelocity().y < 0) {

            beginDive(mc, p);

            return;
        }

        aimSpear(p);

        double speed = towardSpeed(p);

        double speedIncrease =
                speed - spearSpeedBefore;

        double moved =
                spearDistanceBefore - distance;

        s.status = "CHECKING LUNGE";

        /*
         * Movement is a heuristic.
         * It cannot conclusively prove that
         * the server accepted a Lunge.
         */

        boolean boosted =
                speedIncrease > 0.20
                || (speed > 0.65
                && moved > 1.0
                && speedIncrease > 0.08);
