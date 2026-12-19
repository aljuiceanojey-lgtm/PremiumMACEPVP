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

    private static LivingEntity target = null;

    private static int timer = 0;
    private static int cooldown = 0;

    private static long lastAttack = 0;
    private static long lastFirework = 0;

    private static boolean chainActive = false;

    private enum Stage {

        SEARCH,
        PREPARE,
        TAKEOFF,
        CLIMB,
        DIVE,
        STRIKE,
        CHECK_BURST,
        BURST_ASCENT,
        BURST_DESCENT,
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

        stage = Stage.SEARCH;

        message("§aBot enabled!");
    }

    public static void stop() {

        settings.enabled = false;

        settings.status = "STOPPED";

        target = null;

        timer = 0;
        cooldown = 0;

        chainActive = false;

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
                takeoff(mc, player);

            case CLIMB ->
                climb(mc, player);

            case DIVE ->
                dive(mc, player);

            case STRIKE ->
                strike(mc, player);

            case CHECK_BURST ->
                checkBurst(player);

            case BURST_ASCENT ->
                burstAscent(mc, player);

            case BURST_DESCENT ->
                burstDescent(mc, player);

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

                entity -> true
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
    // EQUIPMENT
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

            cooldown = 3;

            return;
        }

        if (settings.autoChestplate &&
            findChestplate(player) == -1) {

            fail("No chestplate");

            return;
        }

        chainActive = false;

        changeStage(Stage.TAKEOFF);
    }

    // ============================
    // TAKEOFF
    // ============================

    private static void takeoff(
        MinecraftClient mc,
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

            35.0F
        );

        player.setPitch(-30.0F);

        if (player.isOnGround()) {

            player.jump();

            return;
        }

        if (player.getVelocity().y < 0.0 &&
            timer % 2 == 0) {

            player.networkHandler.sendPacket(

                new ClientCommandC2SPacket(

                    player,

                    ClientCommandC2SPacket
                        .Mode.START_FALL_FLYING
                )
            );
        }
    }

    // ============================
    // FIREWORK BOOST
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

            30.0F
        );

        if (settings.combatMode ==
            BotSettings.CombatMode.AGGRESSIVE) {

            player.setPitch(-55.0F);

        } else {

            player.setPitch(-70.0F);
        }

        long now = System.currentTimeMillis();

        if (now - lastFirework >=
            settings.fireworkDelay) {

            int rocketSlot = findItem(

                player,

                Items.FIREWORK_ROCKET
            );

            if (rocketSlot == -1) {

                fail("Out of fireworks");

                return;
            }

            selectSlot(player, rocketSlot);

            mc.interactionManager.interactItem(

                player,

                Hand.MAIN_HAND
            );

            lastFirework = now;
        }
    }

    // ============================
    // ELYTRA DIVE
    // ============================

    private static void dive(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "DIVING";

        if (target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (timer > 160) {

            fail("Dive timeout");

            return;
        }

        if (player.isOnGround()) {

            changeStage(Stage.RECOVER);

            return;
        }

        trackTarget(player, 45.0F);

        double distance =

            player.distanceTo(target);

        double height =

            player.getY() - target.getY();

        if (settings.autoChestplate &&
            wearingElytra(player) &&
            distance < 9.0 &&
            height > 2.0 &&
            player.getVelocity().y < 0.0) {

            int chestSlot =
                findChestplate(player);

            if (chestSlot != -1) {

                swapChest(

                    mc,

                    player,

                    chestSlot
                );
            }
        }

        if (settings.autoMace &&
            distance < 11.0) {

            equipMace(player);
        }

        if (distance < 5.0) {

            changeStage(Stage.STRIKE);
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

        trackTarget(player, 65.0F);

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

        if (player.getVelocity().y > 0.30 &&
            !player.isGliding()) {

            chainActive = true;

            settings.chainCount++;

            settings.status = "WIND BURST";

            changeStage(Stage.BURST_ASCENT);

            return;
        }

        if (timer > 12) {

            chainActive = false;

            changeStage(Stage.RECOVER);
        }
    }

    // ============================
    // WIND BURST UPWARD MOVEMENT
    // ============================

    private static void burstAscent(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "BURST UP";

        if (!settings.windBurstChain ||
            target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (settings.autoMace) {

            equipMace(player);
        }

        if (!settings.targetLock) {

            LivingEntity nearest =

                findTarget(mc, player);

            if (nearest != null) {

                target = nearest;
            }
        }

        trackTarget(player, 70.0F);

        if (player.isOnGround()) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (player.getVelocity().y <= 0.0) {

            changeStage(Stage.BURST_DESCENT);

            return;
        }

        if (timer > 100) {

            changeStage(Stage.RECOVER);
        }
    }

    // ============================
    // WIND BURST DESCENT
    // NO ELYTRA OR FIREWORKS
    // ============================

    private static void burstDescent(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "CHAIN DIVE";

        if (target == null) {

            changeStage(Stage.RECOVER);

            return;
        }

        if (settings.autoMace) {

            equipMace(player);
        }

        trackTarget(player, 80.0F);

        if (tryAttack(mc, player)) {

            return;
        }

        if (player.isOnGround() ||
            timer > 120) {

            chainActive = false;

            changeStage(Stage.RECOVER);
        }
    }

    // ============================
    // RECOVERY
    // ============================

    private static void recover(
        ClientPlayerEntity player
    ) {

        settings.status = "RECOVERING";

        chainActive = false;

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
    // TARGET ROTATION
    // ============================

    private static void trackTarget(
        ClientPlayerEntity player,
        float speed
    ) {

        if (target == null) {

            return;
        }

        double prediction =

            chainActive ? 1.0 : 2.0;

        double x =

            target.getX() +

            target.getVelocity().x * prediction;

        double y =

            target.getY() +

            target.getHeight() * 0.55;

        double z =

            target.getZ() +

            target.getVelocity().z * prediction;

        aimAt(

            player,

            x,
            y,
            z,

            speed
        );
    }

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
    // INVENTORY MANAGEMENT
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
