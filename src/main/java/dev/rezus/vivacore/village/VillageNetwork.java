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

    /** Самый длинный ответ в листе кузнеца, знаков. */
    public static final int ANSWER = 400;
    private static final StreamCodec<io.netty.buffer.ByteBuf, List<String>> ANSWERS = ByteBufCodecs.stringUtf8(ANSWER).apply(ByteBufCodecs.list(16));

    /** @param options вопросы: lang {@code vivacore.elder.ask.<id>} */
    public record Talk(Component line, List<String> options) implements CustomPacketPayload {
        public static final Type<Talk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "elder_talk"));
        static final StreamCodec<RegistryFriendlyByteBuf, Talk> CODEC = StreamCodec.composite(
                ComponentSerialization.TRUSTED_STREAM_CODEC, Talk::line,
                ByteBufCodecs.stringUtf8(32).apply(ByteBufCodecs.list(OPTIONS)), Talk::options, Talk::new);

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

    /** Разговор с жителем (Р3): чей портрет, имя с сердцами, реплика, вопросы ({@code vivacore.resident.ask.<id>}). */
    public record ResidentTalk(int entity, String who, Component title, Component line, List<String> options) implements CustomPacketPayload {
        public static final Type<ResidentTalk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "resident_talk"));
        static final StreamCodec<RegistryFriendlyByteBuf, ResidentTalk> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ResidentTalk::entity,
                ByteBufCodecs.stringUtf8(32), ResidentTalk::who,
                ComponentSerialization.TRUSTED_STREAM_CODEC, ResidentTalk::title,
                ComponentSerialization.TRUSTED_STREAM_CODEC, ResidentTalk::line,
                ByteBufCodecs.stringUtf8(32).apply(ByteBufCodecs.list(8)), ResidentTalk::options, ResidentTalk::new);

        @Override
        public Type<ResidentTalk> type() {
            return TYPE;
        }
    }

    public record ResidentAsk(int entity, String option) implements CustomPacketPayload {
        public static final Type<ResidentAsk> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "resident_ask"));
        static final StreamCodec<FriendlyByteBuf, ResidentAsk> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ResidentAsk::entity,
                ByteBufCodecs.stringUtf8(32), ResidentAsk::option, ResidentAsk::new);

        @Override
        public Type<ResidentAsk> type() {
            return TYPE;
        }
    }

    /** Лист для кузнеца: ответы игрока из мира; closed — приём закрыт, только читать. */
    public record Sheet(List<String> answers, boolean closed) implements CustomPacketPayload {
        public static final Type<Sheet> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "smith_sheet"));
        static final StreamCodec<FriendlyByteBuf, Sheet> CODEC = StreamCodec.composite(ANSWERS, Sheet::answers, ByteBufCodecs.BOOL, Sheet::closed, Sheet::new);

        @Override
        public Type<Sheet> type() {
            return TYPE;
        }
    }

    /** Лист обратно: give — «Отдать лист», нет — просто закрыл, записанное сохранить. */
    public record SheetBack(List<String> answers, boolean give) implements CustomPacketPayload {
        public static final Type<SheetBack> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "smith_sheet_back"));
        static final StreamCodec<FriendlyByteBuf, SheetBack> CODEC = StreamCodec.composite(ANSWERS, SheetBack::answers, ByteBufCodecs.BOOL, SheetBack::give, SheetBack::new);

        @Override
        public Type<SheetBack> type() {
            return TYPE;
        }
    }

    /** Чьи заказы (Р3): id заказа → житель. Клиенту — для лиц на доске; шлём при входе и после /reload. */
    public record Authors(java.util.Map<String, String> authors) implements CustomPacketPayload {
        public static final Type<Authors> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "order_authors"));
        static final StreamCodec<FriendlyByteBuf, Authors> CODEC = StreamCodec.composite(
                ByteBufCodecs.map(java.util.HashMap::new, ByteBufCodecs.stringUtf8(64), ByteBufCodecs.stringUtf8(32), 512), Authors::authors, Authors::new);

        @Override
        public Type<Authors> type() {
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
        r.playToClient(Authors.TYPE, Authors.CODEC, (a, ctx) -> ctx.enqueueWork(() -> dev.rezus.vivacore.client.OrdersScreen.authors(a.authors())));
        r.playToClient(ResidentTalk.TYPE, ResidentTalk.CODEC, (t, ctx) -> ctx.enqueueWork(() -> dev.rezus.vivacore.client.ResidentScreen.show(t)));
        r.playToClient(Sheet.TYPE, Sheet.CODEC, (s, ctx) -> ctx.enqueueWork(() -> dev.rezus.vivacore.client.SmithSheetScreen.show(s)));
        r.playToServer(SheetBack.TYPE, SheetBack.CODEC, (s, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) dev.rezus.vivacore.village.npc.SmithSheets.receive(p, s.answers(), s.give());
        }));
        r.playToServer(ResidentAsk.TYPE, ResidentAsk.CODEC, (a, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) dev.rezus.vivacore.village.npc.Talks.ask(p, a.entity(), a.option());
        }));
    }

    static void reputation(ServerPlayer p, int value, int delta, boolean magicBlocked) {
        if (p.connection != null && p.connection.hasChannel(ReputationSync.TYPE)) PacketDistributor.sendToPlayer(p, new ReputationSync(value, delta, magicBlocked));
    }

    public static void authors(ServerPlayer p, java.util.Map<String, String> authors) {
        if (p.connection != null && p.connection.hasChannel(Authors.TYPE)) PacketDistributor.sendToPlayer(p, new Authors(authors));
    }

    public static void residentTalk(ServerPlayer p, int entity, String who, Component title, Component line, List<String> options) {
        if (p.connection != null && p.connection.hasChannel(ResidentTalk.TYPE)) PacketDistributor.sendToPlayer(p, new ResidentTalk(entity, who, title, line, options));
    }

    public static void sheet(ServerPlayer p, List<String> answers, boolean closed) {
        if (p.connection != null && p.connection.hasChannel(Sheet.TYPE)) PacketDistributor.sendToPlayer(p, new Sheet(answers, closed));
    }

    /** Больше вопросов пакет не вмещает: тринадцатый оборвал бы игроку связь. */
    static final int OPTIONS = 12;

    static List<String> fit(List<String> options) {
        return options.size() > OPTIONS ? options.subList(0, OPTIONS) : options;
    }

    static void send(ServerPlayer p, Component line, List<String> options) {
        if (p.connection != null && p.connection.hasChannel(Talk.TYPE)) PacketDistributor.sendToPlayer(p, new Talk(line, fit(options)));
    }
}
