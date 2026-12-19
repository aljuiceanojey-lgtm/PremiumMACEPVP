package dev.macebot;

import net.minecraft.client.MinecraftClient;

import net.minecraft.entity.Entity;

import net.minecraft.registry.Registries;

import net.minecraft.server.MinecraftServer;

import net.minecraft.server.network.ServerPlayerEntity;

import java.util.UUID;

public class BoatFlyManager {

    private static final BotSettings settings =
        MaceBotClient.SETTINGS;

    private static Entity clientBoat = null;

    private static Entity serverBoat = null;

    private static boolean originalClientGravity;

    private static boolean originalServerGravity;

    private static boolean originalClientNoClip;

    private static boolean originalServerNoClip;

    private static volatile FlightData flightData;

    // ============================
    // FLIGHT DATA
    // ============================

    private record FlightData(

        UUID playerId,

        UUID boatId,

        double motionX,

        double motionY,

        double motionZ,

        boolean noClip

    ) {}

    // ============================
    // BOAT DETECTION
    // ============================

    private static boolean isBoat(Entity entity) {

        if (entity == null) {

            return false;
        }

        String id = Registries.ENTITY_TYPE
            .getId(entity.getType())
            .getPath();

        return id.equals("boat")

            || id.equals("chest_boat")

            || id.endsWith("_boat")

            || id.endsWith("_raft");
    }

    // ============================
    // TOGGLE BOAT FLY
    // ============================

    public static void toggle() {

        MinecraftClient mc =
            MinecraftClient.getInstance();

        if (settings.boatFly) {

            stop();

            return;
        }

        if (mc.player == null ||
            mc.world == null ||
            mc.getServer() == null) {

            stop();

            settings.boatStatus =
                "SINGLEPLAYER ONLY";

            return;
        }

        settings.boatFly = true;

        settings.boatStatus = "READY";
    }

    // ============================
    // TOGGLE NOCLIP
    // ============================

    public static void toggleNoClip() {

        MinecraftClient mc =
            MinecraftClient.getInstance();

        if (mc.getServer() == null) {

            settings.boatNoClip = false;

            settings.boatStatus =
                "SINGLEPLAYER ONLY";

            return;
        }

        settings.boatNoClip =
            !settings.boatNoClip;

        if (settings.boatNoClip) {

            settings.boatStatus =
                "NOCLIP ON";

        } else {

            settings.boatStatus =
                "NOCLIP OFF";
        }
    }

    // ============================
    // STOP BOAT FLY
    // ============================

    public static void stop() {

        settings.boatFly = false;

        settings.boatNoClip = false;

        settings.boatStatus = "OFF";

        flightData = null;

        restoreClientBoat();
    }

    // ============================
    // RESTORE CLIENT BOAT
    // ============================

    private static void restoreClientBoat() {

        if (clientBoat == null) {

            return;
        }

        clientBoat.setNoGravity(
            originalClientGravity
        );

        clientBoat.noClip =
            originalClientNoClip;

        clientBoat = null;
    }

    // ============================
    // RESTORE SERVER BOAT
    // ============================

    private static void restoreServerBoat() {

        if (serverBoat == null) {

            return;
        }

        serverBoat.setNoGravity(
            originalServerGravity
        );

        serverBoat.noClip =
            originalServerNoClip;

        serverBoat = null;
    }

    // ============================
    // CLIENT TICK
    // ============================

    public static void tick(MinecraftClient mc) {

        if (!settings.boatFly) {

            flightData = null;

            restoreClientBoat();

            return;
        }

        if (mc.player == null ||
            mc.world == null ||
            mc.getServer() == null) {

            stop();

            return;
        }

        if (!mc.player.isAlive()) {

            stop();

            return;
        }

        Entity boat = mc.player.getVehicle();

        if (!isBoat(boat)) {

            flightData = null;

            restoreClientBoat();

            settings.boatStatus =
                "RIDE A BOAT";

            return;
        }

        if (boat.getFirstPassenger()
            != mc.player) {

            flightData = null;

            restoreClientBoat();

            settings.boatStatus =
                "DRIVER ONLY";

            return;
        }

        if (clientBoat != boat) {

            restoreClientBoat();

            clientBoat = boat;

            originalClientGravity =
                boat.hasNoGravity();

            originalClientNoClip =
                boat.noClip;
        }

        // ============================
        // MOVEMENT INPUT
        // ============================

        double forward = 0.0;

        double strafe = 0.0;

        double vertical = 0.0;

        if (mc.currentScreen == null) {

            if (mc.options.forwardKey
                .isPressed()) {

                forward += 1.0;
            }

            if (mc.options.backKey
                .isPressed()) {

                forward -= 1.0;
            }

            if (mc.options.leftKey
                .isPressed()) {

                strafe += 1.0;
            }

            if (mc.options.rightKey
                .isPressed()) {

                strafe -= 1.0;
            }

            // FLY UP

            if (MaceBotClient.boatUpKey
                .isPressed()) {

                vertical +=
                    settings.verticalSpeed;
            }

            // FLY DOWN

            if (MaceBotClient.boatDownKey
                .isPressed()) {

                vertical -=
                    settings.verticalSpeed;
            }
        }

        // ============================
        // NORMALIZE MOVEMENT
        // ============================

        double length = Math.sqrt(

            forward * forward +

            strafe * strafe
        );

        if (length > 1.0) {

            forward /= length;

            strafe /= length;
        }

        // ============================
        // CAMERA DIRECTION
        // ============================

        double yaw = Math.toRadians(

            mc.player.getYaw()
        );

        double sin = Math.sin(yaw);

        double cos = Math.cos(yaw);

        double motionX = (

            -sin * forward +

            cos * strafe

        ) * settings.boatSpeed;

        double motionZ = (

            cos * forward +

            sin * strafe

        ) * settings.boatSpeed;

        // ============================
        // APPLY CLIENT FLIGHT
        // ============================

        boat.setNoGravity(true);

        boat.noClip = settings.boatNoClip;

        boat.setVelocity(

            motionX,

            vertical,

            motionZ
        );

        // ============================
        // SEND INPUT TO INTEGRATED SERVER
        // ============================

        flightData = new FlightData(

            mc.player.getUuid(),

            boat.getUuid(),

            motionX,

            vertical,

            motionZ,

            settings.boatNoClip
        );

        // ============================
        // STATUS
        // ============================

        if (settings.boatNoClip) {

            settings.boatStatus =
                "FLYING + NOCLIP";

        } else if (vertical > 0.0) {

            settings.boatStatus =
                "ASCENDING";

        } else if (vertical < 0.0) {

            settings.boatStatus =
                "DESCENDING";

        } else if (forward != 0.0 ||
                   strafe != 0.0) {

            settings.boatStatus =
                "FLYING";

        } else {

            settings.boatStatus =
                "HOVERING";
        }
    }

    // ============================
    // INTEGRATED SERVER TICK
    // ============================

    public static void serverTick(
        MinecraftServer server
    ) {

        FlightData data = flightData;

        if (data == null) {

            restoreServerBoat();

            return;
        }

        ServerPlayerEntity player =

            server.getPlayerManager()
                .getPlayer(data.playerId());

        if (player == null ||
            !player.isAlive()) {

            restoreServerBoat();

            return;
        }

        Entity boat = player.getVehicle();

        if (!isBoat(boat)) {

            restoreServerBoat();

            return;
        }

        if (!boat.getUuid().equals(
            data.boatId()
        )) {

            restoreServerBoat();

            return;
        }

        if (boat.getFirstPassenger()
            != player) {

            restoreServerBoat();

            return;
        }

        if (serverBoat != boat) {

            restoreServerBoat();

            serverBoat = boat;

            originalServerGravity =
                boat.hasNoGravity();

            originalServerNoClip =
                boat.noClip;
        }

        // ============================
        // APPLY SERVER FLIGHT
        // ============================

        boat.setNoGravity(true);

        boat.noClip = data.noClip();

        boat.setVelocity(

            data.motionX(),

            data.motionY(),

            data.motionZ()
        );
    }

    // ============================
    // WORLD SHUTDOWN
    // ============================

    public static void serverStopping(
        MinecraftServer server
    ) {

        flightData = null;

        restoreServerBoat();
    }
}
