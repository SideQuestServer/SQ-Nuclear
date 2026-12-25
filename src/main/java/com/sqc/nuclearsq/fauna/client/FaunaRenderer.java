package com.sqc.nuclearsq.fauna.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.client.OcclusionCull;
import com.sqc.nuclearsq.compat.iris.IrisCompat;
import com.sqc.nuclearsq.fauna.client.FaunaKind.Rig;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.GlowSquid;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.phys.Vec3;

final class FaunaRenderer<T extends Mob> extends MobRenderer<T, FaunaModel<T>> {
    private final FaunaKind kind;
    private final EntityRenderer<? super T> plain;

    FaunaRenderer(EntityRendererProvider.Context ctx, FaunaKind kind, EntityRenderer<? super T> plain) {
        super(ctx, new FaunaModel<>(kind), kind.shadow);
        this.kind = kind;
        this.plain = plain;
        addLayer(new FaunaLayer<>(this, ctx));
        if (kind.humanoid() || kind.piglin()) addLayer(new FaunaArmor<>(this, ctx));
    }

    private boolean own(T e) {
        return FaunaLibrary.active(kind.id) && model.shape(e) != null;
    }

    @Override
    public void render(T e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        if (own(e)) {
            if (e instanceof Slime s) shadowRadius = 0.25f * s.getSize();
            else if (e instanceof Pufferfish f) shadowRadius = 0.1f + 0.1f * f.getPuffState();
            if (e instanceof Illusioner i && e.isInvisible()) {
                float bob = getBob(e, pt);
                Vec3[] ghosts = i.getIllusionOffsets(pt);
                for (int n = 0; n < ghosts.length; n++) {
                    ps.pushPose();
                    ps.translate(ghosts[n].x + Mth.cos(n + bob * 0.5f) * 0.025, ghosts[n].y + Mth.cos(n + bob * 0.75f) * 0.0125, ghosts[n].z + Mth.cos(n + bob * 0.7f) * 0.025);
                    super.render(e, yaw, pt, ps, buf, light);
                    ps.popPose();
                }
            } else super.render(e, yaw, pt, ps, buf, light);
            if (e instanceof Guardian g && g.getActiveAttackTarget() != null) FaunaBeam.draw(g, g.getActiveAttackTarget(), pt, ps, buf);
        } else plain.render(e, yaw, pt, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T e) {
        return own(e) ? model.shape(e).texture : plain.getTextureLocation(e);
    }

    @Override
    public boolean shouldRender(T e, Frustum f, double x, double y, double z) {
        if (e instanceof Guardian g && g.hasActiveAttackTarget() || e instanceof Shulker s && s.getRenderPosition(0).isPresent()) return plain.shouldRender(e, f, x, y, z);
        return super.shouldRender(e, f, x, y, z) && (kind == FaunaKind.WITHER || IrisCompat.shadowPass() || OcclusionCull.visible(e.level(), e.blockPosition(), e.getBoundingBoxForCulling()));
    }

    @Override
    protected void scale(T e, PoseStack ps, float pt) {
        float s = kind.scale * e.getAgeScale();
        if (e instanceof Slime j) s *= j.getSize();
        else if (e instanceof Phantom j) s *= 1 + 0.15f * j.getPhantomSize();
        if (kind.mid != 0 && (e.isInWater() || !(e instanceof AbstractFish))) ps.translate(0, s * (24 - kind.mid) / 16 - e.getBbHeight() / 2 / e.getScale(), 0);
        if (s != 1) ps.scale(s, s, s);
        if (e instanceof Creeper c) {
            float f = c.getSwelling(pt), shake = 1 + Mth.sin(f * 100) * f * 0.01f;
            f = Mth.clamp(f, 0, 1);
            f *= f * f * f;
            float wide = (1 + f * 0.2f) * shake, high = (1 + f * 0.1f) / shake;
            ps.scale(wide, high, wide);
        } else if (e instanceof WitherBoss w && w.getInvulnerableTicks() > 0) {
            float f = 1 - (w.getInvulnerableTicks() - pt) / 220 * 0.25f;
            ps.scale(f, f, f);
        }
    }

    @Override
    protected void setupRotations(T e, PoseStack ps, float bob, float yaw, float pt, float scale) {
        if (e instanceof Squid q) {
            ps.translate(0, 0.5f, 0);
            ps.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            ps.mulPose(Axis.XP.rotationDegrees(Mth.lerp(pt, q.xBodyRotO, q.xBodyRot)));
            ps.mulPose(Axis.YP.rotationDegrees(Mth.lerp(pt, q.zBodyRotO, q.zBodyRot)));
            ps.translate(0, -1.7f, 0);
            return;
        }
        super.setupRotations(e, ps, bob, kind == FaunaKind.SHULKER ? yaw + 180 : yaw, pt, scale);
        if (e instanceof Shulker s) ps.rotateAround(s.getAttachFace().getOpposite().getRotation(), 0, 0.5f, 0);
        else if (e instanceof Phantom || e instanceof Fox f && (f.isPouncing() || f.isFaceplanted())) ps.rotateAround(Axis.XP.rotationDegrees(e instanceof Phantom ? e.getXRot() : -Mth.lerp(pt, e.xRotO, e.getXRot())), 0, e.getBbHeight() / 2 / scale, 0);
        else if (e instanceof Dolphin || e instanceof Axolotl && e.isInWater()) ps.rotateAround(Axis.XP.rotationDegrees(-Mth.lerp(pt, e.xRotO, e.getXRot())), 0, e.getBbHeight() / 2 / scale, 0);
        if (e instanceof Drowned d) {
            float swim = d.getSwimAmount(pt);
            if (swim > 0) ps.rotateAround(Axis.XP.rotationDegrees(Mth.lerp(swim, 0, -10 - d.getXRot())), 0, d.getBbHeight() / 2 / scale, 0);
        } else if (e instanceof Spider s && e.deathTime == 0) {
            float up = FaunaAnimator.climb(s, FaunaAnimator.of(e).dt);
            if (up > 0) ps.rotateAround(Axis.XP.rotationDegrees(80 * up), 0, 0.35f, -0.35f);
        }
    }

    @Override
    protected float getFlipDegrees(T e) {
        return kind.rig == Rig.SPIDER ? 180 : super.getFlipDegrees(e);
    }

    @Override
    protected float getWhiteOverlayProgress(T e, float pt) {
        if (!(e instanceof Creeper c)) return super.getWhiteOverlayProgress(e, pt);
        float f = c.getSwelling(pt);
        return (int) (f * 10) % 2 == 0 ? 0 : Mth.clamp(f, 0.5f, 1);
    }

    @Override
    protected boolean isShaking(T e) {
        return super.isShaking(e) || e instanceof Zombie z && z.isUnderWaterConverting() || e instanceof ZombieVillager v && v.isConverting() || e instanceof Skeleton s && s.isShaking() || e instanceof AbstractSkeleton a && a.isFullyFrozen() || e instanceof AbstractPiglin p && p.isConverting() || e instanceof Hoglin h && h.isConverting() || e instanceof Strider r && r.isSuffocating();
    }

    @Override
    protected int getBlockLightLevel(T e, BlockPos pos) {
        return switch (kind) {
            case WITHER, BLAZE, MAGMA_CUBE, VEX, ALLAY -> 15;
            case GLOW_SQUID -> Math.max((int) Mth.clampedLerp(0, 15, 1 - ((GlowSquid) e).getDarkTicksRemaining() / 10f), super.getBlockLightLevel(e, pos));
            default -> super.getBlockLightLevel(e, pos);
        };
    }

    @Override
    protected boolean isBodyVisible(T e) {
        return e instanceof Illusioner || super.isBodyVisible(e);
    }

    @Override
    public Vec3 getRenderOffset(T e, float pt) {
        if (own(e) && e instanceof Shulker s) return s.getRenderPosition(pt).orElse(super.getRenderOffset(e, pt)).scale(e.getScale());
        if (!own(e) || e instanceof EnderMan m && m.isCreepy()) return ((EntityRenderer<T>) plain).getRenderOffset(e, pt);
        return super.getRenderOffset(e, pt);
    }
}
