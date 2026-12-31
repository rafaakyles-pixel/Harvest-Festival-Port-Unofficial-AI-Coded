package harvestfestival.quests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.npcs.GiftCategory;
import harvestfestival.npcs.GiftRegistry;
import harvestfestival.npcs.GiftSubject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Block entity storing one non-removable Harvest Festival soup ingredient per player. */
public final class FestivalPotBlockEntity extends BlockEntity {
    private static final String CONTRIBUTIONS_KEY = "contributions";
    private static final String TASTING_FINISHED_KEY = "tasting_finished";

    public record Entry(UUID playerId, ItemStack stack) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("player_id").forGetter(Entry::playerId),
                ItemStack.CODEC.fieldOf("stack").forGetter(Entry::stack)
        ).apply(instance, Entry::new));
    }

    private final Map<UUID, ItemStack> contributions = new LinkedHashMap<>();
    private boolean tastingFinished;

    public FestivalPotBlockEntity(BlockPos pos, BlockState state) {
        super(QuestContent.FESTIVAL_POT_BE.get(), pos, state);
    }

    /** Maps a gift category to its communal soup score (1..10), matching TileFestivalPot.java:48-81. */
    public static int scoreForCategory(@Nullable GiftCategory category) {
        if (category == null) {
            return 5;
        }
        return switch (category) {
            case BUILDING, MONSTER, JUNK -> 1;
            case GEM, MINERAL -> 2;
            case KNOWLEDGE, MAGIC, WOOL -> 3;
            case FLOWER, PLANT -> 4;
            case FISH -> 5;
            case MEAT, EGG, MILK -> 6;
            case COOKING -> 7;
            case VEGETABLE, MUSHROOM -> 8;
            case FRUIT -> 9;
            case HERB -> 10;
            case ART, MONEY -> 5;
        };
    }

    /** Pure helper calculating average soup score (1..10), defaulting to 5 when no ingredients were added. */
    public static int computeAverageScore(List<ItemStack> stacks) {
        if (stacks == null || stacks.isEmpty()) {
            return 5;
        }
        double total = 0.0D;
        int count = 0;
        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            Optional<GiftCategory> category = GiftRegistry.categoryOf(GiftSubject.of(stack));
            total += scoreForCategory(category.orElse(null));
            count++;
        }
        if (count == 0) {
            return 5;
        }
        int avg = (int) Math.floor(total / count);
        return Math.max(1, Math.min(10, avg));
    }

    public boolean hasContributed(UUID playerId) {
        return playerId != null && contributions.containsKey(playerId);
    }

    public int contributionCount() {
        return contributions.size();
    }

    public Set<UUID> contributors() {
        return Collections.unmodifiableSet(contributions.keySet());
    }

    public boolean isTastingFinished() {
        return tastingFinished;
    }

    public void markTastingFinished() {
        if (!tastingFinished || !contributions.isEmpty()) {
            tastingFinished = true;
            contributions.clear();
            setChanged();
        }
    }

    public boolean addIngredient(UUID playerId, ItemStack stack) {
        if (tastingFinished || playerId == null || stack == null || stack.isEmpty() || contributions.containsKey(playerId)) {
            return false;
        }
        contributions.put(playerId, stack.copyWithCount(1));
        setChanged();
        return true;
    }

    public int getScore() {
        return computeAverageScore(List.copyOf(contributions.values()));
    }

    public void clearContributions() {
        if (contributions.isEmpty()) {
            return;
        }
        contributions.clear();
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean(TASTING_FINISHED_KEY, tastingFinished);
        if (!contributions.isEmpty()) {
            List<Entry> entries = new ArrayList<>(contributions.size());
            for (var e : contributions.entrySet()) {
                entries.add(new Entry(e.getKey(), e.getValue()));
            }
            output.store(CONTRIBUTIONS_KEY, Entry.CODEC.listOf(), entries);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        tastingFinished = input.getBooleanOr(TASTING_FINISHED_KEY, false);
        contributions.clear();
        List<Entry> entries = input.read(CONTRIBUTIONS_KEY, Entry.CODEC.listOf()).orElse(List.of());
        for (Entry entry : entries) {
            if (entry.playerId() != null && entry.stack() != null && !entry.stack().isEmpty()) {
                contributions.put(entry.playerId(), entry.stack().copyWithCount(1));
            }
        }
    }
}
