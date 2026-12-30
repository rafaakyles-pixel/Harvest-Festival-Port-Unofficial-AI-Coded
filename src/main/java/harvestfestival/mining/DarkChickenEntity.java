package harvestfestival.mining;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Ported from {@code EntityDarkChicken}. */
public class DarkChickenEntity extends DarkPoultryEntity {
    public static final double MELEE_SPEED = 1.10D;

    public DarkChickenEntity(EntityType<? extends DarkChickenEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 8.0D)
                .add(Attributes.ATTACK_DAMAGE, 1.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.23D);
    }

    @Override
    public DarkMobType darkMobType() {
        return DarkMobType.CHICKEN;
    }

    @Override
    protected double meleeSpeedModifier() {
        return MELEE_SPEED;
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return new ItemStack(MiningContent.DARK_CHICKEN_SPAWNER.get());
    }
}
