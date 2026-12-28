package dev.macebot;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

public class MaceMenuScreen extends Screen {

    private static final int WIN_W = 330;
    private static final int WIN_H = 230;
    private static final String[] TABS = {
            "Combat", "Launch", "Spear", "Targets", "Prediction",
            "Chain", "Settings", "Practice", "Visuals", "Booster", "Aim"
    };

    private int currentTab = 0;
    private int winX, winY;
    private final long openTime = System.currentTimeMillis();
    // 1 SpearBoost, 2 Pearl, 3 Stun, 4 Swap, 5 Auto Mace, 6 Aimbot
    private int listening = 0;
    private final float[][] particles = new float[24][5];
    private final Random rng = new Random();

    public MaceMenuScreen() {
        super(Text.literal("MACEPVP BOT"));
        SpearBooster.init();
        PvpAssist.init();
        for (float[] pt : particles) {
            pt[0] = rng.nextFloat() * WIN_W;
            pt[1] = rng.nextFloat() * WIN_H;
            pt[2] = (rng.nextFloat() - 0.5F) * 0.45F;
            pt[3] = -0.15F - rng.nextFloat() * 0.45F;
            pt[4] = 1.0F + rng.nextFloat() * 1.5F;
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
        winX = (this.width - WIN_W) / 2;
        winY = (this.height - WIN_H) / 2;

        for (int i = 0; i < TABS.length; i++) {
            int idx = i;
            boolean top = i < 5;
            int w = top ? 60 : 49;
            int x = winX + 8 + (top ? i : i - 5) * (w + 3);
            int y = winY + (top ? 26 : 44);
            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal((i == currentTab ? "§d" : "§7") + TABS[i]), b -> {
                        currentTab = idx;
                        listening = 0;
                        this.init();
                    }).dimensions(x, y, w, 16).build());
        }

        BotSettings s = MaceBotClient.SETTINGS;
        switch (currentTab) {
            case 0 -> {
                half(0, 0, s.enabled ? "§cSTOP BOT" : "§aSTART BOT", CombatManager::toggle);
                half(1, 0, "Mode: §d" + s.combatMode.displayName, s::cycleCombatMode);
                full(1, "Method: §e" + s.method.displayName, s::cycleMethod);
                half(0, 2, "Target: §b" + s.targetMode.displayName, s::cycleTargetMode);
                half(1, 2, "Lock: " + on(s.targetLock), () -> s.targetLock = !s.targetLock);
            }
            case 1 -> {
                half(0, 0, "Launch: §d" + CombatManager.launchMode.displayName, CombatManager::cycleLaunchMode);
                half(1, 0, "Pearl Track: " + on(CombatManager.projectileTracking),
                        () -> CombatManager.projectileTracking = !CombatManager.projectileTracking);
                half(0, 1, "Pearl Delay: §e" + s.pearlDelayTicks + "t",
                        () -> s.pearlDelayTicks = (s.pearlDelayTicks % 6) + 1);
                half(1, 1, "Flight Height: §e" + s.flightHeight,
                        () -> s.flightHeight = s.flightHeight >= 40 ? 10 : s.flightHeight + 5);
                half(0, 2, "Use Pearl: " + on(s.usePearl), () -> s.usePearl = !s.usePearl);
                half(1, 2, "Use Wind: " + on(s.useWindCharge), () -> s.useWindCharge = !s.useWindCharge);
            }
            case 2 -> {
                half(0, 0, "Use Spear: " + on(s.useSpear), () -> s.useSpear = !s.useSpear);
                half(1, 0, "Multi-Spear: " + on(s.multiSpear), () -> s.multiSpear = !s.multiSpear);
                full(1, "Spear Dist: §e" + s.spearDistance + "m",
                        () -> s.spearDistance = s.spearDistance >= 20 ? 4 : s.spearDistance + 2);
                half(0, 2, "V2 Lunge Hold: §e" + s.spearV2LungeTicks + "t",
                        () -> s.spearV2LungeTicks = (s.spearV2LungeTicks % 4) + 1);
                half(1, 2, "V2 Slot 1 Swap: §e" + s.spearV2SwapDelay + "t",
                        () -> s.spearV2SwapDelay = (s.spearV2SwapDelay % 3) + 1);
            }
            case 3 -> {
                half(0, 0, "Target: §b" + s.targetMode.displayName, s::cycleTargetMode);
                half(1, 0, "Range: §e" + s.detectionRange + "m",
                        () -> s.detectionRange = s.detectionRange >= 80 ? 16 : s.detectionRange + 8);
                half(0, 1, "Target Lock: " + on(s.targetLock), () -> s.targetLock = !s.targetLock);
                half(1, 1, "Auto Recover: " + on(s.autoRecover), () -> s.autoRecover = !s.autoRecover);
            }
            case 4 -> {
                half(0, 0, "Move Predict: " + on(CombatManager.adaptivePrediction),
                        () -> CombatManager.adaptivePrediction = !CombatManager.adaptivePrediction);
                half(1, 0, "Pearl Track: " + on(CombatManager.projectileTracking),
                        () -> CombatManager.projectileTracking = !CombatManager.projectileTracking);
                half(0, 1, "Momentum Ctrl: " + on(CombatManager.momentumControl),
                        () -> CombatManager.momentumControl = !CombatManager.momentumControl);
                half(1, 1, "Height Calc: " + on(CombatManager.heightAdvantage),
                        () -> CombatManager.heightAdvantage = !CombatManager.heightAdvantage);
                full(2, "§dEnable All Prediction", () -> {
                    CombatManager.adaptivePrediction = true;
                    CombatManager.projectileTracking = true;
                    CombatManager.momentumControl = true;
                    CombatManager.heightAdvantage = true;
                });
            }
            case 5 -> {
                half(0, 0, "Auto Chain: " + on(s.autoChain), () -> s.autoChain = !s.autoChain);
                half(1, 0, "Burst Height: §e" + s.burstHeight,
                        () -> s.burstHeight = s.burstHeight >= 16 ? 4 : s.burstHeight + 2);
                half(0, 1, "Repeat Delay: §e" + s.repeatDelay + "ms",
                        () -> s.repeatDelay = s.repeatDelay >= 400 ? 0 : s.repeatDelay + 50);
                half(1, 1, "Firework Delay: §e" + s.fireworkDelay + "ms",
                        () -> s.fireworkDelay = s.fireworkDelay >= 1000 ? 200 : s.fireworkDelay + 100);
            }
            case 6 -> {
                half(0, 0, "Glide Dist: §e" + s.glideDistance + "m",
                        () -> s.glideDistance = s.glideDistance >= 16 ? 2 : s.glideDistance + 2);
                half(1, 0, "Glide Pitch: §e" + s.glidePitch + "°",
                        () -> s.glidePitch = s.glidePitch >= 45 ? 5 : s.glidePitch + 5);
                half(0, 1, "Flight Height: §e" + s.flightHeight,
                        () -> s.flightHeight = s.flightHeight >= 40 ? 10 : s.flightHeight + 5);
                half(1, 1, "§cReset Counters", () -> resetStats(s));
            }
            case 7 -> {
                full(0, "§dSpawn Practice Bot", () -> command("spawn practice bot"));
                full(1, "§cRemove Practice Bot", () -> command("remove practice bot"));
                full(2, "§7Reset All Stats", () -> resetStats(s));
            }
            case 8 -> {
                half(0, 0, "GUI Animation: " + on(s.guiAnimation), () -> s.guiAnimation = !s.guiAnimation);
                half(1, 0, "GUI Particles: " + on(s.guiParticles), () -> s.guiParticles = !s.guiParticles);
            }
            case 9 -> {
                key(0, 0, 1, "SpearBoost", SpearBooster.keyName());
                half(1, 0, "Spear Click: §e" + (SpearBooster.leftClick ? "LEFT" : "RIGHT"),
                        () -> SpearBooster.leftClick = !SpearBooster.leftClick);
                half(0, 1, "Spear Back: §e" + SpearBooster.holdTicks + "t",
                        () -> SpearBooster.holdTicks = (SpearBooster.holdTicks % 4) + 1);
                key(1, 1, 2, "PearlAssist", PvpAssist.keyName(PvpAssist.pearlKey));
                half(0, 2, "Stun Slam: " + on(PvpAssist.stunSlam), () -> PvpAssist.stunSlam = !PvpAssist.stunSlam);
                key(1, 2, 3, "Stun Key", PvpAssist.keyName(PvpAssist.stunKey));
                half(0, 3, "Swap Mace: " + on(PvpAssist.swapMace), () -> PvpAssist.swapMace = !PvpAssist.swapMace);
                key(1, 3, 4, "Swap Key", PvpAssist.keyName(PvpAssist.swapKey));
                half(0, 4, "Pearl Gap: §e" + PvpAssist.pearlGap + "t",
                        () -> PvpAssist.pearlGap = (PvpAssist.pearlGap % 4) + 1);
                half(1, 4, "Swap Return: " + on(PvpAssist.swapReturn),
                        () -> PvpAssist.swapReturn = !PvpAssist.swapReturn);
            }
            case 10 -> {
                half(0, 0, "Auto Mace: " + on(PvpAssist.autoMace), () -> PvpAssist.autoMace = !PvpAssist.autoMace);
                key(1, 0, 5, "Auto Key", PvpAssist.keyName(PvpAssist.autoKey));
                full(1, "Auto Mode: §e" + (PvpAssist.autoAlways ? "ALWAYS" : "FALL"),
                        () -> PvpAssist.autoAlways = !PvpAssist.autoAlways);
                half(0, 2, "Aimbot: " + on(PvpAssist.aimbot), () -> PvpAssist.aimbot = !PvpAssist.aimbot);
                key(1, 2, 6, "Aim Key", PvpAssist.keyName(PvpAssist.aimKey));
                full(3, "Aim Range: §e" + s.detectionRange + "m",
                        () -> s.detectionRange = s.detectionRange >= 80 ? 16 : s.detectionRange + 8);
            }
        }
    }

    private void button(int x, int row, int w, String label, Runnable action) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
            action.run();
            this.init();
        }).dimensions(x, winY + 66 + row * 22, w, 20).build());
    }

    private void full(int row, String label, Runnable action) {
        button(winX + 12, row, WIN_W - 24, label, action);
    }

    private void half(int column, int row, String label, Runnable action) {
        button(winX + 12 + column * 156, row, 150, label, action);
    }

    private void key(int column, int row, int id, String name, String key) {
        String shown = listening == id ? "§ePress..." : "§d" + key;
        half(column, row, name + ": [" + shown + "§f]", () -> listening = id);
    }

    private void command(String command) {
        if (this.client != null && this.client.player != null) {
            this.client.player.networkHandler.sendChatCommand(command);
        }
    }

    private void bind(InputUtil.Key key) {
        switch (listening) {
            case 1 -> SpearBooster.boostKey = key;
            case 2 -> PvpAssist.pearlKey = key;
            case 3 -> PvpAssist.stunKey = key;
            case 4 -> PvpAssist.swapKey = key;
            case 5 -> PvpAssist.autoKey = key;
            case 6 -> PvpAssist.aimKey = key;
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

    private String on(boolean value) {
        return value ? "§aON" : "§cOFF";
    }

    private void text(DrawContext context, String value, int x, int y) {
        context.drawTextWithShadow(this.textRenderer, value, x, y, 0xFFCCCCCC);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        BotSettings s = MaceBotClient.SETTINGS;
        double t = (System.currentTimeMillis() - openTime) / 1000.0;

        context.fill(0, 0, this.width, this.height, 0x88080212);
        context.fill(winX, winY, winX + WIN_W, winY + WIN_H, 0xEE140826);

        int pulse = s.guiAnimation ? (int) (150 + 85 * Math.sin(t * 3.0)) : 200;
        int border = 0xFF0028FF | (pulse << 16);
        context.fill(winX, winY, winX + WIN_W, winY + 2, border);
        context.fill(winX, winY + WIN_H - 2, winX + WIN_W, winY + WIN_H, border);
        context.fill(winX, winY, winX + 2, winY + WIN_H, border);
        context.fill(winX + WIN_W - 2, winY, winX + WIN_W, winY + WIN_H, border);

        context.fill(winX + 2, winY + 2, winX + WIN_W - 2, winY + 22, 0xFF230D44);
        text(context, "§d§lMACEPVP BOT", winX + 10, winY + 8);
        text(context, "§7PREMIUM | V4.6", winX + WIN_W - 88, winY + 8);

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
                int size = (int) pt[4];
                context.fill(px, py, px + size, py + size, 0x44C77DFF);
            }
        }

        super.render(context, mouseX, mouseY, delta);

        int x = winX + 12;
        int y = winY + 144;
        switch (currentTab) {
            case 0 -> {
                String info = switch (s.method) {
                    case SPEAR -> "Pearl+Wind up, Lunge III, Mace smash.";
                    case SPEAR_V2 -> "Wind down, Spear lunge, Slot 1 reset, Mace.";
                    case PEARL -> "Pearl+Wind up, Mace dive and smash.";
                    case GLIDE -> "Pearl+Wind up, Elytra glide, Mace smash.";
                    case ELYTRA -> "Rockets climb, Mace dive, Wind Burst.";
                };
                text(context, "§7" + info, x, y);
                text(context, "§71 Mace|2 Spear|3 Pearl|4 Wind|5 Elytra|6 Chest", x, y + 14);
            }
            case 2 -> {
                text(context, "§dSpear Mace v2: §7Mace slot 1, Spear slot 2.", x, y);
                text(context, "§7Keep Wind Charges on hotbar.", x, y + 12);
            }
            case 8 -> {
                int sy = winY + 94;
                text(context, "§dLive Combat Counters:", x, sy);
                text(context, "§7Smash Attempts: §e" + s.smashCount, x, sy + 13);
                text(context, "§7Burst Detections: §e" + s.chainCount, x + 160, sy + 13);
                text(context, "§7Launches: §e" + s.launchCount, x, sy + 25);
                text(context, "§7TP Detections: §e" + CombatManager.confirmedTeleports, x + 160, sy + 25);
                text(context, "§7Lunge Attempts: §e" + CombatManager.lungeAttempts, x, sy + 37);
                text(context, "§7Height Re-launches: §e" + CombatManager.heightRelaunches, x + 160, sy + 37);
                text(context, "§7Failed Combos: §c" + CombatManager.failedCombinations, x, sy + 49);
            }
            case 9 -> {
                text(context, "§7SpearBoost: §e" + SpearBooster.status, x, winY + 182);
                text(context, "§7Assist: §e" + PvpAssist.status, x, winY + 194);
            }
            case 10 -> {
                text(context, "§7Aim works after Wind Charge down or Pearl+Wind up.", x, winY + 164);
                text(context, "§7Assist: §e" + PvpAssist.status, x, winY + 178);
            }
            default -> text(context, "§7Keys: §dRSHIFT §7Menu | §dR §7Toggle | §dX §7Stop", x, y + 12);
        }

        context.fill(winX + 2, winY + WIN_H - 20, winX + WIN_W - 2, winY + WIN_H - 2, 0xFF1D0A38);
        text(context, "§d" + s.method.displayName + " §7| §f" + s.status, winX + 10, winY + WIN_H - 14);
    }
}
