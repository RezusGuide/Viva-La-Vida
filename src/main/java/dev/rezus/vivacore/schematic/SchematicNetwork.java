package dev.rezus.vivacore.schematic;

import dev.rezus.vivacore.VivaCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Файл чертежа сервер → клиент: Create показывает предпросмотр из папки schematics игрока. */
public final class SchematicNetwork {
    private SchematicNetwork() {}

    public record File(String name, byte[] data) implements CustomPacketPayload {
        public static final Type<File> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "schematic_file"));
        static final StreamCodec<ByteBuf, File> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(80), File::name,
                ByteBufCodecs.byteArray(1 << 20), File::data, File::new);

        @Override
        public Type<File> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(File.TYPE, File.CODEC, (f, ctx) -> ctx.enqueueWork(() -> {
            Schematics.save(f.name(), f.data());
        }));
    }
}
