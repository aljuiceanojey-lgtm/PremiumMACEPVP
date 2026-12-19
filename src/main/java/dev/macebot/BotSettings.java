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

    public boolean particles = true;
    public boolean animation = true;

    public int detectionRange = 32;
    public int flightHeight = 12;
    public int fireworkDelay = 1000;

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

            fireworkDelay = 1500;

        } else {

            combatMode = CombatMode.AGGRESSIVE;

            flightHeight = 12;

            fireworkDelay = 1000;
        }
    }

    public void cycleRange() {

        detectionRange += 8;

        if (detectionRange > 64) {
            detectionRange = 8;
        }
    }

    public void cycleHeight() {

        flightHeight += 5;

        if (flightHeight > 40) {
            flightHeight = 10;
        }
    }

    public void cycleDelay() {

        fireworkDelay += 250;

        if (fireworkDelay > 3000) {
            fireworkDelay = 500;
        }
    }
}
