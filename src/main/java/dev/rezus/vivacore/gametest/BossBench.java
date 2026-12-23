package dev.rezus.vivacore.gametest;

import com.mojang.brigadier.CommandDispatcher;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.protection.SporeGuard;
import dev.rezus.vivacore.stage.ServerStage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Время боя с боссами на копии полной сборки: команда {@code vivaboss} ставит боссов в 400 блоках друг от друга, у каждого один
 * бот. «Меч» — 14 урона раз в 12 тиков, «пушка» — 40 раз в 5 тиков. Итоги — строки «БОСС» в логе. Только с флагом
 * {@code -Dvivacore.fullPackTests=true}. Ждать до 12 минут игры; быстрее — {@code tick rate 100}.
 */
public final class BossBench {
    private BossBench() {}

    private record Case(String type, boolean gun) {}

    private static final List<Case> CASES = List.of(new Case("vivacore:mech_titan", false), new Case("vivacore:mech_titan", true),
            new Case("spore:proto", false), new Case("spore:proto", true),
            new Case("block_factorys_bosses:infernal_dragon", false), new Case("block_factorys_bosses:infernal_dragon", true));

    private static final class Fight {
        Case what;
        LivingEntity boss;
        ServerPlayer bot;
        BlockPos at;
        double low;
        boolean over;
    }

    private static final List<Fight> FIGHTS = new ArrayList<>();
    private static int ticks, stage;
    private static boolean registered;

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (!registered) NeoForge.EVENT_BUS.addListener(BossBench::tick);
        registered = true;
        dispatcher.register(Commands.literal("vivaboss").requires(s -> s.hasPermission(4)).executes(ctx -> {
            ServerLevel level = ctx.getSource().getServer().overworld();
            BlockPos from = BlockPos.containing(ctx.getSource().getPosition());
            FIGHTS.clear();
            ticks = 0;
            stage = ServerStage.get(ctx.getSource().getServer());
            ServerStage.set(ctx.getSource().getServer(), 4); // раньше Прото-разум неуязвим
            for (Case c : CASES) {
                Fight f = new Fight();
                f.what = c;
                BlockPos p = from.offset(400 * FIGHTS.size(), 0, 0);
                ChunkPos chunk = new ChunkPos(p);
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    level.setChunkForced(chunk.x + x, chunk.z + z, true);
                    level.getChunk(chunk.x + x, chunk.z + z);
                }
                f.at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
                FIGHTS.add(f);
            }
            return FIGHTS.size();
        }));
    }

    private static void begin(ServerLevel level, Fight f) {
        if (!(BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(f.what.type())).create(level) instanceof Mob m)) return;
        m.moveTo(f.at.getX() + 0.5, f.at.getY(), f.at.getZ() + 0.5, 0, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(f.at), MobSpawnType.COMMAND, null);
        if (f.what.type().equals("spore:proto")) {
            m.addTag("proto_nai"); // иначе Inquisition грузит землю вокруг
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            m.setHealth(1000);
        }
        m.setNoAi(true); // меряем скорость, а не бой: босс стоит
        SporeGuard.bench = true;
        level.addFreshEntity(m);
        SporeGuard.bench = false;
        f.boss = m;
        f.low = m.getHealth();
        f.bot = TestPlayers.detached(level, f.at.offset(4, 0, 0).getBottomCenter(), "bench_boss" + FIGHTS.indexOf(f));
        level.addNewPlayer(f.bot);
        VivaCore.LOGGER.info("БОСС {} {} начат, здоровье {}", f.what.type(), f.what.gun() ? "пушка" : "меч", m.getHealth());
    }

    private static void tick(ServerTickEvent.Post event) {
        if (FIGHTS.isEmpty()) return;
        ServerLevel level = event.getServer().overworld();
        ticks++;
        if (ticks < 100) return;
        if (ticks == 100) for (Fight f : FIGHTS) begin(level, f);
        for (Fight f : FIGHTS) {
            if (f.over || f.boss == null) continue;
            f.bot.setHealth(f.bot.getMaxHealth());
            if (ticks % (f.what.gun() ? 5 : 12) == 0) {
                f.boss.hurt(f.what.gun() ? level.damageSources().explosion(f.bot, f.bot) : level.damageSources().playerAttack(f.bot), f.what.gun() ? 40 : 14);
            }
            if (!f.boss.isAlive() || f.boss.isRemoved() || ticks > 100 + 20 * 60 * 14) end(level, f);
            else if (ticks % 1200 == 100) VivaCore.LOGGER.info("БОСС {} {}: {} мин, здоровье {}", f.what.type(), f.what.gun() ? "пушка" : "меч", (ticks - 100) / 1200, (int) f.boss.getHealth());
        }
        if (FIGHTS.stream().allMatch(f -> f.over || f.boss == null)) {
            for (Fight f : FIGHTS) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                level.setChunkForced(new ChunkPos(f.at).x + x, new ChunkPos(f.at).z + z, false);
            }
            FIGHTS.clear();
            ServerStage.set(event.getServer(), stage);
            VivaCore.LOGGER.info("БОСС окончен");
        }
    }

    private static void end(ServerLevel level, Fight f) {
        f.over = true;
        VivaCore.LOGGER.info("БОСС {} {}: {} за {} мин", f.what.type(), f.what.gun() ? "пушка" : "меч", f.boss.isAlive() ? "ЖИВ" : "убит",
                String.format("%.1f", (ticks - 100) / 1200.0));
        f.boss.discard();
        level.removePlayerImmediately(f.bot, Entity.RemovalReason.DISCARDED);
    }
}
