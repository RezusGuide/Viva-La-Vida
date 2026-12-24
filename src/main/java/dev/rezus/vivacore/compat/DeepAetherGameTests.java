package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.gametest.TestPlayers;
import java.lang.reflect.Field;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Падение сервера друзей 25.12: вложение игрока Deep Aether у скелета ({@code DeepAetherPlayerTickMixin}). Настоящие моды нужны в
 * run/mods (aether и deep_aether); без них проверять нечего, тест проходит. Номера в «09 Тесты» нет.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public class DeepAetherGameTests {
    private static final ResourceLocation PLAYER = ResourceLocation.fromNamespaceAndPath("deep_aether", "player");

    @GameTest(template = "empty", batch = "deep_aether", timeoutTicks = 400)
    public static void deepAetherSkeletonWithPlayerData(GameTestHelper h) throws ReflectiveOperationException {
        AttachmentType<?> type = NeoForgeRegistries.ATTACHMENT_TYPES.get(PLAYER);
        if (type == null) {
            h.succeed();
            return;
        }
        Skeleton skeleton = EntityType.SKELETON.create(h.getLevel());
        Object data = skeleton.getData(type); // вложения нет — getData его создаёт
        h.assertTrue(skeleton.hasData(type), "вложение игрока у скелета");
        String fell = tick(skeleton); // сперва вне мира: без правки упал бы весь сервер, а не тест
        h.assertTrue(fell == null, "тик скелета: " + fell);

        // у игрока всё как было: onUpdate вызван и снимает отметку «послать после входа»
        ServerPlayer p = TestPlayers.player(h);
        Object mine = p.getData(type);
        Field join = data.getClass().getDeclaredField("shouldSyncAfterJoin");
        join.setAccessible(true);
        join.setBoolean(mine, true);
        fell = tick(p);
        h.assertTrue(fell == null, "тик игрока: " + fell);
        h.assertFalse(join.getBoolean(mine), "onUpdate игрока не вызван");

        // и настоящие тики мира
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        h.getLevel().setChunkForced(at.getX() >> 4, at.getZ() >> 4, true); // без этого чанк теста сущностей может не тикать
        skeleton.setPos(Vec3.atBottomCenterOf(at));
        skeleton.setPersistenceRequired();
        skeleton.setInvulnerable(true);
        h.assertTrue(h.getLevel().addFreshEntity(skeleton), "скелет вошёл в мир");
        int born = skeleton.tickCount;
        h.succeedWhen(() -> {
            h.assertTrue(skeleton.isAlive() && skeleton.hasData(type), "скелет жив, вложение на месте; убран: " + skeleton.getRemovalReason());
            h.assertTrue(skeleton.tickCount >= born + 20, "скелет прожил тиков: " + (skeleton.tickCount - born)
                    + ", чанк тикает: " + h.getLevel().isPositionEntityTicking(skeleton.blockPosition()));
            skeleton.discard();
            h.getLevel().setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
        });
    }

    private static String tick(Entity e) {
        try {
            NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(e));
            return null;
        } catch (ClassCastException x) {
            return x.getMessage() + " @ " + x.getStackTrace()[0];
        }
    }
}
