package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Мобы с имплантами не убивают одним ударом. С настоящим Chromeware проверено отдельно, на полной сборке. */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MobChromeGameTests {
    private MobChromeGameTests() {}

    /** За секунду — не больше предела; новая секунда, другая жертва и другой моб считаются заново. */
    @GameTest(template = "empty", batch = "mob_chrome")
    public static void mobChromeDamageLimit(GameTestHelper h) {
        var a = EntityType.ZOMBIE.create(h.getLevel());
        var b = EntityType.ZOMBIE.create(h.getLevel());
        UUID p = UUID.randomUUID(), q = UUID.randomUUID();
        double one = MobChrome.take(a, p, 500, 7, 100), rest = MobChrome.take(a, p, 5, 7, 110), next = MobChrome.take(a, p, 5, 7, 120),
                over = MobChrome.take(a, p, 5, 7, 125), other = MobChrome.take(a, q, 5, 7, 126), mob = MobChrome.take(b, p, 3, 7, 126);
        h.assertTrue(one == 7 && rest == 0 && next == 5 && over == 2 && other == 5 && mob == 3,
                "урон: " + one + " " + rest + " " + next + " " + over + " " + other + " " + mob);
        h.succeed();
    }

    /** Обычный зомби ограничением не затронут; строки настроек по умолчанию проходят проверку конфига. */
    @GameTest(template = "empty", batch = "mob_chrome")
    public static void mobChromeLeavesOthers(GameTestHelper h) {
        var z = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(!MobChrome.chromed(z) && !MobChrome.chromed(null) && !MobChrome.old(z), "обычный зомби — без имплантов");
        List<? extends String> lines = VivaConfig.MOB_CHROME_SETTINGS.getDefault();
        h.assertTrue(lines.size() == 9 && VivaConfig.MOB_CHROME_SETTINGS.getSpec().test(lines), "строки настроек: " + lines);
        if (!ChromewareCompat.isLoaded()) h.assertTrue(MobChrome.settings(lines) == 0, "без Chromeware ничего не ставим");
        else h.assertTrue(MobChrome.settings(lines) == lines.size(), "Chromeware знает все настройки");
        h.succeed();
    }
}
