package harvestfestival.npcs;

import harvestfestival.player.RelationshipData;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Pure state model for NpcChatScreen supporting progressive text reveal, pagination, 5-heart display, and options. */
public final class NpcChatModel {
    public static final int MAX_LINES_PER_PAGE = 4;
    public static final int MAX_VISIBLE_OPTIONS = 5;
    public static final int DISPLAY_HEART_SLOTS = 5;
    public static final double DEFAULT_CHARS_PER_TICK = 1.5D;

    public enum HeartFill {
        EMPTY,
        HALF,
        FULL
    }

    public enum Mode {
        DIALOGUE,
        SELECTION
    }

    public enum AdvanceResult {
        REVEALED_PAGE,
        ADVANCED_PAGE,
        CLOSED
    }

    private final double charsPerTick;
    private Mode mode;
    private List<List<String>> pages = List.of(List.of());
    private int pageIndex;
    private double revealedChars;
    private String promptKey = "";
    private List<NpcSelectionOption> options = List.of();
    private int selectedIndex;
    private int scrollOffset;

    public NpcChatModel(List<List<String>> pages) {
        this(pages, DEFAULT_CHARS_PER_TICK);
    }

    public NpcChatModel(List<List<String>> pages, double charsPerTick) {
        this.charsPerTick = charsPerTick > 0.0D ? charsPerTick : DEFAULT_CHARS_PER_TICK;
        setDialoguePages(pages);
    }

    private NpcChatModel(String promptKey, List<NpcSelectionOption> options, double charsPerTick) {
        this.charsPerTick = charsPerTick > 0.0D ? charsPerTick : DEFAULT_CHARS_PER_TICK;
        setSelection(promptKey, options);
    }

    public static NpcChatModel selection(String promptKey, List<NpcSelectionOption> options) {
        return new NpcChatModel(promptKey, options, DEFAULT_CHARS_PER_TICK);
    }

    public static NpcChatModel selection(String promptKey, List<NpcSelectionOption> options, double charsPerTick) {
        return new NpcChatModel(promptKey, options, charsPerTick);
    }

    public void setDialoguePages(List<List<String>> newPages) {
        this.mode = Mode.DIALOGUE;
        this.pages = sanitizePages(newPages);
        this.pageIndex = 0;
        this.revealedChars = 0.0D;
    }

    public void setDialoguePagesKeepingProgress(List<List<String>> newPages) {
        boolean wasRevealed = isCurrentPageRevealed();
        this.mode = Mode.DIALOGUE;
        this.pages = sanitizePages(newPages);
        this.pageIndex = Math.clamp(this.pageIndex, 0, Math.max(0, this.pages.size() - 1));
        int total = currentPageTotalChars();
        this.revealedChars = wasRevealed ? total : Math.min(this.revealedChars, total);
    }

    public void setOptions(List<NpcSelectionOption> newOptions) {
        this.options = newOptions == null ? List.of() : List.copyOf(newOptions);
        if (this.options.isEmpty()) {
            this.selectedIndex = 0;
            this.scrollOffset = 0;
            return;
        }
        this.selectedIndex = Math.clamp(this.selectedIndex, 0, this.options.size() - 1);
        ensureSelectedVisible();
    }

    public void setSelection(String promptKey, List<NpcSelectionOption> options) {
        this.mode = Mode.SELECTION;
        this.promptKey = promptKey == null ? "" : promptKey;
        this.options = options == null ? List.of() : List.copyOf(options);
        this.selectedIndex = 0;
        this.scrollOffset = 0;
    }

    private static List<List<String>> sanitizePages(List<List<String>> rawPages) {
        if (rawPages == null || rawPages.isEmpty()) {
            return List.of(List.of());
        }
        List<List<String>> copy = new ArrayList<>(rawPages.size());
        for (List<String> page : rawPages) {
            if (page == null) {
                copy.add(List.of());
            } else {
                List<String> lines = new ArrayList<>(page.size());
                for (String line : page) {
                    lines.add(line == null ? "" : line);
                }
                copy.add(List.copyOf(lines));
            }
        }
        return List.copyOf(copy);
    }

    public Mode mode() {
        return mode;
    }

    public int pageIndex() {
        return pageIndex;
    }

    public int pageCount() {
        return pages.size();
    }

    public boolean hasNextPage() {
        return pageIndex + 1 < pages.size();
    }

    public List<String> currentPageLines() {
        return pages.get(Math.clamp(pageIndex, 0, pages.size() - 1));
    }

    public int currentPageTotalChars() {
        int total = 0;
        for (String line : currentPageLines()) {
            total += line.length();
        }
        return total;
    }

    public void tick() {
        if (mode != Mode.DIALOGUE) {
            return;
        }
        int total = currentPageTotalChars();
        if (revealedChars < total) {
            revealedChars = Math.min(total, revealedChars + charsPerTick);
        }
    }

    public boolean isCurrentPageRevealed() {
        return revealedChars >= currentPageTotalChars();
    }

    public int visibleCharCount(float partialTick) {
        int total = currentPageTotalChars();
        if (isCurrentPageRevealed()) {
            return total;
        }
        float clampedPartial = Math.clamp(partialTick, 0.0F, 1.0F);
        return (int) Math.floor(Math.min(total, revealedChars + clampedPartial * charsPerTick));
    }

    public String visibleLineText(int lineIndex, int visibleTotalChars) {
        List<String> lines = currentPageLines();
        if (lineIndex < 0 || lineIndex >= lines.size() || visibleTotalChars <= 0) {
            return "";
        }
        int remaining = visibleTotalChars;
        for (int i = 0; i < lineIndex; i++) {
            remaining -= lines.get(i).length();
            if (remaining <= 0) {
                return "";
            }
        }
        String line = lines.get(lineIndex);
        if (remaining >= line.length()) {
            return line;
        }
        int end = remaining;
        if (end > 0 && end < line.length() && Character.isHighSurrogate(line.charAt(end - 1))) {
            end++;
        }
        return line.substring(0, Math.min(end, line.length()));
    }

    public AdvanceResult advance() {
        if (!isCurrentPageRevealed()) {
            revealedChars = currentPageTotalChars();
            return AdvanceResult.REVEALED_PAGE;
        }
        if (pageIndex + 1 < pages.size()) {
            pageIndex++;
            revealedChars = 0.0D;
            return AdvanceResult.ADVANCED_PAGE;
        }
        return AdvanceResult.CLOSED;
    }

    public boolean previousPage() {
        if (!isCurrentPageRevealed()) {
            revealedChars = currentPageTotalChars();
            return false;
        }
        if (pageIndex > 0) {
            pageIndex--;
            revealedChars = currentPageTotalChars();
            return true;
        }
        return false;
    }

    public String promptKey() {
        return promptKey;
    }

    public List<NpcSelectionOption> options() {
        return options;
    }

    public boolean hasOptions() {
        return !options.isEmpty();
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    public int scrollOffset() {
        return scrollOffset;
    }

    public boolean canScrollUp() {
        return scrollOffset > 0;
    }

    public boolean canScrollDown() {
        return scrollOffset + MAX_VISIBLE_OPTIONS < options.size();
    }

    public List<NpcSelectionOption> visibleOptions() {
        if (options.isEmpty()) {
            return List.of();
        }
        int toIndex = Math.min(options.size(), scrollOffset + MAX_VISIBLE_OPTIONS);
        return options.subList(scrollOffset, toIndex);
    }

    public void moveSelection(int delta) {
        if (options.isEmpty()) {
            return;
        }
        int size = options.size();
        selectedIndex = ((selectedIndex + delta) % size + size) % size;
        ensureSelectedVisible();
    }

    public Optional<NpcSelectionOption> selectIndex(int index) {
        if (index < 0 || index >= options.size()) {
            return Optional.empty();
        }
        selectedIndex = index;
        ensureSelectedVisible();
        NpcSelectionOption chosen = options.get(selectedIndex);
        return chosen.enabled() ? Optional.of(chosen) : Optional.empty();
    }

    public Optional<NpcSelectionOption> selectNumberShortcut(int numberOneBased) {
        if (numberOneBased < 1 || numberOneBased > 9) {
            return Optional.empty();
        }
        return selectIndex(numberOneBased - 1);
    }

    public boolean hoverVisibleRow(int visibleRow) {
        if (visibleRow < 0 || visibleRow >= MAX_VISIBLE_OPTIONS) {
            return false;
        }
        int index = scrollOffset + visibleRow;
        if (index >= options.size()) {
            return false;
        }
        selectedIndex = index;
        return true;
    }

    public Optional<NpcSelectionOption> confirmSelected() {
        if (options.isEmpty() || selectedIndex < 0 || selectedIndex >= options.size()) {
            return Optional.empty();
        }
        NpcSelectionOption chosen = options.get(selectedIndex);
        return chosen.enabled() ? Optional.of(chosen) : Optional.empty();
    }

    private void ensureSelectedVisible() {
        if (selectedIndex < scrollOffset) {
            scrollOffset = selectedIndex;
        } else if (selectedIndex >= scrollOffset + MAX_VISIBLE_OPTIONS) {
            scrollOffset = selectedIndex - MAX_VISIBLE_OPTIONS + 1;
        }
        int maxOffset = Math.max(0, options.size() - MAX_VISIBLE_OPTIONS);
        scrollOffset = Math.clamp(scrollOffset, 0, maxOffset);
    }

    public static String stripSelectionPrefix(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        if (raw.startsWith("@")) {
            return raw.substring(1).stripLeading();
        }
        return raw;
    }

    public static int computeActionButtonsBaseY(int boxY, int boxVisualRight, int headerRight, int maxButtonWidth) {
        Objects.checkIndex(0, 1);
        return (boxVisualRight - maxButtonWidth >= headerRight + 6) ? (boxY - 22) : (boxY - 48);
    }

    public record FooterFit(int footerWidth, float textScale) {}

    public static FooterFit computeFooterFit(
            int dialogueWidth, int screenWidth, int hintWidth, int pageReserve) {
        int minWidth = Math.max(80, dialogueWidth - 20);
        int maxWidth = Math.min(Math.max(minWidth, screenWidth - 16), Math.max(dialogueWidth, minWidth));
        int neededWidth = hintWidth + pageReserve + 16;
        int footerWidth = Math.max(minWidth, Math.min(maxWidth, neededWidth));
        int availableHintWidth = Math.max(40, (footerWidth - 14) - pageReserve);
        float textScale = hintWidth > availableHintWidth
                ? Math.max(0.65F, (float) availableHintWidth / (float) hintWidth)
                : 1.0F;
        return new FooterFit(footerWidth, textScale);
    }

    public static List<HeartFill> displayHeartsForPoints(int relationshipPoints) {
        int halfHearts = RelationshipData.heartsFor(relationshipPoints);
        List<HeartFill> slots = new ArrayList<>(DISPLAY_HEART_SLOTS);
        for (int slot = 0; slot < DISPLAY_HEART_SLOTS; slot++) {
            int fullThreshold = (slot + 1) * 2;
            if (halfHearts >= fullThreshold) {
                slots.add(HeartFill.FULL);
            } else if (halfHearts == fullThreshold - 1) {
                slots.add(HeartFill.HALF);
            } else {
                slots.add(HeartFill.EMPTY);
            }
        }
        return List.copyOf(slots);
    }
}
