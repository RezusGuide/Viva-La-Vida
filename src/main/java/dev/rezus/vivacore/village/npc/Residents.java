package dev.rezus.vivacore.village.npc;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.rezus.vivacore.VivaCore;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Кто живёт в деревне: файлы {@code data/<мод>/village/residents/<id>.json} и сама сущность {@code vivacore:resident}. */
public final class Residents {
    private Residents() {}

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "resident");
    @Nullable
    private static EntityType<Resident> type;
    private static volatile Map<String, ResidentLook> looks = Map.of();

    public static EntityType<Resident> type() {
        if (type == null) throw new IllegalStateException("resident type is not registered yet");
        return type;
    }

    public static Set<String> ids() {
        return looks.keySet();
    }

    static ResidentLook look(String id) {
        return looks.getOrDefault(id, ResidentLook.DEFAULT);
    }

    /** Поставить жителя. Кто уже есть, не проверяет — это дело расписания (следующая часть). */
    public static Resident spawn(ServerLevel level, String id, Vec3 at, float yaw) {
        Resident r = new Resident(type(), level);
        r.become(id, look(id));
        r.moveTo(at.x, at.y, at.z, yaw, 0);
        r.setYHeadRot(yaw);
        r.setYBodyRot(yaw);
        level.addFreshEntity(r);
        return r;
    }

    private static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new Gson(), "village/residents");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, ResidentLook> out = new TreeMap<>();
            files.forEach((id, json) -> {
                JsonElement look = json.isJsonObject() ? json.getAsJsonObject().get("look") : null;
                if (look == null) VivaCore.LOGGER.warn("Viva Core: житель {} — нет раздела look", id);
                else ResidentLook.CODEC.parse(JsonOps.INSTANCE, look).resultOrPartial(e -> VivaCore.LOGGER.warn("Viva Core: житель {} — {}", id, e))
                        .ifPresent(l -> out.put(id.getPath(), l));
            });
            looks = Map.copyOf(out);
        }
    }

    @EventBusSubscriber(modid = VivaCore.MOD_ID)
    static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        static void register(RegisterEvent e) {
            e.register(Registries.ENTITY_TYPE, ID, () -> type = Resident.type(ID.toString()));
        }

        @SubscribeEvent
        static void attributes(EntityAttributeCreationEvent e) {
            e.put(type(), Resident.attributes());
        }
    }

    @EventBusSubscriber(modid = VivaCore.MOD_ID)
    static final class GameEvents {
        private GameEvents() {}

        @SubscribeEvent
        static void reload(AddReloadListenerEvent e) {
            e.addListener(new Loader());
        }
    }
}
