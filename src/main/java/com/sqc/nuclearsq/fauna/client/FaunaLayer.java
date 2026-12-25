package com.sqc.nuclearsq.fauna.client;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.compat.iris.IrisCompat;
import com.sqc.nuclearsq.fauna.FaunaLooks;
import com.sqc.nuclearsq.fauna.client.FaunaLibrary.Shape;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Crackiness;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.AnimalArmorItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

final class FaunaLayer<T extends Mob> extends RenderLayer<T, FaunaModel<T>> {
    private static final ResourceLocation COLLAR = FaunaLibrary.texture("wolf_collar"), ARMOR = FaunaLibrary.texture("wolf_armor"), SADDLE = FaunaLibrary.texture("pig_saddle"),
            CHARGED = ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png"), SHIELD = ResourceLocation.withDefaultNamespace("textures/entity/wither/wither_armor.png");
    private static final Map<String, ResourceLocation> EXTRAS = new HashMap<>();
    private static final String[] WEAPONS = {"armbrust", "axt", "schwert", "schwertg"};
    private static final Set<FaunaKind> CARRIERS = EnumSet.of(FaunaKind.PILLAGER, FaunaKind.VINDICATOR, FaunaKind.EVOKER, FaunaKind.ILLUSIONER, FaunaKind.VEX, FaunaKind.PIGLIN, FaunaKind.PIGLIN_BRUTE, FaunaKind.VILLAGER, FaunaKind.WANDERING_TRADER);
    private static final double REACH = 48;
    private static final int SWIRL = -8355712, STRAP = 0xFFB4785A;
    private static final float[] THREAD = FaunaMesh.box(new float[] {-0.11f, 0, -0.11f, 0.22f, 1, 0.22f}, 0, 4, 4, 1, 1, 1, 128, 32, false, 63);

    private final ItemInHandRenderer items;

    FaunaLayer(RenderLayerParent<T, FaunaModel<T>> parent, EntityRendererProvider.Context ctx) {
        super(parent);
        items = ctx.getItemInHandRenderer();
    }

    static boolean stoneSword(LivingEntity e) {
        return e.getMainHandItem().is(Items.STONE_SWORD) && !e.isInvisible();
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limbSwing, float limbSwingAmount, float pt, float age, float yaw, float pitch) {
        FaunaModel<T> model = getParentModel();
        Shape s = model.pose.shape;
        int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
        if (e instanceof Sheep sheep && !sheep.isSheared() && !e.isInvisible()) wool(ps, buf, light, overlay, sheep, model, s, pt);
        if (s.mesh.filled[FaunaMesh.GLOW] && e.deathTime == 0) model.draw(ps, buf.getBuffer(RenderType.eyes(s.glow)), FaunaMesh.GLOW, light, OverlayTexture.NO_OVERLAY, -1);
        if (e instanceof Wolf wolf) dog(ps, buf, light, overlay, wolf, model);
        if (e instanceof Pig pig && pig.isSaddled()) extra(ps, buf, light, "pig_saddle", SADDLE, model, -1, -1);
        if (e instanceof Creeper c && c.isPowered()) swirl(ps, buf, light, CHARGED, age * 0.01f % 1, age * 0.01f % 1, model);
        if (e instanceof WitherBoss w && w.isPowered()) swirl(ps, buf, light, SHIELD, Mth.cos(age * 0.02f) * 3 % 1, age * 0.01f % 1, model);
        if (e instanceof VillagerDataHolder h && !model.far && !e.isInvisible() && e.getItemBySlot(EquipmentSlot.LEGS).isEmpty()) badge(ps, buf, light, h.getVillagerData(), model);
        if (model.kind.rig == FaunaKind.Rig.FREE) {
            free(ps, buf, light, overlay, e, model, s);
            effects(ps, buf, light, e, model, s);
        }
        if (!model.kind.humanoid() && !CARRIERS.contains(model.kind)) return;
        boolean bow = e.getMainHandItem().getItem() instanceof BowItem && model.pose.node("bogen") >= 0;
        if (bow && !e.isInvisible()) string(ps, buf, light, e, model);
        boolean left = e.isLeftHanded(), folds = e instanceof AbstractVillager;
        if (!folds && !bow && !armed(model)) held(ps, buf, light, e, e.getMainHandItem(), left, model);
        if (!folds) held(ps, buf, light, e, e.getOffhandItem(), !left, model);
        ItemStack hat = e.getItemBySlot(EquipmentSlot.HEAD);
        if (hat.isEmpty() || hat.getItem() instanceof ArmorItem a && a.getEquipmentSlot() == EquipmentSlot.HEAD) return;
        ps.pushPose();
        if (model.enter(ps, "kopf")) {
            ps.scale(1.15f, 1.15f, 1.15f);
            CustomHeadLayer.translateToHead(ps, model.kind == FaunaKind.ZOMBIE_VILLAGER || model.kind.rig == FaunaKind.Rig.FREE && !model.kind.piglin());
            items.renderItem(e, hat, ItemDisplayContext.HEAD, false, ps, buf, light);
        }
        ps.popPose();
    }

    private void badge(PoseStack ps, MultiBufferSource buf, int light, VillagerData data, FaunaModel<T> model) {
        if (data.getProfession() == VillagerProfession.NONE || data.getProfession() == VillagerProfession.NITWIT) return;
        extra(ps, buf, light, model.kind.id + "_badge" + Mth.clamp(data.getLevel(), 1, 5), model, -1);
    }

    private static boolean armed(FaunaModel<?> model) {
        for (String s : WEAPONS) if (model.pose.shows(s)) return true;
        return false;
    }

    private void effects(PoseStack ps, MultiBufferSource buf, int light, T e, FaunaModel<T> model, Shape s) {
        FaunaAnimator.Visual v = FaunaAnimator.of(e);
        if (e.isInvisible() || e.deathTime > 0 || v.shown == null || IrisCompat.shadowPass()) return;
        double away = Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(e);
        FaunaEffects.Clip clip = away > REACH * REACH ? null : FaunaLibrary.effect(model.kind.id, v.shown.name);
        if (clip == null) return;
        ps.pushPose();
        ps.translate(0, model.pose.shift / 16, 0);
        FaunaEffects.draw(ps, buf, clip, FaunaLooks.of(e), v.shownTime, light, Math.min(1, v.shownWeight * 1.4f), away > 24 * 24);
        ps.popPose();
    }

    private void free(PoseStack ps, MultiBufferSource buf, int light, int overlay, T e, FaunaModel<T> model, Shape s) {
        if (e.isInvisible() && !(e instanceof Illusioner)) return;
        if (s.mesh.filled[FaunaMesh.GLASS]) model.draw(ps, buf.getBuffer(RenderType.entityTranslucent(s.texture)), FaunaMesh.GLASS, light, overlay, -1);
        if (s.mesh.filled[FaunaMesh.WOOL]) {
            DyeColor dye = e instanceof Shulker x ? x.getColor() : null;
            model.draw(ps, buf.getBuffer(RenderType.entityCutoutNoCull(dye == null ? s.texture : s.wool)), FaunaMesh.WOOL, light, overlay, dye == null ? -1 : dye.getTextureDiffuseColor());
        }
        if (e instanceof Saddleable x && x.isSaddled()) {
            String name = switch (model.kind) {
                case HORSE -> "horse_saddle";
                case DONKEY, MULE -> "mule_saddle";
                case CAMEL -> "camel_saddle";
                case STRIDER -> "strider_saddle";
                default -> null;
            };
            if (name != null) extra(ps, buf, light, name, model, -1);
        }
        if (e instanceof AbstractChestedHorse x && x.hasChest()) extra(ps, buf, light, e instanceof Llama ? "llama_chest" : "mule_chest", model, -1);
        ItemStack worn = e.getBodyArmorItem();
        if (e instanceof Horse && worn.getItem() instanceof AnimalArmorItem a) extra(ps, buf, light, "horse_armor", model, a.getMaterial().is(ArmorMaterials.LEATHER) ? FastColor.ARGB32.opaque(DyedItemColor.getOrDefault(worn, STRAP)) : a.getMaterial().is(ArmorMaterials.GOLD) ? 0xFFF2C53D : a.getMaterial().is(ArmorMaterials.DIAMOND) ? 0xFF5FE0D8 : 0xFFE2E4E6);
        if (e instanceof Llama l && l.getSwag() != null) extra(ps, buf, light, "llama_carpet", model, l.getSwag().getTextureDiffuseColor());
        if (e instanceof Cat c && c.isTame()) extra(ps, buf, light, "cat_collar", model, c.getCollarColor().getTextureDiffuseColor());
        if (e instanceof IronGolem g && g.getCrackiness() != Crackiness.Level.NONE) model.draw(ps, buf.getBuffer(RenderType.entityCutoutNoCull(FaunaLibrary.texture("iron_golem_" + FaunaLooks.of(e) + "_c" + g.getCrackiness().ordinal()))), FaunaMesh.PLAIN, light, overlay, -1);
        ItemStack item = e.getMainHandItem();
        if (e instanceof EnderMan m && m.getCarriedBlock() != null) {
            ps.pushPose();
            if (model.enter(ps, "block")) {
                ps.scale(-0.5f, -0.5f, 0.5f);
                ps.translate(-0.5f, -0.5f, -0.5f);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(m.getCarriedBlock(), ps, buf, light, OverlayTexture.NO_OVERLAY);
            }
            ps.popPose();
        } else if (!item.isEmpty()) switch (model.kind) {
            case ALLAY -> carried(ps, buf, light, e, item, "rumpf", 0, 6, -4.6f, 180, ItemDisplayContext.GROUND, model);
            case FOX -> carried(ps, buf, light, e, item, "kopf", 0, 0.9f, -7.6f, 90, ItemDisplayContext.GROUND, model);
            case DOLPHIN -> carried(ps, buf, light, e, item, "kopf", 0, 1.6f, -9, 90, ItemDisplayContext.GROUND, model);
            case VILLAGER, WANDERING_TRADER -> {
                if (!model.pose.shows("flasche") || !e.isUsingItem()) carried(ps, buf, light, e, item, "brust", 0, -4.5f, -6, 180, ItemDisplayContext.GROUND, model);
            }
            case PANDA -> {
                if (!model.pose.shows("bambus")) carried(ps, buf, light, e, item, "kopf", 0, 5, -9, 180, ItemDisplayContext.GROUND, model);
            }
            default -> {}
        }
    }

    private void carried(PoseStack ps, MultiBufferSource buf, int light, T e, ItemStack stack, String bone, float x, float y, float z, float tilt, ItemDisplayContext how, FaunaModel<T> model) {
        ps.pushPose();
        if (model.enter(ps, bone)) {
            ps.translate(x / 16, y / 16, z / 16);
            ps.mulPose(Axis.XP.rotationDegrees(tilt));
            items.renderItem(e, stack, how, false, ps, buf, light);
        }
        ps.popPose();
    }

    private void extra(PoseStack ps, MultiBufferSource buf, int light, String name, FaunaModel<T> model, int tint) {
        extra(ps, buf, light, name, EXTRAS.computeIfAbsent(name, FaunaLibrary::texture), model, tint, -1);
    }

    private void held(PoseStack ps, MultiBufferSource buf, int light, T e, ItemStack stack, boolean left, FaunaModel<T> model) {
        if (stack.isEmpty()) return;
        ps.pushPose();
        if (model.enter(ps, left ? "hand_l" : "hand_r")) {
            float side = model.kind.rig == FaunaKind.Rig.HUMAN ? left ? 1 : -1 : 0;
            ps.translate(side / 16, 1.25f / 16, 0);
            ps.mulPose(Axis.XP.rotationDegrees(-90));
            ps.mulPose(Axis.YP.rotationDegrees(180));
            ps.translate(0, 0.125f, 0);
            items.renderItem(e, stack, left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left, ps, buf, light);
        }
        ps.popPose();
    }

    private void string(PoseStack ps, MultiBufferSource buf, int light, T e, FaunaModel<T> model) {
        Vector3f a = model.pose.point("bogen-1", 0, 0, -4.9f), b = model.pose.point("bogen1", 0, 0, 4.9f), mid = new Vector3f(a).lerp(b, 0.5f);
        float pull = FaunaAnimator.string(e);
        if (pull > 0) mid.lerp(model.pose.point("hand_r", 0, 1.5f, 0), pull);
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(COLLAR));
        Matrix4f base = new Matrix4f(ps.last().pose()).scale(FaunaModel.UNIT);
        for (Vector3f end : new Vector3f[] {a, b}) {
            Vector3f d = new Vector3f(mid).sub(end);
            float length = d.length();
            if (length < 0.01f) continue;
            FaunaMesh.emit(vc, new Matrix4f(base).translate(end).rotate(new org.joml.Quaternionf().rotationTo(new Vector3f(0, 1, 0), d.normalize())).scale(1, length, 1), THREAD, 0xFFD8D2C2, light, OverlayTexture.NO_OVERLAY);
        }
    }

    private void wool(PoseStack ps, MultiBufferSource buf, int light, int overlay, Sheep e, FaunaModel<T> model, Shape s, float pt) {
        boolean jeb = e.hasCustomName() && "jeb_".equals(e.getName().getString());
        if (!jeb && e.getColor() == DyeColor.WHITE) {
            model.draw(ps, buf.getBuffer(RenderType.entityCutoutNoCull(s.texture)), FaunaMesh.WOOL, light, overlay, -1);
            return;
        }
        int color = Sheep.getColor(e.getColor());
        if (jeb) {
            int n = DyeColor.values().length, k = (e.tickCount / 25 + e.getId()) % n;
            color = FastColor.ARGB32.lerp((e.tickCount % 25 + pt) / 25, Sheep.getColor(DyeColor.byId(k)), Sheep.getColor(DyeColor.byId((k + 1) % n)));
        }
        model.draw(ps, buf.getBuffer(RenderType.entityCutoutNoCull(s.wool)), FaunaMesh.WOOL, light, overlay, color);
    }

    private void dog(PoseStack ps, MultiBufferSource buf, int light, int overlay, Wolf e, FaunaModel<T> model) {
        if (e.isTame() && !e.isInvisible()) extra(ps, buf, light, "wolf_collar", COLLAR, model, e.getCollarColor().getTextureDiffuseColor(), -1);
        if (!e.hasArmor()) return;
        ItemStack stack = e.getBodyArmorItem();
        int dye = FastColor.ARGB32.opaque(DyedItemColor.getOrDefault(stack, STRAP));
        float worn = switch (Crackiness.WOLF_ARMOR.byDamage(stack)) {
            case NONE -> 1;
            case LOW -> 0.85f;
            case MEDIUM -> 0.7f;
            case HIGH -> 0.55f;
        };
        extra(ps, buf, light, "wolf_armor", ARMOR, model, dye, FastColor.ARGB32.colorFromFloat(1, worn, worn, worn));
    }

    private void extra(PoseStack ps, MultiBufferSource buf, int light, String name, ResourceLocation texture, FaunaModel<T> model, int tint, int plain) {
        FaunaMesh mesh = FaunaLibrary.mesh(name);
        if (mesh == null) return;
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(texture));
        model.draw(ps, vc, mesh, FaunaMesh.PLAIN, light, OverlayTexture.NO_OVERLAY, plain);
        model.draw(ps, vc, mesh, FaunaMesh.WOOL, light, OverlayTexture.NO_OVERLAY, tint);
    }

    private void swirl(PoseStack ps, MultiBufferSource buf, int light, ResourceLocation texture, float u, float v, FaunaModel<T> model) {
        model.draw(ps, buf.getBuffer(RenderType.energySwirl(texture, u, v)), model.pose.shape.mesh.swollen(), light, OverlayTexture.NO_OVERLAY, SWIRL);
    }
}
