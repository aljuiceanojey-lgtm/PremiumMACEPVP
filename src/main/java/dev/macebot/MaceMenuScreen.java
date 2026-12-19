package dev.macebot;

import net.minecraft.client.gui.DrawContext;

import net.minecraft.client.gui.screen.Screen;

import net.minecraft.client.gui.widget.ButtonWidget;

import net.minecraft.client.option.KeyBinding;

import net.minecraft.text.Text;

import java.util.Random;

public class MaceMenuScreen extends Screen {

    private final BotSettings settings =
        MaceBotClient.SETTINGS;

    private final long startTime =
        System.currentTimeMillis();

    private int tab = 0;

    private int panelX;

    private int panelY;

    private static final int W = 310;

    private static final int H = 230;

    private static final int WHITE =
        0xFFFFFFFF;

    private static final int PURPLE =
        0xFFA855F7;

    private static final int LIGHT =
        0xFFD8B4FE;

    private static final int GREEN =
        0xFF4ADE80;

    private static final int GRAY =
        0xFFAAA4BC;

    public MaceMenuScreen() {

        super(Text.literal("MACEPVP BOT"));
    }

    @Override
    protected void init() {

        panelX = (width - W) / 2;

        panelY = (height - H) / 2;

        setupButtons();
    }

    private void setupButtons() {

        clearChildren();

        String[] tabs = {

            "Combat",

            "Movement",

            "Settings",

            "Keybinds",

            "Visuals"
        };

        for (int i = 0; i < tabs.length; i++) {

            final int index = i;

            button(

                (tab == i ? "§d" : "§f") +
                tabs[i],

                panelX + 9,

                panelY + 50 + i * 27,

                83,

                () -> {

                    tab = index;

                    setupButtons();
                }
            );
        }

        button(

            "§cClose",

            panelX + 222,

            panelY + 202,

            78,

            this::close
        );

        int x = panelX + 107;

        int y = panelY + 63;

        switch (tab) {

            // ==========================
            // COMBAT
            // ==========================

            case 0 -> {

                button(

                    "MACEPVP BOT: " +
                    state(settings.enabled),

                    x, y, 190,

                    this::toggleCombat
                );

                button(

                    "Target: §d" +
                    settings.targetMode,

                    x, y + 25, 190,

                    () -> {

                        settings.cycleTarget();

                        setupButtons();
                    }
                );

                button(

                    "Auto Chestplate: " +
                    state(settings.autoChestplate),

                    x, y + 50, 190,

                    () -> {

                        settings.autoChestplate =
                            !settings.autoChestplate;

                        setupButtons();
                    }
                );

                button(

                    "Auto Mace: " +
                    state(settings.autoMace),

                    x, y + 75, 190,

                    () -> {

                        settings.autoMace =
                            !settings.autoMace;

                        setupButtons();
                    }
                );

                button(

                    settings.enabled

                        ? "§c§lSTOP BOT"

                        : "§a§lSTART BOT",

                    x, y + 100, 190,

                    this::toggleCombat
                );
            }

            // ==========================
            // MOVEMENT
            // ==========================

            case 1 -> {

                button(

                    "Boat Fly: " +
                    state(settings.boatFly),

                    x, y, 190,

                    () -> {

                        if (settings.enabled) {

                            CombatManager.stop();
                        }

                        BoatFlyManager.toggle();

                        setupButtons();
                    }
                );

                button(

                    "Boat Speed: §b" +
                    settings.boatSpeed,

                    x, y + 25, 190,

                    () -> {

                        settings.cycleBoatSpeed();

                        setupButtons();
                    }
                );

                button(

                    "Vertical Speed: §b" +
                    settings.verticalSpeed,

                    x, y + 50, 190,

                    () -> {

                        settings.cycleVerticalSpeed();

                        setupButtons();
                    }
                );

                button(

                    "Boat NoClip: " +
                    state(settings.boatNoClip),

                    x, y + 75, 190,

                    () -> {

                        BoatFlyManager.toggleNoClip();

                        setupButtons();
                    }
                );

                button(

                    "§dMovement Keybinds",

                    x, y + 100, 190,

                    () -> {

                        tab = 3;

                        setupButtons();
                    }
                );
            }

            // ==========================
            // COMBAT SETTINGS
            // ==========================

            case 2 -> {

                button(

                    "Mode: §d" +
                    settings.combatMode,

                    x, y, 190,

                    () -> {

                        settings.cycleCombatMode();

                        setupButtons();
                    }
                );

                button(

                    "Height: §b" +
                    settings.flightHeight,

                    x, y + 25, 92,

                    () -> {

                        settings.cycleHeight();

                        setupButtons();
                    }
                );

                button(

                    "Range: §b" +
                    settings.detectionRange,

                    x + 98, y + 25, 92,

                    () -> {

                        settings.cycleRange();

                        setupButtons();
                    }
                );

                button(

                    "Repeat: §a" +
                    settings.repeatDelay +
                    "ms",

                    x, y + 50, 92,

                    () -> {

                        settings.cycleRepeatDelay();

                        setupButtons();
                    }
                );

                button(

                    "Rocket: §e" +
                    settings.fireworkDelay,

                    x + 98, y + 50, 92,

                    () -> {

                        settings.cycleDelay();

                        setupButtons();
                    }
                );

                button(

                    "Burst: " +
                    state(settings.windBurstChain),

                    x, y + 75, 92,

                    () -> {

                        settings.windBurstChain =
                            !settings.windBurstChain;

                        setupButtons();
                    }
                );

                button(

                    "Repeat: " +
                    state(settings.autoRepeat),

                    x + 98, y + 75, 92,

                    () -> {

                        settings.autoRepeat =
                            !settings.autoRepeat;

                        setupButtons();
                    }
                );

                button(

                    "Rocket: " +
                    state(settings.fireworkBoost),

                    x, y + 100, 92,

                    () -> {

                        settings.fireworkBoost =
                            !settings.fireworkBoost;

                        setupButtons();
                    }
                );

                button(

                    "Lock: " +
                    state(settings.targetLock),

                    x + 98, y + 100, 92,

                    () -> {

                        settings.targetLock =
                            !settings.targetLock;

                        setupButtons();
                    }
                );
            }

            // ==========================
            // KEYBINDS
            // ==========================

            case 3 -> {

                // Keybind information is
                // drawn in drawLabels().
            }

            // ==========================
            // VISUALS
            // ==========================

            case 4 -> {

                button(

                    "Particles: " +
                    state(settings.particles),

                    x, y, 190,

                    () -> {

                        settings.particles =
                            !settings.particles;

                        setupButtons();
                    }
                );

                button(

                    "Animation: " +
                    state(settings.animation),

                    x, y + 25, 190,

                    () -> {

                        settings.animation =
                            !settings.animation;

                        setupButtons();
                    }
                );
            }
        }
    }

    private void toggleCombat() {

        if (settings.boatFly) {

            BoatFlyManager.stop();
        }

        CombatManager.toggle();

        if (settings.enabled) {

            close();

        } else {

            setupButtons();
        }
    }

    private void button(

        String label,

        int x,

        int y,

        int buttonWidth,

        Runnable action

    ) {

        addDrawableChild(

            ButtonWidget.builder(

                Text.literal(label),

                button -> action.run()

            ).dimensions(

                x,

                y,

                buttonWidth,

                20

            ).build()
        );
    }

    private String state(boolean value) {

        return value ? "§aON" : "§cOFF";
    }

    @Override
    public void renderBackground(

        DrawContext context,

        int mouseX,

        int mouseY,

        float delta

    ) {
    }

    @Override
    public void render(

        DrawContext context,

        int mouseX,

        int mouseY,

        float delta

    ) {

        double time = settings.animation

            ? (System.currentTimeMillis()
                - startTime) / 1000.0

            : 0.0;

        drawBackgroundAnimation(context, time);

        if (settings.particles) {

            drawParticles(context, time);
        }

        drawPanel(context, time);

        super.render(

            context,

            mouseX,

            mouseY,

            delta
        );

        drawLabels(context);
    }

    private void drawBackgroundAnimation(

        DrawContext context,

        double time

    ) {

        context.fill(

            0, 0,

            width, height,

            0xFF080511
        );

        for (int y = 0; y < height; y += 3) {

            double wave = Math.sin(

                y * 0.025 + time * 0.7
            );

            int r = (int) (17 + wave * 6);

            int g = (int) (8 + wave * 3);

            int b = (int) (36 + wave * 13);

            int color =

                0xFF000000 |

                (r << 16) |

                (g << 8) |

                b;

            context.fill(

                0,

                y,

                width,

                Math.min(y + 3, height),

                color
            );
        }

        for (int i = 0; i < 6; i++) {

            int cx = (int) (

                width * 0.5 +

                Math.sin(time * 0.35 + i)

                * width * 0.42
            );

            int cy = (int) (

                height * 0.5 +

                Math.cos(time * 0.25 + i)

                * height * 0.42
            );

            for (int r = 100; r > 0; r -= 10) {

                context.fill(

                    cx - r,

                    cy - r,

                    cx + r,

                    cy + r,

                    0x038B5CF6
                );
            }
        }

        for (int i = 0; i < 12; i++) {

            int line = (int) (

                (i * 55 + time * 8)

                % (height + 40)
            );

            context.fill(

                0, line,

                width, line + 1,

                0x0CA855F7
            );
        }
    }

    private void drawParticles(

        DrawContext context,

        double time

    ) {

        if (height <= 0 || width <= 0) {

            return;
        }

        Random random = new Random(7421);

        for (int i = 0; i < 110; i++) {

            double sx =
                random.nextDouble() * width;

            double sy =
                random.nextDouble() * height;

            double speed =

                5 + random.nextDouble() * 18;

            int x = (int) (

                sx +

                Math.sin(time * 0.5 + i) * 14
            );

            double py = sy - time * speed;

            int y = (int) (

                (py % height + height)

                % height
            );

            int size =

                random.nextBoolean() ? 1 : 2;

            int alpha = (int) (

                110 +

                70 * Math.sin(time * 1.5 + i)
            );

            int color =

                (alpha << 24) |

                0x00C084FC;

            context.fill(

                x, y,

                x + size,

                y + size,

                color
            );

            if (size == 2) {

                context.fill(

                    x - 1,

                    y - 1,

                    x + 3,

                    y + 3,

                    0x20A855F7
                );
            }
        }
    }

    private void drawPanel(

        DrawContext context,

        double time

    ) {

        int x = panelX;

        int y = panelY;

        context.fill(

            x + 5,

            y + 6,

            x + W + 5,

            y + H + 6,

            0x88000000
        );

        for (int i = 12; i > 0; i--) {

            context.fill(

                x - i,

                y - i,

                x + W + i,

                y + H + i,

                0x058B5CF6
            );
        }

        int pulse = (int) (

            165 + 55 * Math.sin(time * 2)
        );

        int border =

            0xFF000000 |

            (pulse << 16) |

            0x000052F7;

        context.fill(

            x - 1,

            y - 1,

            x + W + 1,

            y + H + 1,

            border
        );

        context.fill(

            x, y,

            x + W,

            y + H,

            0xFF100D1B
        );

        context.fill(

            x + 1,

            y + 1,

            x + W - 1,

            y + 38,

            0xFF1D1530
        );

        context.fill(

            x,

            y + 38,

            x + W,

            y + 39,

            0xFF7C3AED
        );

        int shine = (int) (

            (time * 55) % (W + 35)
        );

        int left = Math.max(

            x,

            x + shine - 35
        );

        int right = Math.min(

            x + W,

            x + shine
        );

        if (right > left) {

            context.fill(

                left,

                y + 38,

                right,

                y + 39,

                0xFFF0ABFC
            );
        }

        context.fill(

            x + 5,

            y + 44,

            x + 96,

            y + 192,

            0xFF171323
        );

        context.fill(

            x + 100,

            y + 44,

            x + W - 5,

            y + 192,

            0xFF151120
        );

        context.fill(

            x + 97,

            y + 47,

            x + 98,

            y + 189,

            0xFF382551
        );

        int activeY =

            y + 50 + tab * 27;

        context.fill(

            x + 5,

            activeY - 2,

            x + 94,

            activeY + 22,

            0x308B5CF6
        );

        context.fill(

            x + 6,

            activeY,

            x + 8,

            activeY + 20,

            PURPLE
        );

        context.fill(

            x + 8,

            y + 196,

            x + W - 8,

            y + 197,

            0xFF37294F
        );
    }

    private void drawLabels(

        DrawContext context

    ) {

        int center = panelX + W / 2;

        context.drawCenteredTextWithShadow(

            textRenderer,

            "§lM A C E P V P   B O T",

            center,

            panelY + 8,

            WHITE
        );

        context.drawCenteredTextWithShadow(

            textRenderer,

            "PREMIUM | V1.4",

            center,

            panelY + 23,

            PURPLE
        );

        String title = switch (tab) {

            case 1 -> "MOVEMENT";

            case 2 -> "COMBAT SETTINGS";

            case 3 -> "KEYBINDS";

            case 4 -> "VISUAL SETTINGS";

            default -> "COMBAT";
        };

        context.drawCenteredTextWithShadow(

            textRenderer,

            title,

            panelX + 202,

            panelY + 49,

            LIGHT
        );

        if (tab == 3) {

            keyLabel(

                context,

                "Menu",

                MaceBotClient.menuKey,

                65
            );

            keyLabel(

                context,

                "Combat",

                MaceBotClient.toggleKey,

                81
            );

            keyLabel(

                context,

                "Boat Fly",

                MaceBotClient.boatFlyKey,

                97
            );

            keyLabel(

                context,

                "Boat Up",

                MaceBotClient.boatUpKey,

                113
            );

            keyLabel(

                context,

                "Boat Down",

                MaceBotClient.boatDownKey,

                129
            );

            keyLabel(

                context,

                "Boat NoClip",

                MaceBotClient.noClipKey,

                145
            );

            keyLabel(

                context,

                "Emergency Stop",

                MaceBotClient.stopKey,

                161
            );

            context.drawCenteredTextWithShadow(

                textRenderer,

                "Edit in Minecraft Controls",

                panelX + 202,

                panelY + 179,

                GRAY
            );
        }

        if (tab == 4) {

            context.drawCenteredTextWithShadow(

                textRenderer,

                "MIDNIGHT PURPLE",

                panelX + 202,

                panelY + 123,

                PURPLE
            );

            context.drawCenteredTextWithShadow(

                textRenderer,

                "Attack attempts: " +
                settings.smashCount,

                panelX + 202,

                panelY + 140,

                GRAY
            );

            context.drawCenteredTextWithShadow(

                textRenderer,

                "Burst detections: " +
                settings.chainCount,

                panelX + 202,

                panelY + 155,

                GREEN
            );

            context.drawCenteredTextWithShadow(

                textRenderer,

                "FABRIC 1.21.11",

                panelX + 202,

                panelY + 172,

                LIGHT
            );
        }

        String status;

        if (tab == 1 || settings.boatFly) {

            status = "BOAT: " +
                settings.boatStatus;

        } else {

            status = "BOT: " +
                settings.status;
        }

        boolean active =

            settings.enabled ||

            settings.boatFly;

        context.fill(

            panelX + 10,

            panelY + 209,

            panelX + 16,

            panelY + 215,

            active ? GREEN : GRAY
        );

        context.drawTextWithShadow(

            textRenderer,

            textRenderer.trimToWidth(

                status,

                193
            ),

            panelX + 22,

            panelY + 208,

            active ? GREEN : GRAY
        );
    }

    private void keyLabel(

        DrawContext context,

        String name,

        KeyBinding binding,

        int y

    ) {

        context.drawTextWithShadow(

            textRenderer,

            name,

            panelX + 110,

            panelY + y,

            WHITE
        );

        String key =

            binding.getBoundKeyLocalizedText()
                .getString();

        context.drawTextWithShadow(

            textRenderer,

            textRenderer.trimToWidth(key, 78),

            panelX + 218,

            panelY + y,

            LIGHT
        );
    }

    @Override
    public boolean shouldPause() {

        return false;
    }
}
