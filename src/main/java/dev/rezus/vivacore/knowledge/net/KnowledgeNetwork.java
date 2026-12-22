package dev.rezus.vivacore.knowledge.net;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.client.KnowledgeClient;
import dev.rezus.vivacore.knowledge.Knowledge;
import dev.rezus.vivacore.knowledge.KnowledgeIndex;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Сервер → клиент: список знаний (вход и /reload). Что из них изучено — клиент знает от AStages. */
public final class KnowledgeNetwork {
    private KnowledgeNetwork() {}

    /** all — знания; recipeStages — стадии по рецепту (задача 18): их считает сервер, у клиента нет таблиц добычи. */
    public record SyncIndex(Collection<Knowledge> all, java.util.Map<net.minecraft.world.item.Item, Integer> recipeStages)
            implements CustomPacketPayload {
        public static final Type<SyncIndex> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "knowledge_index"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncIndex> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.all.size());
                    for (Knowledge k : p.all) write(buf, k);
                    buf.writeVarInt(p.recipeStages.size());
                    p.recipeStages.forEach((item, s) -> {
                        buf.writeVarInt(BuiltInRegistries.ITEM.getId(item));
                        buf.writeVarInt(s);
                    });
                },
                buf -> {
                    int n = buf.readVarInt();
                    List<Knowledge> l = new ArrayList<>();
                    for (int i = 0; i < n; i++) l.add(read(buf));
                    int m = buf.readVarInt();
                    java.util.Map<net.minecraft.world.item.Item, Integer> stages = new java.util.IdentityHashMap<>();
                    for (int i = 0; i < m; i++) stages.put(BuiltInRegistries.ITEM.byId(buf.readVarInt()), buf.readVarInt());
                    return new SyncIndex(l, stages);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static void write(RegistryFriendlyByteBuf buf, Knowledge k) {
        buf.writeUtf(k.id());
        buf.writeUtf(k.name());
        buf.writeUtf(k.text());
        buf.writeUtf(k.hint());
        buf.writeVarInt(k.stage());
        ids(buf, k.items(), BuiltInRegistries.ITEM);
        ids(buf, k.blocks(), BuiltInRegistries.BLOCK);
        ids(buf, k.entities(), BuiltInRegistries.ENTITY_TYPE);
        buf.writeEnum(k.kind());
        buf.writeCollection(k.requires(), net.minecraft.network.FriendlyByteBuf::writeUtf);
        buf.writeVarInt(k.icon() == null ? -1 : BuiltInRegistries.ITEM.getId(k.icon()));
    }

    private static Knowledge read(RegistryFriendlyByteBuf buf) {
        // способы изучения клиенту не нужны: изучение считает сервер
        return new Knowledge(buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readVarInt(),
                ids(buf, BuiltInRegistries.ITEM), ids(buf, BuiltInRegistries.BLOCK), ids(buf, BuiltInRegistries.ENTITY_TYPE), List.of(),
                buf.readEnum(Knowledge.Kind.class), buf.readList(net.minecraft.network.FriendlyByteBuf::readUtf), icon(buf.readVarInt()), null);
    }

    @javax.annotation.Nullable
    private static net.minecraft.world.item.Item icon(int id) {
        return id < 0 ? null : BuiltInRegistries.ITEM.byId(id);
    }

    private static <T> void ids(RegistryFriendlyByteBuf buf, Set<T> set, Registry<T> registry) {
        buf.writeVarInt(set.size());
        for (T t : set) buf.writeVarInt(registry.getId(t));
    }

    private static <T> Set<T> ids(RegistryFriendlyByteBuf buf, Registry<T> registry) {
        int n = buf.readVarInt();
        Set<T> out = new LinkedHashSet<>();
        for (int i = 0; i < n; i++) {
            T t = registry.byId(buf.readVarInt());
            if (t != null) out.add(t);
        }
        return out;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToClient(SyncIndex.TYPE, SyncIndex.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> KnowledgeClient.onIndex(new KnowledgeIndex(payload.all()), payload.recipeStages())));
    }

    public static void sendIndex(ServerPlayer player, KnowledgeIndex index) {
        if (player.connection == null || !player.connection.hasChannel(SyncIndex.TYPE)) return;
        PacketDistributor.sendToPlayer(player, new SyncIndex(List.copyOf(index.all()), dev.rezus.vivacore.knowledge.RecipeStages.forSync()));
    }
}
