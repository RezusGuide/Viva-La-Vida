package dev.rezus.vivacore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.rezus.vivacore.VivaClientConfig;
import dev.rezus.vivacore.shield.ShieldBlockEntity;
import dev.rezus.vivacore.shield.ShieldTier;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * Щит: вращающийся полувал снизу (как у механизмов Create) и прозрачный купол включённого щита.
 * Задача 19, п. 4; номера в «09 Тесты» нет (вид проверяется глазами).
 */
public class ShieldRenderer implements BlockEntityRenderer<ShieldBlockEntity> {
    /** Цвет купола по уровню: малый — бирюза, средний — латунь, большой — фиолет. */
    private static final float[][] COLORS = {{0.35f, 0.9f, 1f}, {1f, 0.75f, 0.3f}, {0.75f, 0.45f, 1f}};

    public ShieldRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(ShieldBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var shaft = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, be.getBlockState(), Direction.DOWN);
        KineticBlockEntityRenderer.renderRotatingBuffer(be, shaft, pose, buffers.getBuffer(RenderType.solid()), light);
        if (!be.active()) return;
        float alpha = (float) VivaClientConfig.shieldDomeAlpha();
        if (alpha <= 0) return;
        ShieldTier tier = be.tier();
        float[] c = COLORS[tier.ordinal()];
        float radius = tier.radius();
        // лёгкое мерцание
        long time = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        float pulse = 0.85f + 0.15f * (float) Math.sin((time + partialTick) / 12.0);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        dome(pose.last().pose(), buffers.getBuffer(RenderType.lightning()), radius, VivaClientConfig.shieldDomeSegments(),
                c[0], c[1], c[2], alpha * pulse);
        pose.popPose();
    }

    /** Сфера из четырёхугольников, обе стороны (видно и снаружи, и изнутри). */
    private static void dome(Matrix4f m, VertexConsumer vc, float r, int seg, float red, float green, float blue, float a) {
        int rings = Math.max(4, seg / 2);
        for (int i = 0; i < rings; i++) {
            double t0 = Math.PI * i / rings, t1 = Math.PI * (i + 1) / rings;
            for (int j = 0; j < seg; j++) {
                double p0 = Math.PI * 2 * j / seg, p1 = Math.PI * 2 * (j + 1) / seg;
                float[] v00 = pt(r, t0, p0), v01 = pt(r, t0, p1), v11 = pt(r, t1, p1), v10 = pt(r, t1, p0);
                quad(m, vc, v00, v01, v11, v10, red, green, blue, a);
                quad(m, vc, v10, v11, v01, v00, red, green, blue, a);
            }
        }
    }

    private static float[] pt(float r, double theta, double phi) {
        return new float[]{(float) (r * Math.sin(theta) * Math.cos(phi)), (float) (r * Math.cos(theta)),
                (float) (r * Math.sin(theta) * Math.sin(phi))};
    }

    private static void quad(Matrix4f m, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d,
                             float red, float green, float blue, float alpha) {
        for (float[] v : new float[][]{a, b, c, d}) vc.addVertex(m, v[0], v[1], v[2]).setColor(red, green, blue, alpha);
    }

    @Override
    public boolean shouldRenderOffScreen(ShieldBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public AABB getRenderBoundingBox(ShieldBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(be.tier().radius() + 1);
    }
}
