package com.sqc.nuclearsq.crane.client;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.sqc.nuclearsq.data.ScreenGrid;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;
import com.sqc.nuclearsq.crane.CraneMonitorBlock;
import com.sqc.nuclearsq.crane.CraneMonitorBlockEntity;
import com.sqc.nuclearsq.crane.CraneMonitorPayload;
import com.sqc.nuclearsq.crane.CraneRailBlock;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.client.PanelDraw;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkInsert;
import com.sqc.nuclearsq.machine.big.RbmkPlant;
import com.sqc.nuclearsq.machine.big.RbmkSites;
import com.sqc.nuclearsq.machine.big.RodShaft;
import com.sqc.nuclearsq.machine.client.RbmkScreen;
import com.sqc.nuclearsq.machine.client.TermKit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public class CraneMonitorRenderer implements BlockEntityRenderer<CraneMonitorBlockEntity> {
    private static final int GLASS = 0xFF040A06, EDGE = 0xFF0E1A12, GREEN = 0xFF41FF7A, DIM = 0xFF136B30,
            AMBER = 0xFFFFB23A, CYAN = 0xFF5FE3FF, HULL = 0xFF0A161C, HULL_EDGE = 0xFF2C5866, DRIVE = 0xFF0C2014, EMPTY = 0xFF14261A,
            ROD = 0xFF1E7A3E, BRIDGE = 0x55FFB23A, AIM = 0x665FE3FF;
    private static final float HEAD = 15;
    private static final RenderType FILL = RenderType.create("nuclearsq_crane_monitor", DefaultVertexFormat.POSITION_COLOR_LIGHTMAP,
            VertexFormat.Mode.QUADS, 1536, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_TEXT_BACKGROUND_SHADER)
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(RenderStateShard.LIGHTMAP)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));

    private static final Map<UUID, int[]> RAILS = new HashMap<>();
    private static final Map<BlockPos, Geo> GEO = new HashMap<>();
    private static final float CTL_W = 46;
    private static final float[][] BTN = {{16, 6, 30, 20}, {1, 21, 15, 35}, {16, 21, 30, 35}, {31, 21, 45, 35},
            {16, 36, 30, 50}, {0, 58, 22, 71}, {24, 58, 46, 71}, {0, 73, 46, 86}, {0, 88, 22, 101}, {24, 88, 46, 101}, {31, 6, 45, 20}};

    private record Geo(float mx0, float my0, float mx1, float my1, float scale, float ox, float oy, double cx, double cz, Direction right,
                       Direction fwd, int[] area, float bx, float by, boolean ctl, float u) {
        int button(float x, float y) {
            if (!ctl) return -1;
            x = (x - bx) / u;
            y = (y - by) / u;
            for (int i = 0; i < BTN.length; i++)
                if (x >= BTN[i][0] && x < BTN[i][2] && y >= BTN[i][1] && y < BTN[i][3]) return i;
            return -1;
        }

        BlockPos cell(float x, float y) {
            if (x < mx0 || x > mx1 || y < my0 || y > my1) return null;
            double sr = (x - ox) / scale, sf = (oy - y) / scale;
            int wx = (int) Math.floor(cx + sr * right.getStepX() + sf * fwd.getStepX());
            int wz = (int) Math.floor(cz + sr * right.getStepZ() + sf * fwd.getStepZ());
            if (wx < area[0] || wx > area[2] || wz < area[1] || wz > area[3]) return null;
            return new BlockPos(wx, 0, wz);
        }
    }

    private float mx0, my0, mx1, my1, scale, ox, oy, stroke;
    private double cx, cz;
    private Direction right, fwd;

    public CraneMonitorRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public boolean shouldRenderOffScreen(CraneMonitorBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(CraneMonitorBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(CraneMonitorBlock.MAX_W, CraneMonitorBlock.MAX_H, CraneMonitorBlock.MAX_W);
    }

    @Override
    public int getViewDistance() {
        return com.sqc.nuclearsq.NuclearClientConfig.viewDistance();
    }

    @Override
    public void render(CraneMonitorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        if (com.sqc.nuclearsq.client.PanelCull.skip(level, be.getBlockPos(), getRenderBoundingBox(be))) return;
        ScreenGrid.Layout l = CraneMonitorBlock.layout(level, be.getBlockPos());
        if (!l.origin().equals(be.getBlockPos())) return;
        Direction facing = be.getBlockState().getValue(DataPanelBlock.FACING);
        fwd = facing.getOpposite();
        right = fwd.getClockWise();
        MultiBufferSource src = buffers;
        PanelDraw d = PanelDraw.begin(pose, t -> src.getBuffer(t == RenderType.textBackground() ? FILL : t), facing, depth(be.getBlockState()));
        double dist = Math.sqrt(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(Vec3.atCenterOf(be.getBlockPos())));
        float u = Math.max(1, Math.min(l.w(), l.h()) / 2f);
        stroke = (float) (dist * 0.07);
        float cw = l.w() * 64, ch = l.h() * 64, head = HEAD * u;
        boolean tall = ch >= 100;
        float ts = (cw >= 128 ? 0.9f : 0.7f) * u, fs = (tall ? 0.62f : 0.48f) * u;
        float ty = 4.2f + (head - 4.2f - 7 * ts) / 2;
        d.push(0, -(l.h() - 1) * 64, 1);
        d.fill(1, 1, cw - 1, ch - 1, TermKit.BEZEL_LO);
        d.layer();
        d.fill(1.5f, 1.5f, cw - 1.5f, ch - 1.5f, TermKit.BEZEL);
        d.fill(1.5f, 1.5f, cw - 1.5f, 2.2f, TermKit.BEZEL_HI);
        d.fill(1.5f, 2.2f, 2.2f, ch - 1.5f, TermKit.BEZEL_HI);
        d.layer();
        d.fill(3.5f, 3.5f, cw - 3.5f, ch - 3.5f, TermKit.BEZEL_LO);
        d.layer();
        d.fill(4.2f, 4.2f, cw - 4.2f, ch - 4.2f, GLASS);
        d.layer();
        for (float x = 6; x < cw - 6; x += 3) d.fill(x, head + 1, Math.min(cw - 6, x + 2), head + 1 + w(0.8f), TermKit.MID);
        UUID id = be.crane();
        CraneEndBlockEntity crane = id == null ? null : CraneEndBlockEntity.find(level, id);
        BigMachineBlockEntity drive = crane == null ? null
                : BigMachineBlockEntity.nearestDrive(level, crane.hookPos(), CraneEndBlockEntity.RANGE, m -> m.formedRot() >= 0);
        java.util.List<BigMachineBlockEntity> sites = new java.util.ArrayList<>();
        if (drive != null) sites.add(drive);
        int[] area = crane == null ? null : craneBox(level, crane);
        if (crane != null) sites.addAll(BigMachineBlockEntity.racksIn(level, area[0], area[1], area[2], area[3]));
        java.util.List<BigMachineBlockEntity> rbmk = crane == null ? java.util.List.of() : RbmkSites.in(level, area[0], area[1], area[2], area[3]);
        boolean none = sites.isEmpty() && rbmk.isEmpty();
        Component title = TermKit.mono(Component.literal("> ").append(Component.translatable("gui.nuclearsq.crane.monitor.title")));
        float titleMax = cw - 14;
        if (crane != null && !none && crane.holding()) {
            Component load = TermKit.mono(Component.literal("[ ").append(Component.translatable("gui.nuclearsq.crane.monitor.load")).append(" ]"));
            float lw = d.width(load) * ts * 0.8f;
            d.right(load, cw - 7, ty + 0.7f * ts, ts * 0.8f, AMBER);
            titleMax -= lw + 4;
        }
        line(d, title, 7, ty, ts, titleMax, GREEN);
        if (crane == null || none) {
            GEO.remove(l.origin());
            String key = crane == null ? "no_crane" : "no_drive";
            d.center(TermKit.mono(Component.translatable("gui.nuclearsq.crane.monitor." + key)), cw / 2, ch / 2 - 2, fs, cw - 12, TermKit.MID);
            d.pop();
            d.end();
            return;
        }
        boolean ctl = l.w() >= 2 && l.h() >= 2;
        mx0 = 8;
        mx1 = ctl ? cw - 10 - CTL_W * u : cw - 8;
        boolean two = mx1 - 7 < 150 * fs;
        float lh = 8 * fs + u, fy = ch - 5 - (two ? 2 : 1) * lh;
        my0 = head + 3 * u + 4 * fs;
        my1 = fy - 3 * u;
        float bx = cw - 7 - CTL_W * u, by = head + 2 * u;
        float[] hov = null;
        if (Minecraft.getInstance().hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK && l.cells().contains(bh.getBlockPos()))
            hov = screen(be.getBlockState(), l, bh.getLocation());
        BigMachineBlockEntity hull = drive == null ? null : drive.containmentOnTop();
        cx = (area[0] + area[2] + 1) / 2.0;
        cz = (area[1] + area[3] + 1) / 2.0;
        double spanR = Math.abs(right.getStepX()) * (area[2] - area[0] + 1) + Math.abs(right.getStepZ()) * (area[3] - area[1] + 1) + 2;
        double spanF = Math.abs(fwd.getStepX()) * (area[2] - area[0] + 1) + Math.abs(fwd.getStepZ()) * (area[3] - area[1] + 1) + 2;
        scale = (float) Math.min((mx1 - mx0) / spanR, (my1 - my0) / spanF);
        ox = (mx0 + mx1) / 2;
        oy = (my0 + my1) / 2;
        Geo geo = new Geo(mx0, my0, mx1, my1, scale, ox, oy, cx, cz, right, fwd, area, bx, by, ctl, u);
        GEO.put(l.origin(), geo);

        frameField(d, crane, area, fs);
        rails(d, crane, area);
        d.layer();
        if (hull != null) {
            int[] h = box(hull);
            rect(d, h[0], h[1], h[2] + 1, h[3] + 1, HULL, HULL_EDGE, 0.6f);
        }
        d.layer();
        for (BigMachineBlockEntity site : java.util.stream.Stream.concat(sites.stream(), rbmk.stream()).toList()) {
            int[] sb = box(site);
            rect(d, sb[0], sb[1], sb[2] + 1, sb[3] + 1, DRIVE, DIM, 0.6f);
        }
        d.layer();

        double hx = crane.column(0).getX() + 0.5, hz = crane.column(0).getZ() + 0.5;
        Direction sd = crane.spanDir(), rd = crane.railDir();
        float offT = crane.trolley() + CraneMotion.offset(crane, CraneEndBlockEntity.TROLLEY, partialTick);
        float offB = CraneMotion.offset(crane, CraneEndBlockEntity.BRIDGE, partialTick);
        hx += sd.getStepX() * offT + rd.getStepX() * offB;
        hz += sd.getStepZ() * offT + rd.getStepZ() * offB;
        float hookY = crane.hookPos().getY() - CraneMotion.offset(crane, CraneEndBlockEntity.HOOK, partialTick);

        BigMachineBlockEntity at = sites.isEmpty() ? null : sites.get(0);
        int under = -1;
        for (BigMachineBlockEntity site : sites) {
            RodShaft[] shafts = site.shafts();
            for (int i = 0; i < shafts.length; i++) {
                BlockPos b = site.rodBase(shafts[i]);
                if (Math.floor(hx) == b.getX() && Math.floor(hz) == b.getZ()) {
                    at = site;
                    under = i;
                }
            }
        }
        for (BigMachineBlockEntity site : sites) {
            RodShaft[] shafts = site.shafts();
            for (int i = 0; i < shafts.length; i++) {
                RodShaft s = shafts[i];
                BlockPos b = site.rodBase(s);
                boolean rod = s.headY() >= 0, here = site == at && i == under;
                int edge = here ? CYAN : !rod ? EDGE : s.locked() ? GREEN : AMBER;
                rect(d, b.getX() + 0.1, b.getZ() + 0.1, b.getX() + 0.9, b.getZ() + 0.9, rod ? (s.locked() ? ROD : 0xFF5A4410) : EMPTY, edge, here ? 1f : 0.6f);
                float[] c = map(b.getX() + 0.5, b.getZ() + 0.5);
                if (scale >= 9 && c[0] > mx0 && c[0] < mx1 && c[1] > my0 && c[1] < my1) {
                    d.layer();
                    float ns = scale * 0.05f;
                    d.center(Component.literal(String.valueOf(i + 1)), c[0], c[1] - 3.5f * ns, ns, scale * 0.8f, rod ? GREEN : DIM);
                }
            }
        }
        BigMachineBlockEntity dock = null;
        int slot = -1;
        boolean docked = false;
        for (BigMachineBlockEntity m : rbmk) {
            boolean plant = RbmkPlant.handles(m.machine()) && !m.machine().isRbmkPool();
            for (int i = 0, n = RbmkSites.count(m); i < n; i++) {
                BlockPos b = RbmkSites.cell(m, i);
                boolean full = RbmkSites.full(level, m, i), here = under < 0 && Math.floor(hx) == b.getX() && Math.floor(hz) == b.getZ();
                if (here) {
                    dock = m;
                    slot = i;
                    docked = full;
                }
                int fill = full ? channel(m, i, level.getGameTime()) : EMPTY;
                int edge = here ? CYAN : full ? fill : EDGE;
                byte[] fv = m.rbmkFuel();
                if (full && m.machine().isRbmk() && i < fv.length && fv[i] > 0 && fv[i] < 100) {
                    rect(d, b.getX() + 0.1, b.getZ() + 0.1, b.getX() + 0.9, b.getZ() + 0.9, 0xFF9AA2A6, edge, here ? 1f : 0.6f);
                    float[] s = screen(b.getX() + 0.1, b.getZ() + 0.1, b.getX() + 0.9, b.getZ() + 0.9);
                    float ew = Math.min(w(here ? 1f : 0.6f), Math.min(s[2] - s[0], s[3] - s[1]) / 2);
                    clip(d, s[0] + ew, s[3] - ew - (s[3] - s[1] - 2 * ew) * fv[i] / 100f, s[2] - ew, s[3] - ew, fill);
                } else rect(d, b.getX() + 0.1, b.getZ() + 0.1, b.getX() + 0.9, b.getZ() + 0.9, fill, edge, here ? 1f : 0.6f);
                float[] c = map(b.getX() + 0.5, b.getZ() + 0.5);
                if (!plant && scale >= 9 && c[0] > mx0 && c[0] < mx1 && c[1] > my0 && c[1] < my1) {
                    d.layer();
                    float ns = scale * 0.05f;
                    d.center(Component.literal(String.valueOf(i + 1)), c[0], c[1] - 3.5f * ns, ns, scale * 0.8f, !full ? DIM : (fill >> 16 & 0xFF) + (fill >> 8 & 0xFF) + (fill & 0xFF) > 300 ? GLASS : GREEN);
                }
            }
        }
        RodShaft[] shafts = at == null ? new RodShaft[0] : at.shafts();
        int[] dBox = box(dock != null ? dock : at != null ? at : rbmk.get(0));
        d.layer();

        double bx0 = crane.column(0).getX() + 0.5 + rd.getStepX() * offB, bz0 = crane.column(0).getZ() + 0.5 + rd.getStepZ() * offB;
        double bx1 = bx0 + sd.getStepX() * crane.span(), bz1 = bz0 + sd.getStepZ() * crane.span();
        double half = 0.5;
        rectClip(d, Math.min(bx0, bx1) - half * Math.abs(rd.getStepX()), Math.min(bz0, bz1) - half * Math.abs(rd.getStepZ()),
                Math.max(bx0, bx1) + half * Math.abs(rd.getStepX()), Math.max(bz0, bz1) + half * Math.abs(rd.getStepZ()), BRIDGE);
        d.layer();
        float[] hp = map(hx, hz);
        float px = Math.max(mx0, Math.min(mx1, hp[0])), py = Math.max(my0, Math.min(my1, hp[1]));
        float aw = w(0.8f) / 2;
        d.fill(mx0, py - aw, mx1, py + aw, AIM);
        d.fill(px - aw, my0, px + aw, my1, AIM);
        d.layer();
        float r = Math.max(1.6f, scale * 0.42f);
        boolean inside = px == hp[0] && py == hp[1];
        if (crane.holding()) d.fill(px - r, py - r, px + r, py + r, AMBER);
        frame(d, px - r, py - r, px + r, py + r, inside ? CYAN : DIM, Math.max(0.5f, scale * 0.08f));
        d.fill(px - 0.6f, py - 0.6f, px + 0.6f, py + 0.6f, CYAN);
        d.layer();
        BlockPos aim = hov == null ? null : geo.cell(hov[0], hov[1]);
        if (aim != null) rect(d, aim.getX(), aim.getZ(), aim.getX() + 1, aim.getZ() + 1, 0, CYAN, 0.5f);
        if (ctl) {
            d.push(bx, by, u);
            controls(d, crane, 0, 0, hov == null ? -1 : geo.button(hov[0], hov[1]));
            d.pop();
        }
        d.layer();

        Component where;
        int col;
        if (!crane.problem().isEmpty()) {
            where = Component.translatable("gui.nuclearsq.crane.problem." + crane.problem());
            col = AMBER;
        } else if (crane.auto() != 0) {
            where = Component.translatable("gui.nuclearsq.crane.monitor.auto");
            col = CYAN;
        } else if (under >= 0) {
            where = Component.translatable("gui.nuclearsq.crane.monitor.shaft", under + 1);
            col = GREEN;
        } else if (dock != null) {
            BigMachine m = dock.machine();
            where = Component.translatable("gui.nuclearsq.crane.monitor." + (m.isRbmk() ? "channel" : m.isRbmkPool() ? "pool_slot"
                    : m == BigMachine.RBMK_ASSEMBLY_PLANT ? "assembly" : "disassembly"), slot + 1);
            col = GREEN;
        } else {
            where = Component.translatable("gui.nuclearsq.crane.monitor.off");
            col = TermKit.MID;
        }
        Component height;
        if (under >= 0 && shafts[under].headY() >= 0) {
            float gap = hookY - (at.rodBase(shafts[under]).getY() + shafts[under].headY()) - 1;
            height = Component.translatable("gui.nuclearsq.crane.monitor.to_head", fmt(gap));
        } else if (dock != null) {
            int y = RbmkSites.cell(dock, slot).getY();
            boolean plant = RbmkPlant.handles(dock.machine()) && !dock.machine().isRbmkPool();
            height = plant && docked ? Component.translatable("gui.nuclearsq.crane.monitor.to_head", fmt(hookY - (y + RbmkInsert.CELLS - 1) - 1))
                    : Component.translatable("gui.nuclearsq.crane.monitor.height", fmt(hookY - y - (plant ? 0 : 1)));
        } else {
            height = Component.translatable("gui.nuclearsq.crane.monitor.height", fmt(hookY - dBox[4] - 1));
        }
        where = TermKit.mono(where);
        height = TermKit.mono(height);
        if (two) {
            line(d, where, 7, fy, fs, mx1 + 1 - 7, col);
            line(d, height, 7, fy + lh, fs, mx1 + 1 - 7, CYAN);
        } else {
            float hw = d.width(height) * fs;
            d.right(height, mx1 + 1, fy, fs, CYAN);
            line(d, where, 7, fy, fs, mx1 + 1 - 7 - hw - 6, col);
        }
        d.pop();
        d.end();
    }

    private void controls(PanelDraw d, CraneEndBlockEntity c, float bx, float by, int hover) {
        String k = "gui.nuclearsq.crane.monitor.";
        mid(d, TermKit.mono(Component.translatable(k + "move")), bx + CTL_W / 2, by, 0.6f, CTL_W, GREEN);
        mid(d, TermKit.mono(Component.translatable(k + "hook")), bx + CTL_W / 2, by + 52, 0.6f, CTL_W, GREEN);
        Component[] label = {Component.literal("\u25B2"), Component.literal("\u25C0"), Component.literal("\u25A0"), Component.literal("\u25B6"),
                Component.literal("\u25BC"), Component.literal("\u25B2"), Component.literal("\u25BC"),
                Component.translatable(k + (c.auto() != 0 ? "auto" : c.holding() ? "release" : "grab")),
                Component.translatable(k + "free"), Component.translatable(k + "grid"), Component.literal("\u2261")};
        for (int i = 0; i < BTN.length; i++) {
            float x0 = bx + BTN[i][0], y0 = by + BTN[i][1], x1 = bx + BTN[i][2], y1 = by + BTN[i][3];
            boolean opt = i == 8 || i == 9;
            int col = i == 2 ? DIM : i == 7 && c.holding() || i == 10 && c.listing() ? AMBER : opt ? CYAN : GREEN;
            boolean active = i == 8 && !c.grid() || i == 9 && c.grid() || i == 7 && c.auto() != 0 || i == 10 && c.listing();
            boolean inv = i == hover || active;
            if (inv) d.fill(x0, y0, x1, y1, i == hover ? col : (col & 0x00FFFFFF) | 0xB0000000);
            else frame(d, x0, y0, x1, y1, opt ? TermKit.MID : col, 1f);
            Component t = TermKit.mono(label[i]);
            float ls = fit(d, t, i < 7 || i == 10 ? 1f : i == 7 ? 0.8f : 0.7f, x1 - x0 - 3);
            d.center(t, (x0 + x1) / 2, (y0 + y1) / 2 - 3.5f * ls, ls, x1 - x0 - 3, inv ? GLASS : opt ? TermKit.MID : col);
        }
    }

    private static float fit(PanelDraw d, Component c, float s, float max) {
        int w = Math.max(1, d.width(c));
        return w * s <= max ? s : Math.max(s * 0.7f, max / w);
    }

    private static void line(PanelDraw d, Component c, float x, float y, float s, float max, int argb) {
        float ls = fit(d, c, s, max);
        d.textFit(c, x, y + 3.5f * (s - ls), ls, max, argb);
    }

    private static void mid(PanelDraw d, Component c, float cx, float y, float s, float max, int argb) {
        float ls = fit(d, c, s, max);
        d.center(c, cx, y + 3.5f * (s - ls), ls, max, argb);
    }

    private static float depth(BlockState st) {
        return st.getBlock() instanceof CraneMonitorBlock b && !b.panel ? 1f : 3 / 16f;
    }

    private static float[] screen(BlockState st, ScreenGrid.Layout l, Vec3 hit) {
        Direction facing = st.getValue(DataPanelBlock.FACING);
        Matrix4f m = new Matrix4f().translate(0.5f, 0.5f, 0.5f).rotateY((float) Math.toRadians(-facing.toYRot()))
                .translate(-0.5f, 0.5f, -0.5f + depth(st) + 0.002f).scale(1 / 64f, -1 / 64f, 1 / 64f).translate(0, -(l.h() - 1) * 64, 0);
        Vector3f v = m.invert().transformPosition(new Vector3f((float) (hit.x - l.origin().getX()), (float) (hit.y - l.origin().getY()),
                (float) (hit.z - l.origin().getZ())));
        return new float[] {v.x, v.y};
    }

    public static boolean click(BlockPos pos, Vec3 hit) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return false;
        ScreenGrid.Layout l = CraneMonitorBlock.layout(level, pos);
        Geo g = GEO.get(l.origin());
        if (g == null || !(level.getBlockState(l.origin()).getBlock() instanceof CraneMonitorBlock)) return false;
        float[] p = screen(level.getBlockState(l.origin()), l, hit);
        int b = g.button(p[0], p[1]);
        BlockPos o = l.origin();
        CraneMonitorPayload msg = switch (b) {
            case 0 -> new CraneMonitorPayload(o, CraneMonitorPayload.MOVE, g.fwd().get3DDataValue(), 0);
            case 1 -> new CraneMonitorPayload(o, CraneMonitorPayload.MOVE, g.right().getOpposite().get3DDataValue(), 0);
            case 2 -> new CraneMonitorPayload(o, CraneMonitorPayload.STOP, 0, 0);
            case 3 -> new CraneMonitorPayload(o, CraneMonitorPayload.MOVE, g.right().get3DDataValue(), 0);
            case 4 -> new CraneMonitorPayload(o, CraneMonitorPayload.MOVE, g.fwd().getOpposite().get3DDataValue(), 0);
            case 5 -> new CraneMonitorPayload(o, CraneMonitorPayload.HOOK, -1, 0);
            case 6 -> new CraneMonitorPayload(o, CraneMonitorPayload.HOOK, 1, 0);
            case 7 -> new CraneMonitorPayload(o, CraneMonitorPayload.GRAB, 0, 0);
            case 8 -> new CraneMonitorPayload(o, CraneMonitorPayload.MODE, 0, 0);
            case 9 -> new CraneMonitorPayload(o, CraneMonitorPayload.MODE, 1, 0);
            case 10 -> new CraneMonitorPayload(o, CraneMonitorPayload.LIST, 0, 0);
            default -> {
                BlockPos c = g.cell(p[0], p[1]);
                yield c == null ? null : new CraneMonitorPayload(o, CraneMonitorPayload.MAP, c.getX(), c.getZ());
            }
        };
        if (msg == null) return false;
        PacketDistributor.sendToServer(msg);
        return true;
    }

    private static int channel(BigMachineBlockEntity m, int i, long time) {
        boolean core = m.machine().isRbmk();
        byte[] v = core ? m.rbmkView() : m.machine().isRbmkPool() ? m.poolView() : new byte[0];
        int at = core ? i * 3 : i;
        if (v.length <= at + (core ? 1 : 0)) return ROD;
        int b = v[at] & 0xFF, type = !core && (b & 16) != 0 ? RbmkCore.BROKEN : b & 7;
        return switch (type) {
            case RbmkCore.GRAPHITE -> 0xFF2E3236;
            case RbmkCore.FUEL -> core && (b & 8) != 0 ? RbmkScreen.heatColor((v[at + 1] & 0xFF) * 8f) : 0xFF9AA2A6;
            case RbmkCore.CONTROL -> 0xFFF2D23C;
            case RbmkCore.SCRAM -> 0xFFE0443A;
            case RbmkCore.SENSOR -> 0xFF4A8CE8;
            case RbmkCore.BROKEN -> (time / 10) % 2 == 0 ? 0xFFFF40FF : 0xFF300030;
            default -> ROD;
        };
    }

    private static String fmt(float v) {
        return String.format(Locale.ROOT, "%.1f", Math.max(0f, v));
    }

    private static int[] box(BigMachineBlockEntity m) {
        BigMachine bm = m.machine();
        BlockPos a = bm.structure.world(m.getBlockPos(), m.formedRot(), 0, 0, 0);
        BlockPos b = bm.structure.world(m.getBlockPos(), m.formedRot(), bm.w - 1, bm.h - 1, bm.d - 1);
        return new int[] {Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()),
                Math.max(a.getY(), b.getY())};
    }

    private static boolean rail(Level level, BlockPos p, Direction.Axis axis) {
        if (!level.isLoaded(p)) return false;
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof CraneRailBlock && s.getValue(CraneRailBlock.AXIS) == axis;
    }

    private static int[] craneBox(Level level, CraneEndBlockEntity c) {
        int now = (int) level.getGameTime(), at = c.bridgePos();
        int[] r = RAILS.get(c.id());
        if (r == null || r[0] != at || now - r[3] < 0 || now - r[3] >= 20) {
            Direction rd = c.railDir();
            BlockPos a = c.getBlockPos().below(), b = a.relative(c.spanDir(), c.span());
            int up = 0, down = 0;
            while (up < 256 && rail(level, a.relative(rd, up + 1), rd.getAxis()) && rail(level, b.relative(rd, up + 1), rd.getAxis())) up++;
            while (down < 256 && rail(level, a.relative(rd, -down - 1), rd.getAxis()) && rail(level, b.relative(rd, -down - 1), rd.getAxis())) down++;
            int s = rd.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : -1;
            int e1 = at + s * up, e2 = at - s * down;
            r = new int[] {at, Math.min(e1, e2), Math.max(e1, e2), now};
            RAILS.put(c.id(), r);
        }
        BlockPos m = c.getBlockPos(), p = m.relative(c.spanDir(), c.span());
        if (c.railDir().getAxis() == Direction.Axis.X)
            return new int[] {r[1], Math.min(m.getZ(), p.getZ()), r[2], Math.max(m.getZ(), p.getZ()), 0};
        return new int[] {Math.min(m.getX(), p.getX()), r[1], Math.max(m.getX(), p.getX()), r[2], 0};
    }

    private void frameField(PanelDraw d, CraneEndBlockEntity c, int[] area, float fs) {
        float x0 = mx0 - 1, y0 = my0 - 1, x1 = mx1 + 1, y1 = my1 + 1;
        frame(d, x0, y0, x1, y1, TermKit.MID, 0.8f);
        d.layer();
        int len = (c.railDir().getAxis() == Direction.Axis.X ? area[2] - area[0] : area[3] - area[1]) + 1;
        float max = x1 - x0 - 8;
        Component t = TermKit.mono(Component.literal("[ ").append(Component.translatable("gui.nuclearsq.crane.monitor.field", c.span() + 1, len)).append(" ]"));
        if (d.width(t) * fs * 0.85f > max) t = TermKit.mono(Component.literal("[ " + (c.span() + 1) + " x " + len + " ]"));
        float ls = fit(d, t, fs, max), tw = Math.min(max, d.width(t) * ls);
        d.fill(x0 + 3, y0 - 2.5f * ls, x0 + 5 + tw, y0 + 2.5f * ls, GLASS);
        d.layer();
        d.textFit(t, x0 + 4, y0 - 3.5f * ls, ls, max, GREEN);
    }

    private float w(float base) {
        return Math.min(Math.max(base, stroke), 2.5f);
    }

    private void rails(PanelDraw d, CraneEndBlockEntity c, int[] area) {
        BlockPos m = c.getBlockPos(), p = m.relative(c.spanDir(), c.span());
        for (BlockPos e : new BlockPos[] {m, p}) {
            if (c.railDir().getAxis() == Direction.Axis.X) rect(d, area[0], e.getZ() + 0.3, area[2] + 1, e.getZ() + 0.7, HULL_EDGE, HULL_EDGE, 0);
            else rect(d, e.getX() + 0.3, area[1], e.getX() + 0.7, area[3] + 1, HULL_EDGE, HULL_EDGE, 0);
        }
    }

    private float[] map(double x, double z) {
        double rx = x - cx, rz = z - cz;
        double sr = rx * right.getStepX() + rz * right.getStepZ();
        double sf = rx * fwd.getStepX() + rz * fwd.getStepZ();
        return new float[] {ox + (float) sr * scale, oy - (float) sf * scale};
    }

    private float[] screen(double x0, double z0, double x1, double z1) {
        float[] a = map(x0, z0), b = map(x1, z1);
        return new float[] {Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[0], b[0]), Math.max(a[1], b[1])};
    }

    private void rect(PanelDraw d, double x0, double z0, double x1, double z1, int fill, int edge, float w) {
        float[] s = screen(x0, z0, x1, z1);
        clip(d, s[0], s[1], s[2], s[3], fill);
        if (w <= 0) return;
        w = Math.min(w(w), Math.min(s[2] - s[0], s[3] - s[1]) / 2);
        clip(d, s[0], s[1], s[2], s[1] + w, edge);
        clip(d, s[0], s[3] - w, s[2], s[3], edge);
        clip(d, s[0], s[1] + w, s[0] + w, s[3] - w, edge);
        clip(d, s[2] - w, s[1] + w, s[2], s[3] - w, edge);
    }

    private void clip(PanelDraw d, float x0, float y0, float x1, float y1, int argb) {
        float a = Math.max(mx0, x0), b = Math.max(my0, y0), c = Math.min(mx1, x1), e = Math.min(my1, y1);
        if (c > a && e > b) d.fill(a, b, c, e, argb);
    }

    private void rectClip(PanelDraw d, double x0, double z0, double x1, double z1, int argb) {
        float[] s = screen(x0, z0, x1, z1);
        float a = Math.max(mx0, s[0]), b = Math.max(my0, s[1]), c = Math.min(mx1, s[2]), e = Math.min(my1, s[3]);
        if (c > a && e > b) d.fill(a, b, c, e, argb);
    }

    private void frame(PanelDraw d, float x0, float y0, float x1, float y1, int argb, float w) {
        w = Math.min(w(w), Math.min(x1 - x0, y1 - y0) / 2);
        d.fill(x0, y0, x1, y0 + w, argb);
        d.fill(x0, y1 - w, x1, y1, argb);
        d.fill(x0, y0 + w, x0 + w, y1 - w, argb);
        d.fill(x1 - w, y0 + w, x1, y1 - w, argb);
    }
}
