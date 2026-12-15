package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaCore;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Сервер → клиент: идущие ивенты для плашек внизу справа (вместо полос босса — решение Батыра 15.12). */
public final class EventNetwork {
    private EventNetwork() {}

    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(256);

    /**
     * Одна плашка.
     *
     * @param kind      вид ивента ({@link EventKind#id})
     * @param icon      сущность босса (для иконки-яйца); у других видов пусто
     * @param remaining осталось, тики
     * @param total     всего, тики
     */
    public record Entry(String kind, String icon, int remaining, int total) {
        static final StreamCodec<ByteBuf, Entry> CODEC = StreamCodec.composite(ID, Entry::kind, ID, Entry::icon,
                ByteBufCodecs.VAR_INT, Entry::remaining, ByteBufCodecs.VAR_INT, Entry::total, Entry::new);
    }

    public record Hud(List<Entry> entries) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "event_hud"));
        public static final StreamCodec<ByteBuf, Hud> CODEC = Entry.CODEC.apply(ByteBufCodecs.list()).map(Hud::new, Hud::entries);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Hud.TYPE, Hud.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> dev.rezus.vivacore.client.EventHud.update(payload.entries())));
    }

    static void send(ServerPlayer p, Hud hud) {
        if (p.connection != null && p.connection.hasChannel(Hud.TYPE)) PacketDistributor.sendToPlayer(p, hud);
    }
}
