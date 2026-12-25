package com.sqc.nuclearsq.data;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.BigPortBlockEntity;
import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.transport.ConduitSide;
import com.sqc.nuclearsq.transport.FlowValveBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FlowDiagramBlockEntity extends BlockEntity {
    public static final int PERIOD = 20, MAX_NODES = 24, MAX_EDGES = 64, MAX_PIPES = 4096;

    public record Node(Component name, int state, int layer, int row) {}

    public record Edge(int from, int to, int kind, int flow) {}

    public record Link(BlockPos from, BlockPos to, int kind, int flow) {}

    private List<Node> nodes = List.of();
    private List<Edge> edges = List.of();
    private boolean net;
    private CompoundTag lastSync = new CompoundTag();

    public FlowDiagramBlockEntity(BlockPos pos, BlockState state) {
        super(DataRegistry.FLOW_DIAGRAM_BE.get(), pos, state);
    }

    public List<Node> nodes() { return nodes; }
    public List<Edge> edges() { return edges; }
    public boolean net() { return net; }

    public int layers() {
        int n = 0;
        for (Node x : nodes) n = Math.max(n, x.layer() + 1);
        return n;
    }

    public int rows() {
        int n = 0;
        for (Node x : nodes) n = Math.max(n, x.row() + 1);
        return n;
    }

    public static List<Link> links(Level level, BigMachineBlockEntity m) {
        List<Link> out = new ArrayList<>();
        if (!m.isFormed()) return out;
        for (BigMachine.Port p : m.machine().ports) {
            if (!p.kind().isFluid() || !p.name().endsWith("_out")) continue;
            BlockPos start = m.portPos(p);
            if (start == null) continue;
            Set<BlockPos> seen = new HashSet<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            seen.add(start);
            queue.add(start);
            while (!queue.isEmpty() && seen.size() <= MAX_PIPES) {
                BlockPos pos = queue.poll();
                ConduitBlockEntity c = level.getBlockEntity(pos) instanceof ConduitBlockEntity cc ? cc : null;
                for (Direction d : Direction.values()) {
                    if (c != null && (c.side(d) == ConduitSide.NONE || c.fluidSide(d) == null)) continue;
                    BlockPos n = FlowValveBlockEntity.through(level, pos.relative(d), d);
                    if (n == null || seen.contains(n)) continue;
                    BlockEntity be = level.getBlockEntity(n);
                    if (be instanceof ConduitBlockEntity o) {
                        if (o.fluidSide(d.getOpposite()) != null && o.side(d.getOpposite()) != ConduitSide.NONE) {
                            seen.add(n);
                            queue.add(n);
                        }
                        continue;
                    }
                    if (c == null || !(be instanceof BigPortBlockEntity pe)) continue;
                    seen.add(n);
                    BigMachineBlockEntity t = pe.findController();
                    if (t == null || t == m || !t.isFormed()) continue;
                    int flow = Math.max(m.portFlow(p.name()), pe.portName() == null ? 0 : t.portFlow(pe.portName()));
                    out.add(new Link(m.getBlockPos(), t.getBlockPos(), p.kind().ordinal(), flow));
                }
            }
        }
        return out;
    }

    public static List<Node> layout(List<DataSource> list, List<Edge> edges) {
        int n = list.size();
        int[] layer = layers(n, edges);
        Map<Integer, Integer> rows = new HashMap<>();
        List<Node> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int r = rows.merge(layer[i], 1, Integer::sum) - 1;
            DataSource s = list.get(i);
            out.add(new Node(s.name(), s.state(), layer[i], r));
        }
        return out;
    }

    public static int[] layers(int n, List<Edge> edges) {
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i < n; i++) next.add(new ArrayList<>());
        int[] in = new int[n];
        for (Edge e : edges) {
            if (!next.get(e.from()).contains(e.to())) next.get(e.from()).add(e.to());
        }
        byte[] mark = new byte[n];
        List<int[]> forward = new ArrayList<>();
        for (int s = 0; s < n; s++) dfs(s, next, mark, forward);
        for (int[] f : forward) in[f[1]]++;
        int[] layer = new int[n];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int i = 0; i < n; i++) if (in[i] == 0) q.add(i);
        while (!q.isEmpty()) {
            int i = q.poll();
            for (int[] f : forward) {
                if (f[0] != i) continue;
                layer[f[1]] = Math.max(layer[f[1]], layer[i] + 1);
                if (--in[f[1]] == 0) q.add(f[1]);
            }
        }
        return layer;
    }

    private static void dfs(int i, List<List<Integer>> next, byte[] mark, List<int[]> forward) {
        if (mark[i] != 0) return;
        mark[i] = 1;
        for (int j : next.get(i)) {
            if (mark[j] == 1) continue;
            forward.add(new int[] {i, j});
            dfs(j, next, mark, forward);
        }
        mark[i] = 2;
    }

    public void serverTick() {
        if (level == null || level.getGameTime() % PERIOD != Math.floorMod(worldPosition.asLong(), PERIOD)) return;
        if (!FlowDiagramBlock.layout(level, worldPosition).origin().equals(worldPosition)) return;
        refresh();
    }

    public void refresh() {
        if (level == null) return;
        List<DataSource> list = DataNet.scan(level, FlowDiagramBlock.layout(level, worldPosition).cells());
        net = !list.isEmpty();
        List<DataSource> machines = new ArrayList<>();
        Map<BlockPos, Integer> index = new HashMap<>();
        for (DataSource s : list) {
            if (machines.size() >= MAX_NODES) break;
            if (level.getBlockEntity(s.pos()) instanceof BigMachineBlockEntity m && m.isFormed() && !index.containsKey(s.pos())) {
                index.put(s.pos(), machines.size());
                machines.add(s);
            }
        }
        List<Edge> es = new ArrayList<>();
        for (DataSource s : machines) {
            if (!(level.getBlockEntity(s.pos()) instanceof BigMachineBlockEntity m)) continue;
            for (Link l : links(level, m)) {
                Integer to = index.get(l.to());
                if (to == null || es.size() >= MAX_EDGES) continue;
                Edge e = new Edge(index.get(l.from()), to, l.kind(), l.flow());
                if (!es.contains(e)) es.add(e);
            }
        }
        edges = es;
        nodes = layout(machines, es);
        CompoundTag tag = new CompoundTag();
        write(tag, level.registryAccess());
        if (tag.equals(lastSync)) return;
        lastSync = tag;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void write(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("net", net);
        ListTag ns = new ListTag();
        for (Node x : nodes) {
            CompoundTag c = new CompoundTag();
            c.putString("name", Component.Serializer.toJson(x.name(), registries));
            c.putByte("state", (byte) x.state());
            c.putByte("layer", (byte) x.layer());
            c.putByte("row", (byte) x.row());
            ns.add(c);
        }
        tag.put("nodes", ns);
        ListTag es = new ListTag();
        for (Edge e : edges) {
            CompoundTag c = new CompoundTag();
            c.putByte("from", (byte) e.from());
            c.putByte("to", (byte) e.to());
            c.putByte("kind", (byte) e.kind());
            c.putInt("flow", e.flow());
            es.add(c);
        }
        tag.put("edges", es);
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
        List<Node> ns = new ArrayList<>();
        for (Tag t : tag.getList("nodes", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ns.add(new Node(DataInstrumentBlockEntity.json(c.getString("name"), registries), c.getByte("state"), c.getByte("layer"), c.getByte("row")));
        }
        List<Edge> es = new ArrayList<>();
        for (Tag t : tag.getList("edges", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int f = c.getByte("from"), to = c.getByte("to");
            if (f >= 0 && to >= 0 && f < ns.size() && to < ns.size()) es.add(new Edge(f, to, c.getByte("kind"), c.getInt("flow")));
        }
        nodes = ns;
        edges = es;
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
