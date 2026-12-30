package harvestfestival.knowledge;

import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Immutable network snapshot describing the letter opened in {@code LetterScreen}. */
public record LetterSnapshot(
        Identifier id,
        String textKey,
        boolean rejectable,
        boolean townLetter
) {
    public static final StreamCodec<ByteBuf, LetterSnapshot> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, LetterSnapshot::id,
            ByteBufCodecs.STRING_UTF8, LetterSnapshot::textKey,
            ByteBufCodecs.BOOL, LetterSnapshot::rejectable,
            ByteBufCodecs.BOOL, LetterSnapshot::townLetter,
            LetterSnapshot::new);

    public LetterSnapshot {
        Objects.requireNonNull(id, "id");
        textKey = (textKey == null || textKey.isBlank()) ? LetterDefinition.defaultTextKey(id) : textKey;
    }

    public static LetterSnapshot of(LetterDefinition definition) {
        return new LetterSnapshot(definition.id(), definition.textKey(), definition.rejectable(), definition.townLetter());
    }
}
