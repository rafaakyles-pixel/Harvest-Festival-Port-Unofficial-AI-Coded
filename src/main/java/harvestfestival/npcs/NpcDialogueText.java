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

    public static String formatArgs(String raw, Object... args) {
        try {
            return String.format(Locale.ROOT, raw, args);
        } catch (IllegalFormatException ex) {
            return raw;
        }
    }

    /** Formats a key, supporting {@code "templateKey|arg1|arg2|..."} for multi-argument localized dialogues. */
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
            String[] parts = key.split("\\|", -1);
            String template = lookup.apply(parts[0]);
            Object[] resolvedArgs = new Object[parts.length - 1];
            for (int i = 1; i < parts.length; i++) {
                resolvedArgs[i - 1] = lookup.apply(parts[i]);
            }
            return formatArgs(template, resolvedArgs);
        }
        return format(lookup.apply(key), gold, playerLover, npcLover, playerName, npcName);
    }
}
