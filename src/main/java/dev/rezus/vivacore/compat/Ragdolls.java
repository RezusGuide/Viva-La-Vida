package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * «Тряпичное» падение (просьба Батыра, 25.12): каждый игрок включает и выключает его себе клавишей. Удар, рывок, взрыв, толчок
 * и клавиша самого мода роняют игрока одним и тем же вызовом — {@code RagdollAPI.launch}; выключено — отказ там (RagdollApiMixin).
 * <p>
 * Нокдаун не отменяется: Sable Ragdoll Revival сначала ставит метку {@code is_downed}, потом роняет тело, которое поднимает
 * товарищ. С меткой падение идёт всегда — кнопкой от нокдауна не уйти.
 * <p>
 * Выбор хранит сервер в самом игроке: переживает и перезаход, и смерть.
 */
public final class Ragdolls {
    private Ragdolls() {}

    public static final String MOD = "sable_player_ragdoll";
    private static final String OFF = "vivacore_ragdoll_off";
    private static final ResourceLocation DOWNED = ResourceLocation.fromNamespaceAndPath("sable_ragdoll_revival", "is_downed");

    /** Клиент нажал клавишу. */
    public record Toggle() implements CustomPacketPayload {
        public static final Type<Toggle> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "ragdoll_toggle"));
        static final StreamCodec<FriendlyByteBuf, Toggle> CODEC = StreamCodec.unit(new Toggle());

        @Override
        public Type<Toggle> type() {
            return TYPE;
        }
    }

    /** Необязательный канал: клиент со старым jar на сервер войдёт, просто без кнопки. */
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(Toggle.TYPE, Toggle.CODEC, (t, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p && loaded()) toggle(p);
        }));
    }

    public static boolean loaded() {
        return ModList.get().isLoaded(MOD);
    }

    public static boolean off(ServerPlayer p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(OFF);
    }

    static void toggle(ServerPlayer p) {
        CompoundTag root = p.getPersistentData(), keep = root.getCompound(Player.PERSISTED_NBT_TAG);
        boolean off = !keep.getBoolean(OFF);
        if (off) keep.putBoolean(OFF, true);
        else keep.remove(OFF);
        root.put(Player.PERSISTED_NBT_TAG, keep);
        p.displayClientMessage(Component.translatable(off ? "vivacore.ragdoll.off" : "vivacore.ragdoll.on"), true);
    }

    /** Не ронять: игрок выключил и он не в нокдауне. */
    public static boolean refuses(ServerPlayer p) {
        return off(p) && !downed(p);
    }

    /** Упасть сам захотел, а падение выключено — напомнить, какой клавишей включить. */
    public static void manual(ServerPlayer p) {
        if (refuses(p)) p.displayClientMessage(Component.translatable("vivacore.ragdoll.hint", Component.keybind("key.vivacore.ragdoll")), true);
    }

    static boolean downed(ServerPlayer p) {
        AttachmentType<?> type = NeoForgeRegistries.ATTACHMENT_TYPES.get(DOWNED);
        return type != null && p.hasData(type) && Boolean.TRUE.equals(p.getData(type));
    }
}
