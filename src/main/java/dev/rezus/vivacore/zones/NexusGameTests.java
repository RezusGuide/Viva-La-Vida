package dev.rezus.vivacore.zones;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.Structures;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Победа над заражением (Н5): роль Прото-разума играет зомби с его меткой. Номеров в «09 Тесты» нет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NexusGameTests {
    private NexusGameTests() {}

    /** Смерть того самого Прото-разума после срока — победа; раньше срока, от холода или чужого — нет. */
    @GameTest(template = "empty", batch = "front")
    public static void protoDeathEndsInfection(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        int stage = ServerStage.get(server);
        var sources = h.getLevel().damageSources();
        Structures.resetForTests(server);
        try {
            var p = TestPlayers.player(h);
            ServerStage.set(server, VivaConfig.orionFinaleStage());
            var other = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
            other.hurt(sources.playerAttack(p), 1000);
            h.assertTrue(!Structures.nexusDestroyed(server), "чужая смерть — не победа");
            var proto = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
            proto.addTag(Nexus.TAG);
            h.assertTrue(!proto.hurt(sources.freeze(), 1000) && !proto.hurt(sources.inWall(), 1000) && proto.isAlive(), "сам не умирает");
            ServerStage.set(server, VivaConfig.orionFinaleStage() - 1);
            proto.kill();
            h.assertTrue(!Structures.nexusDestroyed(server), "до срока смерть не в счёт");
            ServerStage.set(server, VivaConfig.orionFinaleStage());
            var again = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 1, 3));
            again.addTag(Nexus.TAG);
            again.hurt(sources.lava(), 1000);
            h.assertTrue(Structures.nexusDestroyed(server), "убит чем угодно — победа");
            List.of(other, proto, again).forEach(e -> e.discard());
        } finally {
            ServerStage.set(server, stage);
            Structures.resetForTests(server);
        }
        h.succeed();
    }

    /** Финал Земли: запись в Летописи — только когда сделано и то и другое, и один раз. */
    @GameTest(template = "empty", batch = "front")
    public static void earthSavedNeedsBoth(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        int stage = ServerStage.get(server);
        Structures.resetForTests(server);
        Orion.reset(server);
        try {
            var p = TestPlayers.player(h);
            ServerStage.set(server, 4);
            Orion.cancel(server, "test");
            h.assertTrue(!Nexus.saved(server), "только код — ещё не всё");
            Structures.setNexusDestroyed(server, true);
            h.assertTrue(!Nexus.saved(server), "оборона ещё впереди");
            dev.rezus.vivacore.events.Defence.setOver(server, true);
            h.assertTrue(Nexus.saved(server), "код, Нексус и оборона");
            Nexus.praise(p);
            h.assertTrue(Journal.opened(p).contains("finale_1") && Journal.next(p, Journal.FINALE) == null, "запись открыта, один раз");
        } finally {
            Orion.reset(server);
            dev.rezus.vivacore.events.Defence.setOver(server, false);
            ServerStage.set(server, stage);
            Structures.resetForTests(server);
        }
        h.succeed();
    }

    /** Без Нексуса мобы Spore вымирают за полминуты. */
    @GameTest(template = "empty", batch = "front")
    public static void sporeFades(GameTestHelper h) {
        var type = EntityType.byString("spore:inf_human").orElse(null);
        if (type == null) { // Spore есть только в полной сборке
            h.succeed();
            return;
        }
        var e = (net.minecraft.world.entity.LivingEntity) type.create(h.getLevel());
        e.setPos(h.absolutePos(new BlockPos(3, 1, 3)).getCenter());
        dev.rezus.vivacore.protection.SporeGuard.bench = true;
        h.getLevel().addFreshEntity(e);
        dev.rezus.vivacore.protection.SporeGuard.bench = false;
        for (int i = 0; i < 8; i++) Nexus.fade(h.getLevel());
        h.assertTrue(!e.isAlive(), "вымер");
        h.succeed();
    }

    /**
     * Полная сборка: ни один вид Spore не гибнет на планетах Northstar от воздуха, холода и жары, а лава и удар действуют. Виды
     * берутся из реестра, поэтому новый не выпадет. Без Spore или Northstar проверять нечего.
     */
    @GameTest(template = "empty")
    public static void sporeStandsOnPlanets(GameTestHelper h) {
        var suffocation = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("northstar", "suffocation_no_oxygen"));
        int seen = 0;
        for (net.minecraft.server.level.ServerLevel level : h.getLevel().getServer().getAllLevels()) {
            if (!level.dimension().location().getNamespace().equals("northstar")) continue;
            var types = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolder(suffocation);
            if (types.isEmpty()) continue;
            for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
                if (!dev.rezus.vivacore.protection.SporeGuard.isSporeType(type) || !(type.create(level) instanceof net.minecraft.world.entity.LivingEntity e)) continue;
                e.setPos(0.5, 200, 0.5);
                String who = type.toShortString() + " в " + level.dimension().location();
                for (var source : java.util.List.of(level.damageSources().freeze(), new net.minecraft.world.damagesource.DamageSource(types.get()))) {
                    var hit = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(e, new net.neoforged.neoforge.common.damagesource.DamageContainer(source, 5));
                    Nexus.onDamage(hit);
                    h.assertTrue(hit.isCanceled(), who + " страдает от " + source.getMsgId());
                }
                var breath = new net.neoforged.neoforge.event.entity.living.LivingBreatheEvent(e, false, 1, 1);
                Nexus.onBreathe(breath);
                h.assertTrue(breath.canBreathe(), who + " задыхается");
                var lava = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(e, new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().lava(), 5));
                Nexus.onDamage(lava);
                h.assertTrue(!lava.isCanceled(), who + ": лава действует");
                seen++;
            }
        }
        dev.rezus.vivacore.VivaCore.LOGGER.info("Viva Core: виды Spore на планетах проверены: {}", seen);
        h.succeed();
    }
}
