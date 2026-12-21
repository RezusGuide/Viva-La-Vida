package dev.rezus.vivacore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rezus.vivacore.VivaCore;
import java.lang.reflect.Field;
import net.minecraft.client.model.CatModel;
import net.minecraft.client.model.OcelotModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Шапка с помпоном у старосты (проверка Батыра 21.12, п. 6): иначе он обычный кот. Староста узнаётся по имени
 * {@code vivacore.elder.name} — метки сущности у клиента нет, а имя приходит с сервера ключом. Номера в «09 Тесты» нет.
 */
final class ElderHatLayer extends RenderLayer<Cat, CatModel<Cat>> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "textures/entity/elder_hat.png");
    private static Field headField;
    private final ModelPart hat;

    private ElderHatLayer(RenderLayerParent<Cat, CatModel<Cat>> parent) {
        super(parent);
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("hat", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-3.0f, -3.0f, -3.5f, 6, 1, 6)     // меховой край
                .texOffs(0, 0).addBox(-2.0f, -5.0f, -2.5f, 4, 2, 4)      // колпак
                .texOffs(0, 8).addBox(-1.0f, -7.0f, -1.5f, 2, 2, 2)
                .texOffs(32, 10).addBox(-1.0f, -9.0f, -1.5f, 2, 2, 2),   // помпон
                PartPose.ZERO);
        hat = LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    @SuppressWarnings("unchecked")
    static void register(EntityRenderersEvent.AddLayers e) {
        if (e.getRenderer(EntityType.CAT) instanceof LivingEntityRenderer<?, ?> r) {
            var cats = (LivingEntityRenderer<Cat, CatModel<Cat>>) r;
            cats.addLayer(new ElderHatLayer(cats));
        }
    }

    static boolean isElder(Cat cat) {
        return cat.getCustomName() != null && cat.getCustomName().getContents() instanceof TranslatableContents t && t.getKey().equals("vivacore.elder.name");
    }

    private static ModelPart head(CatModel<Cat> model) {
        try {
            if (headField == null) {
                headField = OcelotModel.class.getDeclaredField("head");
                headField.setAccessible(true);
            }
            return (ModelPart) headField.get(model);
        } catch (ReflectiveOperationException ex) {
            return null;
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Cat cat, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
        if (cat.isInvisible() || !isElder(cat)) return;
        ModelPart head = head(getParentModel());
        if (head == null) return;
        pose.pushPose();
        head.translateAndRotate(pose);
        hat.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
