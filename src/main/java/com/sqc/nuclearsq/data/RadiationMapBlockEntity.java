package com.sqc.nuclearsq.data;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class RadiationMapBlockEntity extends BlockEntity {
    public static final int PERIOD = 20;

    public record Point(BlockPos pos, Component name, double rate, double threshold) {
        public boolean alarm() {
            return threshold > 0 && rate > threshold;
        }
    }

    private List<Point> points = List.of();
    private boolean net;
    private CompoundTag lastSync = new CompoundTag();

    public RadiationMapBlockEntity(BlockPos pos, BlockState state) {
        super(DataRegistry.RADIATION_MAP_BE.get(), pos, state);
    }

    public List<Point> points() { return points; }
    public boolean net() { return net; }

    public static String usv(double svH) {
        return DataValue.number(Math.round(svH * 1e7) / 10.0) + " µSv/h";
    }

    @Nullable
    public Point hottest() {
        Point best = null;
        for (Point p : points) if (best == null || p.rate() > best.rate()) best = p;
        return best;
    }

    public static List<Point> collect(List<DataSource> list) {
        List<Point> out = new ArrayList<>();
        for (DataSource s : list) {
            DataValue v = s.value("dose_rate");
            if (v != null) out.add(new Point(s.pos(), s.name(), v.value(), v.max()));
        }
        return out;
    }

    public void serverTick() {
        if (level == null || level.getGameTime() % PERIOD != Math.floorMod(worldPosition.asLong(), PERIOD)) return;
        if (!RadiationMapBlock.layout(level, worldPosition).origin().equals(worldPosition)) return;
        refresh();
    }

    public void refresh() {
        if (level == null) return;
        List<DataSource> list = DataNet.scan(level, RadiationMapBlock.layout(level, worldPosition).cells());
        net = !list.isEmpty();
        points = collect(list);
        CompoundTag tag = new CompoundTag();
        write(tag, level.registryAccess());
        if (tag.equals(lastSync)) return;
        lastSync = tag;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("net", net);
        ListTag list = new ListTag();
        for (Point p : points) {
            CompoundTag c = new CompoundTag();
            c.putLong("pos", p.pos().asLong());
            c.putString("name", Component.Serializer.toJson(p.name(), registries));
            c.putDouble("rate", p.rate());
            c.putDouble("threshold", p.threshold());
            list.add(c);
        }
        tag.put("points", list);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        net = tag.getBoolean("net");
        List<Point> out = new ArrayList<>();
        for (Tag e : tag.getList("points", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            out.add(new Point(BlockPos.of(c.getLong("pos")), DataInstrumentBlockEntity.json(c.getString("name"), registries),
                    c.getDouble("rate"), c.getDouble("threshold")));
        }
        points = out;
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
