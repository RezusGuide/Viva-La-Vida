package dev.rezus.vivacore.village.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.npc.Resident;
import dev.rezus.vivacore.village.npc.ResidentLook;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Лицо: глаза (радужка красится цветом жителя), зрачки, нос, рот и розовое в ушах. Две картинки по 10×8 клеток на
 * выражение, рисует {@code art/village/residents/make_textures.py}. Моргает и спит — выражение {@code closed}; чувство
 * ({@link dev.rezus.vivacore.village.npc.Emotion}) на время меняет обычное лицо жителя.
 */
final class ResidentFace extends RenderLayer<Resident, ResidentModel> {
    private static final List<String> FACES = List.of("normal", "grumpy", "sleepy", "happy", "closed");
    private static final ResourceLocation IRIS = texture("iris"), LINES = texture("face");
    private final ModelPart root;

    ResidentFace(RenderLayerParent<Resident, ResidentModel> parent, ModelPart root) {
        super(parent);
        this.root = root;
    }

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "textures/entity/resident/" + name + ".png");
    }

    static LayerDefinition mesh() {
        MeshDefinition mesh = new MeshDefinition();
        for (int i = 0; i < FACES.size(); i++) {
            mesh.getRoot().addOrReplaceChild(FACES.get(i), CubeListBuilder.create().texOffs(0, i * 8).addBox(-5, -8, -4.12f, 10, 8, 0), PartPose.ZERO);
            mesh.getRoot().addOrReplaceChild(FACES.get(i) + "_lines", CubeListBuilder.create().texOffs(0, i * 8).addBox(-5, -8, -4.2f, 10, 8, 0), PartPose.ZERO);
        }
        for (String ear : EARS) {
            mesh.getRoot().addOrReplaceChild(ear, CubeListBuilder.create().texOffs(32, 0).addBox(-0.8f, -2.2f, -0.6f, 1.6f, 2, 0.1f), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static final List<String> EARS = List.of("right_ear", "left_ear");

    private static boolean blinks(Resident r, float age) {
        return r.hasPose(net.minecraft.world.entity.Pose.SLEEPING) || (int) (age + r.getId() * 37) % 97 < 4;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Resident r, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
        if (r.isInvisible()) return;
        String feel = r.emotion().face; // чувство важнее обычного лица; испуганный не моргает
        String own = feel != null ? feel : FACES.contains(r.look().face()) ? r.look().face() : "normal";
        String face = blinks(r, age) && r.emotion() != dev.rezus.vivacore.village.npc.Emotion.SCARED ? "closed" : own;
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        root.getChild(face).render(pose, buffers.getBuffer(RenderType.entityCutout(IRIS)), light, OverlayTexture.NO_OVERLAY, ResidentLook.color(r.look().iris(), 0xFFE8C25A));
        var lines = buffers.getBuffer(RenderType.entityCutout(LINES));
        root.getChild(face + "_lines").render(pose, lines, light, OverlayTexture.NO_OVERLAY);
        for (String ear : EARS) {
            pose.pushPose();
            getParentModel().head.getChild(ear).translateAndRotate(pose);
            root.getChild(ear).render(pose, lines, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }
}
