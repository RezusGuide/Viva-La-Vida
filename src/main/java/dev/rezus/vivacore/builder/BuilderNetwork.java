package dev.rezus.vivacore.builder;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.client.PaperClient;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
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

/** Бланк и список заявок: сервер → строитель; заполненный бланк и щелчок по заявке — обратно. Всё проверяет {@link Papers}. */
public final class BuilderNetwork {
    private BuilderNetwork() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, name));
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, Component> TEXT = ComponentSerialization.STREAM_CODEC;
    private static final StreamCodec<io.netty.buffer.ByteBuf, List<UUID>> IDS = UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(64));
    /** Запас на записку в символах: сервер всё равно обрежет по конфигу. */
    private static final int LONG_TEXT = 1024;

    public record Who(UUID id, String name, boolean housed) {
        static final StreamCodec<io.netty.buffer.ByteBuf, Who> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Who::id,
                ByteBufCodecs.STRING_UTF8, Who::name, ByteBufCodecs.BOOL, Who::housed, Who::new);
    }

    /** Стройка, которую можно принять. */
    public record Row(String id, Component title) {
        static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Row::id, TEXT, Row::title, Row::new);
    }

    /** Бланк: что уже известно (вид, жильцы, название, галочки прошлого раза) и подсказки осмотра. */
    public record Form(Paper.Kind kind, String target, List<UUID> members, String title, int marks, List<Who> players, List<Row> works,
                       HouseScan.Result scan, boolean walkOk, Component walk, boolean stamp, int requests, int homeMax, int noteMax) implements CustomPacketPayload {
        public static final Type<Form> TYPE = BuilderNetwork.type("builder_form");
        static final StreamCodec<RegistryFriendlyByteBuf, Form> CODEC = StreamCodec.of((b, f) -> {
            Paper.KIND.encode(b, f.kind);
            b.writeUtf(f.target);
            IDS.encode(b, f.members);
            b.writeUtf(f.title);
            b.writeVarInt(f.marks);
            Who.CODEC.apply(ByteBufCodecs.list()).encode(b, f.players);
            Row.CODEC.apply(ByteBufCodecs.list()).encode(b, f.works);
            b.writeVarInt(f.scan.beds());
            b.writeVarInt(f.scan.dark());
            b.writeVarInt(f.scan.rooms());
            b.writeVarInt(f.scan.cells());
            b.writeBoolean(f.scan.closed());
            b.writeBoolean(f.walkOk);
            TEXT.encode(b, f.walk);
            b.writeBoolean(f.stamp);
            b.writeVarInt(f.requests);
            b.writeVarInt(f.homeMax);
            b.writeVarInt(f.noteMax);
        }, b -> new Form(Paper.KIND.decode(b), b.readUtf(), IDS.decode(b), b.readUtf(), b.readVarInt(), Who.CODEC.apply(ByteBufCodecs.list()).decode(b),
                Row.CODEC.apply(ByteBufCodecs.list()).decode(b),
                new HouseScan.Result(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean()),
                b.readBoolean(), TEXT.decode(b), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<Form> type() {
            return TYPE;
        }
    }

    public record RequestRow(int id, Paper.Kind kind, String name, Component title, BlockPos pos, ResourceLocation dimension, int minutes) {
        static final StreamCodec<RegistryFriendlyByteBuf, RequestRow> CODEC = StreamCodec.of((b, r) -> {
            b.writeVarInt(r.id);
            Paper.KIND.encode(b, r.kind);
            b.writeUtf(r.name);
            TEXT.encode(b, r.title);
            b.writeBlockPos(r.pos);
            b.writeResourceLocation(r.dimension);
            b.writeVarInt(r.minutes);
        }, b -> new RequestRow(b.readVarInt(), Paper.KIND.decode(b), b.readUtf(), TEXT.decode(b), b.readBlockPos(), b.readResourceLocation(), b.readVarInt()));
    }

    /** @param homeless кого ждёт стадия 3: активные игроки без дома с печатью */
    public record RequestList(List<RequestRow> rows, List<String> homeless) implements CustomPacketPayload {
        public static final Type<RequestList> TYPE = BuilderNetwork.type("builder_requests");
        static final StreamCodec<RegistryFriendlyByteBuf, RequestList> CODEC = StreamCodec.composite(
                RequestRow.CODEC.apply(ByteBufCodecs.list()), RequestList::rows, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), RequestList::homeless, RequestList::new);

        @Override
        public Type<RequestList> type() {
            return TYPE;
        }
    }

    public record Submit(Papers.Draft draft) implements CustomPacketPayload {
        public static final Type<Submit> TYPE = BuilderNetwork.type("builder_submit");
        static final StreamCodec<RegistryFriendlyByteBuf, Submit> CODEC = StreamCodec.of((b, s) -> {
            Paper.KIND.encode(b, s.draft.kind());
            b.writeUtf(s.draft.target());
            IDS.encode(b, s.draft.members());
            b.writeUtf(s.draft.title(), LONG_TEXT);
            b.writeVarInt(s.draft.marks());
            b.writeUtf(s.draft.note(), LONG_TEXT);
            b.writeBoolean(s.draft.stamp());
        }, b -> new Submit(new Papers.Draft(Paper.KIND.decode(b), b.readUtf(), IDS.decode(b), b.readUtf(LONG_TEXT), b.readVarInt(), b.readUtf(LONG_TEXT), b.readBoolean())));

        @Override
        public Type<Submit> type() {
            return TYPE;
        }
    }

    /** Щелчок по заявке; 0 — показать список. */
    public record Go(int id) implements CustomPacketPayload {
        public static final Type<Go> TYPE = BuilderNetwork.type("builder_go");
        static final StreamCodec<io.netty.buffer.ByteBuf, Go> CODEC = ByteBufCodecs.VAR_INT.map(Go::new, Go::id);

        @Override
        public Type<Go> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        // PaperClient грузится только в обработчике клиента
        r.playToClient(Form.TYPE, Form.CODEC, (f, ctx) -> ctx.enqueueWork(() -> PaperClient.form(f)));
        r.playToClient(RequestList.TYPE, RequestList.CODEC, (l, ctx) -> ctx.enqueueWork(() -> PaperClient.requests(l)));
        r.playToServer(Submit.TYPE, Submit.CODEC, (s, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) say(p, Papers.issue(p, s.draft()));
        }));
        r.playToServer(Go.TYPE, Go.CODEC, (g, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (g.id() == 0) Requests.open(p);
            else say(p, Requests.go(p, g.id()));
        }));
    }

    private static void say(ServerPlayer p, @javax.annotation.Nullable Component error) {
        if (error != null) p.sendSystemMessage(error.copy().withStyle(net.minecraft.ChatFormatting.RED));
    }

    static void send(ServerPlayer p, CustomPacketPayload payload) {
        if (p.connection != null && p.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(p, payload);
    }
}
