package dev.macebot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

import net.minecraft.network.packet.c2s.play
        .ClientCommandC2SPacket;

import net.minecraft.screen.slot.SlotActionType;

import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;

import java.util.Comparator;

public class CombatManager {

    private static final BotSettings settings =
        MaceBotClient.SETTINGS;

    private static LivingEntity target;

    private static int timer = 0;
    private static int cooldown = 0;
    private static int flightTicks = 0;

    private static long lastFirework = 0;

    private enum Stage {

        SEARCH,
        PREPARE,
        TAKEOFF,
        CLIMB,
        DIVE,
        STRIKE,
        RECOVER
    }

    private static Stage stage = Stage.SEARCH;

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

        target = null;
        timer = 0;
        cooldown = 0;
        flightTicks = 0;
        lastFirework = 0;

        stage = Stage.SEARCH;

        message("Bot enabled");
    }

    public static void stop() {

        settings.enabled = false;

        settings.status = "STOPPED";

        target = null;
        timer = 0;
        cooldown = 0;
        flightTicks = 0;

        stage = Stage.SEARCH;

        message("Bot stopped");
    }

    private static void fail(String reason) {

        stop();

        settings.status = reason;

        message(reason);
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
            (!target.isAlive() ||
             target.isRemoved())) {

            target = null;

            stage = Stage.RECOVER;

            timer = 0;
        }

        timer++;

        switch (stage) {

            case SEARCH -> search(mc, player);

            case PREPARE -> prepare(mc, player);

            case TAKEOFF -> takeoff(mc, player);

            case CLIMB -> climb(mc, player);

            case DIVE -> dive(mc, player);

            case STRIKE -> strike(mc, player);

            case RECOVER -> recover(mc, player);
        }
    }

    private static void changeStage(Stage next) {

        stage = next;

        timer = 0;
    }

    private static void search(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "SEARCHING";

        if (!player.isOnGround()) {
            return;
        }

        target = mc.world.getEntitiesByClass(
            LivingEntity.class,

            player.getBoundingBox().expand(
                settings.detectionRange
            ),

            entity -> validTarget(player, entity)

        ).stream().min(

            Comparator.comparingDouble(
                entity -> player.squaredDistanceTo(entity)
            )

        ).orElse(null);

        if (target != null) {

            message(
                "Target: " +
                target.getName().getString()
            );

            changeStage(Stage.PREPARE);
        }
    }

    private static boolean validTarget(
        ClientPlayerEntity player,
        LivingEntity entity
    ) {

        if (entity == player ||
            !entity.isAlive() ||
            entity.isRemoved() ||
            entity.isSpectator() ||
            entity.isInvisible()) {

            return false;
        }

        if (player.distanceTo(entity) >
            settings.detectionRange) {

            return false;
        }

        if (entity instanceof PlayerEntity other) {

            if (other.isCreative() ||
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

            fail("Mace missing from hotbar");
            return;
        }

        if (settings.fireworkBoost &&
            findItem(
                player,
                Items.FIREWORK_ROCKET
            ) == -1) {

            fail("No fireworks in hotbar");
            return;
        }

        if (!wearingElytra(player)) {

            int slot = findItem(
                player,
                Items.ELYTRA
            );

            if (slot == -1) {

                fail("No Elytra in hotbar");
                return;
            }

            swapChest(mc, player, slot);

            cooldown = 3;

            return;
        }

        if (settings.autoChestplate &&
            findChestplate(player) == -1) {

            fail("No chestplate in hotbar");
            return;
        }

        if (!settings.fireworkBoost) {

            fail("Enable Firework Boost");
            return;
        }

        flightTicks = 0;

        changeStage(Stage.TAKEOFF);
    }

    private static void takeoff(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "TAKEOFF";

        if (target == null) {

            changeStage(Stage.RECOVER);
            return;
        }

        aimAt(
            player,
            target.getX(),
            player.getEyeY(),
            target.getZ(),
            30.0F
        );

        player.setPitch(-30.0F);

        if (player.isOnGround()) {

            player.jump();

            if (timer > 60) {

                fail("Takeoff failed");
            }

            return;
        }

        if (player.isGliding()) {

            changeStage(Stage.CLIMB);
            return;
        }

        if (player.getVelocity().y < 0 &&
            timer % 3 == 0) {

            player.networkHandler.sendPacket(

                new ClientCommandC2SPacket(
                    player,

                    ClientCommandC2SPacket
                        .Mode.START_FALL_FLYING
                )
            );
        }

        if (timer > 60) {

            fail("Could not open Elytra");
        }
    }

    private static void climb(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "BOOSTING";

        flightTicks++;

        if (target == null) {

            changeStage(Stage.RECOVER);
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
            25.0F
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

        if (flightTicks > 120) {

            fail("Flight timeout");
        }
    }

    private static void dive(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "DIVING";

        if (target == null) {

            changeStage(Stage.RECOVER);
            return;
        }

        double targetX =
            target.getX() +
            target.getVelocity().x * 2.0;

        double targetZ =
            target.getZ() +
            target.getVelocity().z * 2.0;

        aimAt(
            player,
            targetX,
            target.getY() + 0.8,
            targetZ,
            35.0F
        );

        double distance =
            player.distanceTo(target);

        double height =
            player.getY() - target.getY();

        if (settings.autoChestplate &&
            distance < 9.0 &&
            height > 3.0 &&
            player.getVelocity().y < 0 &&
            wearingElytra(player)) {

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
            distance < 10.0) {

            int maceSlot = findItem(
                player,
                Items.MACE
            );

            if (maceSlot != -1) {

                selectSlot(player, maceSlot);
            }
        }

        if (distance < 4.5) {

            changeStage(Stage.STRIKE);
            return;
        }

        if (player.isOnGround()) {

            changeStage(Stage.RECOVER);
            return;
        }

        if (timer > 160) {

            fail("Dive timeout");
        }
    }

    private static void strike(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "SMASH";

        if (target == null) {

            changeStage(Stage.RECOVER);
            return;
        }

        aimAt(
            player,
            target.getX(),
            target.getY() + 0.9,
            target.getZ(),
            55.0F
        );

        if (settings.autoMace) {

            int maceSlot = findItem(
                player,
                Items.MACE
            );

            if (maceSlot != -1) {

                selectSlot(player, maceSlot);
            }
        }

        boolean holdingMace =
            player.getMainHandStack()
                .isOf(Items.MACE);

        boolean falling =
            player.getVelocity().y < 0;

        if (player.distanceTo(target) <= 2.9F &&
            holdingMace &&
            falling &&
            !player.isGliding() &&
            player.fallDistance > 1.5F &&
            player.canSee(target)) {

            mc.interactionManager.attackEntity(
                player,
                target
            );

            player.swingHand(Hand.MAIN_HAND);

            settings.status = "ATTACKED";

            cooldown = 5;

            changeStage(Stage.RECOVER);

            return;
        }

        if (player.isOnGround() ||
            timer > 30) {

            changeStage(Stage.RECOVER);
        }
    }

    private static void recover(
        MinecraftClient mc,
        ClientPlayerEntity player
    ) {

        settings.status = "RECOVERING";

        if (!player.isOnGround()) {

            if (timer > 200) {

                fail("Recovery timeout");
            }

            return;
        }

        if (!settings.autoRepeat) {

            stop();
            return;
        }

        target = null;

        cooldown =
            settings.combatMode ==
            BotSettings.CombatMode.AGGRESSIVE

            ? 8
            : 18;

        changeStage(Stage.SEARCH);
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
}
