package harvestfestival.mining;

import harvestfestival.core.HfCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;

/** Canonical registry keys and helpers for the Harvest Festival mine dimension. */
public final class MiningDimension {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "mine");
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, ID);
    public static final ResourceKey<DimensionType> DIMENSION_TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, ID);
    public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, ID);
    public static final Identifier MINING_HILL_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "mining_hill");
    public static final String MINE_FRONT_ANCHOR = "mine.front";

    private MiningDimension() {}

    public static boolean isMine(Level level) {
        return level != null && DIMENSION.equals(level.dimension());
    }
}
