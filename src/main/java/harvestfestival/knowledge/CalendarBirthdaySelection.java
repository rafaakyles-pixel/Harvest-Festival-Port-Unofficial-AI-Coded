package harvestfestival.knowledge;

import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.player.PlayerBirthday;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jspecify.annotations.Nullable;

/** Server-side validation, authorization, and one-time persistence for player birthday selection. */
public final class CalendarBirthdaySelection {
    public enum Result {
        APPLIED,
        UNAUTHORIZED,
        INVALID_DATE,
        ALREADY_DEFINED
    }

    private CalendarBirthdaySelection() {}

    public static Optional<BirthdayDate> parseValidatedDate(int seasonOrdinal, int day) {
        Season[] seasons = Season.values();
        if (seasonOrdinal < 0 || seasonOrdinal >= seasons.length
                || day < 1 || day > CalendarDate.DAYS_PER_SEASON) {
            return Optional.empty();
        }
        return Optional.of(new BirthdayDate(seasons[seasonOrdinal], day));
    }

    public static Result applyToHolder(
            @Nullable IAttachmentHolder sender,
            @Nullable IAttachmentHolder target,
            int seasonOrdinal,
            int day) {
        if (sender == null || target == null || sender != target) {
            return Result.UNAUTHORIZED;
        }
        Optional<BirthdayDate> parsed = parseValidatedDate(seasonOrdinal, day);
        if (parsed.isEmpty()) {
            return Result.INVALID_DATE;
        }
        if (!PlayerBirthday.trySetOnceOn(target, parsed.get())) {
            return Result.ALREADY_DEFINED;
        }
        return Result.APPLIED;
    }

    public static Result handleServer(@Nullable ServerPlayer sender, @Nullable ChooseBirthdayPayload payload) {
        if (sender == null || payload == null) {
            return Result.UNAUTHORIZED;
        }
        Result result = applyToHolder(sender, sender, payload.seasonOrdinal(), payload.day());
        if (result == Result.APPLIED) {
            KnowledgeNetwork.sendOpenCalendar(sender);
        }
        return result;
    }
}
