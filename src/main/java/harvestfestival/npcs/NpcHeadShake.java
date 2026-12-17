package harvestfestival.npcs;

/** Pure timing and yaw oscillation curve for the NPC head-shake refusal animation. */
public final class NpcHeadShake {
    public static final int DEFAULT_DURATION_TICKS = 16;
    public static final int MIN_DURATION_TICKS = 1;
    public static final int MAX_DURATION_TICKS = 60;
    public static final float MAX_YAW_AMPLITUDE_DEGREES = 28.0F;
    public static final float OSCILLATION_CYCLES = 2.0F;

    private NpcHeadShake() {}

    public static int sanitizeDuration(int durationTicks) {
        if (durationTicks <= 0) {
            return DEFAULT_DURATION_TICKS;
        }
        return Math.clamp(durationTicks, MIN_DURATION_TICKS, MAX_DURATION_TICKS);
    }

    public static float yawOffsetDegrees(int remainingTicks, int durationTicks, float partialTick) {
        if (durationTicks <= 0 || remainingTicks <= 0) {
            return 0.0F;
        }
        int clampedRemaining = Math.min(remainingTicks, durationTicks);
        float clampedPartial = Math.clamp(partialTick, 0.0F, 1.0F);
        float progress = ((durationTicks - clampedRemaining) + clampedPartial) / (float) durationTicks;
        if (progress <= 0.0F || progress >= 1.0F) {
            return 0.0F;
        }
        double envelope = Math.sin(Math.PI * progress);
        double wave = Math.sin(2.0D * Math.PI * OSCILLATION_CYCLES * progress);
        float yaw = (float) (MAX_YAW_AMPLITUDE_DEGREES * envelope * wave);
        return Math.abs(yaw) < 1.0E-4F ? 0.0F : yaw;
    }
}
