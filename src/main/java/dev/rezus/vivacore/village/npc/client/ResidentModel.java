package dev.rezus.vivacore.village.npc.client;

import dev.rezus.vivacore.village.npc.Resident;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Тело жителя: ванильная двуногая сетка 64×64 (под шкуру кота форка) плюс свои объёмные уши и хвост. Уши и хвост берут цвет
 * с той же шкуры: уши — с боков головы, хвост — со спины, кончик — с лап. Плоские ушки и нос шкуры (второй слой головы)
 * скрыты: лицо рисует {@link ResidentFace}.
 */
final class ResidentModel extends HumanoidModel<Resident> {
    private static final int TAIL = 4;
    private final ModelPart[] tail = new ModelPart[TAIL];

    ResidentModel(ModelPart root) {
        super(root);
        ModelPart p = body;
        for (int i = 0; i < TAIL; i++) tail[i] = p = p.getChild("tail" + i);
    }

    static LayerDefinition mesh() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition head = mesh.getRoot().getChild("head");
        for (int s : new int[]{-1, 1}) {
            head.addOrReplaceChild(s < 0 ? "right_ear" : "left_ear", CubeListBuilder.create()
                            .texOffs(s < 0 ? 0 : 16, 8).addBox(-1.5f, -2, -0.5f, 3, 2, 1)
                            .texOffs(s < 0 ? 0 : 16, 10).addBox(-1 + 0.25f * s, -3.2f, -0.5f, 2, 1.2f, 1)
                            .texOffs(s < 0 ? 0 : 16, 12).addBox(-0.5f + 0.5f * s, -4, -0.5f, 1, 0.8f, 1),
                    PartPose.offsetAndRotation(3.1f * s, -7.8f, -0.8f, 0, -0.15f * s, 0.14f * s));
        }
        PartDefinition p = mesh.getRoot().getChild("body");
        for (int i = 0; i < TAIL; i++) {
            boolean tip = i == TAIL - 1;
            p = p.addOrReplaceChild("tail" + i, CubeListBuilder.create().texOffs(tip ? 0 : 27, tip ? 27 : 21)
                    .addBox(-1, -1, 0, 2, 2, tip ? 3 : 4, new CubeDeformation(tip ? -0.1f : 0)), PartPose.offset(0, i == 0 ? 10.5f : 0, i == 0 ? 1.6f : 3.7f));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(Resident r, float walk, float speed, float age, float yaw, float pitch) {
        riding = r.isInSittingPose(); // сидит на земле, ноги вперёд; вниз его опускает ResidentRenderer
        crouching = r.hasPose(net.minecraft.world.entity.Pose.CROUCHING);
        super.setupAnim(r, walk, speed, age, yaw, pitch);
        hat.visible = false;
        float t = age + r.getId() * 17;
        String kind = r.look().tail();
        tail[0].visible = !"none".equals(kind);
        tail[2].visible = !"short".equals(kind);
        float thick = "fluffy".equals(kind) ? 1.7f : 1;
        for (int i = 0; i < TAIL; i++) {
            tail[i].xRot = (i == 0 ? -0.75f : 0.38f) + Mth.sin(t * 0.05f - i * 0.6f) * 0.06f - speed * 0.1f;
            tail[i].yRot = Mth.sin(t * 0.07f - i * 0.8f) * (0.10f + 0.06f * i);
            tail[i].xScale = tail[i].yScale = i == 0 ? thick : 1; // дочерние звенья наследуют толщину
        }
        boolean wide = wears(r, "pompom_hat"); // колпак закрывает макушку — ушки по бокам от него
        for (int s : new int[]{-1, 1}) {
            ModelPart ear = head.getChild(s < 0 ? "right_ear" : "left_ear");
            ear.setPos((wide ? 4.9f : 3.1f) * s, wide ? -6.6f : -7.8f, -0.8f);
            ear.zRot = (wide ? 0.75f : 0.14f) * s;
        }
        if (wears(r, "staff")) { // посох стоит на земле, а не машет
            rightArm.xRot = -0.12f + rightArm.xRot * 0.15f;
            rightArm.zRot = 0.06f;
            rightArm.yRot = 0;
        }
        if (wears(r, "palette")) leftArm.xRot = -0.7f; // палитра перед собой, ровно
    }

    private static boolean wears(Resident r, String item) {
        return r.look().clothes().stream().anyMatch(c -> c.startsWith(item));
    }
}
