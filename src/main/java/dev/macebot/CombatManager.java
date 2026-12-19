package dev.macebot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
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

    private static final int PANEL_WIDTH = 310;
    private static final int PANEL_HEIGHT = 220;

    private static final int PURPLE = 0xFFA855F7;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAA4BC;
    private static final int GREEN = 0xFF4ADE80;
    private static final int RED = 0xFFFF5555;
    private static final int LIGHT = 0xFFD8B4FE;

    public MaceMenuScreen() {

        super(Text.literal("MACE PVP BOT"));
    }

    @Override
    protected void init() {

        panelX = (width - PANEL_WIDTH) / 2;

        panelY = (height - PANEL_HEIGHT) / 2;

        setupButtons();
    }

    private void setupButtons() {

        clearChildren();

        // SIDEBAR

        String[] tabs = {

            "Combat",

            "Targets",

            "Settings",

            "Chain",

            "Visuals"
        };

        for (int i = 0; i < tabs.length; i++) {

            final int index = i;

            addButton(

                (tab == i ? "§d" : "§f") +
                tabs[i],

                panelX + 10,

                panelY + 49 + i * 26,

                80,

                () -> {

                    tab = index;

                    setupButtons();
                }
            );
        }

        // CLOSE BUTTON

        addButton(

            "§cClose",

            panelX + 220,

            panelY + 190,

            80,

            this::close
        );

        int x = panelX + 110;

        int y = panelY + 66;

        switch (tab) {

            // ============================
            // COMBAT
            // ============================

            case 0 -> {

                addButton(

                    "Firework Boost: " +
                    state(settings.fireworkBoost),

                    x, y, 185,

                    () -> {

                        settings.fireworkBoost =
                            !settings.fireworkBoost;

                        setupButtons();
                    }
                );

                addButton(

                    "Auto Chestplate: " +
                    state(settings.autoChestplate),

                    x, y + 27, 185,

                    () -> {

                        settings.autoChestplate =
                            !settings.autoChestplate;

                        setupButtons();
                    }
                );

                addButton(

                    "Auto Mace: " +
                    state(settings.autoMace),

                    x, y + 54, 185,

                    () -> {

                        settings.autoMace =
                            !settings.autoMace;

                        setupButtons();
                    }
                );

                addStartButton(x, y + 81);
            }

            // ============================
            // TARGETS
            // ============================

            case 1 -> {

                addButton(

                    "Target: §d" +
                    settings.targetMode,

                    x, y, 185,

                    () -> {

                        settings.cycleTarget();

                        setupButtons();
                    }
                );

                addButton(

                    "Range: §b" +
                    settings.detectionRange +
                    " blocks",

                    x, y + 27, 185,

                    () -> {

                        settings.cycleRange();

                        setupButtons();
                    }
                );

                addButton(

                    "Target Lock: " +
                    state(settings.targetLock),

                    x, y + 54, 185,

                    () -> {

                        settings.targetLock =
                            !settings.targetLock;

                        setupButtons();
                    }
                );

                addStartButton(x, y + 81);
            }

            // ============================
            // SETTINGS
            // ============================

            case 2 -> {

                addButton(

                    "Mode: " + modeName(),

                    x, y, 185,

                    () -> {

                        settings.cycleCombatMode();

                        setupButtons();
                    }
                );

                addButton(

                    "Flight Height: §b" +
                    settings.flightHeight,

                    x, y + 27, 185,

                    () -> {

                        settings.cycleHeight();

                        setupButtons();
                    }
                );

                addButton(

                    "Rocket Delay: §e" +
                    settings.fireworkDelay +
                    "ms",

                    x, y + 54, 185,

                    () -> {

                        settings.cycleDelay();

                        setupButtons();
                    }
                );

                addButton(

                    "Auto Repeat: " +
                    state(settings.autoRepeat),

                    x, y + 81, 185,

                    () -> {

                        settings.autoRepeat =
                            !settings.autoRepeat;

                        setupButtons();
                    }
                );
            }

            // ============================
            // WIND BURST CHAIN
            // ============================

            case 3 -> {

                addButton(

                    "Wind Burst Chain: " +
                    state(settings.windBurstChain),

                    x, y, 185,

                    () -> {

                        settings.windBurstChain =
                            !settings.windBurstChain;

                        setupButtons();
                    }
                );

                addButton(

                    "Repeat Delay: " +
                    repeatName(),

                    x, y + 27, 185,

                    () -> {

                        settings.cycleRepeatDelay();

                        setupButtons();
                    }
                );

                addButton(

                    "Auto Repeat: " +
                    state(settings.autoRepeat),

                    x, y + 54, 185,

                    () -> {

                        settings.autoRepeat =
                            !settings.autoRepeat;

                        setupButtons();
                    }
                );

                addStartButton(x, y + 81);
            }

            // ============================
            // VISUALS
            // ============================

            case 4 -> {

                addButton(

                    "Particles: " +
                    state(settings.particles),

                    x, y, 185,

                    () -> {

                        settings.particles =
                            !settings.particles;

                        setupButtons();
                    }
                );

                addButton(

                    "Animation: " +
                    state(settings.animation),

                    x, y + 27, 185,

                    () -> {

                        settings.animation =
                            !settings.animation;

                        setupButtons();
                    }
                );
            }
        }
    }

    private void addStartButton(

        int x,
        int y

    ) {

        addButton(

            settings.enabled

                ? "§c§lSTOP BOT"

                : "§a§lSTART BOT",

            x,
            y,
            185,

            () -> {

                CombatManager.toggle();

                if (settings.enabled) {

                    close();

                } else {

                    setupButtons();
                }
            }
        );
    }

    private void addButton(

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

    private String modeName() {

        return settings.combatMode ==
            BotSettings.CombatMode.AGGRESSIVE

            ? "§cAGGRESSIVE"

            : "§6HIGH DAMAGE";
    }

    private String repeatName() {

        if (settings.repeatDelay == 0) {

            return "§a0ms INSTANT";
        }

        return "§e" +
            settings.repeatDelay +
            "ms";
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

        drawIndicator(context, time);
    }

    // ============================
    // ANIMATED BACKGROUND
    // ============================

    private void drawBackgroundAnimation(

        DrawContext context,

        double time

    ) {

        context.fill(

            0, 0,

            width, height,

            0xFF070510
        );

        for (int y = 0; y < height; y += 3) {

            double wave = Math.sin(

                y * 0.025 + time * 0.7
            );

            double wave2 = Math.cos(

                y * 0.018 + time * 0.5
            );

            int r = (int) (17 + wave * 6);

            int g = (int) (8 + wave2 * 3);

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

        // Moving purple glow

        for (int i = 0; i < 6; i++) {

            int centerX = (int) (

                width * 0.5 +

                Math.sin(time * 0.35 + i)

                * width * 0.42
            );

            int centerY = (int) (

                height * 0.5 +

                Math.cos(time * 0.25 + i)

                * height * 0.42
            );

            for (int r = 100; r > 0; r -= 10) {

                context.fill(

                    centerX - r,
                    centerY - r,

                    centerX + r,
                    centerY + r,

                    0x038B5CF6
                );
            }
        }

        // Animated background lines

        for (int i = 0; i < 12; i++) {

            int lineY = (int) (

                (i * 55 + time * 8)

                % (height + 40)
            );

            context.fill(

                0,
                lineY,

                width,
                lineY + 1,

                0x0CA855F7
            );
        }
    }

    // ============================
    // PARTICLES
    // ============================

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

                x,
                y,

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

    // ============================
    // PREMIUM PANEL
    // ============================

    private void drawPanel(

        DrawContext context,

        double time

    ) {

        int x = panelX;

        int y = panelY;

        int w = PANEL_WIDTH;

        int h = PANEL_HEIGHT;

        // Shadow

        context.fill(

            x + 5,
            y + 6,

            x + w + 5,
            y + h + 6,

            0x88000000
        );

        // Glow

        for (int i = 12; i > 0; i--) {

            context.fill(

                x - i,
                y - i,

                x + w + i,
                y + h + i,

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

            x + w + 1,
            y + h + 1,

            border
        );

        // Main panel

        context.fill(

            x, y,

            x + w, y + h,

            0xFF100D1B
        );

        // Header

        context.fill(

            x + 1,
            y + 1,

            x + w - 1,
            y + 38,

            0xFF1D1530
        );

        context.fill(

            x,
            y + 38,

            x + w,
            y + 39,

            0xFF7C3AED
        );

        // Moving header shine

        int shine = (int) (

            (time * 55) % (w + 35)
        );

        int left =

            Math.max(x, x + shine - 35);

        int right =

            Math.min(x + w, x + shine);

        if (right > left) {

            context.fill(

                left,
                y + 38,

                right,
                y + 39,

                0xFFF0ABFC
            );
        }

        // Sidebar

        context.fill(

            x + 5,
            y + 44,

            x + 95,
            y + 181,

            0xFF171323
        );

        // Content area

        context.fill(

            x + 100,
            y + 44,

            x + w - 5,
            y + 181,

            0xFF151120
        );

        // Divider

        context.fill(

            x + 97,
            y + 47,

            x + 98,
            y + 178,

            0xFF382551
        );

        // Selected tab highlight

        int activeY =

            y + 49 + tab * 26;

        context.fill(

            x + 5,
            activeY - 2,

            x + 93,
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

        // Footer

        context.fill(

            x + 8,
            y + 185,

            x + w - 8,
            y + 186,

            0xFF37294F
        );

        // Start button glow

        if (tab == 0 ||
            tab == 1 ||
            tab == 3) {

            int glowColor = settings.enabled

                ? 0x35FF3333

                : 0x354ADE80;

            context.fill(

                x + 108,
                y + 145,

                x + 297,
                y + 169,

                glowColor
            );
        }
    }

    // ============================
    // TEXT
    // ============================

    private void drawLabels(

        DrawContext context

    ) {

        int centerX =

            panelX + PANEL_WIDTH / 2;

        context.drawCenteredTextWithShadow(

            textRenderer,

            "§lM A C E   P V P   B O T",

            centerX,

            panelY + 8,

            WHITE
        );

        context.drawCenteredTextWithShadow(

            textRenderer,

            "PREMIUM  |  v1.2",

            centerX,

            panelY + 23,

            PURPLE
        );

        String title = switch (tab) {

            case 1 -> "TARGET SELECTION";

            case 2 -> "COMBAT SETTINGS";

            case 3 -> "WIND BURST III";

            case 4 -> "VISUAL SETTINGS";

            default -> "MACE COMBAT";
        };

        context.drawCenteredTextWithShadow(

            textRenderer,

            title,

            panelX + 202,

            panelY + 50,

            LIGHT
        );

        if (tab == 4) {

            context.drawCenteredTextWithShadow(

                textRenderer,

                "MIDNIGHT PURPLE",

                panelX + 202,

                panelY + 125,

                PURPLE
            );

            context.drawCenteredTextWithShadow(

                textRenderer,

                "Attack attempts: " +
                settings.smashCount,

                panelX + 202,

                panelY + 141,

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

                panelY + 169,

                GRAY
            );
        }

        String status =

            "BOT: " + settings.status;

        context.drawTextWithShadow(

            textRenderer,

            textRenderer.trimToWidth(
                status,
                190
            ),

            panelX + 22,

            panelY + 196,

            settings.enabled ? GREEN : GRAY
        );
    }

    // ============================
    // STATUS INDICATOR
    // ============================

    private void drawIndicator(

        DrawContext context,

        double time

    ) {

        int x = panelX + 10;

        int y = panelY + 197;

        int color = settings.enabled

            ? GREEN

            : RED;

        int alpha = (int) (

            65 + 40 * Math.sin(time * 3)
        );

        int glow =

            (alpha << 24) |

            (color & 0x00FFFFFF);

        context.fill(

            x - 2,
            y - 2,

            x + 8,
            y + 8,

            glow
        );

        context.fill(

            x,
            y,

            x + 6,
            y + 6,

            color
        );
    }

    @Override
    public boolean shouldPause() {

        return false;
    }
}
