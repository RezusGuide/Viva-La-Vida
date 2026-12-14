package dev.rezus.vivacore.companion;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.compat.BoryaBridge;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Реплики котов о чужих котах. Сам мод кота здесь не стоит (Fabric): с ним — проверка в клиенте, docs/borya.md. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CatChatterGameTests {
    private CatChatterGameTests() {}

    @GameTest(template = "empty")
    public static void catsTalkOncePerCooldown(GameTestHelper h) {
        CatChatter.reset();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        long pause = VivaConfig.catChatterCooldownSeconds() * 20L;
        h.assertTrue(!CatChatter.tryMeet(a, a, 0), "коты одного хозяина не знакомятся");
        h.assertTrue(CatChatter.tryMeet(a, b, 0), "первая встреча");
        h.assertTrue(!CatChatter.tryMeet(b, a, pause - 1), "та же пара в другом порядке молчит");
        h.assertTrue(CatChatter.tryMeet(a, c, 1), "другая пара не ждёт");
        h.assertTrue(CatChatter.tryMeet(b, a, pause), "после паузы говорят снова");
        CatChatter.reset();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void allCatLinesExist(GameTestHelper h) {
        Language lang = Language.getInstance();
        for (int i = 1; i <= CatChatter.MEET_LINES; i++) h.assertTrue(lang.has("vivacore.companion.meet." + i), "нет meet." + i);
        for (int i = 1; i <= CatChatter.REPLY_LINES; i++) h.assertTrue(lang.has("vivacore.companion.reply." + i), "нет reply." + i);
        h.assertTrue(!lang.has("vivacore.companion.meet." + (CatChatter.MEET_LINES + 1)), "лишняя реплика: поправь MEET_LINES");
        h.assertTrue(!lang.has("vivacore.companion.reply." + (CatChatter.REPLY_LINES + 1)), "лишняя реплика: поправь REPLY_LINES");
        h.succeed();
    }

    /** Ванильный кот — не наш: мост его не трогает и не ломается. */
    @GameTest(template = "empty")
    public static void vanillaCatIsIgnored(GameTestHelper h) {
        var cat = h.spawn(EntityType.CAT, BlockPos.ZERO);
        h.assertTrue(BoryaBridge.cat(cat) == null, "ванильный кот принят за личного");
        cat.discard();
        h.succeed();
    }
}
