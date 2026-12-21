package dev.rezus.vivacore.village.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.rezus.vivacore.village.npc.Resident;
import dev.rezus.vivacore.village.npc.ResidentLook;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Одежда жителей. Вещь — набор кубиков на голове, теле или лапах; каждый берёт свой кусок текстуры-образца (сукно, вязка,
 * солома, дерево, кожа, металл, мех, гладкое) и красится. Образцы серые, рисует их {@code art/village/residents/make_textures.py},
 * поэтому новая вещь — это строки здесь, без новой картинки. Цвет в файле жителя: {@code scarf#b5382c}.
 */
final class ResidentClothes extends RenderLayer<Resident, ResidentModel> {
    private enum On { HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG }

    /** Место образца в текстуре 128×128, каждый 64×32. */
    private enum Cloth {
        CLOTH(0, 0), KNIT(64, 0), STRAW(0, 32), WOOD(64, 32), LEATHER(0, 64), METAL(64, 64), FUR(0, 96), PLAIN(64, 96);

        final int u, v;

        Cloth(int u, int v) {
            this.u = u;
            this.v = v;
        }
    }

    /** color 0 — цвет вещи из файла жителя; glow — светится сам. rx, rz — поворот вокруг угла куба, градусы. */
    private record Cube(On on, Cloth cloth, int color, float x, float y, float z, float w, float h, float d, float grow, float rx, float rz, boolean glow) {}

    private static final class Item {
        final int color;
        final List<Cube> cubes = new ArrayList<>();

        Item(int color) {
            this.color = color;
        }

        Item add(On on, Cloth c, int color, double x, double y, double z, double w, double h, double d, double grow) {
            return add(on, c, color, x, y, z, w, h, d, grow, 0, 0, false);
        }

        Item add(On on, Cloth c, int color, double x, double y, double z, double w, double h, double d, double grow, double rx, double rz, boolean glow) {
            cubes.add(new Cube(on, c, color, (float) x, (float) y, (float) z, (float) w, (float) h, (float) d, (float) grow, (float) rx, (float) rz, glow));
            return this;
        }
    }

    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();
    private static final int GOLD = 0xFFE8B93C, WHITE = 0xFFF4F1EA, LEATHER = 0xFF7A4B2A;

    private static Item item(String id, int color) {
        Item i = new Item(0xFF000000 | color);
        ITEMS.put(id, i);
        return i;
    }

    static {
        // --- голова ---
        item("pompom_hat", 0xC22F2B)
                .add(On.HEAD, Cloth.FUR, WHITE, -4.5, -8.8, -4.5, 9, 2, 9, 0.15)
                .add(On.HEAD, Cloth.KNIT, 0, -3.5, -11.6, -3.5, 7, 3, 7, 0.1)
                .add(On.HEAD, Cloth.KNIT, 0, -2.5, -13.6, -2.2, 5, 2, 5, 0.05)
                .add(On.HEAD, Cloth.FUR, WHITE, -1.5, -16.4, -1.2, 3, 3, 3, 0.2);
        item("straw_hat", 0xE6C46A)
                .add(On.HEAD, Cloth.STRAW, 0, -8, -7.6, -8, 16, 1, 16, 0)
                .add(On.HEAD, Cloth.STRAW, 0, -3, -11, -3, 6, 4, 6, 0.1)
                .add(On.HEAD, Cloth.CLOTH, 0xFF3F6FA8, -3, -8.8, -3, 6, 1, 6, 0.3);
        item("beanie", 0x6E7480)
                .add(On.HEAD, Cloth.KNIT, 0, -4, -9.6, -4, 8, 3, 8, 0.35)
                .add(On.HEAD, Cloth.KNIT, 0, -4, -7.6, -4, 8, 1, 8, 0.7);
        item("beret", 0x8E2F4A)
                .add(On.HEAD, Cloth.CLOTH, 0, -5.6, -9.6, -4.6, 10, 2, 9, 0, 0, -5, false)
                .add(On.HEAD, Cloth.CLOTH, 0, -4, -8, -4, 8, 1, 8, 0.25)
                .add(On.HEAD, Cloth.CLOTH, 0, -1, -11, -0.5, 1, 2, 1, 0);
        item("bandana", 0x4E8A3E)
                .add(On.HEAD, Cloth.CLOTH, 0, -4, -8, -4, 8, 2, 8, 0.3)
                .add(On.HEAD, Cloth.CLOTH, 0, -1, -7, 4.2, 2, 2, 1, 0.1)
                .add(On.HEAD, Cloth.CLOTH, 0, -2.4, -5.6, 4.4, 2, 4, 0.5, 0, 0, 12, false)
                .add(On.HEAD, Cloth.CLOTH, 0, 0.4, -5.4, 4.4, 2, 4, 0.5, 0, 0, -12, false);
        item("flower", 0xF2A2C4)
                .add(On.HEAD, Cloth.PLAIN, 0, 3.4, -9.2, -4.9, 1, 3, 1, 0)
                .add(On.HEAD, Cloth.PLAIN, 0, 2.4, -8.2, -4.9, 3, 1, 1, 0)
                .add(On.HEAD, Cloth.PLAIN, 0xFFFFD84A, 3.4, -8.2, -5.3, 1, 1, 1, 0);
        item("cap", 0x2F5D62)
                .add(On.HEAD, Cloth.CLOTH, 0, -4, -9.8, -4, 8, 3, 8, 0.3)
                .add(On.HEAD, Cloth.CLOTH, 0, -3.5, -7.2, -7.6, 7, 1, 4, 0)
                .add(On.HEAD, Cloth.METAL, GOLD, -1, -9.4, -4.9, 2, 2, 1, -0.1);
        Item glasses = item("glasses", 0xD9A93A);
        for (double x : new double[]{-4.8, 0.8}) {
            glasses.add(On.HEAD, Cloth.METAL, 0, x, -6.5, -5.1, 4, 0.5, 0.5, 0).add(On.HEAD, Cloth.METAL, 0, x, -2.3, -5.1, 4, 0.5, 0.5, 0)
                    .add(On.HEAD, Cloth.METAL, 0, x, -6.5, -5.1, 0.5, 4.6, 0.5, 0).add(On.HEAD, Cloth.METAL, 0, x + 3.5, -6.5, -5.1, 0.5, 4.6, 0.5, 0);
        }
        glasses.add(On.HEAD, Cloth.METAL, 0, -0.9, -5, -5.1, 1.8, 0.5, 0.5, 0);
        item("beard", 0xF4F1EA)
                .add(On.HEAD, Cloth.FUR, 0, -3.2, -1.1, -5, 6.4, 1.2, 1, 0)
                .add(On.HEAD, Cloth.FUR, 0, -2.6, -0.2, -4.8, 5.2, 3, 1, 0)
                .add(On.HEAD, Cloth.FUR, 0, -1.8, 2.6, -4.6, 3.6, 2.4, 1, 0)
                .add(On.HEAD, Cloth.FUR, 0, -0.9, 4.8, -4.4, 1.8, 1.6, 1, 0);
        item("eyebrows", 0xF4F1EA)
                .add(On.HEAD, Cloth.FUR, 0, -4.4, -5.0, -5.0, 3.6, 1, 1, 0, 0, -8, false)
                .add(On.HEAD, Cloth.FUR, 0, 0.8, -5.5, -5.0, 3.6, 1, 1, 0, 0, 8, false);
        // --- тело ---
        item("scarf", 0xB5382C)
                .add(On.BODY, Cloth.KNIT, 0, -4, -0.6, -2, 8, 2, 4, 0.7)
                .add(On.BODY, Cloth.KNIT, 0, 1, 1.4, -3.3, 2, 7, 1, 0.1, 0, -6, false);
        item("cloak", 0x8C2A2A)
                .add(On.BODY, Cloth.CLOTH, 0, -8, -0.4, -2, 16, 3, 4, 0.5)
                .add(On.BODY, Cloth.CLOTH, 0, -5.5, 1, 2.5, 11, 19, 1, 0, 5, 0, false)
                .add(On.BODY, Cloth.FUR, WHITE, -5, -0.9, -2.4, 10, 1, 5, 0.4)
                .add(On.BODY, Cloth.METAL, GOLD, -1, 0.8, -3.4, 2, 2, 1, 0);
        item("robe", 0x4A5568)
                .add(On.BODY, Cloth.CLOTH, 0, -4, 0, -2, 8, 12, 4, 0.3)
                .add(On.BODY, Cloth.LEATHER, LEATHER, -4, 8, -2, 8, 1, 4, 0.5)
                .add(On.RIGHT_LEG, Cloth.CLOTH, 0, -2, -0.5, -2, 4, 6, 4, 0.35).add(On.LEFT_LEG, Cloth.CLOTH, 0, -2, -0.5, -2, 4, 6, 4, 0.34)
                .add(On.RIGHT_ARM, Cloth.CLOTH, 0, -3, -2, -2, 4, 9, 4, 0.3).add(On.LEFT_ARM, Cloth.CLOTH, 0, -1, -2, -2, 4, 9, 4, 0.3);
        item("apron", 0x5E8F4C)
                .add(On.BODY, Cloth.CLOTH, 0, -3, 2, -2.7, 6, 11, 0.6, 0)
                .add(On.BODY, Cloth.CLOTH, 0, -4, 8, -2, 8, 1, 4, 0.35)
                .add(On.BODY, Cloth.CLOTH, 0, -3, -0.2, -2.6, 1, 3, 0.5, 0).add(On.BODY, Cloth.CLOTH, 0, 2, -0.2, -2.6, 1, 3, 0.5, 0)
                .add(On.BODY, Cloth.CLOTH, WHITE, -2, 8.6, -3.1, 4, 2.6, 0.5, 0);
        item("overalls", 0x3E6390)
                .add(On.BODY, Cloth.CLOTH, 0, -4, 7, -2, 8, 5, 4, 0.3)
                .add(On.BODY, Cloth.CLOTH, 0, -3, 2.6, -2.5, 6, 5, 0.6, 0)
                .add(On.BODY, Cloth.CLOTH, 0, -3.4, -0.3, -2, 1, 8, 4, 0.35).add(On.BODY, Cloth.CLOTH, 0, 2.4, -0.3, -2, 1, 8, 4, 0.35)
                .add(On.BODY, Cloth.METAL, GOLD, -3, 3, -3, 1, 1, 0.5, 0).add(On.BODY, Cloth.METAL, GOLD, 2, 3, -3, 1, 1, 0.5, 0)
                .add(On.RIGHT_LEG, Cloth.CLOTH, 0, -2, -0.2, -2, 4, 9, 4, 0.3).add(On.LEFT_LEG, Cloth.CLOTH, 0, -2, -0.2, -2, 4, 9, 4, 0.29);
        item("vest", 0x6B4A2E)
                .add(On.BODY, Cloth.LEATHER, 0, -4, 0, -2, 3, 9, 4, 0.35).add(On.BODY, Cloth.LEATHER, 0, 1, 0, -2, 3, 9, 4, 0.35)
                .add(On.BODY, Cloth.LEATHER, 0, -4, 0, 1.5, 8, 9, 0.6, 0.3)
                .add(On.BODY, Cloth.METAL, GOLD, 1, 2.4, -2.9, 1, 1, 0.6, -0.1).add(On.BODY, Cloth.METAL, GOLD, 1, 5.2, -2.9, 1, 1, 0.6, -0.1);
        item("smock", 0xEDE6D6)
                .add(On.BODY, Cloth.CLOTH, 0, -4, 0, -2, 8, 12, 4, 0.35)
                .add(On.RIGHT_ARM, Cloth.CLOTH, 0, -3, -2, -2, 4, 6, 4, 0.3).add(On.LEFT_ARM, Cloth.CLOTH, 0, -1, -2, -2, 4, 6, 4, 0.3)
                .add(On.BODY, Cloth.PLAIN, 0xFF3E7CC4, -3, 5, -2.6, 2, 1, 0.4, 0).add(On.BODY, Cloth.PLAIN, 0xFFE05A3C, 1, 7, -2.6, 1, 2, 0.4, 0)
                .add(On.BODY, Cloth.PLAIN, 0xFFF2C53D, -1, 9, -2.6, 1, 1, 0.4, 0).add(On.BODY, Cloth.PLAIN, 0xFF58A85A, 2, 3, -2.6, 1, 1, 0.4, 0);
        item("neckerchief", 0x3E7CC4)
                .add(On.BODY, Cloth.CLOTH, 0, -4, -0.6, -2, 8, 1, 4, 0.6)
                .add(On.BODY, Cloth.CLOTH, 0, -1.5, 0.6, -3.1, 3, 1.6, 0.6, 0).add(On.BODY, Cloth.CLOTH, 0, -0.7, 2.1, -3.1, 1.4, 1.2, 0.6, 0);
        item("satchel", 0x7A4B2A)
                .add(On.BODY, Cloth.LEATHER, 0, -4.2, 0.2, -2.7, 1, 13, 0.5, 0, 0, -38, false)
                .add(On.BODY, Cloth.LEATHER, 0, -4, 0, 2.1, 8, 1, 0.5, 0)
                .add(On.BODY, Cloth.LEATHER, 0, -3, 6, 2.2, 6, 5, 2, 0).add(On.BODY, Cloth.METAL, GOLD, -0.5, 8, 4, 1, 1, 0.6, 0);
        item("belt", 0x5A3A22)
                .add(On.BODY, Cloth.LEATHER, 0, -4, 9.5, -2, 8, 1, 4, 0.45)
                .add(On.BODY, Cloth.METAL, GOLD, -1, 9, -3, 2, 2, 0.6, 0)
                .add(On.BODY, Cloth.LEATHER, 0xFFB98A4E, 2, 10, -3.4, 2, 3, 1.4, 0);
        item("creel", 0xCDA55A)
                .add(On.BODY, Cloth.STRAW, 0, -3, 2, 2.2, 6, 7, 4, 0).add(On.BODY, Cloth.STRAW, 0, -3, 1.2, 2.2, 6, 1, 4, 0.3)
                .add(On.BODY, Cloth.PLAIN, 0xFF8FB4C8, -1.6, -2.4, 3.6, 2, 4, 1, 0, 0, -10, false)
                .add(On.BODY, Cloth.PLAIN, 0xFF6F9AB2, -2.2, -4, 3.6, 3, 2, 1, 0, 0, -10, false);
        // --- посох старосты: выше головы, на конце фонарь — видно издали и ночью ---
        item("staff", 0x8A5E36)
                .add(On.RIGHT_ARM, Cloth.WOOD, 0, -3, -14, -3.6, 1, 18, 1, 0.1).add(On.RIGHT_ARM, Cloth.WOOD, 0, -3, 4, -3.6, 1, 18, 1, 0.1)
                .add(On.RIGHT_ARM, Cloth.WOOD, 0, -7, -14.4, -3.6, 4, 1, 1, 0.1)
                .add(On.RIGHT_ARM, Cloth.METAL, GOLD, -8, -13.2, -4.6, 3, 1, 3, 0.1).add(On.RIGHT_ARM, Cloth.METAL, GOLD, -8, -8.6, -4.6, 3, 1, 3, 0.1)
                .add(On.RIGHT_ARM, Cloth.PLAIN, 0xFFFFE08A, -8, -12.2, -4.6, 3, 3.6, 3, -0.15, 0, 0, true);
        item("paintbrush", 0xC08A4A)
                .add(On.RIGHT_ARM, Cloth.WOOD, 0, -1.4, 4, -3.2, 0.8, 8, 0.8, 0)
                .add(On.RIGHT_ARM, Cloth.METAL, 0xFFC8CED8, -1.4, 3, -3.2, 0.8, 1, 0.8, 0.1)
                .add(On.RIGHT_ARM, Cloth.FUR, 0xFFE05A3C, -1.4, 1, -3.2, 0.8, 2, 0.8, 0.2);
        item("palette", 0xC89A5E)
                .add(On.LEFT_ARM, Cloth.WOOD, 0, -1.6, 7, -5.4, 5, 0.8, 4, 0)
                .add(On.LEFT_ARM, Cloth.PLAIN, 0xFF3E7CC4, -1, 6.6, -4.9, 1.2, 0.6, 1.2, 0).add(On.LEFT_ARM, Cloth.PLAIN, 0xFFE05A3C, 0.7, 6.6, -5, 1.2, 0.6, 1.2, 0)
                .add(On.LEFT_ARM, Cloth.PLAIN, 0xFFF2C53D, 2, 6.6, -4, 1.2, 0.6, 1.2, 0);
    }

    private final Map<Cube, ModelPart> parts = new IdentityHashMap<>();

    ResidentClothes(RenderLayerParent<Resident, ResidentModel> parent, ModelPart root) {
        super(parent);
        ITEMS.forEach((id, item) -> {
            for (int i = 0; i < item.cubes.size(); i++) parts.put(item.cubes.get(i), root.getChild(id + i));
        });
    }

    static LayerDefinition mesh() {
        MeshDefinition mesh = new MeshDefinition();
        ITEMS.forEach((id, item) -> {
            for (int i = 0; i < item.cubes.size(); i++) {
                Cube c = item.cubes.get(i);
                mesh.getRoot().addOrReplaceChild(id + i, CubeListBuilder.create().texOffs(c.cloth.u, c.cloth.v)
                                .addBox(0, 0, 0, c.w, c.h, c.d, new CubeDeformation(c.grow)),
                        PartPose.offsetAndRotation(c.x, c.y, c.z, (float) Math.toRadians(c.rx), 0, (float) Math.toRadians(c.rz)));
            }
        });
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Resident r, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
        if (r.isInvisible() || r.look().clothes().isEmpty()) return;
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(ResidentFace.texture("clothes")));
        for (String worn : r.look().clothes()) {
            int hash = worn.indexOf('#');
            Item item = ITEMS.get(hash < 0 ? worn : worn.substring(0, hash));
            if (item == null) continue;
            int color = hash < 0 ? item.color : ResidentLook.color(worn.substring(hash), item.color);
            for (Cube c : item.cubes) {
                pose.pushPose();
                part(c.on).translateAndRotate(pose);
                parts.get(c).render(pose, out, c.glow ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY, c.color == 0 ? color : c.color);
                pose.popPose();
            }
        }
    }

    private ModelPart part(On on) {
        ResidentModel m = getParentModel();
        return switch (on) {
            case HEAD -> m.head;
            case BODY -> m.body;
            case RIGHT_ARM -> m.rightArm;
            case LEFT_ARM -> m.leftArm;
            case RIGHT_LEG -> m.rightLeg;
            case LEFT_LEG -> m.leftLeg;
        };
    }
}
