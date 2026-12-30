package harvestfestival.knowledge.client;

import harvestfestival.knowledge.PlayerLetters;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Client-only mirror of whether the local player's closest town has unread town letters. */
final class MailboxClientState {
    private static volatile boolean townUnreadLetters;

    private MailboxClientState() {}

    static void setTownUnreadLetters(boolean hasUnread) {
        townUnreadLetters = hasUnread;
    }

    static boolean hasTownUnreadLetters() {
        return townUnreadLetters;
    }

    static void reset() {
        townUnreadLetters = false;
    }

    static boolean hasUnreadLetters(@Nullable Player localPlayer) {
        return localPlayer != null && (!PlayerLetters.get(localPlayer).isEmpty() || townUnreadLetters);
    }
}
