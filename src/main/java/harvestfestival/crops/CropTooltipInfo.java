package harvestfestival.crops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.Season;
import harvestfestival.core.HfTags;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/** Client-bound summary of a data-driven crop definition for seed tooltips. */
public record CropTooltipInfo(
        Identifier id,
        Identifier seedTagId,
        List<Season> seasons,
        int growthDays,
        int regrowDays,
        int maxHarvests,
        boolean requiresWater,
        boolean requiresSickle
) {
    public static final Codec<CropTooltipInfo> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(CropTooltipInfo::id),
            Identifier.CODEC.fieldOf("seed_tag").forGetter(CropTooltipInfo::seedTagId),
            Season.CODEC.listOf().fieldOf("seasons").forGetter(CropTooltipInfo::seasons),
            Codec.INT.fieldOf("growth_days").forGetter(CropTooltipInfo::growthDays),
            Codec.INT.fieldOf("regrow_days").forGetter(CropTooltipInfo::regrowDays),
            Codec.INT.fieldOf("max_harvests").forGetter(CropTooltipInfo::maxHarvests),
            Codec.BOOL.fieldOf("requires_water").forGetter(CropTooltipInfo::requiresWater),
            Codec.BOOL.fieldOf("requires_sickle").forGetter(CropTooltipInfo::requiresSickle)
    ).apply(instance, CropTooltipInfo::new));

    public CropTooltipInfo {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(seedTagId, "seedTagId");
        seasons = seasons == null ? List.of() : seasons.stream().sorted(Comparator.naturalOrder()).distinct().toList();
        growthDays = Math.max(1, growthDays);
        regrowDays = Math.max(0, regrowDays);
        maxHarvests = Math.max(1, maxHarvests);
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
                requiresSickle
        );
    }
}
