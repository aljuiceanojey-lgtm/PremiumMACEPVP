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

    public enum Method {
        ELYTRA,
        SPEAR
    }

    public TargetMode targetMode = TargetMode.MOBS;

    public CombatMode combatMode =
        CombatMode.AGGRESSIVE;

    public Method method = Method.SPEAR;

    public boolean enabled = false;

    public boolean fireworkBoost = true;
    public boolean autoChestplate = true;
    public boolean autoMace = true;
    public boolean autoRepeat = true;
    public boolean windBurstChain = true;
    public boolean targetLock = true;

    public boolean smartAim = true;
    public boolean prediction = true;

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

    public int smashCount = 0;

    public int chainCount = 0;

    public int launchCount = 0;

    public String status = "READY";

    public void cycleTarget() {

        targetMode = switch (targetMode) {

            case MOBS -> TargetMode.PLAYERS;

            case PLAYERS -> TargetMode.BOTH;

            case BOTH -> TargetMode.MOBS;
        };
    }

    public void cycleMethod() {

        method = method == Method.SPEAR

            ? Method.ELYTRA

            : Method.SPEAR;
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

        detectionRange = nextValue(

            new int[] {

                8, 16, 24, 32, 40,
                48, 56, 64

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

    public void cycleBurstHeight() {

        burstHeight = nextValue(

            new int[] {

                4, 5, 6, 7, 8,
                9, 10, 12, 15

            },

            burstHeight
        );
    }

    public void cycleDelay() {

        fireworkDelay = nextValue(

            new int[] {

                250, 500, 750,
                1000, 1500, 2000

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

    public void cycleSpearDistance() {

        spearDistance = nextValue(

            new int[] {

                4, 5, 6, 7,
                8, 10, 12, 15

            },

            spearDistance
        );
    }

    public void cyclePearlDelay() {

        pearlDelayTicks = nextValue(

            new int[] {

                1, 2, 3, 4, 5, 6

            },

            pearlDelayTicks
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
