package harvestfestival.npcs;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Extensible option entry displayed in the GuiNPCSelect-style NPC selection menu. */
public record NpcSelectionOption(
        String id,
        ActionKind kind,
        String labelKey,
        String tooltipKey
) {
    public static final String ID_OPEN_SHOP = "open_shop";
    public static final String ID_SHOP_CLOSED = "shop_closed";
    public static final String ID_CHAT = "chat";
    public static final String ID_QUEST = "quest";
    public static final String ID_INFO = "info";
    public static final String ID_GIFT = "gift";

    public enum ActionKind {
        OPEN_SHOP,
        SHOP_CLOSED,
        CHAT,
        QUEST,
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

    public NpcSelectionOption {
        id = id == null ? "" : id;
        kind = kind == null ? ActionKind.SERVER_ACTION : kind;
        labelKey = labelKey == null ? "" : labelKey;
        tooltipKey = tooltipKey == null ? "" : tooltipKey;
    }

    public static final StreamCodec<ByteBuf, NpcSelectionOption> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, NpcSelectionOption::id,
            ByteBufCodecs.VAR_INT.map(ActionKind::fromOrdinal, ActionKind::ordinal), NpcSelectionOption::kind,
            ByteBufCodecs.STRING_UTF8, NpcSelectionOption::labelKey,
            ByteBufCodecs.STRING_UTF8, NpcSelectionOption::tooltipKey,
            NpcSelectionOption::new
    );

    public boolean hasTooltip() {
        return !tooltipKey.isEmpty();
    }
}
