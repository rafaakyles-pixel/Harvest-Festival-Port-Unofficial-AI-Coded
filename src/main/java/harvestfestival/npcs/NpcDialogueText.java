package harvestfestival.npcs;

import java.util.IllegalFormatException;
import java.util.Locale;
import java.util.function.UnaryOperator;

/** Formats NPC dialogue templates with player and town context arguments. */
public final class NpcDialogueText {
    private NpcDialogueText() {}

    public static String format(String raw, long gold, String noLover, String playerName, String npcName) {
        return format(raw, gold, noLover, noLover, playerName, npcName);
    }

    public static String format(
            String raw, long gold, String playerLover, String npcLover, String playerName, String npcName) {
        try {
            return String.format(Locale.ROOT, raw, gold, playerLover, npcLover, playerName, npcName);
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

    /** Formats a key, supporting {@code "templateKey|argKey"} for single-argument localized dialogues. */
    public static String formatKeyWithOptionalArg(
            String key,
            UnaryOperator<String> lookup,
            long gold,
            String playerLover,
            String npcLover,
            String playerName,
            String npcName) {
        if (key == null || key.isEmpty()) {
            return "";
        }
        int sep = key.indexOf('|');
        if (sep > 0 && sep < key.length() - 1) {
            String template = lookup.apply(key.substring(0, sep));
            String arg = lookup.apply(key.substring(sep + 1));
            return formatSingleArg(template, arg);
        }
        return format(lookup.apply(key), gold, playerLover, npcLover, playerName, npcName);
    }
}
