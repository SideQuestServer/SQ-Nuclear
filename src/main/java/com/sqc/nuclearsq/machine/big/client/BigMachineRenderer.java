package com.sqc.nuclearsq.machine.big.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RodShaft;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.reactor.ReactorProps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public class BigMachineRenderer extends GeoBlockRenderer<BigMachineBlockEntity> {
    private static final Direction[] FACING = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final float RACK_GLOW_CLIP = 0.305f;
    private static final double QUARRY_OUTLINE_REACH = 2;

    public BigMachineRenderer(BlockEntityRendererProvider.Context context) {
        super(new BigMachineGeoModel());
        addRenderLayer(new BigMachineGlowLayer(this));
    }

    @Override
    public void renderCube(PoseStack poseStack, software.bernie.geckolib.cache.object.GeoCube cube, VertexConsumer buffer, int packedLight,
                           int packedOverlay, int colour) {
        cube = GlowCubes.map(cube);
        if (cube == null || glassUv && GlowCubes.pass != null) return;
        if (glassUv) {
            net.minecraft.world.phys.Vec3 s = cube.size();
            glassAxis = s.x() <= s.y() && s.x() <= s.z() ? Direction.Axis.X : s.y() <= s.z() ? Direction.Axis.Y : Direction.Axis.Z;
        }
        super.renderCube(poseStack, cube, faceLit != null && packedLight != net.minecraft.client.renderer.LightTexture.FULL_BRIGHT
                ? faceLit.to(buffer) : buffer, packedLight, packedOverlay, colour);
    }

    private static final int BANDS_RED = 0xFFC23A34;

    private static int bandColor(BigMachineBlockEntity be) {
        return be.bands() < 0 ? BANDS_RED : 0xFF000000 | net.minecraft.world.item.DyeColor.byId(be.bands()).getTextureDiffuseColor();
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, software.bernie.geckolib.cache.object.GeoBone bone, VertexConsumer buffer, int packedLight,
                                  int packedOverlay, int colour) {
        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, animatable != null && animatable.machine() == BigMachine.VENT_STACK && bone.getName().equals("bands")
                ? net.minecraft.util.FastColor.ARGB32.multiply(colour, bandColor(animatable)) : colour);
    }

    private FaceLitBuffer faceLit;
    private static int previewColor;

    public static boolean previewing() {
        return previewColor != 0;
    }

    public void renderPreview(BigMachineBlockEntity be, PoseStack poseStack, MultiBufferSource bufferSource, int color) {
        int rot = be.formedRot();
        if (rot < 0) return;
        BigMachine m = be.machine();
        BlockPos pos = be.getBlockPos(), anchor = m.structure.world(pos, rot, m.ax, m.ay, m.az);
        previewColor = color;
        poseStack.pushPose();
        try {
            poseStack.translate(anchor.getX() - pos.getX(), anchor.getY() - pos.getY(), anchor.getZ() - pos.getZ());
            super.render(be, 0f, poseStack, bufferSource, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        } finally {
            previewColor = 0;
            poseStack.popPose();
        }
    }

    @Override
    public software.bernie.geckolib.util.Color getRenderColor(BigMachineBlockEntity be, float partialTick, int packedLight) {
        return previewColor != 0 ? new software.bernie.geckolib.util.Color(previewColor) : super.getRenderColor(be, partialTick, packedLight);
    }

    @Override
    public void render(BigMachineBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (com.sqc.nuclearsq.client.PerfProbe.hide) return;
        long t0 = com.sqc.nuclearsq.client.PerfProbe.start();
        try {
            renderMachine(be, partialTick, poseStack, RtxBatchBufferSource.wrap(bufferSource), packedLight, packedOverlay);
        } finally {
            com.sqc.nuclearsq.client.PerfProbe.time(be.machine(), t0);
            com.sqc.nuclearsq.client.PerfProbe.end(t0);
        }
    }

    private static final java.util.Set<BigMachineBlockEntity> HULL_CASTERS = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public static void addHullCasters(java.util.List<net.minecraft.world.level.block.entity.BlockEntity> list) {
        for (BigMachineBlockEntity be : HULL_CASTERS)
            if (!be.isRemoved() && be.getLevel() == Minecraft.getInstance().level && !list.contains(be)) list.add(be);
    }

    private static final double DYNAMIC_MAX_DIST = 224;
    private static final java.util.Map<BigMachineBlockEntity, long[]> LIGHT = new java.util.WeakHashMap<>();

    private static int light(BigMachineBlockEntity be) {
        long t = be.getLevel().getGameTime();
        long[] c = LIGHT.get(be);
        if (c == null || t - c[0] >= 10 || t < c[0]) LIGHT.put(be, c = new long[] {t, ChunkMachines.machineLight(be)});
        return (int) c[1];
    }
    private static final double CLAMP_JAW_DIST = 48;

    private void renderMachine(BigMachineBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        final boolean hullPart = be.machine() == BigMachine.CONTAINMENT || be.containmentOnTop() != null;
        if (com.sqc.nuclearsq.NuclearClientConfig.noShadow() && !hullPart) return;
        int rot = be.formedRot();
        if (rot < 0 || be.getLevel() == null) return;
        long tp = com.sqc.nuclearsq.client.PerfProbe.start();
        final boolean sub = be.substation() != null;
        final boolean caster = hullPart && com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass();
        if (hullPart && !caster) HULL_CASTERS.add(be);
        final AABB box = getRenderBoundingBox(be);
        final boolean inView = sub || caster || com.sqc.nuclearsq.client.OcclusionCull.inFrustum(box);
        final boolean vis = sub || caster || (!inView && be.occVal) || com.sqc.nuclearsq.client.OcclusionCull.visible(be.getLevel(), be.getBlockPos(), box);
        if (!sub && !caster) {
            long gt = be.getLevel().getGameTime();
            if (be.occTick != gt || be.occVal != vis) {
                be.occTick = gt;
                be.occVal = vis;
                ChunkMachines.occluded(be, !vis);
            }
        }
        if (vis && inView && FarPanels.far(be.getBlockPos()) && (be.machine() == BigMachine.CONTAINMENT || !com.sqc.nuclearsq.client.ContainmentCull.hidden(be)))
            FarPanels.machine(be.machine().id, be.getLevel(), be.getBlockPos(), rot, poseStack, BigMachineGlowLayer.glowFrame(be) >= 0, light(be));
        if (be.machine() == BigMachine.ORE_WASHER && vis && inView && !com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass() && !com.sqc.nuclearsq.client.ContainmentCull.hidden(be))
            OreWasherContents.render(be, rot, partialTick, poseStack, bufferSource, light(be));
        if (be.pen() != null && vis && inView && !com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass() && !com.sqc.nuclearsq.client.ContainmentCull.hidden(be))
            AnimalPenContents.render(be, rot, poseStack, bufferSource, light(be));
        if (be.machine() == BigMachine.SAWMILL && be.isRunning() && vis && inView && !com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass() && !com.sqc.nuclearsq.client.ContainmentCull.hidden(be))
            SawmillContents.render(be, rot, partialTick, poseStack, bufferSource, light(be));
        if (ChunkMachines.idle(be)) {
            if (com.sqc.nuclearsq.client.PerfProbe.on) {
                com.sqc.nuclearsq.client.PerfProbe.chunkedIdle++;
                com.sqc.nuclearsq.client.PerfProbe.pre(tp);
            }
            return;
        }
        if (be.machine() == BigMachine.CONTAINMENT) com.sqc.nuclearsq.client.ContainmentCull.register(be, getRenderBoundingBox(be));
        else if (com.sqc.nuclearsq.client.ContainmentCull.hidden(be)) {
            if (com.sqc.nuclearsq.client.PerfProbe.on) com.sqc.nuclearsq.client.PerfProbe.hullCulled++;
            return;
        }
        if (!(vis && inView)) {
            if (com.sqc.nuclearsq.client.PerfProbe.on) {
                com.sqc.nuclearsq.client.PerfProbe.viewCulled++;
                com.sqc.nuclearsq.client.PerfProbe.pre(tp);
            }
            return;
        }
        if (com.sqc.nuclearsq.client.PerfProbe.on) {
            com.sqc.nuclearsq.client.PerfProbe.drawn++;
            com.sqc.nuclearsq.client.PerfProbe.pre(tp);
        }
        com.sqc.nuclearsq.client.PerfProbe.noteDrawn(be, ChunkMachines.why(be));
        BigMachine m = be.machine();
        BlockPos pos = be.getBlockPos(), anchor = m.structure.world(pos, rot, m.ax, m.ay, m.az);
        int light = light(be);
        if ((m == BigMachine.CONTAINMENT || m == BigMachine.CONTROL_ROD_DRIVE) && !com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass()) {
            faceLit = new FaceLitBuffer(be.getLevel(), net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        }
        innerHidden = m.isGreenhouse() && getRenderBoundingBox(be).distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > com.sqc.nuclearsq.NuclearClientConfig.detailSq(INNER_DIST);
        try {
            renderModel(be, rot, partialTick, poseStack, bufferSource, light, packedOverlay, pos, anchor);
        } finally {
            faceLit = null;
            innerHidden = false;
        }
        if (m == BigMachine.PARTICLE_ASSEMBLER) {
            renderParticleHalos(be, partialTick, poseStack, bufferSource);
            renderParticleResult(be, partialTick, poseStack, bufferSource, light, packedOverlay);
        }
        if (m.productSpot() != null && !be.shown().isEmpty()) {
            if (m == BigMachine.CNC_MILL || m == BigMachine.SOLDER_MACHINE) renderWorkpieces(be, rot, anchor.subtract(pos), poseStack, bufferSource, light, packedOverlay);
            else renderProduct(be, rot, anchor.subtract(pos), poseStack, bufferSource, light, packedOverlay);
        }
        if (be.exo() != null && !be.exo().piece().getItem(0).isEmpty()) renderExoPiece(be, rot, anchor.subtract(pos), poseStack, bufferSource, light, packedOverlay);
        if (be.bays() != null) com.sqc.nuclearsq.charging.client.ChargingLights.render(be, rot, anchor.subtract(pos), poseStack, bufferSource, light, packedOverlay);
        if (m.hasGlass() && !com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass()) renderGlass(be, partialTick, poseStack, bufferSource, light, packedOverlay, pos, anchor);
        if (m == BigMachine.CONTROL_DESK && com.sqc.nuclearsq.NuclearClientConfig.cameraDistSq(pos) <= com.sqc.nuclearsq.NuclearClientConfig.detailSq(com.sqc.nuclearsq.client.PanelCull.MAX_DIST)) com.sqc.nuclearsq.data.client.DeskScreens.render(be, rot, partialTick, poseStack, bufferSource);
        if (m == BigMachine.RBMK_ASSEMBLY_PLANT || m == BigMachine.RBMK_DISASSEMBLY_PLANT) RbmkRender.plantRod(be, rot, partialTick, poseStack, bufferSource, light);
        if ((m.isRbmk() || m.isRbmkPool() || m.isRbmkModule()) && com.sqc.nuclearsq.NuclearClientConfig.cameraDistSq(pos) <= com.sqc.nuclearsq.NuclearClientConfig.detailSq(com.sqc.nuclearsq.client.PanelCull.MAX_DIST) * 4)
            RbmkRender.render(be, rot, poseStack, bufferSource, light, be.getLevel().getGameTime());
        if (be.substation() != null) com.sqc.nuclearsq.transport.client.GridWireRenderer.renderLinks(be.getLevel(), be.substation(), pos, poseStack, bufferSource);
        if (be.quarry() != null) renderQuarry(be, partialTick, poseStack, bufferSource);
        int frames = renderClampFrames(be, poseStack, bufferSource, light, packedOverlay);
        for (RodShaft s : be.shafts()) {
            renderRod(be, s, partialTick, poseStack, bufferSource, light, packedOverlay);
            renderClamp(be, s, partialTick, poseStack, bufferSource, light, packedOverlay, frames);
        }
    }

    public void renderOffscreen(BigMachineBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, boolean statics, boolean dynamics) {
        int rot = be.formedRot();
        if (rot < 0 || be.getLevel() == null) return;
        int light = light(be);
        if (statics) renderOffscreenStatic(be, rot, partialTick, poseStack, bufferSource, light);
        if (dynamics) renderRbmk(be, rot, partialTick, poseStack, bufferSource, light);
    }

    private void renderOffscreenStatic(BigMachineBlockEntity be, int rot, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int light) {
        BigMachine m = be.machine();
        BlockPos pos = be.getBlockPos(), anchor = m.structure.world(pos, rot, m.ax, m.ay, m.az);
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        if (BakedMachines.eligible(be) && BakedMachines.active()) {
            var geo = getGeoModel();
            BakedMachines.Dyn d = BakedMachines.dyn(be.machine(), geo.getBakedModel(geo.getModelResource(be, this)), geo.getAnimationResource(be));
            BakedMachines.Painter painter = (pose, buffers) -> {
                pose.translate(anchor.getX() - pos.getX(), anchor.getY() - pos.getY(), anchor.getZ() - pos.getZ());
                d.hideDynamic();
                try {
                    super.render(be, 0f, pose, buffers, light, overlay);
                } finally {
                    d.reset();
                }
            };
            BakedMachines.offscreen = true;
            boolean drawn;
            try {
                drawn = BakedMachines.draw(be.getLevel(), pos, rot, be.machine(), poseStack, bufferSource, light, null, painter, false, be.bands() + 1L << 48);
            } finally {
                BakedMachines.offscreen = false;
            }
            if (drawn) {
                renderRods(be, partialTick, poseStack, bufferSource, light, overlay);
                return;
            }
        }
        poseStack.pushPose();
        poseStack.translate(anchor.getX() - pos.getX(), anchor.getY() - pos.getY(), anchor.getZ() - pos.getZ());
        super.render(be, partialTick, poseStack, bufferSource, light, overlay);
        poseStack.popPose();
        renderRods(be, partialTick, poseStack, bufferSource, light, overlay);
    }

    private static void renderRbmk(BigMachineBlockEntity be, int rot, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int light) {
        BigMachine m = be.machine();
        if (m == BigMachine.RBMK_ASSEMBLY_PLANT || m == BigMachine.RBMK_DISASSEMBLY_PLANT) RbmkRender.plantRod(be, rot, partialTick, poseStack, bufferSource, light);
        if (m.isRbmk() || m.isRbmkPool() || m.isRbmkModule()) RbmkRender.render(be, rot, poseStack, bufferSource, light, be.getLevel().getGameTime());
    }

    private void renderRods(BigMachineBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay) {
        int frames = renderClampFrames(be, poseStack, bufferSource, light, overlay);
        for (RodShaft s : be.shafts()) {
            renderRod(be, s, partialTick, poseStack, bufferSource, light, overlay);
            renderClamp(be, s, partialTick, poseStack, bufferSource, light, overlay, frames);
        }
    }

    private void renderModel(BigMachineBlockEntity be, int rot, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                             int light, int packedOverlay, BlockPos pos, BlockPos anchor) {
        if (HullCache.handles(be) && BakedMachines.active()) {
            var geo = getGeoModel();
            BakedMachines.Dyn hd = BakedMachines.dyn(be.machine(), geo.getBakedModel(geo.getModelResource(be, this)), geo.getAnimationResource(be));
            if (hd != null) {
                int hf = BigMachineGlowLayer.glowFrame(be);
                RenderType hullGlow = hf < 0 || !BigMachineGlowLayer.inRange(be) ? null : BigMachineGlowLayer.type(be.machine(), hf);
                BakedMachines.Painter hullPainter = (pose, buffers) -> {
                    pose.translate(anchor.getX() - pos.getX(), anchor.getY() - pos.getY(), anchor.getZ() - pos.getZ());
                    hd.hideDynamic();
                    FaceLitBuffer prev = faceLit;
                    faceLit = new FaceLitBuffer(be.getLevel(), net.minecraft.world.phys.Vec3.atLowerCornerOf(pos));
                    try {
                        super.render(be, partialTick, pose, buffers, light, packedOverlay);
                    } finally {
                        faceLit = prev;
                        hd.reset();
                    }
                };
                if (HullCache.draw(be, rot, poseStack, bufferSource, hullGlow, hullPainter)) {
                    renderDynamic(hd, be, partialTick, poseStack, bufferSource, light, packedOverlay, pos, anchor, hullGlow);
                    return;
                }
            }
        }
        BakedMachines.Dyn dyn = null;
        if (BakedMachines.eligible(be) && BakedMachines.active()) {
            var geo = getGeoModel();
            dyn = BakedMachines.dyn(be.machine(), geo.getBakedModel(geo.getModelResource(be, this)), geo.getAnimationResource(be));
        }
        final BakedMachines.Dyn d = dyn;
        int gf = d == null ? -1 : BigMachineGlowLayer.glowFrame(be);
        RenderType glow = gf < 0 || !BigMachineGlowLayer.inRange(be) ? null : BigMachineGlowLayer.type(be.machine(), gf);
        BakedMachines.Painter painter = d == null ? null : (pose, buffers) -> {
            pose.translate(anchor.getX() - pos.getX(), anchor.getY() - pos.getY(), anchor.getZ() - pos.getZ());
            d.hideDynamic();
            try {
                super.render(be, partialTick, pose, buffers, light, packedOverlay);
            } finally {
                d.reset();
            }
        };
        boolean inChunk = d != null && ChunkMachines.update(be, getGeoModel().getTextureResource(be, this), d.any(), painter);
        if (inChunk) {
            if (com.sqc.nuclearsq.client.PerfProbe.on) com.sqc.nuclearsq.client.PerfProbe.chunked++;
            if (com.sqc.nuclearsq.NuclearClientConfig.cameraDistSq(pos) > com.sqc.nuclearsq.NuclearClientConfig.detailSq(DYNAMIC_MAX_DIST)) return;
            if (glow != null) BakedMachines.draw(be.getLevel(), pos, rot, be.machine(), poseStack, bufferSource, light, glow, painter, true);
            renderDynamic(d, be, partialTick, poseStack, bufferSource, light, packedOverlay, pos, anchor, glow);
            return;
        }
        boolean baked;
        BakedMachines.inset = d != null && ChunkMachines.pending(be)
                ? Math.min(0.03f, 0.003f + 0.0002f * (float) Math.sqrt(com.sqc.nuclearsq.NuclearClientConfig.cameraDistSq(pos))) : 0f;
        try {
            long var = (innerHidden ? 1L : 0L) | be.bands() + 1L << 48;
            if (be.machine().isGreenhouse()) {
                if (com.sqc.nuclearsq.machine.big.GreenhouseJoin.openSide(be.getLevel(), be, false)) var |= 1L << 40;
                if (com.sqc.nuclearsq.machine.big.GreenhouseJoin.openSide(be.getLevel(), be, true)) var |= 1L << 41;
            }
            if (be.pen() != null && be.pen().kind() == com.sqc.nuclearsq.machine.big.AnimalPen.Kind.CHICKEN) var |= 1L << 40;
            baked = d != null && BakedMachines.draw(be.getLevel(), pos, rot, be.machine(), poseStack, bufferSource, light, glow, painter, false, var);
        } finally {
            BakedMachines.inset = 0f;
        }
        if (baked) {
            renderDynamic(d, be, partialTick, poseStack, bufferSource, light, packedOverlay, pos, anchor, glow);
            return;
        }
        poseStack.pushPose();
        poseStack.translate(anchor.getX() - pos.getX(), anchor.getY() - pos.getY(), anchor.getZ() - pos.getZ());
        super.render(be, partialTick, poseStack, bufferSource, light, packedOverlay);
        poseStack.popPose();
    }

    private void renderDynamic(BakedMachines.Dyn d, BigMachineBlockEntity be, float partialTick, PoseStack poseStack,
                               MultiBufferSource bufferSource, int light, int packedOverlay, BlockPos pos, BlockPos anchor, RenderType glow) {
        if (!d.any()) return;
        boolean idleCrafter = be.machine().isAutocrafter() && !be.isRunning() && be.getLevel() != null;
        boolean still = !idleCrafter && settled(be);
        long desk = be.machine().isRbmkModule() ? RbmkDeskBones.variant(be) : 0L;
        if (idleCrafter || still || desk != 0L || (be.rack() != null && be.rack().codes() != null)) {
            long var = idleCrafter ? 2L : still ? (be.blocked() ? 3L : 2L) | (be.shown().isEmpty() ? 0L : 4L) : desk != 0L ? desk : rackVariant(be);
            BakedMachines.Painter dynPainter = (pose, buffers) -> {
                pose.translate(anchor.getX() - pos.getX(), anchor.getY() - pos.getY(), anchor.getZ() - pos.getZ());
                d.showOnlyDynamic();
                try {
                    if (getGeoModel() instanceof BigMachineGeoModel code) code.applyCode(be, 0f);
                    super.render(be, 0f, pose, buffers, light, packedOverlay);
                } finally {
                    d.reset();
                }
            };
            long t0 = com.sqc.nuclearsq.client.PerfProbe.start();
            boolean drawn = BakedMachines.draw(be.getLevel(), pos, be.formedRot(), be.machine(), poseStack, bufferSource, light, glow, dynPainter, false, var);
            if (drawn) {
                if (com.sqc.nuclearsq.client.PerfProbe.on) com.sqc.nuclearsq.client.PerfProbe.dynamic(be.machine(), System.nanoTime() - t0);
                return;
            }
        }
        poseStack.pushPose();
        poseStack.translate(anchor.getX() - pos.getX(), anchor.getY() - pos.getY(), anchor.getZ() - pos.getZ());
        d.showOnlyDynamic();
        long t0 = com.sqc.nuclearsq.client.PerfProbe.start();
        try {
            if (getGeoModel() instanceof BigMachineGeoModel code) code.applyCode(be, partialTick);
            super.render(be, partialTick, poseStack, bufferSource, light, packedOverlay);
        } finally {
            if (com.sqc.nuclearsq.client.PerfProbe.on) com.sqc.nuclearsq.client.PerfProbe.dynamic(be.machine(), System.nanoTime() - t0);
            d.reset();
            poseStack.popPose();
        }
    }

    private static final java.util.Map<BigMachineBlockEntity, long[]> STATE = new java.util.WeakHashMap<>();

    private static boolean settled(BigMachineBlockEntity be) {
        BigMachine m = be.machine();
        if (be.getLevel() == null || be.rack() != null || m.isAutocrafter() || m.isRbmkModule() || m.isRodPlant() || m.isWalkIn()
                || m == BigMachine.CONTAINMENT || m == BigMachine.PARTICLE_ASSEMBLER || m == BigMachine.SOLAR_FIELD
                || m == BigMachine.RBMK_ASSEMBLY_PLANT || m == BigMachine.RBMK_DISASSEMBLY_PLANT || m == BigMachine.CONTROL_ROD_DRIVE) return false;
        long t = be.getLevel().getGameTime(), s = be.isRunning() ? 2 : be.blocked() ? 1 : 0;
        long[] c = STATE.get(be);
        if (c == null || c[0] != s || t < c[1]) {
            STATE.put(be, new long[] {s, t});
            return false;
        }
        return s != 2 && t - c[1] >= 20;
    }

    private static long rackVariant(BigMachineBlockEntity be) {
        int[] codes = be.rack().codes();
        boolean on = be.isRunning();
        long t = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        long h = on ? 0x9E3779B97F4A7C15L : 0x1234567L;
        for (int k = 0; k < codes.length; k++) {
            h = (h ^ codes[k]) * 0x100000001B3L;
            if (on && com.sqc.nuclearsq.storage.ServerRack.busy(codes[k])) h = (h ^ (((t + k) & 2) + 1)) * 0x100000001B3L;
        }
        return h == 0 ? 1 : h;
    }

    private static final RenderType HALO = RenderType.entityTranslucentEmissive(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.sqc.nuclearsq.NuclearSQ.MODID, "textures/block/particle_assembler_halo.png"));

    private void renderParticleHalos(BigMachineBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        var p = com.sqc.nuclearsq.machine.big.ParticleAssemblerFx.pose(be, partialTick);
        if (p.flash() < 0.02f) return;
        var mid = com.sqc.nuclearsq.machine.big.ParticleAssemblerFx.center(be);
        BlockPos pos = be.getBlockPos();
        VertexConsumer vc = buffers.getBuffer(HALO);
        halo(pose, vc, mid.x - pos.getX(), mid.y - pos.getY(), mid.z - pos.getZ(), 0.55f * p.flash(), 0x9C8AF8, 1f);
    }

    private static void halo(PoseStack pose, VertexConsumer vc, double x, double y, double z, float r, int rgb, float alpha) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        PoseStack.Pose last = pose.last();
        int cr = rgb >> 16 & 255, cg = rgb >> 8 & 255, cb = rgb & 255, ca = Math.round(alpha * 255);
        float[][] corners = {{-r, -r, 0, 1}, {r, -r, 1, 1}, {r, r, 1, 0}, {-r, r, 0, 0}};
        for (float[] k : corners) {
            vc.addVertex(last, k[0], k[1], 0f).setColor(cr, cg, cb, ca).setUv(k[2], k[3])
                    .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                    .setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(last, 0f, 1f, 0f);
        }
        pose.popPose();
    }

    private static final net.minecraft.resources.ResourceLocation VANILLA_GLASS = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/block/glass.png");

    private static final java.util.Map<BigMachine, RenderType[]> GLASS = new java.util.EnumMap<>(BigMachine.class);

    private static RenderType glassType(BigMachine m, boolean shader) {
        if (m.isGreenhouse()) return RenderType.entityCutoutNoCull(glassTiles());
        RenderType[] t = GLASS.computeIfAbsent(m, k -> {
            net.minecraft.resources.ResourceLocation tex = k.isGreenhouse() ? VANILLA_GLASS
                    : net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.sqc.nuclearsq.NuclearSQ.MODID, "textures/block/" + k.id + ".png");
            return new RenderType[] {RenderType.create("nuclearsq_glass_" + k.id, com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY,
                    com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1536, true, true,
                    RenderType.CompositeState.builder()
                            .setShaderState(net.minecraft.client.renderer.RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                            .setTextureState(new net.minecraft.client.renderer.RenderStateShard.TextureStateShard(tex, false, false))
                            .setTransparencyState(net.minecraft.client.renderer.RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setCullState(net.minecraft.client.renderer.RenderStateShard.NO_CULL)
                            .setLightmapState(net.minecraft.client.renderer.RenderStateShard.LIGHTMAP)
                            .setOverlayState(net.minecraft.client.renderer.RenderStateShard.OVERLAY)
                            .setWriteMaskState(net.minecraft.client.renderer.RenderStateShard.COLOR_WRITE)
                            .createCompositeState(false)),
                    RenderType.entityTranslucent(tex)};
        });
        return t[shader ? 1 : 0];
    }

    private static net.minecraft.resources.ResourceLocation glassTiles;
    private static int glassTile = 1;

    private static net.minecraft.resources.ResourceLocation glassTiles() {
        if (glassTiles != null) return glassTiles;
        glassTiles = VANILLA_GLASS;
        int n = 4;
        try (java.io.InputStream in = Minecraft.getInstance().getResourceManager().open(VANILLA_GLASS);
             com.mojang.blaze3d.platform.NativeImage src = com.mojang.blaze3d.platform.NativeImage.read(in)) {
            int w = src.getWidth(), h = src.getHeight();
            com.mojang.blaze3d.platform.NativeImage img = new com.mojang.blaze3d.platform.NativeImage(w * n, h * n, true);
            for (int x = 0; x < w * n; x++) for (int y = 0; y < h * n; y++) {
                int sx = x % w, sy = y % h;
                img.setPixelRGBA(x, y, sx == 0 || sy == 0 || sx == w - 1 || sy == h - 1 ? 0 : src.getPixelRGBA(sx, sy));
            }
            net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.sqc.nuclearsq.NuclearSQ.MODID, "greenhouse_glass_tiles");
            Minecraft.getInstance().getTextureManager().register(id, new net.minecraft.client.renderer.texture.DynamicTexture(img));
            glassTiles = id;
            glassTile = n;
        } catch (java.io.IOException | RuntimeException e) {
            glassTile = 1;
        }
        return glassTiles;
    }

    private static final double INNER_DIST = 32;
    private boolean innerHidden;
    private boolean glassPass;
    private boolean glassUv;
    private Direction.Axis glassAxis = Direction.Axis.Y;

    @Override
    public void createVerticesOfQuad(software.bernie.geckolib.cache.object.GeoQuad quad, org.joml.Matrix4f pose, org.joml.Vector3f normal,
                                     VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
        if (!glassUv) {
            super.createVerticesOfQuad(quad, pose, normal, buffer, packedLight, packedOverlay, colour);
            return;
        }
        if (quad.direction().getAxis() != glassAxis || quad.direction().getAxisDirection() != Direction.AxisDirection.POSITIVE) return;
        Direction.Axis ax = quad.direction().getAxis();
        glassTiles();
        int t = glassTile;
        float u0 = Float.MAX_VALUE, u1 = -Float.MAX_VALUE, v0 = Float.MAX_VALUE, v1 = -Float.MAX_VALUE, d = 0;
        for (software.bernie.geckolib.cache.object.GeoVertex g : quad.vertices()) {
            org.joml.Vector3f p = g.position();
            float u = ax == Direction.Axis.X ? p.z() : p.x(), v = ax == Direction.Axis.Y ? p.z() : -p.y();
            u0 = Math.min(u0, u);
            u1 = Math.max(u1, u);
            v0 = Math.min(v0, v);
            v1 = Math.max(v1, v);
            d = ax == Direction.Axis.X ? p.x() : ax == Direction.Axis.Y ? p.y() : p.z();
        }
        for (int i = net.minecraft.util.Mth.floor(u0 / t); i * t < u1; i++) {
            for (int j = net.minecraft.util.Mth.floor(v0 / t); j * t < v1; j++) {
                float a0 = Math.max(u0, i * t), a1 = Math.min(u1, (i + 1) * t), b0 = Math.max(v0, j * t), b1 = Math.min(v1, (j + 1) * t);
                if (a1 - a0 < 1e-4f || b1 - b0 < 1e-4f) continue;
                software.bernie.geckolib.cache.object.GeoVertex[] out = {glassVertex(ax, d, a0, b0, i, j, t), glassVertex(ax, d, a1, b0, i, j, t),
                        glassVertex(ax, d, a1, b1, i, j, t), glassVertex(ax, d, a0, b1, i, j, t)};
                super.createVerticesOfQuad(new software.bernie.geckolib.cache.object.GeoQuad(out, quad.normal(), quad.direction()), pose, normal, buffer,
                        packedLight, packedOverlay, colour);
            }
        }
    }

    private static software.bernie.geckolib.cache.object.GeoVertex glassVertex(Direction.Axis ax, float d, float u, float v, int i, int j, int t) {
        org.joml.Vector3f p = switch (ax) {
            case X -> new org.joml.Vector3f(d, -v, u);
            case Y -> new org.joml.Vector3f(u, d, v);
            case Z -> new org.joml.Vector3f(u, -v, d);
        };
        return new software.bernie.geckolib.cache.object.GeoVertex(p, (u - i * t) / t, (v - j * t) / t);
    }

    private void renderGlass(BigMachineBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                             int light, int packedOverlay, BlockPos pos, BlockPos anchor) {
        BigMachine m = be.machine();
        if (BakedMachines.eligible(be) && BakedMachines.active()) {
            var geo = getGeoModel();
            BakedMachines.Dyn d = BakedMachines.dyn(m, geo.getBakedModel(geo.getModelResource(be, this)), geo.getAnimationResource(be));
            if (d != null && !d.dynGlass) {
                long var = 1L << 62;
                if (m.isGreenhouse()) {
                    if (com.sqc.nuclearsq.machine.big.GreenhouseJoin.openSide(be.getLevel(), be, false)) var |= 1;
                    if (com.sqc.nuclearsq.machine.big.GreenhouseJoin.openSide(be.getLevel(), be, true)) var |= 2;
                }
                boolean drawn;
                BakedMachines.raw = true;
                try {
                    drawn = BakedMachines.draw(be.getLevel(), pos, be.formedRot(), m, poseStack, bufferSource, light, null,
                            (pose, buffers) -> paintGlass(be, 0f, pose, buffers, light, packedOverlay, pos, anchor), false, var);
                } finally {
                    BakedMachines.raw = false;
                }
                if (drawn) return;
            }
        }
        poseStack.pushPose();
        try {
            paintGlass(be, partialTick, poseStack, bufferSource, light, packedOverlay, pos, anchor);
        } finally {
            poseStack.popPose();
        }
    }

    private void paintGlass(BigMachineBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                            int light, int packedOverlay, BlockPos pos, BlockPos anchor) {
        poseStack.translate(anchor.getX() - pos.getX(), anchor.getY() - pos.getY(), anchor.getZ() - pos.getZ());
        glassPass = true;
        glassUv = be.machine().isGreenhouse();
        try {
            super.render(be, partialTick, poseStack, bufferSource, light, packedOverlay);
        } finally {
            glassPass = false;
            glassUv = false;
        }
    }

    @Override
    public void renderRecursively(PoseStack poseStack, BigMachineBlockEntity be, software.bernie.geckolib.cache.object.GeoBone bone, RenderType renderType,
                                  MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight,
                                  int packedOverlay, int colour) {
        if (be.machine().hasGlass() && bone.getParent() != null && glassPass != bone.getName().startsWith("glass")) return;
        if (be.machine().isGreenhouse() && (joinHidden(be, bone.getName()) || innerHidden && ("lamps".equals(bone.getName()) || "irrigation".equals(bone.getName())))) return;
        if (be.pen() != null && bone.getName().equals(be.pen().kind() == com.sqc.nuclearsq.machine.big.AnimalPen.Kind.CHICKEN ? "trough" : "feeder")) return;
        if (!be.shown().isEmpty() && placeholder(be.machine(), bone.getName())) return;
        super.renderRecursively(poseStack, be, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
    }

    private static boolean joinHidden(BigMachineBlockEntity be, String name) {
        return switch (name) {
            case "glass_wall_w", "wall_w" -> com.sqc.nuclearsq.machine.big.GreenhouseJoin.openSide(be.getLevel(), be, false);
            case "glass_wall_e", "wall_e" -> com.sqc.nuclearsq.machine.big.GreenhouseJoin.openSide(be.getLevel(), be, true);
            case "join_w" -> !com.sqc.nuclearsq.machine.big.GreenhouseJoin.openSide(be.getLevel(), be, false);
            case "join_e" -> !com.sqc.nuclearsq.machine.big.GreenhouseJoin.openSide(be.getLevel(), be, true);
            default -> false;
        };
    }

    private void renderExoPiece(BigMachineBlockEntity be, int rot, BlockPos off, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(off.getX() + 0.5, off.getY(), off.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
        pose.translate(0.5, 1.05, 0.5);
        pose.scale(0.85f, 0.85f, 0.85f);
        Minecraft.getInstance().getItemRenderer().renderStatic(be.exo().piece().getItem(0), net.minecraft.world.item.ItemDisplayContext.FIXED,
                light, overlay, pose, buffers, be.getLevel(), 0);
        pose.popPose();
    }

    private static boolean placeholder(BigMachine m, String name) {
        return switch (m) {
            case CNC_MILL -> name.equals("workpiece");
            case SOLDER_MACHINE -> name.equals("board_0") || name.equals("board_1") || name.equals("board_2");
            default -> false;
        };
    }

    private void renderWorkpieces(BigMachineBlockEntity be, int rot, BlockPos off, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float[] spot = be.machine().productSpot();
        boolean cnc = be.machine() == BigMachine.CNC_MILL;
        var mover = be.isRunning() ? getGeoModel().getAnimationProcessor().getBone(cnc ? "table" : "boards") : null;
        float dx = mover == null ? 0f : -mover.getPosX(), dy = mover == null ? 0f : mover.getPosY(), dz = mover == null ? 0f : mover.getPosZ();
        for (int k = 0; k < (cnc ? 1 : 3); k++) {
            float sx = 1f;
            if (!cnc && k == 2 && be.isRunning()) {
                var last = getGeoModel().getAnimationProcessor().getBone("board_2");
                if (last != null) sx = Math.max(0f, Math.min(1f, last.getScaleX()));
            }
            if (sx <= 0.02f) continue;
            float size = spot[3] / 16f, x = spot[0] + 10f * k + dx - (1f - sx) * 3f;
            pose.pushPose();
            pose.translate(off.getX() + 0.5, off.getY(), off.getZ() + 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
            pose.translate(x / 16f, (spot[1] + dy + 0.4f) / 16f, (spot[2] + dz) / 16f);
            pose.mulPose(Axis.XP.rotationDegrees(90f));
            pose.scale(size * sx, size, size);
            Minecraft.getInstance().getItemRenderer().renderStatic(be.shown(), net.minecraft.world.item.ItemDisplayContext.FIXED,
                    light, overlay, pose, buffers, be.getLevel(), k);
            pose.popPose();
        }
    }

    private void renderProduct(BigMachineBlockEntity be, int rot, BlockPos off, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float[] spot = be.machine().productSpot();
        float size = spot[3] / 16f;
        pose.pushPose();
        pose.translate(off.getX() + 0.5, off.getY(), off.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90f * rot));
        pose.translate(spot[0] / 16f, (spot[1] + 0.4f) / 16f, spot[2] / 16f);
        pose.mulPose(Axis.XP.rotationDegrees(90f));
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(be.shown(), net.minecraft.world.item.ItemDisplayContext.FIXED,
                light, overlay, pose, buffers, be.getLevel(), 0);
        pose.popPose();
    }

    private void renderParticleResult(BigMachineBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var fx = be.particleFx();
        var c = be.crafter();
        boolean held = !be.shown().isEmpty();
        net.minecraft.world.item.ItemStack item = held ? be.shown() : c == null ? net.minecraft.world.item.ItemStack.EMPTY : c.lastResult();
        if (fx == null || item.isEmpty() || (!held && fx.shown() <= 0)) return;
        float age = com.sqc.nuclearsq.machine.big.ParticleAssemblerFx.SHOW_TICKS - fx.shown() + (fx.shown() > 0 ? partialTick : 0f);
        var mid = com.sqc.nuclearsq.machine.big.ParticleAssemblerFx.center(be);
        BlockPos pos = be.getBlockPos();
        float grow = Math.min(1f, age / 6f), fade = held ? 1f : Math.min(1f, fx.shown() / 8f);
        float spin = (be.getLevel().getGameTime() % 360L + partialTick) * 9f;
        pose.pushPose();
        pose.translate(mid.x - pos.getX(), mid.y - pos.getY() - 0.15f + age * 0.006f, mid.z - pos.getZ());
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        float sc = 0.9f * grow * fade;
        pose.scale(sc, sc, sc);
        Minecraft.getInstance().getItemRenderer().renderStatic(item, net.minecraft.world.item.ItemDisplayContext.GROUND,
                net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, overlay, pose, buffers, be.getLevel(), 0);
        pose.popPose();
    }

    private int renderClampFrames(BigMachineBlockEntity be, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!BakedMachines.active() || be.formedRot() < 0 || be.machine().isRodPlant()) return 0;
        BlockPos pos = be.getBlockPos();
        long var = 1L << 61 ^ Float.floatToIntBits((float) be.inletY());
        boolean any = false, still = true, near = false;
        for (RodShaft s : be.shafts()) {
            BlockPos b = be.rodBase(s);
            var = var * 0x100000001B3L ^ BlockPos.asLong(b.getX() - pos.getX(), b.getY() - pos.getY(), b.getZ() - pos.getZ());
            any = true;
            still &= s.open(0f) == s.open(1f);
            near |= com.sqc.nuclearsq.NuclearClientConfig.cameraDistSq(b) <= com.sqc.nuclearsq.NuclearClientConfig.detailSq(CLAMP_JAW_DIST);
        }
        if (!any) return 0;
        final boolean jaws = still && near;
        if (jaws) {
            var ^= 1L << 60;
            for (RodShaft s : be.shafts()) var = var * 0x100000001B3L ^ Float.floatToIntBits(s.open());
        }
        boolean drawn = BakedMachines.draw(be.getLevel(), pos, be.formedRot(), be.machine(), pose, buffers, light, null, (p, b) -> {
            Minecraft mc = Minecraft.getInstance();
            BakedModel frame = mc.getModelManager().getModel(BigMachineClient.CLAMP_FRAME);
            VertexConsumer vc = b.getBuffer(RenderType.cutout());
            for (RodShaft s : be.shafts()) {
                BlockPos base = be.rodBase(s);
                p.pushPose();
                p.translate(base.getX() - pos.getX(), base.getY() - pos.getY() + be.inletY() - 0.25f + 0.004f, base.getZ() - pos.getZ());
                mc.getBlockRenderer().getModelRenderer().renderModel(p.last(), vc, null, frame, 1f, 1f, 1f, light, overlay, ModelData.EMPTY, RenderType.cutout());
                if (jaws) renderJaws(be, s.open(), p, vc, light, overlay);
                p.popPose();
            }
        }, false, var);
        return !drawn ? 0 : jaws ? 2 : 1;
    }

    private void renderClamp(BigMachineBlockEntity be, RodShaft s, float partialTick, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay, int frameDone) {
        if (be.machine().isRodPlant() || frameDone == 2) return;
        boolean near = com.sqc.nuclearsq.NuclearClientConfig.cameraDistSq(be.rodBase(s)) <= com.sqc.nuclearsq.NuclearClientConfig.detailSq(CLAMP_JAW_DIST);
        if (frameDone == 1 && !near) return;
        Minecraft mc = Minecraft.getInstance();
        BakedModel frame = mc.getModelManager().getModel(BigMachineClient.CLAMP_FRAME);
        ModelBlockRenderer mr = mc.getBlockRenderer().getModelRenderer();
        VertexConsumer vc = buffers.getBuffer(RenderType.cutout());
        BlockPos base = be.rodBase(s), pos = be.getBlockPos();
        pose.pushPose();
        pose.translate(base.getX() - pos.getX(), base.getY() - pos.getY() + be.inletY() - 0.25f + 0.004f, base.getZ() - pos.getZ());
        if (frameDone == 0) mr.renderModel(pose.last(), vc, null, frame, 1f, 1f, 1f, light, overlay, ModelData.EMPTY, RenderType.cutout());
        if (near) renderJaws(be, s.open(partialTick), pose, vc, light, overlay);
        pose.popPose();
    }

    private static void renderJaws(BigMachineBlockEntity be, float open, PoseStack pose, VertexConsumer vc, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        boolean rack = be.machine().isSpentFuelRack();
        BakedModel jaw = mc.getModelManager().getModel(rack ? BigMachineClient.CLAMP_JAW_RACK : BigMachineClient.CLAMP_JAW);
        ModelBlockRenderer mr = mc.getBlockRenderer().getModelRenderer();
        float out = open * (rack ? 0.5f : 2.5f) / 16f;
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate(0.5f, 0f, 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(90f * i));
            pose.translate(-0.5f, 0f, -0.5f - out);
            if (i >= 2) {
                pose.translate(0.5f, 0.34375f, 0.09375f);
                pose.scale(0.96f, 0.96f, 0.96f);
                pose.translate(-0.5f, -0.34375f, -0.09375f);
            }
            mr.renderModel(pose.last(), vc, null, jaw, 1f, 1f, 1f, light, overlay, ModelData.EMPTY, RenderType.cutout());
            pose.popPose();
        }
    }

    private void renderQuarry(BigMachineBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        com.sqc.nuclearsq.machine.big.QuarryCore q = be.quarry();
        if (q.min() == null) return;
        Minecraft mc = Minecraft.getInstance();
        renderQuarryOutline(be, q, mc, pose, buffers);
        if (q.phase() < com.sqc.nuclearsq.machine.big.QuarryCore.MINE) return;
        var models = mc.getModelManager();
        VertexConsumer vc = buffers.getBuffer(RenderType.cutout());
        int top = q.top();
        double hx = q.headX(partialTick), hy = Math.min(q.headY(partialTick), top - 2), hz = q.headZ(partialTick);
        BakedModel gantry = models.getModel(BigMachineClient.QUARRY_GANTRY);
        double camX = mc.gameRenderer.getMainCamera().getPosition().x;
        int from = Math.max(q.min().getX() + 1, (int) camX - 96), to = Math.min(q.max().getX() - 1, (int) camX + 96);
        for (int x = from; x <= to; x++) quarryPart(be, pose, vc, gantry, x, top, hz, 0f);
        BakedModel trolley = models.getModel(BigMachineClient.QUARRY_TROLLEY);
        quarryPart(be, pose, vc, trolley, q.min().getX(), top, hz, 0f);
        quarryPart(be, pose, vc, trolley, q.max().getX(), top, hz, 0f);
        quarryPart(be, pose, vc, models.getModel(BigMachineClient.QUARRY_CARRIAGE), hx, top, hz, 0f);
        BakedModel shaft = models.getModel(BigMachineClient.QUARRY_SHAFT);
        float spin = be.isRunning() ? (be.getLevel().getGameTime() % 360 + partialTick) * 24f : 0f;
        double low = hy + 2;
        for (double y = top - 1; y > low - 1; y--) {
            double b = Math.max(y, low);
            quarryPart(be, pose, vc, shaft, hx, b, hz, spin, (float) (y + 1 - b));
        }
        quarryPart(be, pose, vc, models.getModel(BigMachineClient.QUARRY_MOTOR), hx, hy + 1, hz, 0f);
        quarryPart(be, pose, vc, models.getModel(BigMachineClient.QUARRY_BIT), hx, hy, hz, spin);
    }

    private void renderQuarryOutline(BigMachineBlockEntity be, com.sqc.nuclearsq.machine.big.QuarryCore q, Minecraft mc, PoseStack pose, MultiBufferSource buffers) {
        if (mc.player == null) return;
        int rot = Math.max(be.formedRot(), 0);
        MultiblockStructure s = be.machine().structure;
        AABB machine = AABB.encapsulatingFullBlocks(s.world(be.getBlockPos(), rot, 0, 0, 0), s.world(be.getBlockPos(), rot, be.machine().w - 1, be.machine().h - 1, be.machine().d - 1));
        if (!machine.inflate(QUARRY_OUTLINE_REACH).contains(mc.player.position())) return;
        BlockPos pos = be.getBlockPos();
        AABB area = new AABB(q.min().getX(), q.min().getY(), q.min().getZ(), q.max().getX() + 1, q.top() + 1, q.max().getZ() + 1).move(-pos.getX(), -pos.getY(), -pos.getZ());
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), area, 1f, 0.25f, 0.2f, 1f);
    }

    private void quarryPart(BigMachineBlockEntity be, PoseStack pose, VertexConsumer vc, BakedModel model, double x, double y, double z, float spin) {
        quarryPart(be, pose, vc, model, x, y, z, spin, 1f);
    }

    private void quarryPart(BigMachineBlockEntity be, PoseStack pose, VertexConsumer vc, BakedModel model, double x, double y, double z, float spin, float height) {
        BlockPos pos = be.getBlockPos();
        int light = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(x + 0.5, y + 0.5, z + 0.5));
        pose.pushPose();
        pose.translate(x - pos.getX(), y - pos.getY(), z - pos.getZ());
        if (spin != 0f) {
            pose.translate(0.5f, 0f, 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(spin));
            pose.translate(-0.5f, 0f, -0.5f);
        }
        if (height != 1f) pose.scale(1f, height, 1f);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), vc, null, model, 1f, 1f, 1f, light,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }

    private void renderRod(BigMachineBlockEntity be, RodShaft s, float partialTick, PoseStack pose, MultiBufferSource buffers,
                           int light, int overlay) {
        int headY = s.headY();
        if (headY < 0 || !s.isDriven(be.isClient())) return;
        BlockPos base = be.rodBase(s), pos = be.getBlockPos();
        BlockState st = be.getLevel().getBlockState(base.above(headY));
        if (!st.hasProperty(ReactorProps.DRIVEN)) return;
        st = st.setValue(ReactorProps.DRIVEN, false);
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getBlockRenderer().getBlockModel(st);
        float shown = s.shown(partialTick);
        boolean rack = be.machine().isSpentFuelRack();
        pose.pushPose();
        pose.translate(base.getX() - pos.getX(), base.getY() - pos.getY() + headY - shown, base.getZ() - pos.getZ());
        VertexConsumer vc = buffers.getBuffer(RenderType.cutout());
        if (rack) {
            float top = be.inletY() - 0.25f - (headY - shown);
            ClippedModel.render(pose.last(), vc, st, model, top, light, overlay);
        } else {
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), vc, st, model,
                    1f, 1f, 1f, light, overlay, ModelData.EMPTY, null);
        }
        float clip = rack ? RACK_GLOW_CLIP : 0f;
        com.sqc.nuclearsq.reactor.client.RodGlow.rod(pose, buffers, be.getLevel(), base.above(headY), shown, be.cherenkov(), clip);
        pose.popPose();
    }

    @Override
    public RenderType getRenderType(BigMachineBlockEntity be, net.minecraft.resources.ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
        if (previewColor != 0) return RenderType.entityTranslucent(texture);
        return glassPass ? glassType(be.machine(), !be.machine().isGreenhouse() && com.sqc.nuclearsq.compat.iris.IrisCompat.shaderPackInUse()) : super.getRenderType(be, texture, buffers, partialTick);
    }

    @Override
    protected Direction getFacing(BigMachineBlockEntity be) {
        return FACING[Math.max(be.formedRot(), 0)];
    }

    @Override
    public AABB getRenderBoundingBox(BigMachineBlockEntity be) {
        int rot = Math.max(be.formedRot(), 0);
        BigMachine m = be.machine();
        boolean fixed = m != BigMachine.CONTROL_ROD_DRIVE && !m.isSpentFuelRack() && !m.isRodPlant() && m != BigMachine.QUARRY;
        if (fixed && be.renderBoxCache != null && be.renderBoxRot == rot) return be.renderBoxCache;
        AABB made = computeRenderBox(be, rot, m);
        if (m == BigMachine.RBMK_ASSEMBLY_PLANT || m == BigMachine.RBMK_DISASSEMBLY_PLANT || m.isRbmk()) made = made.expandTowards(0, 9, 0);
        if (fixed) {
            be.renderBoxCache = made;
            be.renderBoxRot = rot;
        }
        return made;
    }

    private AABB computeRenderBox(BigMachineBlockEntity be, int rot, BigMachine m) {
        MultiblockStructure s = m.structure;
        AABB box = AABB.encapsulatingFullBlocks(s.world(be.getBlockPos(), rot, 0, 0, 0),
                s.world(be.getBlockPos(), rot, m.w - 1, m.h - 1, m.d - 1));
        var q = be.quarry();
        if (q != null && q.min() != null) {
            box = box.minmax(new AABB(q.min().getX(), Math.min(q.layerY(), q.min().getY()) - 1, q.min().getZ(), q.max().getX() + 1, q.top() + 2, q.max().getZ() + 1));
        }
        return m == BigMachine.CONTROL_ROD_DRIVE || m.isSpentFuelRack() || m.isRodPlant()
                ? box.setMaxY(Math.max(box.maxY, box.minY + m.ay + be.maxHeadY() + 1)) : box;
    }

    @Override
    public boolean shouldRenderOffScreen(BigMachineBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return com.sqc.nuclearsq.NuclearClientConfig.viewDistance();
    }
}
