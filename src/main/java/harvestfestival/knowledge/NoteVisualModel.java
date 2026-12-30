package harvestfestival.knowledge;

import harvestfestival.core.HfCore;
import harvestfestival.tools.ToolContent;
import harvestfestival.tools.ToolServiceOps;
import harvestfestival.tools.ToolServiceOps.ToolFamily;
import harvestfestival.tools.ToolTier;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/**
 * Pure, headless model backing the visual note diagrams in {@code StatsBookScreen}
 * (upgrading, repairing, and cursed tools — omitting fishing_rod).
 */
public final class NoteVisualModel {
    public static final Identifier UPGRADING_NOTE_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "upgrading");
    public static final Identifier REPAIRING_NOTE_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "repairing");
    public static final Identifier SECRET_CURSED_NOTE_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "secret_cursed");

    private static final List<ToolTier> UPGRADE_SOURCE_TIERS = List.of(
            ToolTier.BASIC, ToolTier.COPPER, ToolTier.SILVER, ToolTier.GOLD, ToolTier.BLESSED);
    private static final List<ToolTier> REPAIR_TIERS = List.of(
            ToolTier.BASIC, ToolTier.COPPER, ToolTier.SILVER, ToolTier.GOLD, ToolTier.MYSTRIL, ToolTier.MYTHIC);

    public enum VisualKind {
        NONE,
        UPGRADING,
        REPAIRING,
        CURSED_TOOLS
    }

    public record UpgradeRow(
            ToolTier fromTier,
            ToolTier toTier,
            Item fromTool,
            Item toTool,
            Identifier materialId,
            int materialCount,
            long goldCost
    ) {}

    public record RepairRow(
            ToolTier tier,
            Item tool,
            Identifier materialId,
            long goldCost
    ) {}

    private NoteVisualModel() {}

    public static VisualKind visualKindFor(Identifier noteId) {
        if (UPGRADING_NOTE_ID.equals(noteId)) {
            return VisualKind.UPGRADING;
        }
        if (REPAIRING_NOTE_ID.equals(noteId)) {
            return VisualKind.REPAIRING;
        }
        if (SECRET_CURSED_NOTE_ID.equals(noteId)) {
            return VisualKind.CURSED_TOOLS;
        }
        return VisualKind.NONE;
    }

    public static List<ToolFamily> cycledFamilies() {
        return ToolFamily.ALL;
    }

    public static ToolFamily familyForStep(long step) {
        List<ToolFamily> families = ToolFamily.ALL;
        return families.get((int) Math.floorMod(step, families.size()));
    }

    public static List<UpgradeRow> upgradeRows(ToolFamily family) {
        return UPGRADE_SOURCE_TIERS.stream()
                .map(tier -> {
                    ToolTier next = ToolServiceOps.nextUpgradeTier(tier).orElseThrow();
                    return new UpgradeRow(
                            tier,
                            next,
                            family.itemFor(tier),
                            family.itemFor(next),
                            ToolServiceOps.upgradeMaterial(tier).orElseThrow(),
                            ToolServiceOps.upgradeMaterialCount(tier),
                            ToolServiceOps.upgradeCost(tier));
                })
                .toList();
    }

    public static List<RepairRow> repairRows(ToolFamily family) {
        return REPAIR_TIERS.stream()
                .map(tier -> new RepairRow(
                        tier,
                        family.itemFor(tier),
                        ToolServiceOps.repairMaterial(tier).orElseThrow(),
                        ToolServiceOps.repairCost(tier)))
                .toList();
    }

    public static List<Item> cursedToolRow() {
        return List.of(
                ToolContent.HOE_CURSED.get(),
                ToolContent.AXE_CURSED.get(),
                ToolContent.HAMMER_CURSED.get(),
                ToolContent.WATERING_CAN_CURSED.get(),
                ToolContent.SICKLE_CURSED.get());
    }
}
