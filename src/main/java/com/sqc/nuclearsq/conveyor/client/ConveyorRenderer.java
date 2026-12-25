package com.sqc.nuclearsq.conveyor.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.conveyor.Conveyor;
import com.sqc.nuclearsq.conveyor.ConveyorBeltBlock;
import com.sqc.nuclearsq.conveyor.ConveyorBlockEntity;
import com.sqc.nuclearsq.conveyor.ItemLiftBlock;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

public class ConveyorRenderer implements BlockEntityRenderer<ConveyorBlockEntity> {
    private static final RenderType BAND = band(""), FAST = band("_fast"), EXPRESS = band("_express");
    private static final double BAND_RANGE = 40 * 40;
    private static final float ITEM = 0.62f;
    private final ItemRenderer items;

    private static RenderType band(String tier) {
        return RenderType.entitySolid(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/conveyor_band" + tier + "_sqc.png"));
    }

    private static RenderType band(int speed) {
        return speed == 1 ? BAND : speed == 2 ? FAST : EXPRESS;
    }

    public ConveyorRenderer(BlockEntityRendererProvider.Context ctx) {
        items = ctx.getItemRenderer();
    }

    @Override
    public AABB getRenderBoundingBox(ConveyorBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(0.6);
    }

    @Override
    public void render(ConveyorBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (be.getLevel() == null || !(state.getBlock() instanceof Conveyor c)) return;
        boolean lift = c instanceof ItemLiftBlock;
        if (!state.getValue(Conveyor.POWERED) && NuclearClientConfig.cameraDistSq(be.getBlockPos()) < BAND_RANGE) {
            float shift = (float) ((be.getLevel().getGameTime() % 10 + partial) * Conveyor.PIXELS_PER_TICK * c.speed() / 16);
            VertexConsumer out = buffers.getBuffer(band(c.speed()));
            if (lift) shaft(state, pose, out, light, shift);
            else band((ConveyorBeltBlock) c, state, pose, out, light, shift, be.getModelData().get(ConveyorBlockEntity.LOOK));
        }
        for (ConveyorBlockEntity.Load l : be.loads()) load(c, state, l, lift, partial, pose, buffers, light, be);
    }

    private static void band(ConveyorBeltBlock block, BlockState state, PoseStack pose, VertexConsumer out, int light, float shift, Integer look) {
        Direction in = ConveyorBeltBlock.entry(state);
        int parts = in == state.getValue(Conveyor.FACING) ? 1 : ConveyorModel.CURVE_PARTS;
        for (int i = 0; i < parts; i++) band(block, state, in, pose, out, light, shift, 16.0 * i / parts, 16.0 * (i + 1) / parts);
        if ((look & ConveyorBlockEntity.FRONT_LONG) != 0) band(block, state, in, pose, out, light, shift, 16, 24);
        if ((look & ConveyorBlockEntity.BACK_LONG) != 0) band(block, state, in, pose, out, light, shift, -8, 0);
    }

    private static void band(ConveyorBeltBlock b, BlockState state, Direction in, PoseStack pose, VertexConsumer out, int light, float shift, double s0, double s1) {
        float v0 = shift - (float) s0 / 16, v1 = shift - (float) s1 / 16;
        quad(pose, out, light, b.path(state, in, s0, -6, 3), b.path(state, in, s0, 6, 3), b.path(state, in, s1, 6, 3), b.path(state, in, s1, -6, 3), v0, v1, 0, 1, 0);
    }

    private static void shaft(BlockState state, PoseStack pose, VertexConsumer out, int light, float shift) {
        boolean low = state.getValue(ItemLiftBlock.LOW), high = state.getValue(ItemLiftBlock.HIGH), down = state.getValue(ItemLiftBlock.DOWNWARD);
        Direction f = state.getValue(Conveyor.FACING);
        float dir = down ? 1 : -1;
        if (low) {
            float a = shift, b = shift + dir;
            quad(pose, out, light, Conveyor.flat(f, 0, -6, 3), Conveyor.flat(f, 0, 6, 3), Conveyor.flat(f, 16, 6, 3), Conveyor.flat(f, 16, -6, 3), a, b, 0, 1, 0);
        }
        if (low && high) return;
        float y0 = low ? 4 : 0, y1 = high ? 2 : 16, v0 = shift + dir * y0 / 16, v1 = shift + dir * y1 / 16;
        for (int k = -1; k < 2; k += 2) {
            double s = 14 + k * 0.05;
            quad(pose, out, light, Conveyor.flat(f, s, 6 * k, y0), Conveyor.flat(f, s, -6 * k, y0), Conveyor.flat(f, s, -6 * k, y1), Conveyor.flat(f, s, 6 * k, y1),
                    v0, v1, k * f.getStepX(), 0, k * f.getStepZ());
        }
    }

    private static void quad(PoseStack pose, VertexConsumer out, int light, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float v0, float v1, float nx, float ny, float nz) {
        PoseStack.Pose p = pose.last();
        Vec3 n = b.subtract(a).cross(c.subtract(b));
        boolean flip = n.x * nx + n.y * ny + n.z * nz < 0;
        Vec3[] q = {a, b, c, d};
        for (int k = 0; k < 4; k++) {
            int i = flip ? 3 - k : k;
            out.addVertex(p, (float) q[i].x / 16, (float) q[i].y / 16, (float) q[i].z / 16).setColor(-1).setUv(i == 0 || i == 3 ? 0 : 1, i < 2 ? v0 : v1)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        }
    }

    private void load(Conveyor c, BlockState state, ConveyorBlockEntity.Load l, boolean lift, float partial, PoseStack pose, MultiBufferSource buffers, int light, ConveyorBlockEntity be) {
        double s = Mth.lerp(partial, l.last, l.p) * Conveyor.PIXELS_PER_TICK;
        Vec3 at = c.path(state, l.move, s, 0, 3.05), to = c.path(state, l.move, s + 0.4, 0, 3.05).subtract(at);
        boolean upright = to.y * to.y > 0.7 * to.lengthSqr();
        if (upright) to = Vec3.atLowerCornerOf(state.getValue(Conveyor.FACING).getNormal());
        pose.pushPose();
        pose.translate(at.x / 16, at.y / 16, at.z / 16);
        if (lift && (!state.getValue(ItemLiftBlock.LOW) || at.y > 3.2)) {
            pose.pushPose();
            pose.translate(-0.5, -0.8 / 16, -0.5);
            Minecraft mc = Minecraft.getInstance();
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.solid()), null, mc.getModelManager().getModel(ConveyorClient.SHELF),
                    1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.solid());
            pose.popPose();
        }
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(to.x, to.z)));
        pose.mulPose(Axis.XP.rotation((float) -Math.asin(to.y / to.length())));
        BakedModel model = items.getModel(l.stack, be.getLevel(), null, 0);
        if (model.isGui3d()) pose.translate(0, ITEM * 0.4, 0);
        else {
            pose.translate(0, ITEM / 32, 0);
            pose.mulPose(Axis.XP.rotationDegrees(90));
        }
        float k = model.isGui3d() ? ITEM * 1.6f : ITEM;
        pose.scale(k, k, k);
        items.render(l.stack, ItemDisplayContext.FIXED, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
        pose.popPose();
    }
}
