package harvestfestival.mining;

import java.util.Locale;

/** Ore node variants matching original BlockOre.Ore order and required hammer levels (1..4). */
public enum OreNodeType {
    ROCK("ore_rock", 1),
    COPPER("ore_copper", 1),
    SILVER("ore_silver", 2),
    GOLD("ore_gold", 3),
    MYSTRIL("ore_mystril", 4),
    GEM("ore_gem", 1),
    EMERALD("ore_emerald", 4),
    DIAMOND("ore_diamond", 4),
    RUBY("ore_ruby", 3),
    AMETHYST("ore_amethyst", 1),
    TOPAZ("ore_topaz", 2),
    JADE("ore_jade", 3);

    private final String blockId;
    private final int toolLevel;

    OreNodeType(String blockId, int toolLevel) {
        this.blockId = blockId;
        this.toolLevel = toolLevel;
    }

    public String blockId() {
        return blockId;
    }

    public String variantName() {
        return name().toLowerCase(Locale.ENGLISH);
    }

    /** Original 1.12.2 harvest level from BlockOre.getToolLevel (1..4). */
    public int toolLevel() {
        return toolLevel;
    }

    /** ToolTier ordinal required by SmashableContract (BASIC=0, COPPER=1, SILVER=2, GOLD=3). */
    public int requiredSmashTier() {
        return toolLevel - 1;
    }
}
