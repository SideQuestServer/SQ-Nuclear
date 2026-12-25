package com.sqc.nuclearsq.data.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class PanelTex {
    static final int DIRECT = 0, QUAD = 1, QUAD_REC = 2, DIRECT_REC = 3;
    private static final float[] RES_TEXELS = {4f, 2f, 6f, 10f, 16f};
    private static final int[] RES_SIDE = {1024, 512, 2048, 4096, 4096};
    private static final int MAX_ENTRIES = 64, REC_PER_FRAME = 4;
    private static final long FORGET_NS = 10_000_000_000L;
    private static final Map<Object, Entry> ENTRIES = new HashMap<>();
    private static final ArrayDeque<Integer> FREE = new ArrayDeque<>();
    private static final List<Slot> SLOTS = new ArrayList<>();
    private static final List<Entry> PENDING = new ArrayList<>();
    private static ByteBufferBuilder bytes;
    private static int recBudget = REC_PER_FRAME;
    private static float aniso = -1;
    private static final RenderType FILL = RenderType.create("nuclearsq_panel_tex_fill", DefaultVertexFormat.POSITION_COLOR_LIGHTMAP,
            VertexFormat.Mode.QUADS, 1536, false, true, RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> Minecraft.getInstance().gameRenderer.getShader("rendertype_text_background")))
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(RenderStateShard.LIGHTMAP)
                    .createCompositeState(false));

    private PanelTex() {}

    interface Op {
        void draw(MultiBufferSource.BufferSource bs, Font font);

        int hash();
    }

    record Fill(Matrix4f m, float x0, float y0, float x1, float y1, float z, int argb) implements Op {
        public void draw(MultiBufferSource.BufferSource bs, Font font) {
            VertexConsumer vc = bs.getBuffer(FILL);
            vc.addVertex(m, x0, y0, z).setColor(argb).setLight(PanelDraw.FULL_BRIGHT);
            vc.addVertex(m, x0, y1, z).setColor(argb).setLight(PanelDraw.FULL_BRIGHT);
            vc.addVertex(m, x1, y1, z).setColor(argb).setLight(PanelDraw.FULL_BRIGHT);
            vc.addVertex(m, x1, y0, z).setColor(argb).setLight(PanelDraw.FULL_BRIGHT);
        }

        public int hash() {
            int h = m.hashCode();
            h = 31 * h + Float.floatToIntBits(x0);
            h = 31 * h + Float.floatToIntBits(y0);
            h = 31 * h + Float.floatToIntBits(x1);
            h = 31 * h + Float.floatToIntBits(y1);
            return 31 * h + argb;
        }
    }

    record Txt(Matrix4f m, FormattedCharSequence s, float x, int argb) implements Op {
        public void draw(MultiBufferSource.BufferSource bs, Font font) {
            font.drawInBatch(s, x, 0, argb, false, m, bs, Font.DisplayMode.NORMAL, 0, PanelDraw.FULL_BRIGHT);
        }

        public int hash() {
            int[] h = {31 * m.hashCode() + argb + Float.floatToIntBits(x)};
            s.accept((i, style, cp) -> {
                h[0] = 31 * h[0] + cp;
                return true;
            });
            return h[0];
        }
    }

    private static final class Slot extends AbstractTexture {
        final ResourceLocation location;

        Slot(int n) {
            location = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "panel_tex/" + n);
        }

        void use(int glId) {
            this.id = glId;
        }

        @Override
        public void load(ResourceManager manager) {}

        @Override
        public void setFilter(boolean blur, boolean mipmap) {
            super.setFilter(true, true);
        }

        @Override
        public void releaseId() {
            this.id = -1;
        }
    }

    static final class Entry {
        final int slot;
        TextureTarget target;
        float cw, ch;
        int res;
        long recAt, usedAt;
        int hash;
        boolean ready;
        List<Op> ops;

        Entry(int slot) {
            this.slot = slot;
        }

        ResourceLocation location() {
            return SLOTS.get(slot).location;
        }
    }

    static Entry entry(Object key) {
        return ENTRIES.get(key);
    }

    static int mode(Object key, Matrix4f m, float cw, float ch, int res) {
        Minecraft mc = Minecraft.getInstance();
        float texels = texels(cw, ch, res);
        Vector3f c = m.transformPosition(cw / 2, ch / 2, 0, new Vector3f());
        float dist = Math.max(0.05f, c.length());
        float unit = m.getColumn(0, new Vector3f()).length();
        float fov = mc.options.fov().get();
        float ppu = mc.getWindow().getHeight() / (2f * (float) Math.tan(Math.toRadians(fov) / 2)) * unit / dist;
        Entry e = ENTRIES.get(key);
        if (ppu > texels) return DIRECT;
        long now = System.nanoTime();
        if (e == null) {
            if (ENTRIES.size() >= MAX_ENTRIES || recBudget <= 0) return DIRECT;
            e = new Entry(slot());
            ENTRIES.put(key, e);
        }
        e.usedAt = now;
        boolean sized = e.target != null && e.cw == cw && e.ch == ch && e.res == res;
        if (!sized) e.ready = false;
        long every = dist < 12 ? 100_000_000L : dist < 32 ? 250_000_000L : dist < 64 ? 500_000_000L : 1_000_000_000L;
        boolean due = !e.ready || now - e.recAt >= every;
        if (!due || recBudget <= 0 || e.ops != null) return e.ready ? QUAD : DIRECT;
        recBudget--;
        e.recAt = now;
        e.cw = cw;
        e.ch = ch;
        e.res = res;
        return e.ready ? QUAD_REC : DIRECT_REC;
    }

    static void submit(Object key, List<Op> ops) {
        Entry e = ENTRIES.get(key);
        if (e == null) return;
        int h = 1;
        for (Op op : ops) h = 31 * h + op.hash();
        h = 31 * h + Float.floatToIntBits(e.cw) * 7 + Float.floatToIntBits(e.ch) + e.res * 131;
        if (e.ready && h == e.hash) return;
        e.hash = h;
        e.ops = ops;
        PENDING.add(e);
    }

    static float texels(float cw, float ch, int res) {
        float max = RES_TEXELS[Math.floorMod(res, RES_TEXELS.length)];
        int side = RES_SIDE[Math.floorMod(res, RES_SIDE.length)];
        return Math.min(max, Math.min(side / cw, side / ch));
    }

    private static int slot() {
        Integer free = FREE.poll();
        if (free != null) return free;
        Slot s = new Slot(SLOTS.size());
        SLOTS.add(s);
        Minecraft.getInstance().getTextureManager().register(s.location, s);
        return SLOTS.size() - 1;
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Pre event) {
        recBudget = REC_PER_FRAME;
        long now = System.nanoTime();
        for (Iterator<Entry> it = ENTRIES.values().iterator(); it.hasNext();) {
            Entry e = it.next();
            if (now - e.usedAt < FORGET_NS) continue;
            free(e);
            it.remove();
        }
        if (PENDING.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (bytes == null) bytes = new ByteBufferBuilder(1 << 18);
        MultiBufferSource.BufferSource bs = MultiBufferSource.immediate(bytes);
        float fogStart = RenderSystem.getShaderFogStart();
        RenderSystem.backupProjectionMatrix();
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        try {
            for (Entry e : PENDING) {
                if (e.ops == null || !ENTRIES.containsValue(e)) continue;
                draw(e, bs, mc.font);
            }
        } finally {
            PENDING.clear();
            mc.gameRenderer.lightTexture().turnOffLightLayer();
            RenderSystem.setShaderFogStart(fogStart);
            mv.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    private static void draw(Entry e, MultiBufferSource.BufferSource bs, Font font) {
        float t = texels(e.cw, e.ch, e.res);
        int w = Math.max(1, (int) Math.ceil(e.cw * t)), h = Math.max(1, (int) Math.ceil(e.ch * t));
        if (e.target == null) {
            e.target = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            e.target.setClearColor(0f, 0f, 0f, 0f);
            mip(e);
        } else if (e.target.width != w || e.target.height != h) {
            e.target.resize(w, h, Minecraft.ON_OSX);
            mip(e);
        }
        SLOTS.get(e.slot).use(e.target.getColorTextureId());
        e.target.clear(Minecraft.ON_OSX);
        e.target.bindWrite(true);
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, e.cw, e.ch, 0, -1000, 1000), VertexSorting.ORTHOGRAPHIC_Z);
        List<Op> ops = e.ops;
        e.ops = null;
        for (Op op : ops) {
            op.draw(bs, font);
            bs.endBatch();
        }
        e.target.unbindWrite();
        GlStateManager._bindTexture(e.target.getColorTextureId());
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        e.ready = true;
    }

    private static void mip(Entry e) {
        int levels = 31 - Integer.numberOfLeadingZeros(Math.max(e.target.width, e.target.height));
        GlStateManager._bindTexture(e.target.getColorTextureId());
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels);
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, levels);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        if (aniso < 0) aniso = GL.getCapabilities().GL_EXT_texture_filter_anisotropic
                ? Math.min(8f, GL11.glGetFloat(EXTTextureFilterAnisotropic.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT)) : 0f;
        if (aniso > 1f) GL11.glTexParameterf(GL11.GL_TEXTURE_2D, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, aniso);
    }

    private static void free(Entry e) {
        if (e.target != null) e.target.destroyBuffers();
        e.target = null;
        e.ops = null;
        SLOTS.get(e.slot).use(-1);
        FREE.add(e.slot);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        RenderSystem.recordRenderCall(() -> {
            ENTRIES.values().forEach(PanelTex::free);
            ENTRIES.clear();
            PENDING.clear();
        });
    }
}
