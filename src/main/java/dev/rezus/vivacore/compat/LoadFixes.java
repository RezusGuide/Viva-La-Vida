package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaConfig;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Правки рывков тика в чужих модах (docs/load-test.md, «Предлагаемые правки»). Каждая включается своим ключом в разделе {@code modFixes} конфига
 * и берётся, только если выигрыш измерен на полной сборке. На копии с флагом тестов {@code vivaload fix <имя> on|off} переключает
 * на ходу — «до» и «после» на одном запуске; счётчики показывают, что миксин встал: модов этих в dev нет.
 */
public final class LoadFixes {
    private LoadFixes() {}

    public enum Fix {
        /** Hostile Skies: не ставить воздух из шаблона корабля ({@code mixin/HostileSkiesPlaceMixin}). */
        AIR(VivaConfig::fixShipAir),
        /** Hostile Skies: читать шаблоны заранее ({@link HostileSkiesCompat#preload}). */
        PRELOAD(VivaConfig::fixShipPreload),
        /** Стрелы без предмета ({@code mixin/ArrowSaveMixin}). */
        ARROWS(VivaConfig::fixArrows);

        private final BooleanSupplier config;
        /** Переключено командой стенда или тестом; null — как в конфиге. */
        private volatile Boolean override;

        Fix(BooleanSupplier config) {
            this.config = config;
        }

        public boolean on() {
            Boolean o = override;
            return o != null ? o : config.getAsBoolean();
        }

        /** @param on null — снова как в конфиге */
        public void force(Boolean on) {
            override = on;
        }
    }

    public static final LongAdder AIR_SKIPPED = new LongAdder(), PLACED = new LongAdder(),
            ARROWS_SEEN = new LongAdder();
    /** Стенд нагрузки: записать, что за стрелы без предмета и чьи они. */
    public static volatile Consumer<AbstractArrow> arrowTrace;

    /** @return false — такой правки нет */
    public static boolean set(String name, boolean on) {
        for (Fix f : Fix.values()) if (f.name().equalsIgnoreCase(name)) {
            f.force(on);
            return true;
        }
        return false;
    }

    public static String state() {
        return "air " + Fix.AIR.on() + " (проходов " + PLACED.sum() + ", воздуха пропущено " + AIR_SKIPPED.sum() + "), preload " + Fix.PRELOAD.on()
                + ", arrows " + Fix.ARROWS.on() + " (стрел без предмета " + ARROWS_SEEN.sum() + ")";
    }

    /** @return true — стрела без предмета, и сохранять её не надо */
    public static boolean dropFromSave(AbstractArrow arrow) {
        if (!arrow.getPickupItemStackOrigin().isEmpty()) return false;
        ARROWS_SEEN.increment();
        Consumer<AbstractArrow> trace = arrowTrace;
        if (trace != null) trace.accept(arrow);
        return Fix.ARROWS.on();
    }

    /**
     * Воздух шаблона не ставить. Там, где уже воздух, итог тот же: {@code setBlock} с тем же блоком ничего не меняет.
     *
     * @param fresh участок только что создан, в нём один воздух — мир можно не спрашивать
     */
    public static StructurePlaceSettings skipAir(StructurePlaceSettings settings, boolean fresh) {
        PLACED.increment();
        return Fix.AIR.on() ? settings.addProcessor(new SkipAir(fresh)) : settings;
    }

    private static final class SkipAir extends StructureProcessor {
        private final boolean fresh;

        SkipAir(boolean fresh) {
            this.fresh = fresh;
        }

        @Override
        public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pos, StructureTemplate.StructureBlockInfo raw,
                StructureTemplate.StructureBlockInfo placed, StructurePlaceSettings settings) {
            if (!placed.state().isAir() || !fresh && !level.getBlockState(placed.pos()).isAir()) return placed;
            AIR_SKIPPED.increment();
            return null;
        }

        @Override
        protected StructureProcessorType<?> getType() {
            return StructureProcessorType.NOP; // в файл не пишется
        }
    }
}
