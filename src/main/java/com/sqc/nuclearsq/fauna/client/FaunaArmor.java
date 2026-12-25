package com.sqc.nuclearsq.fauna.client;

import java.util.EnumMap;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

final class FaunaArmor<T extends Mob> extends RenderLayer<T, FaunaModel<T>> {
    private static final int SIDES = 60, TOP = 1, FLOOR = 2, ALL = 63;

    private record Piece(String bone, float[] quads) {}

    private final Map<EquipmentSlot, Piece[]> pieces = new EnumMap<>(EquipmentSlot.class);
    private final HumanoidModel<T> standard;
    private final TextureAtlas trims;

    FaunaArmor(RenderLayerParent<T, FaunaModel<T>> parent, EntityRendererProvider.Context ctx) {
        super(parent);
        standard = new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR));
        trims = ctx.getModelManager().getAtlas(Sheets.ARMOR_TRIMS_SHEET);
        boolean bones = parent.getModel().kind.rig == FaunaKind.Rig.BONES;
        if (parent.getModel().kind.piglin()) {
            piglin();
            return;
        }
        float helm = parent.getModel().kind == FaunaKind.ZOMBIFIED_PIGLIN ? 1.4f : 1, elbow = bones ? 3.5f : 4, arm = bones ? -2 : -3.25f, top = parent.getModel().kind == FaunaKind.ZOMBIE_VILLAGER ? -10.25f : -8.25f;
        pieces.put(EquipmentSlot.HEAD, new Piece[] {
                piece("kopf", -4, top, -4.25f, 8, 8, 8, helm, 0, 0, 8, 8, 8, false, ALL),
                piece("kopf", -4, top, -4.25f, 8, 8, 8, helm + 0.5f, 32, 0, 8, 8, 8, false, ALL)});
        pieces.put(EquipmentSlot.CHEST, new Piece[] {
                piece("chest", -4, -6.5f, -2.25f, 8, 6.5f, 4, 1, 16, 16, 8, 6.5f, 4, false, SIDES | TOP),
                piece("belly", -4, -3.25f, -2.25f, 8, 3.5f, 4, 0.95f, 16, 22.5f, 8, 3.5f, 4, false, SIDES),
                piece("hips", -4, -1.75f, -2.25f, 8, 2, 4, 1, 16, 26, 8, 2, 4, false, SIDES),
                piece("arm_r", arm, -2, -2, 4.25f, 6, 4, 1, 40, 16, 4, 6, 4, false, SIDES | TOP),
                piece("low_r", arm + 0.1f, 0.25f, -2, 4, 3.25f, 4, 0.8f, 40, 22, 4, 6, 4, false, SIDES),
                piece("arm_l", -4.25f - arm, -2, -2, 4.25f, 6, 4, 1, 40, 16, 4, 6, 4, true, SIDES | TOP),
                piece("low_l", -4.1f - arm, 0.25f, -2, 4, 3.25f, 4, 0.8f, 40, 22, 4, 6, 4, true, SIDES)});
        pieces.put(EquipmentSlot.LEGS, new Piece[] {
                piece("belly", -4, -2, -2.25f, 8, 2.5f, 4, 0.7f, 16, 24, 8, 2, 4, false, SIDES),
                piece("hips", -4, -2.5f, -2.25f, 8, 3, 4.5f, 0.85f, 16, 25, 8, 3, 4, false, SIDES | FLOOR),
                piece("thigh_r", -2.1f, 0.5f, -2, 4, 5.5f, 4, 0.75f, 0, 16, 4, 6, 4, false, SIDES),
                piece("shin_r", -2.1f, 0, -2, 4, 5, 4, 0.7f, 0, 22, 4, 6, 4, false, SIDES),
                piece("thigh_l", -1.9f, 0.5f, -2, 4, 5.5f, 4, 0.75f, 0, 16, 4, 6, 4, true, SIDES),
                piece("shin_l", -1.9f, 0, -2, 4, 5, 4, 0.7f, 0, 22, 4, 6, 4, true, SIDES)});
        pieces.put(EquipmentSlot.FEET, new Piece[] {
                piece("shin_r", -2.1f, 0.5f, -2, 4, 5, 4, 1, 0, 22, 4, 5, 4, false, SIDES),
                piece("foot_r", -2.1f, -0.25f, -3.25f, 4, 0.6f, 5.5f, 0.8f, 0, 26, 4, 2, 4, false, SIDES | TOP),
                piece("shin_l", -1.9f, 0.5f, -2, 4, 5, 4, 1, 0, 22, 4, 5, 4, true, SIDES),
                piece("foot_l", -1.9f, -0.25f, -3.25f, 4, 0.6f, 5.5f, 0.8f, 0, 26, 4, 2, 4, true, SIDES | TOP)});
    }

    private void piglin() {
        pieces.put(EquipmentSlot.HEAD, new Piece[] {
                piece("kopf", -4, -8.25f, -4.25f, 8, 8, 8, 1.4f, 0, 0, 8, 8, 8, false, ALL),
                piece("kopf", -4, -8.25f, -4.25f, 8, 8, 8, 1.9f, 32, 0, 8, 8, 8, false, ALL)});
        pieces.put(EquipmentSlot.CHEST, new Piece[] {
                piece("brust", -4, -10, -2, 8, 10, 4, 1.2f, 16, 16, 8, 10, 4, false, SIDES | TOP),
                piece("rumpf", -4, -1.75f, -2.25f, 8, 2, 4.5f, 1.1f, 16, 26, 8, 2, 4, false, SIDES),
                piece("arm_r", -2, -2, -2, 4, 7, 4, 1, 40, 16, 4, 6, 4, false, SIDES | TOP),
                piece("low_r", -2, 0.25f, -2, 4, 4, 4, 0.8f, 40, 22, 4, 6, 4, false, SIDES),
                piece("arm_l", -2, -2, -2, 4, 7, 4, 1, 40, 16, 4, 6, 4, true, SIDES | TOP),
                piece("low_l", -2, 0.25f, -2, 4, 4, 4, 0.8f, 40, 22, 4, 6, 4, true, SIDES)});
        pieces.put(EquipmentSlot.LEGS, new Piece[] {
                piece("rumpf", -4, -2.5f, -2.25f, 8, 3, 4.5f, 0.95f, 16, 25, 8, 3, 4, false, SIDES | FLOOR),
                piece("ob0", -2, 0.5f, -2, 4, 5.5f, 4, 0.75f, 0, 16, 4, 6, 4, false, SIDES),
                piece("un0", -2, 0, -2, 4, 4, 4, 0.7f, 0, 22, 4, 6, 4, false, SIDES),
                piece("ob1", -2, 0.5f, -2, 4, 5.5f, 4, 0.75f, 0, 16, 4, 6, 4, true, SIDES),
                piece("un1", -2, 0, -2, 4, 4, 4, 0.7f, 0, 22, 4, 6, 4, true, SIDES)});
        pieces.put(EquipmentSlot.FEET, new Piece[] {
                piece("un0", -2, 0.5f, -2, 4, 4, 4, 1, 0, 22, 4, 5, 4, false, SIDES),
                piece("fu0", -2, -0.25f, -3.25f, 4, 2, 5.5f, 0.6f, 0, 26, 4, 2, 4, false, SIDES | TOP),
                piece("un1", -2, 0.5f, -2, 4, 4, 4, 1, 0, 22, 4, 5, 4, true, SIDES),
                piece("fu1", -2, -0.25f, -3.25f, 4, 2, 5.5f, 0.6f, 0, 26, 4, 2, 4, true, SIDES | TOP)});
    }

    private static Piece piece(String bone, float x, float y, float z, float w, float h, float d, float grow, float u, float v, float tw, float th, float td, boolean mirror, int mask) {
        return new Piece(bone, FaunaMesh.box(new float[] {x, y, z, w, h, d}, grow, u, v, tw, th, td, 64, 32, mirror, mask));
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limbSwing, float limbSwingAmount, float pt, float age, float yaw, float pitch) {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD}) {
            ItemStack stack = e.getItemBySlot(slot);
            if (!(stack.getItem() instanceof ArmorItem item) || item.getEquipmentSlot() != slot) continue;
            boolean inner = slot == EquipmentSlot.LEGS;
            Model own = ClientHooks.getArmorModel(e, stack, slot, standard);
            if (own instanceof HumanoidModel<?> h && own != standard) follow(h);
            ArmorMaterial material = item.getMaterial().value();
            IClientItemExtensions look = IClientItemExtensions.of(stack);
            int dye = look.getDefaultDyeColor(stack);
            for (int i = 0; i < material.layers().size(); i++) {
                ArmorMaterial.Layer layer = material.layers().get(i);
                int color = look.getArmorLayerTintColor(stack, e, layer, i, dye);
                if (color != 0) draw(ps, buf.getBuffer(RenderType.armorCutoutNoCull(ClientHooks.getArmorTexture(e, stack, layer, inner, slot))), light, slot, own, color);
            }
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim != null) {
                var sprite = trims.getSprite(inner ? trim.innerTexture(item.getMaterial()) : trim.outerTexture(item.getMaterial()));
                draw(ps, sprite.wrap(buf.getBuffer(Sheets.armorTrimsSheet(trim.pattern().value().decal()))), light, slot, own, -1);
            }
            if (stack.hasFoil()) draw(ps, buf.getBuffer(RenderType.armorEntityGlint()), light, slot, own, -1);
        }
    }

    private void draw(PoseStack ps, VertexConsumer vc, int light, EquipmentSlot slot, Model own, int color) {
        if (own != standard) {
            own.renderToBuffer(ps, vc, light, OverlayTexture.NO_OVERLAY, color);
            return;
        }
        FaunaPose pose = getParentModel().pose;
        Matrix4f base = new Matrix4f(ps.last().pose()).scale(FaunaModel.UNIT), at = new Matrix4f();
        for (Piece p : pieces.get(slot)) {
            int n = pose.node(p.bone);
            if (n >= 0) FaunaMesh.emit(vc, base.mul(pose.world[n], at), p.quads, color, light, OverlayTexture.NO_OVERLAY);
        }
    }

    private void follow(HumanoidModel<?> m) {
        put(m.head, "kopf", 0);
        put(m.hat, "kopf", 0);
        boolean piglin = getParentModel().kind.piglin();
        put(m.body, piglin ? "brust" : "chest", piglin ? -10 : -6.5f);
        put(m.rightArm, "arm_r", 0);
        put(m.leftArm, "arm_l", 0);
        put(m.rightLeg, piglin ? "ob0" : "thigh_r", 0);
        put(m.leftLeg, piglin ? "ob1" : "thigh_l", 0);
    }

    private void put(ModelPart part, String bone, float y) {
        FaunaPose pose = getParentModel().pose;
        int n = pose.node(bone);
        if (n < 0) return;
        Vector3f at = pose.point(bone, 0, y, 0), turn = pose.world[n].getNormalizedRotation(new org.joml.Quaternionf()).getEulerAnglesZYX(new Vector3f());
        part.setPos(at.x, at.y, at.z);
        part.setRotation(turn.x, turn.y, turn.z);
    }
}
