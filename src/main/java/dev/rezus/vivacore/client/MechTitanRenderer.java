package dev.rezus.vivacore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.rezus.vivacore.army.MachineType;
import dev.rezus.vivacore.army.MechTitan;
import dev.rezus.vivacore.army.OrionMachine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Рендер мех-титана: модель (как у всех машин) + свечение лучевого ядра при зарядке (растёт за 5 с) и сам луч —
 * толстая лента от ядра к точке удара, всегда повёрнутая к камере (номера в «09 Тесты» нет).
 */
public class MechTitanRenderer extends MachineRenderer {
    public MechTitanRenderer(EntityRendererProvider.Context context) {
        super(context, MachineType.MECH_TITAN);
    }

    @Override
    public void render(OrionMachine entity, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(entity, entityYaw, partialTick, pose, buffers, light);
        if (!(entity instanceof MechTitan t) || t.isDeadOrDying()) return;
        MechTitan.Phase phase = t.phase();
        if (phase == MechTitan.Phase.IDLE) return;
        Vec3 origin = t.getPosition(partialTick);
        Vec3 core = t.coreAt(partialTick).subtract(origin);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(origin);
        VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();
        float time = t.tickCount + partialTick;
        float scale = t.modelScale() / 7.5f;
        if (phase == MechTitan.Phase.CHARGING) {
            float progress = Mth.clamp((t.phaseTicks() + partialTick) / Math.max(1f, dev.rezus.vivacore.VivaConfig.titanBeamChargeTicks()), 0f, 1f);
            float pulse = 1f + 0.15f * Mth.sin(time * (0.6f + progress));
            float size = (1.0f + 6.0f * progress) * pulse * scale;
            halo(vc, m, core, camera, size, 255, 50, 35);
            flare(vc, m, core, camera, size * (1.2f + progress), time * 0.08f, 255, 120, 90, (int) (80 + 140 * progress));
        } else {
            Vec3 end = t.beamEndSynced().subtract(origin);
            float flicker = 1f + 0.12f * Mth.sin(time * 2.3f);
            ribbon(vc, m, core, end, camera, 1.6f * flicker * scale, 255, 40, 30, 130);
            ribbon(vc, m, core, end, camera, 0.7f * flicker * scale, 255, 140, 110, 200);
            ribbon(vc, m, core, end, camera, 0.25f * scale, 255, 240, 230, 255);
            halo(vc, m, core, camera, 6.0f * flicker * scale, 255, 70, 50);
            halo(vc, m, end, camera, 5.0f * flicker * scale, 255, 120, 70);
            flare(vc, m, core, camera, 9f * flicker * scale, time * 0.15f, 255, 160, 130, 200);
        }
    }

    /** Пока титан заряжает или стреляет — рисуем всегда: луч и свечение видны, даже если корпус за кадром. */
    @Override
    public boolean shouldRender(OrionMachine entity, Frustum frustum, double x, double y, double z) {
        return (entity instanceof MechTitan t && t.phase() != MechTitan.Phase.IDLE) || super.shouldRender(entity, frustum, x, y, z);
    }

    private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 from, Vec3 to, Vec3 camera, float width, int r, int g, int b, int a) {
        Vec3 beam = to.subtract(from);
        Vec3 side = beam.cross(camera.subtract(from));
        if (side.lengthSqr() < 1e-8) side = new Vec3(0, 1, 0);
        side = side.normalize().scale(width / 2);
        quad(vc, m, from.subtract(side), from.add(side), to.add(side), to.subtract(side), r, g, b, a);
        quad(vc, m, to.subtract(side), to.add(side), from.add(side), from.subtract(side), r, g, b, a);
    }

    /** Мягкое свечение: слои от широкого и прозрачного к маленькому и почти белому. */
    private static void halo(VertexConsumer vc, Matrix4f m, Vec3 at, Vec3 camera, float size, int r, int g, int b) {
        glow(vc, m, at, camera, size, r, g, b, 35);
        glow(vc, m, at, camera, size * 0.66f, r, g, b, 60);
        glow(vc, m, at, camera, size * 0.4f, r, (g + 255) / 2, (b + 255) / 2, 120);
        glow(vc, m, at, camera, size * 0.2f, 255, 235, 225, 230);
    }

    /** Блик-крест, повёрнутый на angle в плоскости экрана. */
    private static void flare(VertexConsumer vc, Matrix4f m, Vec3 at, Vec3 camera, float length, float angle, int r, int g, int b, int a) {
        Vec3 toCam = camera.subtract(at).normalize();
        Vec3 up = Math.abs(toCam.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 x = toCam.cross(up).normalize(), y = x.cross(toCam).normalize();
        for (int i = 0; i < 2; i++) {
            double ang = angle + i * Math.PI / 2;
            Vec3 dir = x.scale(Math.cos(ang)).add(y.scale(Math.sin(ang)));
            Vec3 side = dir.cross(toCam).normalize().scale(length * 0.025);
            Vec3 from = at.subtract(dir.scale(length / 2)), to = at.add(dir.scale(length / 2));
            quad(vc, m, from.subtract(side), from.add(side), to.add(side), to.subtract(side), r, g, b, a);
            quad(vc, m, to.subtract(side), to.add(side), from.add(side), from.subtract(side), r, g, b, a);
        }
    }

    private static void glow(VertexConsumer vc, Matrix4f m, Vec3 at, Vec3 camera, float size, int r, int g, int b, int a) {
        Vec3 toCam = camera.subtract(at).normalize();
        Vec3 up = Math.abs(toCam.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = toCam.cross(up).normalize().scale(size / 2);
        Vec3 u = right.cross(toCam).normalize().scale(size / 2);
        Vec3 p1 = at.subtract(right).subtract(u), p2 = at.add(right).subtract(u), p3 = at.add(right).add(u), p4 = at.subtract(right).add(u);
        quad(vc, m, p1, p2, p3, p4, r, g, b, a);
        quad(vc, m, p4, p3, p2, p1, r, g, b, a); // обе стороны: иначе квад отсекается
    }
}
