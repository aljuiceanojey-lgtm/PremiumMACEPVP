package dev.macebot;

import net.fabricmc.api.ClientModInitializer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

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

            "MACEPVP - Toggle Combat",

            GLFW.GLFW_KEY_R
        );

        stopKey = register(

            "MACEPVP - Emergency Stop",

            GLFW.GLFW_KEY_X
        );

        PracticeBot.register();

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

                        CombatManager.toggle();
                    }
                }

                while (stopKey.wasPressed()) {

                    CombatManager.stop();
                }

                CombatManager.tick(client);
            });

        System.out.println(

            "[MACEPVP BOT] V1.5 Loaded!"
        );
    }
    }
