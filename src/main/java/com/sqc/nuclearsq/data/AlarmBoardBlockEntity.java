package com.sqc.nuclearsq.data;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class AlarmBoardBlockEntity extends BlockEntity {
    public static final int PERIOD = 20;

    public record Field(BlockPos pos, Component name, int state, Component stateText, boolean fresh) {}

    private List<Field> fields = List.of();
    private final Map<BlockPos, Integer> acked = new HashMap<>();
    private boolean linked;
    private CompoundTag lastSync = new CompoundTag();

    public AlarmBoardBlockEntity(BlockPos pos, BlockState state) {
        super(DataRegistry.ALARM_BE.get(), pos, state);
    }

    public List<Field> fields() {
        return fields;
    }

    public boolean linked() {
        return linked;
    }

    public int fresh() {
        int n = 0;
        for (Field f : fields) if (f.fresh()) n++;
        return n;
    }

    public static int rank(int state) {
        return state == DataSource.ALARM ? 2 : state == DataSource.WARN ? 1 : 0;
    }

    public static List<Field> evaluate(List<DataSource> net, Map<BlockPos, Integer> acked) {
        List<Field> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (DataSource s : net) {
            int r = rank(s.state());
            seen.add(s.pos());
            if (r == 0) acked.remove(s.pos());
            else if (acked.getOrDefault(s.pos(), 0) > r) acked.put(s.pos(), r);
            out.add(new Field(s.pos(), s.name(), s.state(), s.stateText(), r > acked.getOrDefault(s.pos(), 0)));
        }
        acked.keySet().retainAll(seen);
        out.sort(Comparator.comparingInt((Field f) -> f.fresh() ? 0 : 1).thenComparingInt(f -> -rank(f.state()))
                .thenComparingInt(f -> f.state() == DataSource.OFF ? 1 : 0));
        return out;
    }

    public static int acknowledge(List<Field> fields, Map<BlockPos, Integer> acked) {
        int n = 0;
        for (Field f : fields) {
            if (!f.fresh()) continue;
            acked.put(f.pos(), rank(f.state()));
            n++;
        }
        return n;
    }

    public int acknowledge() {
        int n = acknowledge(fields, acked);
        if (n > 0) refresh();
        return n;
    }

    public void serverTick() {
        if (level == null || level.getGameTime() % PERIOD != 0) return;
        refresh();
    }

    public void refresh() {
        if (level == null) return;
        ScreenGrid.Layout l = AlarmBoardBlock.layout(level, worldPosition);
        if (l.origin().equals(worldPosition)) {
            List<DataSource> net = DataNet.scan(level, l.cells());
            linked = !net.isEmpty();
            fields = evaluate(net, acked);
            ring(l.cells(), fresh() > 0);
        } else {
            linked = false;
            fields = List.of();
            acked.clear();
        }
        CompoundTag tag = new CompoundTag();
        write(tag, level.registryAccess());
        if (tag.equals(lastSync)) return;
        lastSync = tag;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void ring(List<BlockPos> cells, boolean on) {
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof AlarmBoardBlock && s.getValue(AlarmBoardBlock.RING) != on)
                level.setBlock(p, s.setValue(AlarmBoardBlock.RING, on), Block.UPDATE_ALL);
        }
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Field f : fields) {
            CompoundTag c = new CompoundTag();
            c.put("pos", NbtUtils.writeBlockPos(f.pos()));
            c.putString("name", Component.Serializer.toJson(f.name(), registries));
            c.putInt("state", f.state());
            c.putString("stateText", Component.Serializer.toJson(f.stateText(), registries));
            c.putBoolean("fresh", f.fresh());
            list.add(c);
        }
        tag.put("fields", list);
        tag.putBoolean("linked", linked);
        ListTag ack = new ListTag();
        for (Map.Entry<BlockPos, Integer> e : acked.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.put("pos", NbtUtils.writeBlockPos(e.getKey()));
            c.putInt("rank", e.getValue());
            ack.add(c);
        }
        tag.put("acked", ack);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        List<Field> out = new ArrayList<>();
        for (Tag e : tag.getList("fields", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            out.add(new Field(NbtUtils.readBlockPos(c, "pos").orElse(BlockPos.ZERO), DataInstrumentBlockEntity.json(c.getString("name"), registries),
                    c.getInt("state"), DataInstrumentBlockEntity.json(c.getString("stateText"), registries), c.getBoolean("fresh")));
        }
        fields = out;
        linked = tag.getBoolean("linked");
        acked.clear();
        for (Tag e : tag.getList("acked", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            NbtUtils.readBlockPos(c, "pos").ifPresent(p -> acked.put(p, c.getInt("rank")));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
