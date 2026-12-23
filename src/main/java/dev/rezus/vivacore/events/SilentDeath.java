package dev.rezus.vivacore.events;

import dev.rezus.vivacore.knowledge.Feats;
import dev.rezus.vivacore.knowledge.KnowledgePages;
import dev.rezus.vivacore.orders.Orders;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Босс, который умирает «молча»: Йети из Bosses'Rise не зовёт die(), а роняет добычу, застывает статуей и исчезает от следующего удара.
 * LivingDeathEvent при этом нет — охота не кончалась, подвиги, страницы и заказы не засчитывались. Признак — добыча с ещё живого босса.
 * Другим модам событие не рассылаем: только наши обработчики. Найдено стендом на полной сборке 23.12 (docs/event-bench.md).
 */
public final class SilentDeath {
    private static final String MOD = "block_factorys_bosses", DONE = "vivacore_silent_death";

    private SilentDeath() {}

    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Mob mob && !mob.isDeadOrDying() && !mob.level().isClientSide()
                && BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals(MOD)) died(mob, event.getSource());
    }

    static void died(Mob mob, DamageSource source) {
        if (mob.getPersistentData().getBoolean(DONE)) return;
        mob.getPersistentData().putBoolean(DONE, true);
        LivingDeathEvent death = new LivingDeathEvent(mob, source);
        Feats.onDeath(death);
        KnowledgePages.onDeath(death);
        Orders.onDeath(death);
        BossHuntEvent.onDeath(death); // последним: событие кончается, а подвиги смотрят, идёт ли оно
        BossPace.forget(mob);
    }
}
