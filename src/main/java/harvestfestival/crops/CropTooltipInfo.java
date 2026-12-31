package harvestfestival.crops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.Season;
import harvestfestival.core.HfTags;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Client-bound summary of a data-driven crop definition for seed tooltips. */
public record CropTooltipInfo(
        Identifier id,
        Identifier seedTagId,
        List<Season> seasons,
        int growthDays,
        int regrowDays,
        int maxHarvests,
        boolean requiresWater,
        boolean requiresSickle,
        int maturity,
        int doubleFrom,
        boolean transforms
) {
    public static final Codec<CropTooltipInfo> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(CropTooltipInfo::id),
            Identifier.CODEC.fieldOf("seed_tag").forGetter(CropTooltipInfo::seedTagId),
            Season.CODEC.listOf().fieldOf("seasons").forGetter(CropTooltipInfo::seasons),
            Codec.INT.fieldOf("growth_days").forGetter(CropTooltipInfo::growthDays),
            Codec.INT.fieldOf("regrow_days").forGetter(CropTooltipInfo::regrowDays),
            Codec.INT.fieldOf("max_harvests").forGetter(CropTooltipInfo::maxHarvests),
            Codec.BOOL.fieldOf("requires_water").forGetter(CropTooltipInfo::requiresWater),
            Codec.BOOL.fieldOf("requires_sickle").forGetter(CropTooltipInfo::requiresSickle),
            Codec.INT.optionalFieldOf("maturity", 0).forGetter(CropTooltipInfo::maturity),
            Codec.INT.optionalFieldOf("double_from", 0).forGetter(CropTooltipInfo::doubleFrom),
            Codec.BOOL.optionalFieldOf("transforms", false).forGetter(CropTooltipInfo::transforms)
    ).apply(instance, CropTooltipInfo::new));

    public CropTooltipInfo(
            Identifier id,
            Identifier seedTagId,
            List<Season> seasons,
            int growthDays,
            int regrowDays,
            int maxHarvests,
            boolean requiresWater,
            boolean requiresSickle) {
        this(id, seedTagId, seasons, growthDays, regrowDays, maxHarvests, requiresWater, requiresSickle, 0, 0, false);
    }

    public CropTooltipInfo(
            Identifier id,
            Identifier seedTagId,
            List<Season> seasons,
            int growthDays,
            int regrowDays,
            int maxHarvests,
            boolean requiresWater,
            boolean requiresSickle,
            int maturity,
            int doubleFrom) {
        this(id, seedTagId, seasons, growthDays, regrowDays, maxHarvests, requiresWater, requiresSickle, maturity, doubleFrom, false);
    }

    public CropTooltipInfo {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(seedTagId, "seedTagId");
        seasons = seasons == null ? List.of() : seasons.stream().sorted(Comparator.naturalOrder()).distinct().toList();
        growthDays = Math.max(1, growthDays);
        regrowDays = Math.max(0, regrowDays);
        maxHarvests = Math.max(1, maxHarvests);
        maturity = Math.max(0, maturity);
        doubleFrom = Math.max(0, doubleFrom);
    }

    public static CropTooltipInfo fromDefinition(CropDefinition def) {
        Objects.requireNonNull(def, "def");
        List<Season> orderedSeasons = def.seasons().stream()
                .sorted(Comparator.comparingInt(Season::ordinal))
                .toList();
        int growthDays = Math.max(1, def.maturity() - 1);
        int regrowDays = (def.regrowStage() > 0 && def.maxHarvests() > 1)
                ? Math.max(1, def.maturity() - def.regrowStage())
                : 0;
        boolean requiresSickle = HfTags.SICKLES.equals(def.harvestToolTag());
        return new CropTooltipInfo(
                def.id(),
                def.seedTag().location(),
                orderedSeasons,
                growthDays,
                regrowDays,
                def.maxHarvests(),
                def.requiresWater(),
                requiresSickle,
                def.maturity(),
                def.form().doubleFrom(),
                def.form().transforms()
        );
    }

    /**
     * Resolves growth days to maturity for any registered HF crop seed or fruit tree seed using the
     * same {@code Math.max(1, maturity - 1)} formula shown in seed tooltips, or {@code 0} for non-seeds.
     */
    public static int resolveSeedGrowthDays(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        if (stack.getItem() instanceof TreeSeedItem treeSeed) {
            TreeDefinition tree = TreeDefinitions.INSTANCE.get(treeSeed.species());
            return tree != null ? Math.max(1, tree.maturity() - 1) : 0;
        }
        CropDefinition crop = CropDefinitions.INSTANCE.forSeed(stack);
        return crop != null ? Math.max(1, crop.maturity() - 1) : 0;
    }
}
