package dev.rezus.vivacore.knowledge.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Что записано в «Кристалл памяти»: знание и имя того, кто записал. Личная заметка не передаётся. */
public record MemoryCrystal(String knowledge, String author) {
    public static final Codec<MemoryCrystal> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("knowledge").forGetter(MemoryCrystal::knowledge),
            Codec.STRING.optionalFieldOf("author", "").forGetter(MemoryCrystal::author)).apply(i, MemoryCrystal::new));
    public static final StreamCodec<ByteBuf, MemoryCrystal> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, MemoryCrystal::knowledge,
            ByteBufCodecs.STRING_UTF8, MemoryCrystal::author, MemoryCrystal::new);
}
