package dev.rezus.vivacore.village.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.npc.Resident;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Житель не кот (Р5): люди и демоны — тело игрока со своим скином {@code textures/entity/resident/<имя>.png}. Демону — рога и хвост; их
 * текстура — в свободных клетках того же скина: рога (0,0) и (24,0), хвост (56,16)–(64,27). Мод кота таких не берёт (у них {@code coat} —
 * {@code skin:<имя>}), их рисует этот отрисовщик.
 */
final class ResidentHuman extends HumanoidMobRenderer<Resident, ResidentHuman.Model> {
    private static final Map<String, ResourceLocation> SKINS = new HashMap<>();
    private static final ResourceLocation SPARE = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    ResidentHuman(EntityRendererProvider.Context ctx, boolean slim) {
        super(ctx, new Model(ctx.bakeLayer(slim ? ResidentRenderer.HUMAN_SLIM : ResidentRenderer.HUMAN), slim), 0.5f);
    }

    @Override
    public ResourceLocation getTextureLocation(Resident r) {
        String skin = r.look().skin();
        return skin == null ? SPARE : SKINS.computeIfAbsent(skin, ResidentHuman::skin);
    }

    private static ResourceLocation skin(String name) {
        ResourceLocation id = ResourceLocation.tryParse(VivaCore.MOD_ID + ":textures/entity/resident/" + name + ".png");
        return id != null && Minecraft.getInstance().getResourceManager().getResource(id).isPresent() ? id : SPARE;
    }

    static void clear() {
        SKINS.clear();
    }

    @Override
    public Vec3 getRenderOffset(Resident r, float partial) {
        return r.isInSittingPose() && !r.isPassenger() ? new Vec3(0, -0.58 * r.getScale(), 0) : super.getRenderOffset(r, partial);
    }

    @Override
    public void render(Resident r, float yaw, float partial, PoseStack pose, MultiBufferSource out, int light) {
        getModel().demon = "demon".equals(r.look().body());
        super.render(r, yaw, partial, pose, out, light);
    }

    static LayerDefinition mesh(boolean slim) {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, slim);
        PartDefinition head = mesh.getRoot().getChild("head");
        for (int s : new int[]{-1, 1}) { // рога: толстое основание назад-вверх, кончик загнут
            PartDefinition horn = head.addOrReplaceChild(s < 0 ? "right_horn" : "left_horn", CubeListBuilder.create().texOffs(24, 0).addBox(-1, -2, -1, 2, 2, 2),
                    PartPose.offsetAndRotation(2.6f * s, -7.6f, -1.5f, -0.35f, 0, 0.45f * s));
            horn.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5f, -2.5f, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(0, -1.6f, 0, -0.55f, 0, 0));
        }
        PartDefinition p = mesh.getRoot().getChild("body");
        for (int i = 0; i < 3; i++) { // хвост: два звена и кисточка-наконечник
            boolean tip = i == 2;
            p = p.addOrReplaceChild("tail" + i, CubeListBuilder.create().texOffs(56, tip ? 24 : 16 + 4 * i).addBox(tip ? -1 : -0.5f, tip ? -0.5f : -0.5f, 0, tip ? 2 : 1, 1, tip ? 2 : 3),
                    PartPose.offset(0, i == 0 ? 10.5f : 0, i == 0 ? 2 : 2.8f));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** Тело игрока: сидит — ноги вперёд, присел — как игрок; у демона рога и хвост, хвост покачивается. */
    static final class Model extends PlayerModel<Resident> {
        private final ModelPart[] horns, tail = new ModelPart[3];
        boolean demon;

        Model(ModelPart root, boolean slim) {
            super(root, slim);
            horns = new ModelPart[]{head.getChild("right_horn"), head.getChild("left_horn")};
            ModelPart p = body;
            for (int i = 0; i < 3; i++) tail[i] = p = p.getChild("tail" + i);
        }

        @Override
        public void setupAnim(Resident r, float walk, float speed, float age, float yaw, float pitch) {
            riding = r.isInSittingPose() || r.isPassenger();
            crouching = r.hasPose(net.minecraft.world.entity.Pose.CROUCHING);
            super.setupAnim(r, walk, speed, age, yaw, pitch);
            for (ModelPart h : horns) h.visible = demon;
            tail[0].visible = demon;
            float t = age + r.getId() * 17;
            for (int i = 0; i < 3; i++) {
                tail[i].xRot = (i == 0 ? -0.9f : 0.45f) + Mth.sin(t * 0.05f - i * 0.6f) * 0.06f - speed * 0.1f;
                tail[i].yRot = Mth.sin(t * 0.08f - i * 0.8f) * (0.12f + 0.08f * i);
            }
        }
    }
}
