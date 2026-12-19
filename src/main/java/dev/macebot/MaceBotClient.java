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

    private static KeyBinding menuKey;

    public static final BotSettings SETTINGS =
            new BotSettings();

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

        ClientTickEvents.END_CLIENT_TICK.register(client -> {

            while (menuKey.wasPressed()) {

                if (client.currentScreen == null) {

                    client.setScreen(
                        new MaceMenuScreen()
                    );

                }
            }
        });

        System.out.println(
            "[MACE PVP BOT] Successfully initialized!"
        );
    }
}
