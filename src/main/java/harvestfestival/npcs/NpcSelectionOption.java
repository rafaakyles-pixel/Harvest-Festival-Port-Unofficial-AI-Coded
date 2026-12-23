package harvestfestival.npcs;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Extensible option entry displayed in the NPC response/action panel above the dialogue box. */
public record NpcSelectionOption(
        String id,
        ActionKind kind,
        String labelKey,
        String tooltipKey,
        boolean enabled,
        String requiredItemId,
        int ownedCount,
        int requiredCount,
        String requirementLabelKey
) {
    public static final String ID_OPEN_SHOP = "open_shop";
    public static final String ID_OPEN_SHOP_SELL = "open_shop_sell";
    public static final String ID_SHOP_CLOSED = "shop_closed";
    public static final String ID_CHAT = "chat";
    public static final String ID_QUEST = "quest";
    public static final String ID_QUEST_REMINDER = "quest_reminder";
    public static final String ID_INFO = "info";
    public static final String ID_GIFT = "gift";

    public enum ActionKind {
        OPEN_SHOP,
        OPEN_SHOP_SELL,
        SHOP_CLOSED,
        CHAT,
        QUEST,
        QUEST_REMINDER,
        INFO,
        GIFT,
        SERVER_ACTION;

        private static final ActionKind[] VALUES = values();

        static ActionKind fromOrdinal(int ordinal) {
            if (ordinal < 0 || ordinal >= VALUES.length) {
                return SERVER_ACTION;
            }
            return VALUES[ordinal];
        }
    }

    public NpcSelectionOption(String id, ActionKind kind, String labelKey, String tooltipKey) {
        this(id, kind, labelKey, tooltipKey, true, "", 0, 0, "");
    }

    public NpcSelectionOption {
        id = id == null ? "" : id;
        kind = kind == null ? ActionKind.SERVER_ACTION : kind;
        labelKey = labelKey == null ? "" : labelKey;
        tooltipKey = tooltipKey == null ? "" : tooltipKey;
        requiredItemId = requiredItemId == null ? "" : requiredItemId;
        ownedCount = Math.max(0, ownedCount);
        requiredCount = Math.max(0, requiredCount);
        requirementLabelKey = requirementLabelKey == null ? "" : requirementLabelKey;
    }

    public static final StreamCodec<ByteBuf, NpcSelectionOption> STREAM_CODEC = StreamCodec.of(
            (buf, option) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, option.id);
                ByteBufCodecs.VAR_INT.encode(buf, option.kind.ordinal());
                ByteBufCodecs.STRING_UTF8.encode(buf, option.labelKey);
                ByteBufCodecs.STRING_UTF8.encode(buf, option.tooltipKey);
                ByteBufCodecs.BOOL.encode(buf, option.enabled);
                ByteBufCodecs.STRING_UTF8.encode(buf, option.requiredItemId);
                ByteBufCodecs.VAR_INT.encode(buf, option.ownedCount);
                ByteBufCodecs.VAR_INT.encode(buf, option.requiredCount);
                ByteBufCodecs.STRING_UTF8.encode(buf, option.requirementLabelKey);
            },
            buf -> new NpcSelectionOption(
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ActionKind.fromOrdinal(ByteBufCodecs.VAR_INT.decode(buf)),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf)
            )
    );

    public boolean hasTooltip() {
        return !tooltipKey.isEmpty();
    }

    public boolean hasItemRequirement() {
        return requiredCount > 0 && !requiredItemId.isEmpty();
    }

    public boolean isRequirementMet() {
        return !hasItemRequirement() || ownedCount >= requiredCount;
    }
}
