package dev.rezus.vivacore.village.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.npc.Resident;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Облачко над жителем (Р3): реплика ключом из {@link Resident#said()}, на языке игрока, 5 секунд, видно ближе 16 блоков. Рисуем поверх мира, а не в
 * отрисовщике жителя: с модом кота жителя рисует «кукла» Бори, а облачко должно быть и тогда.
 */
@EventBusSubscriber(modid = VivaCore.MOD_ID, value = Dist.CLIENT)
final class ResidentBubbles {
    private ResidentBubbles() {}

    private static final int SHOW = 100, RANGE = 16, WIDTH = 130, LINE = 10;

    @SubscribeEvent
    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui && !Boolean.getBoolean("vivacore.devScreenshots")) return;
        Camera cam = e.getCamera();
        Vec3 c = cam.getPosition();
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        long now = mc.level.getGameTime();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Font font = mc.font;
        boolean drawn = false;
        for (Resident r : mc.level.getEntitiesOfClass(Resident.class, new AABB(c, c).inflate(RANGE))) {
            String key = r.said();
            if (key.isEmpty() || now - r.saidAt > SHOW || now < r.saidAt || r.distanceToSqr(c) > RANGE * RANGE) continue;
            Vec3 at = r.getPosition(partial).add(0, r.getBbHeight() + 0.55, 0);
            List<FormattedCharSequence> lines = font.split(Component.translatable(key), WIDTH);
            ps.pushPose();
            ps.translate(at.x - c.x, at.y - c.y, at.z - c.z);
            ps.mulPose(cam.rotation());
            ps.scale(0.02f, -0.02f, 0.02f);
            // как табличка с именем: сначала подложка с бледным текстом, потом текст со сдвигом к камере — иначе буквы тонут в подложке
            for (int pass = 0; pass < 2; pass++) {
                int y = -lines.size() * LINE;
                for (FormattedCharSequence line : lines) {
                    font.drawInBatch(line, -font.width(line) / 2f, y, pass == 0 ? 0x20FFFFFF : 0xFFFFFFFF, false, ps.last().pose(), buffers,
                            pass == 0 ? Font.DisplayMode.NORMAL : Font.DisplayMode.POLYGON_OFFSET, pass == 0 ? 0x90000000 : 0, LightTexture.FULL_BRIGHT);
                    y += LINE;
                }
            }
            ps.popPose();
            drawn = true;
        }
        if (drawn) buffers.endBatch();
    }
}
