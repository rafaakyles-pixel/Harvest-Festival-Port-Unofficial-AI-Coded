package harvestfestival.knowledge;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

/** Visual icon specification for a Notebook note: default paper icon, item stack, or icons.png sprite UV. */
public record NoteIcon(
        Kind kind,
        Identifier itemId,
        Identifier texture,
        int u,
        int v
) {
    public static final Identifier DEFAULT_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/icons.png");
    public static final Identifier DEFAULT_ITEM =
            Identifier.withDefaultNamespace("paper");
    public static final NoteIcon PAPER =
            new NoteIcon(Kind.PAPER, DEFAULT_ITEM, DEFAULT_TEXTURE, 0, 32);

    private static final Codec<NoteIcon> OBJECT_CODEC = RecordCodecBuilder.<RawIcon>create(i -> i.group(
            Kind.CODEC.optionalFieldOf("type", Kind.PAPER).forGetter(RawIcon::kind),
            Identifier.CODEC.optionalFieldOf("item").forGetter(RawIcon::item),
            Identifier.CODEC.optionalFieldOf("texture").forGetter(RawIcon::texture),
            Codec.intRange(0, 240).optionalFieldOf("u", 0).forGetter(RawIcon::u),
            Codec.intRange(0, 240).optionalFieldOf("v", 0).forGetter(RawIcon::v)
    ).apply(i, RawIcon::new)).flatXmap(
            raw -> switch (raw.kind()) {
                case PAPER -> DataResult.success(PAPER);
                case ITEM -> raw.item()
                        .<DataResult<NoteIcon>>map(id -> DataResult.success(item(id)))
                        .orElseGet(() -> DataResult.error(() -> "Note icon of type 'item' requires 'item' field"));
                case GUI -> DataResult.success(gui(raw.texture().orElse(DEFAULT_TEXTURE), raw.u(), raw.v()));
            },
            icon -> DataResult.success(switch (icon.kind()) {
                case PAPER -> new RawIcon(Kind.PAPER, Optional.empty(), Optional.empty(), 0, 0);
                case ITEM -> new RawIcon(Kind.ITEM, Optional.of(icon.itemId()), Optional.empty(), 0, 0);
                case GUI -> new RawIcon(Kind.GUI, Optional.empty(), Optional.of(icon.texture()), icon.u(), icon.v());
            })
    );

    public static final Codec<NoteIcon> CODEC = Codec.either(Identifier.CODEC, OBJECT_CODEC).xmap(
            either -> either.map(NoteIcon::item, icon -> icon),
            icon -> icon.kind() == Kind.ITEM ? Either.left(icon.itemId()) : Either.right(icon)
    );

    public static final StreamCodec<ByteBuf, NoteIcon> STREAM_CODEC = StreamCodec.composite(
            Kind.STREAM_CODEC,
            NoteIcon::kind,
            Identifier.STREAM_CODEC,
            NoteIcon::itemId,
            Identifier.STREAM_CODEC,
            NoteIcon::texture,
            ByteBufCodecs.VAR_INT,
            NoteIcon::u,
            ByteBufCodecs.VAR_INT,
            NoteIcon::v,
            NoteIcon::new
    );

    public NoteIcon {
        Objects.requireNonNull(kind, "kind");
        itemId = itemId == null ? DEFAULT_ITEM : itemId;
        texture = texture == null ? DEFAULT_TEXTURE : texture;
        if (u < 0 || u > 240 || v < 0 || v > 240) {
            throw new IllegalArgumentException("NoteIcon UV out of bounds [0..240]: (" + u + ", " + v + ")");
        }
    }

    public static NoteIcon item(Identifier itemId) {
        Objects.requireNonNull(itemId, "itemId");
        return new NoteIcon(Kind.ITEM, itemId, DEFAULT_TEXTURE, 0, 0);
    }

    public static NoteIcon gui(Identifier texture, int u, int v) {
        Objects.requireNonNull(texture, "texture");
        return new NoteIcon(Kind.GUI, DEFAULT_ITEM, texture, u, v);
    }

    public enum Kind implements StringRepresentable {
        PAPER,
        ITEM,
        GUI;

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC =
                ByteBufCodecs.idMapper(i -> values()[i], Kind::ordinal);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private record RawIcon(
            Kind kind,
            Optional<Identifier> item,
            Optional<Identifier> texture,
            int u,
            int v
    ) {}
}
