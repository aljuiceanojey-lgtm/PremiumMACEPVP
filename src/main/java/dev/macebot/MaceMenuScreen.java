package dev.macebot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;

import net.minecraft.text.Text;

import java.util.Random;

public class MaceMenuScreen extends Screen {

    private final BotSettings s =
        MaceBotClient.SETTINGS;

    private final long start =
        System.currentTimeMillis();

    private static final int W = 310;
    private static final int H = 230;

    private static final int PURPLE = 0xFFA855F7;
    private static final int LIGHT = 0xFFD8B4FE;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF4ADE80;
    private static final int GRAY = 0xFFAAA4BC;

    private int px;
    private int py;
    private int tab;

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
            "Spear",
            "Targets",
            "Chain",
            "Settings",
            "Practice",
            "Visuals"
        };

        for (int i = 0; i < tabs.length; i++) {

            final int index = i;

            button(

                (tab == i ? "§d" : "§f")
                    + tabs[i],

                px + 9,

                py + 44 + i * 21,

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

            // COMBAT METHODS

            case 0 -> {

                methodButton(

                    "1. Spear Mace",

                    BotSettings.Method.SPEAR,

                    x,

                    y
                );

                methodButton(

                    "2. Pearl Mace",

                    BotSettings.Method.PEARL,

                    x,

                    y + 25
                );

                methodButton(

                    "3. Glide Mace",

                    BotSettings.Method.GLIDE,

                    x,

                    y + 50
                );

                methodButton(

                    "Classic Firework",

                    BotSettings.Method.ELYTRA,

                    x,

                    y + 75
                );

                startButton(x, y + 100);
            }

            // SPEAR AND PEARL SETTINGS

            case 1 -> {

                option(

                    "Auto Pearl: " +
                    state(s.autoPearl),

                    x, y,

                    () -> s.autoPearl =
                        !s.autoPearl
                );

                option(

                    "Wind Charge: " +
                    state(s.autoWindCharge),

                    x, y + 25,

                    () -> s.autoWindCharge =
                        !s.autoWindCharge
                );

                option(

                    "Auto Spear: " +
                    state(s.autoSpear),

                    x, y + 50,

                    () -> s.autoSpear =
                        !s.autoSpear
                );

                option(

                    "Spear Range: §b" +
                    s.spearDistance,

                    x, y + 75,

                    s::cycleSpearDistance
                );

                option(

                    "Pearl Delay: §e" +
                    s.pearlDelayTicks +
                    " ticks",

                    x, y + 100,

                    s::cyclePearlDelay
                );
            }

            // TARGETS

            case 2 -> {

                option(

                    "Target: §d" +
                    s.targetMode,

                    x, y,

                    s::cycleTarget
                );

                option(

                    "Range: §b" +
                    s.detectionRange +
                    " blocks",

                    x, y + 25,

                    s::cycleRange
                );

                option(

                    "Target Lock: " +
                    state(s.targetLock),

                    x, y + 50,

                    () -> s.targetLock =
                        !s.targetLock
                );

                option(

                    "Smart Aim: " +
                    state(s.smartAim),

                    x, y + 75,

                    () -> s.smartAim =
                        !s.smartAim
                );

                option(

                    "Prediction: " +
                    state(s.prediction),

                    x, y + 100,

                    () -> s.prediction =
                        !s.prediction
                );
            }

            // WIND BURST AND GLIDE

            case 3 -> {

                option(

                    "Wind Burst III: " +
                    state(s.windBurstChain),

                    x, y,

                    () -> s.windBurstChain =
                        !s.windBurstChain
                );

                option(

                    "Burst Height: §b" +
                    s.burstHeight +
                    " blocks",

                    x, y + 25,

                    s::cycleBurstHeight
                );

                option(

                    "Repeat Delay: " +

                    (s.repeatDelay == 0

                        ? "§a0ms INSTANT"

                        : "§e" +
                          s.repeatDelay +
                          "ms"),

                    x, y + 50,

                    s::cycleRepeatDelay
                );

                option(

                    "Auto Repeat: " +
                    state(s.autoRepeat),

                    x, y + 75,

                    () -> s.autoRepeat =
                        !s.autoRepeat
                );

                startButton(x, y + 100);
            }

            // SETTINGS

            case 4 -> {

                option(

                    "Mode: §d" +
                    s.combatMode,

                    x, y,

                    s::cycleCombatMode
                );

                small(

                    "Height: §b" +
                    s.flightHeight,

                    x, y + 25,

                    s::cycleHeight
                );

                small(

                    "Rocket: §e" +
                    s.fireworkDelay,

                    x + 98, y + 25,

                    s::cycleDelay
                );

                small(

                    "Chest: " +
                    state(s.autoChestplate),

                    x, y + 50,

                    () -> s.autoChestplate =
                        !s.autoChestplate
                );

                small(

                    "Mace: " +
                    state(s.autoMace),

                    x + 98, y + 50,

                    () -> s.autoMace =
                        !s.autoMace
                );

                small(

                    "Glide: " +
                    state(s.smartElytra),

                    x, y + 75,

                    () -> s.smartElytra =
                        !s.smartElytra
                );

                small(

                    "Rockets: " +
                    state(s.fireworkBoost),

                    x + 98, y + 75,

                    () -> s.fireworkBoost =
                        !s.fireworkBoost
                );

                small(

                    "Pitch: §b" +
                    s.glidePitch,

                    x, y + 100,

                    s::cycleGlidePitch
                );

                small(

                    "Glide B: §b" +
                    s.glideDistance,

                    x + 98, y + 100,

                    s::cycleGlideDistance
                );
            }

            // PRACTICE

            case 5 -> {

                button(

                    "§aSpawn Practice Bot",

                    x, y, 190,

                    () -> {

                        s.targetMode =
                            BotSettings.TargetMode.MOBS;

                        command("spawn practice bot");
                    }
                );

                button(

                    "§cRemove Practice Bot",

                    x, y + 25, 190,

                    () -> command(

                        "remove practice bot"
                    )
                );

                startButton(x, y + 100);
            }

            // VISUALS

            case 6 -> {

                option(

                    "Particles: " +
                    state(s.particles),

                    x, y,

                    () -> s.particles =
                        !s.particles
                );

                option(

                    "Animation: " +
                    state(s.animation),

                    x, y + 25,

                    () -> s.animation =
                        !s.animation
                );
            }
        }
    }

    private void methodButton(

        String name,

        BotSettings.Method method,

        int x,

        int y

    ) {

        button(

            name + ": " +
            state(s.method == method),

            x, y, 190,

            () -> {

                if (s.enabled) {

                    CombatManager.stop();
                }

                s.method = method;

                setupButtons();
            }
        );
    }

    private void command(String command) {

        if (client != null &&
            client.player != null) {

            close();

            client.player.networkHandler
                .sendChatCommand(command);
        }
    }

    private void startButton(int x, int y) {

        button(

            s.enabled

                ? "§c§lSTOP BOT"

                : "§a§lSTART BOT",

            x, y, 190,

            () -> {

                CombatManager.toggle();

                if (s.enabled) {

                    close();

                } else {

                    setupButtons();
                }
            }
        );
    }

    private void option(

        String name,

        int x,

        int y,

        Runnable action

    ) {

        button(

            name,

            x, y, 190,

            () -> {

                action.run();

                setupButtons();
            }
        );
    }

    private void small(

        String name,

        int x,

        int y,

        Runnable action

    ) {

        button(

            name,

            x, y, 92,

            () -> {

                action.run();

                setupButtons();
            }
        );
    }

    private void button(

        String name,

        int x,

        int y,

        int w,

        Runnable action

    ) {

        addDrawableChild(

            ButtonWidget.builder(

                Text.literal(name),

                button -> action.run()

            ).dimensions(

                x, y, w, 20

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

        double time = s.animation

            ? (System.currentTimeMillis()
                - start) / 1000.0

            : 0.0;

        background(context, time);

        if (s.particles) {

            particles(context, time);
        }

        panel(context, time);

        super.render(

            context,

            mouseX,

            mouseY,

            delta
        );

        labels(context);
    }

    private void background(

        DrawContext c,

        double time

    ) {

        c.fill(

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

            c.fill(

                0, y,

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

                c.fill(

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

            c.fill(

                0, line,

                width, line + 1,

                0x0CA855F7
            );
        }
    }

    private void particles(

        DrawContext c,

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

            double movingY = sy - time * speed;

            int y = (int) (

                (movingY % height + height)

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

            c.fill(

                x, y,

                x + size,

                y + size,

                color
            );

            if (size == 2) {

                c.fill(

                    x - 1,

                    y - 1,

                    x + 3,

                    y + 3,

                    0x20A855F7
                );
            }
        }
    }

    private void panel(

        DrawContext c,

        double time

    ) {

        int x = px;
        int y = py;

        c.fill(

            x + 5,

            y + 6,

            x + W + 5,

            y + H + 6,

            0x88000000
        );

        for (int i = 12; i > 0; i--) {

            c.fill(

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

        c.fill(

            x - 1,

            y - 1,

            x + W + 1,

            y + H + 1,

            border
        );

        c.fill(

            x, y,

            x + W,

            y + H,

            0xFF100D1B
        );

        c.fill(

            x + 1,

            y + 1,

            x + W - 1,

            y + 38,

            0xFF1D1530
        );

        c.fill(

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

            c.fill(

                left,

                y + 38,

                right,

                y + 39,

                0xFFF0ABFC
            );
        }

        c.fill(

            x + 5,

            y + 42,

            x + 96,

            y + 193,

            0xFF171323
        );

        c.fill(

            x + 100,

            y + 42,

            x + W - 5,

            y + 193,

            0xFF151120
        );

        int activeY = y + 44 + tab * 21;

        c.fill(

            x + 5,

            activeY,

            x + 94,

            activeY + 20,

            0x308B5CF6
        );

        c.fill(

            x + 6,

            activeY,

            x + 8,

            activeY + 20,

            PURPLE
        );

        c.fill(

            x + 8,

            y + 196,

            x + W - 8,

            y + 197,

            0xFF37294F
        );

        if (tab == 0 ||
            tab == 3 ||
            tab == 5) {

            c.fill(

                x + 105,

                y + 161,

                x + 299,

                y + 185,

                s.enabled

                    ? 0x35FF3333

                    : 0x354ADE80
            );
        }
    }

    private void labels(DrawContext c) {

        c.drawCenteredTextWithShadow(

            textRenderer,

            "§lM A C E P V P   B O T",

            px + W / 2,

            py + 8,

            WHITE
        );

        c.drawCenteredTextWithShadow(

            textRenderer,

            "PREMIUM | V2.1",

            px + W / 2,

            py + 23,

            PURPLE
        );

        String title = switch (tab) {

            case 1 -> "SPEAR AND PEARL";

            case 2 -> "SMART TARGETS";

            case 3 -> "WIND BURST CHAIN";

            case 4 -> "COMBAT SETTINGS";

            case 5 -> "PRACTICE BOT";

            case 6 -> "VISUAL SETTINGS";

            default -> "COMBAT METHOD";
        };

        label(c, title, 49, LIGHT);

        if (tab == 5) {

            label(

                c,

                "Full Netherite Armor",

                119,

                LIGHT
            );

            label(

                c,

                "Infinite Totems",

                132,

                GREEN
            );

            label(

                c,

                "Single-player Practice",

                145,

                GRAY
            );
        }

        if (tab == 6) {

            label(

                c,

                "MIDNIGHT PURPLE",

                116,

                PURPLE
            );

            label(

                c,

                "Attack attempts: " +
                s.smashCount,

                129,

                GRAY
            );

            label(

                c,

                "Burst detections: " +
                s.chainCount,

                142,

                GREEN
            );

            label(

                c,

                "Pearl launches: " +
                s.launchCount,

                155,

                LIGHT
            );

            label(

                c,

                "R: Combat | X: Stop",

                168,

                LIGHT
            );

            label(

                c,

                "Fabric 1.21.11",

                181,

                GRAY
            );
        }

        c.fill(

            px + 10,

            py + 209,

            px + 16,

            py + 215,

            s.enabled ? GREEN : GRAY
        );

        String status =

            s.method + ": " + s.status;

        c.drawTextWithShadow(

            textRenderer,

            textRenderer.trimToWidth(

                status,

                193
            ),

            px + 22,

            py + 208,

            s.enabled ? GREEN : GRAY
        );
    }

    private void label(

        DrawContext c,

        String text,

        int y,

        int color

    ) {

        c.drawCenteredTextWithShadow(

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
