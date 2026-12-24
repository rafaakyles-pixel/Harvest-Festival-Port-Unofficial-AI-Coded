package harvestfestival.knowledge;

import harvestfestival.npcs.NpcDefinition;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.PlayerTracking;
import harvestfestival.player.RelationStatus;
import harvestfestival.player.RelationshipData;
import harvestfestival.player.TrackingData;
import harvestfestival.quests.PlayerQuests;
import harvestfestival.quests.QuestDefinition;
import harvestfestival.quests.QuestRegistry;
import harvestfestival.shipping.ShippingValueService;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Authoritative server snapshot sent to open the client Book of Statistics screen. */
public record StatsBookSnapshot(
        List<CollectionCategorySnapshot> categories,
        List<NpcRelationEntry> relations,
        List<ActiveQuestEntry> quests,
        List<NoteEntry> notes,
        List<ActiveQuestEntry> completedQuests
) {
    private static final Identifier FEATHER_ICON = Identifier.withDefaultNamespace("feather");

    public static final StreamCodec<ByteBuf, StatsBookSnapshot> STREAM_CODEC = StreamCodec.composite(
            CollectionCategorySnapshot.STREAM_CODEC.apply(ByteBufCodecs.list()),
            StatsBookSnapshot::categories,
            NpcRelationEntry.STREAM_CODEC.apply(ByteBufCodecs.list()),
            StatsBookSnapshot::relations,
            ActiveQuestEntry.STREAM_CODEC.apply(ByteBufCodecs.list()),
            StatsBookSnapshot::quests,
            NoteEntry.STREAM_CODEC.apply(ByteBufCodecs.list()),
            StatsBookSnapshot::notes,
            ActiveQuestEntry.STREAM_CODEC.apply(ByteBufCodecs.list()),
            StatsBookSnapshot::completedQuests,
            StatsBookSnapshot::new);

    public StatsBookSnapshot(
            List<CollectionCategorySnapshot> categories,
            List<NpcRelationEntry> relations,
            List<ActiveQuestEntry> quests) {
        this(categories, relations, quests, List.of(), List.of());
    }

    public StatsBookSnapshot(
            List<CollectionCategorySnapshot> categories,
            List<NpcRelationEntry> relations,
            List<ActiveQuestEntry> quests,
            List<NoteEntry> notes) {
        this(categories, relations, quests, notes, List.of());
    }

    public StatsBookSnapshot {
        categories = List.copyOf(Objects.requireNonNull(categories, "categories"));
        relations = List.copyOf(Objects.requireNonNull(relations, "relations"));
        quests = List.copyOf(Objects.requireNonNull(quests, "quests"));
        notes = List.copyOf(Objects.requireNonNull(notes, "notes"));
        completedQuests = List.copyOf(Objects.requireNonNull(completedQuests, "completedQuests"));
    }

    public StatsBookSnapshot withNoteMarkedRead(Identifier noteId) {
        if (noteId == null || notes.isEmpty()) {
            return this;
        }
        boolean changed = false;
        List<NoteEntry> updated = new ArrayList<>(notes.size());
        for (NoteEntry entry : notes) {
            if (entry.id().equals(noteId) && entry.learned() && !entry.read()) {
                updated.add(entry.asRead());
                changed = true;
            } else {
                updated.add(entry);
            }
        }
        return changed ? new StatsBookSnapshot(categories, relations, quests, updated, completedQuests) : this;
    }

    public static StatsBookSnapshot capture(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        TrackingData tracking = PlayerTracking.get(player);
        ShippingValueService shippingValues = ShippingValueService.get();
        List<Holder.Reference<Item>> items = BuiltInRegistries.ITEM.listElements()
                .filter(holder -> holder.value() != Items.AIR)
                .sorted(Comparator.comparing(holder -> holder.key().identifier().toString()))
                .toList();

        List<CollectionCategorySnapshot> categories = buildCategories(
                StatsCollectionRegistry.INSTANCE.categories(),
                items,
                holder -> holder.key().identifier(),
                Holder::is,
                holder -> shippingValues.getSellValue(new ItemStack(holder.value())),
                tracking);

        List<NpcDefinition> npcDefinitions = NpcRegistry.INSTANCE.ids().stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .map(NpcRegistry.INSTANCE::get)
                .flatMap(Optional::stream)
                .toList();
        List<NpcRelationEntry> relations = buildRelations(npcDefinitions, PlayerRelationships.get(player));

        var questProgress = PlayerQuests.get(player);
        Function<Identifier, String> npcNameResolver = npcId -> NpcRegistry.INSTANCE.get(npcId)
                .map(NpcDefinition::nameKey)
                .orElseGet(() -> CalendarSnapshot.npcNameKey(npcId));

        List<QuestDefinition> activeQuestDefs = questProgress.active().stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .map(QuestRegistry.INSTANCE::get)
                .flatMap(Optional::stream)
                .filter(def -> def.requiresNotQuests().stream().noneMatch(questProgress::isCompleted))
                .toList();
        List<ActiveQuestEntry> quests = buildQuests(
                activeQuestDefs,
                npcNameResolver,
                def -> resolveQuestIcon(def, items));

        List<QuestDefinition> completedQuestDefs = questProgress.completed().stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .map(QuestRegistry.INSTANCE::get)
                .flatMap(Optional::stream)
                .toList();
        List<ActiveQuestEntry> completedQuests = buildCompletedQuests(
                completedQuestDefs,
                npcNameResolver,
                def -> resolveQuestIcon(def, items));

        List<NoteEntry> notes = buildNotes(NoteRegistry.INSTANCE.all(), tracking);

        return new StatsBookSnapshot(categories, relations, quests, notes, completedQuests);
    }

    public static <T> List<CollectionCategorySnapshot> buildCategories(
            List<StatsCollectionCategory> definitions,
            Collection<T> candidates,
            Function<T, Identifier> idExtractor,
            java.util.function.BiPredicate<T, TagKey<Item>> tagMatcher,
            ToLongFunction<T> sellValueResolver,
            TrackingData tracking) {
        Objects.requireNonNull(definitions, "definitions");
        Objects.requireNonNull(candidates, "candidates");
        Objects.requireNonNull(idExtractor, "idExtractor");
        Objects.requireNonNull(tagMatcher, "tagMatcher");
        Objects.requireNonNull(sellValueResolver, "sellValueResolver");
        Objects.requireNonNull(tracking, "tracking");

        List<T> sortedCandidates = candidates.stream()
                .sorted(Comparator.comparing(c -> idExtractor.apply(c).toString()))
                .toList();

        List<CollectionCategorySnapshot> snapshots = new ArrayList<>(definitions.size());
        for (StatsCollectionCategory category : definitions) {
            List<CollectionItemEntry> entries = new ArrayList<>();
            for (T candidate : sortedCandidates) {
                Identifier itemId = idExtractor.apply(candidate);
                boolean excluded = category.excludeTags().stream().anyMatch(tag -> tagMatcher.test(candidate, tag));
                if (excluded) {
                    continue;
                }
                long sellValue = Math.max(0L, sellValueResolver.applyAsLong(candidate));
                boolean matchesPriced = category.includePricedItems() && sellValue > 0L;
                boolean matchesTag = category.itemTags().stream().anyMatch(tag -> tagMatcher.test(candidate, tag));
                if (!matchesPriced && !matchesTag) {
                    continue;
                }
                entries.add(new CollectionItemEntry(
                        itemId,
                        sellValue,
                        tracking.hasObtained(itemId),
                        tracking.shippedCount(itemId)));
            }
            snapshots.add(new CollectionCategorySnapshot(
                    category.id(),
                    category.titleKey(),
                    category.iconItem(),
                    entries));
        }
        return List.copyOf(snapshots);
    }

    public static List<NpcRelationEntry> buildRelations(
            Collection<NpcDefinition> definitions,
            RelationshipData relationships) {
        Objects.requireNonNull(definitions, "definitions");
        Objects.requireNonNull(relationships, "relationships");

        return definitions.stream()
                .sorted(Comparator.comparing(def -> def.id().toString()))
                .map(def -> {
                    Identifier npcId = def.id();
                    return new NpcRelationEntry(
                            npcId,
                            def.nameKey(),
                            relationships.points(npcId),
                            relationships.hearts(npcId),
                            relationships.hasStatus(npcId, RelationStatus.MET),
                            relationships.hasStatus(npcId, RelationStatus.TALKED),
                            relationships.hasStatus(npcId, RelationStatus.GIFTED),
                            relationships.hasStatus(npcId, RelationStatus.MARRIED),
                            def.marriageCandidate());
                })
                .toList();
    }

    public static List<ActiveQuestEntry> buildQuests(
            Collection<QuestDefinition> activeQuests,
            Function<Identifier, String> npcNameKeyResolver,
            Function<QuestDefinition, Identifier> iconResolver) {
        return buildQuestEntries(activeQuests, npcNameKeyResolver, iconResolver, false);
    }

    public static List<ActiveQuestEntry> buildCompletedQuests(
            Collection<QuestDefinition> completedQuests,
            Function<Identifier, String> npcNameKeyResolver,
            Function<QuestDefinition, Identifier> iconResolver) {
        List<QuestDefinition> realCompleted = Objects.requireNonNull(completedQuests, "completedQuests").stream()
                .filter(QuestDefinition::realQuest)
                .toList();
        return buildQuestEntries(realCompleted, npcNameKeyResolver, iconResolver, true);
    }

    private static List<ActiveQuestEntry> buildQuestEntries(
            Collection<QuestDefinition> quests,
            Function<Identifier, String> npcNameKeyResolver,
            Function<QuestDefinition, Identifier> iconResolver,
            boolean completed) {
        Objects.requireNonNull(quests, "quests");
        Objects.requireNonNull(npcNameKeyResolver, "npcNameKeyResolver");
        Objects.requireNonNull(iconResolver, "iconResolver");

        return quests.stream()
                .sorted(Comparator.comparing(def -> def.id().toString()))
                .map(def -> new ActiveQuestEntry(
                        def.id(),
                        def.npcId(),
                        npcNameKeyResolver.apply(def.npcId()),
                        def.titleKey(),
                        completed ? def.dialogues().completeKey() : def.dialogues().reminderOrFallback(),
                        iconResolver.apply(def)))
                .toList();
    }

    public static List<NoteEntry> buildNotes(
            Collection<NoteDefinition> definitions,
            TrackingData tracking) {
        Objects.requireNonNull(definitions, "definitions");
        Objects.requireNonNull(tracking, "tracking");

        return definitions.stream()
                .sorted(Comparator.comparingInt(NoteDefinition::order)
                        .thenComparing(def -> def.id().toString()))
                .filter(def -> !def.secret() || tracking.hasLearnedNote(def.id()))
                .map(def -> {
                    boolean learned = tracking.hasLearnedNote(def.id());
                    boolean read = learned && tracking.hasReadNote(def.id());
                    return new NoteEntry(
                            def.id(),
                            def.category(),
                            def.titleKey(),
                            def.textKey(),
                            def.icon(),
                            def.secret(),
                            learned,
                            read);
                })
                .toList();
    }

    private static Identifier resolveQuestIcon(QuestDefinition def, List<Holder.Reference<Item>> sortedItems) {
        if (def.objective().type() == QuestDefinition.ObjectiveType.DELIVER && def.objective().item().isPresent()) {
            QuestDefinition.ItemMatcher matcher = def.objective().item().get();
            if (matcher.item().isPresent()) {
                return matcher.item().get();
            }
            if (matcher.tag().isPresent()) {
                TagKey<Item> tag = matcher.tag().get();
                for (Holder.Reference<Item> holder : sortedItems) {
                    if (holder.is(tag)) {
                        return holder.key().identifier();
                    }
                }
            }
        }
        return FEATHER_ICON;
    }

    public record CollectionItemEntry(
            Identifier itemId,
            long sellValue,
            boolean obtained,
            long shippedCount
    ) {
        public static final StreamCodec<ByteBuf, CollectionItemEntry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                CollectionItemEntry::itemId,
                ByteBufCodecs.VAR_LONG,
                CollectionItemEntry::sellValue,
                ByteBufCodecs.BOOL,
                CollectionItemEntry::obtained,
                ByteBufCodecs.VAR_LONG,
                CollectionItemEntry::shippedCount,
                CollectionItemEntry::new);

        public CollectionItemEntry {
            Objects.requireNonNull(itemId, "itemId");
            if (sellValue < 0L) {
                sellValue = 0L;
            }
            if (shippedCount < 0L) {
                shippedCount = 0L;
            }
        }
    }

    public record CollectionCategorySnapshot(
            Identifier id,
            String titleKey,
            Identifier iconItem,
            List<CollectionItemEntry> items
    ) {
        public static final StreamCodec<ByteBuf, CollectionCategorySnapshot> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                CollectionCategorySnapshot::id,
                ByteBufCodecs.STRING_UTF8,
                CollectionCategorySnapshot::titleKey,
                Identifier.STREAM_CODEC,
                CollectionCategorySnapshot::iconItem,
                CollectionItemEntry.STREAM_CODEC.apply(ByteBufCodecs.list()),
                CollectionCategorySnapshot::items,
                CollectionCategorySnapshot::new);

        public CollectionCategorySnapshot {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(titleKey, "titleKey");
            Objects.requireNonNull(iconItem, "iconItem");
            items = List.copyOf(Objects.requireNonNull(items, "items"));
        }
    }

    public record NpcRelationEntry(
            Identifier npcId,
            String nameKey,
            int points,
            int hearts,
            boolean met,
            boolean talked,
            boolean gifted,
            boolean married,
            boolean marriageCandidate
    ) {
        public static final StreamCodec<ByteBuf, NpcRelationEntry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                NpcRelationEntry::npcId,
                ByteBufCodecs.STRING_UTF8,
                NpcRelationEntry::nameKey,
                ByteBufCodecs.VAR_INT,
                NpcRelationEntry::points,
                ByteBufCodecs.VAR_INT,
                NpcRelationEntry::hearts,
                ByteBufCodecs.BOOL,
                NpcRelationEntry::met,
                ByteBufCodecs.BOOL,
                NpcRelationEntry::talked,
                ByteBufCodecs.BOOL,
                NpcRelationEntry::gifted,
                ByteBufCodecs.BOOL,
                NpcRelationEntry::married,
                ByteBufCodecs.BOOL,
                NpcRelationEntry::marriageCandidate,
                NpcRelationEntry::new);

        public NpcRelationEntry {
            Objects.requireNonNull(npcId, "npcId");
            Objects.requireNonNull(nameKey, "nameKey");
            if (points < 0) {
                points = 0;
            }
            hearts = Math.max(0, Math.min(RelationshipData.MAX_HEARTS, hearts));
        }
    }

    public record ActiveQuestEntry(
            Identifier questId,
            Identifier npcId,
            String npcNameKey,
            String titleKey,
            String descriptionKey,
            Identifier iconItem
    ) {
        public static final StreamCodec<ByteBuf, ActiveQuestEntry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                ActiveQuestEntry::questId,
                Identifier.STREAM_CODEC,
                ActiveQuestEntry::npcId,
                ByteBufCodecs.STRING_UTF8,
                ActiveQuestEntry::npcNameKey,
                ByteBufCodecs.STRING_UTF8,
                ActiveQuestEntry::titleKey,
                ByteBufCodecs.STRING_UTF8,
                ActiveQuestEntry::descriptionKey,
                Identifier.STREAM_CODEC,
                ActiveQuestEntry::iconItem,
                ActiveQuestEntry::new);

        public ActiveQuestEntry {
            Objects.requireNonNull(questId, "questId");
            Objects.requireNonNull(npcId, "npcId");
            Objects.requireNonNull(npcNameKey, "npcNameKey");
            Objects.requireNonNull(titleKey, "titleKey");
            Objects.requireNonNull(descriptionKey, "descriptionKey");
            Objects.requireNonNull(iconItem, "iconItem");
        }
    }

    public record NoteEntry(
            Identifier id,
            NoteCategory category,
            String titleKey,
            String textKey,
            NoteIcon icon,
            boolean secret,
            boolean learned,
            boolean read
    ) {
        public static final StreamCodec<ByteBuf, NoteEntry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                NoteEntry::id,
                NoteCategory.STREAM_CODEC,
                NoteEntry::category,
                ByteBufCodecs.STRING_UTF8,
                NoteEntry::titleKey,
                ByteBufCodecs.STRING_UTF8,
                NoteEntry::textKey,
                NoteIcon.STREAM_CODEC,
                NoteEntry::icon,
                ByteBufCodecs.BOOL,
                NoteEntry::secret,
                ByteBufCodecs.BOOL,
                NoteEntry::learned,
                ByteBufCodecs.BOOL,
                NoteEntry::read,
                NoteEntry::new);

        public NoteEntry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(category, "category");
            Objects.requireNonNull(titleKey, "titleKey");
            Objects.requireNonNull(textKey, "textKey");
            Objects.requireNonNull(icon, "icon");
            if (!learned) {
                read = false;
            }
        }

        public boolean isUnread() {
            return learned && !read;
        }

        public NoteEntry asRead() {
            if (!learned || read) {
                return this;
            }
            return new NoteEntry(id, category, titleKey, textKey, icon, secret, true, true);
        }
    }
}
