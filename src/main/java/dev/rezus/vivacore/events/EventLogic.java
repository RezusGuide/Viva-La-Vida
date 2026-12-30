package dev.rezus.vivacore.events;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/** Поведение одного вида ивента. Состояния в самом объекте нет — всё в {@link ActiveEvent#data()}. */
public abstract class EventLogic {
    /** Чем закончился: время вышло, остановил оператор, игроки справились, продолжать нельзя. */
    public enum End { TIME, STOPPED, WON, FAILED }

    /** Отказ, если уже идёт other того же вида. null — можно. */
    @Nullable
    Component sameKindConflict(ActiveEvent other, CompoundTag data) {
        return Component.translatable("vivacore.event.error.running", title(other));
    }

    /** Раз в тик, даже когда таймер стоит (сервер пуст). */
    void tick(MinecraftServer server, ActiveEvent e) {}

    /** Ивент снят со списка; сообщение о конце отправляет {@link EventManager}. */
    void onEnd(MinecraftServer server, ActiveEvent e, End reason) {}

    /** true — вид сам ведёт остаток (Кровавая луна — по небу), общий таймер его не трогает. */
    boolean ownTimer() {
        return false;
    }

    /** То же для одного ивента: у босса из обороны времени нет. */
    boolean ownTimer(ActiveEvent e) {
        return ownTimer();
    }

    /** Число на плашке; меньше нуля — без числа. */
    int hudRemaining(ActiveEvent e) {
        return e.remaining();
    }

    int hudTotal(ActiveEvent e) {
        return e.total();
    }

    /** Где идёт ивент; null — на всём сервере. Подвигам: кто был рядом с победой. */
    @Nullable
    net.minecraft.core.GlobalPos where(ActiveEvent e) {
        return null;
    }

    public abstract Component title(ActiveEvent e);

    /** Чем рисовать иконку плашки: у босса — id сущности (её яйцо), у остальных клиент знает сам. */
    String icon(ActiveEvent e) {
        return "";
    }

    /** Вторая часть полосы и строки списка: сколько осталось. */
    public Component remainingText(ActiveEvent e) {
        return EventText.remaining(e.remaining());
    }

    abstract Component startMessage(ActiveEvent e);

    abstract Component endMessage(ActiveEvent e, End reason);
}
