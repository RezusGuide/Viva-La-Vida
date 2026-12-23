package dev.rezus.vivacore.gametest;

import com.mojang.brigadier.CommandDispatcher;
import dev.rezus.vivacore.VivaCore;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gametest.framework.TestCommand;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import org.objectweb.asm.Type;

/**
 * Свои GameTest в полной сборке: там настоящие драконы, Create: Big Cannons и Create: Radars, которых нет в dev, а NeoForge
 * вне среды разработки тесты выключает. Включается только флагом JVM {@code -Dvivacore.fullPackTests=true} и только для
 * тестового сервера без игроков: команда ванильная — {@code /test run <имя>}, её аргумент клиентам не известен.
 */
public final class FullPackTests {
    private FullPackTests() {}

    private static boolean registered;

    @SuppressWarnings("deprecation")
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (!Boolean.getBoolean("vivacore.fullPackTests")) return;
        boolean pack = net.neoforged.fml.loading.FMLEnvironment.production; // в dev тесты уже зарегистрированы, нужны только стенды
        if (pack) TestCommand.register(dispatcher);
        AllTestsBench.register(dispatcher);
        EnemyBench.register(dispatcher);
        GarrisonBench.register(dispatcher);
        FrontBench.register(dispatcher);
        BossBench.register(dispatcher);
        dev.rezus.vivacore.events.EventBench.register(dispatcher);
        LoadBench.register(dispatcher);
        if (registered || !pack) return; // команды собираются заново при /reload
        registered = true;
        // тикер тестов сервер тоже крутит только в среде разработки
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> GameTestTicker.SINGLETON.tick());
        Type holder = Type.getType(GameTestHolder.class);
        ModList.get().getModFileById(VivaCore.MOD_ID).getFile().getScanResult().getAnnotations().stream()
                .filter(a -> holder.equals(a.annotationType())).map(a -> a.clazz().getClassName()).sorted().forEach(name -> {
                    try {
                        Arrays.stream(Class.forName(name).getDeclaredMethods()).sorted(Comparator.comparing(java.lang.reflect.Method::getName))
                                .forEach(GameTestRegistry::register);
                    } catch (ClassNotFoundException e) {
                        throw new IllegalStateException(e);
                    }
                });
        VivaCore.LOGGER.warn("Viva Core: тесты в полной сборке включены — {} шт., игрокам на этот сервер нельзя", GameTestRegistry.getAllTestFunctions().size());
    }
}
