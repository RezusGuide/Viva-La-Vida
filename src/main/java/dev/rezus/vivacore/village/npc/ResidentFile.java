package dev.rezus.vivacore.village.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.util.RandomSource;

/**
 * Файл жителя {@code data/<мод>/village/residents/<id>.json}.
 *
 * @param shift    сдвиг распорядка в игровых минутах, чтобы все не шли разом
 * @param personal личные дела с весами и, по желанию, часами
 * @param orders   чьи это просьбы: id заказов (Р3), у каждого заказа один автор
 * @param gifts    любимые подарки: id предмета или {@code #тег}
 * @param invited  новый житель (Р5): в деревне его нет, пока не позвали у старосты
 * @param race     народ (Р5): cat, human, demon, fox, rabbit…; слова о приходе — {@code race.<народ>.*}
 * @param entity   чужая сущность (Р5, «особенные жители» из другого мода): её id; мода нет — файл пропускается. Пусто — свой житель
 * @param after    когда может прийти: {@code nether} — после того, как хоть один игрок побывал в Незере; пусто — когда угодно
 * @param rare     приходит редко: в жребии вчетверо реже
 */
record ResidentFile(ResidentLook look, int shift, List<Chore> personal, List<String> orders, List<String> gifts, boolean invited, String race,
                    String entity, String after, boolean rare) {
    static final ResidentFile DEFAULT = new ResidentFile(ResidentLook.DEFAULT, 0, List.of(), List.of(), List.of(), false, "cat", "", "", false);

    /** @param craft своё ремесло: недавнее не мешает заняться им снова */
    record Chore(Deed deed, int weight, double from, double to, boolean craft) {
        private static final Codec<Deed> DEED = Codec.STRING.comapFlatMap(s -> {
            Deed d = Deed.personal(s);
            return d == null ? DataResult.error(() -> "нет личного дела «" + s + "»") : DataResult.success(d);
        }, Deed::id);
        static final Codec<Chore> CODEC = RecordCodecBuilder.create(i -> i.group(
                DEED.fieldOf("do").forGetter(Chore::deed),
                Codec.intRange(1, 100).optionalFieldOf("weight", 1).forGetter(Chore::weight),
                Codec.doubleRange(0, 24).optionalFieldOf("from", 0.0).forGetter(Chore::from),
                Codec.doubleRange(0, 24).optionalFieldOf("to", 24.0).forGetter(Chore::to),
                Codec.BOOL.optionalFieldOf("craft", false).forGetter(Chore::craft)
        ).apply(i, Chore::new));
    }

    static final Codec<ResidentFile> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResidentLook.CODEC.fieldOf("look").forGetter(ResidentFile::look),
            Codec.intRange(-120, 120).optionalFieldOf("shift", 0).forGetter(ResidentFile::shift),
            Chore.CODEC.listOf().optionalFieldOf("personal", List.of()).forGetter(ResidentFile::personal),
            Codec.STRING.listOf().optionalFieldOf("orders", List.of()).forGetter(ResidentFile::orders),
            Codec.STRING.listOf().optionalFieldOf("gifts", List.of()).forGetter(ResidentFile::gifts),
            Codec.BOOL.optionalFieldOf("invited", false).forGetter(ResidentFile::invited),
            Codec.STRING.optionalFieldOf("race", "cat").forGetter(ResidentFile::race),
            Codec.STRING.optionalFieldOf("entity", "").forGetter(ResidentFile::entity),
            Codec.STRING.optionalFieldOf("after", "").forGetter(ResidentFile::after),
            Codec.BOOL.optionalFieldOf("rare", false).forGetter(ResidentFile::rare)
    ).apply(i, ResidentFile::new));

    /** Чужая сущность указана, а её мода в сборке нет. */
    boolean missing() {
        if (entity.isEmpty()) return false;
        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(entity);
        return id == null || !net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(id);
    }

    /** Столько последних личных дел житель не повторяет: это примерно день. */
    private static final int REMEMBERS = 4;

    /** Запомнить дело, чтобы не повторять. Ремесло не запоминаем: кузнец куёт хоть весь день. */
    void remember(List<Deed> last, Deed d) {
        if (personal.stream().anyMatch(c -> c.craft && c.deed == d)) return;
        last.add(d);
        if (last.size() > REMEMBERS) last.remove(0);
    }

    /** Личное дело: по весам, для одного отрезка всегда одно; last — недавние, их не повторяем. */
    @Nullable
    Deed pick(String who, long key, double hour, List<Deed> last) {
        List<Chore> can = new ArrayList<>(personal.stream().filter(c -> hour >= c.from && hour < c.to && !last.contains(c.deed)).toList());
        if (can.isEmpty()) return null;
        int roll = RandomSource.create(who.hashCode() * 31L + key * 7919).nextInt(can.stream().mapToInt(Chore::weight).sum());
        for (Chore c : can) if ((roll -= c.weight) < 0) return c.deed;
        return null;
    }
}
