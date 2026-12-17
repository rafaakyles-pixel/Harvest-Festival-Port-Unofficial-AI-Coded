package harvestfestival.npcs;

/** Pure camera transition math for smooth NPC dialogue framing and FOV zoom. */
public final class NpcDialogueCameraModel {
    public static final int NO_ENTITY = -1;
    public static final float TARGET_FOV_MULTIPLIER = 0.80F;
    public static final float BLEND_IN_PER_TICK = 0.22F;
    public static final float BLEND_OUT_PER_TICK = 0.28F;

    private int targetEntityId = NO_ENTITY;
    private float previousProgress;
    private float progress;

    public void tick(boolean active, int entityId) {
        this.previousProgress = this.progress;
        if (active && entityId >= 0) {
            this.targetEntityId = entityId;
            this.progress = Math.min(1.0F, this.progress + BLEND_IN_PER_TICK);
        } else {
            this.progress = Math.max(0.0F, this.progress - BLEND_OUT_PER_TICK);
            if (this.progress <= 0.0F) {
                this.targetEntityId = NO_ENTITY;
            }
        }
    }

    public float interpolatedProgress(float partialTick) {
        float clamped = Math.clamp(partialTick, 0.0F, 1.0F);
        return this.previousProgress + (this.progress - this.previousProgress) * clamped;
    }

    public boolean isActive() {
        return this.progress > 0.0F && this.targetEntityId >= 0;
    }

    public int targetEntityId() {
        return this.targetEntityId;
    }

    public void reset() {
        this.targetEntityId = NO_ENTITY;
        this.previousProgress = 0.0F;
        this.progress = 0.0F;
    }

    public static float smoothStep(float t) {
        float c = Math.clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    public static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0F;
        if (wrapped >= 180.0F) {
            wrapped -= 360.0F;
        }
        if (wrapped < -180.0F) {
            wrapped += 360.0F;
        }
        return wrapped;
    }

    public static float lerpAngle(float t, float fromDegrees, float toDegrees) {
        return fromDegrees + wrapDegrees(toDegrees - fromDegrees) * Math.clamp(t, 0.0F, 1.0F);
    }

    public static float targetYawDegrees(double dx, double dz) {
        return (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
    }

    public static float targetPitchDegrees(double dx, double dy, double dz) {
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        return (float) -(Math.atan2(dy, horizontal) * 180.0D / Math.PI);
    }

    public static float applyFovZoom(float baseFov, float rawProgress) {
        float eased = smoothStep(rawProgress);
        return baseFov * (1.0F + (TARGET_FOV_MULTIPLIER - 1.0F) * eased);
    }
}
