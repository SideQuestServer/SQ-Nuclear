package com.sqc.nuclearsq.data;

import java.util.Arrays;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class TrendRecorderBlockEntity extends BlockEntity {
    public static final int CHANNELS = 4, SLOTS = 60, PERIOD = 20, RANGES = 3;
    public static final int[] STEP = {1, 10, 60};

    public static final class Channel {
        boolean on;
        @Nullable
        BlockPos source;
        String key = "";
        boolean linked;
        Component name = Component.empty();
        Component label = Component.empty();
        String text = "";
        double max;
        double value;
        final float[][] buf = new float[RANGES][SLOTS];

        Channel(boolean on) {
            this.on = on;
            clear();
        }

        void clear() {
            for (float[] b : buf) Arrays.fill(b, Float.NaN);
        }

        public boolean on() { return on; }
        public boolean linked() { return linked; }
        public Component name() { return name; }
        public Component label() { return label; }
        public String text() { return text; }
        public double max() { return max; }

        public float at(int range, int head, int i) {
            return buf[range][Math.floorMod(head - SLOTS + i, SLOTS)];
        }
    }

    private final Channel[] channels = new Channel[CHANNELS];
    private final int[] head = new int[RANGES], count = new int[RANGES];
    private int range;
    private long secs;
    private boolean net;

    public TrendRecorderBlockEntity(BlockPos pos, BlockState state) {
        super(DataRegistry.TREND_BE.get(), pos, state);
        for (int i = 0; i < CHANNELS; i++) channels[i] = new Channel(i == 0);
    }

    public Channel channel(int i) { return channels[i]; }
    public int range() { return range; }
    public int head() { return head[range]; }
    public int count() { return count[range]; }
    public boolean net() { return net; }

    public void serverTick() {
        if (level == null || level.getGameTime() % PERIOD != Math.floorMod(worldPosition.asLong(), PERIOD)) return;
        ScreenGrid.Layout l = TrendRecorderBlock.layout(level, worldPosition);
        if (!l.origin().equals(worldPosition)) return;
        secs++;
        List<DataSource> list = DataNet.scan(level, l.cells());
        boolean changed = read(list);
        boolean pushed = false;
        for (int r = 0; r < RANGES; r++) {
            if (secs % STEP[r] != 0) continue;
            for (Channel c : channels) c.buf[r][head[r]] = c.linked ? (float) c.value : Float.NaN;
            head[r] = (head[r] + 1) % SLOTS;
            count[r] = Math.min(SLOTS, count[r] + 1);
            if (r == range) pushed = true;
        }
        if (changed || pushed) sync();
    }

    private boolean read(List<DataSource> list) {
        boolean changed = net != !list.isEmpty();
        net = !list.isEmpty();
        for (Channel c : channels) {
            DataSource s = null;
            if (c.on) for (DataSource x : list) if (x.pos().equals(c.source)) s = x;
            if (c.on && s == null && c.source == null && !list.isEmpty()) {
                s = list.get(0);
                c.source = s.pos();
            }
            DataValue v = null;
            if (s != null) {
                v = s.value(c.key);
                if (v == null) {
                    List<DataValue> values = DataDisplay.order(s);
                    if (!values.isEmpty()) {
                        v = values.get(0);
                        c.key = v.key();
                    }
                }
            }
            boolean linked = v != null;
            Component name = s == null ? Component.empty() : s.name(), label = v == null ? Component.empty() : v.label();
            String text = v == null ? "" : v.text();
            double max = v == null ? 0 : v.max();
            if (linked != c.linked || !name.equals(c.name) || !label.equals(c.label) || !text.equals(c.text) || max != c.max) changed = true;
            c.linked = linked;
            c.name = name;
            c.label = label;
            c.text = text;
            c.max = max;
            c.value = v == null ? 0 : v.value();
        }
        return changed;
    }

    public void refresh() {
        if (level == null) return;
        read(DataNet.scan(level, TrendRecorderBlock.layout(level, worldPosition).cells()));
        sync();
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public void cycleRange(int dir) {
        range = Math.floorMod(range + dir, RANGES);
        if (level != null) sync();
    }

    public void cycleSource(int ch, int dir) {
        if (level == null || ch < 0 || ch >= CHANNELS) return;
        List<DataSource> list = DataNet.scan(level, TrendRecorderBlock.layout(level, worldPosition).cells());
        Channel c = channels[ch];
        int i = 0;
        if (c.on) for (int k = 0; k < list.size(); k++) if (list.get(k).pos().equals(c.source)) i = k + 1;
        int next = Math.floorMod(i + dir, list.size() + 1);
        c.on = next > 0;
        c.source = next > 0 ? list.get(next - 1).pos() : null;
        c.key = "";
        c.clear();
        read(list);
        sync();
    }

    public void cycleKey(int ch, int dir) {
        if (level == null || ch < 0 || ch >= CHANNELS) return;
        Channel c = channels[ch];
        DataSource s = c.on && c.source != null ? DataNet.find(level, TrendRecorderBlock.layout(level, worldPosition).cells(), c.source) : null;
        if (s == null) return;
        List<DataValue> values = DataDisplay.order(s);
        if (values.isEmpty()) return;
        int vi = 0;
        for (int i = 0; i < values.size(); i++) if (values.get(i).key().equals(c.key)) vi = i;
        c.key = values.get(Math.floorMod(vi + dir, values.size())).key();
        c.clear();
        refresh();
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries, boolean all) {
        tag.putInt("range", range);
        tag.putLong("secs", secs);
        tag.putBoolean("net", net);
        tag.putIntArray("head", head.clone());
        tag.putIntArray("count", count.clone());
        for (int i = 0; i < CHANNELS; i++) {
            Channel c = channels[i];
            CompoundTag t = new CompoundTag();
            t.putBoolean("on", c.on);
            if (c.source != null) t.put("source", NbtUtils.writeBlockPos(c.source));
            t.putString("key", c.key);
            t.putBoolean("linked", c.linked);
            t.putString("name", Component.Serializer.toJson(c.name, registries));
            t.putString("label", Component.Serializer.toJson(c.label, registries));
            t.putString("text", c.text);
            t.putDouble("max", c.max);
            for (int r = 0; r < RANGES; r++) {
                if (!all && r != range) continue;
                int[] bits = new int[SLOTS];
                for (int k = 0; k < SLOTS; k++) bits[k] = Float.floatToIntBits(c.buf[r][k]);
                t.putIntArray("buf" + r, bits);
            }
            tag.put("ch" + i, t);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries, true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        range = Math.floorMod(tag.getInt("range"), RANGES);
        secs = tag.getLong("secs");
        net = tag.getBoolean("net");
        int[] h = tag.getIntArray("head"), n = tag.getIntArray("count");
        for (int r = 0; r < RANGES; r++) {
            head[r] = r < h.length ? Math.floorMod(h[r], SLOTS) : 0;
            count[r] = r < n.length ? Math.min(SLOTS, Math.max(0, n[r])) : 0;
        }
        for (int i = 0; i < CHANNELS; i++) {
            if (!tag.contains("ch" + i)) continue;
            CompoundTag t = tag.getCompound("ch" + i);
            Channel c = channels[i];
            c.on = t.getBoolean("on");
            c.source = NbtUtils.readBlockPos(t, "source").orElse(null);
            c.key = t.getString("key");
            c.linked = t.getBoolean("linked");
            c.name = DataInstrumentBlockEntity.json(t.getString("name"), registries);
            c.label = DataInstrumentBlockEntity.json(t.getString("label"), registries);
            c.text = t.getString("text");
            c.max = t.getDouble("max");
            for (int r = 0; r < RANGES; r++) {
                int[] bits = t.getIntArray("buf" + r);
                if (bits.length != SLOTS) continue;
                for (int k = 0; k < SLOTS; k++) c.buf[r][k] = Float.intBitsToFloat(bits[k]);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        write(tag, registries, false);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
