package dev.rezus.vivacore.compat;

import dev.rezus.vivacore.missile.BallisticMissile;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import rbasamoyai.createbigcannons.index.CBCEntityTypes;
import rbasamoyai.createbigcannons.index.CBCMunitionPropertiesHandlers;
import rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile;
import rbasamoyai.createbigcannons.munitions.autocannon.AutocannonRoundItem;
import rbasamoyai.createbigcannons.munitions.autocannon.config.AutocannonProjectilePropertiesComponent;

/**
 * Create Big Cannons 5.11.7: снаряд-перехватчик для автопушки (задача 22, продолжение, п. A). Класс грузится, только если
 * мод есть. Летит бронебойный снаряд CBC (тот же тип сущности — баллистику по нему уже считают CBC и Create: Radars, своих
 * рендера и файлов свойств не нужно), а наш он по метке {@link BallisticMissile#INTERCEPTOR_TAG}. В гильзу вставляется
 * обычным рецептом CBC (cartridge_assembly принимает любой AutocannonRoundItem).
 */
public final class CbcCompat {
    private CbcCompat() {}

    public static Item interceptor(Item.Properties properties) {
        return new InterceptorRoundItem(properties);
    }

    /** Снаряд большой пушки (не автопушки). */
    public static boolean isBigShell(net.minecraft.world.entity.Entity e) {
        return e instanceof rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile;
    }

    static final class InterceptorRoundItem extends AutocannonRoundItem {
        InterceptorRoundItem(Properties properties) {
            super(properties);
        }

        @Override
        public AbstractAutocannonProjectile getAutocannonProjectile(ItemStack stack, Level level) {
            AbstractAutocannonProjectile p = CBCEntityTypes.AP_AUTOCANNON.create(level);
            if (p != null) p.addTag(BallisticMissile.INTERCEPTOR_TAG);
            return p;
        }

        @Override
        public EntityType<?> getEntityType(ItemStack stack) {
            return CBCEntityTypes.AP_AUTOCANNON.get();
        }

        @Override
        public AutocannonProjectilePropertiesComponent getAutocannonProperties(ItemStack stack) {
            return CBCMunitionPropertiesHandlers.INERT_AUTOCANNON_PROJECTILE.getPropertiesOf(CBCEntityTypes.AP_AUTOCANNON.get()).autocannonProperties();
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, ctx, tooltip, flag);
            tooltip.add(Component.translatable("item.vivacore.interceptor_round.tip").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Для GameTest в полной сборке: снаряд из патрона, как его создаёт пушка. */
    public static net.minecraft.world.entity.projectile.Projectile projectileForTests(ItemStack stack, Level level) {
        return stack.getItem() instanceof AutocannonRoundItem r ? r.getAutocannonProjectile(stack, level) : null;
    }
}
