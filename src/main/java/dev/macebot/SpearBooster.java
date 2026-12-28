package dev.macebot;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import org.lwjgl.glfw.GLFW;

public class SpearBooster {

    public static InputUtil.Key boostKey = null;
    public static boolean leftClick = false;
    public static int holdTicks = 1;
    public static String status = "READY";

    private static boolean registered = false;
    private static boolean wasDown = false;
    private static boolean active = false;
    private static int timer = 0;
    private static int spearSlot = -1;
    private static InputUtil.Key heldClick = null;

    public static void init() {
        if (registered) return;
        registered = true;
        ClientTickEvents.END_CLIENT_TICK.register(SpearBooster::tick);
    }

    public static String keyName() {
        return boostKey == null ? "None" : boostKey.getLocalizedText().getString();
    }

    private static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) {
            releaseClick();
            active = false;
            return;
        }

        boolean down = isDown(mc);

        if (mc.currentScreen != null) {
            releaseClick();
            active = false;
            wasDown = down;
            return;
        }

        if (active) {
            timer++;
            if (timer >= holdTicks) {
                finish(p);
            }
        } else if (down && !wasDown) {
            boost(mc, p);
        }

        wasDown = down;
    }

    private static boolean isDown(MinecraftClient mc) {
        if (boostKey == null) return false;
        if (boostKey.getCategory() == InputUtil.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), boostKey.getCode()) == GLFW.GLFW_PRESS;
        }
        return InputUtil.isKeyPressed(mc.getWindow(), boostKey.getCode());
    }

    private static void boost(MinecraftClient mc, ClientPlayerEntity p) {
        if (MaceBotClient.SETTINGS.enabled) {
            status = "STOP COMBAT BOT FIRST";
            return;
        }

        spearSlot = findSpear(p);
        if (spearSlot == -1) {
            status = "NO SPEAR IN HOTBAR";
            return;
        }

        p.getInventory().setSelectedSlot(spearSlot);

        heldClick = KeyBindingHelper.getBoundKeyOf(leftClick ? mc.options.attackKey : mc.options.useKey);
        KeyBinding.setKeyPressed(heldClick, true);
        KeyBinding.onKeyPressed(heldClick);

        active = true;
        timer = 0;
        status = "BOOST";
    }

    private static void finish(ClientPlayerEntity p) {
        releaseClick();
        // Slot 1 is index 0. If the spear is in slot 1, use slot 2 instead.
        p.getInventory().setSelectedSlot(spearSlot == 0 ? 1 : 0);
        active = false;
        status = "READY";
    }

    private static void releaseClick() {
        if (heldClick == null) return;
        KeyBinding.setKeyPressed(heldClick, false);
        heldClick = null;
    }

    private static int findSpear(ClientPlayerEntity p) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = p.getInventory().getStack(i);
            if (!stack.isEmpty() && Registries.ITEM.getId(stack.getItem()).getPath().contains("spear")) {
                return i;
            }
        }
        return -1;
    }
}
