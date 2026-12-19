package dev.macebot;

import net.fabricmc.api.ClientModInitializer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

import net.minecraft.client.option.KeyBinding;

import net.minecraft.client.util.InputUtil;

import org.lwjgl.glfw.GLFW;

public class MaceBotClient
    implements ClientModInitializer {

    public static final String MOD_ID =
        "macebot";

    public static final BotSettings SETTINGS =
        new BotSettings();

    public static KeyBinding menuKey;

    public static KeyBinding toggleKey;

    public static KeyBinding stopKey;

    public static KeyBinding boatFlyKey;

    public static KeyBinding boatUpKey;

    public static KeyBinding boatDownKey;

    public static KeyBinding noClipKey;

    private static KeyBinding register(

        String name,

        int key

    ) {

        return KeyBindingHelper.registerKeyBinding(

            new KeyBinding(

                name,

                InputUtil.Type.KEYSYM,

                key,

                KeyBinding.Category.MISC
            )
        );
    }

    @Override
    public void onInitializeClient() {

        menuKey = register(

            "MACEPVP - Open Menu",

            GLFW.GLFW_KEY_RIGHT_SHIFT
        );

        toggleKey = register(

            "MACEPVP - Combat",

            GLFW.GLFW_KEY_R
        );

        stopKey = register(

            "MACEPVP - Emergency Stop",

            GLFW.GLFW_KEY_X
        );

        boatFlyKey = register(

            "MACEPVP - Boat Fly",

            GLFW.GLFW_KEY_B
        );

        boatUpKey = register(

            "MACEPVP - Boat Up",

            GLFW.GLFW_KEY_I
        );

        boatDownKey = register(

            "MACEPVP - Boat Down",

            GLFW.GLFW_KEY_K
        );

        noClipKey = register(

            "MACEPVP - Boat NoClip",

            GLFW.GLFW_KEY_N
        );

        ServerTickEvents.START_SERVER_TICK
            .register(

                BoatFlyManager::serverTick
            );

        ServerLifecycleEvents.SERVER_STOPPING
            .register(

                BoatFlyManager::serverStopping
            );

        ClientTickEvents.END_CLIENT_TICK
            .register(client -> {

                while (menuKey.wasPressed()) {

                    if (client.currentScreen == null) {

                        client.setScreen(

                            new MaceMenuScreen()
                        );
                    }
                }

                while (toggleKey.wasPressed()) {

                    if (client.currentScreen == null &&
                        client.player != null) {

                        if (SETTINGS.boatFly) {

                            BoatFlyManager.stop();
                        }

                        CombatManager.toggle();
                    }
                }

                while (boatFlyKey.wasPressed()) {

                    if (client.currentScreen == null &&
                        client.player != null) {

                        if (SETTINGS.enabled) {

                            CombatManager.stop();
                        }

                        BoatFlyManager.toggle();
                    }
                }

                while (noClipKey.wasPressed()) {

                    if (client.currentScreen == null) {

                        BoatFlyManager.toggleNoClip();
                    }
                }

                while (stopKey.wasPressed()) {

                    if (SETTINGS.enabled) {

                        CombatManager.stop();
                    }

                    BoatFlyManager.stop();
                }

                CombatManager.tick(client);

                BoatFlyManager.tick(client);
            });

        System.out.println(

            "[MACEPVP BOT] V1.4 Loaded!"
        );
    }
    }
