package dev.rezus.vivacore.shop;

import dev.rezus.vivacore.VivaCore;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Окно лавки: сервер шлёт товары, клиент — номер строки. */
public final class StallNetwork {
    private StallNetwork() {}

    /** @param status {@link Stall.Status#ordinal()}; left −1 — без лимита */
    public record Row(int index, boolean sell, String item, int count, int price, int left, int status) {
        static final StreamCodec<FriendlyByteBuf, Row> CODEC = StreamCodec.of((b, r) -> {
            b.writeVarInt(r.index);
            b.writeBoolean(r.sell);
            b.writeUtf(r.item);
            b.writeVarInt(r.count);
            b.writeVarInt(r.price);
            b.writeVarInt(r.left + 1);
            b.writeVarInt(r.status);
        }, b -> new Row(b.readVarInt(), b.readBoolean(), b.readUtf(), b.readVarInt(), b.readVarInt(), b.readVarInt() - 1, b.readVarInt()));
    }

    /** @param card баланс карты, −1 — карты нет; closed — «Изгою» лавка закрыта; barn — это амбар (Р4), а не лавка */
    public record State(List<Row> rows, int wallet, int card, boolean closed, boolean barn) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "stall"));
        static final StreamCodec<FriendlyByteBuf, State> CODEC = StreamCodec.composite(Row.CODEC.apply(ByteBufCodecs.list()), State::rows,
                ByteBufCodecs.VAR_INT, State::wallet, StreamCodec.of((b, v) -> b.writeVarInt(v + 1), b -> b.readVarInt() - 1), State::card,
                ByteBufCodecs.BOOL, State::closed, ByteBufCodecs.BOOL, State::barn, State::new);

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }

    public record Press(int index) implements CustomPacketPayload {
        public static final Type<Press> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "stall_press"));
        static final StreamCodec<FriendlyByteBuf, Press> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Press::index, Press::new);

        @Override
        public Type<Press> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("2");
        r.playToClient(State.TYPE, State.CODEC, (s, ctx) -> ctx.enqueueWork(() -> dev.rezus.vivacore.client.ShopScreen.show(s)));
        r.playToServer(Press.TYPE, Press.CODEC, (s, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) Stall.press(p, s.index());
        }));
    }
}
