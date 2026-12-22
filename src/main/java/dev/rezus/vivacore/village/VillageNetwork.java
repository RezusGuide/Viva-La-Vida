package dev.rezus.vivacore.village;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.client.ElderScreen;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Разговор со старостой: сервер шлёт фразу и вопросы, клиент — выбранный вопрос. */
public final class VillageNetwork {
    private VillageNetwork() {}

    /** @param options вопросы: lang {@code vivacore.elder.ask.<id>} */
    public record Talk(Component line, List<String> options) implements CustomPacketPayload {
        public static final Type<Talk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "elder_talk"));
        static final StreamCodec<RegistryFriendlyByteBuf, Talk> CODEC = StreamCodec.composite(
                ComponentSerialization.TRUSTED_STREAM_CODEC, Talk::line,
                ByteBufCodecs.stringUtf8(32).apply(ByteBufCodecs.list(12)), Talk::options, Talk::new);

        @Override
        public Type<Talk> type() {
            return TYPE;
        }
    }

    public record Ask(String option) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "elder_ask"));
        static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(32), Ask::option, Ask::new);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /** Репутация в деревне: значение, на сколько изменилась (0 — без значка), закрыта ли магия. */
    public record ReputationSync(int value, int delta, boolean magicBlocked) implements CustomPacketPayload {
        public static final Type<ReputationSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "reputation"));
        static final StreamCodec<FriendlyByteBuf, ReputationSync> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ReputationSync::value,
                ByteBufCodecs.VAR_INT, ReputationSync::delta, ByteBufCodecs.BOOL, ReputationSync::magicBlocked, ReputationSync::new);

        @Override
        public Type<ReputationSync> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        // ElderScreen грузится только в обработчике клиента
        r.playToClient(Talk.TYPE, Talk.CODEC, (t, ctx) -> ctx.enqueueWork(() -> ElderScreen.show(t)));
        r.playToClient(ReputationSync.TYPE, ReputationSync.CODEC, (s, ctx) -> ctx.enqueueWork(() ->
                dev.rezus.vivacore.client.ReputationHud.receive(s.value(), s.delta(), s.magicBlocked())));
        r.playToServer(Ask.TYPE, Ask.CODEC, (a, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) Elder.ask(p, a.option());
        }));
    }

    static void reputation(ServerPlayer p, int value, int delta, boolean magicBlocked) {
        if (p.connection != null && p.connection.hasChannel(ReputationSync.TYPE)) PacketDistributor.sendToPlayer(p, new ReputationSync(value, delta, magicBlocked));
    }

    static void send(ServerPlayer p, Component line, List<String> options) {
        if (p.connection != null && p.connection.hasChannel(Talk.TYPE)) PacketDistributor.sendToPlayer(p, new Talk(line, options));
    }
}
