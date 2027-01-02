package harvestfestival.knowledge;

import harvestfestival.knowledge.StatsBookSnapshot.ActiveQuestEntry;
import harvestfestival.knowledge.StatsBookSnapshot.AnimalRelationEntry;
import harvestfestival.knowledge.StatsBookSnapshot.CollectionCategorySnapshot;
import harvestfestival.knowledge.StatsBookSnapshot.CollectionItemEntry;
import harvestfestival.knowledge.StatsBookSnapshot.NoteEntry;
import harvestfestival.knowledge.StatsBookSnapshot.NpcRelationEntry;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/** Pure, client-agnostic model for pagination, search filtering, and aggregation in StatsBookScreen. */
public final class StatsBookModel {
    public static final int COLLECTION_PAGE_SIZE = 112;
    public static final int RELATIONS_PAGE_SIZE = 14;
    public static final int ANIMAL_MAX_HEARTS = 10;
    public static final int NOTES_GRID_PAGE_SIZE = 56;
    public static final int NOTE_TEXT_LINES_PER_PAGE = 14;
    public static final int QUESTS_PAGE_SIZE = 12;
    public static final String UNKNOWN_NPC_TEXT = "???????";
    public static final String LOCKED_NOTE_TITLE = "???";

    private StatsBookModel() {}

    public enum MainTab {
        COLLECTIONS,
        RELATIONS,
        NOTES,
        QUESTS
    }

    public enum RelationsSubTab {
        NPCS,
        ANIMALS
    }

    public enum QuestSubTab {
        ACTIVE,
        COMPLETED
    }

    public record PageSlice<T>(List<T> items, int page, int totalPages) {
        public PageSlice {
            items = List.copyOf(Objects.requireNonNull(items, "items"));
        }

        public boolean hasPrevious() {
            return page > 0;
        }

        public boolean hasNext() {
            return page + 1 < totalPages;
        }
    }

    public record CollectionSummary(int obtainedCount, int totalCount, long totalShipped) {}

    public record ScrollbarMetrics(int thumbY, int thumbHeight) {}

    public static int clampScrollOffset(int offset, int itemCount, int visibleRows) {
        if (visibleRows <= 0 || itemCount <= visibleRows) {
            return 0;
        }
        return Math.clamp(offset, 0, itemCount - visibleRows);
    }

    public static ScrollbarMetrics computeScrollbar(
            int trackY, int trackHeight, int itemCount, int visibleRows, int scrollOffset, int minThumbHeight) {
        if (trackHeight <= 0 || visibleRows <= 0 || itemCount <= visibleRows) {
            return new ScrollbarMetrics(trackY, Math.max(0, trackHeight));
        }
        int minThumb = Math.min(Math.max(1, minThumbHeight), trackHeight);
        int rawThumb = (int) Math.round((double) visibleRows * trackHeight / itemCount);
        int thumbHeight = Math.clamp(rawThumb, minThumb, trackHeight);
        int maxScroll = itemCount - visibleRows;
        int clampedOffset = Math.clamp(scrollOffset, 0, maxScroll);
        int travel = Math.max(0, trackHeight - thumbHeight);
        int thumbY = trackY + (maxScroll == 0 ? 0 : (int) Math.round((double) clampedOffset * travel / maxScroll));
        return new ScrollbarMetrics(thumbY, thumbHeight);
    }

    /** Computes the scroll offset corresponding to dragging a scrollbar thumb center to {@code mouseY}. */
    public static int scrollOffsetForThumbDrag(
            int trackY, int trackHeight, int itemCount, int visibleRows, int minThumbHeight, double mouseY) {
        if (trackHeight <= 0 || visibleRows <= 0 || itemCount <= visibleRows) {
            return 0;
        }
        ScrollbarMetrics metrics = computeScrollbar(trackY, trackHeight, itemCount, visibleRows, 0, minThumbHeight);
        int maxScroll = Math.max(0, itemCount - visibleRows);
        int travel = Math.max(1, trackHeight - metrics.thumbHeight());
        double clamped = Math.clamp(mouseY - trackY - (metrics.thumbHeight() / 2.0D), 0.0D, travel);
        return Math.clamp((int) Math.round((clamped / travel) * maxScroll), 0, maxScroll);
    }

    public static <T> PageSlice<T> paginate(List<T> source, int requestedPage, int pageSize) {
        Objects.requireNonNull(source, "source");
        if (pageSize <= 0) {
            throw new IllegalArgumentException("pageSize must be positive: " + pageSize);
        }
        if (source.isEmpty()) {
            return new PageSlice<>(List.of(), 0, 1);
        }
        int totalPages = (source.size() + pageSize - 1) / pageSize;
        int clampedPage = Math.max(0, Math.min(requestedPage, totalPages - 1));
        int from = clampedPage * pageSize;
        int to = Math.min(source.size(), from + pageSize);
        return new PageSlice<>(source.subList(from, to), clampedPage, totalPages);
    }

    public static List<CollectionItemEntry> filterCollection(
            List<CollectionItemEntry> items,
            String rawQuery,
            Function<CollectionItemEntry, String> displayNameResolver) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(displayNameResolver, "displayNameResolver");
        if (rawQuery == null || rawQuery.isBlank()) {
            return List.copyOf(items);
        }
        return items.stream()
                .filter(entry -> matchesSearch(entry, displayNameResolver.apply(entry), rawQuery))
                .toList();
    }

    public static boolean isPriceRevealed(CollectionItemEntry entry) {
        Objects.requireNonNull(entry, "entry");
        return entry.shippedCount() > 0L && entry.sellValue() > 0L;
    }

    public static boolean matchesSearch(CollectionItemEntry entry, String displayName, String rawQuery) {
        Objects.requireNonNull(entry, "entry");
        if (rawQuery == null || rawQuery.isBlank()) {
            return true;
        }
        if (!entry.obtained()) {
            return false;
        }
        String query = rawQuery.trim().toLowerCase(Locale.ROOT);
        if (query.startsWith("<=")) {
            return isPriceRevealed(entry) && matchesPrice(query.substring(2), limit -> entry.sellValue() <= limit);
        }
        if (query.startsWith(">=")) {
            return isPriceRevealed(entry) && matchesPrice(query.substring(2), limit -> entry.sellValue() >= limit);
        }
        if (query.startsWith("=")) {
            return isPriceRevealed(entry) && matchesPrice(query.substring(1), limit -> entry.sellValue() == limit);
        }
        if (query.startsWith("<")) {
            return isPriceRevealed(entry) && matchesPrice(query.substring(1), limit -> entry.sellValue() < limit);
        }
        if (query.startsWith(">")) {
            return isPriceRevealed(entry) && matchesPrice(query.substring(1), limit -> entry.sellValue() > limit);
        }
        if (query.startsWith("@")) {
            String modNeedle = query.substring(1).trim();
            return entry.itemId().getNamespace().toLowerCase(Locale.ROOT).contains(modNeedle);
        }
        String nameLower = displayName == null ? "" : displayName.toLowerCase(Locale.ROOT);
        String pathLower = entry.itemId().getPath().toLowerCase(Locale.ROOT);
        return nameLower.contains(query) || pathLower.contains(query);
    }

    public static CollectionSummary collectionSummary(CollectionCategorySnapshot category) {
        Objects.requireNonNull(category, "category");
        int obtained = 0;
        long shipped = 0L;
        for (CollectionItemEntry item : category.items()) {
            if (item.obtained()) {
                obtained++;
            }
            shipped = saturatingAdd(shipped, item.shippedCount());
        }
        return new CollectionSummary(obtained, category.items().size(), shipped);
    }

    public static String relationDisplayName(NpcRelationEntry entry, Function<String, String> translator) {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(translator, "translator");
        return entry.met() ? translator.apply(entry.nameKey()) : UNKNOWN_NPC_TEXT;
    }

    public static String animalDisplayName(AnimalRelationEntry entry, Function<String, String> translator) {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(translator, "translator");
        if (!entry.customName().isBlank()) {
            return entry.customName();
        }
        return translator.apply("entity.harvestfestival." + entry.species().getSerializedName());
    }

    public static List<NoteCategory> noteCategories() {
        return List.of(NoteCategory.FARMING, NoteCategory.ACTIVITIES, NoteCategory.TOWNSHIP, NoteCategory.OTHER);
    }

    public static List<NoteEntry> filterNotesByCategory(List<NoteEntry> notes, NoteCategory category) {
        Objects.requireNonNull(notes, "notes");
        Objects.requireNonNull(category, "category");
        return notes.stream()
                .filter(entry -> entry.category() == category)
                .filter(entry -> !entry.secret() || entry.learned())
                .toList();
    }

    public static List<NoteEntry> filterNotes(
            List<NoteEntry> notes,
            NoteCategory category,
            String rawQuery,
            Function<NoteEntry, String> titleResolver) {
        Objects.requireNonNull(titleResolver, "titleResolver");
        List<NoteEntry> byCategory = filterNotesByCategory(notes, category);
        if (rawQuery == null || rawQuery.isBlank()) {
            return byCategory;
        }
        String query = rawQuery.trim().toLowerCase(Locale.ROOT);
        return byCategory.stream()
                .filter(entry -> {
                    if (!entry.learned()) {
                        return false;
                    }
                    String title = titleResolver.apply(entry);
                    String titleLower = title == null ? "" : title.toLowerCase(Locale.ROOT);
                    String pathLower = entry.id().getPath().toLowerCase(Locale.ROOT);
                    return titleLower.contains(query) || pathLower.contains(query);
                })
                .toList();
    }

    public static String noteDisplayTitle(NoteEntry entry, Function<String, String> translator) {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(translator, "translator");
        return entry.learned() ? translator.apply(entry.titleKey()) : LOCKED_NOTE_TITLE;
    }

    public static int unreadNoteCount(List<NoteEntry> notes) {
        Objects.requireNonNull(notes, "notes");
        int count = 0;
        for (NoteEntry entry : notes) {
            if (entry.isUnread()) {
                count++;
            }
        }
        return count;
    }

    public static int unreadNoteCount(List<NoteEntry> notes, NoteCategory category) {
        Objects.requireNonNull(notes, "notes");
        Objects.requireNonNull(category, "category");
        int count = 0;
        for (NoteEntry entry : notes) {
            if (entry.category() == category && entry.isUnread()) {
                count++;
            }
        }
        return count;
    }

    public static List<ActiveQuestEntry> selectQuests(StatsBookSnapshot snapshot, QuestSubTab subTab) {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(subTab, "subTab");
        return subTab == QuestSubTab.COMPLETED ? snapshot.completedQuests() : snapshot.quests();
    }

    public static <L> PageSlice<L> paginateNoteLines(List<L> wrappedLines, int requestedTextPage) {
        return paginate(wrappedLines, requestedTextPage, NOTE_TEXT_LINES_PER_PAGE);
    }

    private static boolean matchesPrice(String raw, java.util.function.LongPredicate predicate) {
        try {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                return false;
            }
            return predicate.test(Long.parseLong(trimmed));
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private static long saturatingAdd(long a, long b) {
        if (b <= 0L) {
            return a;
        }
        if (a > Long.MAX_VALUE - b) {
            return Long.MAX_VALUE;
        }
        return a + b;
    }
}
