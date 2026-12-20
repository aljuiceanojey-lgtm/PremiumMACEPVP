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

    private static int timer;
    private static int cooldown;

    private static long lastAttack;
    private static long lastFirework;

    private static double attackY;

    private static boolean chainActive;

    private static boolean diveRocketUsed;

    private enum Stage {

        SEARCH,
        PREPARE,
        TAKEOFF,
        CLIMB,
        DIVE,
        STRIKE,
        CHECK_BURST,
        BURST_RISE,
        BURST_GLIDE,
        BURST_ROCKET,
        RECOVER
    }

    private static Stage stage = Stage.SEARCH;

    // START AND STOP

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

        attackY = 0;

        chainActive = false;
        diveRocketUsed = false;

        stage = Stage.SEARCH;

        message("§aFast Combo enabled!");
    }

    public static void stop() {

        settings.enabled = false;

        settings.status = "STOPPED";

        target = null;

        timer = 0;
        cooldown = 0;

        chainActive = false;
        diveRocketUsed = false;

        stage = Stage.SEARCH;

        message("§cBot stopped.");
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
                    "§5[MACEPVP] §f" + text
                ),

                false
            );
        }
    }

    private static void change(Stage next) {

        stage = next;

        timer = 0;
    }

    // MAIN TICK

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

        if (target != null &&

            (!validTarget(player, target) ||

            mc.world.getEntityById(
                target.getId()
            ) != target)) {

            target = null;

            chainActive = false;

            change(Stage.RECOVER);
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
                checkBurst(mc, player);

            case BURST_RISE ->
                burstRise(mc, player);

            case BURST_GLIDE ->
                burstGlide(mc, player);

            case BURST_ROCKET ->
                burstRocket(mc, player);

            case RECOVER ->
                recover(player);
        }
    }

    // TARGET SEARCH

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

            change(Stage.PREPARE);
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

    // PREPARATION

    private static void prepare(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "PREPARING";

        if (target == null) {

            change(Stage.SEARCH);

            return;
        }

        if (findItem(player, Items.MACE) == -1) {

            fail("No mace");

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

        change(Stage.TAKEOFF);
    }

    // INITIAL TAKEOFF

    private static void takeoff(
        ClientPlayerEntity player
    ) {

        settings.status = "TAKEOFF";

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        if (timer > 80) {

            fail("Takeoff failed");

            return;
        }

        if (player.isGliding()) {

            change(Stage.CLIMB);

            return;
        }

        aimAt(

            player,

            target.getX(),

            player.getEyeY(),

            target.getZ(),

            75.0F
        );

        player.setPitch(-35.0F);

        if (player.isOnGround()) {

            player.jump();

            return;
        }

        if (player.getVelocity().y < 0 &&
            timer % 2 == 0) {

            requestGlide(player);
        }
    }

    private static void requestGlide(
        ClientPlayerEntity player
    ) {

        if (player.isGliding() ||
            player.isOnGround() ||
            !wearingElytra(player)) {

            return;
        }

        player.networkHandler.sendPacket(

            new ClientCommandC2SPacket(

                player,

                ClientCommandC2SPacket
                    .Mode.START_FALL_FLYING
            )
        );
    }

    // INITIAL FIREWORK CLIMB

    private static void climb(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "BOOSTING";

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        if (timer > 120) {

            change(Stage.RECOVER);

            return;
        }

        if (!player.isGliding()) {

            if (player.isOnGround()) {

                change(Stage.PREPARE);
            }

            return;
        }

        double height =

            player.getY() - target.getY();

        if (height >= settings.flightHeight) {

            change(Stage.DIVE);

            return;
        }

        aimAt(

            player,

            target.getX(),

            player.getEyeY(),

            target.getZ(),

            60.0F
        );

        player.setPitch(

            settings.combatMode ==
                BotSettings.CombatMode.AGGRESSIVE

                ? -55.0F

                : -70.0F
        );

        if (System.currentTimeMillis()
            - lastFirework >= settings.fireworkDelay) {

            if (!useRocket(mc, player)) {

                fail("No fireworks");
            }
        }
    }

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

    // FAST DIVE

    private static void dive(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = chainActive

            ? "FAST RE-DIVE"

            : "DIVING";

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        if (player.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        if (timer > 140) {

            change(Stage.RECOVER);

            return;
        }

        trackTarget(player, 100.0F);

        double distance =
            player.distanceTo(target);

        double height =
            player.getY() - target.getY();

        double verticalSpeed =
            Math.abs(player.getVelocity().y);

        double swapDistance = Math.min(

            13.0,

            6.0 + verticalSpeed * 2.0
        );

        if (settings.autoChestplate &&
            wearingElytra(player) &&
            player.getVelocity().y < 0 &&
            height > 1.5 &&
            distance <= swapDistance) {

            int slot = findChestplate(player);

            if (slot != -1) {

                swapChest(mc, player, slot);

                settings.status = "CHESTPLATE";
            }
        }

        if (settings.autoMace &&
            distance < 14.0) {

            equipMace(player);
        }

        if (distance < 5.0 &&
            player.getVelocity().y < 0) {

            change(Stage.STRIKE);

            strike(mc, player);
        }
    }

    // MACE ATTACK

    private static void strike(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "SMASH";

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        trackTarget(player, 120.0F);

        if (settings.autoChestplate &&
            wearingElytra(player)) {

            int slot = findChestplate(player);

            if (slot != -1) {

                swapChest(mc, player, slot);
            }
        }

        if (settings.autoMace) {

            equipMace(player);
        }

        if (tryAttack(mc, player)) {

            return;
        }

        if (player.isOnGround() ||
            timer > 40) {

            change(Stage.RECOVER);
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

        if (player.getVelocity().y >= 0) {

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

        // Remember the elevation at impact.

        attackY = player.getY();

        mc.interactionManager.attackEntity(

            player,

            target
        );

        player.swingHand(Hand.MAIN_HAND);

        lastAttack = now;

        settings.smashCount++;

        diveRocketUsed = false;

        change(Stage.CHECK_BURST);

        return true;
    }

    // WIND BURST III DETECTION

    private static void checkBurst(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "CHECKING BURST";

        if (!settings.autoRepeat) {

            stop();

            return;
        }

        if (!settings.windBurstChain ||
            target == null) {

            change(Stage.RECOVER);

            return;
        }

        if (player.getVelocity().y > 0.25 &&
            !player.isGliding()) {

            chainActive = true;

            diveRocketUsed = false;

            settings.chainCount++;

            change(Stage.BURST_RISE);

            burstRise(mc, player);

            return;
        }

        if (timer > 15) {

            change(Stage.RECOVER);
        }
    }

    // FOUR-BLOCK WIND BURST TRIGGER

    private static void burstRise(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        double risen = Math.max(

            0.0,

            player.getY() - attackY
        );

        settings.status =

            "BURST " +

            (int) risen +

            "/" +

            settings.burstHeight;

        trackTarget(player, 120.0F);

        if (!settings.targetLock) {

            LivingEntity nearest =

                findTarget(mc, player);

            if (nearest != null) {

                target = nearest;
            }
        }

        if (player.isOnGround() &&
            timer > 3) {

            change(Stage.RECOVER);

            return;
        }

        // Trigger at the configured height.
        // Default: four blocks.

        if (risen >= settings.burstHeight) {

            int slot = findItem(

                player,

                Items.ELYTRA
            );

            if (!wearingElytra(player) &&
                slot != -1) {

                swapChest(mc, player, slot);
            }

            if (slot == -1 &&
                !wearingElytra(player)) {

                change(Stage.DIVE);

                return;
            }

            change(Stage.BURST_GLIDE);

            if (wearingElytra(player)) {

                requestGlide(player);
            }

            return;
        }

        // If the launch is too short,
        // continue with a normal mace dive.

        if (player.getVelocity().y <= 0 &&
            timer > 2) {

            change(Stage.DIVE);

            return;
        }

        if (timer > 80) {

            change(Stage.DIVE);
        }
    }

    // OPEN ELYTRA AFTER WIND BURST

    private static void burstGlide(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "BURST ELYTRA";

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        if (player.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        trackTarget(player, 120.0F);

        if (player.isGliding()) {

            change(Stage.BURST_ROCKET);

            burstRocket(mc, player);

            return;
        }

        if (!wearingElytra(player)) {

            int slot = findItem(

                player,

                Items.ELYTRA
            );

            if (slot == -1) {

                change(Stage.DIVE);

                return;
            }

            if (timer % 4 == 0) {

                swapChest(mc, player, slot);
            }
        }

        double height =

            player.getY() - target.getY();

        if (height < 3.5 &&
            player.getVelocity().y < 0) {

            change(Stage.DIVE);

            return;
        }

        // Try deployment at the trigger height.
        // Retry during descent if necessary.

        if (timer == 1 ||

            (player.getVelocity().y < 0 &&
             timer % 2 == 0)) {

            requestGlide(player);
        }

        if (timer > 80) {

            change(Stage.DIVE);
        }
    }

    // IMMEDIATE FIREWORK RE-DIVE

    private static void burstRocket(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "FAST ROCKET";

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        trackTarget(player, 140.0F);

        if (!player.isGliding()) {

            change(Stage.DIVE);

            return;
        }

        double height =

            player.getY() - target.getY();

        if (height < 3.5) {

            change(Stage.DIVE);

            return;
        }

        if (!diveRocketUsed &&
            settings.fireworkBoost &&
            player.getPitch() > 15.0F) {

            diveRocketUsed = useRocket(

                mc,

                player
            );
        }

        // Do not wait for the initial
        // climbing rocket delay.

        change(Stage.DIVE);
    }

    // RECOVERY

    private static void recover(
        ClientPlayerEntity player
    ) {

        settings.status = "RECOVERING";

        chainActive = false;

        diveRocketUsed = false;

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

        if (System.currentTimeMillis()
            - lastAttack < settings.repeatDelay) {

            return;
        }

        if (settings.targetLock &&
            target != null &&
            validTarget(player, target) &&
            player.distanceTo(target)
                <= settings.detectionRange) {

            change(Stage.PREPARE);

        } else {

            target = null;

            change(Stage.SEARCH);
        }
    }

    // TARGET TRACKING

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

        player.setYaw(

            player.getYaw() +

            MathHelper.clamp(

                yawDifference,

                -speed,

                speed
            )
        );

        player.setPitch(

            MathHelper.clamp(

                player.getPitch() +

                MathHelper.clamp(

                    pitchDifference,

                    -speed,

                    speed
                ),

                -90.0F,

                90.0F
            )
        );
    }

    // INVENTORY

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
        int slot
    ) {

        if (slot < 0 || slot > 8) {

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

            slot,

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
