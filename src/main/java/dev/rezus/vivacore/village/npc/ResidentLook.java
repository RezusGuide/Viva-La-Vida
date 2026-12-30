package dev.rezus.vivacore.village.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

/**
 * Как житель выглядит — раздел {@code look} его файла. Клиенту уходит вместе с сущностью.
 *
 * @param coat    шерсть: имя текстуры мода кота ({@code ginger}, {@code british}…); мода нет — своя простая
 * @param iris    цвет глаз, {@code #rrggbb}
 * @param face    {@code normal}, {@code grumpy}, {@code sleepy}, {@code happy}
 * @param tail    {@code straight}, {@code fluffy}, {@code short}, {@code none}
 * @param size    рост относительно игрока
 * @param clothes одежда: {@code вещь} или {@code вещь#rrggbb}, вещи — в {@code client/ResidentClothes}
 * @param hand    предмет в правой лапе; пусто — ничего
 * @param body    тело (Р5): {@code cat} — кот (рисует мод кота или свой кот); {@code human} — тело игрока со скином
 *                {@code textures/entity/resident/<coat>.png}; {@code demon} — то же с рогами и хвостом; {@code fox}, {@code rabbit}, {@code raccoon} — с ушами, мордочкой и хвостом. Не кот — {@code coat} вида {@code skin:<имя>}
 * @param slim    тонкие руки (как у Алекс)
 * @param eyes    не кот: в какой строке лица (0–7, сверху) живые глаза
 */
public record ResidentLook(String coat, String iris, String face, String tail, double size, List<String> clothes, String hand, String body, boolean slim, int eyes) {
    public static final ResidentLook DEFAULT = new ResidentLook("british", "#e8c25a", "normal", "straight", 0.9, List.of(), "", "cat", false, 4);

    public static final Codec<ResidentLook> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("coat", DEFAULT.coat).forGetter(ResidentLook::coat),
            Codec.STRING.optionalFieldOf("iris", DEFAULT.iris).forGetter(ResidentLook::iris),
            Codec.STRING.optionalFieldOf("face", DEFAULT.face).forGetter(ResidentLook::face),
            Codec.STRING.optionalFieldOf("tail", DEFAULT.tail).forGetter(ResidentLook::tail),
            Codec.doubleRange(0.5, 1.2).optionalFieldOf("size", DEFAULT.size).forGetter(ResidentLook::size),
            Codec.STRING.listOf().optionalFieldOf("clothes", DEFAULT.clothes).forGetter(ResidentLook::clothes),
            Codec.STRING.optionalFieldOf("hand", DEFAULT.hand).forGetter(ResidentLook::hand),
            Codec.STRING.optionalFieldOf("body", DEFAULT.body).forGetter(ResidentLook::body),
            Codec.BOOL.optionalFieldOf("slim", DEFAULT.slim).forGetter(ResidentLook::slim),
            Codec.intRange(0, 7).optionalFieldOf("eyes", DEFAULT.eyes).forGetter(ResidentLook::eyes)
    ).apply(i, ResidentLook::new));

    /** Кот: мяукает, мурчит, шипит; рисует его кот. */
    public boolean cat() {
        return "cat".equals(body);
    }

    /** Скин тела игрока (Р5): {@code skin:<имя>} → имя; у кота — null. */
    @javax.annotation.Nullable
    public String skin() {
        return coat.startsWith("skin:") ? coat.substring(5) : null;
    }

    CompoundTag toTag() {
        Tag t = CODEC.encodeStart(NbtOps.INSTANCE, this).result().orElse(null);
        return t instanceof CompoundTag c ? c : new CompoundTag();
    }

    static ResidentLook fromTag(CompoundTag tag) {
        return CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(DEFAULT);
    }

    /** {@code #rrggbb} → непрозрачный ARGB; строка не разобрана — запасной цвет. */
    public static int color(String hex, int spare) {
        try {
            return 0xFF000000 | Integer.parseInt(hex.startsWith("#") ? hex.substring(1) : hex, 16);
        } catch (NumberFormatException e) {
            return spare;
        }
    }
}
