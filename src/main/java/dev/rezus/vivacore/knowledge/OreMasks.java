package dev.rezus.vivacore.knowledge;

import com.alessandro.astages.api.util.ARestrictionUtils;
import com.alessandro.astages.engine.ARestrictionManager;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.stage.Stages;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/**
 * Руда под маскировкой (задача 18, п. 4): пока стадия сервера ниже стадии руды, руда выглядит как камень и игроку
 * киркой даёт то же, что камень. Делает AStages (ограничение ore, разведка — тест 13); стадия ограничения — серверная
 * стадия AStages ({@link Stages#name}), та же, что хранит {@code ServerStage}. Список — {@code knowledge.oreMasks},
 * строка «руда=маска=стадия». Бур и взрыв достают настоящую руду (тест 13): это AStages не закрывает.
 */
public final class OreMasks {
    private OreMasks() {}

    private static final String PREFIX = "vivacore_ore_";
    private static final List<String> registered = new ArrayList<>();

    /** Старт сервера и смена конфига: снять старые маски и поставить по списку. */
    public static synchronized void apply() {
        for (String id : registered) ARestrictionManager.ORE_INSTANCE.removeRestriction(id);
        registered.clear();
        int n = 0;
        for (String line : VivaConfig.knowledgeOreMasks()) {
            String[] p = line.split("=");
            if (p.length != 3) {
                warn(line, "нужно «руда=маска=стадия»");
                continue;
            }
            Block ore = block(p[0].trim()), mask = block(p[1].trim());
            int stage = Stages.parse(p[2].trim());
            if (ore == null || mask == null || stage == 0) {
                // руда мода, которого нет в сборке, — не ошибка
                if (stage != 0 && !isLoaded(p[0].trim())) continue;
                warn(line, "неизвестный блок или стадия");
                continue;
            }
            if (stage <= 1) continue; // первая стадия открыта всегда
            String id = PREFIX + (n++);
            ARestrictionUtils.addRestrictionForOre(id, Stages.name(stage), ore.defaultBlockState(), mask.defaultBlockState());
            registered.add(id);
        }
        if (n > 0) VivaCore.LOGGER.info("Viva Core: руда под маскировкой — {} видов", n);
    }

    private static Block block(String s) {
        ResourceLocation rl = ResourceLocation.tryParse(s);
        return rl != null && BuiltInRegistries.BLOCK.containsKey(rl) ? BuiltInRegistries.BLOCK.get(rl) : null;
    }

    private static boolean isLoaded(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null || net.neoforged.fml.ModList.get().isLoaded(rl.getNamespace());
    }

    private static void warn(String line, String why) {
        VivaCore.LOGGER.warn("Viva Core, конфиг knowledge.oreMasks: строка «{}» пропущена — {}", line, why);
    }
}
