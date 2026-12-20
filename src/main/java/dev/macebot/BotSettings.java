package dev.macebot;

public class BotSettings {

    public enum TargetMode {
        PLAYERS,
        MOBS,
        BOTH
    }

    public enum CombatMode {
        AGGRESSIVE,
        HIGH_DAMAGE
    }

    public TargetMode targetMode = TargetMode.MOBS;

    public CombatMode combatMode =
        CombatMode.AGGRESSIVE;

    public boolean enabled = false;

    public boolean fireworkBoost = true;
    public boolean autoChestplate = true;
    public boolean autoMace = true;
    public boolean autoRepeat = true;
    public boolean windBurstChain = true;
    public boolean targetLock = true;

    public boolean particles = true;
    public boolean animation = true;

    public int detectionRange = 32;
    public int flightHeight = 12;

    public int fireworkDelay = 500;
    public int repeatDelay = 0;

    public int burstHeight = 4;

    public int smashCount = 0;
    public int chainCount = 0;

    public String status = "READY";

    public void cycleTarget() {

        targetMode = switch (targetMode) {

            case PLAYERS -> TargetMode.MOBS;
            case MOBS -> TargetMode.BOTH;
            case BOTH -> TargetMode.PLAYERS;
        };
    }

    public void cycleCombatMode() {

        if (combatMode == CombatMode.AGGRESSIVE) {

            combatMode = CombatMode.HIGH_DAMAGE;

            flightHeight = 25;
            fireworkDelay = 1000;

        } else {

            combatMode = CombatMode.AGGRESSIVE;

            flightHeight = 12;
            fireworkDelay = 500;
        }
    }

    public void cycleRange() {

        detectionRange = nextValue(

            new int[] {
                8, 16, 24, 32, 40, 48, 56, 64
            },

            detectionRange
        );
    }

    public void cycleHeight() {

        flightHeight = nextValue(

            new int[] {
                5, 8, 10, 12, 15,
                20, 25, 30, 35, 40
            },

            flightHeight
        );
    }

    public void cycleDelay() {

        fireworkDelay = nextValue(

            new int[] {
                250, 500, 750, 1000,
                1250, 1500, 2000, 3000
            },

            fireworkDelay
        );
    }

    public void cycleRepeatDelay() {

        repeatDelay = nextValue(

            new int[] {
                0, 50, 100, 150,
                250, 500, 750, 1000
            },

            repeatDelay
        );
    }

    public void cycleBurstHeight() {

        burstHeight = nextValue(

            new int[] {
                2, 3, 4, 5, 6,
                7, 8, 10, 12
            },

            burstHeight
        );
    }

    private int nextValue(
        int[] values,
        int current
    ) {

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
