package dev.rezus.vivacore.knowledge;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Способ изучения из файла знания (раздел "learn"). target — необязательное уточнение: рецепт для INGREDIENTS,
 * предмет/блок для PICKUP, блок или сущность для LOOK. Без уточнения годится всё, что входит в знание.
 * Страница и кристалл работают для любого знания и в файле не указываются.
 */
public record LearnRule(Type type, @Nullable ResourceLocation target) {
    public enum Type {
        INGREDIENTS, PICKUP, LOOK, LOOK_PLAYER,
        /** Только рассказ старосты деревни (задача 24): ни страницы, ни кристаллы такое знание не дают. */
        ELDER;

        @Nullable
        static Type byName(String s) {
            for (Type t : values()) if (t.name().toLowerCase(Locale.ROOT).equals(s)) return t;
            return null;
        }
    }

    boolean accepts(ResourceLocation id) {
        return target == null || target.equals(id);
    }
}
