package dev.macebot;

import net.minecraft.client.MinecraftClient;

import net.minecraft.entity.vehicle.AbstractBoatEntity;

import net.minecraft.server.MinecraftServer;

import net.minecraft.server.network.ServerPlayerEntity;

import java.util.UUID;

public class BoatFlyManager {

    private static final BotSettings settings =
        MaceBotClient.SETTINGS;

    private static AbstractBoatEntity clientBoat;

    private static boolean originalClientGravity;
    private static boolean originalClientNoClip;

    private static volatile FlightInput input;

    private static AbstractBoatEntity serverBoat;

    private static boolean originalServerGravity;
    private static boolean originalServerNoClip;

    private record FlightInput(

        UUID playerId,

        UUID boatId,

        double x,

        double y,

        double z,

        boolean noClip

    ) {}

    public static void toggle() {

        MinecraftClient mc =
            MinecraftClient.getInstance();

        if (mc.getServer() == null) {

            stop();

            settings.boatStatus =
                "SINGLEPLAYER ONLY";

            return;
        }

        if (settings.boatFly) {

            stop();

        } else {

            settings.boatFly = true;

            settings.boatStatus = "READY";
        }
    }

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
    }

    public static void stop() {

        settings.boatFly = false;

        settings.boatNoClip = false;

        settings.boatStatus = "OFF";

        input = null;

        restoreClientBoat();
    }

    private static void restoreClientBoat() {

        if (clientBoat != null) {

            clientBoat.noClip =
                originalClientNoClip;

            clientBoat.setNoGravity(
                originalClientGravity
            );

            clientBoat = null;
        }
    }

    private static void restoreServerBoat() {

        if (serverBoat != null) {

            serverBoat.noClip =
                originalServerNoClip;

            serverBoat.setNoGravity(
                originalServerGravity
            );

            serverBoat = null;
        }
    }

    public static void tick(MinecraftClient mc) {

        if (!settings.boatFly) {

            input = null;

            restoreClientBoat();

            return;
        }

        if (mc.player == null ||
            mc.world == null ||
            mc.getServer() == null) {

            stop();

            return;
        }

        if (!(mc.player.getVehicle()
            instanceof AbstractBoatEntity boat)) {

            settings.boatStatus = "RIDE A BOAT";

            input = null;

            restoreClientBoat();

            return;
        }

        if (boat.getControllingPassenger()
            != mc.player) {

            settings.boatStatus = "DRIVER ONLY";

            input = null;

            restoreClientBoat();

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

        double forward = 0.0;

        double sideways = 0.0;

        double vertical = 0.0;

        if (mc.currentScreen == null) {

            if (mc.options.forwardKey.isPressed()) {

                forward += 1.0;
            }

            if (mc.options.backKey.isPressed()) {

                forward -= 1.0;
            }

            if (mc.options.leftKey.isPressed()) {

                sideways += 1.0;
            }

            if (mc.options.rightKey.isPressed()) {

                sideways -= 1.0;
            }

            if (MaceBotClient.boatUpKey
                .isPressed()) {

                vertical +=
                    settings.verticalSpeed;
            }

            if (MaceBotClient.boatDownKey
                .isPressed()) {

                vertical -=
                    settings.verticalSpeed;
            }
        }

        double length = Math.sqrt(

            forward * forward +

            sideways * sideways
        );

        if (length > 1.0) {

            forward /= length;

            sideways /= length;
        }

        double yaw = Math.toRadians(

            mc.player.getYaw()
        );

        double x = (

            -Math.sin(yaw) * forward +

            Math.cos(yaw) * sideways

        ) * settings.boatSpeed;

        double z = (

            Math.cos(yaw) * forward +

            Math.sin(yaw) * sideways

        ) * settings.boatSpeed;

        boat.setNoGravity(true);

        boat.noClip = settings.boatNoClip;

        boat.setVelocity(

            x,

            vertical,

            z
        );

        input = new FlightInput(

            mc.player.getUuid(),

            boat.getUuid(),

            x,

            vertical,

            z,

            settings.boatNoClip
        );

        settings.boatStatus =

            settings.boatNoClip

            ? "FLYING + NOCLIP"

            : "FLYING";
    }

    public static void serverTick(
        MinecraftServer server
    ) {

        FlightInput current = input;

        if (current == null) {

            restoreServerBoat();

            return;
        }

        ServerPlayerEntity player =

            server.getPlayerManager()
                .getPlayer(current.playerId());

        if (player == null ||
            !(player.getVehicle()
                instanceof AbstractBoatEntity boat)) {

            restoreServerBoat();

            return;
        }

        if (!boat.getUuid().equals(
            current.boatId()
        )) {

            restoreServerBoat();

            return;
        }

        if (boat.getControllingPassenger()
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

        boat.setNoGravity(true);

        boat.noClip = current.noClip();

        boat.setVelocity(

            current.x(),

            current.y(),

            current.z()
        );
    }

    public static void serverStopping(
        MinecraftServer server
    ) {

        input = null;

        restoreServerBoat();
    }
}
