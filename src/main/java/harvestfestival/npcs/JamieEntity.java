package harvestfestival.npcs;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;

/** Administrative specimen; town, interaction and routines belong to later slices. */
public final class JamieEntity extends PathfinderMob {
    public JamieEntity(EntityType<? extends JamieEntity> type, Level level) {
        super(type, level);
        preserveSpecimen();
    }

    private void preserveSpecimen() {
        setPersistenceRequired();
        setNoAi(true);
        setInvulnerable(true);
        setCanPickUpLoot(false);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        preserveSpecimen();
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public void kill(ServerLevel level) {
        // Administrative removal must remain possible without enabling damage or loot.
        remove(RemovalReason.KILLED);
    }
}
