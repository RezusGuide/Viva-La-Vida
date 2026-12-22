package dev.rezus.vivacore.knowledge.item;

import dev.rezus.vivacore.knowledge.ClientKnowledge;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeManager;
import dev.rezus.vivacore.knowledge.Learning;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.fml.util.thread.EffectiveSide;

/** Общее для страницы и кристалла. */
final class KnowledgeItems {
    private KnowledgeItems() {}

    /** Знание по id на той стороне, где спрашивают (имя предмета рисует клиент). null — такого знания нет. */
    @Nullable
    static Knowledge find(@Nullable String id) {
        if (id == null) return null;
        if (EffectiveSide.get().isClient()) return ClientKnowledge.index().get(id);
        var server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : KnowledgeManager.index(server).get(id);
    }

    static Component title(String id) {
        Knowledge k = find(id);
        return k == null ? Component.literal(id) : k.title();
    }

    /** Изучить знание из предмета; true — предмет потрачен не зря. Отказ объясняет над хотбаром. */
    static boolean study(ServerPlayer p, String id) {
        Knowledge k = KnowledgeManager.index(p.server).get(id);
        if (k == null) {
            p.displayClientMessage(Component.translatable("vivacore.knowledge.missing", id), true);
            return false;
        }
        if (k.kind() == Knowledge.Kind.FEAT) {
            p.displayClientMessage(Component.translatable("vivacore.knowledge.feat.own"), true);
            return false;
        }
        if (k.elderOnly()) {
            p.displayClientMessage(Component.translatable("vivacore.knowledge.elder_only"), true);
            return false;
        }
        return switch (Learning.learn(p, k)) {
            case LEARNED -> true;
            // прочитано и запомнено: страница потрачена не зря, знание придёт само
            case QUEUED -> {
                p.displayClientMessage(Component.translatable("vivacore.knowledge.queued"), true);
                yield true;
            }
            case WAITING -> {
                p.displayClientMessage(Component.translatable("vivacore.knowledge.waiting"), true);
                yield false;
            }
            case ALREADY -> {
                p.displayClientMessage(Component.translatable("vivacore.knowledge.already", k.title()), true);
                yield false;
            }
            case STAGE_CLOSED -> {
                p.displayClientMessage(Component.translatable("vivacore.knowledge.too_early"), true);
                yield false;
            }
        };
    }
}
