package dev.rezus.vivacore.knowledge;

import com.google.gson.JsonParser;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.stage.Stages;
import java.util.List;
import net.minecraft.server.MinecraftServer;

/** Свои знания на время GameTest — для тестов других пакетов. */
public final class TestKnowledge {
    private TestKnowledge() {}

    /** @param item id предмета, который закрывает знание */
    public static Knowledge of(String id, int stage, String item) {
        return KnowledgeLoader.parse("t_" + id + Long.toHexString(System.nanoTime()), JsonParser.parseString(
                "{\"name\":\"" + id + "\",\"stage\":\"" + Stages.name(stage) + "\",\"items\":[\"" + item + "\"]}"));
    }

    /** Знание, которое даёт только староста: id — как есть. */
    public static Knowledge elder(String id, int stage, String item) {
        return KnowledgeLoader.parse(id, JsonParser.parseString("{\"name\":\"" + id + "\",\"stage\":\"" + Stages.name(stage)
                + "\",\"items\":[\"" + item + "\"],\"learn\":[{\"type\":\"elder\"}]}"));
    }

    /** Что попало бы на страницу знания для этого игрока; null — нечего. */
    public static Knowledge page(MinecraftServer server, java.util.UUID player) {
        return KnowledgePages.pick(server, player, server.overworld().random, java.util.Set.of());
    }

    /** Знания и стадия — свои; потом как было. */
    public static void with(MinecraftServer server, int stage, List<Knowledge> list, Runnable body) {
        int before = ServerStage.get(server);
        KnowledgeManager.index(server);
        KnowledgeManager.install(new KnowledgeIndex(list), server);
        ServerStage.set(server, stage);
        try {
            body.run();
        } finally {
            ServerStage.set(server, before);
            KnowledgeManager.resetForTests();
        }
    }
}
