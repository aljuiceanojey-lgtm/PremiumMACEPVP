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
import net.minecraft.item.Items;

import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;

import net.minecraft.registry.Registries;

import net.minecraft.screen.slot.SlotActionType;

import net.minecraft.text.Text;

import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class CombatManager {

    private static final BotSettings s =
        MaceBotClient.SETTINGS;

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
        SPEAR,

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

    private static long lastAttack;
    private static long lastRocket;

    private static double launchY;
    private static double attackY;

    private static boolean chainActive;
    private static boolean spearUsed;
    private static boolean rocketUsed;

    private static boolean forwardControlled;

    // ============================
    // CONTROL
    // ============================

    public static void toggle() {

        if (s.enabled) {

            stop();

        } else {

            start();
        }
    }

    public static void start() {

        releaseMovement();

        s.enabled = true;

        s.status = "SEARCHING";

        s.smashCount = 0;
        s.chainCount = 0;
        s.launchCount = 0;

        timer = 0;
        cooldown = 0;
        failedLaunches = 0;

        lastAttack = 0;
        lastRocket = 0;

        target = null;

        resetApproach();

        change(Stage.SEARCH);

        message("§a" + s.method + " MACE enabled");
    }

    public static void stop() {

        releaseMovement();

        s.enabled = false;

        s.status = "STOPPED";

        target = null;

        timer = 0;
        cooldown = 0;

        resetApproach();

        stage = Stage.SEARCH;

        message("§cBot stopped");
    }

    private static void resetApproach() {

        chainActive = false;

        spearUsed = false;

        rocketUsed = false;
    }

    private static void change(Stage next) {

        stage = next;

        timer = 0;

        if (next != Stage.DIVE &&
            next != Stage.APPROACH) {

            releaseMovement();
        }
    }

    private static void fail(String reason) {

        stop();

        s.status = reason;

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

    // ============================
    // MOVEMENT INPUT
    // ============================

    private static void moveForward(
        MinecraftClient mc
    ) {

        if (!mc.options.forwardKey.isPressed()) {

            mc.options.forwardKey.setPressed(true);

            forwardControlled = true;
        }
    }

    private static void releaseMovement() {

        if (!forwardControlled) {

            return;
        }

        MinecraftClient mc =
            MinecraftClient.getInstance();

        if (mc.options != null) {

            mc.options.forwardKey.setPressed(false);
        }

        forwardControlled = false;
    }

    // ============================
    // MAIN TICK
    // ============================

    public static void tick(MinecraftClient mc) {

        if (!s.enabled) {

            releaseMovement();

            return;
        }

        if (mc.player == null ||
            mc.world == null ||
            mc.interactionManager == null) {

            stop();

            return;
        }

        ClientPlayerEntity p = mc.player;

        if (!p.isAlive()) {

            fail("Player died");

            return;
        }

        if (p.getHealth() <= 6.0F) {

            fail("Low health");

            return;
        }

        if (mc.currentScreen != null) {

            releaseMovement();

            return;
        }

        if (cooldown > 0) {

            cooldown--;

            return;
        }

        if (target != null &&

            (!valid(p, target) ||

            mc.world.getEntityById(
                target.getId()
            ) != target)) {

            target = null;

            change(Stage.RECOVER);
        }

        timer++;

        switch (stage) {

            case SEARCH ->
                search(mc, p);

            case PREPARE ->
                prepare(mc, p);

            case PEARL_AIM ->
                pearlAim(p);

            case PEARL_THROW ->
                pearlThrow(mc, p);

            case WIND_THROW ->
                windThrow(mc, p);

            case WAIT_LAUNCH ->
                waitLaunch(p);

            case TAKEOFF ->
                takeoff(p);

            case CLIMB ->
                climb(mc, p);

            case APPROACH ->
                approach(mc, p);

            case GLIDE ->
                glide(mc, p);

            case SPEAR ->
                spear(mc, p);

            case DIVE ->
                dive(mc, p);

            case STRIKE ->
                strike(mc, p);

            case CHECK_BURST ->
                checkBurst(p);

            case BURST_RISE ->
                burstRise(mc, p);

            case RECOVER ->
                recover(p);
        }
    }

    // ============================
    // TARGET SELECTION
    // ============================

    private static void search(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        s.status = "SEARCHING";

        target = nearest(mc, p);

        if (target == null) {

            return;
        }

        if (p.isOnGround()) {

            change(Stage.PREPARE);

        } else {

            change(Stage.APPROACH);
        }
    }

    private static LivingEntity nearest(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        LivingEntity best = null;

        double distance = s.detectionRange;

        for (LivingEntity entity :

            mc.world.getEntitiesByClass(

                LivingEntity.class,

                p.getBoundingBox().expand(
                    s.detectionRange
                ),

                candidate -> true

            )) {

            if (!valid(p, entity)) {

                continue;
            }

            double d = p.distanceTo(entity);

            if (d < distance) {

                distance = d;

                best = entity;
            }
        }

        return best;
    }

    private static boolean valid(
        ClientPlayerEntity p,
        LivingEntity entity
    ) {

        if (entity == null ||
            entity == p ||
            !entity.isAlive() ||
            entity.isRemoved() ||
            entity.isInvisible()) {

            return false;
        }

        if (entity instanceof PlayerEntity other) {

            if (other.isCreative() ||
                other.isSpectator() ||
                p.isTeammate(other)) {

                return false;
            }
        }

        return switch (s.targetMode) {

            case MOBS ->
                entity instanceof MobEntity;

            case PLAYERS ->
                entity instanceof PlayerEntity;

            case BOTH ->
                entity instanceof MobEntity ||
                entity instanceof PlayerEntity;
        };
    }

    // ============================
    // METHOD PREPARATION
    // ============================

    private static void prepare(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        s.status = "PREPARING";

        if (target == null) {

            change(Stage.SEARCH);

            return;
        }

        if (find(p, Items.MACE) == -1) {

            fail("Missing mace");

            return;
        }

        resetApproach();

        // METHODS 1, 2 AND 3

        if (s.usesPearl()) {

            if (!s.autoPearl ||
                !s.autoWindCharge) {

                fail("Enable pearl and wind");

                return;
            }

            if (find(p, Items.ENDER_PEARL) == -1) {

                fail("Missing Ender Pearls");

                return;
            }

            if (find(p, Items.WIND_CHARGE) == -1) {

                fail("Missing Wind Charges");

                return;
            }

            // Only Method 1 needs a spear.

            if (s.usesSpear() &&
                s.autoSpear &&
                findSpear(p) == -1) {

                fail("Missing spear");

                return;
            }

            // Method 2 never equips Elytra.

            if (s.method == BotSettings.Method.PEARL &&
                wearingElytra(p) &&
                s.autoChestplate) {

                equipChestplate(mc, p);
            }

            // Method 3 needs an Elytra available.

            if (s.method == BotSettings.Method.GLIDE &&
                s.smartElytra &&
                !wearingElytra(p) &&
                find(p, Items.ELYTRA) == -1) {

                fail("Missing Elytra");

                return;
            }

            change(Stage.PEARL_AIM);

            return;
        }

        // CLASSIC FIREWORK METHOD

        if (!s.fireworkBoost ||
            find(p, Items.FIREWORK_ROCKET) == -1) {

            fail("Missing fireworks");

            return;
        }

        if (!wearingElytra(p)) {

            if (!equipElytra(mc, p)) {

                fail("Missing Elytra");

                return;
            }

            cooldown = 1;

            return;
        }

        change(Stage.TAKEOFF);
    }

    // ============================
    // UPWARD PEARL LAUNCH
    // ============================

    private static void pearlAim(
        ClientPlayerEntity p
    ) {

        s.status = "AIMING PEARL";

        if (!p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        int slot = find(p, Items.ENDER_PEARL);

        if (slot == -1) {

            fail("No Ender Pearls");

            return;
        }

        int wind = find(p, Items.WIND_CHARGE);

        if (wind == -1) {

            fail("No Wind Charges");

            return;
        }

        if (p.getItemCooldownManager()
            .isCoolingDown(

                p.getInventory().getStack(slot)

            )) {

            s.status = "PEARL COOLDOWN";

            return;
        }

        if (p.getItemCooldownManager()
            .isCoolingDown(

                p.getInventory().getStack(wind)

            )) {

            s.status = "WIND COOLDOWN";

            return;
        }

        select(p, slot);

        p.setPitch(-90.0F);

        launchY = p.getY();

        change(Stage.PEARL_THROW);
    }

    private static void pearlThrow(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        s.status = "PEARL UP";

        p.setPitch(-90.0F);

        if (!use(mc, p, Items.ENDER_PEARL)) {

            change(Stage.PEARL_AIM);

            return;
        }

        s.launchCount++;

        change(Stage.WIND_THROW);
    }

    private static void windThrow(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        s.status = "WIND UP";

        p.setPitch(-90.0F);

        int slot = find(p, Items.WIND_CHARGE);

        if (slot == -1) {

            fail("No Wind Charges");

            return;
        }

        select(p, slot);

        if (timer < s.pearlDelayTicks) {

            return;
        }

        if (!use(mc, p, Items.WIND_CHARGE)) {

            if (timer > 8) {

                change(Stage.WAIT_LAUNCH);
            }

            return;
        }

        change(Stage.WAIT_LAUNCH);
    }

    private static void waitLaunch(
        ClientPlayerEntity p
    ) {

        s.status = "WAITING LAUNCH";

        double risen = p.getY() - launchY;

        if (risen >= 2.5 &&
            !p.isOnGround()) {

            failedLaunches = 0;

            spearUsed = false;

            rocketUsed = false;

            change(Stage.APPROACH);

            return;
        }

        if (timer > 100) {

            failedLaunches++;

            if (failedLaunches >= 2) {

                fail("Pearl launch failed");

                return;
            }

            change(Stage.RECOVER);
        }
    }

    // ============================
    // CLASSIC ELYTRA METHOD
    // ============================

    private static void takeoff(
        ClientPlayerEntity p
    ) {

        s.status = "TAKEOFF";

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        if (timer > 80) {

            fail("Takeoff failed");

            return;
        }

        if (p.isGliding()) {

            change(Stage.CLIMB);

            return;
        }

        aim(

            p,

            target.getX(),

            p.getEyeY(),

            target.getZ(),

            80.0F
        );

        p.setPitch(-35.0F);

        if (p.isOnGround()) {

            p.jump();

        } else if (p.getVelocity().y < 0 &&
                   timer % 2 == 0) {

            requestGlide(p);
        }
    }

    private static void climb(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        s.status = "CLIMBING";

        if (target == null ||
            timer > 120) {

            change(Stage.RECOVER);

            return;
        }

        if (!p.isGliding()) {

            if (p.isOnGround()) {

                change(Stage.PREPARE);
            }

            return;
        }

        if (p.getY() - target.getY()
            >= s.flightHeight) {

            change(Stage.DIVE);

            return;
        }

        aim(

            p,

            target.getX(),

            p.getEyeY(),

            target.getZ(),

            70.0F
        );

        p.setPitch(

            s.combatMode ==
            BotSettings.CombatMode.AGGRESSIVE

            ? -55.0F

            : -70.0F
        );

        if (System.currentTimeMillis() -
            lastRocket >= s.fireworkDelay) {

            if (use(mc, p, Items.FIREWORK_ROCKET)) {

                lastRocket =
                    System.currentTimeMillis();
            }
        }
    }

    // ============================
    // SMART METHOD SELECTION
    // ============================

    private static void approach(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        s.status = "CALCULATING";

        if (target == null ||
            p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        track(p);

        double distance = horizontal(p);

        double height =
            p.getY() - target.getY();

        switch (s.method) {

            // METHOD 1 - SPEAR

            case SPEAR -> {

                if (distance <= 2.5) {

                    change(Stage.DIVE);

                    return;
                }

                if (distance > s.spearDistance &&
                    s.smartElytra &&
                    height > 4.0) {

                    if (wearingElytra(p) ||
                        equipElytra(mc, p)) {

                        change(Stage.GLIDE);

                        return;
                    }
                }

                if (s.autoSpear && !spearUsed) {

                    change(Stage.SPEAR);

                } else {

                    change(Stage.DIVE);
                }
            }

            // METHOD 2 - PEARL ONLY

            case PEARL -> {

                s.status = "PEARL MACE";

                if (s.autoMace) {

                    equipMace(p);
                }

                change(Stage.DIVE);
            }

            // METHOD 3 - CONTROLLED GLIDE

            case GLIDE -> {

                if (s.smartElytra &&
                    distance >= s.glideDistance &&
                    height > 4.0) {

                    if (wearingElytra(p) ||
                        equipElytra(mc, p)) {

                        change(Stage.GLIDE);

                        return;
                    }
                }

                change(Stage.DIVE);
            }

            // CLASSIC FIREWORK METHOD

            case ELYTRA -> {

                if (wearingElytra(p) ||
                    equipElytra(mc, p)) {

                    change(Stage.GLIDE);

                } else {

                    change(Stage.DIVE);
                }
            }
        }
    }

    // ============================
    // METHOD 3 - SLOW GLIDE
    // ============================

    private static void glide(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        if (target == null ||
            p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        if (!s.usesElytra()) {

            change(Stage.DIVE);

            return;
        }

        s.status =

            s.method == BotSettings.Method.GLIDE

            ? "SLOW GLIDE"

            : "SMART GLIDE";

        double distance = horizontal(p);

        double height =
            p.getY() - target.getY();

        track(p);

        if (height < 3.5 ||
            timer > 140) {

            change(Stage.DIVE);

            return;
        }

        if (!p.isGliding()) {

            if (wearingElytra(p) &&
                timer % 2 == 1) {

                requestGlide(p);
            }

            return;
        }

        // METHOD 3: NO SPEAR, NO ROCKETS.

        if (s.method == BotSettings.Method.GLIDE) {

            if (distance > s.glideDistance &&
                height > 4.0) {

                double speed = Math.sqrt(

                    p.getVelocity().x *
                    p.getVelocity().x +

                    p.getVelocity().z *
                    p.getVelocity().z
                );

                float pitch = s.glidePitch;

                if (speed > 1.2) {

                    pitch = 0.0F;
                }

                if (speed > 1.6) {

                    pitch = -8.0F;
                }

                if (height < 6.0) {

                    pitch = Math.min(pitch, 5.0F);
                }

                p.setPitch(pitch);

                return;
            }

            if (s.autoChestplate) {

                equipChestplate(mc, p);
            }

            if (s.autoMace) {

                equipMace(p);
            }

            change(Stage.DIVE);

            return;
        }

        // METHOD 1: GLIDE TOWARD SPEAR RANGE.

        if (s.method == BotSettings.Method.SPEAR) {

            if (distance > s.spearDistance &&
                height > 4.0) {

                p.setPitch(

                    MathHelper.clamp(

                        p.getPitch(),

                        -5.0F,

                        25.0F
                    )
                );

                return;
            }

            if (s.autoChestplate) {

                equipChestplate(mc, p);
            }

            if (s.autoSpear &&
                !spearUsed &&
                distance > 2.5) {

                change(Stage.SPEAR);

            } else {

                change(Stage.DIVE);
            }

            return;
        }

        // CLASSIC METHOD ONLY: FIREWORK.

        if (s.usesFireworks() &&
            chainActive &&
            !rocketUsed &&
            s.fireworkBoost &&
            height > 5.0 &&
            p.getPitch() > 15.0F) {

            rocketUsed = use(

                mc,

                p,

                Items.FIREWORK_ROCKET
            );
        }

        change(Stage.DIVE);
    }

    // ============================
    // METHOD 1 - SPEAR
    // ============================

    private static void spear(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        s.status = "SPEAR BOOST";

        if (target == null ||
            p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        if (!s.usesSpear() ||
            !s.autoSpear ||
            spearUsed) {

            change(Stage.DIVE);

            return;
        }

        if (s.autoChestplate &&
            wearingElytra(p)) {

            equipChestplate(mc, p);
        }

        int slot = findSpear(p);

        if (slot == -1) {

            change(Stage.DIVE);

            return;
        }

        select(p, slot);

        track(p);

        double height =
            p.getY() - target.getY();

        if (horizontal(p) < 2.5 ||
            height < 4.0) {

            change(Stage.DIVE);

            return;
        }

        if (p.getAttackCooldownProgress(0.0F)
            < 0.99F) {

            s.status = "SPEAR LOADING";

            if (timer > 30) {

                change(Stage.DIVE);
            }

            return;
        }

        if (p.getItemCooldownManager()
            .isCoolingDown(

                p.getInventory().getStack(slot)

            )) {

            change(Stage.DIVE);

            return;
        }

        if (!mc.options.attackKey.isUnbound()) {

            KeyBinding.onKeyPressed(

                KeyBindingHelper.getBoundKeyOf(

                    mc.options.attackKey
                )
            );
        }

        spearUsed = true;

        cooldown = 1;

        change(Stage.DIVE);
    }

    // ============================
    // SMART MACE DIVE
    // ============================

    private static void dive(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        s.status = switch (s.method) {

            case PEARL -> "PEARL DIVE";

            case GLIDE -> "GLIDE DIVE";

            case SPEAR -> "SPEAR DIVE";

            case ELYTRA -> "ELYTRA DIVE";
        };

        if (target == null ||
            p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        if (timer > 160) {

            change(Stage.RECOVER);

            return;
        }

        track(p);

        double distance = horizontal(p);

        double height =
            p.getY() - target.getY();

        double fallSpeed =

            Math.max(0.0, -p.getVelocity().y);

        double switchHeight = MathHelper.clamp(

            5.0 + fallSpeed * 2.5,

            5.0,

            14.0
        );

        if (s.usesElytra() &&
            s.autoChestplate &&
            wearingElytra(p) &&
            fallSpeed > 0.0 &&
            height <= switchHeight &&
            distance < 7.0) {

            equipChestplate(mc, p);
        }

        // Normal forward movement for
        // non-gliding Pearl and Glide dives.

        if (!p.isGliding() &&
            distance > 1.1 &&
            height > 1.0) {

            double dx = target.getX() - p.getX();

            double dz = target.getZ() - p.getZ();

            double toward =

                (dx * p.getVelocity().x +

                 dz * p.getVelocity().z)

                / Math.max(distance, 0.01);

            if (toward < distance * 0.30) {

                moveForward(mc);

            } else {

                releaseMovement();
            }

        } else {

            releaseMovement();
        }

        if (s.autoMace &&
            (height < 16.0 ||
             s.method == BotSettings.Method.PEARL)) {

            equipMace(p);
        }

        if (height < 5.0 &&
            distance < 4.5 &&
            fallSpeed > 0.0) {

            change(Stage.STRIKE);

            strike(mc, p);
        }
    }

    // ============================
    // MACE HIT
    // ============================

    private static void strike(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        s.status = "SMASH";

        if (target == null ||
            p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        aimAtHitbox(p);

        if (s.usesElytra() &&
            s.autoChestplate &&
            wearingElytra(p)) {

            equipChestplate(mc, p);
        }

        if (s.autoMace) {

            equipMace(p);
        }

        if (tryAttack(mc, p)) {

            return;
        }

        if (timer > 40) {

            change(Stage.RECOVER);
        }
    }

    private static boolean tryAttack(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        if (target == null ||
            !target.isAlive()) {

            return false;
        }

        if (!p.getMainHandStack()
            .isOf(Items.MACE)) {

            return false;
        }

        if (p.isGliding() ||
            p.isOnGround() ||
            p.getVelocity().y >= 0.0) {

            return false;
        }

        if (p.fallDistance <= 1.5) {

            return false;
        }

        if (!p.canSee(target)) {

            return false;
        }

        Box box = target.getBoundingBox();

        Vec3d eye = p.getEyePos();

        double reach =
            p.getEntityInteractionRange();

        Vec3d end = eye.add(

            p.getRotationVec(1.0F)
                .multiply(reach)
        );

        if (!box.contains(eye) &&
            box.raycast(eye, end).isEmpty()) {

            return false;
        }

        long now = System.currentTimeMillis();

        if (now - lastAttack < s.repeatDelay) {

            return false;
        }

        attackY = p.getY();

        mc.interactionManager.attackEntity(

            p,

            target
        );

        p.swingHand(Hand.MAIN_HAND);

        lastAttack = now;

        s.smashCount++;

        change(Stage.CHECK_BURST);

        return true;
    }

    // ============================
    // WIND BURST CHAIN
    // ============================

    private static void checkBurst(
        ClientPlayerEntity p
    ) {

        s.status = "CHECKING BURST";

        if (!s.autoRepeat) {

            stop();

            return;
        }

        if (!s.windBurstChain ||
            target == null) {

            change(Stage.RECOVER);

            return;
        }

        if (p.getVelocity().y > 0.25 &&
            !p.isGliding()) {

            s.chainCount++;

            chainActive = true;

            spearUsed = false;

            rocketUsed = false;

            change(Stage.BURST_RISE);

            return;
        }

        if (timer > 15) {

            change(Stage.RECOVER);
        }
    }

    private static void burstRise(
        MinecraftClient mc,
        ClientPlayerEntity p
    ) {

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        if (p.isOnGround() && timer > 3) {

            change(Stage.RECOVER);

            return;
        }

        if (!s.targetLock) {

            LivingEntity next = nearest(mc, p);

            if (next != null) {

                target = next;
            }
        }

        track(p);

        // Prepare spear early in Method 1.

        if (s.usesSpear() &&
            s.autoSpear &&
            horizontal(p) > 2.5) {

            select(p, findSpear(p));
        }

        // Keep mace equipped in Method 2.

        if (s.method == BotSettings.Method.PEARL &&
            s.autoMace) {

            equipMace(p);
        }

        double risen =

            Math.max(0, p.getY() - attackY);

        s.status =

            "BURST " +

            (int) risen +

            "/" +

            s.burstHeight;

        if (risen >= s.burstHeight ||

            (timer > 2 &&
             p.getVelocity().y <= 0.0)) {

            change(Stage.APPROACH);

            approach(mc, p);

            return;
        }

        if (timer > 100) {

            change(Stage.DIVE);
        }
    }

    // ============================
    // RECOVERY
    // ============================

    private static void recover(
        ClientPlayerEntity p
    ) {

        releaseMovement();

        s.status = "RECOVERING";

        if (!s.autoRepeat) {

            stop();

            return;
        }

        if (!p.isOnGround()) {

            if (timer > 200) {

                fail("Recovery timeout");
            }

            return;
        }

        if (System.currentTimeMillis()
            - lastAttack < s.repeatDelay) {

            return;
        }

        resetApproach();

        if (s.targetLock &&
            target != null &&
            valid(p, target) &&
            p.distanceTo(target)
                <= s.detectionRange) {

            change(Stage.PREPARE);

        } else {

            target = null;

            change(Stage.SEARCH);
        }
    }

    // ============================
    // SMART AIM
    // ============================

    private static void track(
        ClientPlayerEntity p
    ) {

        if (target == null) {

            return;
        }

        Box box = target.getBoundingBox();

        double x = (box.minX + box.maxX) * 0.5;

        double y = box.minY +

            (box.maxY - box.minY) * 0.65;

        double z = (box.minZ + box.maxZ) * 0.5;

        if (s.smartAim && s.prediction) {

            Vec3d velocity = target.getVelocity();

            Vec3d own = p.getVelocity();

            double height = Math.max(

                0.0,

                p.getY() - y
            );

            double ticks = MathHelper.clamp(

                height / Math.max(0.15, -own.y),

                0.0,

                6.0
            );

            if (horizontal(p) < 3.0) {

                ticks = Math.min(ticks, 1.0);
            }

            x += MathHelper.clamp(

                velocity.x * ticks,

                -3.0,

                3.0
            );

            z += MathHelper.clamp(

                velocity.z * ticks,

                -3.0,

                3.0
            );

            if (p.isGliding()) {

                x -= MathHelper.clamp(

                    own.x * 0.45,

                    -1.0,

                    1.0
                );

                z -= MathHelper.clamp(

                    own.z * 0.45,

                    -1.0,

                    1.0
                );
            }
        }

        aim(

            p,

            x,

            y,

            z,

            s.smartAim ? 120.0F : 45.0F
        );
    }

    private static void aimAtHitbox(
        ClientPlayerEntity p
    ) {

        if (target == null) {

            return;
        }

        Box box = target.getBoundingBox();

        double x =
            (box.minX + box.maxX) * 0.5;

        double z =
            (box.minZ + box.maxZ) * 0.5;

        double y = MathHelper.clamp(

            p.getEyeY(),

            box.minY + 0.05,

            box.maxY - 0.05
        );

        aim(p, x, y, z, 180.0F);
    }

    private static double horizontal(
        ClientPlayerEntity p
    ) {

        if (target == null) {

            return Double.MAX_VALUE;
        }

        double dx = target.getX() - p.getX();

        double dz = target.getZ() - p.getZ();

        return Math.sqrt(dx * dx + dz * dz);
    }

    private static void aim(

        ClientPlayerEntity p,

        double x,

        double y,

        double z,

        float speed

    ) {

        double dx = x - p.getX();

        double dy = y - p.getEyeY();

        double dz = z - p.getZ();

        double distance =

            Math.sqrt(dx * dx + dz * dz);

        float yaw = (float)

            Math.toDegrees(

                Math.atan2(dz, dx)

            ) - 90.0F;

        float pitch = (float)

            -Math.toDegrees(

                Math.atan2(dy, distance)
            );

        float yawDifference =

            MathHelper.wrapDegrees(

                yaw - p.getYaw()
            );

        p.setYaw(

            p.getYaw() +

            MathHelper.clamp(

                yawDifference,

                -speed,

                speed
            )
        );

        p.setPitch(

            MathHelper.clamp(

                p.getPitch() +

                MathHelper.clamp(

                    pitch - p.getPitch(),

                    -speed,

                    speed
                ),

                -90.0F,

                90.0F
            )
        );
    }

    // ============================
    // ITEM MANAGEMENT
    // ============================

    private static boolean use(

        MinecraftClient mc,

        ClientPlayerEntity p,

        Item item

    ) {

        // Fireworks are strictly limited
        // to the classic Firework method.

        if (item == Items.FIREWORK_ROCKET &&
            !s.usesFireworks()) {

            return false;
        }

        int slot = find(p, item);

        if (slot == -1) {

            return false;
        }

        if (p.getItemCooldownManager()
            .isCoolingDown(

                p.getInventory().getStack(slot)

            )) {

            return false;
        }

        select(p, slot);

        return mc.interactionManager.interactItem(

            p,

            Hand.MAIN_HAND

        ).isAccepted();
    }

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

    private static int findSpear(
        ClientPlayerEntity p
    ) {

        for (int i = 0; i < 9; i++) {

            String id = Registries.ITEM.getId(

                p.getInventory()
                    .getStack(i)
                    .getItem()

            ).getPath();

            if (id.equals("spear") ||
                id.endsWith("_spear")) {

                return i;
            }
        }

        return -1;
    }

    private static int findChestplate(
        ClientPlayerEntity p
    ) {

        for (int i = 0; i < 9; i++) {

            String id = Registries.ITEM.getId(

                p.getInventory()
                    .getStack(i)
                    .getItem()

            ).getPath();

            if (id.endsWith("_chestplate")) {

                return i;
            }
        }

        return -1;
    }

    private static boolean wearingElytra(
        ClientPlayerEntity p
    ) {

        return p.getEquippedStack(

            EquipmentSlot.CHEST

        ).isOf(Items.ELYTRA);
    }

    private static boolean equipElytra(

        MinecraftClient mc,

        ClientPlayerEntity p

    ) {

        if (!s.usesElytra()) {

            return false;
        }

        if (wearingElytra(p)) {

            return true;
        }

        return swapChest(

            mc,

            p,

            find(p, Items.ELYTRA)
        );
    }

    private static void equipChestplate(

        MinecraftClient mc,

        ClientPlayerEntity p

    ) {

        if (!wearingElytra(p)) {

            return;
        }

        swapChest(

            mc,

            p,

            findChestplate(p)
        );
    }

    private static void equipMace(
        ClientPlayerEntity p
    ) {

        select(p, find(p, Items.MACE));
    }

    private static boolean swapChest(

        MinecraftClient mc,

        ClientPlayerEntity p,

        int slot

    ) {

        if (slot < 0 ||
            slot > 8 ||
            mc.interactionManager == null) {

            return false;
        }

        if (p.currentScreenHandler !=
            p.playerScreenHandler) {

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

    private static void select(

        ClientPlayerEntity p,

        int slot

    ) {

        if (slot >= 0 && slot < 9) {

            p.getInventory()
                .setSelectedSlot(slot);
        }
    }

    private static void requestGlide(
        ClientPlayerEntity p
    ) {

        if (!s.usesElytra() ||
            p.isOnGround() ||
            p.isGliding() ||
            !wearingElytra(p)) {

            return;
        }

        p.networkHandler.sendPacket(

            new ClientCommandC2SPacket(

                p,

                ClientCommandC2SPacket
                    .Mode.START_FALL_FLYING
            )
        );
    }
}
