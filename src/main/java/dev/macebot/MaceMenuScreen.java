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

        addButton(
            "Combat",
            panelX + 10,
            panelY + 50,
            80,
            () -> changeTab(0)
        );

        addButton(
            "Targets",
            panelX + 10,
            panelY + 77,
            80,
            () -> changeTab(1)
        );

        addButton(
            "Settings",
            panelX + 10,
            panelY + 104,
            80,
            () -> changeTab(2)
        );

        addButton(
            "Visuals",
            panelX + 10,
            panelY + 131,
            80,
            () -> changeTab(3)
        );

        addButton(
            "Close",
            panelX + 220,
            panelY + 190,
            80,
            this::close
        );

        int x = panelX + 110;
        int y = panelY + 66;

        switch (tab) {

            case 0 -> {

                addButton(
                    "Fireworks: " +
                    state(settings.fireworkBoost),
                    x, y, 185,
                    () -> {
                        settings.fireworkBoost =
                            !settings.fireworkBoost;

                        setupButtons();
                    }
                );

                addButton(
                    "Chestplate: " +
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

                ButtonWidget startButton =
                    ButtonWidget.builder(
                        Text.literal("START BOT"),
                        button -> {}
                    )
                    .dimensions(
                        x, y + 82, 185, 20
                    )
                    .build();

                startButton.active = false;

                addDrawableChild(startButton);
            }

            case 1 -> {

                addButton(
                    "Target: " + settings.targetMode,
                    x, y, 185,
                    () -> {
                        settings.cycleTarget();
                        setupButtons();
                    }
                );

                addButton(
                    "Range: " +
                    settings.detectionRange +
                    " blocks",
                    x, y + 27, 185,
                    () -> {
                        settings.cycleRange();
                        setupButtons();
                    }
                );
            }

            case 2 -> {

                addButton(
                    "Flight Height: " +
                    settings.flightHeight,
                    x, y, 185,
                    () -> {
                        settings.cycleHeight();
                        setupButtons();
                    }
                );
            }

            case 3 -> {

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

    private void changeTab(int newTab) {

        tab = newTab;

        setupButtons();
    }

    private String state(boolean enabled) {

        return enabled ? "ON" : "OFF";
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
                x, y, buttonWidth, 20
            )
            .build()
        );
    }

    @Override
    public void renderBackground(
        DrawContext context,
        int mouseX,
        int mouseY,
        float delta
    ) {
        // Custom background rendered below.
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

        drawMovingBackground(context, time);

        if (settings.particles) {
            drawParticles(context, time);
        }

        drawPanel(context, time);

        super.render(
            context, mouseX, mouseY, delta
        );

        drawLabels(context);
    }

    private void drawMovingBackground(
        DrawContext context,
        double time
    ) {

        context.fill(
            0, 0, width, height,
            0xFF070510
        );

        for (int y = 0; y < height; y += 3) {

            double wave = Math.sin(
                y * 0.025 + time * 0.7
            );

            int red = (int) (16 + wave * 5);
            int green = (int) (8 + wave * 3);
            int blue = (int) (32 + wave * 12);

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

        for (int i = 0; i < 5; i++) {

            int centerX = (int) (
                width * 0.5
                + Math.sin(time * 0.35 + i)
                * width * 0.4
            );

            int centerY = (int) (
                height * 0.5
                + Math.cos(time * 0.25 + i)
                * height * 0.4
            );

            for (int r = 85; r > 0; r -= 10) {

                context.fill(
                    centerX - r,
                    centerY - r,
                    centerX + r,
                    centerY + r,
                    0x038B5CF6
                );
            }
        }
    }

    private void drawParticles(
        DrawContext context,
        double time
    ) {

        Random random = new Random(7421);

        for (int i = 0; i < 90; i++) {

            double startX =
                random.nextDouble() * width;

            double startY =
                random.nextDouble() * height;

            double speed =
                5 + random.nextDouble() * 18;

            int x = (int) (
                startX +
                Math.sin(time * 0.5 + i) * 14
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
                100 +
                65 * Math.sin(time * 1.5 + i)
            );

            int color =
                (alpha << 24) | 0x00C084FC;

            context.fill(
                x,
                y,
                x + size,
                y + size,
                color
            );
        }
    }

    private void drawPanel(
        DrawContext context,
        double time
    ) {

        int x = panelX;
        int y = panelY;

        int w = PANEL_WIDTH;
        int h = PANEL_HEIGHT;

        // Outer glow

        for (int i = 10; i > 0; i--) {

            context.fill(
                x - i,
                y - i,
                x + w + i,
                y + h + i,
                0x058B5CF6
            );
        }

        int pulse = (int) (
            155 + 45 * Math.sin(time * 2)
        );

        int borderColor =
            0xFF000000 |
            (pulse << 16) |
            0x000052F7;

        // Glowing border

        context.fill(
            x - 1,
            y - 1,
            x + w + 1,
            y + h + 1,
            borderColor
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

        // Header accent

        context.fill(
            x,
            y + 38,
            x + w,
            y + 39,
            0xFF7C3AED
        );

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

        // Selected tab indicator

        int activeY = y + 50 + tab * 27;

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
    }

    private void drawLabels(
        DrawContext context
    ) {

        int centerX =
            panelX + PANEL_WIDTH / 2;

        context.drawCenteredTextWithShadow(
            textRenderer,
            "M A C E   P V P   B O T",
            centerX,
            panelY + 8,
            WHITE
        );

        context.drawCenteredTextWithShadow(
            textRenderer,
            "PREMIUM  |  v1.0",
            centerX,
            panelY + 23,
            PURPLE
        );

        String title = switch (tab) {

            case 1 -> "TARGET SELECTION";

            case 2 -> "SETTINGS";

            case 3 -> "VISUAL SETTINGS";

            default -> "COMBAT SETTINGS";
        };

        context.drawCenteredTextWithShadow(
            textRenderer,
            title,
            panelX + 202,
            panelY + 50,
            PURPLE
        );

        context.drawTextWithShadow(
            textRenderer,
            "FABRIC 1.21.11",
            panelX + 12,
            panelY + 196,
            GRAY
        );

        if (tab == 1) {

            context.drawCenteredTextWithShadow(
                textRenderer,
                "Click to change target type",
                panelX + 202,
                panelY + 132,
                GRAY
            );
        }

        if (tab == 2) {

            context.drawCenteredTextWithShadow(
                textRenderer,
                "Elytra + Fireworks + Mace",
                panelX + 202,
                panelY + 112,
                GRAY
            );
        }

        if (tab == 3) {

            context.drawCenteredTextWithShadow(
                textRenderer,
                "MIDNIGHT PURPLE",
                panelX + 202,
                panelY + 135,
                PURPLE
            );
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
