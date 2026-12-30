package dev.rezus.vivacore.events;

import dev.rezus.vivacore.VivaConfig;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.OrionMachine;
import dev.rezus.vivacore.army.Waves;
import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Первый шаг {@link Defence}: заражённые машины выходят к каждому игроку, пока не разбито killsPerPlayer × игроков.
 * Времени нет, без игроков ждёт. В деревне и у её границы не выходят.
 */
public final class DefenceEvent extends EventLogic {
    static final String TAG = "vivacore:event_defence", KILLED = "killed", NEED = "need", WAIT = "wait";

    static EventManager.Started start(MinecraftServer server, CompoundTag data) {
        if (server.overworld().getDifficulty() == Difficulty.PEACEFUL) return EventManager.Started.fail(Component.translatable("vivacore.event.error.peaceful"));
        List<ServerPlayer> ps = EventWorld.survivors(server);
        if (ps.isEmpty()) return EventManager.Started.fail(Component.translatable("vivacore.event.error.nobody"));
        data.putInt(NEED, VivaConfig.defenceKills() * ps.size());
        return EventManager.start(server, EventKind.DEFENCE, EventText.DAY, data);
    }

    static int left(ActiveEvent e) {
        return Math.max(0, e.data().getInt(NEED) - e.data().getInt(KILLED));
    }

    @Override
    boolean ownTimer() {
        return true;
    }

    @Override
    void tick(MinecraftServer server, ActiveEvent e) {
        if (server.getTickCount() % 20 != 0) return;
        List<ServerPlayer> ps = EventWorld.survivors(server);
        if (ps.isEmpty()) return;
        int wait = e.data().getInt(WAIT) - 1;
        if (wait <= 0) {
            wait = VivaConfig.defenceInterval();
            for (ServerPlayer p : ps) wave(server, e, p);
        }
        e.data().putInt(WAIT, wait);
        EventData.get(server).setDirty();
    }

    /** Группа к одному игроку: не больше предела рядом с ним. @return сколько вышло */
    static int wave(MinecraftServer server, ActiveEvent e, ServerPlayer p) {
        if (RaidEvent.village(server, GlobalPos.of(p.level().dimension(), p.blockPosition()))) return 0;
        int near = p.serverLevel().getEntitiesOfClass(OrionMachine.class, p.getBoundingBox().inflate(96), m -> m.isAlive() && of(m, e)).size();
        List<? extends String> types = VivaConfig.defenceMachines();
        int made = 0;
        for (int i = 0; i < VivaConfig.defenceGroup() && near + made < VivaConfig.defenceNear() && !types.isEmpty(); i++) {
            MachineType t = MachineType.byId(types.get(p.getRandom().nextInt(types.size())).trim());
            if (t == null || !t.infected || Waves.isUnderground(p) && !t.fitsCave()) continue;
            OrionMachine m = Waves.spawnNear(p, t);
            if (m == null) continue;
            m.getPersistentData().putInt(TAG, e.id());
            m.setTarget(p);
            made++;
        }
        return made;
    }

    static boolean of(Entity machine, ActiveEvent e) {
        return machine.getPersistentData().getInt(TAG) == e.id();
    }

    public static void onDeath(LivingDeathEvent event) {
        MinecraftServer server = event.getEntity().getServer();
        if (server == null || !event.getEntity().getPersistentData().contains(TAG)) return;
        ActiveEvent e = EventData.get(server).byId(event.getEntity().getPersistentData().getInt(TAG));
        if (e == null || e.kind() != EventKind.DEFENCE) return;
        e.data().putInt(KILLED, e.data().getInt(KILLED) + 1);
        EventData.get(server).setDirty();
        if (left(e) == 0) EventManager.end(server, e, End.WON);
        else EventManager.syncHud(server);
    }

    /** Машина из выгруженного чанка, чьё событие уже кончилось. */
    static boolean staleOnLoad(MinecraftServer server, Entity m) {
        return m.getPersistentData().contains(TAG) && EventData.get(server).byId(m.getPersistentData().getInt(TAG)) == null;
    }

    /** На плашке — сколько машин осталось, а не время. */
    @Override
    int hudRemaining(ActiveEvent e) {
        return left(e);
    }

    @Override
    int hudTotal(ActiveEvent e) {
        return Math.max(1, e.data().getInt(NEED));
    }

    @Override
    public Component remainingText(ActiveEvent e) {
        return Component.translatable("vivacore.event.defence.left", left(e));
    }

    @Override
    public Component title(ActiveEvent e) {
        return Component.translatable("vivacore.event.defence");
    }

    @Override
    Component startMessage(ActiveEvent e) {
        return Component.translatable("vivacore.defence.mechs");
    }

    @Override
    Component endMessage(ActiveEvent e, End reason) {
        return Component.translatable(reason == End.WON ? "vivacore.defence.mechs.done" : "vivacore.event.defence.stopped");
    }
}
