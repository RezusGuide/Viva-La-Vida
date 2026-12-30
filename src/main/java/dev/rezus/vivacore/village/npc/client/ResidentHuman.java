package dev.rezus.vivacore.village.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.npc.Emotion;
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
 * текстура — в свободных клетках того же скина: рога (0,0) и (24,0), хвост (56,16)–(64,27). Глаза живые, не нарисованные: белок (цвет с
 * (56,0)–(60,1)), радужка (с (60,0)–(62,1)) смотрит на игрока рядом или по сторонам, веко (цвет кожи с (56,1)–(60,2); плоская деталь видна с обеих сторон, поэтому каждый образец — двойной) моргает, прикрыто у уставшего,
 * сердитого, закрыто у спящего. Строка глаз на лице — {@code look.eyes}. Мод кота таких не берёт (у них {@code coat} —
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
        getModel().kind = r.look().body();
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
        for (int s : new int[]{-1, 1}) { // живые глаза: белок, радужка, веко — плоские, чуть впереди лица; место ставит setupAnim
            String side = s < 0 ? "right" : "left";
            head.addOrReplaceChild(side + "_white", CubeListBuilder.create().texOffs(56, 0).addBox(0, 0, 0, 2, 1, 0), PartPose.ZERO);
            head.addOrReplaceChild(side + "_iris", CubeListBuilder.create().texOffs(60, 0).addBox(0, 0, 0, 1, 1, 0), PartPose.ZERO);
            head.addOrReplaceChild(side + "_lid", CubeListBuilder.create().texOffs(56, 1).addBox(0, 0, 0, 2, 1, 0), PartPose.ZERO);
        }
        for (int s : new int[]{-1, 1}) { // лиса: острые уши с тёмным кончиком; кролик: длинные
            String side = s < 0 ? "right" : "left";
            head.addOrReplaceChild(side + "_fox_ear", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5f, -3, -0.5f, 3, 3, 1),
                    PartPose.offsetAndRotation(2.4f * s, -8, -1, 0, 0, 0.22f * s)).addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 4)
                    .addBox(-0.5f, -1, -0.5f, 1, 1, 1), PartPose.offset(0, -3, 0));
            head.addOrReplaceChild(side + "_rabbit_ear", CubeListBuilder.create().texOffs(0, 0).addBox(-1, -6, -0.5f, 2, 6, 1),
                    PartPose.offsetAndRotation(1.8f * s, -8, 0, -0.12f, 0, 0.1f * s));
            head.addOrReplaceChild(side + "_raccoon_ear", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5f, -2, -0.5f, 3, 2, 1) // енот: короткие, широко расставлены
                    .texOffs(0, 4).addBox(-0.5f, -2.5f, -0.5f, 1, 1, 1), PartPose.offsetAndRotation(3 * s, -7.7f, -0.5f, 0, 0, 0.3f * s));
        }
        head.addOrReplaceChild("fox_snout", CubeListBuilder.create().texOffs(24, 0).addBox(-1.5f, -2, -2, 3, 2, 2), PartPose.offset(0, 0, -4));
        head.addOrReplaceChild("rabbit_snout", CubeListBuilder.create().texOffs(24, 0).addBox(-1.5f, -2, -1, 3, 2, 1), PartPose.offset(0, -0.5f, -4));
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
        private final ModelPart[] horns, tail = new ModelPart[3], whites, irises, lids, foxEars, rabbitEars, raccoonEars;
        private final ModelPart foxSnout, rabbitSnout;
        /** Тело из файла жителя: human, demon, fox, rabbit, raccoon. */
        String kind = "human";

        Model(ModelPart root, boolean slim) {
            super(root, slim);
            horns = new ModelPart[]{head.getChild("right_horn"), head.getChild("left_horn")};
            whites = new ModelPart[]{head.getChild("right_white"), head.getChild("left_white")};
            irises = new ModelPart[]{head.getChild("right_iris"), head.getChild("left_iris")};
            lids = new ModelPart[]{head.getChild("right_lid"), head.getChild("left_lid")};
            foxEars = new ModelPart[]{head.getChild("right_fox_ear"), head.getChild("left_fox_ear")};
            rabbitEars = new ModelPart[]{head.getChild("right_rabbit_ear"), head.getChild("left_rabbit_ear")};
            raccoonEars = new ModelPart[]{head.getChild("right_raccoon_ear"), head.getChild("left_raccoon_ear")};
            foxSnout = head.getChild("fox_snout");
            rabbitSnout = head.getChild("rabbit_snout");
            ModelPart p = body;
            for (int i = 0; i < 3; i++) tail[i] = p = p.getChild("tail" + i);
        }

        @Override
        public void setupAnim(Resident r, float walk, float speed, float age, float yaw, float pitch) {
            riding = r.isInSittingPose() || r.isPassenger();
            crouching = r.hasPose(net.minecraft.world.entity.Pose.CROUCHING);
            super.setupAnim(r, walk, speed, age, yaw, pitch);
            boolean demon = kind.equals("demon"), fox = kind.equals("fox"), rabbit = kind.equals("rabbit"), raccoon = kind.equals("raccoon");
            for (ModelPart h : horns) h.visible = demon;
            eyes(r, age);
            float t = age + r.getId() * 17;
            Emotion feel = r.emotion();
            // уши: у лисы прижаты, когда сердится или боится; у кролика висят, когда устал, и иногда подёргиваются
            float flat = feel == Emotion.ANGRY || feel == Emotion.SCARED ? 0.5f : feel == Emotion.TIRED || feel == Emotion.REST ? 0.3f : 0;
            boolean twitch = (int) (t * 0.7f) % 140 < 6;
            for (int i = 0; i < 2; i++) {
                float s = i == 0 ? -1 : 1;
                foxEars[i].visible = fox;
                foxEars[i].xRot = -flat * 0.8f;
                foxEars[i].zRot = (0.22f + flat * 0.6f) * s;
                raccoonEars[i].visible = raccoon;
                raccoonEars[i].xRot = -flat * 0.6f + (twitch && i == 1 ? -0.2f : 0);
                raccoonEars[i].zRot = (0.3f + flat * 0.5f) * s;
                rabbitEars[i].visible = rabbit;
                rabbitEars[i].xRot = -0.12f + (feel == Emotion.TIRED || feel == Emotion.REST || feel == Emotion.SCARED ? 0.9f : 0) + (twitch && i == 0 ? -0.25f : 0);
                rabbitEars[i].zRot = 0.1f * s + (feel == Emotion.TIRED ? 0.35f * s : 0);
            }
            foxSnout.visible = fox || raccoon;
            fox |= raccoon; // хвост у енота такой же пушистый, а полосы — в скине
            rabbitSnout.visible = rabbit;
            tail[0].visible = demon || fox || rabbit;
            tail[1].visible = !rabbit;
            // хвост: у демона тонкий с кисточкой; у лисы пушистый — те же звенья втрое толще, тише качается; у кролика — помпон
            float k = fox ? 2.6f : rabbit ? 2.4f : 1;
            tail[0].xScale = tail[0].yScale = k;
            tail[0].zScale = rabbit ? 0.8f : fox ? 1.3f : 1;
            tail[2].xScale = fox ? 0.65f : 1; // у лисы кончик чуть толще хвоста — пушистый, а не плоский
            tail[2].yScale = fox ? 1.3f : 1;
            tail[2].zScale = fox ? 0.9f : 1;
            tail[0].y = fox ? 10 : rabbit ? 9.5f : 10.5f;
            tail[0].z = rabbit ? 1.6f : 2;
            for (int i = 0; i < 3; i++) {
                float base = fox ? (i == 0 ? -1.05f : 0.3f) : rabbit ? -0.3f : i == 0 ? -0.9f : 0.45f;
                tail[i].xRot = base + Mth.sin(t * 0.05f - i * 0.6f) * 0.06f - speed * 0.1f;
                tail[i].yRot = rabbit ? 0 : Mth.sin(t * (fox ? 0.06f : 0.08f) - i * 0.8f) * (0.12f + 0.08f * i) * (fox ? 0.5f : 1) * (feel == Emotion.HAPPY ? 2.5f : 1);
            }
        }

        /**
         * Глаза: столбцы 1–2 и 5–6 строки {@code look.eyes}. Радужка — на ту сторону, где игрок (если он рядом и не прямо перед лицом), иначе
         * раз в пару секунд переводит взгляд. Веко: моргает раз в четыре-пять секунд; устал — наполовину; сердит — наполовину и наискось;
         * спит или отдыхает — закрыто; боится — не моргает.
         */
        private void eyes(Resident r, float age) {
            int row = r.look().eyes();
            Emotion feel = r.emotion();
            boolean sleeping = r.hasPose(net.minecraft.world.entity.Pose.SLEEPING) || feel == Emotion.REST;
            boolean blink = feel != Emotion.SCARED && (int) (age + r.getId() * 37) % 93 < 3;
            float lid = sleeping || blink ? 1 : feel == Emotion.TIRED ? 0.55f : feel == Emotion.ANGRY ? 0.45f : 0;
            int look = gaze(r, age);
            for (int i = 0; i < 2; i++) {
                float x = i == 0 ? -3 : 1; // правый глаз (слева для смотрящего) и левый
                whites[i].setPos(x, -8 + row, -4.02f);
                irises[i].setPos(x + look, -8 + row, -4.04f);
                lids[i].setPos(x, -8 + row, -4.06f);
                lids[i].visible = lid > 0;
                lids[i].yScale = Math.max(0.01f, lid);
                irises[i].visible = whites[i].visible = !sleeping;
            }
        }

        /** 0 или 1: в какой половине белка радужка. */
        private static int gaze(Resident r, float age) {
            var me = net.minecraft.client.Minecraft.getInstance().player;
            if (me != null && me.distanceToSqr(r) < 64) {
                double dx = me.getX() - r.getX(), dz = me.getZ() - r.getZ();
                float to = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
                float d = Mth.wrapDegrees(to - r.getYHeadRot());
                if (Math.abs(d) > 6) return d > 0 ? 1 : 0;
            }
            return (int) ((age + r.getId() * 53) / 50) % 2;
        }
    }
}
