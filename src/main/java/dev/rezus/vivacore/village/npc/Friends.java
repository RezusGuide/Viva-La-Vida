package dev.rezus.vivacore.village.npc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Дружба игрока с каждым жителем отдельно (Р3): очки за подарки и просьбы, из очков — сердца 0–5 (пороги — {@code friendHearts}).
 * Здесь же — когда дарили сегодня, какую просьбу этого жителя сдали и рассказана ли история на 3 и 5 сердец.
 */
final class Friends extends SavedData {
    static final String ID = "vivacore_friends";
    private static final SavedData.Factory<Friends> FACTORY = new SavedData.Factory<>(Friends::new, Friends::load, null);

    static final class Bond {
        int points;
        /** Игровой день последнего подарка; -1 — не дарили. */
        long giftDay = -1;
        /** Игровой день и id сданной просьбы этого жителя. */
        long doneDay = -1;
        String done = "";
        /** Сдал просьбу — при следующей встрече житель поблагодарит. */
        boolean thanks;
        /** Рассказано: бит 1 — история на 3 сердца, бит 2 — на 5. */
        int told;

        int hearts() {
            return Friends.hearts(points);
        }
    }

    final Map<UUID, Map<String, Bond>> all = new HashMap<>();

    static Friends get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    Bond bond(UUID player, String who) {
        return all.computeIfAbsent(player, k -> new HashMap<>()).computeIfAbsent(who, k -> new Bond());
    }

    /** Сердца по очкам: сколько порогов пройдено. */
    static int hearts(int points) {
        List<? extends Integer> steps = ResidentConfig.get(ResidentConfig.FRIEND_HEARTS);
        int h = 0;
        for (Integer s : steps) if (points >= s) h++;
        return Math.min(5, h);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        all.forEach((player, bonds) -> {
            CompoundTag p = new CompoundTag();
            bonds.forEach((who, b) -> {
                CompoundTag t = new CompoundTag();
                t.putInt("points", b.points);
                t.putLong("giftDay", b.giftDay);
                t.putLong("doneDay", b.doneDay);
                t.putString("done", b.done);
                t.putBoolean("thanks", b.thanks);
                t.putInt("told", b.told);
                p.put(who, t);
            });
            tag.put(player.toString(), p);
        });
        return tag;
    }

    static Friends load(CompoundTag tag, HolderLookup.Provider registries) {
        Friends f = new Friends();
        for (String key : tag.getAllKeys()) {
            UUID player;
            try {
                player = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            CompoundTag p = tag.getCompound(key);
            Map<String, Bond> bonds = new HashMap<>();
            for (String who : p.getAllKeys()) {
                CompoundTag t = p.getCompound(who);
                Bond b = new Bond();
                b.points = t.getInt("points");
                b.giftDay = t.getLong("giftDay");
                b.doneDay = t.getLong("doneDay");
                b.done = t.getString("done");
                b.thanks = t.getBoolean("thanks");
                b.told = t.getInt("told");
                bonds.put(who, b);
            }
            f.all.put(player, bonds);
        }
        return f;
    }
}
