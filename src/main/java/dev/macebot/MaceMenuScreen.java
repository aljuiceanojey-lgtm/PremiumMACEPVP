package dev.macebot;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MaceMenuScreen extends Screen {

    private static final int WIN_W = 330;
    private static final int WIN_H = 230;

    private static final String[] TABS = {
            "Combat", "Launch", "Spear", "Targets", "Prediction",
            "Chain", "Settings", "Practice", "Visuals", "Booster"
    };

    private int currentTab = 0;
    private int winX;
    private int winY;
    private long openTime;
    // 0 none, 1 SpearBoost, 2 Pearl Assist, 3 Stun Slam, 4 Swap Mace
    private int listening = 0;

    private final List<float[]> particles = new ArrayList<>();
    private final Random rng = new Random();

    public MaceMenuScreen() {
        super(Text.literal("MACEPVP BOT"));
        SpearBooster.init();
        PvpAssist.init();
        this.openTime = System.currentTimeMillis();
        for (int i = 0; i < 24; i++) {
            particles.add(new float[]{
                    rng.nextFloat() * WIN_W,
                    rng.nextFloat() * WIN_H,
                    (rng.nextFloat() - 0.5F) * 0.45F,
                    -0.15F - rng.nextFloat() * 0.45F,
                    1.0F + rng.nextFloat() * 1.5F
            });
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        this.clearChildren();
        this.winX = (this.width - WIN_W) / 2;
        this.winY = (this.height - WIN_H) / 2;

        int tabX = winX + 8;
        int tabY = winY + 26;
        int row1Count = 5;
        int row2Count = TABS.length - row1Count;

        int w1 = (WIN_W - 16 - (row1Count - 1) * 3) / row1Count;
        for (int i = 0; i < row1Count; i++) {
            final int idx = i;
            String label = (i == currentTab ? "§d" : "§7") + TABS[i];
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
                currentTab = idx;
                listening = 0;
                this.init();
            }).dimensions(tabX + i * (w1 + 3), tabY, w1, 16).build());
        }

        int w2 = (WIN_W - 16 - (row2Count - 1) * 3) / row2Count;
        for (int i = 0; i < row2Count; i++) {
            final int idx = row1Count + i;
            String label = (idx == currentTab ? "§d" : "§7") + TABS[idx];
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
                currentTab = idx;
                listening = 0;
                this.init();
            }).dimensions(tabX + i * (w2 + 3), tabY + 18, w2, 16).build());
        }

        int cx = winX + 12;
        int cy = winY + 66;
        int fullW = WIN_W - 24;
        int halfW = (fullW - 6) / 2;
        BotSettings s = MaceBotClient.SETTINGS;

        switch (currentTab) {
            case 0 -> buildCombatTab(cx, cy, fullW, halfW, s);
            case 1 -> buildLaunchTab(cx, cy, fullW, halfW, s);
            case 2 -> buildSpearTab(cx, cy, fullW, halfW, s);
            case 3 -> buildTargetsTab(cx, cy, fullW, halfW, s);
            case 4 -> buildPredictionTab(cx, cy, fullW, halfW, s);
            case 5 -> buildChainTab(cx, cy, fullW, halfW, s);
            case 6 -> buildSettingsTab(cx, cy, fullW, halfW, s);
            case 7 -> buildPracticeTab(cx, cy, fullW, halfW, s);
            case 8 -> buildVisualsTab(cx, cy, fullW, halfW, s);
            case 9 -> buildBoosterTab(cx, cy, halfW);
        }
    }

    private void buildCombatTab(int cx, int cy, int fullW, int halfW, BotSettings s) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal(s.enabled ? "§cSTOP BOT" : "§aSTART BOT"),
                b -> {
                    CombatManager.toggle();
                    this.init();
                }).dimensions(cx, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Mode: §d" + s.combatMode.displayName),
                b -> {
                    s.cycleCombatMode();
                    this.init();
                }).dimensions(cx + halfW + 6, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Method: §e" + s.method.displayName),
                b -> {
                    s.cycleMethod();
                    this.init();
                }).dimensions(cx, cy + 24, fullW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Target: §b" + s.targetMode.displayName),
                b -> {
                    s.cycleTargetMode();
                    this.init();
                }).dimensions(cx, cy + 48, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Lock: " + boolTxt(s.targetLock)),
                b -> {
                    s.targetLock = !s.targetLock;
                    this.init();
                }).dimensions(cx + halfW + 6, cy + 48, halfW, 20).build());
    }

    private void buildLaunchTab(int cx, int cy, int fullW, int halfW, BotSettings s) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Launch: §d" + CombatManager.launchMode.displayName),
                b -> {
                    CombatManager.cycleLaunchMode();
                    this.init();
                }).dimensions(cx, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Pearl Track: " + boolTxt(CombatManager.projectileTracking)),
                b -> {
                    CombatManager.projectileTracking = !CombatManager.projectileTracking;
                    this.init();
                }).dimensions(cx + halfW + 6, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Pearl Delay: §e" + s.pearlDelayTicks + "t"),
                b -> {
                    s.pearlDelayTicks = (s.pearlDelayTicks % 6) + 1;
                    this.init();
                }).dimensions(cx, cy + 24, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Flight Height: §e" + s.flightHeight),
                b -> {
                    s.flightHeight += 5;
                    if (s.flightHeight > 40) s.flightHeight = 10;
                    this.init();
                }).dimensions(cx + halfW + 6, cy + 24, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Use Pearl: " + boolTxt(s.usePearl)),
                b -> {
                    s.usePearl = !s.usePearl;
                    this.init();
                }).dimensions(cx, cy + 48, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Use Wind: " + boolTxt(s.useWindCharge)),
                b -> {
                    s.useWindCharge = !s.useWindCharge;
                    this.init();
                }).dimensions(cx + halfW + 6, cy + 48, halfW, 20).build());
    }

    private void buildSpearTab(int cx, int cy, int fullW, int halfW, BotSettings s) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Use Spear: " + boolTxt(s.useSpear)),
                b -> {
                    s.useSpear = !s.useSpear;
                    this.init();
                }).dimensions(cx, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Multi-Spear: " + boolTxt(s.multiSpear)),
                b -> {
                    s.multiSpear = !s.multiSpear;
                    this.init();
                }).dimensions(cx + halfW + 6, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Spear Dist: §e" + s.spearDistance + "m"),
                b -> {
                    s.spearDistance += 2;
                    if (s.spearDistance > 20) s.spearDistance = 4;
                    this.init();
                }).dimensions(cx, cy + 24, fullW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("V2 Lunge Hold: §e" + s.spearV2LungeTicks + "t"),
                b -> {
                    s.spearV2LungeTicks = (s.spearV2LungeTicks % 4) + 1;
                    this.init();
                }).dimensions(cx, cy + 48, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("V2 Slot 1 Swap: §e" + s.spearV2SwapDelay + "t"),
                b -> {
                    s.spearV2SwapDelay = (s.spearV2SwapDelay % 3) + 1;
                    this.init();
                }).dimensions(cx + halfW + 6, cy + 48, halfW, 20).build());
    }

    private void buildTargetsTab(int cx, int cy, int fullW, int halfW, BotSettings s) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Target: §b" + s.targetMode.displayName),
                b -> {
                    s.cycleTargetMode();
                    this.init();
                }).dimensions(cx, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Range: §e" + s.detectionRange + "m"),
                b -> {
                    s.detectionRange += 8;
                    if (s.detectionRange > 80) s.detectionRange = 16;
                    this.init();
                }).dimensions(cx + halfW + 6, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Target Lock: " + boolTxt(s.targetLock)),
                b -> {
                    s.targetLock = !s.targetLock;
                    this.init();
                }).dimensions(cx, cy + 24, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Auto Recover: " + boolTxt(s.autoRecover)),
                b -> {
                    s.autoRecover = !s.autoRecover;
                    this.init();
                }).dimensions(cx + halfW + 6, cy + 24, halfW, 20).build());
    }

    private void buildPredictionTab(int cx, int cy, int fullW, int halfW, BotSettings s) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Move Predict: " + boolTxt(CombatManager.adaptivePrediction)),
                b -> {
                    CombatManager.adaptivePrediction = !CombatManager.adaptivePrediction;
                    this.init();
                }).dimensions(cx, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Pearl Track: " + boolTxt(CombatManager.projectileTracking)),
                b -> {
                    CombatManager.projectileTracking = !CombatManager.projectileTracking;
                    this.init();
                }).dimensions(cx + halfW + 6, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Momentum Ctrl: " + boolTxt(CombatManager.momentumControl)),
                b -> {
                    CombatManager.momentumControl = !CombatManager.momentumControl;
                    this.init();
                }).dimensions(cx, cy + 24, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Height Calc: " + boolTxt(CombatManager.heightAdvantage)),
                b -> {
                    CombatManager.heightAdvantage = !CombatManager.heightAdvantage;
                    this.init();
                }).dimensions(cx + halfW + 6, cy + 24, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("§dEnable All Prediction"),
                b -> {
                    CombatManager.adaptivePrediction = true;
                    CombatManager.projectileTracking = true;
                    CombatManager.momentumControl = true;
                    CombatManager.heightAdvantage = true;
                    this.init();
                }).dimensions(cx, cy + 48, fullW, 20).build());
    }

    private void buildChainTab(int cx, int cy, int fullW, int halfW, BotSettings s) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Auto Chain: " + boolTxt(s.autoChain)),
                b -> {
                    s.autoChain = !s.autoChain;
                    this.init();
                }).dimensions(cx, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Burst Height: §e" + s.burstHeight),
                b -> {
                    s.burstHeight += 2;
                    if (s.burstHeight > 16) s.burstHeight = 4;
                    this.init();
                }).dimensions(cx + halfW + 6, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Repeat Delay: §e" + s.repeatDelay + "ms"),
                b -> {
                    s.repeatDelay += 50;
                    if (s.repeatDelay > 400) s.repeatDelay = 0;
                    this.init();
                }).dimensions(cx, cy + 24, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Firework Delay: §e" + s.fireworkDelay + "ms"),
                b -> {
                    s.fireworkDelay += 100;
                    if (s.fireworkDelay > 1000) s.fireworkDelay = 200;
                    this.init();
                }).dimensions(cx + halfW + 6, cy + 24, halfW, 20).build());
    }

    private void buildSettingsTab(int cx, int cy, int fullW, int halfW, BotSettings s) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Glide Dist: §e" + s.glideDistance + "m"),
                b -> {
                    s.glideDistance += 2;
                    if (s.glideDistance > 16) s.glideDistance = 2;
                    this.init();
                }).dimensions(cx, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Glide Pitch: §e" + s.glidePitch + "°"),
                b -> {
                    s.glidePitch += 5;
                    if (s.glidePitch > 45) s.glidePitch = 5;
                    this.init();
                }).dimensions(cx + halfW + 6, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Flight Height: §e" + s.flightHeight),
                b -> {
                    s.flightHeight += 5;
                    if (s.flightHeight > 40) s.flightHeight = 10;
                    this.init();
                }).dimensions(cx, cy + 24, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("§cReset Counters"),
                b -> resetStats(s)).dimensions(cx + halfW + 6, cy + 24, halfW, 20).build());
    }

    private void buildPracticeTab(int cx, int cy, int fullW, int halfW, BotSettings s) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("§dSpawn Practice Bot"),
                b -> {
                    if (this.client != null && this.client.player != null) {
                        this.client.player.networkHandler.sendChatCommand("spawn practice bot");
                    }
                }).dimensions(cx, cy, fullW, 22).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("§cRemove Practice Bot"),
                b -> {
                    if (this.client != null && this.client.player != null) {
                        this.client.player.networkHandler.sendChatCommand("remove practice bot");
                    }
                }).dimensions(cx, cy + 28, fullW, 22).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("§7Reset All Stats"),
                b -> resetStats(s)).dimensions(cx, cy + 56, fullW, 20).build());
    }

    private void buildVisualsTab(int cx, int cy, int fullW, int halfW, BotSettings s) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("GUI Animation: " + boolTxt(s.guiAnimation)),
                b -> {
                    s.guiAnimation = !s.guiAnimation;
                    this.init();
                }).dimensions(cx, cy, halfW, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("GUI Particles: " + boolTxt(s.guiParticles)),
                b -> {
                    s.guiParticles = !s.guiParticles;
                    this.init();
                }).dimensions(cx + halfW + 6, cy, halfW, 20).build());
    }

    private void buildBoosterTab(int cx, int cy, int halfW) {
        int rx = cx + halfW + 6;

        keyButton(cx, cy, halfW, 1, "SpearBoost", SpearBooster.keyName());
        button(rx, cy, halfW, "Spear Click: §e" + (SpearBooster.leftClick ? "LEFT" : "RIGHT"),
                () -> SpearBooster.leftClick = !SpearBooster.leftClick);

        button(cx, cy + 22, halfW, "Spear Back: §e" + SpearBooster.holdTicks + "t",
                () -> SpearBooster.holdTicks = (SpearBooster.holdTicks % 4) + 1);
        keyButton(rx, cy + 22, halfW, 2, "PearlAssist", PvpAssist.keyName(PvpAssist.pearlKey));

        button(cx, cy + 44, halfW, "Stun Slam: " + boolTxt(PvpAssist.stunSlam),
                () -> PvpAssist.stunSlam = !PvpAssist.stunSlam);
        keyButton(rx, cy + 44, halfW, 3, "Stun Key", PvpAssist.keyName(PvpAssist.stunKey));

        button(cx, cy + 66, halfW, "Swap Mace: " + boolTxt(PvpAssist.swapMace),
                () -> PvpAssist.swapMace = !PvpAssist.swapMace);
        keyButton(rx, cy + 66, halfW, 4, "Swap Key", PvpAssist.keyName(PvpAssist.swapKey));

        button(cx, cy + 88, halfW, "Pearl Gap: §e" + PvpAssist.pearlGap + "t",
                () -> PvpAssist.pearlGap = (PvpAssist.pearlGap % 4) + 1);
        button(rx, cy + 88, halfW, "Swap Return: " + boolTxt(PvpAssist.swapReturn),
                () -> PvpAssist.swapReturn = !PvpAssist.swapReturn);
    }

    private void button(int x, int y, int w, String label, Runnable action) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
            action.run();
            this.init();
        }).dimensions(x, y, w, 20).build());
    }

    private void keyButton(int x, int y, int w, int id, String name, String key) {
        String shown = listening == id ? "§ePress..." : "§d" + key;
        button(x, y, w, name + ": [" + shown + "§f]", () -> listening = id);
    }

    private void bind(InputUtil.Key key) {
        switch (listening) {
            case 1 -> SpearBooster.boostKey = key;
            case 2 -> PvpAssist.pearlKey = key;
            case 3 -> PvpAssist.stunKey = key;
            case 4 -> PvpAssist.swapKey = key;
        }
        listening = 0;
        this.init();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (listening != 0) {
            bind(input.key() == GLFW.GLFW_KEY_ESCAPE
                    ? null
                    : InputUtil.Type.KEYSYM.createFromCode(input.key()));
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        // Middle and side buttons can be bound; left/right still work the menu
        if (listening != 0 && click.button() >= 2) {
            bind(InputUtil.Type.MOUSE.createFromCode(click.button()));
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    private void resetStats(BotSettings s) {
        s.smashCount = 0;
        s.chainCount = 0;
        s.launchCount = 0;
        CombatManager.confirmedTeleports = 0;
        CombatManager.lungeAttempts = 0;
        CombatManager.heightRelaunches = 0;
        CombatManager.failedCombinations = 0;
    }

    private String boolTxt(boolean val) {
        return val ? "§aON" : "§cOFF";
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        BotSettings s = MaceBotClient.SETTINGS;
        double t = (System.currentTimeMillis() - openTime) / 1000.0;

        context.fill(0, 0, this.width, this.height, 0x88080212);
        context.fill(winX, winY, winX + WIN_W, winY + WIN_H, 0xEE140826);

        int pulse = s.guiAnimation ? (int) (150 + 85 * Math.sin(t * 3.0)) : 200;
        int borderColor = (0xFF << 24) | (pulse << 16) | (0x28 << 8) | 0xFF;
        context.fill(winX, winY, winX + WIN_W, winY + 2, borderColor);
        context.fill(winX, winY + WIN_H - 2, winX + WIN_W, winY + WIN_H, borderColor);
        context.fill(winX, winY, winX + 2, winY + WIN_H, borderColor);
        context.fill(winX + WIN_W - 2, winY, winX + WIN_W, winY + WIN_H, borderColor);

        context.fill(winX + 2, winY + 2, winX + WIN_W - 2, winY + 22, 0xFF230D44);
        context.drawTextWithShadow(this.textRenderer, "§d§lMACEPVP BOT", winX + 10, winY + 8, 0xFFFFFFFF);
        context.drawTextWithShadow(this.textRenderer, "§7PREMIUM | V4.5", winX + WIN_W - 88, winY + 8, 0xFFCCCCCC);

        if (s.guiParticles) {
            for (float[] pt : particles) {
                if (s.guiAnimation) {
                    pt[0] += pt[2];
                    pt[1] += pt[3];
                    if (pt[1] < 24) {
                        pt[1] = WIN_H - 20;
                        pt[0] = rng.nextFloat() * WIN_W;
                    }
                    if (pt[0] < 4) pt[0] = WIN_W - 4;
                    if (pt[0] > WIN_W - 4) pt[0] = 4;
                }
                int px = winX + (int) pt[0];
                int py = winY + (int) pt[1];
                int sz = (int) pt[4];
                context.fill(px, py, px + sz, py + sz, 0x44C77DFF);
            }
        }

        super.render(context, mouseX, mouseY, delta);

        int infoX = winX + 12;
        int infoY = winY + 144;
        switch (currentTab) {
            case 0 -> {
                String line1;
                String line2;
                switch (s.method) {
                    case SPEAR -> {
                        line1 = "§7Pro Spear: §fPearl+Wind up -> Lunge III -> Mace smash.";
                        line2 = "§7Uses Elytra glide between lunges to hold height.";
                    }
                    case SPEAR_V2 -> {
                        line1 = "§7Spear Mace v2: §fWind Charge DOWN + Spear lunge";
                        line2 = "§7with Slot 1 reset -> predicted Mace smash.";
                    }
                    case PEARL -> {
                        line1 = "§7Pearl Mace: §fPearl+Wind up -> Mace dive & smash.";
                        line2 = "§7No Elytra or Spear; re-launches if target is higher.";
                    }
                    case GLIDE -> {
                        line1 = "§7Glide Elytra: §fPearl+Wind up -> glide -> Mace smash.";
                        line2 = "§7Auto-swaps Chestplate before hit; no fireworks.";
                    }
                    default -> {
                        line1 = "§7Classic: §fRockets climb -> Mace dive & Wind Burst.";
                        line2 = "§7Re-climbs with rockets whenever target goes higher.";
                    }
                }
                context.drawTextWithShadow(this.textRenderer, line1, infoX, infoY, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, line2, infoX, infoY + 11, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, "§71 Mace|2 Spear|3 Pearl|4 Wind|5 Elytra|6 Chest", infoX, infoY + 24, 0xFFAAAAAA);
            }
            case 2 -> {
                context.drawTextWithShadow(this.textRenderer, "§dSpear Mace v2 Tip:", infoX, infoY, 0xFFDDA0DD);
                context.drawTextWithShadow(this.textRenderer, "§7Mace in Slot 1 & Spear in Slot 2.", infoX, infoY + 11, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, "§7Keep Wind Charges on hotbar.", infoX, infoY + 22, 0xFFCCCCCC);
            }
            case 8 -> {
                int sy = winY + 94;
                context.drawTextWithShadow(this.textRenderer, "§dLive Combat Counters:", infoX, sy, 0xFFFFFFFF);
                context.drawTextWithShadow(this.textRenderer, "§7Smash Attempts: §e" + s.smashCount, infoX, sy + 13, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, "§7Burst Detections: §e" + s.chainCount, infoX + 160, sy + 13, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, "§7Launches: §e" + s.launchCount, infoX, sy + 25, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, "§7TP Detections: §e" + CombatManager.confirmedTeleports, infoX + 160, sy + 25, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, "§7Lunge Attempts: §e" + CombatManager.lungeAttempts, infoX, sy + 37, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, "§7Height Re-launches: §e" + CombatManager.heightRelaunches, infoX + 160, sy + 37, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, "§7Failed Combos: §c" + CombatManager.failedCombinations, infoX, sy + 49, 0xFFCCCCCC);
            }
            case 9 -> {
                context.drawTextWithShadow(this.textRenderer, "§7SpearBoost: §e" + SpearBooster.status, infoX, winY + 182, 0xFFCCCCCC);
                context.drawTextWithShadow(this.textRenderer, "§7Assist: §e" + PvpAssist.status, infoX, winY + 194, 0xFFCCCCCC);
            }
            default -> {
                context.drawTextWithShadow(this.textRenderer, "§7Keys: §dRSHIFT §7Menu | §dR §7Toggle | §dX §7Stop", infoX, infoY + 12, 0xFFAAAAAA);
            }
        }

        context.fill(winX + 2, winY + WIN_H - 20, winX + WIN_W - 2, winY + WIN_H - 2, 0xFF1D0A38);
        context.drawTextWithShadow(
                this.textRenderer,
                "§d" + s.method.displayName + " §7| §f" + s.status,
                winX + 10,
                winY + WIN_H - 14,
                0xFFFFFFFF
        );
    }
}
