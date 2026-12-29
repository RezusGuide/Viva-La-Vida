package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Мобы с имплантами Chromeware не убивают игрока одним ударом (30.12, жалоба игроков). Три части:
 * <ol>
 *   <li>при запуске сервера ставим значения раздела chromed_mobs самого Chromeware ({@code mobChrome.settings}) — только в
 *       памяти, его файл не трогаем;</li>
 *   <li>враждебный моб с имплантами, сохранённый в мире до этой правки, теряет их, когда его участок загружается. Уровень
 *       моба Chromeware не хранит, поэтому снимаем всё. Мобов с именем и невраждебных (им импланты ставят сами игроки)
 *       не трогаем;</li>
 *   <li>что бы ни стояло у моба, за секунду он снимает с игрока не больше доли полного здоровья — уже после брони.</li>
 * </ol>
 */
public final class MobChrome {
    private MobChrome() {}

    private static final ResourceLocation ARCHETYPE = ResourceLocation.fromNamespaceAndPath(ChromewareCompat.MOD_ID, "archetype");
    /** Моб получил импланты уже по новым правилам. */
    private static final String FRESH = "vivacore_chrome_ok";

    public static void init(IEventBus bus) {
        // конфиги сервера к этому событию уже прочитаны
        bus.addListener(EventPriority.LOWEST, (ServerAboutToStartEvent e) -> {
            HITS.clear();
            settings(VivaConfig.mobChromeSettings());
        });
        // раньше Chromeware: он на этом событии раздаёт мобу с имплантами цели и приёмы
        bus.addListener(EventPriority.HIGHEST, (EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && e.loadedFromDisk() && e.getEntity() instanceof Mob m && old(m)) strip(m);
        });
        bus.addListener(EventPriority.LOWEST, (EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && !e.loadedFromDisk() && e.getEntity() instanceof Mob m && chromed(m)) m.getPersistentData().putBoolean(FRESH, true);
        });
        // последним: режем то, что действительно дойдёт до здоровья
        bus.addListener(EventPriority.LOWEST, MobChrome::onDamage);
    }

    @Nullable
    private static AttachmentType<?> archetype() {
        return ChromewareCompat.isLoaded() ? NeoForgeRegistries.ATTACHMENT_TYPES.get(ARCHETYPE) : null;
    }

    /** Моб, которому Chromeware поставил импланты. */
    public static boolean chromed(@Nullable Entity e) {
        AttachmentType<?> type = archetype();
        return type != null && e instanceof Mob && e.hasData(type);
    }

    // ---------------------------------------------------------------- настройки Chromeware

    /** «раздел.ключ=число» в память Chromeware. @return сколько встало */
    @SuppressWarnings("unchecked")
    static int settings(List<? extends String> lines) {
        if (!VivaConfig.mobChromeEnabled() || !ChromewareCompat.isLoaded()) return 0;
        int n = 0;
        try {
            var numbers = (Map<String, ModConfigSpec.DoubleValue>) Class.forName("com.chromeware.config.ChromewareConfig").getField("NUMBERS").get(null);
            for (String line : lines) {
                String[] s = line.split("=");
                var value = numbers.get(s[0].trim());
                if (value == null) {
                    VivaCore.LOGGER.warn("Chromeware: настройки «{}» нет, пропущена", s[0].trim());
                    continue;
                }
                value.set(Double.parseDouble(s[1].trim()));
                n++;
            }
            VivaCore.LOGGER.info("Chromeware: импланты мобов — выставлено настроек {}", n);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            VivaCore.LOGGER.warn("Chromeware: настройки мобов не выставлены ({}), остаётся предел урона", e.toString());
        }
        return n;
    }

    // ---------------------------------------------------------------- старые мобы

    /** Враждебный безымянный моб, получивший импланты до этой правки. */
    static boolean old(Mob m) {
        return VivaConfig.mobChromeEnabled() && VivaConfig.mobChromeStripOld() && m instanceof Enemy && !m.hasCustomName() && chromed(m)
                && !m.getPersistentData().getBoolean(FRESH);
    }

    /** Снять с моба всё, что поставил Chromeware. */
    static void strip(Mob m) {
        List<AttachmentType<?>> mine = new ArrayList<>();
        for (var e : NeoForgeRegistries.ATTACHMENT_TYPES.entrySet()) {
            if (e.getKey().location().getNamespace().equals(ChromewareCompat.MOD_ID) && m.hasData(e.getValue())) mine.add(e.getValue());
        }
        mine.forEach(m::removeData);
        BuiltInRegistries.ATTRIBUTE.holders().forEach(a -> {
            var instance = m.getAttribute(a);
            if (instance == null) return;
            for (AttributeModifier x : List.copyOf(instance.getModifiers())) {
                if (x.id().getNamespace().equals(ChromewareCompat.MOD_ID)) instance.removeModifier(x.id());
            }
        });
        if (m.getHealth() > m.getMaxHealth()) m.setHealth(m.getMaxHealth());
    }

    // ---------------------------------------------------------------- предел урона

    /** Сколько моб снял с игрока за текущую секунду. */
    private static final class Hit {
        UUID victim;
        long from;
        double done;
    }

    private static final Map<Entity, Hit> HITS = new WeakHashMap<>();

    static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() <= 0 || !VivaConfig.mobChromeEnabled()) return;
        Entity by = event.getSource().getEntity();
        if (!chromed(by)) return;
        event.setNewDamage((float) take(by, p.getUUID(), event.getNewDamage(), p.getMaxHealth() * VivaConfig.mobChromeMaxShare(), p.serverLevel().getGameTime()));
    }

    /** Сколько из урона пройдёт: за 20 тиков с первого удара — не больше max. */
    static double take(Entity by, UUID victim, double damage, double max, long now) {
        Hit h = HITS.computeIfAbsent(by, e -> new Hit());
        if (!victim.equals(h.victim) || now - h.from >= 20 || now < h.from) {
            h.victim = victim;
            h.from = now;
            h.done = 0;
        }
        double part = Math.min(damage, Math.max(0, max - h.done));
        h.done += part;
        return part;
    }
}
