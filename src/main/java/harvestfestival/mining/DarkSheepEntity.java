package harvestfestival.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Ported from {@code EntityDarkSheep}. */
public class DarkSheepEntity extends DarkMobEntity {
    public static final double MELEE_SPEED = 1.10D;

    public DarkSheepEntity(EntityType<? extends DarkSheepEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.ATTACK_DAMAGE, 2.5D)
                .add(Attributes.MOVEMENT_SPEED, 0.21D);
    }

    @Override
    public DarkMobType darkMobType() {
        return DarkMobType.SHEEP;
    }

    @Override
    protected double meleeSpeedModifier() {
        return MELEE_SPEED;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SHEEP_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SHEEP_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SHEEP_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.SHEEP_STEP, 0.15F, 1.0F);
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return new ItemStack(MiningContent.DARK_SHEEP_SPAWNER.get());
    }
}
