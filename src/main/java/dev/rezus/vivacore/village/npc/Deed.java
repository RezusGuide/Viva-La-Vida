package dev.rezus.vivacore.village.npc;

import dev.rezus.vivacore.village.Marks;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Дело — сценка: место, поза, предмет в лапе и звук. Блоки и вещи не меняются. Мест в деревне нет (нет грядок, книг) — берётся
 * следующее из списка; последнее всегда есть — дом или площадь.
 */
enum Deed {
    // распорядок
    EXERCISE(Pose.HOP, null, null, false, Place.SQUARE),
    MEAL(Pose.SIT, "minecraft:cooked_cod", SoundEvents.GENERIC_EAT, false, Place.SEAT, Place.FIRE, Place.HOME),
    SHOPPING(Pose.STAND, "minecraft:emerald", SoundEvents.VILLAGER_WORK_CARTOGRAPHER, true, Place.SHOP, Place.BOARD, Place.SQUARE),
    WALK(Pose.STAND, null, null, false, Place.PATH, Place.FLOWERS, Place.SQUARE),
    EVENING(Pose.SIT, "minecraft:lantern", SoundEvents.CAT_PURR, false, Place.HOME),
    REST(Pose.SIT, null, null, false, Place.HOME),
    SLEEP(Pose.STAND, null, null, false, Place.BED, Place.HOME),
    WAIT(Pose.STAND, null, null, false, Place.OWN),
    /** Кузнец за деревней: сидит и ждёт, кто подойдёт. */
    CAMP(Pose.SIT, null, null, false, Place.OWN),
    /** В гости к игроку: место — у его двери, дальше ведёт {@link Life}. */
    VISIT(Pose.STAND, null, null, true, Place.HOME),
    // личные: id — в файле жителя
    FISHING(Pose.STAND, "minecraft:fishing_rod", SoundEvents.FISHING_BOBBER_SPLASH, true, Place.WATER, Place.FIRE, Place.HOME),
    GARDENING(Pose.CROUCH, "minecraft:stone_hoe", SoundEvents.CROP_PLANTED, true, Place.CROPS, Place.FLOWERS, Place.HOME),
    FLOWERS(Pose.CROUCH, "minecraft:poppy", SoundEvents.AZALEA_LEAVES_HIT, false, Place.FLOWERS, Place.PATH, Place.SQUARE),
    PAINTING(Pose.STAND, null, SoundEvents.BRUSH_GENERIC, true, Place.FLOWERS, Place.WATER, Place.SQUARE),
    READING(Pose.SIT, "minecraft:book", SoundEvents.BOOK_PAGE_TURN, false, Place.BOOKS, Place.HOME),
    COUNTING(Pose.STAND, "minecraft:writable_book", SoundEvents.BOOK_PAGE_TURN, true, Place.STORAGE, Place.HOME),
    COOKING(Pose.STAND, "minecraft:bowl", SoundEvents.CAMPFIRE_CRACKLE, true, Place.FIRE, Place.HOME),
    TRADING(Pose.STAND, "minecraft:emerald", SoundEvents.VILLAGER_WORK_CARTOGRAPHER, true, Place.SHOP, Place.SQUARE),
    BOARD(Pose.STAND, "minecraft:paper", SoundEvents.BOOK_PAGE_TURN, true, Place.BOARD, Place.SQUARE),
    LIVESTOCK(Pose.CROUCH, "minecraft:wheat", SoundEvents.GENERIC_EAT, true, Place.ANIMALS, Place.CROPS, Place.SQUARE),
    SWEEPING(Pose.STAND, "minecraft:stick", SoundEvents.BRUSH_GENERIC, true, Place.PATH, Place.HOME),
    REPAIR(Pose.CROUCH, "minecraft:stone_axe", SoundEvents.WOOD_HIT, true, Place.HOME),
    NAP(Pose.LIE, null, SoundEvents.CAT_PURR, false, Place.FLOWERS, Place.HOME),
    FORGING(Pose.STAND, "minecraft:mace", SoundEvents.ANVIL_PLACE, true, Place.ANVIL, Place.FIRE, Place.SQUARE),
    STARGAZING(Pose.SIT, "minecraft:spyglass", null, false, Place.PATH, Place.HOME),
    CHATTING(Pose.STAND, null, SoundEvents.CAT_AMBIENT, true, Place.SQUARE),
    GRUMBLING(Pose.STAND, null, SoundEvents.CAT_HISS, false, Place.BOARD, Place.SQUARE);

    enum Pose { STAND, SIT, CROUCH, LIE, HOP }

    /** HOME — у своей кровати, OWN — место старосты или стоянка кузнеца, SQUARE — круг у точки деревни, остальное находит {@link Spots}. */
    /** SEAT — сиденье Create: сесть на него. */
    enum Place { HOME, BED, OWN, SQUARE, ANIMALS, PATH, FIRE, SHOP, BOARD, WATER, CROPS, FLOWERS, BOOKS, STORAGE, SEAT, ANVIL }

    final Pose pose;
    @Nullable
    final String item;
    @Nullable
    final SoundEvent sound;
    final boolean swings;
    final List<Place> places;

    Deed(Pose pose, @Nullable String item, @Nullable SoundEvent sound, boolean swings, Place... places) {
        this.pose = pose;
        this.item = item;
        this.sound = sound;
        this.swings = swings;
        this.places = List.of(places);
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** В здании какого типа это делают, если такое отмечено; null — тип не важен. */
    @Nullable
    Marks.Kind building() {
        return switch (this) {
            case MEAL, COOKING -> Marks.Kind.TAVERN;
            case SHOPPING, TRADING -> Marks.Kind.SHOP;
            case COUNTING -> Marks.Kind.BANK;
            case FORGING -> Marks.Kind.SMITHY;
            case READING -> Marks.Kind.LIBRARY;
            case GARDENING -> Marks.Kind.BARN;
            case WALK, PAINTING, STARGAZING -> Marks.Kind.SIGHT;
            default -> null;
        };
    }

    /** Личное дело по id из файла; дела распорядка так не взять. */
    @Nullable
    static Deed personal(String id) {
        for (Deed d : values()) if (d.ordinal() >= FISHING.ordinal() && d.id().equals(id)) return d;
        return null;
    }
}
