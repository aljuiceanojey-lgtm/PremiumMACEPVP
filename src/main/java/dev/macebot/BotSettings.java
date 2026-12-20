package dev.macebot;

public class BotSettings {

    public enum Method {
        SPEAR,
        PEARL,
        GLIDE,
        ELYTRA
    }

    public enum TargetMode {
        MOBS,
        PLAYERS,
        BOTH
    }

    public enum CombatMode {
        AGGRESSIVE,
        HIGH_DAMAGE
    }

    public Method method = Method.GLIDE;

    public TargetMode targetMode =
        TargetMode.MOBS;

    public CombatMode combatMode =
        CombatMode.AGGRESSIVE;

    public boolean enabled = false;

    public boolean smartAim = true;
    public boolean prediction = true;

    public boolean autoMace = true;
    public boolean autoChestplate = true;

    public boolean fireworkBoost = true;

    public boolean windBurstChain = true;
    public boolean autoRepeat = true;
    public boolean targetLock = true;

    public boolean autoPearl = true;
    public boolean autoWindCharge = true;
    public boolean autoSpear = true;

    public boolean smartElytra = true;

    public boolean animation = true;
    public boolean particles = true;

    public int detectionRange = 48;

    public int flightHeight = 15;
    public int burstHeight = 8;

    public int fireworkDelay = 500;
    public int repeatDelay = 0;

    public int spearDistance = 8;

    public int pearlDelayTicks = 2;

    public int glideDistance = 4;
    public int glidePitch = 15;

    public int smashCount = 0;
    public int chainCount = 0;
    public int launchCount = 0;

    public String status = "READY";

    public boolean usesPearl() {

        return method != Method.ELYTRA;
    }

    public boolean usesElytra() {

        return method != Method.PEARL;
    }

    public boolean usesSpear() {

        return method == Method.SPEAR;
    }

    public boolean usesFireworks() {

        return method == Method.ELYTRA;
    }

    public void cycleMethod() {

        method = switch (method) {

            case SPEAR -> Method.PEARL;
            case PEARL -> Method.GLIDE;
            case GLIDE -> Method.ELYTRA;
            case ELYTRA -> Method.SPEAR;
        };
    }

    public void cycleTarget() {

        targetMode = switch (targetMode) {

            case MOBS -> TargetMode.PLAYERS;
            case PLAYERS -> TargetMode.BOTH;
            case BOTH -> TargetMode.MOBS;
        };
    }

    public void cycleCombatMode() {

        if (combatMode == CombatMode.AGGRESSIVE) {

            combatMode = CombatMode.HIGH_DAMAGE;

            flightHeight = 25;
            burstHeight = 10;

        } else {

            combatMode = CombatMode.AGGRESSIVE;

            flightHeight = 15;
            burstHeight = 8;
        }
    }

    public void cycleRange() {

        detectionRange = next(

            new int[] {
                8, 16, 24, 32,
                40, 48, 56, 64
            },

            detectionRange
        );
    }

    public void cycleHeight() {

        flightHeight = next(

            new int[] {
                5, 8, 10, 12, 15,
                20, 25, 30, 35, 40
            },

            flightHeight
        );
    }

    public void cycleBurstHeight() {

        burstHeight = next(

            new int[] {
                3, 4, 5, 6, 7,
                8, 10, 12, 15
            },

            burstHeight
        );
    }

    public void cycleDelay() {

        fireworkDelay = next(

            new int[] {
                250, 500, 750,
                1000, 1500, 2000
            },

            fireworkDelay
        );
    }

    public void cycleRepeatDelay() {

        repeatDelay = next(

            new int[] {
                0, 50, 100, 150,
                250, 500, 750, 1000
            },

            repeatDelay
        );
    }

    public void cycleSpearDistance() {

        spearDistance = next(

            new int[] {
                4, 5, 6, 7,
                8, 10, 12, 15
            },

            spearDistance
        );
    }

    public void cyclePearlDelay() {

        pearlDelayTicks = next(

            new int[] {
                1, 2, 3, 4, 5, 6
            },

            pearlDelayTicks
        );
    }

    public void cycleGlideDistance() {

        glideDistance = next(

            new int[] {
                2, 3, 4, 5,
                6, 8, 10, 12
            },

            glideDistance
        );
    }

    public void cycleGlidePitch() {

        glidePitch = next(

            new int[] {
                0, 5, 10, 15,
                20, 25, 30, 35
            },

            glidePitch
        );
    }

    private int next(int[] values, int current) {

        for (int i = 0; i < values.length; i++) {

            if (values[i] == current) {

                return values[
                    (i + 1) % values.length
                ];
            }
        }

        return values[0];
    }
}
