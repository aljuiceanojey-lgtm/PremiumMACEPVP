package dev.macebot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;

import net.minecraft.screen.slot.SlotActionType;

import net.minecraft.text.Text;

import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;

public class CombatManager {

    private static final BotSettings settings =
        MaceBotClient.SETTINGS;

    private static LivingEntity target;

    private static int timer = 0;
    private static int cooldown = 0;

    private static long lastAttack = 0;
    private static long lastFirework = 0;

    private static boolean chainActive = false;
    private static boolean diveBoostUsed = false;

    private static int lastGlideAttempt = -10;

    private enum Stage {

        SEARCH,
        PREPARE,
        TAKEOFF,
        CLIMB,
        DIVE,
        STRIKE,

        CHECK_BURST,
        BURST_EQUIP,
        BURST_GLIDE,
        BURST_BOOST,

        RECOVER
    }

    private static Stage stage = Stage.SEARCH;

    // ============================
    // START AND STOP
    // ============================

    public static void toggle() {

        if (settings.enabled) {

            stop();

        } else {

            start();
        }
    }

    public static void start() {

        settings.enabled = true;

        settings.status = "SEARCHING";

        settings.smashCount = 0;
        settings.chainCount = 0;

        target = null;

        timer = 0;
        cooldown = 0;

        lastAttack = 0;
        lastFirework = 0;

        chainActive = false;
        diveBoostUsed = false;

        lastGlideAttempt = -10;

        stage = Stage.SEARCH;

        message("§aFast Re-Dive enabled!");
    }

    public static void stop() {

        settings.enabled = false;

        settings.status = "STOPPED";

        target = null;

        timer = 0;
        cooldown = 0;

        chainActive = false;
        diveBoostUsed = false;

        stage = Stage.SEARCH;

        message("§cBot stopped!");
    }

    private static void fail(String reason) {

        stop();

        settings.status = reason;

        message("§c" + reason);
    }

    private static void message(String text) {

        MinecraftClient mc =
            MinecraftClient.getInstance();

        if (mc.player != null) {

            mc.player.sendMessage(

                Text.literal(
                    "§5[MACE BOT] §f" + text
                ),

                false
            );
        }
    }

    private static void changeStage(Stage next) {

        stage = next;

        timer = 0;

        lastGlideAttempt = -10;
    }

    // ============================
    // MAIN TICK
    // ============================

    public static void tick(MinecraftClient mc) {

        if (!settings.enabled) {

            return;
        }

        if (mc.player == null ||
            mc.world == null ||
            mc.interactionManager == null) {

            stop();

            return;
        }

        ClientPlayerEntity player = mc.player;

        if (!player.isAlive()) {

            fail("Player died");

            return;
        }

        if (player.getHealth() <= 6.0F) {

            fail("Low health");

            return;
        }

        if (mc.currentScreen != null) {

            return;
        }

        if (cooldown > 0) {

            cooldown--;

            return;
        }

        if (target != null) {

            if (!target.isAlive() ||
                target.isRemoved() ||
                mc.world.getEntityById(
                    target.getId()
                ) != target ||
                !validTarget(player, target)) {

                target = null;

                chainActive = false;

                changeStage(Stage.RECOVER);
            }
        }

        timer++;

        switch (stage) {

            case SEARCH ->
                search(mc, player);

            case PREPARE ->
                prepare(mc, player);

            case TAKEOFF ->
                takeoff(player);

            case CLIMB ->
                climb(mc, player);

            case DIVE ->
                dive(mc, player);

            case STRIKE ->
                strike(mc, player);

            case CHECK_BURST ->
                checkBurst(player);

            case BURST_EQUIP ->
                burstEquip(mc, player);

            case BURST_GLIDE ->
                burstGlide(mc, player);

            case BURST_BOOST ->
                burstBoost(mc, player);

            case RECOVER ->
                recover(player);
        }
    }

    // ============================
    // TARGET SEARCH
    // ============================

    private static void search(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "SEARCHING";

        if (!player.isOnGround()) {

            return;
        }

        target = findTarget(mc, player);

        if (target != null) {

            message(

                "§dTarget: §f" +
                target.getName().getString()
            );

            changeStage(Stage.PREPARE);
        }
    }

    private static LivingEntity findTarget(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        LivingEntity nearest = null;

        double nearestDistance =
            settings.detectionRange;

        for (LivingEntity entity :
            mc.world.getEntitiesByClass(

                LivingEntity.class,

                player.getBoundingBox().expand(
                    settings.detectionRange
                ),

                candidate -> true

            )) {

            if (!validTarget(player, entity)) {

                continue;
            }

            double distance =
                player.distanceTo(entity);

            if (distance < nearestDistance) {

                nearestDistance = distance;

                nearest = entity;
            }
        }

        return nearest;
    }

    private static boolean validTarget(
        ClientPlayerEntity player,
        LivingEntity entity
    ) {

        if (entity == null ||
            entity == player ||
            !entity.isAlive() ||
            entity.isRemoved() ||
            entity.isInvisible()) {

            return false;
        }

        if (entity instanceof PlayerEntity other) {

            if (other.isCreative() ||
                other.isSpectator() ||
                player.isTeammate(other)) {

                return false;
            }
        }

        return switch (settings.targetMode) {

            case PLAYERS ->
                entity instanceof PlayerEntity;

            case MOBS ->
                entity instanceof MobEntity;

            case BOTH ->
                entity instanceof PlayerEntity ||
                entity instanceof MobEntity;
        };
    }

    // ============================
    // INITIAL EQUIPMENT
    // ============================

    private static void prepare(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "PREPARING";

        if (target == null) {

            changeStage(Stage.SEARCH);

            return;
        }

        if (findItem(player, Items.MACE) == -1) {

            fail("No mace in hotbar");

            return;
        }

        if (!settings.fireworkBoost) {

            fail("Enable fireworks");

            return;
        }

        if (findItem(
            player,
            Items.FIREWORK_ROCKET
        ) == -1) {

            fail("No fireworks");

            return;
        }

        if (timer > 50) {

            fail("Equipment timeout");

            return;
        }

        if (!wearingElytra(player)) {

            int slot = findItem(
                player,
                Items.ELYTRA
            );

            if (slot == -1) {

                fail("No Elytra");

                return;
            }

            swapChest(mc, player, slot);

            cooldown = 1;

            return;
        }

        if (settings.autoChestplate &&
            findChestplate(player) == -1) {

            fail("No chestplate");

            return;
        }

        chainActive = false;
        diveBoostUsed = false;

        changeStage(Stage.TAKEOFF);
    }

    // ============================
    // ELYTRA TAKEOFF
    // ============================

    private static void takeoff(
        ClientPlayerEntity player
    ) {

        settings.status = "TAKEOFF";

        if (target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (timer > 80) {

            fail("Takeoff failed");

            return;
        }

        if (player.isGliding()) {

            changeStage(Stage.CLIMB);

            return;
        }

        aimAt(

            player,

            target.getX(),
            player.getEyeY(),
            target.getZ(),

            50.0F
        );

        player.setPitch(-35.0F);

        if (player.isOnGround()) {

            player.jump();

            return;
        }

        requestGlide(player);
    }

    // ============================
    // GLIDING REQUEST
    // ============================

    private static void requestGlide(
        ClientPlayerEntity player
    ) {

        if (player.isGliding() ||
            player.isOnGround() ||
            !wearingElytra(player)) {

            return;
        }

        if (player.getVelocity().y >= 0.0) {

            return;
        }

        if (timer - lastGlideAttempt < 2) {

            return;
        }

        player.networkHandler.sendPacket(

            new ClientCommandC2SPacket(

                player,

                ClientCommandC2SPacket
                    .Mode.START_FALL_FLYING
            )
        );

        lastGlideAttempt = timer;
    }

    // ============================
    // INITIAL CLIMB
    // ============================

    private static void climb(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "BOOSTING";

        if (target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (timer > 120) {

            fail("Flight timeout");

            return;
        }

        if (!player.isGliding()) {

            if (player.isOnGround()) {

                changeStage(Stage.PREPARE);
            }

            return;
        }

        double height =

            player.getY() - target.getY();

        if (height >= settings.flightHeight) {

            changeStage(Stage.DIVE);

            return;
        }

        aimAt(

            player,

            target.getX(),
            player.getEyeY(),
            target.getZ(),

            45.0F
        );

        player.setPitch(

            settings.combatMode ==
                BotSettings.CombatMode.AGGRESSIVE

                ? -55.0F

                : -70.0F
        );

        long now = System.currentTimeMillis();

        if (now - lastFirework >=
            settings.fireworkDelay) {

            if (!useRocket(mc, player)) {

                fail("No fireworks");
            }
        }
    }

    // ============================
    // FIREWORK USE
    // ============================

    private static boolean useRocket(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        if (!settings.fireworkBoost ||
            !player.isGliding()) {

            return false;
        }

        int slot = findItem(

            player,

            Items.FIREWORK_ROCKET
        );

        if (slot == -1) {

            return false;
        }

        selectSlot(player, slot);

        mc.interactionManager.interactItem(

            player,

            Hand.MAIN_HAND
        );

        lastFirework =
            System.currentTimeMillis();

        return true;
    }

    // ============================
    // FAST ELYTRA DIVE
    // ============================

    private static void dive(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = chainActive

            ? "FAST RE-DIVE"

            : "DIVING";

        if (target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (player.isOnGround()) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (timer > 140) {

            fail("Dive timeout");

            return;
        }

        trackTarget(

            player,

            chainActive ? 85.0F : 65.0F
        );

        double distance =
            player.distanceTo(target);

        double height =
            player.getY() - target.getY();

        double verticalSpeed =
            Math.abs(player.getVelocity().y);

        // Switch earlier when descending fast.

        double swapDistance =

            Math.min(

                14.0,

                7.0 + verticalSpeed * 2.0
            );

        if (settings.autoChestplate &&
            wearingElytra(player) &&
            distance <= swapDistance &&
            height > 1.5 &&
            player.getVelocity().y < 0.0) {

            int chestSlot =
                findChestplate(player);

            if (chestSlot != -1) {

                swapChest(

                    mc,

                    player,

                    chestSlot
                );

                settings.status =
                    "CHESTPLATE";
            }
        }

        if (settings.autoMace &&
            distance < 14.0) {

            equipMace(player);
        }

        if (distance < 5.0) {

            changeStage(Stage.STRIKE);

            strike(mc, player);
        }
    }

    // ============================
    // MACE STRIKE
    // ============================

    private static void strike(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "SMASH";

        if (target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        trackTarget(player, 90.0F);

        if (settings.autoMace) {

            equipMace(player);
        }

        if (tryAttack(mc, player)) {

            return;
        }

        if (player.isOnGround() ||
            timer > 40) {

            changeStage(Stage.RECOVER);
        }
    }

    private static boolean tryAttack(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        if (target == null ||
            !target.isAlive()) {

            return false;
        }

        if (!player.getMainHandStack()
            .isOf(Items.MACE)) {

            return false;
        }

        if (player.isGliding() ||
            player.isOnGround()) {

            return false;
        }

        if (player.getVelocity().y >= 0.0) {

            return false;
        }

        if (player.fallDistance <= 1.5) {

            return false;
        }

        if (player.distanceTo(target) > 2.9F) {

            return false;
        }

        if (!player.canSee(target)) {

            return false;
        }

        long now = System.currentTimeMillis();

        if (now - lastAttack <
            settings.repeatDelay) {

            return false;
        }

        mc.interactionManager.attackEntity(

            player,

            target
        );

        player.swingHand(Hand.MAIN_HAND);

        lastAttack = now;

        settings.smashCount++;

        settings.status = "ATTACK SENT";

        changeStage(Stage.CHECK_BURST);

        return true;
    }

    // ============================
    // WIND BURST III DETECTION
    // ============================

    private static void checkBurst(
        ClientPlayerEntity player
    ) {

        settings.status = "CHECKING BURST";

        if (!settings.autoRepeat) {

            stop();

            return;
        }

        if (!settings.windBurstChain ||
            target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        // Detect upward launch after attack.

        if (player.getVelocity().y > 0.30 &&
            !player.isGliding() &&
            !player.isOnGround()) {

            chainActive = true;

            diveBoostUsed = false;

            settings.chainCount++;

            settings.status = "WIND BURST";

            changeStage(Stage.BURST_EQUIP);

            return;
        }

        if (timer > 12) {

            chainActive = false;

            changeStage(Stage.RECOVER);
        }
    }

    // ============================
    // NEW V1.3
    // EQUIP ELYTRA DURING ASCENT
    // ============================

    private static void burstEquip(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "BURST ELYTRA";

        if (target == null ||
            !settings.windBurstChain) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (player.isOnGround()) {

            changeStage(Stage.RECOVER);

            return;
        }

        trackTarget(player, 85.0F);

        if (timer > 40) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (wearingElytra(player)) {

            changeStage(Stage.BURST_GLIDE);

            return;
        }

        int elytraSlot = findItem(

            player,

            Items.ELYTRA
        );

        if (elytraSlot == -1) {

            // Continue with a normal falling
            // mace attempt if Elytra is missing.

            changeStage(Stage.DIVE);

            return;
        }

        if (timer == 1 || timer % 4 == 0) {

            swapChest(

                mc,

                player,

                elytraSlot
            );
        }
    }

    // ============================
    // NEW V1.3
    // OPEN ELYTRA AFTER WIND BURST
    // ============================

    private static void burstGlide(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "BURST GLIDE";

        if (target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (player.isOnGround()) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (!settings.targetLock) {

            LivingEntity nearest =

                findTarget(mc, player);

            if (nearest != null) {

                target = nearest;
            }
        }

        trackTarget(player, 90.0F);

        if (player.isGliding()) {

            changeStage(Stage.BURST_BOOST);

            return;
        }

        double height =

            player.getY() - target.getY();

        // If too close to the target, skip
        // the rocket and prepare the mace.

        if (height < 5.0 &&
            player.getVelocity().y < 0.0) {

            changeStage(Stage.DIVE);

            return;
        }

        // Minecraft normally allows Elytra
        // deployment once descent begins.

        if (player.getVelocity().y < 0.0) {

            requestGlide(player);
        }

        if (timer > 80) {

            changeStage(Stage.DIVE);
        }
    }

    // ============================
    // NEW V1.3
    // FIREWORK-ASSISTED RE-DIVE
    // ============================

    private static void burstBoost(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "RE-DIVE BOOST";

        if (target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (player.isOnGround()) {

            changeStage(Stage.RECOVER);

            return;
        }

        trackTarget(player, 90.0F);

        double distance =

            player.distanceTo(target);

        double height =

            player.getY() - target.getY();

        if (!player.isGliding()) {

            changeStage(Stage.DIVE);

            return;
        }

        // Skip rocket if there is not
        // enough distance for another boost.

        if (height < 6.0 ||
            distance < 7.0) {

            changeStage(Stage.DIVE);

            return;
        }

        // Allow the downward rotation
        // to reach the server first.

        if (timer < 2) {

            return;
        }

        if (!diveBoostUsed &&
            settings.fireworkBoost &&
            player.getPitch() > 15.0F) {

            useRocket(mc, player);

            diveBoostUsed = true;
        }

        changeStage(Stage.DIVE);
    }

    // ============================
    // RECOVERY
    // ============================

    private static void recover(
        ClientPlayerEntity player
    ) {

        settings.status = "RECOVERING";

        chainActive = false;

        diveBoostUsed = false;

        if (!settings.autoRepeat) {

            stop();

            return;
        }

        if (!player.isOnGround()) {

            if (timer > 200) {

                fail("Recovery timeout");
            }

            return;
        }

        long elapsed =

            System.currentTimeMillis() -
            lastAttack;

        if (elapsed < settings.repeatDelay) {

            return;
        }

        if (settings.targetLock &&
            target != null &&
            validTarget(player, target) &&
            player.distanceTo(target)
                <= settings.detectionRange) {

            changeStage(Stage.PREPARE);

        } else {

            target = null;

            changeStage(Stage.SEARCH);
        }
    }

    // ============================
    // FAST TARGET TRACKING
    // ============================

    private static void trackTarget(
        ClientPlayerEntity player,
        float speed
    ) {

        if (target == null) {

            return;
        }

        double prediction =

            chainActive ? 1.5 : 2.0;

        double x =

            target.getX() +

            target.getVelocity().x *
            prediction;

        double y =

            target.getY() +

            target.getHeight() * 0.55;

        double z =

            target.getZ() +

            target.getVelocity().z *
            prediction;

        aimAt(

            player,

            x,
            y,
            z,

            speed
        );
    }

    // ============================
    // ROTATION
    // ============================

    private static void aimAt(
        ClientPlayerEntity player,
        double x,
        double y,
        double z,
        float speed
    ) {

        double dx = x - player.getX();

        double dy = y - player.getEyeY();

        double dz = z - player.getZ();

        double horizontal =

            Math.sqrt(dx * dx + dz * dz);

        float yaw = (float)

            Math.toDegrees(

                Math.atan2(dz, dx)

            ) - 90.0F;

        float pitch = (float)

            -Math.toDegrees(

                Math.atan2(dy, horizontal)
            );

        float yawDifference =

            MathHelper.wrapDegrees(

                yaw - player.getYaw()
            );

        float pitchDifference =

            pitch - player.getPitch();

        float newYaw =

            player.getYaw() +

            MathHelper.clamp(

                yawDifference,

                -speed,

                speed
            );

        float newPitch =

            player.getPitch() +

            MathHelper.clamp(

                pitchDifference,

                -speed,

                speed
            );

        player.setYaw(newYaw);

        player.setPitch(

            MathHelper.clamp(

                newPitch,

                -90.0F,

                90.0F
            )
        );
    }

    // ============================
    // INVENTORY FUNCTIONS
    // ============================

    private static void equipMace(
        ClientPlayerEntity player
    ) {

        int slot = findItem(

            player,

            Items.MACE
        );

        if (slot != -1) {

            selectSlot(player, slot);
        }
    }

    private static int findItem(
        ClientPlayerEntity player,
        Item item
    ) {

        for (int i = 0; i < 9; i++) {

            if (player.getInventory()
                .getStack(i)
                .isOf(item)) {

                return i;
            }
        }

        return -1;
    }

    private static int findChestplate(
        ClientPlayerEntity player
    ) {

        Item[] chestplates = {

            Items.NETHERITE_CHESTPLATE,

            Items.DIAMOND_CHESTPLATE,

            Items.IRON_CHESTPLATE,

            Items.CHAINMAIL_CHESTPLATE,

            Items.GOLDEN_CHESTPLATE,

            Items.LEATHER_CHESTPLATE
        };

        for (Item item : chestplates) {

            int slot = findItem(player, item);

            if (slot != -1) {

                return slot;
            }
        }

        return -1;
    }

    private static boolean wearingElytra(
        ClientPlayerEntity player
    ) {

        return player.getEquippedStack(

            EquipmentSlot.CHEST

        ).isOf(Items.ELYTRA);
    }

    private static void swapChest(
        MinecraftClient mc,
        ClientPlayerEntity player,
        int hotbarSlot
    ) {

        if (hotbarSlot < 0 ||
            hotbarSlot > 8) {

            return;
        }

        if (mc.interactionManager == null) {

            return;
        }

        if (player.currentScreenHandler !=
            player.playerScreenHandler) {

            return;
        }

        mc.interactionManager.clickSlot(

            player.playerScreenHandler.syncId,

            6,

            hotbarSlot,

            SlotActionType.SWAP,

            player
        );
    }

    private static void selectSlot(
        ClientPlayerEntity player,
        int slot
    ) {

        if (slot >= 0 && slot < 9) {

            player.getInventory()
                .setSelectedSlot(slot);
        }
    }
}
