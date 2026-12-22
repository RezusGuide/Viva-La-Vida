package dev.rezus.vivacore.builder;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Бумага строителя целиком, как она лежит в предмете: читается без сервера и не меняется. Настоящая запись — в {@link PapersData}.
 *
 * @param title   дом (название), стройка или место для новосёла
 * @param names   кто живёт / кто построил
 * @param marks   галочки, бит на строку {@link Kind#checks}
 * @param note    записка: свой текст или «#имя» готовой ({@link Notes})
 * @param stamped печать стоит; нет — «почти», со списком, что доделать
 */
public record Paper(int id, Kind kind, Component title, List<String> names, int marks, String note, boolean stamped) {
    /** Вид бумаги и её галочки. Тексты — {@code vivacore.paper.<id>.check.<галочка>.yes|no|todo}. */
    public enum Kind implements StringRepresentable {
        HOME("home", "beds", "workshop", "not_a_box", "sturdy", "machines", "neighbour"),
        BUILDING("building", "sturdy", "light", "room", "purpose", "fits"),
        MOVE_IN("move_in", "bed", "door", "light", "work", "warm");

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        public final String id;
        public final List<String> checks;

        Kind(String id, String... checks) {
            this.id = id;
            this.checks = List.of(checks);
        }

        public int mask() {
            return (1 << checks.size()) - 1;
        }

        public String key(String rest) {
            return "vivacore.paper." + id + (rest.isEmpty() ? "" : "." + rest);
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public static final Codec<Paper> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(Paper::id),
            Kind.CODEC.fieldOf("kind").forGetter(Paper::kind),
            ComponentSerialization.FLAT_CODEC.fieldOf("title").forGetter(Paper::title),
            Codec.STRING.listOf().optionalFieldOf("names", List.of()).forGetter(Paper::names),
            Codec.INT.optionalFieldOf("marks", 0).forGetter(Paper::marks),
            Codec.STRING.optionalFieldOf("note", "").forGetter(Paper::note),
            Codec.BOOL.optionalFieldOf("stamped", false).forGetter(Paper::stamped)).apply(i, Paper::new));

    private static final StreamCodec<io.netty.buffer.ByteBuf, List<String>> NAMES = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());
    static final StreamCodec<io.netty.buffer.ByteBuf, Kind> KIND = ByteBufCodecs.idMapper(n -> Kind.values()[Math.floorMod(n, Kind.values().length)], Kind::ordinal);

    public static final StreamCodec<RegistryFriendlyByteBuf, Paper> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.id);
        KIND.encode(buf, p.kind);
        ComponentSerialization.STREAM_CODEC.encode(buf, p.title);
        NAMES.encode(buf, p.names);
        buf.writeVarInt(p.marks);
        buf.writeUtf(p.note, 512);
        buf.writeBoolean(p.stamped);
    }, buf -> new Paper(buf.readVarInt(), KIND.decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf), NAMES.decode(buf), buf.readVarInt(),
            buf.readUtf(512), buf.readBoolean()));

    public boolean marked(int check) {
        return (marks >> check & 1) == 1;
    }

    /** «Как здесь живётся», 1–4, от числа галочек ({@code builder.qualityMarks}). */
    public int quality() {
        int n = Integer.bitCount(marks & kind.mask()), q = 1;
        for (int need : dev.rezus.vivacore.VivaConfig.builderQualityMarks()) if (n >= need) q++;
        return Math.min(4, q);
    }

    /** Крупная надпись сверху. */
    public Component heading() {
        return Component.translatable(kind.key(stamped ? "title" : "almost.title"));
    }
}
