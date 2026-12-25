package com.sqc.nuclearsq.lift.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.lift.LiftPlatformEntity;
import com.sqc.nuclearsq.lift.LiftRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class LiftClient {
    private LiftClient() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(LiftRegistry.PLATFORM.get(), PlatformRenderer::new);
        event.registerBlockEntityRenderer(LiftRegistry.DRIVE_BE.get(), LiftRailRenderer::new);
    }

    static final class PlatformRenderer extends EntityRenderer<LiftPlatformEntity> {
        private final BlockRenderDispatcher blocks;

        PlatformRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            blocks = ctx.getBlockRenderDispatcher();
            shadowRadius = 0;
        }

        @Override
        public void render(LiftPlatformEntity e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
            if (e.placed()) return;
            Vec3 base = e.getPosition(partial);
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            for (LiftPlatformEntity.Part p : e.parts()) {
                if (p.state().getRenderShape() == RenderShape.INVISIBLE) continue;
                m.set(base.x + p.rel().getX() + 0.5, base.y + p.rel().getY() + 0.5, base.z + p.rel().getZ() + 0.5);
                ps.pushPose();
                ps.translate(p.rel().getX(), p.rel().getY(), p.rel().getZ());
                blocks.renderSingleBlock(p.state(), ps, buffers, LevelRenderer.getLightColor(level, m), OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                ps.popPose();
            }
        }

        @Override
        public ResourceLocation getTextureLocation(LiftPlatformEntity e) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }
}
