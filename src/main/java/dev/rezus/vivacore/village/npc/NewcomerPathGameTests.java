package dev.rezus.vivacore.village.npc;

import com.mojang.authlib.GameProfile;
import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.builder.MoveIn;
import dev.rezus.vivacore.builder.Paper;
import dev.rezus.vivacore.builder.Requests;
import dev.rezus.vivacore.builder.Works;
import dev.rezus.vivacore.home.HomeData;
import dev.rezus.vivacore.orders.Order;
import dev.rezus.vivacore.orders.Orders;
import dev.rezus.vivacore.stage.ServerStage;
import dev.rezus.vivacore.village.Builds;
import dev.rezus.vivacore.village.Elder;
import dev.rezus.vivacore.village.Plot;
import dev.rezus.vivacore.village.Reputation;
import dev.rezus.vivacore.village.Village;
import dev.rezus.vivacore.village.VillageNetwork;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Путь новичка одним прогоном (Мыслитель, 23.12): деревня → староста → доска → «Друг» → домик → печать строителя → новичок на рассвете →
 * 3 сердца → дом с печатью → «Бумага для соседа» → «Живи у меня» → «Попросить съехать» → зовём другого. Плюс вредина: ударить жителя,
 * сломать кровать жильца, уйти посреди переезда, перезапуск сервера между шагами.
 * <p>
 * Игрок здесь — бот с записью всего, что ему пришло (чат, строка над хотбаром, окна старосты и жителя). Он ходит только через то, что есть у
 * игрока: окно старосты, окно жителя, доска, колышки; строителя изображает его печать (тот же вызов, что у настоящей бумаги). Время — прыжками.
 * Итоги — строки «ПУТЬ НОВИЧКА» в логе. Повторить: {@code /test run vivacore:newcomerpath} в dev-мире или весь набор {@code run/gt.sh}.
 * Отсек и кот (мод кота) в тестовом мире не проверить — первый шаг начинается у края деревни.
 */
@GameTestHolder(VivaCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NewcomerPathGameTests {
    private NewcomerPathGameTests() {}

    private static final String BATCH = "village_newcomer_path";
    private static final String BUILDER = "viva_bench_builder";

    @Nullable private static List<? extends String> savedNicks, savedOff, savedLevels;
    private static int savedStage = -1;

    @AfterBatch(batch = BATCH)
    public static void after(ServerLevel level) {
        VillageLifeGameTests.after();
        if (savedNicks != null) VivaConfig.BUILDER_NICKS.set(savedNicks);
        if (savedOff != null) ResidentConfig.DISABLED.set(savedOff);
        if (savedLevels != null) ResidentConfig.LEVELS.set(savedLevels);
        if (savedStage >= 0) ServerStage.set(level.getServer(), savedStage);
        savedNicks = savedOff = savedLevels = null;
        savedStage = -1;
    }

    // ---------------------------------------------------------------- бот

    /** Что пришло игроку: ключ строки (или текст) и откуда — чат, хотбар, окно. */
    record Heard(String where, String key, String text) {}

    static final class Bot {
        final ServerPlayer p;
        final List<Heard> heard = new ArrayList<>();
        List<String> options = List.of();

        Bot(ServerLevel level, Vec3 at) {
            GameProfile profile = new GameProfile(UUID.randomUUID(), "viva_newcomer");
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
            p = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            p.connection = new ServerGamePacketListenerImpl(level.getServer(), connection, p, cookie) {
                @Override
                public void send(Packet<?> packet) {
                    hear(packet);
                }

                @Override
                public boolean hasChannel(net.minecraft.resources.ResourceLocation id) {
                    return id.getNamespace().equals(VivaCore.MOD_ID); // окна старосты и жителя — пакеты мода; чужие моды ему ничего не шлют
                }

                @Override
                public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
                    hear(packet);
                }
            };
            p.setPos(at);
        }

        private void hear(Packet<?> packet) {
            if (packet instanceof ClientboundSystemChatPacket c) add(c.overlay() ? "хотбар" : "чат", c.content());
            if (packet instanceof ClientboundCustomPayloadPacket c) {
                if (c.payload() instanceof VillageNetwork.Talk t) {
                    add("староста", t.line());
                    options = t.options();
                } else if (c.payload() instanceof VillageNetwork.ResidentTalk t) {
                    add(t.who(), t.line());
                    options = t.options();
                }
            }
        }

        private void add(String where, Component c) {
            heard.add(new Heard(where, keys(c), c.getString()));
        }

        /** Что пришло с прошлого раза; список очищается. */
        List<Heard> take() {
            List<Heard> out = List.copyOf(heard);
            heard.clear();
            return out;
        }

        boolean got(String key) {
            return heard.stream().anyMatch(x -> List.of(x.key.split("\\+")).contains(key));
        }

        void to(Vec3 at) {
            p.setPos(at);
        }
    }

    /** Все ключи строки: «Староста: …» — это имя и сама фраза. */
    static String keys(Component c) {
        List<String> out = new ArrayList<>();
        if (c.getContents() instanceof TranslatableContents t) {
            out.add(t.getKey());
            for (Object a : t.getArgs()) if (a instanceof Component x && x.getContents() instanceof TranslatableContents) out.add(keys(x));
        }
        for (Component x : c.getSiblings()) if (!(x.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents) || !x.getSiblings().isEmpty()) out.add(keys(x));
        out.removeIf(String::isEmpty);
        return out.isEmpty() ? c.getString() : String.join("+", out);
    }

    static String key(Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString();
    }

    private static void step(StringBuilder report, String what, Object... args) {
        String line = String.format(what, args);
        report.append(line).append('\n');
        VivaCore.LOGGER.info("ПУТЬ НОВИЧКА | {}", line);
    }

    private static String said(List<Heard> h) {
        List<String> out = new ArrayList<>();
        for (Heard x : h) out.add(x.where + ": " + x.key);
        return String.join("; ", out);
    }

    // ---------------------------------------------------------------- стройка

    /** Стены в три ряда и крыша над участком x0..x1, z0..z1 (как в BuildGameTests): «блоков хватает, крыша есть». */
    private static void shell(GameTestHelper h, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            h.setBlock(x, 5, z, Blocks.SPRUCE_PLANKS);
            if (x == x0 || x == x1 || z == z0 || z == z1) for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, Blocks.SPRUCE_LOG);
        }
    }

    private static void bed(GameTestHelper h, BlockPos head, Direction facing, BlockState kind) {
        BlockState bed = kind.setValue(BedBlock.FACING, facing);
        h.setBlock(head.relative(facing.getOpposite()), bed.setValue(BedBlock.PART, BedPart.FOOT));
        h.setBlock(head, bed.setValue(BedBlock.PART, BedPart.HEAD));
    }

    /** Предмет, который берёт заказ «принеси»; null — не нашли. */
    @Nullable
    private static Item wanted(Order o) {
        for (Item i : BuiltInRegistries.ITEM) if (o.wants(new ItemStack(i))) return i;
        return null;
    }

    private static void stake(Bot b, GameTestHelper h, BlockPos a, BlockPos c) {
        ItemStack stakes = b.p.getInventory().getItem(b.p.getInventory().findSlotMatchingItem(new ItemStack(Builds.STAKE.get())));
        Builds.stake(b.p, h.absolutePos(a), stakes);
        Builds.stake(b.p, h.absolutePos(c), stakes);
    }

    /** Печать строителя на стройку — тот же вызов, что у настоящей «Бумаги на стройку». */
    private static void stamp(ServerLevel level, Plot plot) {
        Works.handler.accepted(level.getServer(), plot.key(), new Paper(0, Paper.Kind.BUILDING, Component.literal("bench"), List.of(BUILDER), 0, "", true));
    }

    // ---------------------------------------------------------------- прогон

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 3000)
    public static void newcomerPath(GameTestHelper h) {
        savedNicks = VivaConfig.builderNicks();
        savedOff = ResidentConfig.DISABLED.get();
        savedLevels = ResidentConfig.LEVELS.get();
        ResidentConfig.LEVELS.set(ResidentConfig.LEVELS.getDefault());
        VivaConfig.BUILDER_NICKS.set(List.of(BUILDER)); // строитель назначен, но в игре его нет — печать ставит бот за него
        // двое местных: рыбак и ещё один; новички — по одному с утра
        String other = Residents.ids().stream().filter(w -> !w.equals("fisher") && !w.equals("elder") && !Residents.file(w).invited()).sorted().findFirst().orElseThrow();
        List<String> off = new ArrayList<>(Residents.ids().stream().filter(w -> !w.equals("fisher") && !w.equals("elder") && !w.equals(other) && !Residents.file(w).invited()).toList());
        ResidentConfig.DISABLED.set(off);
        VillageLifeGameTests.Town t = new VillageLifeGameTests.Town(h, 3, 1000); // третья кровать — старосте: без своей он занял бы кровать домика
        savedStage = ServerStage.get(t.level.getServer());
        ServerStage.set(t.level.getServer(), 1);
        StringBuilder report = new StringBuilder();
        Bot[] bot = new Bot[1];
        t.start(2).thenExecute(() -> {
            var server = t.level.getServer();
            ServerLevel level = t.level;
            // ---- 1. дошёл до деревни. Отсек и кот — мод кота, в тесте его нет; кот ждёт, метка в Летописи остаётся
            Bot b = bot[0] = new Bot(level, Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 40))));
            t.guest(b.p);
            Reputation.set(server, b.p.getUUID(), VivaConfig.REPUTATION_START.get());
            Village.walk(b.p, false); // далеко: кот бы говорил — его нет, ждём
            List<Heard> far = b.take();
            b.to(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 1, 12))));
            Village.walk(b.p, false);
            h.assertTrue(b.got("vivacore.village.arrived"), "дошёл до деревни, а ему ничего: " + said(b.heard));
            step(report, "1. Деревня: далеко — %s; у околицы — %s", far.isEmpty() ? "тишина (кот бы позвал)" : said(far), said(b.take()));

            // ---- 2. староста
            t.run("viva admin elder place"); // староста у точки деревни нужен: ставим командой от сервера — у сервера позиции нет
            Entity elder = Elder.entity(server);
            if (elder == null) {
                level.getServer().getCommands().performPrefixedCommand(b.p.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "viva admin elder place");
                elder = Elder.entity(server);
            }
            h.assertTrue(elder != null, "старосту не поставить");
            Entity e0 = elder;
            Runnable nearElder = () -> b.to(e0.position().add(1, 0, 0));
            nearElder.run();
            Elder.talk(b.p, elder);
            List<String> first = b.options;
            h.assertTrue(b.got("vivacore.elder.first") && first.contains("orders"), "староста: " + said(b.heard) + " " + first);
            step(report, "2. Староста: %s | пункты %s", said(b.take()), first);

            // ---- 3. доска: первая просьба
            // набор дня мог остаться от теста на стадии 2 (наборы дня общие для мира): новый день — новый набор по стадии 1
            level.setDayTime((level.getDayTime() / 24000 + 1) * 24000 + 1000);
            List<Order> today = Orders.today(b.p);
            Order o = today.stream().filter(x -> x.type() == Order.Type.BRING && x.stage() <= 1 && wanted(x) != null).findFirst().orElse(null);
            h.assertTrue(o != null, "на доске нечего принести: " + today);
            int rep0 = Reputation.get(b.p);
            b.p.getInventory().add(new ItemStack(wanted(o), o.count()));
            h.assertTrue(Orders.handIn(b.p, o.id()), "просьба не сдалась: " + o.id());
            step(report, "3. Доска: %s на стадии 1, сдал «%s» → репутация %d → %d; %s", today.stream().map(x -> x.id() + "/" + x.type()).toList(), o.id(), rep0,
                    Reputation.get(b.p), said(b.take()));

            // ---- 4. до «Друга»: каждый день все «принеси» доски и рыба старосте
            int days = 0;
            List<String> perDay = new ArrayList<>();
            while (Reputation.level(b.p) != Reputation.Level.FRIEND && days < 20) {
                level.setDayTime((level.getDayTime() / 24000 + 1) * 24000 + 1000);
                days++;
                int was = Reputation.get(b.p), n = 0;
                for (Order x : Orders.today(b.p)) {
                    Item i = x.type() == Order.Type.BRING ? wanted(x) : null;
                    if (i == null || Orders.done(b.p).contains(x.id())) continue;
                    b.p.getInventory().add(new ItemStack(i, x.count()));
                    if (Orders.handIn(b.p, x.id())) n++;
                }
                nearElder.run();
                b.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COD));
                Reputation.elderGift(b.p, b.p.getMainHandItem());
                perDay.add(was + "→" + Reputation.get(b.p) + " (" + n + " просьб)");
            }
            h.assertTrue(Reputation.level(b.p) == Reputation.Level.FRIEND, "за 20 дней не «Друг»: " + perDay);
            boolean told = b.got("vivacore.reputation.level");
            step(report, "4. «Друг» за %d игр. дней (только «принеси» и рыба): %s; сказано: %s", days, perDay, told ? "да" : "нет");
            b.take();

            // ---- 5. стройка таверны: на стадии 1 её нет
            nearElder.run();
            Elder.talk(b.p, elder);
            List<String> friendOpts = b.options;
            step(report, "5. Таверна на стадии 1: %s; пункты старосты у «Друга»: %s", Builds.offer(server) == null ? "не просят (стадия 2)" : Builds.offer(server).id(), friendOpts);
            h.assertTrue(friendOpts.contains("cottage"), "«Другу» нет пункта «домик»: " + friendOpts);
            b.take();

            // ---- 6. домик: колышки, стены, крыша, светло-серая кровать, печать
            Elder.ask(b.p, "cottage");
            h.assertTrue(b.got("vivacore.build.cottage.ask") && b.p.getInventory().countItem(Builds.STAKE.get()) >= 2, "домик не дали: " + said(b.heard));
            b.take();
            stake(b, h, new BlockPos(9, 1, 9), new BlockPos(14, 1, 14));
            Plot plot = Builds.active(server);
            h.assertTrue(plot != null && plot.building.equals(Builds.COTTAGE), "домик не начался: " + said(b.heard));
            List<String> empty = Builds.missing(level, plot).stream().map(NewcomerPathGameTests::key).toList();
            shell(h, 9, 9, 14, 14);
            bed(h, new BlockPos(11, 1, 11), Direction.NORTH, Blocks.LIGHT_GRAY_BED.defaultBlockState());
            h.setBlock(12, 1, 12, Blocks.TORCH);
            List<String> left = Builds.missing(level, plot).stream().map(NewcomerPathGameTests::key).toList();
            nearElder.run();
            Elder.ask(b.p, "build_ready");
            step(report, "6. Домик: пустой — %s; построен — %s; «Готово!» — %s", empty, left, said(b.take()));
            h.assertTrue(left.isEmpty(), "домик построен, а староста недоволен: " + left);
            List<String> waiting = new ArrayList<>();
            Elder.talk(b.p, elder);
            waiting.addAll(b.options);
            b.take();
            // строителя нет в игре — домик ждёт печати, но очередь не держит (Мыслитель 23.12): «build» — только когда сработает
            h.assertTrue(!waiting.contains("build_ready") && waiting.contains("cottage"), "домик ждёт печати и держит очередь: " + waiting);
            h.assertTrue(dev.rezus.vivacore.builder.Requests.workWaiting(server, plot.key()), "строителя к домику не позвали");
            online(server, b.p, true); // слова старосты о печати — всем в игре
            stamp(level, plot);
            online(server, b.p, false);
            h.assertTrue(plot.state == Plot.State.ACCEPTED, "печать строителя не приняла домик: " + plot.state);
            h.assertTrue(!b.got("vivacore.build.cottage.open.wait"), "уровень 1: место для первого новичка есть, а староста говорит «ждите»");
            step(report, "7. Печать строителя: пока ждём — пункты %s (очередь свободна); после печати — %s, игроку — %s; очков роста %d, уровень %d, свободно мест %d",
                    waiting, plot.state, said(b.take()), dev.rezus.vivacore.village.Growth.points(server), dev.rezus.vivacore.village.Growth.level(server),
                    dev.rezus.vivacore.village.Growth.free(server));

            // ---- 8. новичок на рассвете
            String news = key(Newcomers.news(b.p));
            online(server, b.p, true);
            level.setDayTime((level.getDayTime() / 24000 + 1) * 24000 + 100);
            Newcomers.tick(level);
            online(server, b.p, false);
            ResidentData rd = ResidentData.get(server);
            h.assertTrue(!rd.came.isEmpty(), "на рассвете никто не пришёл; староста: " + news);
            String newcomer = rd.came.iterator().next();
            step(report, "8. Рассвет: староста до — %s; пришёл %s, кровать %s; игроку — %s", news, newcomer, rd.entry(newcomer).bed == null ? "нет" : "в домике", said(b.take()));
            if (Population.find(level, newcomer) == null) t.settle();
            // второй домик: мест больше нет — староста говорит до стройки и подсказывает, что даёт очки
            nearElder.run();
            Elder.ask(b.p, "cottage");
            boolean full = b.got("vivacore.build.cottage.level");
            step(report, "8а. Второй домик: %s; очков роста %d из 5 до уровня 2", said(b.take()), dev.rezus.vivacore.village.Growth.points(server));
            h.assertTrue(full, "мест нет, а о втором домике староста молчит");

            // ---- 8б. первая ночь без своего дома: лечь в кровать жителя (в коробке деревни на «сервере» свободных кроватей нет)
            BlockPos fbed = ResidentData.get(server).all.get("fisher").bed;
            Resident fisher = Population.find(level, "fisher");
            h.assertTrue(fbed != null && fisher != null, "у рыбака нет кровати");
            long dayWas = level.getDayTime();
            level.setDayTime((dayWas / 24000) * 24000 + 18000);
            level.updateSkyBrightness();
            b.p.teleportTo(fbed.getX() + 0.5, fbed.getY() + 1, fbed.getZ() - 1.5);
            int repBefore = Reputation.get(b.p);
            ItemStack held = b.p.getMainHandItem().copy();
            b.p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); // пустая рука, как у игрока, что ложится спать
            var bedHit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(fbed), Direction.UP, fbed, false);
            fisher.startSleeping(fbed); // житель уже спит
            b.p.gameMode.useItemOn(b.p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, bedHit);
            String asleep = said(b.take()) + (b.p.isSleeping() ? " — лёг" : " — не лёг");
            // знания «кровать» у новичка нет — кровать не нажать вовсе. Дальше — как будто изучил
            var bedK = dev.rezus.vivacore.knowledge.KnowledgeManager.index(server).get("bed");
            if (bedK != null) dev.rezus.vivacore.compat.AStagesBridge.addPlayerStages(b.p.getUUID(), java.util.Set.of(bedK.stageKey()));
            b.p.gameMode.useItemOn(b.p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, bedHit);
            asleep += "; со знанием «кровать» — " + said(b.take()) + (b.p.isSleeping() ? " — лёг" : " — не лёг");
            fisher.stopSleeping(); // жителя ещё нет в кровати
            b.p.gameMode.useItemOn(b.p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, bedHit);
            boolean slept = b.p.isSleeping();
            String free = said(b.take()) + (slept ? " — лёг" : " — не лёг") + ", точка возрождения — " + (fbed.equals(b.p.getRespawnPosition()) || fbed.relative(BedBlock.getConnectedDirection(level.getBlockState(fbed))).equals(b.p.getRespawnPosition()) ? "кровать рыбака" : String.valueOf(b.p.getRespawnPosition()));
            if (slept) b.p.stopSleepInBed(true, true);
            Elder.talk(b.p, elder);
            String elderSays = said(b.take());
            step(report, "8б. Первая ночь без дома: кровать рыбака, он спит — %s; пока его нет — %s; репутация %d → %d; староста после — %s",
                    asleep, free, repBefore, Reputation.get(b.p), elderSays);
            b.p.setRespawnPosition(Level.OVERWORLD, null, 0, false, false);
            b.p.setItemInHand(InteractionHand.MAIN_HAND, held);
            if (bedK != null) dev.rezus.vivacore.compat.AStagesBridge.removePlayerStages(b.p.getUUID(), java.util.Set.of(bedK.stageKey()));
            level.setDayTime(dayWas);
            level.updateSkyBrightness();

            // ---- 9. дружба до 3 сердец: подарок в руки раз в день
            Resident n0 = Population.find(level, newcomer);
            h.assertTrue(n0 != null, "новичка нет в мире");
            Item love = null;
            for (Item i : BuiltInRegistries.ITEM) if (Talks.loves(newcomer, new ItemStack(i))) {
                love = i;
                break;
            }
            int need = ResidentConfig.get(ResidentConfig.MOVE_HEARTS);
            Friends.Bond bond = Friends.get(server).bond(b.p.getUUID(), newcomer);
            int giftDays = 0;
            List<String> heartsByDay = new ArrayList<>();
            while (bond.hearts() < need && giftDays < 20) {
                Resident r = Population.find(level, newcomer);
                b.to(r.position().add(1, 0, 0));
                b.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
                Talks.ask(b.p, r.getId(), "gift");
                b.p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
                Talks.ask(b.p, r.getId(), "gift"); // второй в тот же день — «хватит»
                giftDays++;
                heartsByDay.add(bond.points + "/" + bond.hearts());
                level.setDayTime((level.getDayTime() / 24000 + 1) * 24000 + 1000);
            }
            h.assertTrue(bond.hearts() >= need, "за 20 дней подарков не " + need + " сердца: " + heartsByDay);
            List<Heard> giftTalk = b.take();
            step(report, "9. %d сердца с %s: хлебом %d игр. дней (очки/сердца по дням %s); любимое — %s, с ним вдвое быстрее; слова: %s", need, newcomer, giftDays,
                    heartsByDay, love == null ? "не найдено" : BuiltInRegistries.ITEM.getKey(love), said(giftTalk.subList(0, Math.min(6, giftTalk.size()))));

            // ---- 10. свой дом: построил, поспал, староста позвал строителя, печать на дом
            for (int x = 18; x <= 24; x++) for (int z = 0; z <= 6; z++) for (int y = 0; y <= 4; y++) {
                boolean wall = x == 18 || x == 24 || z == 0 || z == 6 || y == 4;
                h.setBlock(x, y, z, y == 0 ? Blocks.STONE : wall ? Blocks.OAK_PLANKS : Blocks.AIR);
            }
            BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST);
            h.setBlock(18, 1, 3, door);
            h.setBlock(18, 2, 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            h.setBlock(21, 1, 1, Blocks.TORCH);
            h.setBlock(21, 1, 5, Blocks.TORCH);
            BlockPos myBed = new BlockPos(23, 1, 2), room = new BlockPos(23, 1, 5);
            bed(h, myBed, Direction.EAST, Blocks.RED_BED.defaultBlockState());
            BlockPos myBedAt = h.absolutePos(myBed), roomAt = h.absolutePos(room);
            nearElder.run();
            Elder.talk(b.p, elder);
            List<String> noBed = b.options;
            Elder.ask(b.p, "builder");
            String noBedSay = said(b.take());
            b.p.setRespawnPosition(Level.OVERWORLD, myBedAt, 0, true, false);
            Elder.ask(b.p, "builder");
            String called = said(b.take());
            h.assertTrue(Requests.waiting(server, b.p.getUUID(), Paper.Kind.HOME), "строителя к дому не позвали: " + called);
            HomeData.get(server).stamp(List.of(b.p.getUUID()), GlobalPos.of(Level.OVERWORLD, myBedAt), PlayerHomes.find(level, myBedAt));
            Population.rebuilt(level);
            h.assertTrue(!Moves.homes(b.p).isEmpty(), "печать на дом есть, а дома у игрока нет");
            step(report, "10. Свой дом: пункты старосты %s; без кровати — %s; с кроватью — %s; печать на дом — дом записан", noBed, noBedSay, called);

            // ---- 11. «Живи у меня» без бумаги для соседа → как её получить
            Resident n1 = Population.find(level, newcomer);
            b.to(n1.position().add(1, 0, 0));
            b.p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Talks.ask(b.p, n1.getId(), "doing");
            List<String> resOpts = b.options;
            Talks.ask(b.p, n1.getId(), "live");
            String noRoom = said(b.take());
            nearElder.run();
            Elder.talk(b.p, elder);
            List<String> elderOpts = b.options;
            h.assertTrue(elderOpts.contains("neighbour"), "дом с печатью, комнаты нет — а позвать строителя за «Бумагой для соседа» нельзя: " + elderOpts);
            Elder.ask(b.p, "neighbour");
            Elder.ask(b.p, "neighbour");
            String neighbourSay = said(b.take());
            h.assertTrue(Requests.waiting(server, b.p.getUUID(), Paper.Kind.MOVE_IN), "заявки на «Бумагу для соседа» нет: " + neighbourSay);
            bed(h, room, Direction.EAST, Blocks.RED_BED.defaultBlockState());
            MoveIn.handler.accepted(level, roomAt, new Paper(0, Paper.Kind.MOVE_IN, Component.literal("bench"), List.of(), 0, "", true));
            h.assertTrue(Moves.room(level, Moves.homes(b.p).getFirst()) != null, "бумага для соседа есть, а комната не ждёт: " + Lodging.rooms(level));
            step(report, "11. «Живи у меня» без комнаты: кнопки жителя %s, ответ — %s; староста %s → %s; печать «Бумаги для соседа» — комната ждёт", resOpts, noRoom,
                    elderOpts, neighbourSay);

            // ---- 12. вредина: ударил жителя (не новичка), потом «Живи у меня»
            Resident hit = Population.find(level, other);
            int repHit = Reputation.get(b.p);
            if (hit != null) hit.hurt(level.damageSources().playerAttack(b.p), 1);
            step(report, "12. Вредина ударил %s: репутация %d → %d (%s); %s", other, repHit, Reputation.get(b.p), Reputation.level(b.p), said(b.take()));

            // ---- 13. «Живи у меня», перезапуск сервера до вечера, вечером переехал
            Resident n2 = Population.find(level, newcomer);
            b.to(n2.position().add(1, 0, 0));
            Talks.ask(b.p, n2.getId(), "live");
            String live = said(b.take());
            h.assertTrue(rd.moves.containsKey(newcomer), "не согласился: " + live);
            restart(server);
            rd = ResidentData.get(server);
            h.assertTrue(rd.moves.containsKey(newcomer) && Moves.homes(b.p).size() == 1 && Friends.get(server).bond(b.p.getUUID(), newcomer).hearts() >= need,
                    "после перезапуска забыто: переезд " + rd.moves.keySet() + ", дома " + Moves.homes(b.p).size());
            // вредина ушёл из игры посреди переезда: житель всё равно переезжает
            level.setDayTime(level.getDayTime() / 24000 * 24000 + ResidentConfig.get(ResidentConfig.MOVE_EVENING) + 100);
            Moves.tick(level);
            ResidentData.Entry ne = rd.entry(newcomer);
            h.assertTrue(ne.lodge == Moves.homes(b.p).getFirst().id() && roomAt.equals(ne.bed), "вечером не переехал: дом " + ne.lodge + ", кровать " + ne.bed);
            step(report, "13. «Живи у меня» — %s; перезапуск сервера до вечера — переезд помнится; игрок не в сети — вечером переехал в комнату", live);

            // ---- 14. вредина ломает кровать жильца: что с ним?
            BlockState was = level.getBlockState(roomAt);
            level.setBlock(roomAt, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(roomAt.west(), Blocks.AIR.defaultBlockState(), 2);
            Population.settle(level, Village.point(server));
            ResidentData.Entry broke = rd.entry(newcomer);
            String afterBreak = "дом " + broke.lodge + ", кровать " + (broke.bed == null ? "нет" : broke.bed.equals(roomAt) ? "та же" : "другая");
            List<String> optsBroke = new ArrayList<>();
            Moves.options(b.p, Population.find(level, newcomer), optsBroke);
            level.setBlock(roomAt.west(), was.setValue(BedBlock.PART, BedPart.FOOT), 2);
            level.setBlock(roomAt, was, 2);
            Population.settle(level, Village.point(server));
            ResidentData.Entry fixed = rd.entry(newcomer);
            step(report, "14. Вредина сломал кровать жильца: %s, кнопки %s; поставил снова: дом %d, кровать %s", afterBreak, optsBroke, fixed.lodge,
                    roomAt.equals(fixed.bed) ? "своя" : String.valueOf(fixed.bed));
            h.assertTrue(fixed.lodge != 0 && roomAt.equals(fixed.bed), "кровать поставили снова, а жилец её не вернул: " + fixed.bed);

            // ---- 15. «Попросить съехать» → вечером в домик → назавтра зовём другого в ту же комнату
            level.setDayTime((level.getDayTime() / 24000 + 1) * 24000 + 1000);
            Resident n3 = Population.find(level, newcomer);
            b.to(n3.position().add(1, 0, 0));
            Talks.ask(b.p, n3.getId(), "leave");
            String leave = said(b.take());
            h.assertTrue(rd.moves.containsKey(newcomer), "не съезжает: " + leave);
            online(server, b.p, true);
            level.setDayTime(level.getDayTime() / 24000 * 24000 + ResidentConfig.get(ResidentConfig.MOVE_EVENING) + 100);
            Moves.tick(level);
            online(server, b.p, false);
            ResidentData.Entry back = rd.entry(newcomer);
            h.assertTrue(back.lodge == 0 && back.bed != null, "не вернулся в деревню: дом " + back.lodge);
            String left2 = said(b.take());
            level.setDayTime((level.getDayTime() / 24000 + 1) * 24000 + 1000);
            Friends.get(server).bond(b.p.getUUID(), other).points = ResidentConfig.get(ResidentConfig.FRIEND_HEARTS).get(need - 1); // дружба с другим — как в шаге 9
            Resident o2 = Population.find(level, other);
            h.assertTrue(o2 != null, other + " нет");
            b.to(o2.position().add(1, 0, 0));
            Talks.ask(b.p, o2.getId(), "live");
            String second = said(b.take());
            h.assertTrue(rd.moves.containsKey(other), "другого в ту же комнату не позвать: " + second);
            step(report, "15. «Попросить съехать» — %s; вечером — %s; назавтра %s: %s", leave, left2, other, second);
            VivaCore.LOGGER.info("ПУТЬ НОВИЧКА пройден:\n{}", report);
            t.done();
        });
    }

    /**
     * Бот «в сети» на время шага: слова старосты всем, «переехал» хозяину — только тем, кто в списке игроков сервера. Список только для чтения —
     * через поля (в dev имена полей настоящие). Надолго не оставляем: события считают игроков в сети.
     */
    @SuppressWarnings("unchecked")
    private static void online(net.minecraft.server.MinecraftServer server, ServerPlayer p, boolean on) {
        try {
            var list = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            var map = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            list.setAccessible(true);
            map.setAccessible(true);
            List<ServerPlayer> players = (List<ServerPlayer>) list.get(server.getPlayerList());
            java.util.Map<UUID, ServerPlayer> byId = (java.util.Map<UUID, ServerPlayer>) map.get(server.getPlayerList());
            if (on) {
                players.add(p);
                byId.put(p.getUUID(), p);
            } else {
                players.remove(p);
                byId.remove(p.getUUID());
            }
        } catch (ReflectiveOperationException e) {
            VivaCore.LOGGER.warn("ПУТЬ НОВИЧКА: бота не добавить в список игроков: {}", e.toString());
        }
    }

    /** Перезапуск сервера: записи жителей, дружбы, домов и бумаг читаются заново из сохранённого. */
    private static void restart(net.minecraft.server.MinecraftServer server) {
        var reg = server.registryAccess();
        var storage = server.overworld().getDataStorage();
        storage.set(ResidentData.ID, ResidentData.load(ResidentData.get(server).save(new CompoundTag(), reg), reg));
        storage.set(Friends.ID, Friends.load(Friends.get(server).save(new CompoundTag(), reg), reg));
        storage.set(HomeData.ID, HomeData.load(HomeData.get(server).save(new CompoundTag(), reg), reg));
    }
}
