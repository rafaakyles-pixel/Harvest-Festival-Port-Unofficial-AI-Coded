package harvestfestival.npcs;

import java.util.IllegalFormatException;
import java.util.Locale;

/** Formats NPC dialogue templates with player and town context arguments. */
public final class NpcDialogueText {
    private NpcDialogueText() {}

    public static String format(String raw, long gold, String noLover, String playerName, String npcName) {
        try {
            return String.format(Locale.ROOT, raw, gold, noLover, noLover, playerName, npcName);
        } catch (IllegalFormatException ex) {
            return raw;
        }
    }

    public static String formatSingleArg(String raw, Object arg) {
        try {
            return String.format(Locale.ROOT, raw, arg);
        } catch (IllegalFormatException ex) {
            return raw;
        }
    }
}
