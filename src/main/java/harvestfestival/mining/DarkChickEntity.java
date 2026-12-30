package harvestfestival.mining;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Ported from {@code EntityDarkChick}. */
public class DarkChickEntity extends DarkPoultryEntity {
    public static final double MELEE_SPEED = 1.15D;
    public static final float STEP_PITCH = 1.1F;

    public DarkChickEntity(EntityType<? extends DarkChickEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 2.0D)
                .add(Attributes.ATTACK_DAMAGE, 0.5D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D);
    }

    @Override
    public DarkMobType darkMobType() {
        return DarkMobType.CHICK;
    }

    @Override
    protected double meleeSpeedModifier() {
        return MELEE_SPEED;
    }

    @Override
    protected float stepSoundPitch() {
        return STEP_PITCH;
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return new ItemStack(MiningContent.DARK_CHICK_SPAWNER.get());
    }
}
