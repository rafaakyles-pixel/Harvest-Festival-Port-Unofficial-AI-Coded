package harvestfestival.quests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.Season;
import harvestfestival.player.RelationshipData;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Declarative datapack quest definition loaded from data/harvestfestival/quests/. */
public record QuestDefinition(
        Identifier id,
        Identifier npcId,
        String titleKey,
        List<Identifier> requiresQuests,
        int minRelationship,
        Objective objective,
        Dialogues dialogues,
        Reward reward,
        boolean realQuest,
        Reward startReward,
        boolean repeatable,
        boolean autoTrigger,
        List<Identifier> requiresNotQuests,
        List<Season> seasons,
        Optional<TradeLimit> tradeLimit,
        WorldConditions worldConditions
) {
    public record SeasonalShippedRequirement(Season season, int count) {
        public static final Codec<SeasonalShippedRequirement> CODEC = RecordCodecBuilder.create(i -> i.group(
                Season.CODEC.fieldOf("season").forGetter(SeasonalShippedRequirement::season),
                Codec.INT.validate(v -> v >= 1
                        ? DataResult.success(v)
                        : DataResult.error(() -> "min_seasonal_crops_shipped.count must be >= 1: " + v))
                        .fieldOf("count").forGetter(SeasonalShippedRequirement::count)
        ).apply(i, SeasonalShippedRequirement::new));

        public SeasonalShippedRequirement {
            if (season == null) {
                throw new IllegalArgumentException("season is required");
            }
            if (count < 1) {
                throw new IllegalArgumentException("count must be >= 1: " + count);
            }
        }
    }

    /** Optional flat world conditions grouped in a MapCodec to stay within DFU's 16-field limit. */
    public record WorldConditions(
            List<Identifier> requiresBuildings,
            Optional<SeasonalShippedRequirement> minSeasonalCropsShipped
    ) {
        public static final WorldConditions NONE = new WorldConditions(List.of(), Optional.empty());

        public static final MapCodec<WorldConditions> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.listOf().optionalFieldOf("requires_buildings", List.of())
                        .forGetter(WorldConditions::requiresBuildings),
                SeasonalShippedRequirement.CODEC.optionalFieldOf("min_seasonal_crops_shipped")
                        .forGetter(WorldConditions::minSeasonalCropsShipped)
        ).apply(i, WorldConditions::new));

        public WorldConditions {
            requiresBuildings = requiresBuildings == null ? List.of() : List.copyOf(requiresBuildings);
            minSeasonalCropsShipped = minSeasonalCropsShipped == null ? Optional.empty() : minSeasonalCropsShipped;
        }
    }

    public static final int MAX_DELIVER_COUNT = 640;
    public static final int MAX_ITEM_REWARD_COUNT = 64;

    public static final Codec<QuestDefinition> CODEC = RecordCodecBuilder.<RawQuest>create(i -> i.group(
            Identifier.CODEC.fieldOf("id").forGetter(RawQuest::id),
            Identifier.CODEC.fieldOf("npc").forGetter(RawQuest::npcId),
            Codec.STRING.optionalFieldOf("title_key").forGetter(RawQuest::titleKey),
            Identifier.CODEC.listOf().optionalFieldOf("requires_quests", List.of()).forGetter(RawQuest::requiresQuests),
            Codec.intRange(0, RelationshipData.MAX_POINTS)
                    .optionalFieldOf("min_relationship", 0)
                    .forGetter(RawQuest::minRelationship),
            Objective.CODEC.fieldOf("objective").forGetter(RawQuest::objective),
            Dialogues.CODEC.fieldOf("dialogues").forGetter(RawQuest::dialogues),
            Reward.CODEC.optionalFieldOf("reward", Reward.NONE).forGetter(RawQuest::reward),
            Codec.BOOL.optionalFieldOf("real_quest", true).forGetter(RawQuest::realQuest),
            Reward.CODEC.optionalFieldOf("start_reward", Reward.NONE).forGetter(RawQuest::startReward),
            Codec.BOOL.optionalFieldOf("repeatable", false).forGetter(RawQuest::repeatable),
            Codec.BOOL.optionalFieldOf("auto_trigger", false).forGetter(RawQuest::autoTrigger),
            Identifier.CODEC.listOf().optionalFieldOf("requires_not_quests", List.of()).forGetter(RawQuest::requiresNotQuests),
            Season.CODEC.listOf().optionalFieldOf("seasons", List.of()).forGetter(RawQuest::seasons),
            TradeLimit.CODEC.optionalFieldOf("trade_limit").forGetter(RawQuest::tradeLimit),
            WorldConditions.MAP_CODEC.forGetter(RawQuest::worldConditions)
    ).apply(i, RawQuest::new)).flatXmap(
            raw -> {
                String resolvedTitleKey = raw.titleKey()
                        .filter(s -> !s.isBlank())
                        .orElseGet(() -> defaultTitleKey(raw.id()));
                return DataResult.success(new QuestDefinition(
                        raw.id(),
                        raw.npcId(),
                        resolvedTitleKey,
                        raw.requiresQuests(),
                        raw.minRelationship(),
                        raw.objective(),
                        raw.dialogues(),
                        raw.reward(),
                        raw.realQuest(),
                        raw.startReward(),
                        raw.repeatable(),
                        raw.autoTrigger(),
                        raw.requiresNotQuests(),
                        raw.seasons(),
                        raw.tradeLimit(),
                        raw.worldConditions()
                ));
            },
            def -> DataResult.success(new RawQuest(
                    def.id(),
                    def.npcId(),
                    Optional.of(def.titleKey()),
                    def.requiresQuests(),
                    def.minRelationship(),
                    def.objective(),
                    def.dialogues(),
                    def.reward(),
                    def.realQuest(),
                    def.startReward(),
                    def.repeatable(),
                    def.autoTrigger(),
                    def.requiresNotQuests(),
                    def.seasons(),
                    def.tradeLimit(),
                    def.worldConditions()
            ))
    );

    public QuestDefinition(
            Identifier id,
            Identifier npcId,
            String titleKey,
            List<Identifier> requiresQuests,
            int minRelationship,
            Objective objective,
            Dialogues dialogues,
            Reward reward,
            boolean realQuest,
            Reward startReward,
            boolean repeatable,
            boolean autoTrigger,
            List<Identifier> requiresNotQuests,
            List<Season> seasons,
            Optional<TradeLimit> tradeLimit) {
        this(id, npcId, titleKey, requiresQuests, minRelationship, objective, dialogues, reward,
                realQuest, startReward, repeatable, autoTrigger, requiresNotQuests, seasons, tradeLimit,
                WorldConditions.NONE);
    }

    public List<Identifier> requiresBuildings() {
        return worldConditions.requiresBuildings();
    }

    public Optional<SeasonalShippedRequirement> minSeasonalCropsShipped() {
        return worldConditions.minSeasonalCropsShipped();
    }

    public QuestDefinition(
            Identifier id,
            Identifier npcId,
            String titleKey,
            List<Identifier> requiresQuests,
            int minRelationship,
            Objective objective,
            Dialogues dialogues,
            Reward reward) {
        this(id, npcId, titleKey, requiresQuests, minRelationship, objective, dialogues, reward,
                true, Reward.NONE, false, false, List.of(), List.of(), Optional.empty());
    }

    public QuestDefinition(
            Identifier id,
            Identifier npcId,
            String titleKey,
            List<Identifier> requiresQuests,
            int minRelationship,
            Objective objective,
            Dialogues dialogues,
            Reward reward,
            boolean realQuest) {
        this(id, npcId, titleKey, requiresQuests, minRelationship, objective, dialogues, reward,
                realQuest, Reward.NONE, false, false, List.of(), List.of(), Optional.empty());
    }

    public QuestDefinition(
            Identifier id,
            Identifier npcId,
            String titleKey,
            List<Identifier> requiresQuests,
            int minRelationship,
            Objective objective,
            Dialogues dialogues,
            Reward reward,
            boolean realQuest,
            Reward startReward,
            boolean repeatable) {
        this(id, npcId, titleKey, requiresQuests, minRelationship, objective, dialogues, reward,
                realQuest, startReward, repeatable, false, List.of(), List.of(), Optional.empty());
    }

    public QuestDefinition(
            Identifier id,
            Identifier npcId,
            String titleKey,
            List<Identifier> requiresQuests,
            int minRelationship,
            Objective objective,
            Dialogues dialogues,
            Reward reward,
            boolean realQuest,
            Reward startReward,
            boolean repeatable,
            boolean autoTrigger) {
        this(id, npcId, titleKey, requiresQuests, minRelationship, objective, dialogues, reward,
                realQuest, startReward, repeatable, autoTrigger, List.of(), List.of(), Optional.empty());
    }

    public QuestDefinition {
        if (id == null || npcId == null || objective == null || dialogues == null) {
            throw new IllegalArgumentException("Quest id, npcId, objective, and dialogues are required");
        }
        if (titleKey == null || titleKey.isBlank()) {
            titleKey = defaultTitleKey(id);
        }
        requiresQuests = requiresQuests == null ? List.of() : List.copyOf(requiresQuests);
        requiresNotQuests = requiresNotQuests == null ? List.of() : List.copyOf(requiresNotQuests);
        seasons = seasons == null ? List.of() : List.copyOf(seasons);
        tradeLimit = tradeLimit == null ? Optional.empty() : tradeLimit;
        worldConditions = worldConditions == null ? WorldConditions.NONE : worldConditions;
        if (minRelationship < 0 || minRelationship > RelationshipData.MAX_POINTS) {
            throw new IllegalArgumentException("minRelationship out of range: " + minRelationship);
        }
        reward = reward == null ? Reward.NONE : reward;
        startReward = startReward == null ? Reward.NONE : startReward;
    }

    public record TradeLimit(int maxUses, int cooldownDays, int initialUsed) {
        public static final Codec<TradeLimit> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.validate(v -> v >= 1
                        ? DataResult.success(v)
                        : DataResult.error(() -> "trade_limit.max_uses must be >= 1: " + v))
                        .fieldOf("max_uses").forGetter(TradeLimit::maxUses),
                Codec.INT.validate(v -> v >= 1
                        ? DataResult.success(v)
                        : DataResult.error(() -> "trade_limit.cooldown_days must be >= 1: " + v))
                        .fieldOf("cooldown_days").forGetter(TradeLimit::cooldownDays),
                Codec.INT.validate(v -> v >= 0
                        ? DataResult.success(v)
                        : DataResult.error(() -> "trade_limit.initial_used must be >= 0: " + v))
                        .optionalFieldOf("initial_used", 0).forGetter(TradeLimit::initialUsed)
        ).apply(i, TradeLimit::new));

        public TradeLimit {
            if (maxUses < 1) {
                throw new IllegalArgumentException("maxUses must be >= 1: " + maxUses);
            }
            if (cooldownDays < 1) {
                throw new IllegalArgumentException("cooldownDays must be >= 1: " + cooldownDays);
            }
            if (initialUsed < 0 || initialUsed > maxUses) {
                throw new IllegalArgumentException("initialUsed out of range [0.." + maxUses + "]: " + initialUsed);
            }
        }
    }

    public record RareItemReward(Identifier item, int count, int chanceDenominator) {
        public static final Codec<RareItemReward> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("item").forGetter(RareItemReward::item),
                Codec.intRange(1, MAX_ITEM_REWARD_COUNT).optionalFieldOf("count", 1).forGetter(RareItemReward::count),
                Codec.INT.validate(v -> v >= 1
                        ? DataResult.success(v)
                        : DataResult.error(() -> "rare_item.chance_denominator must be >= 1: " + v))
                        .fieldOf("chance_denominator").forGetter(RareItemReward::chanceDenominator)
        ).apply(i, RareItemReward::new));

        public RareItemReward {
            if (item == null) {
                throw new IllegalArgumentException("Rare reward item is required");
            }
            if (count < 1 || count > MAX_ITEM_REWARD_COUNT) {
                throw new IllegalArgumentException("Rare reward count out of range [1.." + MAX_ITEM_REWARD_COUNT + "]: " + count);
            }
            if (chanceDenominator < 1) {
                throw new IllegalArgumentException("chanceDenominator must be >= 1: " + chanceDenominator);
            }
        }
    }

    public static String defaultTitleKey(Identifier id) {
        return id.getNamespace() + ".quest." + id.getPath() + ".title";
    }

    public enum ObjectiveType {
        TALK,
        DELIVER;

        public static final Codec<ObjectiveType> CODEC = Codec.STRING.comapFlatMap(
                raw -> switch (raw.trim().toLowerCase(Locale.ROOT)) {
                    case "talk" -> DataResult.success(TALK);
                    case "deliver" -> DataResult.success(DELIVER);
                    default -> DataResult.error(() -> "Invalid quest objective type: " + raw);
                },
                type -> type.name().toLowerCase(Locale.ROOT)
        );
    }

    public record ItemMatcher(Optional<TagKey<Item>> tag, Optional<Identifier> item) {
        public static final Codec<ItemMatcher> CODEC = Codec.STRING.comapFlatMap(
                raw -> {
                    if (raw.startsWith("#")) {
                        Identifier tagId = Identifier.tryParse(raw.substring(1));
                        return tagId != null
                                ? DataResult.success(new ItemMatcher(Optional.of(TagKey.create(Registries.ITEM, tagId)), Optional.empty()))
                                : DataResult.error(() -> "Invalid quest item tag: " + raw);
                    }
                    Identifier itemId = Identifier.tryParse(raw);
                    return itemId != null
                            ? DataResult.success(new ItemMatcher(Optional.empty(), Optional.of(itemId)))
                            : DataResult.error(() -> "Invalid quest item identifier: " + raw);
                },
                matcher -> matcher.tag()
                        .map(t -> "#" + t.location())
                        .orElseGet(() -> matcher.item().map(Identifier::toString).orElse(""))
        );

        public ItemMatcher {
            if (tag == null) {
                tag = Optional.empty();
            }
            if (item == null) {
                item = Optional.empty();
            }
            if (tag.isPresent() == item.isPresent()) {
                throw new IllegalArgumentException("ItemMatcher must specify exactly one of tag or item");
            }
        }

        public boolean matches(ItemStack stack) {
            if (stack == null || stack.isEmpty()) {
                return false;
            }
            if (tag.isPresent()) {
                return stack.is(tag.get());
            }
            return item.isPresent() && item.get().equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }

        public boolean matches(Identifier itemId, Predicate<TagKey<Item>> tagCheck) {
            if (tag.isPresent()) {
                return tagCheck.test(tag.get());
            }
            return item.isPresent() && item.get().equals(itemId);
        }
    }

    public record Objective(ObjectiveType type, Optional<ItemMatcher> item, int count, boolean consume) {
        public static final Codec<Objective> CODEC = RecordCodecBuilder.<RawObjective>create(i -> i.group(
                ObjectiveType.CODEC.fieldOf("type").forGetter(RawObjective::type),
                ItemMatcher.CODEC.optionalFieldOf("item").forGetter(RawObjective::item),
                Codec.INT.optionalFieldOf("count").forGetter(RawObjective::count),
                Codec.BOOL.optionalFieldOf("consume", true).forGetter(RawObjective::consume)
        ).apply(i, RawObjective::new)).flatXmap(
                raw -> {
                    if (raw.type() == ObjectiveType.TALK) {
                        if (raw.item().isPresent()) {
                            return DataResult.error(() -> "Talk objective cannot specify an item");
                        }
                        if (raw.count().isPresent() && raw.count().get() < 0) {
                            return DataResult.error(() -> "Quest objective count cannot be negative");
                        }
                        return DataResult.success(new Objective(ObjectiveType.TALK, Optional.empty(), 0, false));
                    }
                    if (raw.item().isEmpty()) {
                        return DataResult.error(() -> "Deliver objective requires an item or tag");
                    }
                    int count = raw.count().orElse(1);
                    if (count < 1 || count > MAX_DELIVER_COUNT) {
                        return DataResult.error(() -> "Deliver objective count out of range [1.." + MAX_DELIVER_COUNT + "]: " + count);
                    }
                    return DataResult.success(new Objective(ObjectiveType.DELIVER, raw.item(), count, raw.consume()));
                },
                obj -> DataResult.success(new RawObjective(
                        obj.type(),
                        obj.item(),
                        obj.type() == ObjectiveType.TALK ? Optional.empty() : Optional.of(obj.count()),
                        obj.type() == ObjectiveType.TALK ? true : obj.consume()))
        );

        public Objective(ObjectiveType type, Optional<ItemMatcher> item, int count) {
            this(type, item, count, type != ObjectiveType.TALK);
        }

        public Objective {
            if (type == null) {
                throw new IllegalArgumentException("Objective type is required");
            }
            if (item == null) {
                item = Optional.empty();
            }
            if (type == ObjectiveType.TALK) {
                if (item.isPresent()) {
                    throw new IllegalArgumentException("Talk objective cannot specify an item");
                }
                count = 0;
                consume = false;
            } else {
                if (item.isEmpty()) {
                    throw new IllegalArgumentException("Deliver objective requires an item or tag");
                }
                if (count < 1 || count > MAX_DELIVER_COUNT) {
                    throw new IllegalArgumentException("Deliver objective count out of range [1.." + MAX_DELIVER_COUNT + "]: " + count);
                }
            }
        }

        private record RawObjective(ObjectiveType type, Optional<ItemMatcher> item, Optional<Integer> count, boolean consume) {}
    }

    public record Dialogues(Optional<String> startKey, Optional<String> reminderKey, String completeKey) {
        public static final Codec<Dialogues> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.validate(raw -> raw.isBlank()
                        ? DataResult.error(() -> "Quest start dialogue key cannot be blank")
                        : DataResult.success(raw)).optionalFieldOf("start").forGetter(Dialogues::startKey),
                Codec.STRING.validate(raw -> raw.isBlank()
                        ? DataResult.error(() -> "Quest reminder dialogue key cannot be blank")
                        : DataResult.success(raw)).optionalFieldOf("reminder").forGetter(Dialogues::reminderKey),
                Codec.STRING.validate(raw -> raw.isBlank()
                        ? DataResult.error(() -> "Quest complete dialogue key cannot be blank")
                        : DataResult.success(raw)).fieldOf("complete").forGetter(Dialogues::completeKey)
        ).apply(i, Dialogues::new));

        public Dialogues {
            startKey = startKey == null ? Optional.empty() : startKey;
            reminderKey = reminderKey == null ? Optional.empty() : reminderKey;
            if (startKey.isPresent() && startKey.get().isBlank()) {
                throw new IllegalArgumentException("Quest start dialogue key cannot be blank");
            }
            if (reminderKey.isPresent() && reminderKey.get().isBlank()) {
                throw new IllegalArgumentException("Quest reminder dialogue key cannot be blank");
            }
            if (completeKey == null || completeKey.isBlank()) {
                throw new IllegalArgumentException("Quest complete dialogue key cannot be blank");
            }
        }

        public String startOrFallback() {
            return startKey.or(() -> reminderKey).orElse(completeKey);
        }

        public String reminderOrFallback() {
            return reminderKey.or(() -> startKey).orElse(completeKey);
        }
    }

    public record ItemReward(Identifier item, int count, Optional<Identifier> buildingId) {
        public static final Codec<ItemReward> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("item").forGetter(ItemReward::item),
                Codec.intRange(1, MAX_ITEM_REWARD_COUNT).optionalFieldOf("count", 1).forGetter(ItemReward::count),
                Identifier.CODEC.optionalFieldOf("building_id").forGetter(ItemReward::buildingId)
        ).apply(i, ItemReward::new));

        public ItemReward(Identifier item, int count) {
            this(item, count, Optional.empty());
        }

        public ItemReward {
            if (item == null) {
                throw new IllegalArgumentException("Reward item is required");
            }
            if (count < 1 || count > MAX_ITEM_REWARD_COUNT) {
                throw new IllegalArgumentException("Reward item count out of range [1.." + MAX_ITEM_REWARD_COUNT + "]: " + count);
            }
            buildingId = buildingId == null ? Optional.empty() : buildingId;
        }
    }

    public record Reward(
            long gold,
            int relationship,
            List<ItemReward> items,
            List<Identifier> notes,
            Map<Season, List<ItemReward>> seasonalItems,
            Optional<RareItemReward> rareItem,
            Optional<String> advancementEvent) {
        public static final Reward NONE = new Reward(0L, 0, List.of(), List.of(), Map.of(), Optional.empty(), Optional.empty());

        public static final Codec<Reward> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.validate(v -> v >= 0L
                        ? DataResult.success(v)
                        : DataResult.error(() -> "Quest reward gold cannot be negative: " + v))
                        .optionalFieldOf("gold", 0L).forGetter(Reward::gold),
                Codec.intRange(0, RelationshipData.MAX_POINTS)
                        .optionalFieldOf("relationship", 0).forGetter(Reward::relationship),
                ItemReward.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Reward::items),
                Identifier.CODEC.listOf().optionalFieldOf("notes", List.of()).forGetter(Reward::notes),
                Codec.unboundedMap(Season.CODEC, ItemReward.CODEC.listOf())
                        .optionalFieldOf("seasonal_items", Map.of()).forGetter(Reward::seasonalItems),
                RareItemReward.CODEC.optionalFieldOf("rare_item").forGetter(Reward::rareItem),
                Codec.STRING.validate(raw -> raw.isBlank()
                        ? DataResult.error(() -> "Quest reward advancement_event cannot be blank")
                        : DataResult.success(raw))
                        .optionalFieldOf("advancement_event").forGetter(Reward::advancementEvent)
        ).apply(i, Reward::new));

        public Reward(long gold, int relationship, List<ItemReward> items) {
            this(gold, relationship, items, List.of(), Map.of(), Optional.empty(), Optional.empty());
        }

        public Reward(long gold, int relationship, List<ItemReward> items, List<Identifier> notes) {
            this(gold, relationship, items, notes, Map.of(), Optional.empty(), Optional.empty());
        }

        public Reward(
                long gold,
                int relationship,
                List<ItemReward> items,
                List<Identifier> notes,
                Map<Season, List<ItemReward>> seasonalItems) {
            this(gold, relationship, items, notes, seasonalItems, Optional.empty(), Optional.empty());
        }

        public Reward(
                long gold,
                int relationship,
                List<ItemReward> items,
                List<Identifier> notes,
                Map<Season, List<ItemReward>> seasonalItems,
                Optional<RareItemReward> rareItem) {
            this(gold, relationship, items, notes, seasonalItems, rareItem, Optional.empty());
        }

        public Reward {
            if (gold < 0L) {
                throw new IllegalArgumentException("Quest reward gold cannot be negative: " + gold);
            }
            if (relationship < 0 || relationship > RelationshipData.MAX_POINTS) {
                throw new IllegalArgumentException("Quest reward relationship out of range: " + relationship);
            }
            items = items == null ? List.of() : List.copyOf(items);
            notes = notes == null ? List.of() : List.copyOf(notes);
            rareItem = rareItem == null ? Optional.empty() : rareItem;
            advancementEvent = advancementEvent == null ? Optional.empty() : advancementEvent;
            if (advancementEvent.isPresent() && advancementEvent.get().isBlank()) {
                throw new IllegalArgumentException("Quest reward advancement_event cannot be blank");
            }
            if (seasonalItems == null || seasonalItems.isEmpty()) {
                seasonalItems = Map.of();
            } else {
                var clean = new java.util.EnumMap<Season, List<ItemReward>>(Season.class);
                for (var entry : seasonalItems.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null && !entry.getValue().isEmpty()) {
                        clean.put(entry.getKey(), List.copyOf(entry.getValue()));
                    }
                }
                seasonalItems = clean.isEmpty() ? Map.of() : Map.copyOf(clean);
            }
        }

        public boolean isEmpty() {
            return gold == 0L && relationship == 0 && items.isEmpty() && notes.isEmpty()
                    && seasonalItems.isEmpty() && rareItem.isEmpty() && advancementEvent.isEmpty();
        }
    }

    private record RawQuest(
            Identifier id,
            Identifier npcId,
            Optional<String> titleKey,
            List<Identifier> requiresQuests,
            int minRelationship,
            Objective objective,
            Dialogues dialogues,
            Reward reward,
            boolean realQuest,
            Reward startReward,
            boolean repeatable,
            boolean autoTrigger,
            List<Identifier> requiresNotQuests,
            List<Season> seasons,
            Optional<TradeLimit> tradeLimit,
            WorldConditions worldConditions
    ) {}
}
