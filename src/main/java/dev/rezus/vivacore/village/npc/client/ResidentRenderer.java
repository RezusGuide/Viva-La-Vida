package dev.rezus.vivacore.village.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.rezus.vivacore.VivaCore;
import dev.rezus.vivacore.village.npc.Resident;
import dev.rezus.vivacore.village.npc.Residents;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * Рисует жителя. Слои модели — свои: паки сборки через EMF подменяют модель игрока, и коту форка это уже ломало лицо.
 * Шерсть — по ссылке на текстуру мода кота (в этот репозиторий её класть нельзя, All Rights Reserved); мода нет — своя простая.
 * Если стоит форк кота ({@code borya_local}), жителя рисует он — как Борю, а сюда приходит только за одеждой ({@link #dress}).
 */
@EventBusSubscriber(modid = VivaCore.MOD_ID, value = Dist.CLIENT)
public final class ResidentRenderer extends HumanoidMobRenderer<Resident, ResidentModel> {
    private static final ModelLayerLocation BODY = layer("main"), FACE = layer("face"), CLOTHES = layer("clothes");
    /** Р5: люди и демоны — тело игрока. */
    static final ModelLayerLocation HUMAN = layer("human"), HUMAN_SLIM = layer("human_slim");
    private static final ResourceLocation SPARE = ResidentFace.texture("coat");
    private static final Map<String, ResourceLocation> COATS = new HashMap<>();

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Residents.ID, name);
    }

    private final ResidentClothes clothes;
    private final ResidentHuman human, slim;

    ResidentRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ResidentModel(ctx.bakeLayer(BODY)), 0.4f);
        addLayer(new ResidentFace(this, ctx.bakeLayer(FACE)));
        addLayer(clothes = new ResidentClothes(this, ctx.bakeLayer(CLOTHES)));
        human = new ResidentHuman(ctx, false);
        slim = new ResidentHuman(ctx, true);
    }

    /** Не кот (Р5) — рисует тело игрока со скином. */
    @Override
    public void render(Resident r, float yaw, float partial, PoseStack pose, MultiBufferSource out, int light) {
        if (r.look().skin() != null) (r.look().slim() ? slim : human).render(r, yaw, partial, pose, out, light);
        else super.render(r, yaw, partial, pose, out, light);
    }

    /**
     * Для мода кота: если он стоит, житель рисуется телом, глазами и хвостом кота, а одежду жителя надевает этот метод —
     * на позу чужой двуногой модели (та же сетка 64×64). Вызывать из слоя чужого отрисовщика, внутри его поворотов.
     */
    public static void dress(Resident r, HumanoidModel<?> posed, PoseStack pose, MultiBufferSource out, int light, float partial) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(r) instanceof ResidentRenderer self)) return;
        ResidentModel m = self.getModel();
        m.head.copyFrom(posed.head);
        m.body.copyFrom(posed.body);
        m.rightArm.copyFrom(posed.rightArm);
        m.leftArm.copyFrom(posed.leftArm);
        m.rightLeg.copyFrom(posed.rightLeg);
        m.leftLeg.copyFrom(posed.leftLeg);
        self.clothes.render(pose, out, light, r, 0, 0, partial, r.tickCount + partial, 0, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(Resident r) {
        return COATS.computeIfAbsent(r.look().coat(), ResidentRenderer::coat);
    }

    @Override
    public Vec3 getRenderOffset(Resident r, float partial) {
        return r.isInSittingPose() && !r.isPassenger() ? new Vec3(0, -0.58 * r.getScale(), 0) : super.getRenderOffset(r, partial);
    }

    private static ResourceLocation coat(String name) {
        ResourceLocation id = "borya".equals(name) ? ResourceLocation.tryParse("mcfriend:textures/entity/borya2.png")
                : ResourceLocation.tryParse("borya_local:textures/entity/coats/" + name + ".png");
        return id != null && Minecraft.getInstance().getResourceManager().getResource(id).isPresent() ? id : SPARE;
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Residents.type(), ResidentRenderer::new);
    }

    @SubscribeEvent
    static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(BODY, ResidentModel::mesh);
        e.registerLayerDefinition(FACE, ResidentFace::mesh);
        e.registerLayerDefinition(CLOTHES, ResidentClothes::mesh);
        e.registerLayerDefinition(HUMAN, () -> ResidentHuman.mesh(false));
        e.registerLayerDefinition(HUMAN_SLIM, () -> ResidentHuman.mesh(true));
    }

    @SubscribeEvent
    static void reload(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((ResourceManagerReloadListener) m -> {
            COATS.clear();
            ResidentHuman.clear();
        });
    }
}
