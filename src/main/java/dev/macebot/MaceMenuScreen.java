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

    private int tab;

    private int px;
    private int py;

    private static final int W = 310;
    private static final int H = 230;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int PURPLE = 0xFFA855F7;
    private static final int LIGHT = 0xFFD8B4FE;
    private static final int GREEN = 0xFF4ADE80;
    private static final int GRAY = 0xFFAAA4BC;

    public MaceMenuScreen() {

        super(Text.literal("MACEPVP BOT"));
    }

    @Override
    protected void init() {

        px = (width - W) / 2;

        py = (height - H) / 2;

        setupButtons();
    }

    private void setupButtons() {

        clearChildren();

        String[] tabs = {

            "Combat",
            "Chain",
            "Settings",
            "Practice",
            "Visuals"
        };

        for (int i = 0; i < tabs.length; i++) {

            final int index = i;

            button(

                (tab == i ? "§d" : "§f") +
                tabs[i],

                px + 9,

                py + 50 + i * 27,

                83,

                () -> {

                    tab = index;

                    setupButtons();
                }
            );
        }

        button(

            "§cClose",

            px + 222,

            py + 202,

            78,

            this::close
        );

        int x = px + 107;

        int y = py + 63;

        switch (tab) {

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

                startButton(x, y + 100);
            }

            case 1 -> {

                button(

                    "Wind Burst III: " +
                    state(settings.windBurstChain),

                    x, y, 190,

                    () -> {

                        settings.windBurstChain =
                            !settings.windBurstChain;

                        setupButtons();
                    }
                );

                button(

                    "Re-Dive Height: §b" +
                    settings.burstHeight +
                    " blocks",

                    x, y + 25, 190,

                    () -> {

                        settings.cycleBurstHeight();

                        setupButtons();
                    }
                );

                button(

                    "Repeat Delay: " +

                    (settings.repeatDelay == 0

                        ? "§a0ms INSTANT"

                        : "§e" +
                          settings.repeatDelay +
                          "ms"),

                    x, y + 50, 190,

                    () -> {

                        settings.cycleRepeatDelay();

                        setupButtons();
                    }
                );

                button(

                    "Auto Repeat: " +
                    state(settings.autoRepeat),

                    x, y + 75, 190,

                    () -> {

                        settings.autoRepeat =
                            !settings.autoRepeat;

                        setupButtons();
                    }
                );

                startButton(x, y + 100);
            }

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

                    "Flight Height: §b" +
                    settings.flightHeight,

                    x, y + 25, 190,

                    () -> {

                        settings.cycleHeight();

                        setupButtons();
                    }
                );

                button(

                    "Rocket Delay: §e" +
                    settings.fireworkDelay +
                    "ms",

                    x, y + 50, 190,

                    () -> {

                        settings.cycleDelay();

                        setupButtons();
                    }
                );

                button(

                    "Range: §b" +
                    settings.detectionRange,

                    x, y + 75, 92,

                    () -> {

                        settings.cycleRange();

                        setupButtons();
                    }
                );

                button(

                    "Lock: " +
                    state(settings.targetLock),

                    x + 98, y + 75, 92,

                    () -> {

                        settings.targetLock =
                            !settings.targetLock;

                        setupButtons();
                    }
                );

                button(

                    "Fireworks: " +
                    state(settings.fireworkBoost),

                    x, y + 100, 190,

                    () -> {

                        settings.fireworkBoost =
                            !settings.fireworkBoost;

                        setupButtons();
                    }
                );
            }

            case 3 -> {

                button(

                    "§aSpawn Practice Bot",

                    x, y, 190,

                    () -> {

                        settings.targetMode =
                            BotSettings.TargetMode.MOBS;

                        if (client != null &&
                            client.player != null) {

                            close();

                            client.player.networkHandler
                                .sendChatCommand(

                                    "spawn practice bot"
                                );
                        }
                    }
                );

                button(

                    "§cRemove Practice Bot",

                    x, y + 25, 190,

                    () -> {

                        if (client != null &&
                            client.player != null) {

                            close();

                            client.player.networkHandler
                                .sendChatCommand(

                                    "remove practice bot"
                                );
                        }
                    }
                );

                startButton(x, y + 100);
            }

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

    private void startButton(int x, int y) {

        button(

            settings.enabled

                ? "§c§lSTOP BOT"

                : "§a§lSTART BOT",

            x, y, 190,

            this::toggleCombat
        );
    }

    private void toggleCombat() {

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

    private String state(boolean enabled) {

        return enabled ? "§aON" : "§cOFF";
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

        drawAnimation(context, time);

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

    private void drawAnimation(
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

        int x = px;
        int y = py;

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

        if (tab == 0 || tab == 1 || tab == 3) {

            context.fill(

                x + 105,

                y + 161,

                x + 299,

                y + 185,

                settings.enabled

                    ? 0x35FF3333

                    : 0x354ADE80
            );
        }
    }

    private void drawLabels(
        DrawContext context
    ) {

        int center = px + W / 2;

        context.drawCenteredTextWithShadow(

            textRenderer,

            "§lM A C E P V P   B O T",

            center,

            py + 8,

            WHITE
        );

        context.drawCenteredTextWithShadow(

            textRenderer,

            "PREMIUM | V1.5",

            center,

            py + 23,

            PURPLE
        );

        String title = switch (tab) {

            case 1 -> "FAST COMBO";
            case 2 -> "COMBAT SETTINGS";
            case 3 -> "PRACTICE BOT";
            case 4 -> "VISUAL SETTINGS";

            default -> "COMBAT";
        };

        context.drawCenteredTextWithShadow(

            textRenderer,

            title,

            px + 202,

            py + 49,

            LIGHT
        );

        if (tab == 3) {

            label(

                context,

                "Full Netherite Armor",

                119,

                LIGHT
            );

            label(

                context,

                "Infinite Totems",

                132,

                GREEN
            );

            label(

                context,

                "Single-player Practice",

                145,

                GRAY
            );
        }

        if (tab == 4) {

            label(

                context,

                "MIDNIGHT PURPLE",

                116,

                PURPLE
            );

            label(

                context,

                "Attack attempts: " +
                settings.smashCount,

                129,

                GRAY
            );

            label(

                context,

                "Burst detections: " +
                settings.chainCount,

                142,

                GREEN
            );

            label(

                context,

                "Combat: " +
                key(MaceBotClient.toggleKey),

                155,

                LIGHT
            );

            label(

                context,

                "Emergency: " +
                key(MaceBotClient.stopKey),

                168,

                LIGHT
            );

            label(

                context,

                "Menu: " +
                key(MaceBotClient.menuKey),

                181,

                GRAY
            );
        }

        context.fill(

            px + 10,

            py + 209,

            px + 16,

            py + 215,

            settings.enabled ? GREEN : GRAY
        );

        context.drawTextWithShadow(

            textRenderer,

            textRenderer.trimToWidth(

                "BOT: " + settings.status,

                193
            ),

            px + 22,

            py + 208,

            settings.enabled ? GREEN : GRAY
        );
    }

    private String key(KeyBinding binding) {

        return binding.getBoundKeyLocalizedText()
            .getString();
    }

    private void label(

        DrawContext context,

        String text,

        int y,

        int color

    ) {

        context.drawCenteredTextWithShadow(

            textRenderer,

            text,

            px + 202,

            py + y,

            color
        );
    }

    @Override
    public boolean shouldPause() {

        return false;
    }
}
