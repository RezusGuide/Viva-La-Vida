package dev.rezus.vivacore.village;

import dev.rezus.vivacore.companion.CatReactions;
import dev.rezus.vivacore.journal.Journal;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.orion.Orion;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.structures.Structures;
import dev.rezus.vivacore.village.npc.Resident;
import dev.rezus.vivacore.village.npc.Residents;
import dev.rezus.vivacore.zhiva.ZhivaStory;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Староста деревни (задача 24, п. 3): житель {@code elder} ({@code village.npc}) — бессмертный, гуляет по расписанию, но пока рядом
 * незнакомый игрок, ждёт на своём месте: сюда ведёт кот. ПКМ открывает разговор: заказы деревни,
 * сказания (записи журнала с источником {@code elder}) и знаки (знание «Дружба — это магия», {@link Magic}). О корабле,
 * импланте и Живе он не знает и не говорит. Староста один: новый отменяет прежнего, даже если тот в незагруженном чанке.
 */
public final class Elder {
    private Elder() {}

    public static final String TAG = "vivacore_elder";
    private static final double REACH = 8, WAITS = 64;
    /** Варианты приветствия: {@code vivacore.elder.hello.<стадия>.1..N}. */
    static final int HELLOS = 2;

    static void register(IEventBus bus) {
        bus.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (!isElder(e.getTarget())) return;
            e.setCanceled(true); // рыба, поводок, бирка — не для старосты
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || p.isSpectator()) return;
            if (Reputation.elderGift(p, p.getMainHandItem())) return; // угощение — не разговор
            talk(p, e.getTarget());
        });
        bus.addListener((EntityMountEvent e) -> {
            if (e.isMounting() && isElder(e.getEntityMounting())) e.setCanceled(true); // лодка или вагонетка не увезёт
        });
        bus.addListener((EntityJoinLevelEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel level) || !isElder(e.getEntity())) return;
            VillageData d = VillageData.get(level.getServer());
            if (!e.getEntity().getUUID().equals(d.elder)) e.setCanceled(true);
            else if (d.elderHome == null) { // староста, поставленный до 21.12: место узнаём, когда он загрузится
                d.elderHome = e.getEntity().blockPosition();
                d.setDirty();
            }
            // староста до части 3.1 — ванильный кот: на его место встаёт житель (после загрузки чанка, не посреди неё)
            if (!e.isCanceled() && !(e.getEntity() instanceof Resident)) {
                Entity old = e.getEntity();
                level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount() + 1, () -> {
                    if (!old.isRemoved() && old.getUUID().equals(VillageData.get(level.getServer()).elder)) place(level, old.position(), old.getYRot());
                }));
            }
        });
    }

    /** Метка хранится в самой сущности; у клиента её нет — решает сервер. */
    public static boolean isElder(@Nullable Entity e) {
        return e instanceof Cat && e.getTags().contains(TAG);
    }

    /** Место старосты: где его поставил оператор; null — старосты нет. */
    @Nullable
    public static BlockPos home(MinecraftServer server) {
        VillageData d = VillageData.get(server);
        return d.elder == null ? null : d.elderHome;
    }

    /** Сам староста; null — нет или его чанк не загружен. */
    @Nullable
    public static Entity entity(MinecraftServer server) {
        VillageData d = VillageData.get(server);
        return d.elder == null ? null : server.overworld().getEntity(d.elder);
    }

    /** Рядом с его местом есть игрок, с которым он ещё не знаком: такого староста ждёт на месте. */
    public static boolean awaited(MinecraftServer server) {
        VillageData d = VillageData.get(server);
        if (d.elder == null || d.elderHome == null) return false;
        for (ServerPlayer p : server.overworld().players()) {
            if (!d.met.contains(p.getUUID()) && !dev.rezus.vivacore.builder.Builder.untouchable(p)
                    && p.blockPosition().distSqr(d.elderHome) < WAITS * WAITS) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- поставить и убрать

    static Cat place(ServerLevel level, Vec3 at, float yaw) {
        remove(level);
        Cat cat = Residents.create(level, "elder", at, yaw);
        cat.addTag(TAG);
        cat.setInvulnerable(false); // бессмертие — VillageCats: удар доходит до события, но не до здоровья
        cat.setPersistenceRequired();
        cat.setCustomName(Component.translatable("vivacore.elder.name"));
        cat.setCustomNameVisible(true);
        VillageData d = VillageData.get(level.getServer());
        d.elder = cat.getUUID(); // до появления: чужого старосту мир не пустит
        d.elderHome = BlockPos.containing(at);
        d.setDirty();
        level.addFreshEntity(cat);
        last = new java.lang.ref.WeakReference<>(cat);
        return cat;
    }

    /** Последний поставленный староста: в чанке, который ещё не «виден» миру, {@code getEntity} его не найдёт, а убрать надо. */
    private static java.lang.ref.WeakReference<Cat> last = new java.lang.ref.WeakReference<>(null);

    /** Убрать старосту. Из незагруженного чанка он исчезнет, когда чанк загрузится. */
    static boolean remove(ServerLevel any) {
        VillageData d = VillageData.get(any.getServer());
        if (d.elder == null) return false;
        for (ServerLevel level : any.getServer().getAllLevels()) {
            Entity old = level.getEntity(d.elder);
            if (old != null) old.discard();
        }
        Cat placed = last.get();
        if (placed != null && placed.getUUID().equals(d.elder) && !placed.isRemoved()) placed.discard();
        d.elder = null;
        d.setDirty();
        return true;
    }

    // ---------------------------------------------------------------- разговор

    public static void talk(ServerPlayer p, Entity elder) {
        if (dev.rezus.vivacore.builder.Builder.is(p)) { // кот-строитель пришёл по вызову: ему — список заявок
            dev.rezus.vivacore.builder.Requests.open(p);
            return;
        }
        Village.arrive(p); // поговорил — значит, дошёл
        if (Reputation.elderSilent(p)) { // «Изгой»: староста молчит
            VillageNetwork.send(p, Component.translatable("vivacore.elder.silent"), List.of());
            return;
        }
        boolean first = !VillageData.get(p.server).met.contains(p.getUUID());
        Component line = hello(p);
        Component bed = bed(p, first);
        Component reward = dev.rezus.vivacore.events.EventRewards.claim(p);
        if (bed != null) line = line.copy().append("\n\n").append(bed);
        if (reward != null) line = line.copy().append("\n\n").append(reward);
        if (dev.rezus.vivacore.orion.Orion.returnNote(p)) line = line.copy().append("\n\n").append(Component.translatable("vivacore.elder.note"));
        VillageNetwork.send(p, line, options(p));
    }

    /**
     * Первая ночь (23.12, Батыр): староста один раз дарит кровать — красную, под свою шапку: светло-серая была бы кроватью жителя.
     * Сначала знание «кровать» (иначе предмет — «???» и кровать не нажать), в обход верстака. Сумка полна — кровать у ног, взять может только он.
     * Знакомым раньше — при следующем разговоре, своими словами. Строителю не дарит (до сюда он не доходит). null — уже дарил.
     */
    @javax.annotation.Nullable
    static Component bed(ServerPlayer p, boolean first) {
        VillageData d = VillageData.get(p.server);
        if (!d.bedGiven.add(p.getUUID())) return null;
        d.setDirty();
        var k = dev.rezus.vivacore.knowledge.KnowledgeManager.index(p.server).get("bed");
        if (k != null) dev.rezus.vivacore.knowledge.Learning.shown(p, k);
        net.minecraft.world.item.ItemStack gift = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RED_BED);
        if (!p.getInventory().add(gift)) {
            net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), gift, 0, 0, 0);
            drop.setTarget(p.getUUID());
            drop.setNoPickUpDelay();
            p.level().addFreshEntity(drop);
            p.sendSystemMessage(Component.translatable("vivacore.elder.bed.dropped"));
        }
        return Component.translatable(first ? "vivacore.elder.bed.gift" : "vivacore.elder.bed.known");
    }

    /** Первая фраза: знакомство, «можно учить знакам» или приветствие по стадии. */
    static Component hello(ServerPlayer p) {
        VillageData d = VillageData.get(p.server);
        if (d.met.add(p.getUUID())) {
            d.setDirty();
            CatReactions.village(p, "elder");
            ZhivaStory.metElder(p);
            return Component.translatable("vivacore.elder.first", p.getDisplayName());
        }
        // сделано и то и другое: одно приветствие вместо двух прежних
        if (dev.rezus.vivacore.zones.Nexus.saved(p.server) && ZhivaStory.first(p, "elder.finale")) {
            ZhivaStory.first(p, "elder.orion");
            ZhivaStory.first(p, "elder.nexus");
            return Component.translatable(ZhivaStory.elderEarly(p) ? "vivacore.elder.hello.finale.again" : "vivacore.elder.hello.finale", p.getDisplayName());
        }
        // титан побеждён, до вертолёта дни: просит увести бой от деревни; «опять железные шаги» в эти дни неправда
        boolean quiet = dev.rezus.vivacore.events.Defence.beforeGunship(p.server);
        if (quiet && ZhivaStory.first(p, "elder.defence.away")) return Component.translatable("vivacore.elder.hello.defence.away", p.getDisplayName());
        // он уже сказал, что бояться нечего, а машины пришли снова
        if (!quiet && ZhivaStory.elderEarly(p) && dev.rezus.vivacore.events.Defence.underway(p.server) && ZhivaStory.first(p, "elder.defence")) {
            return Component.translatable("vivacore.elder.hello.defence", p.getDisplayName());
        }
        // первое приветствие после конца ОРИОНа и после Нексуса: староста не знает, что это было, но заметил тишину
        if (Orion.isProgramCancelled(p.server) && ZhivaStory.first(p, "elder.orion")) return Component.translatable("vivacore.elder.hello.orion", p.getDisplayName());
        if (Structures.nexusDestroyed(p.server) && ZhivaStory.first(p, "elder.nexus")) return Component.translatable("vivacore.elder.hello.nexus", p.getDisplayName());
        if (Magic.answer(p) == Magic.Answer.READY) return Component.translatable("vivacore.elder.magic.hint");
        if (NewYear.active(p.server)) return Component.translatable("vivacore.resident.elder.newyear." + (1 + p.getRandom().nextInt(2)));
        return Component.translatable("vivacore.elder.hello." + ServerStage.get(p.server) + "." + (1 + p.getRandom().nextInt(HELLOS)), p.getDisplayName());
    }

    static List<String> options(ServerPlayer p) {
        List<String> out = new ArrayList<>(List.of("orders", "tale"));
        if (NewYear.offered(p)) out.add("newyear");
        if (Magic.answer(p) != null) out.add("magic");
        if (dev.rezus.vivacore.builder.Requests.offered(p)) out.add("builder");
        if (dev.rezus.vivacore.village.npc.Moves.neighbourOffered(p)) out.add("neighbour");
        if (dev.rezus.vivacore.builder.Papers.lost(p)) out.add("paper");
        Builds.options(p, out);
        dev.rezus.vivacore.village.npc.Newcomers.options(p, out);
        if (Perks.any(p.server)) out.add("uses");
        if (dev.rezus.vivacore.village.npc.Smith.sought(p.server)) out.add("smith");
        out.add("news");
        return out;
    }

    /** Выбор игрока в окне. Староста должен быть рядом — окно могли оставить открытым и уйти. */
    public static void ask(ServerPlayer p, String option) {
        Entity elder = near(p);
        if (elder == null || Reputation.elderSilent(p)) return;
        if (option.equals("orders")) {
            Orders.open(p, elder.position(), true);
            return;
        }
        Component line = answer(p, option);
        if (line == null) return;
        // «что перестроим?» — только здания, иначе вопросы не поместятся в окно
        VillageNetwork.send(p, line, option.equals("rebuild") ? Builds.again(p.server).stream().map(b -> Builds.REBUILD + b.id()).toList() : options(p));
    }

    /** Ответ словами; запись или знание выданы здесь же. null — такого вопроса нет. */
    @Nullable
    static Component answer(ServerPlayer p, String option) {
        if (option.equals("tale")) {
            Journal.Entry e = Journal.next(p, Journal.ELDER);
            if (e != null) {
                Journal.open(p, e);
                return Component.translatable("vivacore.journal.entry." + e.id() + ".text");
            }
            var have = Journal.opened(p);
            boolean later = Journal.entries().stream().anyMatch(x -> x.source().equals(Journal.ELDER) && !have.contains(x.id()));
            return Component.translatable(later ? "vivacore.elder.tale.later" : "vivacore.elder.tale.done");
        }
        if (option.equals("build")) return Builds.ask(p);
        if (option.equals("newyear")) return NewYear.gift(p);
        if (option.equals("newcomers")) return dev.rezus.vivacore.village.npc.Newcomers.news(p);
        if (option.equals("cottage")) return Builds.cottage(p);
        if (option.equals("uses")) return Perks.any(p.server) ? Perks.list(p.server) : null;
        if (option.equals("news")) { // уровень деревни (Р6), сколько осталось, и граница огоньками
            Growth.show(p);
            var news = Growth.tell(p.server).append("\n").append(Component.translatable("vivacore.village.level.border"));
            return Builds.smithyWorks(p.server) ? news.append("\n\n").append(Component.translatable("vivacore.elder.smith")) : news;
        }
        if (option.equals("smith")) return dev.rezus.vivacore.village.npc.Smith.sought(p.server) ? dev.rezus.vivacore.village.npc.Smith.rumour(p.server) : null;
        if (option.equals("build_ready")) return Builds.ready(p);
        if (option.equals("build_cancel")) return Builds.cancel(p);
        if (option.equals("rebuild")) return Builds.again(p.server).isEmpty() ? null : Component.translatable("vivacore.build.rebuild.which");
        if (option.startsWith(Builds.REBUILD)) return Builds.rebuild(p, option.substring(Builds.REBUILD.length()));
        if (option.equals("almost")) {
            Plot back = Builds.almost(p.server);
            return back == null ? null : Builds.almost(back);
        }
        if (option.equals("builder")) return dev.rezus.vivacore.builder.Requests.offered(p) ? dev.rezus.vivacore.builder.Requests.home(p) : null;
        if (option.equals("neighbour")) return dev.rezus.vivacore.village.npc.Moves.neighbour(p);
        if (option.equals("paper")) return dev.rezus.vivacore.builder.Papers.again(p);
        Magic.Answer a = option.equals("magic") ? Magic.answer(p) : null;
        if (a == null) return null;
        return switch (a) {
            case KNOWN -> Component.translatable("vivacore.elder.magic.known");
            case EARLY -> Component.translatable("vivacore.elder.magic.early");
            case ORDERS -> Component.translatable("vivacore.elder.magic.orders", Magic.left(p));
            case READY -> Component.translatable(Magic.grant(p) ? "vivacore.elder.magic.given" : "vivacore.elder.magic.early");
        };
    }

    @Nullable
    private static Entity near(ServerPlayer p) {
        VillageData d = VillageData.get(p.server);
        Entity e = d.elder == null ? null : p.serverLevel().getEntity(d.elder);
        return e != null && e.distanceTo(p) <= REACH ? e : null;
    }
}
