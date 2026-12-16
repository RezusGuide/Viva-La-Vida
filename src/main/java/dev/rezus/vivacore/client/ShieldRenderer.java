package dev.rezus.vivacore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.rezus.vivacore.VivaClientConfig;
import dev.rezus.vivacore.shield.ShieldBlockEntity;
import dev.rezus.vivacore.shield.Shields;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Щит: вращающийся полувал снизу, луч до неба (как у маяка), висящий над щитом герб с солнцем Живы и полупрозрачная
 * стена по границе зоны (квадрат чанков) с бегущей полосой и столбиками на стыках чанков. Включение — луч бьёт вверх,
 * герб «выпрыгивает», стена разъезжается от щита к краям; выключение — то же назад. Нагрев красит всё в красный,
 * выше 75 % стена пульсирует, перегретый щит мигает красной стеной и гербом (задача 20).
 * Задача 19, п. 4 (вид — просьба Батыра 16.12); номера в «09 Тесты» нет (вид проверяется глазами).
 */
public class ShieldRenderer implements BlockEntityRenderer<ShieldBlockEntity> {
    /** Цвет по уровню: малый — бирюза, средний — латунь, большой — фиолет. */
    private static final float[][] COLORS = {{0.35f, 0.9f, 1f}, {1f, 0.75f, 0.3f}, {0.75f, 0.45f, 1f}};
    private static final int BEAM_HEIGHT = BeaconRenderer.MAX_RENDER_Y;
    /** Контур герба (щит-«треугольник»), высота 1, центр в (0, 0). */
    private static final float[][] OUTLINE = outline();

    public ShieldRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(ShieldBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var shaft = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, be.getBlockState(), Direction.DOWN);
        KineticBlockEntityRenderer.renderRotatingBuffer(be, shaft, pose, buffers.getBuffer(RenderType.solid()), light);
        Level level = be.getLevel();
        if (level == null) return;
        long now = level.getGameTime();
        float time = now + partialTick;
        float since = (float) (now - be.changedAt()) + partialTick;
        float anim = Mth.clamp(since / VivaClientConfig.shieldAnimTicks(), 0f, 1f);
        // насколько щит «поднят»: 0 — нет, 1 — полностью
        float up = be.active() ? anim : 1f - anim;
        double size = VivaClientConfig.shieldEmblemSize();
        float alpha = (float) VivaClientConfig.shieldBorderAlpha();
        // перегрев (задача 20): после анимации выключения красная стена и герб мигают
        if (be.overheated() && up <= 0f) {
            boolean on = ((int) (time / 4)) % 2 == 0;
            if (alpha > 0) border(be, pose, buffers.getBuffer(RenderType.lightning()), time, RED, 1f, alpha * (on ? 0.9f : 0.15f));
            if (on && size > 0) emblem(pose, buffers.getBuffer(RenderType.lightning()), time, RED, 1f, (float) size);
            return;
        }
        if (up <= 0f) return;
        // нагрев: цвет уходит в красный; выше 75 % стена тревожно пульсирует
        float heat = be.heatFraction();
        float[] c = heated(COLORS[be.tier().ordinal()], heat);
        float warn = heat > 0.75f && be.active() ? 0.6f + 0.4f * Mth.sin(time * 0.9f) : 1f;
        if (VivaClientConfig.shieldBeam()) beam(pose, buffers, partialTick, now, c, up);
        if (size > 0) emblem(pose, buffers.getBuffer(RenderType.lightning()), time, c, up, (float) size);
        if (alpha > 0) border(be, pose, buffers.getBuffer(RenderType.lightning()), time, c, up, alpha * warn * (1f + heat));
    }

    private static final float[] RED = {1f, 0.15f, 0.1f};

    /** Цвет уровня, уходящий в красный по мере нагрева (с 20 %). */
    private static float[] heated(float[] c, float heat) {
        float t = Mth.clamp((heat - 0.2f) / 0.8f, 0f, 1f);
        return new float[]{Mth.lerp(t, c[0], RED[0]), Mth.lerp(t, c[1], RED[1]), Mth.lerp(t, c[2], RED[2])};
    }

    /** Луч маяка цвета уровня; при включении растёт вверх с ускорением. */
    private static void beam(PoseStack pose, MultiBufferSource buffers, float partialTick, long now, float[] c, float up) {
        int height = Math.max(1, (int) (BEAM_HEIGHT * up * up * up));
        int argb = 0xFF000000 | ((int) (c[0] * 255) << 16) | ((int) (c[1] * 255) << 8) | (int) (c[2] * 255);
        BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, partialTick, 1f, now, 1, height, argb,
                0.2f * (0.4f + 0.6f * up), 0.28f);
    }

    /** Герб над щитом: всегда лицом к камере, покачивается, при включении выпрыгивает с отскоком. */
    private static void emblem(PoseStack pose, VertexConsumer vc, float time, float[] c, float up, float size) {
        float pop = backOut(Mth.clamp((up - 0.35f) / 0.65f, 0f, 1f));
        if (pop <= 0f) return;
        pose.pushPose();
        float bob = 0.25f * Mth.sin(time / 20f);
        pose.translate(0.5, 1 + VivaClientConfig.shieldEmblemHeight() + bob, 0.5);
        // лицом к камере (как табличка с именем), плюс покачивание ±20°, чтобы не был плоской картинкой
        pose.mulPose(net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        pose.mulPose(Axis.YP.rotationDegrees(180f + 20f * Mth.sin(time / 30f)));
        pose.scale(size * pop, size * pop, size * pop);
        Matrix4f m = pose.last().pose();
        float a = Math.min(1f, pop);
        // смешение слоёв складывает яркость: тело прозрачное, кайма и солнце яркие — каждый слой чуть ближе
        shape(m, vc, 1.00f, -0.004f, c[0], c[1], c[2], 0.18f * a);
        rim(m, vc, 1.00f, 1.10f, 0f, c[0], c[1], c[2], 0.9f * a);
        rim(m, vc, 0.80f, 0.84f, 0f, c[0], c[1], c[2], 0.5f * a);
        sun(m, vc, 0.004f, time, 0.75f * a);
        pose.popPose();
    }

    /** Стена по границе зоны: снизу ярче, кверху тает; полоса бежит вверх; столбики на стыках чанков. */
    private static void border(ShieldBlockEntity be, PoseStack pose, VertexConsumer vc, float time, float[] c, float up, float alpha) {
        BlockPos pos = be.getBlockPos();
        int r = be.tier().chunkRadius(), w = Shields.width(r);
        float x0 = Shields.minX(pos, r) - pos.getX(), z0 = Shields.minZ(pos, r) - pos.getZ();
        // разъезд от щита к краям
        float g = cubicOut(Mth.clamp(up * 1.25f - 0.25f, 0f, 1f));
        if (g <= 0f) return;
        float ax = 0.5f + (x0 - 0.5f) * g, bx = 0.5f + (x0 + w - 0.5f) * g;
        float az = 0.5f + (z0 - 0.5f) * g, bz = 0.5f + (z0 + w - 0.5f) * g;
        int h = VivaClientConfig.shieldBorderHeight();
        float y0 = -h / 3f, y1 = h;
        float a = alpha * g;
        Matrix4f m = pose.last().pose();
        float phase = (time % 60f) / 60f;
        float band = y0 + (y1 - y0) * phase;
        float[][] sides = {{ax, az, bx, az}, {bx, az, bx, bz}, {bx, bz, ax, bz}, {ax, bz, ax, az}};
        for (float[] s : sides) {
            int pieces = 2 * r + 1;
            for (int i = 0; i < pieces; i++) {
                float t0 = (float) i / pieces, t1 = (float) (i + 1) / pieces;
                float px0 = Mth.lerp(t0, s[0], s[2]), pz0 = Mth.lerp(t0, s[1], s[3]);
                float px1 = Mth.lerp(t1, s[0], s[2]), pz1 = Mth.lerp(t1, s[1], s[3]);
                wall(m, vc, px0, pz0, px1, pz1, y0, y1, c, a, 0f);
                wall(m, vc, px0, pz0, px1, pz1, band, band + 0.3f, c, a * 2.2f * (1f - phase), a * 2.2f * (1f - phase));
                post(m, vc, px0, pz0, s, y0, y1, c, a * 2.5f);
            }
        }
    }

    /** Вертикальная полоса стены от (x0,z0) до (x1,z1), альфа снизу {@code aBottom}, сверху {@code aTop}; две стороны. */
    private static void wall(Matrix4f m, VertexConsumer vc, float x0, float z0, float x1, float z1, float y0, float y1,
                             float[] c, float aBottom, float aTop) {
        float[][] q = {{x0, y0, z0, aBottom}, {x1, y0, z1, aBottom}, {x1, y1, z1, aTop}, {x0, y1, z0, aTop}};
        for (int k = 0; k < 4; k++) vertex(m, vc, q[k], c);
        for (int k = 3; k >= 0; k--) vertex(m, vc, q[k], c);
    }

    /** Светлый столбик шириной 0,15 блока на стыке чанков, вдоль стены. */
    private static void post(Matrix4f m, VertexConsumer vc, float x, float z, float[] side, float y0, float y1, float[] c, float a) {
        float dx = side[2] - side[0], dz = side[3] - side[1];
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-4f) return;
        float hx = dx / len * 0.075f, hz = dz / len * 0.075f;
        float[] white = {mix(c[0]), mix(c[1]), mix(c[2])};
        wall(m, vc, x - hx, z - hz, x + hx, z + hz, y0, y1, white, a, 0f);
    }

    private static void vertex(Matrix4f m, VertexConsumer vc, float[] v, float[] c) {
        vc.addVertex(m, v[0], v[1], v[2]).setColor(c[0], c[1], c[2], Mth.clamp(v[3], 0f, 1f));
    }

    /** Залитый контур герба в масштабе {@code s}, веер из середины; обе стороны. */
    private static void shape(Matrix4f m, VertexConsumer vc, float s, float z, float r, float g, float b, float a) {
        float cy = 0.05f * s;
        for (int i = 0; i < OUTLINE.length; i++) {
            float[] p = OUTLINE[i], q = OUTLINE[(i + 1) % OUTLINE.length];
            tri(m, vc, 0, cy, p[0] * s, p[1] * s, q[0] * s, q[1] * s, z, r, g, b, a);
        }
    }

    /** Кайма контура: полоса между масштабами {@code s0} и {@code s1}; обе стороны. */
    private static void rim(Matrix4f m, VertexConsumer vc, float s0, float s1, float z, float r, float g, float b, float a) {
        float cy = 0.05f;
        for (int i = 0; i < OUTLINE.length; i++) {
            float[] p = OUTLINE[i], q = OUTLINE[(i + 1) % OUTLINE.length];
            float[][] v = {{p[0] * s0, cy + (p[1] - cy) * s0}, {q[0] * s0, cy + (q[1] - cy) * s0},
                    {q[0] * s1, cy + (q[1] - cy) * s1}, {p[0] * s1, cy + (p[1] - cy) * s1}};
            for (int k = 0; k < 4; k++) vc.addVertex(m, v[k][0], v[k][1], z).setColor(r, g, b, a);
            for (int k = 3; k >= 0; k--) vc.addVertex(m, v[k][0], v[k][1], z).setColor(r, g, b, a);
        }
    }

    /** Солнце Живы: круг и 8 лучей, лучи медленно крутятся. */
    private static void sun(Matrix4f m, VertexConsumer vc, float z, float time, float a) {
        float cx = 0, cy = 0.08f, rad = 0.13f;
        int n = 16;
        for (int i = 0; i < n; i++) {
            double t0 = Math.PI * 2 * i / n, t1 = Math.PI * 2 * (i + 1) / n;
            tri(m, vc, cx, cy, cx + rad * (float) Math.cos(t0), cy + rad * (float) Math.sin(t0),
                    cx + rad * (float) Math.cos(t1), cy + rad * (float) Math.sin(t1), z, 1f, 0.95f, 0.75f, a);
        }
        float spin = time / 40f;
        for (int i = 0; i < 8; i++) {
            double t = Math.PI * 2 * i / 8 + spin;
            float ux = (float) Math.cos(t), uy = (float) Math.sin(t), wx = -uy * 0.025f, wy = ux * 0.025f;
            float r0 = rad + 0.04f, r1 = rad + 0.13f;
            float[][] q = {{cx + ux * r0 + wx, cy + uy * r0 + wy}, {cx + ux * r1, cy + uy * r1},
                    {cx + ux * r0 - wx, cy + uy * r0 - wy}};
            tri(m, vc, q[0][0], q[0][1], q[1][0], q[1][1], q[2][0], q[2][1], z, 1f, 0.95f, 0.75f, a);
        }
    }

    /** Треугольник как вырожденный четырёхугольник (RenderType.lightning рисует QUADS); обе стороны. */
    private static void tri(Matrix4f m, VertexConsumer vc, float ax, float ay, float bx, float by, float cx, float cy,
                            float z, float r, float g, float b, float a) {
        vc.addVertex(m, ax, ay, z).setColor(r, g, b, a);
        vc.addVertex(m, bx, by, z).setColor(r, g, b, a);
        vc.addVertex(m, cx, cy, z).setColor(r, g, b, a);
        vc.addVertex(m, cx, cy, z).setColor(r, g, b, a);
        vc.addVertex(m, cx, cy, z).setColor(r, g, b, a);
        vc.addVertex(m, cx, cy, z).setColor(r, g, b, a);
        vc.addVertex(m, bx, by, z).setColor(r, g, b, a);
        vc.addVertex(m, ax, ay, z).setColor(r, g, b, a);
    }

    /** Контур: прямой верх, бока вниз, по кривой Безье к острию. */
    private static float[][] outline() {
        java.util.List<float[]> pts = new java.util.ArrayList<>();
        pts.add(new float[]{-0.4f, 0.5f});
        pts.add(new float[]{0f, 0.44f});
        pts.add(new float[]{0.4f, 0.5f});
        pts.add(new float[]{0.4f, 0.1f});
        int n = 8;
        for (int i = 1; i <= n; i++) pts.add(bezier(0.4f, 0.1f, 0.4f, -0.28f, 0f, -0.5f, (float) i / n));
        for (int i = 1; i < n; i++) pts.add(bezier(0f, -0.5f, -0.4f, -0.28f, -0.4f, 0.1f, (float) i / n));
        pts.add(new float[]{-0.4f, 0.1f});
        return pts.toArray(new float[0][]);
    }

    private static float[] bezier(float x0, float y0, float x1, float y1, float x2, float y2, float t) {
        float u = 1 - t;
        return new float[]{u * u * x0 + 2 * u * t * x1 + t * t * x2, u * u * y0 + 2 * u * t * y1 + t * t * y2};
    }

    private static float mix(float v) {
        return v + (1f - v) * 0.6f;
    }

    private static float cubicOut(float t) {
        float u = 1 - t;
        return 1 - u * u * u;
    }

    /** Отскок в конце: чуть больше 1 и назад. */
    private static float backOut(float t) {
        float k = 1.7f, u = t - 1;
        return 1 + (k + 1) * u * u * u + k * u * u;
    }

    @Override
    public boolean shouldRenderOffScreen(ShieldBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    /** Как у маяка: только расстояние по горизонтали — луч видно и с высоты. */
    @Override
    public boolean shouldRender(ShieldBlockEntity be, Vec3 camera) {
        return Vec3.atCenterOf(be.getBlockPos()).multiply(1, 0, 1).closerThan(camera.multiply(1, 0, 1), getViewDistance());
    }

    @Override
    public AABB getRenderBoundingBox(ShieldBlockEntity be) {
        return be.getRenderBoundingBox();
    }
}
