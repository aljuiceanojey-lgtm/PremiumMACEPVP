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
    private static final int LIGHT_PURPLE = 0xFFD8B4FE;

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

        // ============================
        // SIDEBAR
        // ============================

        addButton(

            tab == 0 ? "§dCombat" : "Combat",

            panelX + 10,
            panelY + 50,
            80,

            () -> changeTab(0)
        );

        addButton(

            tab == 1 ? "§dTargets" : "Targets",

            panelX + 10,
            panelY + 77,
            80,

            () -> changeTab(1)
        );

        addButton(

            tab == 2 ? "§dSettings" : "Settings",

            panelX + 10,
            panelY + 104,
            80,

            () -> changeTab(2)
        );

        addButton(

            tab == 3 ? "§dVisuals" : "Visuals",

            panelX + 10,
            panelY + 131,
            80,

            () -> changeTab(3)
        );

        // ============================
        // CLOSE BUTTON
        // ============================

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
            // COMBAT TAB
            // ============================

            case 0 -> {

                addButton(

                    "Firework Boost: " +
                    state(settings.fireworkBoost),

                    x,
                    y,
                    185,

                    () -> {

                        settings.fireworkBoost =
                            !settings.fireworkBoost;

                        setupButtons();
                    }
                );

                addButton(

                    "Auto Chestplate: " +
                    state(settings.autoChestplate),

                    x,
                    y + 27,
                    185,

                    () -> {

                        settings.autoChestplate =
                            !settings.autoChestplate;

                        setupButtons();
                    }
                );

                addButton(

                    "Auto Mace: " +
                    state(settings.autoMace),

                    x,
                    y + 54,
                    185,

                    () -> {

                        settings.autoMace =
                            !settings.autoMace;

                        setupButtons();
                    }
                );

                // WORKING START / STOP BUTTON

                addButton(

                    settings.enabled
                        ? "§c§lSTOP BOT"
                        : "§a§lSTART BOT",

                    x,
                    y + 82,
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

            // ============================
            // TARGETS TAB
            // ============================

            case 1 -> {

                addButton(

                    "Target: §d" +
                    settings.targetMode,

                    x,
                    y,
                    185,

                    () -> {

                        settings.cycleTarget();

                        setupButtons();
                    }
                );

                addButton(

                    "Detection Range: §b" +
                    settings.detectionRange +
                    " blocks",

                    x,
                    y + 27,
                    185,

                    () -> {

                        settings.cycleRange();

                        setupButtons();
                    }
                );

                addButton(

                    settings.enabled
                        ? "§cSTOP BOT"
                        : "§aSTART BOT",

                    x,
                    y + 82,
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

            // ============================
            // SETTINGS TAB
            // ============================

            case 2 -> {

                addButton(

                    "Mode: " + getModeName(),

                    x,
                    y,
                    185,

                    () -> {

                        settings.cycleCombatMode();

                        setupButtons();
                    }
                );

                addButton(

                    "Flight Height: §b" +
                    settings.flightHeight +
                    " blocks",

                    x,
                    y + 27,
                    185,

                    () -> {

                        settings.cycleHeight();

                        setupButtons();
                    }
                );

                addButton(

                    "Rocket Delay: §e" +
                    settings.fireworkDelay +
                    "ms",

                    x,
                    y + 54,
                    185,

                    () -> {

                        settings.cycleDelay();

                        setupButtons();
                    }
                );

                addButton(

                    "Auto Repeat: " +
                    state(settings.autoRepeat),

                    x,
                    y + 81,
                    185,

                    () -> {

                        settings.autoRepeat =
                            !settings.autoRepeat;

                        setupButtons();
                    }
                );
            }

            // ============================
            // VISUALS TAB
            // ============================

            case 3 -> {

                addButton(

                    "Particles: " +
                    state(settings.particles),

                    x,
                    y,
                    185,

                    () -> {

                        settings.particles =
                            !settings.particles;

                        setupButtons();
                    }
                );

                addButton(

                    "Animation: " +
                    state(settings.animation),

                    x,
                    y + 27,
                    185,

                    () -> {

                        settings.animation =
                            !settings.animation;

                        setupButtons();
                    }
                );
            }
        }
    }

    // ============================
    // BUTTON FUNCTIONS
    // ============================

    private void changeTab(int newTab) {

        tab = newTab;

        setupButtons();
    }

    private String state(boolean enabled) {

        return enabled ? "§aON" : "§cOFF";
    }

    private String getModeName() {

        return settings.combatMode ==
                BotSettings.CombatMode.AGGRESSIVE

                ? "§cAGGRESSIVE"

                : "§6HIGH DAMAGE";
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
            )

            .dimensions(

                x,
                y,
                buttonWidth,
                20
            )

            .build()
        );
    }

    // ============================
    // CUSTOM BACKGROUND
    // ============================

    @Override
    public void renderBackground(

        DrawContext context,
        int mouseX,
        int mouseY,
        float delta

    ) {

        // Disable default background.
    }

    // ============================
    // MAIN RENDER
    // ============================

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

        drawMovingBackground(context, time);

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

        drawStatusIndicator(context, time);
    }

    // ============================
    // MOVING PREMIUM BACKGROUND
    // ============================

    private void drawMovingBackground(

        DrawContext context,
        double time

    ) {

        context.fill(

            0,
            0,
            width,
            height,

            0xFF070510
        );

        // Animated gradient

        for (int y = 0; y < height; y += 3) {

            double wave = Math.sin(

                y * 0.025 + time * 0.7
            );

            double wave2 = Math.cos(

                y * 0.018 + time * 0.5
            );

            int red = (int) (

                17 + wave * 6
            );

            int green = (int) (

                8 + wave2 * 3
            );

            int blue = (int) (

                36 + wave * 13
            );

            int color =

                0xFF000000 |

                (red << 16) |

                (green << 8) |

                blue;

            context.fill(

                0,
                y,
                width,
                Math.min(y + 3, height),

                color
            );
        }

        // Moving purple glow clouds

        for (int i = 0; i < 6; i++) {

            int centerX = (int) (

                width * 0.5 +

                Math.sin(

                    time * 0.35 + i

                ) * width * 0.42
            );

            int centerY = (int) (

                height * 0.5 +

                Math.cos(

                    time * 0.25 + i

                ) * height * 0.42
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

        // Moving background lines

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
    // FLOATING PARTICLES
    // ============================

    private void drawParticles(

        DrawContext context,
        double time

    ) {

        Random random = new Random(7421);

        for (int i = 0; i < 110; i++) {

            double startX =

                random.nextDouble() * width;

            double startY =

                random.nextDouble() * height;

            double speed =

                5 + random.nextDouble() * 18;

            int x = (int) (

                startX +

                Math.sin(

                    time * 0.5 + i

                ) * 14
            );

            double particleY =

                startY - time * speed;

            int y = (int) (

                (particleY % height + height)

                % height
            );

            int size = random.nextBoolean()

                ? 1 : 2;

            int alpha = (int) (

                110 +

                70 * Math.sin(

                    time * 1.5 + i
                )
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

            // Larger particle glow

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
    // MAIN PREMIUM PANEL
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

        // Purple outer glow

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

        int borderColor =

            0xFF000000 |

            (pulse << 16) |

            0x000052F7;

        // Animated glowing border

        context.fill(

            x - 1,
            y - 1,

            x + w + 1,
            y + h + 1,

            borderColor
        );

        // Main body

        context.fill(

            x,
            y,

            x + w,
            y + h,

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

        // Header accent line

        context.fill(

            x,
            y + 38,

            x + w,
            y + 39,

            0xFF7C3AED
        );

        // Animated header shine

        int shineX = (int) (

            (time * 55) % (w + 35)
        );

        int shineStart =

            Math.max(x, x + shineX - 35);

        int shineEnd =

            Math.min(x + w, x + shineX);

        if (shineEnd > shineStart) {

            context.fill(

                shineStart,
                y + 38,

                shineEnd,
                y + 39,

                0xFFF0ABFC
            );
        }

        // Sidebar background

        context.fill(

            x + 5,
            y + 44,

            x + 95,
            y + 181,

            0xFF171323
        );

        // Content background

        context.fill(

            x + 100,
            y + 44,

            x + w - 5,
            y + 181,

            0xFF151120
        );

        // Sidebar divider

        context.fill(

            x + 97,
            y + 47,

            x + 98,
            y + 178,

            0xFF382551
        );

        // Selected tab glow

        int activeY =

            y + 50 + tab * 27;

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

        // Footer separator

        context.fill(

            x + 8,
            y + 185,

            x + w - 8,
            y + 186,

            0xFF37294F
        );

        // Start button glow

        if (tab == 0 || tab == 1) {

            int glowColor = settings.enabled

                ? 0x35FF3333

                : 0x354ADE80;

            context.fill(

                x + 108,
                y + 146,

                x + 297,
                y + 170,

                glowColor
            );
        }
    }

    // ============================
    // TEXT AND LABELS
    // ============================

    private void drawLabels(

        DrawContext context

    ) {

        int centerX =

            panelX + PANEL_WIDTH / 2;

        // Main title

        context.drawCenteredTextWithShadow(

            textRenderer,

            "§lM A C E   P V P   B O T",

            centerX,

            panelY + 8,

            WHITE
        );

        // Version

        context.drawCenteredTextWithShadow(

            textRenderer,

            "PREMIUM  |  v1.1",

            centerX,

            panelY + 23,

            PURPLE
        );

        // Current tab title

        String title = switch (tab) {

            case 1 -> "TARGET SELECTION";

            case 2 -> "COMBAT SETTINGS";

            case 3 -> "VISUAL SETTINGS";

            default -> "MACE COMBAT";
        };

        context.drawCenteredTextWithShadow(

            textRenderer,

            title,

            panelX + 202,

            panelY + 50,

            LIGHT_PURPLE
        );

        // Sidebar information

        context.drawCenteredTextWithShadow(

            textRenderer,

            "§8FABRIC",

            panelX + 50,

            panelY + 158,

            GRAY
        );

        context.drawCenteredTextWithShadow(

            textRenderer,

            "1.21.11",

            panelX + 50,

            panelY + 169,

            PURPLE
        );

        // Target tab information

        if (tab == 1) {

            context.drawCenteredTextWithShadow(

                textRenderer,

                "Click to change target type",

                panelX + 202,

                panelY + 125,

                GRAY
            );
        }

        // Visuals information

        if (tab == 3) {

            context.drawCenteredTextWithShadow(

                textRenderer,

                "§dMIDNIGHT PURPLE",

                panelX + 202,

                panelY + 130,

                PURPLE
            );

            context.drawCenteredTextWithShadow(

                textRenderer,

                "Premium Animated Theme",

                panelX + 202,

                panelY + 145,

                GRAY
            );

            context.drawCenteredTextWithShadow(

                textRenderer,

                "MACE PVP BOT v1.1",

                panelX + 202,

                panelY + 160,

                LIGHT_PURPLE
            );
        }

        // Live bot status

        String statusText =

            "BOT: " + settings.status;

        String visibleStatus =

            textRenderer.trimToWidth(

                statusText,

                190
            );

        context.drawTextWithShadow(

            textRenderer,

            visibleStatus,

            panelX + 22,

            panelY + 196,

            settings.enabled ? GREEN : GRAY
        );
    }

    // ============================
    // ANIMATED STATUS INDICATOR
    // ============================

    private void drawStatusIndicator(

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

    // ============================
    // DO NOT PAUSE MINECRAFT
    // ============================

    @Override
    public boolean shouldPause() {

        return false;
    }
}
