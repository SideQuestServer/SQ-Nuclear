package com.sqc.nuclearsq.data;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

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

public class ControlWallBlockEntity extends BlockEntity {
    public static final int LINES = 3, PERIOD = 20, ALL = 0, ONE = 1, ROWS = 4;

    public record Line(Component label, String text, float frac, boolean scaled) {}

    public record Tile(BlockPos pos, Component name, int state, Component stateText, List<Line> lines) {}

    private List<Tile> tiles = List.of();
    private CompoundTag lastSync = new CompoundTag();
    private int view = ALL;
    @Nullable
    private BlockPos source;
    private final String[] keys = {"", "", "", ""};

    public ControlWallBlockEntity(BlockPos pos, BlockState state) {
        super(DataRegistry.WALL_BE.get(), pos, state);
    }

    public List<Tile> tiles() {
        return tiles;
    }

    public int view() {
        return view;
    }

    @Nullable
    public BlockPos source() {
        return source;
    }

    public String key(int row) {
        return keys[row];
    }

    public void setOne(@Nullable BlockPos source, String[] keys) {
        view = ONE;
        this.source = source;
        for (int i = 0; i < ROWS; i++) this.keys[i] = i < keys.length && keys[i] != null ? keys[i] : "";
        setChanged();
    }

    public void serverTick() {
        if (level == null || level.getGameTime() % PERIOD != 0) return;
        refresh();
    }

    public void refresh() {
        if (level == null) return;
        ControlWallBlock.Layout l = ControlWallBlock.originCandidate(level, worldPosition) ? ControlWallBlock.layout(level, worldPosition) : null;
        List<Tile> now = new ArrayList<>();
        if (l != null && l.origin().equals(worldPosition) && view == ONE) {
            Tile t = one(DataNet.scan(level, l.cells()));
            if (t != null) now.add(t);
        } else if (l != null && l.origin().equals(worldPosition)) {
            ComputeNet.Status c = ComputeNet.status(level, l.cells(), l.origin());
            if (!c.served()) now.add(ComputeNet.tile(worldPosition, c));
            else {
                DataNet.Result r = DataNet.scanChecked(level, l.cells());
                if (r.capped()) now.add(DataNet.capTile(worldPosition));
                for (DataSource s : r.sources()) now.add(tile(s, LINES));
            }
        }
        tiles = now;
        CompoundTag tag = new CompoundTag();
        write(tag, level.registryAccess());
        if (tag.equals(lastSync)) return;
        lastSync = tag;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Nullable
    private Tile one(List<DataSource> net) {
        DataSource s = null;
        for (DataSource c : net) if (c.pos().equals(source)) s = c;
        if (s == null && source == null && !net.isEmpty()) {
            s = net.get(0);
            source = s.pos();
        }
        if (s == null) return null;
        List<DataValue> first = s.display(ROWS);
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < ROWS; i++) {
            DataValue v = s.value(keys[i]);
            if (v == null && i < first.size()) {
                v = first.get(i);
                keys[i] = v.key();
            }
            lines.add(v == null ? new Line(Component.empty(), "", 0, false) : new Line(v.label(), v.text(), v.frac(), v.max() > 0));
        }
        return new Tile(s.pos(), s.name(), s.state(), s.stateText(), lines);
    }

    public void cycleView() {
        view = view == ALL ? ONE : ALL;
        refresh();
    }

    public void cycleSource(int dir) {
        ControlWallBlock.Layout l = level == null ? null : ControlWallBlock.layout(level, worldPosition);
        if (l == null) return;
        List<DataSource> net = DataNet.scan(level, l.cells());
        if (net.isEmpty()) return;
        int si = 0;
        for (int i = 0; i < net.size(); i++) if (net.get(i).pos().equals(source)) si = i;
        source = net.get(Math.floorMod(si + dir, net.size())).pos();
        java.util.Arrays.fill(keys, "");
        refresh();
    }

    public void cycleKey(int row, int dir) {
        ControlWallBlock.Layout l = level == null ? null : ControlWallBlock.layout(level, worldPosition);
        DataSource s = l == null || source == null ? null : DataNet.find(level, l.cells(), source);
        if (s == null) return;
        List<DataValue> values = DataDisplay.order(s);
        if (values.isEmpty()) return;
        int vi = 0;
        for (int i = 0; i < values.size(); i++) if (values.get(i).key().equals(keys[row])) vi = i;
        keys[row] = values.get(Math.floorMod(vi + dir, values.size())).key();
        refresh();
    }

    public static Tile tile(DataSource s, int max) {
        List<Line> lines = new ArrayList<>();
        for (DataValue v : s.display(max)) lines.add(new Line(v.label(), v.text(), v.frac(), v.max() > 0));
        return new Tile(s.pos(), s.name(), s.state(), s.stateText(), lines);
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("tiles", writeTiles(tiles, registries));
        tag.putInt("view", view);
        if (source != null) tag.put("source", NbtUtils.writeBlockPos(source));
        for (int i = 0; i < ROWS; i++) tag.putString("key" + i, keys[i]);
    }

    public static ListTag writeTiles(List<Tile> tiles, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Tile t : tiles) {
            CompoundTag c = new CompoundTag();
            c.put("pos", NbtUtils.writeBlockPos(t.pos()));
            c.putString("name", Component.Serializer.toJson(t.name(), registries));
            c.putInt("state", t.state());
            c.putString("stateText", Component.Serializer.toJson(t.stateText(), registries));
            ListTag lines = new ListTag();
            for (Line ln : t.lines()) {
                CompoundTag lc = new CompoundTag();
                lc.putString("label", Component.Serializer.toJson(ln.label(), registries));
                lc.putString("text", ln.text());
                lc.putFloat("frac", ln.frac());
                lc.putBoolean("scaled", ln.scaled());
                lines.add(lc);
            }
            c.put("lines", lines);
            list.add(c);
        }
        return list;
    }

    public static List<Tile> readTiles(ListTag list, HolderLookup.Provider registries) {
        List<Tile> out = new ArrayList<>();
        for (Tag e : list) {
            CompoundTag c = (CompoundTag) e;
            List<Line> lines = new ArrayList<>();
            for (Tag le : c.getList("lines", Tag.TAG_COMPOUND)) {
                CompoundTag lc = (CompoundTag) le;
                lines.add(new Line(DataInstrumentBlockEntity.json(lc.getString("label"), registries), lc.getString("text"),
                        lc.getFloat("frac"), lc.getBoolean("scaled")));
            }
            out.add(new Tile(NbtUtils.readBlockPos(c, "pos").orElse(BlockPos.ZERO),
                    DataInstrumentBlockEntity.json(c.getString("name"), registries), c.getInt("state"),
                    DataInstrumentBlockEntity.json(c.getString("stateText"), registries), lines));
        }
        return out;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tiles = readTiles(tag.getList("tiles", Tag.TAG_COMPOUND), registries);
        view = tag.getInt("view") == ONE ? ONE : ALL;
        source = NbtUtils.readBlockPos(tag, "source").orElse(null);
        for (int i = 0; i < ROWS; i++) keys[i] = tag.getString("key" + i);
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
