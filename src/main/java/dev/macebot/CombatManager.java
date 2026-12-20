package dev.macebot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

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

        TAKEOFF,

        CLIMB,

        PEARL_AIM,

        PEARL_THROW,

        WIND_THROW,

        WAIT_LAUNCH,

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

        message("§a" + s.method + " MACE BOT enabled");
    }

    public static void stop() {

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
    // MAIN TICK
    // ============================

    public static void tick(MinecraftClient mc) {

        if (!s.enabled) {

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

            case TAKEOFF ->
                takeoff(p);

            case CLIMB ->
                climb(mc, p);

            case PEARL_AIM ->
                pearlAim(p);

            case PEARL_THROW ->
                pearlThrow(mc, p);

            case WIND_THROW ->
                windThrow(mc, p);

            case WAIT_LAUNCH ->
                waitLaunch(p);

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
    // TARGET DETECTION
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
            entity.isRemoved() ||
            !entity.isAlive() ||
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
    // EQUIPMENT CHECK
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

        if (s.method == BotSettings.Method.SPEAR) {

            if (s.autoPearl &&
                find(p, Items.ENDER_PEARL) == -1) {

                fail("Missing Ender Pearls");

                return;
            }

            if (s.autoWindCharge &&
                find(p, Items.WIND_CHARGE) == -1) {

                fail("Missing Wind Charges");

                return;
            }

            if (s.autoSpear && findSpear(p) == -1) {

                fail("Missing spear");

                return;
            }

            if (!s.autoPearl ||
                !s.autoWindCharge) {

                fail("Enable pearl and wind");

                return;
            }

            change(Stage.PEARL_AIM);

            return;
        }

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
    // ORIGINAL ELYTRA METHOD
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
    // SPEAR METHOD
    // PEARL STRAIGHT UP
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

        if (p.getItemCooldownManager()
            .isCoolingDown(

                p.getInventory().getStack(slot)

            )) {

            s.status = "PEARL COOLDOWN";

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

    // ============================
    // WIND CHARGE UPWARD
    // ============================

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

    // ============================
    // VERIFY LAUNCH
    // ============================

    private static void waitLaunch(
        ClientPlayerEntity p
    ) {

        s.status = "WAITING FOR TP";

        double risen =

            p.getY() - launchY;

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
    // SMART DISTANCE DECISION
    // ============================

    private static void approach(

        MinecraftClient mc,

        ClientPlayerEntity p

    ) {

        s.status = "CALCULATING";

        if (target == null) {

            change(Stage.RECOVER);

            return;
        }

        if (p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        track(p);

        double horizontal = horizontalDistance(p);

        double height =

            p.getY() - target.getY();

        if (s.method == BotSettings.Method.SPEAR) {

            if (horizontal <= 2.5) {

                change(Stage.DIVE);

                return;
            }

            if (horizontal > s.spearDistance &&
                s.smartElytra &&
                height > 3.0) {

                if (wearingElytra(p) ||
                    equipElytra(mc, p)) {

                    change(Stage.GLIDE);

                    return;
                }
            }

            if (s.autoSpear &&
                !spearUsed &&
                horizontal > 2.5) {

                change(Stage.SPEAR);

                return;
            }

            change(Stage.DIVE);

            return;
        }

        if (wearingElytra(p) ||
            equipElytra(mc, p)) {

            change(Stage.GLIDE);

        } else {

            change(Stage.DIVE);
        }
    }

    // ============================
    // SMART ELYTRA APPROACH
    // ============================

    private static void glide(

        MinecraftClient mc,

        ClientPlayerEntity p

    ) {

        s.status = "SMART GLIDE";

        if (target == null ||
            p.isOnGround()) {

            change(Stage.RECOVER);

            return;
        }

        double horizontal = horizontalDistance(p);

        double height =
            p.getY() - target.getY();

        track(p);

        if (height < 3.0 ||
            timer > 100) {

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

        if (s.method == BotSettings.Method.SPEAR) {

            // This mode never uses fireworks.

            if (horizontal > s.spearDistance &&
                height > 4.0) {

                float glidePitch =
                    MathHelper.clamp(

                        p.getPitch(),

                        -5.0F,

                        25.0F
                    );

                p.setPitch(glidePitch);

                return;
            }

            if (s.autoChestplate) {

                equipChestplate(mc, p);
            }

            if (s.autoSpear &&
                !spearUsed &&
                horizontal > 2.5) {

                change(Stage.SPEAR);

            } else {

                change(Stage.DIVE);
            }

            return;
        }

        if (chainActive &&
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
    // SPEAR LUNGE ATTEMPT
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

        if (s.method != BotSettings.Method.SPEAR ||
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

        if (horizontalDistance(p) < 2.5) {

            change(Stage.DIVE);

            return;
        }

        if (timer < 2) {

            return;
        }

        if (p.getItemCooldownManager()
            .isCoolingDown(

                p.getInventory().getStack(slot)

            )) {

            change(Stage.DIVE);

            return;
        }

        // Request a normal Minecraft attack.
        // The game's own spear and enchantment
        // mechanics decide whether Lunge activates.

        InputUtil.Key attackKey =

            InputUtil.fromTranslationKey(

                mc.options.attackKey
                    .getBoundKeyTranslationKey()
            );

        if (!mc.options.attackKey.isUnbound()) {

            KeyBinding.onKeyPressed(attackKey);
        }

        spearUsed = true;

        cooldown = 1;

        change(Stage.DIVE);
    }

    // ============================
    // SMART DIVE
    // ============================

    private static void dive(

        MinecraftClient mc,

        ClientPlayerEntity p

    ) {

        s.status = chainActive

            ? "CHAIN DIVE"

            : "SMART DIVE";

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

        double horizontal = horizontalDistance(p);

        double height =
            p.getY() - target.getY();

        double fallSpeed =
            Math.max(0.0, -p.getVelocity().y);

        double switchHeight = MathHelper.clamp(

            5.0 + fallSpeed * 2.5,

            5.0,

            14.0
        );

        if (s.autoChestplate &&
            wearingElytra(p) &&
            fallSpeed > 0.0 &&
            height <= switchHeight &&
            horizontal < 7.0) {

            equipChestplate(mc, p);
        }

        if (s.autoMace &&
            height < 14.0) {

            equipMace(p);
        }

        if (height < 5.0 &&
            horizontal < 4.5 &&
            fallSpeed > 0.0) {

            change(Stage.STRIKE);

            strike(mc, p);
        }
    }

    // ============================
    // HITBOX-BASED ATTACK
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

        if (s.autoChestplate &&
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

        boolean intersects =

            box.contains(eye) ||

            box.raycast(eye, end).isPresent();

        if (!intersects) {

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
    // WIND BURST III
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
    // AUTOMATIC RECOVERY
    // ============================

    private static void recover(
        ClientPlayerEntity p
    ) {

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
    // SMART PREDICTIVE AIM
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

            double downward = Math.max(

                0.15,

                -own.y
            );

            double ticks = MathHelper.clamp(

                height / downward,

                0.0,

                6.0
            );

            if (horizontalDistance(p) < 3.0) {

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

    private static double horizontalDistance(
        ClientPlayerEntity p
    ) {

        if (target == null) {

            return Double.MAX_VALUE;
        }

        double x = target.getX() - p.getX();

        double z = target.getZ() - p.getZ();

        return Math.sqrt(x * x + z * z);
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

                yaw - p.getYaw()
            );

        float pitchDifference =

            pitch - p.getPitch();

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

                    pitchDifference,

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

        if (slot < 0 || slot > 8 ||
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

        if (p.isOnGround() ||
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
