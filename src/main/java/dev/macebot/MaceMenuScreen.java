package dev.macebot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;

import net.minecraft.text.Text;

import java.util.Random;

public class MaceMenuScreen extends Screen {

    private final BotSettings s =
            MaceBotClient.SETTINGS;

    private int tab = 0;

    private int panelX;
    private int panelY;

    private static final int PANEL_W = 330;
    private static final int PANEL_H = 230;

    private final String[] tabs = {

            "Combat",
            "Launch",
            "Spear",
            "Targets",
            "Prediction",
            "Chain",
            "Settings",
            "Practice",
            "Visuals"
    };

    public MaceMenuScreen() {

        super(Text.literal("MACEPVP BOT"));
    }

    @Override
    protected void init() {

        panelX = (width - PANEL_W) / 2;

        panelY = (height - PANEL_H) / 2;

        setupButtons();
    }

    private void button(
            int x,
            int y,
            int w,
            int h,
            String label,
            Runnable action
    ) {

        addDrawableChild(
                ButtonWidget.builder(
                        Text.literal(label),
                        b -> action.run()
                ).dimensions(
                        x,
                        y,
                        w,
                        h
                ).build()
        );
    }

    private String on(boolean enabled) {

        return enabled
                ? "§aON"
                : "§cOFF";
    }

    private void update() {

        setupButtons();
    }

    private void method(
            BotSettings.Method method
    ) {

        if (s.enabled) {

            CombatManager.stop();
        }

        s.method = method;

        update();
    }

    private String selected(
            BotSettings.Method method,
            String name
    ) {

        if (s.method == method) {

            return "§d» §f" + name + " §d«";
        }

        return name;
    }

    private void startButton(
            int x,
            int y,
            int w
    ) {

        button(
                x,
                y,
                w,
                20,
                s.enabled
                        ? "§c§lSTOP BOT"
                        : "§a§lSTART BOT",
                () -> {

                    CombatManager.toggle();

                    if (client != null && s.enabled) {

                        client.setScreen(null);

                    } else {

                        update();
                    }
                }
        );
    }

    private void setupButtons() {

        clearChildren();

        int x = panelX;

        int y = panelY;

        for (int i = 0; i < tabs.length; i++) {

            final int index = i;

            button(
                    x + 8,
                    y + 39 + i * 18,
                    91,
                    16,
                    tab == i
                            ? "§d§l" + tabs[i]
                            : "§7" + tabs[i],
                    () -> {

                        tab = index;

                        update();
                    }
            );
        }

        int bx = x + 112;

        int by = y + 57;

        int w = 207;

        int half = 101;

        int gap = 25;

        /*
         * COMBAT
         */

        if (tab == 0) {

            button(
                    bx,
                    by,
                    w,
                    20,
                    selected(
                            BotSettings.Method.SPEAR,
                            "1. PRO SPEAR"
                    ),
                    () -> method(
                            BotSettings.Method.SPEAR
                    )
            );

            button(
                    bx,
                    by + gap,
                    w,
                    20,
                    selected(
                            BotSettings.Method.PEARL,
                            "2. PEARL MACE"
                    ),
                    () -> method(
                            BotSettings.Method.PEARL
                    )
            );

            button(
                    bx,
                    by + gap * 2,
                    w,
                    20,
                    selected(
                            BotSettings.Method.GLIDE,
                            "3. GLIDE ELYTRA"
                    ),
                    () -> method(
                            BotSettings.Method.GLIDE
                    )
            );

            button(
                    bx,
                    by + gap * 3,
                    w,
                    20,
                    selected(
                            BotSettings.Method.ELYTRA,
                            "4. CLASSIC FIREWORK"
                    ),
                    () -> method(
                            BotSettings.Method.ELYTRA
                    )
            );

            startButton(
                    bx,
                    by + gap * 4,
                    w
            );
        }

        /*
         * LAUNCH
         */

        if (tab == 1) {

            button(
                    bx,
                    by,
                    w,
                    20,
                    "Launch: §d"
                            + CombatManager.launchMode
                            + " TP",
                    () -> {

                        CombatManager.cycleLaunchMode();

                        update();
                    }
            );

            button(
                    bx,
                    by + gap,
                    w,
                    20,
                    "Pearl Tracking: "
                            + on(
                            CombatManager.projectileTracking
                    ),
                    () -> {

                        CombatManager.projectileTracking =
                                !CombatManager.projectileTracking;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 2,
                    half,
                    20,
                    "Delay: §d"
                            + s.pearlDelayTicks
                            + "t",
                    () -> {

                        s.cyclePearlDelay();

                        update();
                    }
            );

            button(
                    bx + 106,
                    by + gap * 2,
                    half,
                    20,
                    "Height: "
                            + on(
                            CombatManager.heightAdvantage
                    ),
                    () -> {

                        CombatManager.heightAdvantage =
                                !CombatManager.heightAdvantage;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 3,
                    half,
                    20,
                    "Pearl: " + on(s.autoPearl),
                    () -> {

                        s.autoPearl = !s.autoPearl;

                        update();
                    }
            );

            button(
                    bx + 106,
                    by + gap * 3,
                    half,
                    20,
                    "Wind: " + on(s.autoWindCharge),
                    () -> {

                        s.autoWindCharge =
                                !s.autoWindCharge;

                        update();
                    }
            );

            startButton(
                    bx,
                    by + gap * 4,
                    w
            );
        }

        /*
         * SPEAR
         */

        if (tab == 2) {

            button(
                    bx,
                    by,
                    w,
                    20,
                    "Auto Spear: " + on(s.autoSpear),
                    () -> {

                        s.autoSpear = !s.autoSpear;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap,
                    w,
                    20,
                    "Glide While Loading: "
                            + on(s.smartElytra),
                    () -> {

                        s.smartElytra = !s.smartElytra;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 2,
                    w,
                    20,
                    "Spear Distance: §d"
                            + s.spearDistance
                            + " blocks",
                    () -> {

                        s.cycleSpearDistance();

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 3,
                    w,
                    20,
                    "Momentum Control: "
                            + on(
                            CombatManager.momentumControl
                    ),
                    () -> {

                        CombatManager.momentumControl =
                                !CombatManager.momentumControl;

                        update();
                    }
            );

            startButton(
                    bx,
                    by + gap * 4,
                    w
            );
        }

        /*
         * TARGETS
         */

        if (tab == 3) {

            button(
                    bx,
                    by,
                    w,
                    20,
                    "Target: §d" + s.targetMode,
                    () -> {

                        s.cycleTarget();

                        update();
                    }
            );

            button(
                    bx,
                    by + gap,
                    w,
                    20,
                    "Range: §d"
                            + s.detectionRange
                            + " blocks",
                    () -> {

                        s.cycleRange();

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 2,
                    w,
                    20,
                    "Target Lock: "
                            + on(s.targetLock),
                    () -> {

                        s.targetLock = !s.targetLock;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 3,
                    w,
                    20,
                    "Smart Aim: " + on(s.smartAim),
                    () -> {

                        s.smartAim = !s.smartAim;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 4,
                    w,
                    20,
                    "Prediction: " + on(s.prediction),
                    () -> {

                        s.prediction = !s.prediction;

                        update();
                    }
            );
        }

        /*
         * PREDICTION
         */

        if (tab == 4) {

            button(
                    bx,
                    by,
                    w,
                    20,
                    "Movement Prediction: "
                            + on(s.prediction),
                    () -> {

                        s.prediction = !s.prediction;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap,
                    w,
                    20,
                    "Adaptive Tracking: "
                            + on(
                            CombatManager.adaptivePrediction
                    ),
                    () -> {

                        CombatManager.adaptivePrediction =
                                !CombatManager.adaptivePrediction;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 2,
                    w,
                    20,
                    "Momentum Control: "
                            + on(
                            CombatManager.momentumControl
                    ),
                    () -> {

                        CombatManager.momentumControl =
                                !CombatManager.momentumControl;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 3,
                    w,
                    20,
                    "Height Calc: "
                            + on(
                            CombatManager.heightAdvantage
                    ),
                    () -> {

                        CombatManager.heightAdvantage =
                                !CombatManager.heightAdvantage;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 4,
                    w,
                    20,
                    "§dEnable All Prediction",
                    () -> {

                        s.prediction = true;

                        s.smartAim = true;

                        CombatManager.adaptivePrediction =
                                true;

                        CombatManager.momentumControl =
                                true;

                        CombatManager.projectileTracking =
                                true;

                        CombatManager.heightAdvantage =
                                true;

                        update();
                    }
            );
        }

        /*
         * WIND BURST
         */

        if (tab == 5) {

            button(
                    bx,
                    by,
                    w,
                    20,
                    "Wind Burst III: "
                            + on(s.windBurstChain),
                    () -> {

                        s.windBurstChain =
                                !s.windBurstChain;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap,
                    w,
                    20,
                    "Burst Height: §d"
                            + s.burstHeight,
                    () -> {

                        s.cycleBurstHeight();

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 2,
                    w,
                    20,
                    "Repeat Delay: §d"
                            + s.repeatDelay
                            + "ms",
                    () -> {

                        s.cycleRepeatDelay();

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 3,
                    w,
                    20,
                    "Auto Repeat: "
                            + on(s.autoRepeat),
                    () -> {

                        s.autoRepeat = !s.autoRepeat;

                        update();
                    }
            );

            startButton(
                    bx,
                    by + gap * 4,
                    w
            );
        }

        /*
         * GENERAL SETTINGS
         */

        if (tab == 6) {

            button(
                    bx,
                    by,
                    w,
                    20,
                    "Mode: §d" + s.combatMode,
                    () -> {

                        s.cycleCombatMode();

                        update();
                    }
            );

            button(
                    bx,
                    by + gap,
                    half,
                    20,
                    "Height: " + s.flightHeight,
                    () -> {

                        s.cycleHeight();

                        update();
                    }
            );

            button(
                    bx + 106,
                    by + gap,
                    half,
                    20,
                    "Delay: " + s.fireworkDelay,
                    () -> {

                        s.cycleDelay();

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 2,
                    half,
                    20,
                    "Chest: " + on(s.autoChestplate),
                    () -> {

                        s.autoChestplate =
                                !s.autoChestplate;

                        update();
                    }
            );

            button(
                    bx + 106,
                    by + gap * 2,
                    half,
                    20,
                    "Mace: " + on(s.autoMace),
                    () -> {

                        s.autoMace = !s.autoMace;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 3,
                    half,
                    20,
                    "Glide: " + on(s.smartElytra),
                    () -> {

                        s.smartElytra = !s.smartElytra;

                        update();
                    }
            );

            button(
                    bx + 106,
                    by + gap * 3,
                    half,
                    20,
                    "Rocket: " + on(s.fireworkBoost),
                    () -> {

                        s.fireworkBoost =
                                !s.fireworkBoost;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 4,
                    half,
                    20,
                    "Pitch: " + s.glidePitch,
                    () -> {

                        s.cycleGlidePitch();

                        update();
                    }
            );

            button(
                    bx + 106,
                    by + gap * 4,
                    half,
                    20,
                    "Glide B: " + s.glideDistance,
                    () -> {

                        s.cycleGlideDistance();

                        update();
                    }
            );
        }

        /*
         * PRACTICE
         */

        if (tab == 7) {

            button(
                    bx,
                    by,
                    w,
                    20,
                    "§dSpawn Practice Bot",
                    () -> {

                        if (client != null
                                && client.player != null) {

                            client.player.networkHandler
                                    .sendChatCommand(
                                            "spawn practice bot"
                                    );
                        }
                    }
            );

            button(
                    bx,
                    by + gap,
                    w,
                    20,
                    "§cRemove Practice Bot",
                    () -> {

                        if (client != null
                                && client.player != null) {

                            client.player.networkHandler
                                    .sendChatCommand(
                                            "remove practice bot"
                                    );
                        }
                    }
            );

            button(
                    bx,
                    by + gap * 2,
                    w,
                    20,
                    "Practice Target: MOBS",
                    () -> {

                        s.targetMode =
                                BotSettings.TargetMode.MOBS;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap * 3,
                    w,
                    20,
                    "Reset Counters",
                    () -> {

                        s.smashCount = 0;
                        s.chainCount = 0;
                        s.launchCount = 0;

                        CombatManager.confirmedTeleports = 0;
                        CombatManager.failedCombinations = 0;
                        CombatManager.lungeAttempts = 0;
                        CombatManager.heightRelaunches = 0;

                        update();
                    }
            );

            startButton(
                    bx,
                    by + gap * 4,
                    w
            );
        }

        /*
         * VISUALS
         */

        if (tab == 8) {

            button(
                    bx,
                    by,
                    w,
                    20,
                    "Animation: " + on(s.animation),
                    () -> {

                        s.animation = !s.animation;

                        update();
                    }
            );

            button(
                    bx,
                    by + gap,
                    w,
                    20,
                    "Particles: " + on(s.particles),
                    () -> {

                        s.particles = !s.particles;

                        update();
                    }
            );
        }

        button(
                x + PANEL_W - 57,
                y + PANEL_H - 23,
                48,
                16,
                "Close",
                this::close
        );
    }

    private void background(
            DrawContext context,
            double time
    ) {

        for (int y = 0; y < height; y += 3) {

            double wave = Math.sin(
                    time * 0.6 + y * 0.022
            );

            int r = 10 + (int) (wave * 4);

            int g = 6;

            int b = 23 + (int) (wave * 7);

            int color = 0xFF000000
                    | r << 16
                    | g << 8
                    | b;

            context.fill(
                    0,
                    y,
                    width,
                    Math.min(height, y + 3),
                    color
            );
        }

        /*
         * MOVING PURPLE GLOW
         */

        for (int i = 0; i < 6; i++) {

            int cx = (int) (
                    width * 0.5
                            + Math.sin(
                            time * 0.18 + i * 1.4
                    ) * width * 0.46
            );

            int cy = (int) (
                    height * 0.5
                            + Math.cos(
                            time * 0.23 + i
                    ) * height * 0.45
            );

            for (int size = 100; size > 0; size -= 10) {

                int alpha = 3 + (100 - size) / 10;

                context.fill(
                        cx - size,
                        cy - size / 2,
                        cx + size,
                        cy + size / 2,
                        alpha << 24 | 0x007C34E8
                );
            }
        }

        /*
         * PARTICLES
         */

        if (s.particles) {

            Random random = new Random(7421L);

            for (int i = 0; i < 110; i++) {

                double baseX = random.nextDouble()
                        * Math.max(1, width);

                double baseY = random.nextDouble()
                        * Math.max(1, height);

                double speed = 6
                        + random.nextDouble() * 15;

                int px = (int) (
                        baseX
                                + Math.sin(
                                time * 0.4 + i
                        ) * 12
                );

                double travel =
                        (baseY - time * speed)
                                % Math.max(1, height);

                if (travel < 0) {

                    travel += height;
                }

                int py = (int) travel;

                int size = random.nextBoolean()
                        ? 1
                        : 2;

                context.fill(
                        px - 1,
                        py - 1,
                        px + size + 1,
                        py + size + 1,
                        0x228A4AFF
                );

                context.fill(
                        px,
                        py,
                        px + size,
                        py + size,
                        0xA8CB9AFF
                );
            }
        }
    }

    private void frame(
            DrawContext context,
            double time
    ) {

        int x = panelX;

        int y = panelY;

        int w = PANEL_W;

        int h = PANEL_H;

        int pulse = (int) (
                90 + Math.sin(time * 2.0) * 40
        );

        for (int i = 8; i >= 1; i--) {

            int alpha = Math.max(
                    3,
                    pulse / (i + 4)
            );

            context.fill(
                    x - i,
                    y - i,
                    x + w + i,
                    y + h + i,
                    alpha << 24 | 0x008D46FF
            );
        }

        context.fill(
                x - 1,
                y - 1,
                x + w + 1,
                y + h + 1,
                0xFF9254EF
        );

        context.fill(
                x,
                y,
                x + w,
                y + h,
                0xFF100D1B
        );

        context.fill(
                x + 1,
                y + 1,
                x + w - 1,
                y + 32,
                0xFF211532
        );

        context.fill(
                x + 1,
                y + 32,
                x + w - 1,
                y + 33,
                0xFF7842C9
        );

        context.fill(
                x + 3,
                y + 35,
                x + 104,
                y + 202,
                0xFF161021
        );

        context.fill(
                x + 104,
                y + 36,
                x + 105,
                y + 200,
                0xFF382451
        );

        context.fill(
                x + 4,
                y + 203,
                x + w - 4,
                y + 204,
                0xFF35234C
        );

        int selectedY = y + 39 + tab * 18;

        context.fill(
                x + 5,
                selectedY,
                x + 7,
                selectedY + 16,
                0xFFD3A2FF
        );

        /*
         * ANIMATED HEADER LINE
         */

        int shine = (int) (
                (Math.sin(time * 0.8) + 1)
                        * 0.5
                        * (w - 65)
        );

        context.fill(
                x + shine + 2,
                y + 31,
                x + shine + 62,
                y + 33,
                0xFFCB97FF
        );

        context.drawTextWithShadow(
                textRenderer,
                Text.literal("§lM A C E P V P   B O T"),
                x + 12,
                y + 11,
                0xFFFFFFFF
        );

        context.drawTextWithShadow(
                textRenderer,
                Text.literal("§dPREMIUM | V4.1"),
                x + 231,
                y + 11,
                0xFFD39AFF
        );

        context.drawTextWithShadow(
                textRenderer,
                Text.literal(
                        "§d§l" + tabs[tab].toUpperCase()
                ),
                x + 113,
                y + 40,
                0xFFE0BAFF
        );

        String status = s.method
                + " | "
                + s.status;

        if (status.length() > 36) {

            status = status.substring(0, 36);
        }

        context.drawTextWithShadow(
                textRenderer,
                Text.literal(
                        (s.enabled ? "§a● " : "§7● ")
                                + "§f"
                                + status
                ),
                x + 10,
                y + 211,
                0xFFFFFFFF
        );

        if (tab == 8) {

            int bx = x + 115;

            int by = y + 106;

            context.drawTextWithShadow(
                    textRenderer,
                    Text.literal(
                            "§dSmash attempts: §f"
                                    + s.smashCount
                    ),
                    bx,
                    by,
                    0xFFFFFFFF
            );

            context.drawTextWithShadow(
                    textRenderer,
                    Text.literal(
                            "§dBurst detections: §f"
                                    + s.chainCount
                    ),
                    bx,
                    by + 12,
                    0xFFFFFFFF
            );

            context.drawTextWithShadow(
                    textRenderer,
                    Text.literal(
                            "§dLaunches: §f"
                                    + s.launchCount
                    ),
                    bx,
                    by + 24,
                    0xFFFFFFFF
            );

            context.drawTextWithShadow(
                    textRenderer,
                    Text.literal(
                            "§dTP detections: §f"
                                    + CombatManager.confirmedTeleports
                    ),
                    bx,
                    by + 36,
                    0xFFFFFFFF
            );

            context.drawTextWithShadow(
                    textRenderer,
                    Text.literal(
                            "§dLunge attempts: §f"
                                    + CombatManager.lungeAttempts
                    ),
                    bx,
                    by + 48,
                    0xFFFFFFFF
            );

            context.drawTextWithShadow(
                    textRenderer,
                    Text.literal(
                            "§dHeight re-launches: §f"
                                    + CombatManager.heightRelaunches
                    ),
                    bx,
                    by + 60,
                    0xFFFFFFFF
            );

            context.drawTextWithShadow(
                    textRenderer,
                    Text.literal(
                            "§cFailed combos: §f"
                                    + CombatManager.failedCombinations
                    ),
                    bx,
                    by + 72,
                    0xFFFFFFFF
            );
        }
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
                ? System.currentTimeMillis() / 1000.0
                : 0.0;

        background(context, time);

        frame(context, time);

        super.render(
                context,
                mouseX,
                mouseY,
                delta
        );
    }

    @Override
    public boolean shouldPause() {

        return false;
    }
}
