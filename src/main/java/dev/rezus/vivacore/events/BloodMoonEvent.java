package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;

/**
 * «Кровавая луна»: ближайшая ночь (или несколько). Враждебные мобы, появившиеся в эту ночь, крепче, злее и быстрее;
 * проспать её нельзя. Таймер — не тики, а само небо: ивент кончается на рассвете.
 */
public final class BloodMoonEvent extends EventLogic {
    static final String NIGHTS = "nights";
    private static final String RISEN = "risen";
    /** Границы ночи по времени суток ванили: темнеет и светает. */
    static final int DUSK = 13000, DAWN = 23000;
    private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "blood_moon");

    private static int timeOfDay(ServerLevel overworld) {
        return (int) Math.floorMod(overworld.getDayTime(), (long) EventText.DAY);
    }

    static boolean isNight(int timeOfDay) {
        return timeOfDay >= DUSK && timeOfDay < DAWN;
    }

    /** Тиков до конца последней из nights ночей. */
    static int ticksLeft(int timeOfDay, int nights) {
        return Math.floorMod(DAWN - timeOfDay, EventText.DAY) + Math.max(0, nights - 1) * EventText.DAY;
    }

    /** Луна уже взошла: ивент идёт и сейчас ночь. */
    public static boolean risen(MinecraftServer server) {
        ActiveEvent e = EventData.get(server).first(EventKind.BLOODMOON);
        return e != null && e.data().getBoolean(RISEN);
    }

    /** Усилить моба: множители events.bloodmoon.*. */
    static void empower(Mob mob) {
        multiply(mob, Attributes.MAX_HEALTH, VivaConfig.bloodMoonHealth());
        multiply(mob, Attributes.ATTACK_DAMAGE, VivaConfig.bloodMoonDamage());
        multiply(mob, Attributes.MOVEMENT_SPEED, VivaConfig.bloodMoonSpeed());
        mob.setHealth(mob.getMaxHealth());
    }

    static EventManager.Started start(MinecraftServer server, int nights) {
        CompoundTag data = new CompoundTag();
        data.putInt(NIGHTS, nights);
        return EventManager.start(server, EventKind.BLOODMOON, ticksLeft(timeOfDay(server.overworld()), nights), data);
    }

    private static void multiply(Mob mob, Holder<Attribute> attribute, double factor) {
        AttributeInstance a = mob.getAttribute(attribute);
        if (a != null) a.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    @Override
    boolean ownTimer() {
        return true;
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        update(server, e, timeOfDay(server.overworld()));
        if (server.getTickCount() % 40 == 0 && risen(server)) server.overworld().players().forEach(BloodMoonEvent::hunt);
    }

    /** Мобы этой ночи идут к игроку и через лес: без этого они появлялись вокруг и стояли (docs/event-bench.md). Нейтральных не злим. */
    static int hunt(ServerPlayer p) {
        double r = VivaConfig.bloodMoonNotice();
        if (r <= 0 || !p.isAlive() || dev.rezus.vivacore.builder.Builder.untouchable(p)) return 0;
        int n = 0;
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(r), x -> x.isAlive() && !x.isNoAi() && x.getTarget() == null
                && x.getType().getCategory() == net.minecraft.world.entity.MobCategory.MONSTER && !(x instanceof net.minecraft.world.entity.NeutralMob)
                && !(x instanceof dev.rezus.vivacore.army.OrionMachine) && x.distanceToSqr(p) <= r * r && x.canAttack(p))) {
            m.setTarget(p);
            n++;
        }
        return n;
    }

    /** Шаг по времени суток timeOfDay (0–23999). Отдельно от tick — для тестов: менять время всего мира в тесте нельзя. */
    static void update(MinecraftServer server, ActiveEvent e, int timeOfDay) {
        boolean night = isNight(timeOfDay), risen = e.data().getBoolean(RISEN);
        int nights = e.data().getInt(NIGHTS);
        if (night && !risen) {
            e.data().putBoolean(RISEN, true);
            EventManager.broadcast(server, Component.translatable("vivacore.event.bloodmoon.rise").withStyle(ChatFormatting.RED));
        } else if (!night && risen) {
            e.data().putBoolean(RISEN, false);
            e.data().putInt(NIGHTS, --nights);
            if (nights <= 0) {
                EventManager.end(server, e, End.TIME);
                return;
            }
        }
        e.setRemaining(ticksLeft(timeOfDay, nights));
        EventData.get(server).setDirty();
    }

    public static void onCanSleep(CanPlayerSleepEvent event) {
        MinecraftServer server = event.getEntity().getServer();
        if (server == null || event.getLevel().dimension() != Level.OVERWORLD || !risen(server)) return;
        event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        event.getEntity().displayClientMessage(Component.translatable("vivacore.event.bloodmoon.no_sleep"), true);
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.bloodmoon");
    }

    @Override
    public Component remainingText(ActiveEvent e) {
        int nights = e.data().getInt(NIGHTS);
        if (nights > 1) return Component.translatable("vivacore.event.bloodmoon.nights", nights);
        return Component.translatable(e.data().getBoolean(RISEN) ? "vivacore.event.bloodmoon.until_dawn" : "vivacore.event.bloodmoon.tonight");
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.event.bloodmoon.start");
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable(reason == End.TIME ? "vivacore.event.bloodmoon.end" : "vivacore.event.bloodmoon.end.stopped");
    }
}
