package dev.rezus.vivacore.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.home.HomeCommands;
import dev.rezus.vivacore.zhiva.ZhivaCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Корневая команда /viva, разделена на категории (номера в «09 Тесты» нет — CommandTreeGameTests):
 * <ul>
 *   <li>игроку: {@code /viva knowledge info|open|crystal}, {@code /viva zhiva look};</li>
 *   <li>{@code /viva admin …} — модерация сервера: дома, стадия, знания, армия, ОРИОН, Жива, магазин, ивенты;</li>
 *   <li>{@code /viva test …} — проверки: отряд армии на игрока, дрон-наводчик, очистка машин, места, нексус.</li>
 * </ul>
 * Только английские слова (задача 11: русские псевдонимы убраны — в подсказках по Tab были оба набора, а русские
 * неудобно набирать с переключением раскладки). Сообщения — на языке клиента через lang.
 */
public final class VivaCommands {
    private VivaCommands() {}

    public static final String ADMIN = "admin";
    public static final String TEST = "test";

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
        dev.rezus.vivacore.gametest.FullPackTests.register(event.getDispatcher());
    }

    /** Категорию видит тот, кому доступна хоть одна её команда. */
    private static int adminLevel() {
        return Math.min(VivaConfig.homeCommandPermission(),
                Math.min(VivaConfig.knowledgeCommandPermission(), VivaConfig.eventsCommandPermission()));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal(ADMIN)
                .requires(src -> src.hasPermission(adminLevel()))
                .then(HomeCommands.build(HomeCommands.EN))
                .then(dev.rezus.vivacore.stage.StageCommands.build(dev.rezus.vivacore.stage.StageCommands.EN))
                .then(dev.rezus.vivacore.knowledge.KnowledgeCommands.build(dev.rezus.vivacore.knowledge.KnowledgeCommands.EN, true))
                .then(dev.rezus.vivacore.army.ArmyCommands.build(dev.rezus.vivacore.army.ArmyCommands.EN))
                .then(dev.rezus.vivacore.orion.OrionCommands.build(dev.rezus.vivacore.orion.OrionCommands.EN))
                .then(ZhivaCommands.build(ZhivaCommands.EN, true))
                .then(dev.rezus.vivacore.shop.ShopCommands.build())
                .then(dev.rezus.vivacore.journal.Journal.admin())
                .then(dev.rezus.vivacore.orders.OrdersCommands.build())
                .then(dev.rezus.vivacore.project.ProjectCommands.build())
                .then(dev.rezus.vivacore.planets.Planets.admin())
                .then(dev.rezus.vivacore.village.VillageCommands.admin())
                .then(dev.rezus.vivacore.village.VillageCommands.elder())
                .then(dev.rezus.vivacore.village.VillageCommands.intro())
                .then(dev.rezus.vivacore.schematic.Schematics.command())
                .then(dev.rezus.vivacore.events.EventCommands.build(dev.rezus.vivacore.events.EventCommands.EN));
        LiteralArgumentBuilder<CommandSourceStack> test = Commands.literal(TEST)
                .requires(src -> src.hasPermission(VivaConfig.homeCommandPermission()))
                .then(dev.rezus.vivacore.army.ArmyTestCommands.army())
                .then(dev.rezus.vivacore.army.ArmyTestCommands.spotter())
                .then(dev.rezus.vivacore.army.ArmyTestCommands.seismic())
                .then(dev.rezus.vivacore.army.ArmyTestCommands.clear())
                .then(dev.rezus.vivacore.structures.SiteCommands.build(dev.rezus.vivacore.structures.SiteCommands.EN))
                .then(dev.rezus.vivacore.structures.SiteCommands.buildNexus(dev.rezus.vivacore.structures.SiteCommands.EN));
        if (!net.neoforged.fml.loading.FMLEnvironment.production) {
            // dev: замер нагрузки зон (тест 32) — в обычной сборке команды нет
            test.then(dev.rezus.vivacore.zones.DevBench.build()).then(dev.rezus.vivacore.zones.DevBench.buildDoor());
        }
        dispatcher.register(Commands.literal("viva")
                .then(dev.rezus.vivacore.knowledge.KnowledgeCommands.build(dev.rezus.vivacore.knowledge.KnowledgeCommands.EN, false))
                .then(dev.rezus.vivacore.journal.Journal.command())
                .then(dev.rezus.vivacore.village.VillageCommands.player())
                .then(dev.rezus.vivacore.planets.Planets.command().requires(c -> dev.rezus.vivacore.planets.Planets.enabled()))
                .then(dev.rezus.vivacore.planets.Planets.returnCommand().requires(c -> dev.rezus.vivacore.planets.Planets.enabled()))
                .then(ZhivaCommands.build(ZhivaCommands.EN, false))
                .then(admin)
                .then(test));
    }
}
