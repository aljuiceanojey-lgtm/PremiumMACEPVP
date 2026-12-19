package dev.macebot;

import net.fabricmc.api.ClientModInitializer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1
        .ClientTickEvents;

import net.fabricmc.fabric.api.client.keybinding.v1
        .KeyBindingHelper;

import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

import org.lwjgl.glfw.GLFW;

public class MaceBotClient implements ClientModInitializer {

    public static final String MOD_ID = "macebot";

    public static final BotSettings SETTINGS =
        new BotSettings();

    private static KeyBinding menuKey;

    private static KeyBinding toggleKey;

    private static KeyBinding stopKey;

    @Override
    public void onInitializeClient() {

        menuKey = KeyBindingHelper.registerKeyBinding(

            new KeyBinding(

                "Open Mace PvP Bot",

                InputUtil.Type.KEYSYM,

                GLFW.GLFW_KEY_RIGHT_SHIFT,

                KeyBinding.Category.MISC
            )
        );

        toggleKey = KeyBindingHelper.registerKeyBinding(

            new KeyBinding(

                "Toggle Mace Bot",

                InputUtil.Type.KEYSYM,

                GLFW.GLFW_KEY_R,

                KeyBinding.Category.MISC
            )
        );

        stopKey = KeyBindingHelper.registerKeyBinding(

            new KeyBinding(

                "Emergency Stop Mace Bot",

                InputUtil.Type.KEYSYM,

                GLFW.GLFW_KEY_X,

                KeyBinding.Category.MISC
            )
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {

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
            "[MACE PVP BOT] V1.1 Loaded!"
        );
    }
}
