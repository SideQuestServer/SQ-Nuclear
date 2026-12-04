package com.sqc.nuclearsq.crane.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

public class CraneRenderer implements BlockEntityRenderer<CraneEndBlockEntity> {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/entity/crane_sqc.png");
    private static final int PAINT = 0, PAINT_DARK = 1, STEEL = 2, RAIL = 3, GRATE = 4, STRIPES = 5, RED = 6, MOTOR = 7, CABINET = 8, ROPE = 9, DRUM = 10,
            BEACON = 11, RUBBER = 12, LAMP = 13;
    private static final int FULL_BRIGHT = 0xF000F0;

    private VertexConsumer vc;
    private PoseStack.Pose pose;
    private int overlay, light;
    private Level level;
    private BlockPos origin;
    private Direction span, rail;

    public CraneRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public boolean shouldRenderOffScreen(CraneEndBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 192;
    }

    @Override
    public AABB getRenderBoundingBox(CraneEndBlockEntity be) {
        BlockPos p = be.getBlockPos();
        if (!be.formed() || !be.master()) return new AABB(p);
        BlockPos q = p.relative(be.spanDir(), be.span());
        return new AABB(Math.min(p.getX(), q.getX()) - 3, p.getY() - CraneEndBlockEntity.MAX_DEPTH - 8, Math.min(p.getZ(), q.getZ()) - 3,
                Math.max(p.getX(), q.getX()) + 4, p.getY() + 4, Math.max(p.getZ(), q.getZ()) + 4);
    }

    @Override
    public void render(CraneEndBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (!be.formed() || !be.master() || be.getLevel() == null) return;
        level = be.getLevel();
        origin = be.getBlockPos();
        span = be.spanDir();
        rail = be.railDir();
        overlay = packedOverlay;
        int s = be.span(), t = be.trolley(), d = be.depth();
        float bridgeOff = CraneMotion.offset(be, CraneEndBlockEntity.BRIDGE, partial);
        float trolleyOff = CraneMotion.offset(be, CraneEndBlockEntity.TROLLEY, partial);
        float hookOff = -CraneMotion.offset(be, CraneEndBlockEntity.HOOK, partial);
        ps.pushPose();
        ps.translate(rail.getStepX() * bridgeOff, 0, rail.getStepZ() * bridgeOff);
        renderLoad(be, ps, buffers, t, d, trolleyOff, hookOff);
        if (span.getAxis() == Direction.Axis.Z) {
            ps.translate(0.5, 0, 0.5);
            ps.mulPose(Axis.YP.rotationDegrees(-90));
            ps.translate(-0.5, 0, -0.5);
        }
        pose = ps.last();
        vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        for (int e : new int[] {0, s}) carriage(e, e == 0 ? 1 : -1);
        girders(s);
        walkway(s);
        float tu = t + 0.5f + trolleyOff;
        festoon(tu, s);
        trolley(tu);
        hook(tu, -d - 1 + hookOff);
        ps.popPose();
    }

    private void renderLoad(CraneEndBlockEntity be, PoseStack ps, MultiBufferSource buffers, int t, int d, float trolleyOff, float hookOff) {
        var dispatcher = Minecraft.getInstance().getBlockRenderer();
        if (be.head().getItem() instanceof net.minecraft.world.item.BlockItem bi) {
            float k = t + trolleyOff;
            ps.pushPose();
            ps.translate(span.getStepX() * k + 0.2, -1 - d + hookOff, span.getStepZ() * k + 0.2);
            ps.scale(0.6f, 0.6f, 0.6f);
            BlockPos at = origin.relative(span, t).below(1 + d);
            dispatcher.renderSingleBlock(bi.getBlock().defaultBlockState(), ps, buffers, LevelRenderer.getLightColor(level, at), OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            ps.popPose();
        }
        for (int i = 0; i < be.load().size(); i++) {
            BlockState st = be.load().get(i);
            float k = t + trolleyOff;
            ps.pushPose();
            ps.translate(span.getStepX() * k, -2 - d - i + hookOff, span.getStepZ() * k);
            BlockPos at = origin.relative(span, t).below(2 + d + i);
            dispatcher.renderSingleBlock(st, ps, buffers, LevelRenderer.getLightColor(level, at), OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            ps.popPose();
        }
    }

    private int lightAt(float u, float y, float w) {
        float x = span.getAxis() == Direction.Axis.Z ? 1 - w : u, z = span.getAxis() == Direction.Axis.Z ? u : w;
        BlockPos p = origin.offset(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        return LevelRenderer.getLightColor(level, p);
    }

    private void carriage(int e, int in) {
        float u0 = e + 0.08f, u1 = e + 0.92f;
        light = lightAt(e + 0.5f, 0.5f, 0.5f);
        box(u0, 0.30f, -1.10f, u1, 0.95f, 2.10f, PAINT);
        box(u0 - 0.02f, 0.25f, 0.0f, u1 + 0.02f, 1.02f, 1.0f, PAINT_DARK);
        for (float w0 : new float[] {-0.85f, 1.35f}) {
            box(u0 + 0.12f, 0.0f, w0, u1 - 0.12f, 0.5f, w0 + 0.5f, RUBBER);
            box(u0 + 0.05f, 0.18f, w0 + 0.18f, u1 - 0.05f, 0.32f, w0 + 0.32f, STEEL);
        }
        box(e + 0.3f, 0.45f, -1.35f, e + 0.7f, 0.8f, -1.10f, RED);
        box(e + 0.3f, 0.45f, 2.10f, e + 0.7f, 0.8f, 2.35f, RED);
        box(u0, 0.32f, -1.13f, u1, 0.93f, -1.10f, STRIPES);
        box(u0, 0.32f, 2.10f, u1, 0.93f, 2.13f, STRIPES);
        float m0 = in > 0 ? u1 : u0 - 0.38f, m1 = m0 + 0.38f;
        for (float w0 : new float[] {-0.80f, 1.30f}) {
            box(m0, 0.38f, w0, m1, 0.78f, w0 + 0.5f, MOTOR);
            box(in > 0 ? m1 : m0 - 0.12f, 0.42f, w0 + 0.08f, in > 0 ? m1 + 0.12f : m0, 0.74f, w0 + 0.42f, STEEL);
        }
        light = FULL_BRIGHT;
        box(e + 0.4f, 1.02f, 0.4f, e + 0.6f, 1.22f, 0.6f, BEACON);
        light = lightAt(e + 0.5f, 1.2f, 0.5f);
        box(e + 0.38f, 1.0f, 0.38f, e + 0.62f, 1.04f, 0.62f, RUBBER);
        box(e + 0.32f, 0.95f, -0.95f, e + 0.68f, 1.28f, -0.62f, CABINET);
    }

    private void girders(int s) {
        float[][] g = {{-0.55f, 0.15f, -0.2f}, {0.85f, 1.55f, 1.2f}};
        for (int k = 0; k <= s; k++) {
            float a = Math.max(0.92f, k), b = Math.min(s + 0.08f, k + 1);
            if (b <= a) continue;
            light = lightAt(k + 0.5f, 1.0f, 0.5f);
            for (float[] gi : g) {
                float w0 = gi[0], w1 = gi[1], wc = gi[2];
                box(a, 0.30f, w0, b, 1.50f, w1, PAINT);
                box(a, 1.50f, w0 - 0.05f, b, 1.58f, w1 + 0.05f, PAINT_DARK);
                box(a, 0.22f, w0 - 0.05f, b, 0.30f, w1 + 0.05f, PAINT_DARK);
                box(a, 1.58f, wc - 0.07f, b, 1.68f, wc + 0.07f, RAIL);
                if (k > 0 && k < s && k % 2 == 0) {
                    box(k - 0.03f, 0.30f, w0 - 0.04f, k + 0.03f, 1.50f, w0, PAINT_DARK);
                    box(k - 0.03f, 0.30f, w1, k + 0.03f, 1.50f, w1 + 0.04f, PAINT_DARK);
                }
                if (k > 0 && k < s && k % 4 == 2) {
                    int keep = light;
                    light = FULL_BRIGHT;
                    box(k + 0.35f, 0.16f, (w0 + w1) / 2 - 0.15f, k + 0.65f, 0.22f, (w0 + w1) / 2 + 0.15f, LAMP);
                    light = keep;
                }
            }
        }
    }

    private void walkway(int s) {
        for (int k = 0; k <= s; k++) {
            float a = Math.max(0.92f, k), b = Math.min(s + 0.08f, k + 1);
            if (b <= a) continue;
            light = lightAt(k + 0.5f, 1.6f, -1.0f);
            box(a, 1.50f, -1.65f, b, 1.55f, -0.60f, GRATE);
            box(a, 1.55f, -1.66f, b, 1.70f, -1.62f, PAINT_DARK);
            box(a, 2.40f, -1.66f, b, 2.46f, -1.58f, PAINT);
            box(a, 2.00f, -1.65f, b, 2.04f, -1.59f, PAINT);
            if (k > 0 && k < s) {
                box(k - 0.03f, 1.55f, -1.655f, k + 0.03f, 2.40f, -1.585f, PAINT);
                if (k % 2 == 1) box(k - 0.03f, 1.10f, -1.60f, k + 0.03f, 1.50f, -0.55f, PAINT_DARK);
            }
        }
        if (s >= 4) {
            light = lightAt(1.6f, 2.0f, -1.3f);
            box(1.30f, 1.55f, -1.55f, 1.90f, 2.50f, -1.05f, CABINET);
            box(2.00f, 1.55f, -1.55f, 2.60f, 2.50f, -1.05f, CABINET);
        }
        light = lightAt(0.5f, 2.0f, -1.3f);
        box(0.85f, 1.0f, -1.45f, 0.90f, 2.4f, -1.40f, PAINT);
        box(0.85f, 1.0f, -1.05f, 0.90f, 2.4f, -1.00f, PAINT);
        for (int r = 0; r < 5; r++) box(0.85f, 1.1f + r * 0.28f, -1.40f, 0.90f, 1.14f + r * 0.28f, -1.05f, PAINT);
    }

    private void festoon(float tu, int s) {
        light = lightAt(tu, 0.4f, 1.8f);
        float ra = 1.6f, rb = s - 0.6f;
        box(ra, 0.44f, 1.66f, rb, 0.48f, 1.94f, STEEL);
        box(ra, 0.36f, 1.66f, rb, 0.44f, 1.69f, STEEL);
        box(ra, 0.36f, 1.91f, rb, 0.44f, 1.94f, STEEL);
        float start = 1.75f;
        int n = Math.max(2, Math.round((s - 2.4f) / 1.2f));
        float lc = 1.15f * (s - 0.8f - start) / n;
        float end = Math.max(tu - 0.3f, start + 0.02f * n), step = (end - start) / n;
        box(1.58f, 0.05f, 1.64f, 1.78f, 0.36f, 1.96f, CABINET);
        box(1.62f, 0.20f, 1.64f, 1.75f, 0.44f, 1.96f, STEEL);
        float[][] cables = {{1.66f, 1.73f, 1.0f}, {1.765f, 1.835f, 1.05f}, {1.87f, 1.94f, 1.1f}};
        for (int i = 0; i < n; i++) {
            float p0 = start + i * step, p1 = p0 + step;
            for (float[] c : cables) {
                float sag = 0.45f * c[2] * (float) Math.sqrt(Math.max(lc * lc * c[2] * c[2] - step * step, 0f));
                float px = p0, py = 0.20f;
                for (int k = 1; k <= 8; k++) {
                    float t = k / 8f, x = p0 + step * t, y = 0.20f - sag * 4 * t * (1 - t);
                    ribbon(px, py, x, y, c[0], c[1], 0.04f, RUBBER);
                    px = x;
                    py = y;
                }
            }
            if (i + 1 < n) {
                box(p1 - 0.07f, 0.26f, 1.67f, p1 + 0.07f, 0.36f, 1.93f, PAINT_DARK);
                box(p1 - 0.06f, 0.36f, 1.70f, p1 + 0.06f, 0.43f, 1.74f, RUBBER);
                box(p1 - 0.06f, 0.36f, 1.86f, p1 + 0.06f, 0.43f, 1.90f, RUBBER);
                box(p1 - 0.05f, 0.20f, 1.64f, p1 + 0.05f, 0.26f, 1.96f, STEEL);
            }
        }
        box(end - 0.10f, 0.24f, 1.66f, end + 0.10f, 0.38f, 1.94f, PAINT_DARK);
        box(end - 0.08f, 0.38f, 1.70f, end + 0.08f, 0.43f, 1.90f, RUBBER);
        box(end - 0.06f, 0.18f, 1.64f, end + 0.06f, 0.24f, 1.96f, STEEL);
        box(end - 0.04f, 0.30f, 1.58f, end + 0.04f, 1.78f, 1.64f, PAINT_DARK);
        box(end - 0.04f, 1.70f, 1.40f, end + 0.04f, 1.78f, 1.58f, PAINT_DARK);
        box(end + 0.06f, 0.20f, 1.66f, end + 0.11f, 1.70f, 1.94f, RUBBER);
    }

    private void ribbon(float u0, float y0, float u1, float y1, float w0, float w1, float th, int tile) {
        float du = u1 - u0, dy = y1 - y0, len = (float) Math.sqrt(du * du + dy * dy);
        if (len < 1e-4f) return;
        float ax = du / len, ay = dy / len, nx = -ay, ny = ax, h = th / 2;
        face(u0 + nx * h, y0 + ny * h, w0, ax, ay, 0, len, 0, 0, 1, w1 - w0, nx, ny, 0, tile);
        face(u0 - nx * h, y0 - ny * h, w0, ax, ay, 0, len, 0, 0, 1, w1 - w0, -nx, -ny, 0, tile);
        face(u0 + nx * h, y0 + ny * h, w0, ax, ay, 0, len, -nx, -ny, 0, th, 0, 0, -1, tile);
        face(u0 + nx * h, y0 + ny * h, w1, ax, ay, 0, len, -nx, -ny, 0, th, 0, 0, 1, tile);
    }

    private void trolley(float tu) {
        light = lightAt(tu, 2.2f, 0.5f);
        box(tu - 1.25f, 1.70f, -0.45f, tu + 1.25f, 2.00f, 1.45f, PAINT);
        for (float wu : new float[] {-0.85f, 0.85f})
            for (float wc : new float[] {-0.2f, 1.2f}) box(tu + wu - 0.18f, 1.62f, wc - 0.1f, tu + wu + 0.18f, 1.85f, wc + 0.1f, RUBBER);
        box(tu - 0.85f, 2.00f, 0.10f, tu + 0.85f, 2.75f, 0.90f, DRUM);
        box(tu - 0.97f, 1.95f, 0.00f, tu - 0.85f, 2.85f, 1.00f, PAINT_DARK);
        box(tu + 0.85f, 1.95f, 0.00f, tu + 0.97f, 2.85f, 1.00f, PAINT_DARK);
        box(tu + 1.00f, 2.00f, 0.18f, tu + 1.25f, 2.50f, 0.82f, MOTOR);
        box(tu + 0.97f, 1.98f, 0.10f, tu + 1.00f, 2.62f, 0.90f, RAIL);
        box(tu - 1.20f, 2.00f, 1.00f, tu - 0.70f, 2.40f, 1.40f, MOTOR);
        box(tu - 0.70f, 2.00f, 1.05f, tu - 0.45f, 2.35f, 1.35f, STEEL);
        box(tu + 0.35f, 2.00f, 1.00f, tu + 0.90f, 2.48f, 1.40f, CABINET);
        box(tu - 1.25f, 1.72f, -0.48f, tu + 1.25f, 1.86f, -0.45f, STRIPES);
        box(tu - 1.25f, 1.72f, 1.45f, tu + 1.25f, 1.86f, 1.48f, STRIPES);
        for (float su : new float[] {-1.35f, 1.25f})
            for (float sw : new float[] {-0.35f, 1.15f}) box(tu + su, 1.75f, sw, tu + su + 0.10f, 1.95f, sw + 0.2f, RED);
    }

    private void hook(float tu, float y) {
        light = lightAt(tu, y + 0.5f, 0.5f);
        float top = y + 0.95f;
        for (float du : new float[] {-0.15f, 0.12f})
            for (float dw : new float[] {-0.1f, 0.07f}) box(tu + du, top, 0.5f + dw, tu + du + 0.03f, 2.0f, 0.5f + dw + 0.03f, ROPE);
        box(tu - 0.4f, y + 0.35f, 0.25f, tu + 0.4f, y + 0.95f, 0.75f, STRIPES);
        box(tu - 0.3f, y + 0.95f, 0.35f, tu + 0.3f, y + 1.05f, 0.65f, STEEL);
        box(tu - 0.06f, y + 0.15f, 0.44f, tu + 0.06f, y + 0.35f, 0.56f, STEEL);
        box(tu - 0.2f, y, 0.45f, tu + 0.2f, y + 0.08f, 0.55f, STEEL);
        box(tu + 0.12f, y + 0.08f, 0.45f, tu + 0.2f, y + 0.22f, 0.55f, STEEL);
        box(tu - 0.2f, y + 0.08f, 0.45f, tu - 0.12f, y + 0.15f, 0.55f, STEEL);
    }

    private void box(float x0, float y0, float z0, float x1, float y1, float z1, int tile) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        face(x0, y0, z0, 0, 0, 1, dz, 0, 1, 0, dy, -1, 0, 0, tile);
        face(x1, y0, z1, 0, 0, -1, dz, 0, 1, 0, dy, 1, 0, 0, tile);
        face(x1, y0, z0, -1, 0, 0, dx, 0, 1, 0, dy, 0, 0, -1, tile);
        face(x0, y0, z1, 1, 0, 0, dx, 0, 1, 0, dy, 0, 0, 1, tile);
        face(x0, y1, z1, 1, 0, 0, dx, 0, 0, -1, dz, 0, 1, 0, tile);
        face(x0, y0, z0, 1, 0, 0, dx, 0, 0, 1, dz, 0, -1, 0, tile);
    }

    private void face(float ox, float oy, float oz, float ax, float ay, float az, float la, float bx, float by, float bz, float lb, float nx, float ny, float nz,
            int tile) {
        float tu = (tile % 8) / 8f, tv = (tile / 8) / 8f, cell = 1 / 8f;
        for (float a = 0; a < la - 1e-4f; a += 1) {
            float a1 = Math.min(la, a + 1);
            for (float b = 0; b < lb - 1e-4f; b += 1) {
                float b1 = Math.min(lb, b + 1);
                float u0 = tu, u1 = tu + (a1 - a) * cell, v0 = tv + (1 - (b1 - b)) * cell, v1 = tv + cell;
                vertex(ox + ax * a + bx * b, oy + ay * a + by * b, oz + az * a + bz * b, u0, v1, nx, ny, nz);
                vertex(ox + ax * a1 + bx * b, oy + ay * a1 + by * b, oz + az * a1 + bz * b, u1, v1, nx, ny, nz);
                vertex(ox + ax * a1 + bx * b1, oy + ay * a1 + by * b1, oz + az * a1 + bz * b1, u1, v0, nx, ny, nz);
                vertex(ox + ax * a + bx * b1, oy + ay * a + by * b1, oz + az * a + bz * b1, u0, v0, nx, ny, nz);
            }
        }
    }

    private void vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        vc.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
