package dev.rezus.vivacore.orders;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.client.OrdersScreen;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Экран заказов: сервер присылает строки, клиент — id нажатого заказа. */
public final class OrdersNetwork {
    private OrdersNetwork() {}

    /** @param by общая доска: кто сдал заказ раньше этого игрока; пусто — никто (или сдал он сам)
     *  @param days дальняя посылка: сколько дней её ещё ждут; 0 — обычный заказ, только сегодня */
    public record Row(String id, int type, String target, int count, int spurs, int have, boolean done, BlockPos to, String by, int days) {
        static final StreamCodec<FriendlyByteBuf, Row> CODEC = StreamCodec.of((b, r) -> {
            b.writeUtf(r.id);
            b.writeVarInt(r.type);
            b.writeUtf(r.target);
            b.writeVarInt(r.count);
            b.writeVarInt(r.spurs);
            b.writeVarInt(r.have);
            b.writeBoolean(r.done);
            b.writeBlockPos(r.to);
            b.writeUtf(r.by);
            b.writeVarInt(r.days);
        }, b -> new Row(b.readUtf(), b.readVarInt(), b.readUtf(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readBlockPos(), b.readUtf(), b.readVarInt()));
    }

    /**
     * Заводской заказ, общий на сервер.
     *
     * @param days  сколько дней его ещё ждут; 0 — идёт оборона, срок стоит
     * @param mine  сколько подходящего у игрока в сумке (не больше остатка)
     * @param given сколько он уже внёс
     * @param by    кто сколько внёс, больший вклад — первым
     */
    public record Factory(String id, String item, int count, int have, int days, int coins, int bonus, int mine, int given, List<FactoryOrders.Name> by) {
        static final StreamCodec<FriendlyByteBuf, Factory> CODEC = StreamCodec.of((b, f) -> {
            b.writeUtf(f.id);
            b.writeUtf(f.item);
            for (int n : new int[] {f.count, f.have, f.days, f.coins, f.bonus, f.mine, f.given}) b.writeVarInt(n);
            b.writeCollection(f.by, (x, n) -> {
                x.writeUtf(n.name());
                x.writeVarInt(n.amount());
            });
        }, b -> new Factory(b.readUtf(), b.readUtf(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                b.readList(x -> new FactoryOrders.Name(x.readUtf(), x.readVarInt()))));
    }

    /** @param elder заказы открыл староста, а не доска
     *  @param factory заводской заказ: ни одного или один */
    public record State(boolean elder, List<Row> rows, int coins, int cap, int total, List<Factory> factory) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "orders"));
        static final StreamCodec<FriendlyByteBuf, State> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, State::elder,
                Row.CODEC.apply(ByteBufCodecs.list()), State::rows, ByteBufCodecs.VAR_INT, State::coins, ByteBufCodecs.VAR_INT, State::cap,
                ByteBufCodecs.VAR_INT, State::total, Factory.CODEC.apply(ByteBufCodecs.list()), State::factory, State::new);

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }

    public record Press(String id) implements CustomPacketPayload {
        public static final Type<Press> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "orders_press"));
        static final StreamCodec<FriendlyByteBuf, Press> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(64), Press::id, Press::new);

        @Override
        public Type<Press> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("2");
        r.playToClient(State.TYPE, State.CODEC, (s, ctx) -> ctx.enqueueWork(() -> OrdersScreen.show(s)));
        r.playToServer(Press.TYPE, Press.CODEC, (s, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) Orders.act(p, s.id());
        }));
    }
}
