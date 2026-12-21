package dev.rezus.vivacore.village.npc.client;

import dev.rezus.vivacore.village.npc.Emotion;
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
        riding = r.isInSittingPose() || r.isPassenger(); // сидит на земле или скамейке, ноги вперёд; на сиденье Create — тоже
        crouching = r.hasPose(net.minecraft.world.entity.Pose.CROUCHING);
        super.setupAnim(r, walk, speed, age, yaw, pitch);
        hat.visible = false;
        float t = age + r.getId() * 17;
        Emotion feel = r.emotion();
        boolean glad = feel == Emotion.HAPPY;
        String kind = r.look().tail();
        tail[0].visible = !"none".equals(kind);
        tail[2].visible = !"short".equals(kind);
        float thick = ("fluffy".equals(kind) ? 1.7f : 1) * (feel == Emotion.ANGRY || feel == Emotion.SCARED ? 1.45f : 1); // сердит или боится — хвост трубой
        // хвост: обычно покачивается; рад — машет чаще и выше; грустит — висит; удивлён или боится — торчит вверх; сердит — дёргает кончиком
        float lift = glad ? -0.35f : feel == Emotion.TIRED || feel == Emotion.REST ? 0.55f : feel == Emotion.SCARED || feel == Emotion.SCARED ? -0.6f : 0;
        float pace = glad ? 0.22f : feel == Emotion.ANGRY ? 0.4f : feel == Emotion.TIRED ? 0.03f : 0.07f;
        float swing = glad ? 2.6f : feel == Emotion.TIRED || feel == Emotion.SCARED ? 0.3f : feel == Emotion.ANGRY ? 0.8f : 1;
        for (int i = 0; i < TAIL; i++) {
            tail[i].xRot = (i == 0 ? -0.75f + lift : 0.38f - (feel == Emotion.SCARED || feel == Emotion.SCARED ? 0.3f : 0))
                    + Mth.sin(t * 0.05f - i * 0.6f) * 0.06f - speed * 0.1f;
            tail[i].yRot = Mth.sin(t * pace - i * 0.8f) * (0.10f + 0.06f * i) * (feel == Emotion.ANGRY && i < TAIL - 1 ? 0.2f : swing);
            tail[i].xScale = tail[i].yScale = i == 0 ? thick : 1; // дочерние звенья наследуют толщину
        }
        boolean wide = wears(r, "pompom_hat"); // колпак закрывает макушку — ушки по бокам от него
        // уши: сердит или боится — прижаты назад, грустит — опущены, удивлён — торчком; иногда то одно, то другое дёргается
        float flat = feel == Emotion.ANGRY || feel == Emotion.SCARED ? 0.9f : feel == Emotion.TIRED ? 0.7f : feel == Emotion.REST ? 0.35f
                : feel == Emotion.SCARED ? -0.12f : 0;
        for (int s : new int[]{-1, 1}) {
            ModelPart ear = head.getChild(s < 0 ? "right_ear" : "left_ear");
            ear.setPos((wide ? 4.9f : 3.1f) * s, wide ? -6.6f : -7.8f, -0.8f);
            ear.zRot = ((wide ? 0.75f : 0.14f) + flat) * s;
            ear.xRot = feel == Emotion.ANGRY || feel == Emotion.SCARED ? 0.5f : 0;
            float twitch = (t + (s < 0 ? 0 : 53)) % 173; // раз в несколько секунд — короткий взмах
            if (twitch < 5 && !r.isSleeping()) ear.xRot -= Mth.sin(twitch / 5 * Mth.PI) * 0.55f;
        }
        // голова: грустит — смотрит вниз, удивлён — назад, смеётся — трясётся, сонный — клонится; стоит без дела — чуть наклоняет
        if (!r.isSleeping()) {
            head.xRot += feel == Emotion.TIRED ? 0.38f : feel == Emotion.SCARED ? -0.18f : feel == Emotion.REST ? 0.2f + Mth.sin(t * 0.04f) * 0.08f
                    : feel == Emotion.NONE ? Mth.sin(t * 0.9f) * 0.12f : 0;
            head.zRot = speed < 0.05f ? Mth.sin(t * 0.021f) * 0.09f + (feel == Emotion.REST ? 0.15f : 0) : 0;
            if (feel == Emotion.NONE) body.xRot += Mth.sin(t * 0.9f) * 0.05f;
            if (feel == Emotion.SCARED || feel == Emotion.SCARED) { // лапы к груди
                rightArm.xRot = leftArm.xRot = feel == Emotion.SCARED ? -1.2f : -0.5f;
                rightArm.zRot = -0.25f;
                leftArm.zRot = 0.25f;
            }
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
