package dev.rezus.vivacore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.missile.BallisticMissile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Баллистическая ракета: модель {@code block/ballistic_missile} (носом вниз), повёрнутая носом по скорости. */
public class MissileRenderer extends EntityRenderer<BallisticMissile> {
    public static final ModelResourceLocation MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(VivaCore.MOD_ID, "block/ballistic_missile"));
    /** Модель — 1,8 блока в длину, ракета — около 5. */
    private static final float SCALE = 3f;

    public MissileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(BallisticMissile entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        Vec3 v = entity.getDeltaMovement();
        if (v.lengthSqr() < 1e-6) v = new Vec3(0, -1, 0);
        v = v.normalize();
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        pose.mulPose(new Quaternionf().rotationTo(0, -1, 0, (float) v.x, (float) v.y, (float) v.z));
        pose.scale(SCALE, SCALE, SCALE);
        pose.translate(-0.5, -0.6, -0.5);
        Minecraft mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null,
                mc.getModelManager().getModel(MODEL), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BallisticMissile entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
