package dev.macebot;

public class BotSettings {

    public enum Method {
        SPEAR("Pro Spear"),
        SPEAR_V2("Spear Mace v2"),
        PEARL("Pearl Mace"),
        GLIDE("Glide Elytra"),
        ELYTRA("Classic Firework");

        public final String displayName;

        Method(String displayName) {
            this.displayName = displayName;
        }
    }

    public enum TargetMode {
        MOBS("Mobs Only"),
        PLAYERS("Players Only"),
        BOTH("Players + Mobs");

        public final String displayName;

        TargetMode(String displayName) {
            this.displayName = displayName;
        }
    }

    public enum CombatMode {
        AGGRESSIVE("Aggressive"),
        HIGH_DAMAGE("High Damage");

        public final String displayName;

        CombatMode(String displayName) {
            this.displayName = displayName;
        }
    }

    public Method method = Method.GLIDE;
    public TargetMode targetMode = TargetMode.MOBS;
    public CombatMode combatMode = CombatMode.AGGRESSIVE;

    public boolean enabled = false;
    public int detectionRange = 48;
    public int flightHeight = 15;
    public int burstHeight = 8;
    public int fireworkDelay = 500;
    public int repeatDelay = 0;

    public int spearDistance = 8;
    public int pearlDelayTicks = 2;
    public int glideDistance = 4;
    public int glidePitch = 15;

    // Spear Mace v2 timing
    public int spearV2LungeTicks = 1;
    public int spearV2SwapDelay = 1;

    public boolean usePearl = true;
    public boolean useWindCharge = true;
    public boolean useSpear = true;
    public boolean multiSpear = true;
    public boolean autoChain = true;
    public boolean autoRecover = true;
    public boolean targetLock = true;
    public boolean guiAnimation = true;
    public boolean guiParticles = true;

    public int smashCount = 0;
    public int chainCount = 0;
    public int launchCount = 0;
    public String status = "READY";

    public boolean usesPearl() {
        return method == Method.SPEAR || method == Method.SPEAR_V2 || method == Method.PEARL || method == Method.GLIDE;
    }

    public boolean usesElytra() {
        return method == Method.GLIDE || method == Method.ELYTRA || method == Method.SPEAR;
    }

    public boolean usesSpear() {
        return method == Method.SPEAR || method == Method.SPEAR_V2;
    }

    public boolean usesFireworks() {
        return method == Method.ELYTRA;
    }

    public boolean usesWindDown() {
        return method == Method.SPEAR_V2;
    }

    public void cycleMethod() {
        Method[] values = Method.values();
        method = values[(method.ordinal() + 1) % values.length];
    }

    public void cycleTargetMode() {
        TargetMode[] values = TargetMode.values();
        targetMode = values[(targetMode.ordinal() + 1) % values.length];
    }

    public void cycleCombatMode() {
        CombatMode[] values = CombatMode.values();
        combatMode = values[(combatMode.ordinal() + 1) % values.length];
    }
}
