package dev.rezus.vivacore.village;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Для GameTest в других пакетах: деревня на время проверки. */
public final class VillageTestBox {
    private VillageTestBox() {}

    public static void with(MinecraftServer server, BoundingBox box, Runnable body) {
        VillageData d = VillageData.get(server);
        BoundingBox was = d.box;
        BlockPos point = d.point;
        d.box = box;
        d.point = null;
        try {
            body.run();
        } finally {
            d.box = was;
            d.point = point;
        }
    }
}
