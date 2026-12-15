package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * «Весна Живы» — передышка: в верхнем мире не появляются обычные враждебные мобы, а посевы и саженцы рядом с игроками
 * растут быстрее. Рост — лишние случайные тики блоков, без костной муки.
 */
public final class SpringEvent extends EventLogic {
    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        if (server.getTickCount() % 20 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level().dimension() == Level.OVERWORLD && !p.isSpectator()) grow(p.serverLevel(), p.blockPosition(), VivaConfig.springGrowthTries());
        }
    }

    /** tries случайных блоков вокруг center: посевы и саженцы получают случайный тик. Сколько их было. */
    static int grow(ServerLevel level, BlockPos center, int tries) {
        RandomSource random = level.getRandom();
        int r = VivaConfig.springRadius(), grown = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < tries; i++) {
            pos.set(center.getX() + random.nextInt(2 * r + 1) - r, center.getY() + random.nextInt(13) - 6, center.getZ() + random.nextInt(2 * r + 1) - r);
            if (!level.isLoaded(pos)) continue;
            BlockState s = level.getBlockState(pos);
            if (!s.isRandomlyTicking() || !(s.is(BlockTags.CROPS) || s.is(BlockTags.SAPLINGS))) continue;
            s.randomTick(level, pos.immutable(), random);
            grown++;
        }
        return grown;
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.spring");
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.event.spring.start", EventText.daysText(EventText.days(e.total())));
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable("vivacore.event.spring.end");
    }
}
