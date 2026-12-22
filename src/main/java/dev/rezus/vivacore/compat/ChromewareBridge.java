package dev.rezus.vivacore.compat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Вызовы Create: Chromeware (1.4.3 и 1.3.0) через рефлексию — Viva Core не компилируется против Chromeware.
 * Классы и методы ищутся один раз (при первом вызове), результат кешируется в static-полях.
 * Вызывается только из {@link ChromewareCompat} и только если мод загружен.
 * <p>
 * Хрупкие места (при обновлении Chromeware сверить):
 * <ul>
 *   <li>{@code com.chromeware.cyberware.KiroshiOptics.ALL} — список всех 7 вариантов оптики Kiroshi;</li>
 *   <li>запасной путь, если ALL нет: enum {@code com.chromeware.cyberware.Implant} и имена вариантов в {@link #OPTICS_NAMES};</li>
 *   <li>{@code Implant#installed(LivingEntity)} — так в 1.4.3; в 1.3.0 был {@code installed(Player)} (задача 16: без
 *       этой поправки мост на 1.4.3 молча отвечал «нет», и Живу через оптику было не увидеть).</li>
 * </ul>
 */
final class ChromewareBridge {
    private ChromewareBridge() {}

    static final String IMPLANT_CLASS = "com.chromeware.cyberware.Implant";
    static final String OPTICS_CLASS = "com.chromeware.cyberware.KiroshiOptics";
    /** Варианты оптики Kiroshi в Chromeware 1.3.0 и 1.4.3 (тот же состав, что KiroshiOptics.ALL). */
    static final List<String> OPTICS_NAMES = List.of(
            "KIROSHI_OPTICS", "THE_ORACLE", "STALKER", "SENTRY", "DOOMSAYER", "COCKATRICE", "CLAIRVOYANT");

    private static boolean resolved;
    private static List<Object> optics = List.of();
    private static Method installed;
    private static Object[] all = {};

    /** Ищет классы и методы один раз. Бросает ReflectiveOperationException / LinkageError, если не нашлось. */
    private static synchronized void resolve() throws ReflectiveOperationException {
        if (resolved) {
            return;
        }
        ClassLoader loader = ChromewareBridge.class.getClassLoader();
        Class<?> implant = Class.forName(IMPLANT_CLASS, true, loader);
        Method installedMethod;
        try {
            installedMethod = implant.getMethod("installed", LivingEntity.class); // 1.4.x
        } catch (NoSuchMethodException e) {
            installedMethod = implant.getMethod("installed", Player.class); // 1.3.0
        }

        List<Object> found = new ArrayList<>();
        try {
            Class<?> opticsClass = Class.forName(OPTICS_CLASS, true, loader);
            for (Object o : (List<?>) opticsClass.getField("ALL").get(null)) {
                if (implant.isInstance(o)) found.add(o);
            }
        } catch (ReflectiveOperationException | ClassCastException e) {
            // нет списка ALL — берём варианты по именам enum
            for (Object constant : implant.getEnumConstants()) {
                if (OPTICS_NAMES.contains(((Enum<?>) constant).name())) found.add(constant);
            }
        }
        if (found.isEmpty()) {
            throw new NoSuchFieldException("в Chromeware не нашлось ни одного варианта оптики Kiroshi");
        }
        optics = List.copyOf(found);
        all = implant.getEnumConstants();
        installed = installedMethod;
        resolved = true;
    }

    /** Стоит ли у игрока любой из вариантов оптики Kiroshi. */
    static boolean hasCyberOptics(Player player) throws ReflectiveOperationException {
        resolve();
        for (Object optic : optics) {
            if ((Boolean) installed.invoke(optic, player)) {
                return true;
            }
        }
        return false;
    }

    /** Сколько разных имплантов Chromeware стоит (подвиг «Сколько осталось своего»). */
    static int implantCount(Player player) throws ReflectiveOperationException {
        resolve();
        int n = 0;
        for (Object i : all) if ((Boolean) installed.invoke(i, player)) n++;
        return n;
    }

    // --- вместимость (задача 19, п. 13): PlayerData.CAPACITY_LIMIT / CAPACITY_CUSTOM_LIMIT / CAPACITY_BONUS,
    //     CapacityProgress.earned(ServerPlayer) — Chromeware 1.4.3 ---
    static final String PLAYER_DATA_CLASS = "com.chromeware.cyberware.PlayerData";
    static final String PROGRESS_CLASS = "com.chromeware.cyberware.CapacityProgress";
    static final String CAPACITY_CLASS = "com.chromeware.cyberware.CyberwareCapacity";
    private static Object limitType, customType, bonusType;
    private static Method earned, limit;

    @SuppressWarnings("unchecked")
    private static Object attachment(Class<?> owner, String field) throws ReflectiveOperationException {
        return ((java.util.function.Supplier<Object>) owner.getField(field).get(null)).get();
    }

    private static synchronized void resolveCapacity() throws ReflectiveOperationException {
        if (earned != null) return;
        ClassLoader loader = ChromewareBridge.class.getClassLoader();
        Class<?> data = Class.forName(PLAYER_DATA_CLASS, true, loader);
        limitType = attachment(data, "CAPACITY_LIMIT");
        customType = attachment(data, "CAPACITY_CUSTOM_LIMIT");
        bonusType = attachment(data, "CAPACITY_BONUS");
        limit = Class.forName(CAPACITY_CLASS, true, loader).getMethod("limit", Player.class);
        earned = Class.forName(PROGRESS_CLASS, true, loader).getMethod("earned", net.minecraft.server.level.ServerPlayer.class);
    }

    /** Сколько задач Create из списка Chromeware игрок выполнил (Chromeware даёт за каждую +5). */
    static int createTasks(net.minecraft.server.level.ServerPlayer p) throws ReflectiveOperationException {
        resolveCapacity();
        return (Integer) earned.invoke(null, p);
    }

    /** Итоговая вместимость по формуле Chromeware (база + бонус + конечности + компрессор + навык …). */
    static int limit(Player p) throws ReflectiveOperationException {
        resolveCapacity();
        return (Integer) limit.invoke(null, p);
    }

    /** Поставить базу (как «своя» — конфиг starting_capacity её больше не подменяет) и бонус. Меняет, только если отличается. */
    @SuppressWarnings("unchecked")
    static boolean setCapacity(Player p, int base, int bonus) throws ReflectiveOperationException {
        resolveCapacity();
        var lt = (net.neoforged.neoforge.attachment.AttachmentType<Integer>) limitType;
        var ct = (net.neoforged.neoforge.attachment.AttachmentType<Boolean>) customType;
        var bt = (net.neoforged.neoforge.attachment.AttachmentType<Integer>) bonusType;
        boolean changed = false;
        if (!Boolean.TRUE.equals(p.getData(ct))) { p.setData(ct, true); changed = true; }
        if (p.getData(lt) != base) { p.setData(lt, base); changed = true; }
        if (p.getData(bt) != bonus) { p.setData(bt, bonus); changed = true; }
        return changed;
    }

    /** Сколько вариантов оптики нашлось (для тестов). */
    static int opticsCount() throws ReflectiveOperationException {
        resolve();
        return optics.size();
    }
}
