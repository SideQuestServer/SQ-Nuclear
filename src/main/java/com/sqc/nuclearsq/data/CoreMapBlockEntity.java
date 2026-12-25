package com.sqc.nuclearsq.data;

import java.util.ArrayList;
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

public class CoreMapBlockEntity extends BlockEntity {
    public static final int PERIOD = 20, VIEWS = 3, HEAT = 0, FUEL = 1, RODS = 2;

    @Nullable
    private BlockPos source;
    private int view;
    private boolean net;
    private Component name = Component.empty();
    private int state = DataSource.OFF;
    @Nullable
    private CoreMap map;
    private CompoundTag lastSync = new CompoundTag();

    public CoreMapBlockEntity(BlockPos pos, BlockState state) {
        super(DataRegistry.CORE_MAP_BE.get(), pos, state);
    }

    public int view() { return view; }
    public boolean net() { return net; }
    public Component name() { return name; }
    public int state() { return state; }
    @Nullable public CoreMap map() { return map; }

    public static List<DataSource> cores(List<DataSource> list) {
        List<DataSource> out = new ArrayList<>();
        for (DataSource s : list) if (s.coreMap() != null) out.add(s);
        return out;
    }

    public void serverTick() {
        if (level == null || level.getGameTime() % PERIOD != Math.floorMod(worldPosition.asLong(), PERIOD)) return;
        if (!CoreMapBlock.layout(level, worldPosition).origin().equals(worldPosition)) return;
        refresh();
    }

    public void refresh() {
        if (level == null) return;
        List<DataSource> list = DataNet.scan(level, CoreMapBlock.layout(level, worldPosition).cells());
        net = !list.isEmpty();
        List<DataSource> cores = cores(list);
        DataSource s = null;
        for (DataSource c : cores) if (c.pos().equals(source)) s = c;
        if (s == null && !cores.isEmpty()) {
            s = cores.get(0);
            source = s.pos();
        }
        map = s == null ? null : s.coreMap();
        name = s == null ? Component.empty() : s.name();
        state = s == null ? DataSource.OFF : s.state();
        CompoundTag tag = new CompoundTag();
        write(tag, level.registryAccess());
        if (tag.equals(lastSync)) return;
        lastSync = tag;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public void cycleSource(int dir) {
        if (level == null) return;
        List<DataSource> cores = cores(DataNet.scan(level, CoreMapBlock.layout(level, worldPosition).cells()));
        if (cores.isEmpty()) return;
        int i = -1;
        for (int k = 0; k < cores.size(); k++) if (cores.get(k).pos().equals(source)) i = k;
        source = cores.get(Math.floorMod(i + dir, cores.size())).pos();
        refresh();
    }

    public void cycleView(int dir) {
        view = Math.floorMod(view + dir, VIEWS);
        lastSync = new CompoundTag();
        refresh();
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries) {
        if (source != null) tag.put("source", NbtUtils.writeBlockPos(source));
        tag.putInt("view", view);
        tag.putBoolean("net", net);
        tag.putString("name", Component.Serializer.toJson(name, registries));
        tag.putInt("state", state);
        if (map != null) tag.put("map", map.write());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        source = NbtUtils.readBlockPos(tag, "source").orElse(null);
        view = Math.floorMod(tag.getInt("view"), VIEWS);
        net = tag.getBoolean("net");
        name = DataInstrumentBlockEntity.json(tag.getString("name"), registries);
        state = tag.getInt("state");
        map = tag.contains("map") ? CoreMap.read(tag.getCompound("map")) : null;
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
