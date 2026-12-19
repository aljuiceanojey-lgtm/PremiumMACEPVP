package dev.macebot;

public class BotSettings {

    public enum TargetMode {
        PLAYERS,
        MOBS,
        BOTH
    }

    public TargetMode targetMode = TargetMode.PLAYERS;

    public boolean fireworkBoost = true;
    public boolean autoChestplate = true;
    public boolean autoMace = true;

    public boolean particles = true;
    public boolean animation = true;

    public int detectionRange = 32;
    public int flightHeight = 15;

    public void cycleTarget() {

        targetMode = switch (targetMode) {

            case PLAYERS -> TargetMode.MOBS;

            case MOBS -> TargetMode.BOTH;

            case BOTH -> TargetMode.PLAYERS;
        };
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
}
