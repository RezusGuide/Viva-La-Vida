package dev.rezus.vivacore;

import dev.rezus.vivacore.zhiva.ZhivaData;
import dev.rezus.vivacore.zhiva.device.ImplantDeviceBlock;
import dev.rezus.vivacore.zhiva.device.ZhivaChipItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Все регистрации Viva Core: блоки, предметы, компоненты данных, attachment игрока. */
public final class VivaRegistries {
    private VivaRegistries() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(VivaCore.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VivaCore.MOD_ID);
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, VivaCore.MOD_ID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, VivaCore.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, VivaCore.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, VivaCore.MOD_ID);

    /** Блок-сущность двери ОРИОНа (анимация сдвига створки). */
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>,
            net.minecraft.world.level.block.entity.BlockEntityType<dev.rezus.vivacore.orion.block.OrionDoorBlockEntity>> ORION_DOOR_BE =
            BLOCK_ENTITIES.register("orion_door", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder
                    .of(dev.rezus.vivacore.orion.block.OrionDoorBlockEntity::new,
                            dev.rezus.vivacore.orion.block.OrionBlocks.ORION_DOOR.get())
                    .build(null));

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VivaCore.MOD_ID);

    // --- Жива (заметка «02 Сюжет и Жива», тест 36) ---

    /** Состояние импланта Живы у игрока. Переживает смерть и перезаход, синхронизируется только самому игроку. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ZhivaData>> ZHIVA = ATTACHMENTS.register("zhiva",
            () -> AttachmentType.builder(() -> ZhivaData.DEFAULT)
                    .serialize(ZhivaData.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, ZhivaData.STREAM_CODEC)
                    .build());

    /** Близость с Живой (задача 19, п. 11): переживает смерть, синхронизируется только самому игроку. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<dev.rezus.vivacore.zhiva.ZhivaBond>> ZHIVA_BOND =
            ATTACHMENTS.register("zhiva_bond", () -> AttachmentType.builder(() -> dev.rezus.vivacore.zhiva.ZhivaBond.DEFAULT)
                    .serialize(dev.rezus.vivacore.zhiva.ZhivaBond.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, dev.rezus.vivacore.zhiva.ZhivaBond.STREAM_CODEC)
                    .build());

    /** Что Жива уже говорила игроку (реплики «один раз»); только на сервере. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<dev.rezus.vivacore.zhiva.ZhivaMemory>> ZHIVA_MEMORY =
            ATTACHMENTS.register("zhiva_memory", () -> AttachmentType.builder(() -> dev.rezus.vivacore.zhiva.ZhivaMemory.EMPTY)
                    .serialize(dev.rezus.vivacore.zhiva.ZhivaMemory.CODEC)
                    .copyOnDeath()
                    .build());

    /** Записка с кодом ОРИОНа уже выдана игроку (один раз за всю игру, переживает смерть). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> ORION_NOTE_GIVEN =
            ATTACHMENTS.register("orion_note_given", () -> AttachmentType.builder(() -> false)
                    .serialize(com.mojang.serialization.Codec.BOOL)
                    .copyOnDeath()
                    .build());

    /** Игровой день, когда староста последний раз вернул потерянную записку; −1 — ещё не возвращал. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> ORION_NOTE_DAY =
            ATTACHMENTS.register("orion_note_day", () -> AttachmentType.builder(() -> -1L)
                    .serialize(com.mojang.serialization.Codec.LONG)
                    .copyOnDeath()
                    .build());

    // --- знания (заметка «07 Книга знаний», тесты 11–13) ---

    /** Какие предметы игрок хоть раз держал в инвентаре: «найдено 2 из 3». */
    /** Сделанное для подвигов (часть Б). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<dev.rezus.vivacore.knowledge.FeatProgress>> FEAT_PROGRESS =
            ATTACHMENTS.register("feat_progress", () -> AttachmentType.builder(() -> new dev.rezus.vivacore.knowledge.FeatProgress())
                    .serialize(dev.rezus.vivacore.knowledge.FeatProgress.CODEC)
                    .copyOnDeath()
                    .build());
    /** Пользы зданий деревни (Р4): блюдо дня и страница. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<dev.rezus.vivacore.village.Perks.Progress>> PERKS =
            ATTACHMENTS.register("perks", () -> AttachmentType.builder(() -> dev.rezus.vivacore.village.Perks.Progress.EMPTY)
                    .serialize(dev.rezus.vivacore.village.Perks.Progress.CODEC)
                    .copyOnDeath()
                    .build());
    /** Ячейка в банке деревни (Р4): хранится с игроком, как эндер-сундук. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<net.neoforged.neoforge.items.ItemStackHandler>> BANK_CELL =
            ATTACHMENTS.register("bank_cell", () -> AttachmentType.serializable(
                    () -> new net.neoforged.neoforge.items.ItemStackHandler(dev.rezus.vivacore.village.Perks.CELL)).copyOnDeath().build());
    /** Знания с цепочкой, которые заработаны, но ещё не пришли (часть Б). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<dev.rezus.vivacore.knowledge.KnowledgeQueue>> KNOWLEDGE_QUEUE =
            ATTACHMENTS.register("knowledge_queue", () -> AttachmentType.builder(() -> new dev.rezus.vivacore.knowledge.KnowledgeQueue())
                    .serialize(dev.rezus.vivacore.knowledge.KnowledgeQueue.CODEC)
                    .copyOnDeath()
                    .build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<dev.rezus.vivacore.knowledge.KnowledgeProgress>> KNOWLEDGE_PROGRESS =
            ATTACHMENTS.register("knowledge_progress", () -> AttachmentType.builder(() -> new dev.rezus.vivacore.knowledge.KnowledgeProgress())
                    .serialize(dev.rezus.vivacore.knowledge.KnowledgeProgress.CODEC)
                    .copyOnDeath()
                    .build());

    /** Планшет: выдан ли предмет, показана ли «маска спадает», личные заметки. Клиентам сама запись не отправляется. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<dev.rezus.vivacore.knowledge.TabletData>> TABLET_DATA =
            ATTACHMENTS.register("tablet", () -> AttachmentType.builder(() -> dev.rezus.vivacore.knowledge.TabletData.DEFAULT)
                    .serialize(dev.rezus.vivacore.knowledge.TabletData.CODEC)
                    .copyOnDeath()
                    .build());

    /** Открытые записи журнала (задача 23, п. 3). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<dev.rezus.vivacore.journal.JournalData>> JOURNAL =
            ATTACHMENTS.register("journal", () -> AttachmentType.builder(() -> dev.rezus.vivacore.journal.JournalData.EMPTY)
                    .serialize(dev.rezus.vivacore.journal.JournalData.CODEC)
                    .copyOnDeath()
                    .build());

    public static final DeferredItem<dev.rezus.vivacore.knowledge.item.TabletItem> TABLET = ITEMS.register("tablet",
            () -> new dev.rezus.vivacore.knowledge.item.TabletItem(new Item.Properties().stacksTo(1)));

    /** Знание на «Странице знания» — id файла. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> KNOWLEDGE_ID =
            DATA_COMPONENTS.register("knowledge", () -> DataComponentType.<String>builder()
                    .persistent(com.mojang.serialization.Codec.STRING)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8)
                    .build());

    /** Что записано в «Кристалл памяти». */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.rezus.vivacore.knowledge.item.MemoryCrystal>> MEMORY =
            DATA_COMPONENTS.register("memory", () -> DataComponentType.<dev.rezus.vivacore.knowledge.item.MemoryCrystal>builder()
                    .persistent(dev.rezus.vivacore.knowledge.item.MemoryCrystal.CODEC)
                    .networkSynchronized(dev.rezus.vivacore.knowledge.item.MemoryCrystal.STREAM_CODEC)
                    .build());

    public static final DeferredItem<dev.rezus.vivacore.knowledge.item.KnowledgePageItem> KNOWLEDGE_PAGE = ITEMS.register("knowledge_page",
            () -> new dev.rezus.vivacore.knowledge.item.KnowledgePageItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<dev.rezus.vivacore.knowledge.item.MemoryCrystalItem> MEMORY_CRYSTAL = ITEMS.register("memory_crystal",
            () -> new dev.rezus.vivacore.knowledge.item.MemoryCrystalItem(new Item.Properties().stacksTo(1)));

    /** Владелец чипа «Жива». */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ZhivaChipItem.Owner>> CHIP_OWNER =
            DATA_COMPONENTS.register("chip_owner", () -> DataComponentType.<ZhivaChipItem.Owner>builder()
                    .persistent(ZhivaChipItem.Owner.CODEC)
                    .networkSynchronized(ZhivaChipItem.Owner.STREAM_CODEC)
                    .build());

    public static final DeferredBlock<ImplantDeviceBlock> IMPLANT_DEVICE = BLOCKS.register("implant_device",
            () -> new ImplantDeviceBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.5f, 6f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()));

    public static final DeferredItem<BlockItem> IMPLANT_DEVICE_ITEM = ITEMS.registerSimpleBlockItem(IMPLANT_DEVICE);

    /** Чип не горит (fireResistant), стак 1. Остальная защита — в ZhivaChipItem. В творческие вкладки не добавляется. */
    public static final DeferredItem<ZhivaChipItem> ZHIVA_CHIP = ITEMS.register("zhiva_chip",
            () -> new ZhivaChipItem(new Item.Properties().stacksTo(1).fireResistant()));

    /** Вкладка Viva Core: тестовые предметы. Чип Живы сюда не добавляется (скрыт). */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.vivacore"))
                    .icon(() -> new ItemStack(dev.rezus.vivacore.army.ArmyEntities.egg(dev.rezus.vivacore.army.MachineType.SCOUT_DRONE).get()))
                    .displayItems((params, out) -> {
                        for (var mt : dev.rezus.vivacore.army.MachineType.values()) out.accept(dev.rezus.vivacore.army.ArmyEntities.egg(mt).get());
                        out.accept(IMPLANT_DEVICE_ITEM.get());
                        out.accept(dev.rezus.vivacore.orion.block.OrionBlocks.SEISMIC_SENSOR_ITEM.get());
                        dev.rezus.vivacore.shield.ShieldRegistry.ITEMS.values().forEach(i -> out.accept(i.get()));
                        dev.rezus.vivacore.orion.block.OrionBlocks.items().forEach(i -> out.accept(i.get()));
                        dev.rezus.vivacore.orion.OrionItems.all().forEach(i -> out.accept(i.get()));
                        out.accept(dev.rezus.vivacore.missile.MissileRegistry.INTERCEPTOR_ROUND.get());
                        out.accept(dev.rezus.vivacore.missile.MissileRegistry.WARHEAD_ITEM.get());
                        out.accept(dev.rezus.vivacore.planets.PlanetBreaker.ITEM.get());
                        out.accept(TABLET.get());
                        out.accept(KNOWLEDGE_PAGE.get());
                        out.accept(MEMORY_CRYSTAL.get());
                        out.accept(dev.rezus.vivacore.orders.OrdersRegistry.BOARD_ITEM.get());
                        out.accept(dev.rezus.vivacore.shop.Stall.ITEM.get());
                        out.accept(dev.rezus.vivacore.project.ProjectTerminalBlock.ITEM.get());
                        dev.rezus.vivacore.builder.BuilderItems.all().forEach(i -> out.accept(i.get()));
                        dev.rezus.vivacore.journal.JournalItems.all().forEach(i -> out.accept(i.get()));
                    })
                    .build());

    public static void register(IEventBus modBus) {
        dev.rezus.vivacore.orion.block.OrionBlocks.init();
        dev.rezus.vivacore.orion.OrionItems.init();
        dev.rezus.vivacore.army.ArmyEntities.init();
        dev.rezus.vivacore.shield.ShieldRegistry.init();
        dev.rezus.vivacore.missile.MissileRegistry.init();
        dev.rezus.vivacore.planets.PlanetBreaker.init();
        dev.rezus.vivacore.journal.JournalItems.init();
        dev.rezus.vivacore.orders.OrdersRegistry.init();
        dev.rezus.vivacore.builder.BuilderItems.init();
        dev.rezus.vivacore.shop.Stall.init();
        dev.rezus.vivacore.project.ProjectTerminalBlock.init();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        DATA_COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        ENTITIES.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        dev.rezus.vivacore.army.ArmyParticles.register(modBus);
        TABS.register(modBus);
        modBus.addListener(dev.rezus.vivacore.army.ArmyEntities::onAttributes);
    }
}
