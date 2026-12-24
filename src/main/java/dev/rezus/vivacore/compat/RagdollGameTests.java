package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Кнопка «падать тряпкой» (25.12): выбор у каждого свой и не теряется; нокдаун она не отменяет. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RagdollGameTests {
    private RagdollGameTests() {}

    /** Выключил один — у второго включено; выбор переживает запись игрока и смерть; второе нажатие включает снова. */
    @GameTest(template = "empty")
    public static void ragdollChoiceIsKept(GameTestHelper h) {
        ServerPlayer a = TestPlayers.player(h, new BlockPos(1, 2, 1)), b = TestPlayers.player(h, new BlockPos(1, 2, 1));
        h.assertFalse(Ragdolls.off(a) || Ragdolls.refuses(a), "по умолчанию включено");
        Ragdolls.toggle(a);
        h.assertTrue(Ragdolls.off(a) && Ragdolls.refuses(a) && !Ragdolls.off(b), "выключил только себе");
        CompoundTag saved = a.saveWithoutId(new CompoundTag());
        ServerPlayer back = TestPlayers.player(h, new BlockPos(1, 2, 1));
        back.load(saved);
        h.assertTrue(Ragdolls.off(back), "после перезахода выключено");
        ServerPlayer reborn = TestPlayers.player(h, new BlockPos(1, 2, 1));
        reborn.restoreFrom(a, false);
        h.assertTrue(Ragdolls.off(reborn), "после смерти выключено");
        Ragdolls.toggle(a);
        h.assertFalse(Ragdolls.off(a), "второе нажатие включает");
        h.succeed();
    }

    /** С самими модами: включено — падает, выключено — нет, в нокдауне падает и при выключенном. */
    @GameTest(template = "empty")
    public static void ragdollOffKeepsStanding(GameTestHelper h) {
        if (!Ragdolls.loaded()) {
            h.succeed();
            return;
        }
        try {
            ServerPlayer off = player(h), on = player(h), down = player(h);
            Ragdolls.toggle(off);
            h.assertFalse(falls(off), "выключено — стоит");
            h.assertTrue(falls(on), "включено — упал");
            AttachmentType<Boolean> downed = downed();
            if (downed != null) {
                Ragdolls.toggle(down);
                down.setData(downed, true);
                h.assertTrue(falls(down), "нокдаун кнопкой не отменить");
            }
        } catch (ReflectiveOperationException e) {
            h.fail("Sable Player Ragdoll изменился: " + e);
        }
        h.succeed();
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = TestPlayers.player(h, new BlockPos(1, 2, 1));
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    @SuppressWarnings("unchecked")
    private static AttachmentType<Boolean> downed() {
        return (AttachmentType<Boolean>) NeoForgeRegistries.ATTACHMENT_TYPES.get(ResourceLocation.fromNamespaceAndPath("sable_ragdoll_revival", "is_downed"));
    }

    private static final String API = "dev.leo.sableplayerragdoll.api.";

    /** Тот же вызов, что у ударов, рывков, толчка и нокдауна, сразу с позой: ответа клиента в тесте нет. true — тело появилось. */
    private static boolean falls(ServerPlayer p) throws ReflectiveOperationException {
        Class<?> options = Class.forName(API + "RagdollLaunchOptions"), pose = Class.forName(API + "RagdollPoseSnapshot"), limbs = Class.forName(API + "RagdollLimbOptions");
        Object standing = pose.getConstructor(limbs, float.class).newInstance(limbs.getMethod("defaults").invoke(null), 0F);
        return Class.forName(API + "RagdollAPI").getMethod("launch", ServerPlayer.class, Vec3.class, options, pose)
                .invoke(null, p, new Vec3(3, 3, 0), options.getMethod("defaults").invoke(null), standing) != null;
    }
}
