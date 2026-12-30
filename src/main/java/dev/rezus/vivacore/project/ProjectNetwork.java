package dev.rezus.vivacore.project;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.client.ProjectScreen;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Экран терминала исследований. */
public final class ProjectNetwork {
    private ProjectNetwork() {}

    /** Состояние проекта: стадия ещё не та; идёт сбор; всё собрано; пуск был. */
    public static final int EARLY = 0, OPEN = 1, READY = 2, LAUNCHED = 3;
    public static final String START = "start";

    /** @param carry сколько подходящего у игрока с собой */
    public record Row(String item, int have, int need, int carry) {
        static final StreamCodec<ByteBuf, Row> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Row::item, ByteBufCodecs.VAR_INT, Row::have,
                ByteBufCodecs.VAR_INT, Row::need, ByteBufCodecs.VAR_INT, Row::carry, Row::new);
    }

    public record Phase(String id, List<Row> rows) {
        public static final StreamCodec<ByteBuf, Phase> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Phase::id,
                Row.CODEC.apply(ByteBufCodecs.list()), Phase::rows, Phase::new);

        public boolean done() {
            return rows.stream().allMatch(r -> r.have >= r.need);
        }
    }

    /** Сбора сейчас нет. */
    public static final Phase NONE = new Phase("", List.of());

    /** @param permille доля всего проекта; пустое имя — автоматика */
    public record Who(String name, int permille) {
        static final StreamCodec<ByteBuf, Who> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Who::name, ByteBufCodecs.VAR_INT, Who::permille, Who::new);
    }

    public record State(int status, String current, List<Phase> phases, List<Who> people) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "project"));
        static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, State::status, ByteBufCodecs.STRING_UTF8, State::current,
                Phase.CODEC.apply(ByteBufCodecs.list()), State::phases, Who.CODEC.apply(ByteBufCodecs.list()), State::people, State::new);

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }

    public record Press(String what) implements CustomPacketPayload {
        public static final Type<Press> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "project_press"));
        static final StreamCodec<ByteBuf, Press> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(256), Press::what, Press::new);

        @Override
        public Type<Press> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToClient(State.TYPE, State.CODEC, (s, ctx) -> ctx.enqueueWork(() -> ProjectScreen.show(s)));
        r.playToServer(Press.TYPE, Press.CODEC, (s, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) Project.act(p, s.what());
        }));
    }
}
