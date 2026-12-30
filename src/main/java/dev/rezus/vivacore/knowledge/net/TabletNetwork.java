package dev.rezus.vivacore.knowledge.net;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.client.TabletClient;
import dev.rezus.vivacore.knowledge.Tablet;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Пакеты планшета: просьба открыть, данные экрана, сохранение заметки. */
public final class TabletNetwork {
    private TabletNetwork() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, name));
    }

    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(256);

    /** «Найдено found из total». */
    public record Progress(String id, int found, int total) {
        static final StreamCodec<ByteBuf, Progress> CODEC = StreamCodec.composite(
                ID, Progress::id, ByteBufCodecs.VAR_INT, Progress::found, ByteBufCodecs.VAR_INT, Progress::total, Progress::new);
    }

    /** Запись журнала: пустой id — ещё не открыта. */
    public record Page(String id, int section, int stage) {
        static final StreamCodec<ByteBuf, Page> CODEC = StreamCodec.composite(
                ID, Page::id, ByteBufCodecs.VAR_INT, Page::section, ByteBufCodecs.VAR_INT, Page::stage, Page::new);
    }

    /**
     * Сервер → клиент: открыть планшет.
     *
     * @param page     id знания или страница {@link Tablet}
     * @param revealed правда о Живе открыта — технический вид
     * @param unmask   показать «маска спадает»
     * @param progress собранное для знаний по ингредиентам и счёт подвигов
     * @param missing  умения текущей стадии, которых нет ни у кого
     * @param homes    стадия 2: у скольких активных игроков дом с печатью; −1 — испытания с домами сейчас нет
     * @param homesWait ники тех, чьих домов с печатью ждут
     * @param lab      метка «Лаборатория», hold — «Третий трюм» (Milestones.site); пусто — ещё рано
     * @param project  стадия 4: чего не хватает текущей фазе «Пускового комплекса»; пустой id — сбора нет
     * @param waiting  заработанные знания, что ждут своей цепочки (часть Б)
     */
    public record State(String page, boolean revealed, boolean unmask, int stage, Map<String, String> notes,
                        List<Progress> progress, List<String> missing, int required, List<Page> journal,
                        java.util.Optional<net.minecraft.core.BlockPos> village, int rods, int rodsNeed, List<String> waiting,
                        int homes, int homesNeed, List<String> homesWait, java.util.Optional<net.minecraft.core.BlockPos> lab,
                        java.util.Optional<net.minecraft.core.BlockPos> hold,
                        dev.rezus.vivacore.project.ProjectNetwork.Phase project) implements CustomPacketPayload {
        public static final Type<State> TYPE = TabletNetwork.type("tablet_state");
        private static final StreamCodec<ByteBuf, Map<String, String>> NOTES = ByteBufCodecs.map(HashMap::new, ID, ID);
        private static final StreamCodec<ByteBuf, List<Progress>> PROGRESS = Progress.CODEC.apply(ByteBufCodecs.list());
        private static final StreamCodec<ByteBuf, List<Page>> PAGES = Page.CODEC.apply(ByteBufCodecs.list());
        private static final StreamCodec<ByteBuf, java.util.Optional<net.minecraft.core.BlockPos>> VILLAGE =
                ByteBufCodecs.optional(net.minecraft.core.BlockPos.STREAM_CODEC);
        private static final StreamCodec<ByteBuf, List<String>> IDS = ID.apply(ByteBufCodecs.list());
        public static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.of((buf, s) -> {
            ID.encode(buf, s.page);
            buf.writeBoolean(s.revealed);
            buf.writeBoolean(s.unmask);
            buf.writeByte(s.stage);
            NOTES.encode(buf, s.notes);
            PROGRESS.encode(buf, s.progress);
            IDS.encode(buf, s.missing);
            buf.writeShort(s.required);
            PAGES.encode(buf, s.journal);
            VILLAGE.encode(buf, s.village);
            buf.writeInt(s.rods);
            buf.writeInt(s.rodsNeed);
            IDS.encode(buf, s.waiting);
            buf.writeInt(s.homes);
            buf.writeInt(s.homesNeed);
            IDS.encode(buf, s.homesWait);
            VILLAGE.encode(buf, s.lab);
            VILLAGE.encode(buf, s.hold);
            dev.rezus.vivacore.project.ProjectNetwork.Phase.CODEC.encode(buf, s.project);
        }, buf -> new State(ID.decode(buf), buf.readBoolean(), buf.readBoolean(), buf.readByte(),
                NOTES.decode(buf), PROGRESS.decode(buf), IDS.decode(buf), buf.readShort(), PAGES.decode(buf), VILLAGE.decode(buf),
                buf.readInt(), buf.readInt(), IDS.decode(buf), buf.readInt(), buf.readInt(), IDS.decode(buf), VILLAGE.decode(buf), VILLAGE.decode(buf),
                dev.rezus.vivacore.project.ProjectNetwork.Phase.CODEC.decode(buf)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Клиент → сервер: клавиша или кнопка «открыть планшет». */
    public record Open(String page) implements CustomPacketPayload {
        public static final Type<Open> TYPE = TabletNetwork.type("tablet_open");
        public static final StreamCodec<ByteBuf, Open> CODEC = ID.map(Open::new, Open::page);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Клиент → сервер: личная заметка к знанию. */
    public record SetNote(String id, String text) implements CustomPacketPayload {
        public static final Type<SetNote> TYPE = TabletNetwork.type("tablet_note");
        public static final StreamCodec<ByteBuf, SetNote> CODEC =
                StreamCodec.composite(ID, SetNote::id, ID, SetNote::text, SetNote::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("5");
        registrar.playToClient(State.TYPE, State.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> TabletClient.show(payload)));
        registrar.playToServer(Open.TYPE, Open.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) Tablet.open(p, payload.page());
        }));
        registrar.playToServer(SetNote.TYPE, SetNote.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) Tablet.setNote(p, payload.id(), payload.text());
        }));
    }

    public static boolean canReceive(ServerPlayer p) {
        return p.connection != null && p.connection.hasChannel(State.TYPE);
    }

    public static void send(ServerPlayer p, State state) {
        PacketDistributor.sendToPlayer(p, state);
    }
}
