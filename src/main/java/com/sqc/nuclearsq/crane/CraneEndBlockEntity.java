package com.sqc.nuclearsq.crane;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.reactor.FuelRodBlock;
import com.sqc.nuclearsq.reactor.FuelRodHeadBlock;
import com.sqc.nuclearsq.reactor.ReactorProps;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.energy.EnergyStorage;

public class CraneEndBlockEntity extends BlockEntity {
    public static final int MIN_SPAN = 3, MAX_SPAN = 64, MAX_DEPTH = 48, STEP_TICKS = 4, FE_PER_TICK = 3000, LOAD_FE = 6000, HOLD_FE = 400, STEP_COST = FE_PER_TICK * STEP_TICKS;
    public static final int BUFFER = 500000, RANGE = 128, ROD_CELLS = FuelRodHeadBlock.ROD_BLOCKS + 1;
    public static final int BRIDGE = 0, TROLLEY = 1, HOOK = 2, GRAB = 3, MODE = 4;
    public static final int AUTO_GRAB = 1, AUTO_DROP = 2, AUTO_UP = 3;
    public static final float SPEED = 0.1f;
    static boolean MOVING;
    private static final Map<UUID, GlobalPos> SERVER = new HashMap<>(), CLIENT = new HashMap<>();

    private static final class CraneEnergy extends EnergyStorage {
        CraneEnergy() {
            super(BUFFER, 8000, 0);
        }

        void consume(int fe) {
            energy = Math.max(0, energy - fe);
        }

        void set(int fe) {
            energy = Math.max(0, Math.min(capacity, fe));
        }
    }

    private final CraneEnergy energy = new CraneEnergy();
    @Nullable
    private UUID id;
    private boolean formed, master, rodLoad;
    private int span, trolley = 1, depth, moveAxis = -1, moveDir, cooldown, velAxis = -1, velDir;
    private long lastCmd;
    private boolean grid;
    private final float[] off = new float[3];
    private final int[] lastDir = new int[3];
    private Direction.Axis spanAxis = Direction.Axis.X;
    private String problem = "";
    private int targetT = -1, targetD = -1, targetB = Integer.MIN_VALUE;
    private int auto, autoD, autoHome;
    private boolean list;
    private int listDepth;
    @Nullable
    private BlockPos listGoal, lowerAt;
    private boolean helpers, checked;
    private ItemStack head = ItemStack.EMPTY;
    private final List<BlockState> load = new ArrayList<>();
    private final List<CompoundTag> loadTags = new ArrayList<>();

    public CraneEndBlockEntity(BlockPos pos, BlockState state) {
        super(CraneRegistry.END_BE.get(), pos, state);
    }

    @Nullable
    public CraneEndBlockEntity masterEnd() {
        return !formed ? null : master ? this : masterBe();
    }

    public int bridgePos() {
        return railDir().getAxis() == Direction.Axis.X ? worldPosition.getX() : worldPosition.getZ();
    }

    public ItemStack head() {
        return head;
    }

    public static boolean isHead(ItemStack stack) {
        return stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof FuelRodHeadBlock;
    }

    public ItemStack takeHead() {
        if (head.isEmpty() || !load.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = head;
        head = ItemStack.EMPTY;
        sync();
        return out;
    }

    public boolean holding() {
        return !load.isEmpty();
    }

    private int moveCost() {
        return holding() ? LOAD_FE : FE_PER_TICK;
    }

    public int auto() {
        return auto;
    }

    public boolean listing() {
        return list;
    }

    public Component toggleList() {
        if (list) {
            stopList();
            return Component.translatable("message.nuclearsq.crane.list_off");
        }
        if (level == null || !formed || !master || auto != 0) return Component.translatable("message.nuclearsq.crane.list_busy");
        int n = 0;
        for (BigMachineBlockEntity b : sites()) if (b.machine().isRbmk() && b.rbmk() != null) n += b.rbmkDesk().marked().cardinality();
        if (n == 0) return Component.translatable("message.nuclearsq.crane.list_none");
        list = true;
        listDepth = depth;
        listGoal = null;
        problem = "";
        moveAxis = -1;
        sync();
        return Component.translatable("message.nuclearsq.crane.list_on", n);
    }

    private void stopList() {
        list = false;
        listGoal = null;
        sync();
    }

    private int[] area() {
        Direction rd = railDir();
        BlockPos a = worldPosition.below(), b = a.relative(spanDir(), span);
        int up = 0, down = 0;
        while (up < 256 && railAt(a.relative(rd, up + 1), rd.getAxis()) && railAt(b.relative(rd, up + 1), rd.getAxis())) up++;
        while (down < 256 && railAt(a.relative(rd, -down - 1), rd.getAxis()) && railAt(b.relative(rd, -down - 1), rd.getAxis())) down++;
        int at = bridgePos(), sg = rd.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : -1;
        int e1 = at + sg * up, e2 = at - sg * down;
        BlockPos p = worldPosition.relative(spanDir(), span);
        if (rd.getAxis() == Direction.Axis.X)
            return new int[] {Math.min(e1, e2), Math.min(worldPosition.getZ(), p.getZ()), Math.max(e1, e2), Math.max(worldPosition.getZ(), p.getZ())};
        return new int[] {Math.min(worldPosition.getX(), p.getX()), Math.min(e1, e2), Math.max(worldPosition.getX(), p.getX()), Math.max(e1, e2)};
    }

    private boolean railAt(BlockPos p, Direction.Axis axis) {
        if (level == null || !level.isLoaded(p)) return false;
        BlockState st = level.getBlockState(p);
        return st.getBlock() instanceof CraneRailBlock && st.getValue(CraneRailBlock.AXIS) == axis;
    }

    private List<BigMachineBlockEntity> sites() {
        int[] a = area();
        return level == null ? List.of() : com.sqc.nuclearsq.machine.big.RbmkSites.in(level, a[0], a[1], a[2], a[3]);
    }

    private int trolleyAt(BlockPos p) {
        Direction sd = spanDir();
        return (p.getX() - worldPosition.getX()) * sd.getStepX() + (p.getZ() - worldPosition.getZ()) * sd.getStepZ();
    }

    private boolean reach(BlockPos p, int[] a) {
        int t = trolleyAt(p);
        return t >= 1 && t <= span - 1 && p.getX() >= a[0] && p.getX() <= a[2] && p.getZ() >= a[1] && p.getZ() <= a[3];
    }

    private void goTo(BlockPos p) {
        targetB = railDir().getAxis() == Direction.Axis.X ? p.getX() : p.getZ();
        targetT = trolleyAt(p);
        setChanged();
    }

    @Nullable
    private com.sqc.nuclearsq.machine.big.RbmkInsert heldInsert() {
        if (load.isEmpty() || rodLoad || !com.sqc.nuclearsq.machine.big.RbmkInsertBlock.column(load)) return null;
        return loadTags.isEmpty() || !loadTags.get(0).contains("insert") ? com.sqc.nuclearsq.machine.big.RbmkInsert.fresh(load.get(0).getValue(com.sqc.nuclearsq.machine.big.RbmkInsertBlock.KIND))
                : com.sqc.nuclearsq.machine.big.RbmkInsert.load(loadTags.get(0).getCompound("insert"));
    }

    @Nullable
    private BlockPos nearest(List<BlockPos> ps) {
        BlockPos h = hookPos(), best = null;
        long bd = Long.MAX_VALUE;
        for (BlockPos p : ps) {
            long dx = p.getX() - h.getX(), dz = p.getZ() - h.getZ(), d = dx * dx + dz * dz;
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    private record Jobs(List<BlockPos> spent, List<BlockPos> empty, List<BlockPos> pool, List<BlockPos> fresh, boolean plant) {}

    private Jobs jobs() {
        Jobs j = new Jobs(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), false);
        if (level == null) return j;
        int[] a = area();
        long now = level.getGameTime();
        boolean plant = false;
        for (BigMachineBlockEntity b : com.sqc.nuclearsq.machine.big.RbmkSites.in(level, a[0], a[1], a[2], a[3])) {
            if (b.machine().isRbmk()) {
                com.sqc.nuclearsq.machine.big.RbmkCore c = b.rbmk();
                if (c == null || c.started()) continue;
                java.util.BitSet m = b.rbmkDesk().marked();
                for (int i = m.nextSetBit(0); i >= 0 && i < c.N; i = m.nextSetBit(i + 1)) {
                    BlockPos cell = b.rbmkCell(i);
                    if (!reach(cell, a) || c.sinking(i, now)) continue;
                    com.sqc.nuclearsq.machine.big.RbmkInsert ins = c.peek(i);
                    if (ins != null && (ins.spent() || ins.broken())) j.spent().add(cell);
                    else if (ins == null && !com.sqc.nuclearsq.machine.big.RbmkInsertBlock.column(level, cell.above(com.sqc.nuclearsq.machine.big.RbmkInsert.CELLS))) j.empty().add(cell);
                }
            } else if (b.machine().isRbmkPool()) {
                for (int i = 0; i < com.sqc.nuclearsq.machine.big.RbmkSites.count(b); i++) {
                    BlockPos cell = com.sqc.nuclearsq.machine.big.RbmkSites.cell(b, i);
                    if (reach(cell, a) && !com.sqc.nuclearsq.machine.big.RbmkSites.full(level, b, i)) j.pool().add(cell);
                }
            } else if (b.machine() == com.sqc.nuclearsq.machine.big.BigMachine.RBMK_ASSEMBLY_PLANT) {
                BlockPos sp = com.sqc.nuclearsq.machine.big.RbmkPlant.spot(b);
                if (!reach(sp, a)) continue;
                plant = true;
                if (com.sqc.nuclearsq.machine.big.RbmkSites.full(level, b, 0)) j.fresh().add(sp);
            }
        }
        return new Jobs(j.spent(), j.empty(), j.pool(), j.fresh(), plant);
    }

    private void listStep() {
        if (level == null || auto != 0 || moveAxis >= 0 || targetT >= 0 || targetD >= 0 || targetB != Integer.MIN_VALUE || off[BRIDGE] != 0 || off[TROLLEY] != 0 || off[HOOK] != 0) return;
        if (!problem.isEmpty() && !"power".equals(problem)) {
            stopList();
            return;
        }
        if (lowerAt != null) {
            com.sqc.nuclearsq.machine.big.RbmkDock.lower(level, lowerAt);
            lowerAt = null;
            setChanged();
        }
        if (depth != listDepth) {
            targetD = listDepth;
            return;
        }
        BlockPos h = hookPos();
        if (listGoal != null && h.getX() == listGoal.getX() && h.getZ() == listGoal.getZ()) {
            BlockPos g = listGoal;
            listGoal = null;
            boolean fill = holding() && heldInsert() != null && com.sqc.nuclearsq.machine.big.RbmkShell.find(level, g) != null;
            center();
            if (!startAuto()) {
                setProblem("no_target");
                stopList();
                return;
            }
            if (!problem.isEmpty()) {
                stopList();
                return;
            }
            if (fill) lowerAt = g.above(com.sqc.nuclearsq.machine.big.RbmkInsert.CELLS);
            return;
        }
        Jobs j = jobs();
        BlockPos next;
        if (holding()) {
            com.sqc.nuclearsq.machine.big.RbmkInsert ins = heldInsert();
            if (ins == null) next = null;
            else next = nearest(ins.spent() || ins.broken() ? j.pool() : j.empty());
        } else if (!j.spent().isEmpty() && !j.pool().isEmpty()) {
            next = nearest(j.spent());
        } else if (!j.empty().isEmpty() && !j.fresh().isEmpty()) {
            next = nearest(j.fresh());
        } else if (!j.empty().isEmpty() && j.plant()) {
            return;
        } else next = null;
        if (next == null) {
            stopList();
            return;
        }
        listGoal = next;
        goTo(next);
    }

    public void setTarget(int axis, int v) {
        if (auto != 0) return;
        if (list) stopList();
        if (axis == TROLLEY) targetT = Math.max(1, Math.min(span - 1, v));
        else if (axis == HOOK) targetD = Math.max(0, Math.min(MAX_DEPTH, v));
        else if (axis == BRIDGE) targetB = v;
        setChanged();
    }

    public void setGrip(boolean on) {
        if (auto == 0 && cooldown == 0 && on == load.isEmpty()) {
            center();
            grab();
        }
    }

    private void center() {
        if (off[BRIDGE] == 0 && off[TROLLEY] == 0 && off[HOOK] == 0) return;
        off[BRIDGE] = off[TROLLEY] = off[HOOK] = 0;
        velAxis = -1;
        syncMotion();
    }

    private Direction wDir() {
        return CraneBridgeBlock.wDir(spanAxis);
    }

    private Map<BlockPos, BlockState> helperCells(BlockPos m, int t, int k0, int k1) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        Direction w = wDir();
        for (int k = Math.max(0, k0); k <= Math.min(span, k1); k++)
            for (int g = 0; g < CraneBridgeBlock.GRID; g++) {
                BlockState st = CraneBridgeBlock.state(span, t, k, g, spanAxis);
                if (st != null) out.put(m.relative(spanDir(), k).relative(w, CraneBridgeBlock.cellW(g)).above(CraneBridgeBlock.cellY(g)), st);
            }
        return out;
    }

    private void refreshHelpers(int k0, int k1) {
        if (level == null || !master) return;
        Map<BlockPos, BlockState> want = helperCells(worldPosition, trolley, k0, k1);
        Direction w = wDir();
        for (int k = Math.max(0, k0); k <= Math.min(span, k1); k++)
            for (int g = 0; g < CraneBridgeBlock.GRID; g++) {
                BlockPos p = worldPosition.relative(spanDir(), k).relative(w, CraneBridgeBlock.cellW(g)).above(CraneBridgeBlock.cellY(g));
                if (!level.isLoaded(p)) continue;
                BlockState cur = level.getBlockState(p), st = want.get(p);
                boolean own = cur.getBlock() instanceof CraneBridgeBlock;
                if (st != null && (cur.isAir() || own && cur != st)) level.setBlock(p, st, 3);
                else if (st == null && own) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
    }

    private void placeHelpers() {
        refreshHelpers(0, span);
        helpers = checked = true;
    }

    private void removeHelpers(BlockPos m) {
        if (level == null) return;
        Direction w = wDir();
        for (int k = 0; k <= span; k++)
            for (int g = 0; g < CraneBridgeBlock.GRID; g++) {
                BlockPos p = m.relative(spanDir(), k).relative(w, CraneBridgeBlock.cellW(g)).above(CraneBridgeBlock.cellY(g));
                if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof CraneBridgeBlock) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        helpers = false;
    }

    private boolean trolleyFree(int t) {
        Map<BlockPos, BlockState> now = helperCells(worldPosition, trolley, t - 1, t + 1), next = helperCells(worldPosition, t, t - 1, t + 1);
        next.entrySet().removeIf(e -> e.getValue() == now.get(e.getKey()));
        return cellsFree(next, worldPosition, column(span));
    }

    private boolean own(BlockPos p) {
        return level != null && level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof CraneBridgeBlock;
    }

    private boolean cellsFree(Map<BlockPos, BlockState> cells, BlockPos m, BlockPos p) {
        if (level == null) return false;
        for (BlockPos c : cells.keySet()) {
            if (c.equals(m) || c.equals(p)) continue;
            if (!level.isLoaded(c)) return false;
            BlockState cs = level.getBlockState(c);
            if (!cs.canBeReplaced() && !(cs.getBlock() instanceof CraneBridgeBlock)) return false;
        }
        return true;
    }

    public boolean formed() {
        return formed;
    }

    public boolean master() {
        return master;
    }

    public int span() {
        return span;
    }

    public int trolley() {
        return trolley;
    }

    public int depth() {
        return depth;
    }

    public List<BlockState> load() {
        return load;
    }

    public String problem() {
        return problem;
    }

    @Nullable
    public UUID id() {
        return id;
    }

    public int stored() {
        return energy.getEnergyStored();
    }

    public boolean grid() {
        return grid;
    }

    public Direction spanDir() {
        return Direction.fromAxisAndDirection(spanAxis, Direction.AxisDirection.POSITIVE);
    }

    public Direction railDir() {
        return Direction.fromAxisAndDirection(spanAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X, Direction.AxisDirection.POSITIVE);
    }

    public EnergyStorage energyAccess() {
        if (formed && !master && level != null && level.getBlockEntity(worldPosition.relative(spanDir(), -span)) instanceof CraneEndBlockEntity m) return m.energy;
        return energy;
    }

    public BlockPos column(int t) {
        return worldPosition.relative(spanDir(), t);
    }

    public BlockPos hookPos() {
        return column(trolley).below(1 + depth);
    }

    public Component statusLine() {
        if (!formed) return Component.translatable("message.nuclearsq.crane.not_formed", MIN_SPAN, MAX_SPAN);
        CraneEndBlockEntity m = master ? this : masterBe();
        if (m == null) return Component.translatable("message.nuclearsq.crane.not_formed", MIN_SPAN, MAX_SPAN);
        return Component.translatable("message.nuclearsq.crane.formed", m.span, m.energy.getEnergyStored(), BUFFER);
    }

    @Nullable
    private CraneEndBlockEntity masterBe() {
        if (level == null) return null;
        return level.getBlockEntity(worldPosition.relative(spanDir(), -span)) instanceof CraneEndBlockEntity m && m.formed && m.master ? m : null;
    }

    @Nullable
    private CraneEndBlockEntity partnerBe() {
        if (level == null) return null;
        return level.getBlockEntity(worldPosition.relative(spanDir(), span)) instanceof CraneEndBlockEntity p && p.formed && !p.master ? p : null;
    }

    @Nullable
    public static CraneEndBlockEntity find(Level level, UUID id) {
        GlobalPos gp = (level.isClientSide ? CLIENT : SERVER).get(id);
        if (gp == null || !gp.dimension().equals(level.dimension()) || !level.isLoaded(gp.pos())) return null;
        return level.getBlockEntity(gp.pos()) instanceof CraneEndBlockEntity c && c.formed && c.master && id.equals(c.id) ? c : null;
    }

    public static List<CraneEndBlockEntity> clientCranes(Level level) {
        List<CraneEndBlockEntity> out = new ArrayList<>();
        for (UUID u : CLIENT.keySet()) {
            CraneEndBlockEntity c = find(level, u);
            if (c != null) out.add(c);
        }
        return out;
    }

    public float motionValue(int axis) {
        return switch (axis) {
            case BRIDGE -> bridgePos() + off[BRIDGE];
            case TROLLEY -> trolley + off[TROLLEY];
            default -> depth + off[HOOK];
        };
    }

    public int velAxis() {
        return velAxis;
    }

    public int velDir() {
        return velDir;
    }

    private void register() {
        if (level == null || id == null || !formed || !master) return;
        (level.isClientSide ? CLIENT : SERVER).put(id, GlobalPos.of(level.dimension(), worldPosition));
    }

    private void unregister() {
        if (level == null || id == null) return;
        Map<UUID, GlobalPos> map = level.isClientSide ? CLIENT : SERVER;
        GlobalPos gp = map.get(id);
        if (gp != null && gp.pos().equals(worldPosition) && gp.dimension().equals(level.dimension())) map.remove(id);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        register();
    }

    @Override
    public void setRemoved() {
        unregister();
        super.setRemoved();
    }

    private boolean free(BlockPos p) {
        return level != null && level.isLoaded(p) && level.getBlockState(p).canBeReplaced();
    }

    private static boolean rail(Level level, BlockPos p, Direction.Axis axis) {
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof CraneRailBlock && s.getValue(CraneRailBlock.AXIS) == axis;
    }

    private void setFormedState(boolean on) {
        if (level == null) return;
        BlockState s = getBlockState();
        if (s.getBlock() instanceof CraneEndBlock && s.getValue(CraneEndBlock.FORMED) != on) level.setBlock(worldPosition, s.setValue(CraneEndBlock.FORMED, on), 3);
    }

    public void tryForm() {
        if (level == null || level.isClientSide || MOVING || formed) return;
        BlockState below = level.getBlockState(worldPosition.below());
        if (!(below.getBlock() instanceof CraneRailBlock)) {
            problem = "no_rail";
            return;
        }
        Direction.Axis railAxis = below.getValue(CraneRailBlock.AXIS);
        Direction.Axis axis = railAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        for (Direction.AxisDirection ad : new Direction.AxisDirection[] {Direction.AxisDirection.NEGATIVE, Direction.AxisDirection.POSITIVE}) {
            Direction d = Direction.fromAxisAndDirection(axis, ad);
            for (int k = 1; k <= MAX_SPAN; k++) {
                BlockPos p = worldPosition.relative(d, k);
                if (!level.isLoaded(p)) break;
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof CraneEndBlock) {
                    if (k >= MIN_SPAN && rail(level, p.below(), railAxis) && level.getBlockEntity(p) instanceof CraneEndBlockEntity other && !other.formed) {
                        if (ad == Direction.AxisDirection.NEGATIVE) other.form(k, axis);
                        else form(k, axis);
                        return;
                    }
                    break;
                }
                if (!s.canBeReplaced()) break;
            }
        }
    }

    private void form(int k, Direction.Axis axis) {
        if (level == null || !(level.getBlockEntity(worldPosition.relative(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE), k)) instanceof CraneEndBlockEntity p)) return;
        if (id == null) id = UUID.randomUUID();
        formed = master = true;
        span = k;
        spanAxis = axis;
        trolley = Math.max(1, Math.min(k - 1, k / 2));
        depth = 0;
        problem = "";
        p.formed = true;
        p.master = false;
        p.span = k;
        p.spanAxis = axis;
        p.id = id;
        setFormedState(true);
        p.setFormedState(true);
        placeHelpers();
        register();
        sync();
        p.sync();
    }

    public void checkRail() {
        if (!formed) {
            tryForm();
            return;
        }
        CraneEndBlockEntity m = master ? this : masterBe();
        if (m == null || !m.valid()) {
            if (m != null) m.unform();
            else unformSelf();
        }
    }

    private boolean valid() {
        if (level == null) return false;
        Direction.Axis railAxis = railDir().getAxis();
        BlockPos p = worldPosition.relative(spanDir(), span);
        return rail(level, worldPosition.below(), railAxis) && (!level.isLoaded(p) || partnerBe() != null && rail(level, p.below(), railAxis));
    }

    private void unformSelf() {
        if (formed) removeHelpers(master ? worldPosition : worldPosition.relative(spanDir(), -span));
        unregister();
        formed = master = false;
        moveAxis = -1;
        setFormedState(false);
        sync();
    }

    private void unform() {
        dropLoad();
        if (!head.isEmpty() && level != null) {
            Block.popResource(level, worldPosition, head);
            head = ItemStack.EMPTY;
        }
        CraneEndBlockEntity p = partnerBe();
        unformSelf();
        if (p != null) p.unformSelf();
    }

    public void broken() {
        if (!formed) return;
        if (master) unform();
        else {
            CraneEndBlockEntity m = masterBe();
            if (m != null) m.unform();
        }
    }

    private void dropLoad() {
        if (level == null || load.isEmpty()) return;
        BlockPos h = hookPos();
        boolean place = true;
        for (int i = 0; i < load.size(); i++) place &= free(h.below(1 + i));
        for (int i = 0; i < load.size(); i++) {
            if (place) put(h.below(1 + i), load.get(i), loadTags.get(i));
            else Block.dropResources(load.get(i), level, h);
        }
        load.clear();
        loadTags.clear();
        rodLoad = false;
    }

    private void put(BlockPos p, BlockState st, CompoundTag tag) {
        if (level == null) return;
        level.setBlock(p, st, rodLoad ? 2 : 3);
        BlockEntity be = level.getBlockEntity(p);
        if (be != null && !tag.isEmpty()) {
            be.loadWithComponents(tag, level.registryAccess());
            be.setChanged();
        }
    }

    public void command(int axis, int dir) {
        if (level == null || !formed || !master || auto != 0) return;
        if (list && (axis == GRAB || axis >= BRIDGE && axis <= HOOK && dir != 0)) stopList();
        if (axis == GRAB) {
            if (cooldown == 0) {
                center();
                if (!startAuto()) grab();
            }
            return;
        }
        if (axis == MODE) {
            if (dir != 0) {
                grid = !grid;
                sync();
            }
            return;
        }
        if (dir == 0 || axis < BRIDGE || axis > HOOK) {
            moveAxis = -1;
            return;
        }
        moveAxis = axis;
        moveDir = dir > 0 ? 1 : -1;
        targetT = targetD = -1;
        targetB = Integer.MIN_VALUE;
        lastCmd = level.getGameTime();
    }

    private void setProblem(String p) {
        if (!problem.equals(p)) {
            problem = p;
            sync();
        }
    }

    void serverTick() {
        if (level == null || !formed || !master) return;
        if (id == null) {
            id = UUID.randomUUID();
            CraneEndBlockEntity p = partnerBe();
            if (p != null) {
                p.id = id;
                p.sync();
            }
            register();
            sync();
        }
        long now = level.getGameTime();
        if (now % 20 == 0 && !valid()) {
            unform();
            return;
        }
        if (moveAxis >= 0 && now - lastCmd > 25) moveAxis = -1;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (!helpers || !checked) placeHelpers();
        if (auto != 0) autoStep();
        if (list) listStep();
        int axis = moveAxis, dir = moveDir;
        boolean snap = false;
        if (axis < 0) {
            int[] cell = {bridgePos(), trolley, depth};
            int[] tgt = {targetB, targetT, targetD};
            for (int a = 0; a < 3 && axis < 0; a++) {
                boolean has = a == BRIDGE ? tgt[a] != Integer.MIN_VALUE : tgt[a] >= 0;
                if (has && tgt[a] != cell[a]) {
                    axis = a;
                    dir = tgt[a] > cell[a] ? 1 : -1;
                } else if (has && off[a] != 0) {
                    axis = a;
                    dir = off[a] > 0 ? -1 : 1;
                    snap = true;
                }
            }
            for (int a = 0; a < 3 && axis < 0; a++)
                if (grid && off[a] != 0) {
                    axis = a;
                    dir = lastDir[a] != 0 ? lastDir[a] : off[a] > 0 ? -1 : 1;
                    snap = true;
                }
            if (axis < 0) {
                targetT = targetD = -1;
                targetB = Integer.MIN_VALUE;
                if (holding()) energy.consume(HOLD_FE);
                halt();
                return;
            }
        }
        if (energy.getEnergyStored() < moveCost()) {
            setProblem("power");
            halt();
            return;
        }
        move(axis, dir, snap);
        if (moveAxis < 0 && !problem.isEmpty()) {
            targetT = targetD = -1;
            targetB = Integer.MIN_VALUE;
        }
    }

    private boolean rodTop(BlockPos p) {
        if (level == null) return false;
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof FuelRodHeadBlock && s.getValue(ReactorProps.ROD_FORMED) && rods(p.below());
    }

    private boolean startAuto() {
        if (level == null) return false;
        BlockPos h = hookPos();
        int n = load.size(), k = 0;
        boolean insert = n > 0 && !rodLoad;
        if (insert && !com.sqc.nuclearsq.machine.big.RbmkInsertBlock.column(load)) return false;
        while (depth + k < MAX_DEPTH && free(h.below(n + 1 + k))) k++;
        if (k == 0) return false;
        BlockPos hit = h.below(n + 1 + k);
        String dock = n == 0 || insert ? dockAt(hit, n == 0) : null;
        if (dock != null) {
            if (!dock.isEmpty()) {
                setProblem(dock);
                return true;
            }
        } else if (insert) {
            setProblem("no_target");
            return true;
        } else if (n == 0) {
            BlockState s = level.getBlockState(hit);
            if (s.getBlock() instanceof FuelRodHeadBlock && (s.getValue(ReactorProps.DRIVEN) || BigMachineBlockEntity.rodClamped(level, hit))) {
                setProblem("clamped");
                return true;
            }
            if (!rodTop(hit)) return false;
        } else {
            int top = h.getY() - 1;
            int[] seat = BigMachineBlockEntity.rodSeat(level, h.getX(), h.getZ(), top);
            if (seat != null) {
                int want = top - seat[0];
                if (want <= 0) return false;
                if (want > k) {
                    setProblem("no_seat");
                    return true;
                }
                k = want;
            } else if (free(hit)) {
                setProblem("no_target");
                return true;
            }
        }
        auto = n == 0 ? AUTO_GRAB : AUTO_DROP;
        autoHome = depth;
        autoD = depth + k;
        targetD = autoD;
        targetT = -1;
        targetB = Integer.MIN_VALUE;
        moveAxis = -1;
        problem = "";
        sync();
        return true;
    }

    @Nullable
    private String dockAt(BlockPos hit, boolean take) {
        if (level == null) return null;
        com.sqc.nuclearsq.machine.big.RbmkShell.Hit ch = com.sqc.nuclearsq.machine.big.RbmkShell.find(level, hit);
        if (ch != null) {
            if (ch.hull().rbmk().started()) return "rbmk_running";
            boolean full = ch.hull().rbmk().type(ch.index()) != com.sqc.nuclearsq.machine.big.RbmkCore.EMPTY;
            return full == take ? "" : take ? null : "slot_full";
        }
        com.sqc.nuclearsq.machine.big.RbmkPlant.PoolHit p = com.sqc.nuclearsq.machine.big.RbmkPlant.findPool(level, hit);
        if (p != null) {
            boolean full = p.be().rbmkPlant().slot(p.index()) != null;
            return full == take ? "" : take ? null : "slot_full";
        }
        if (take) return com.sqc.nuclearsq.machine.big.RbmkInsertBlock.column(level, hit) ? "" : null;
        return com.sqc.nuclearsq.machine.big.RbmkSites.stripAt(level, hit.above()) != null ? "" : null;
    }

    private void autoStep() {
        if (depth == autoD && off[HOOK] == 0) {
            if (auto == AUTO_UP) auto = 0;
            else {
                boolean had = holding();
                grab();
                if (holding() != had) {
                    auto = AUTO_UP;
                    autoD = autoHome;
                    targetD = autoHome;
                } else auto = 0;
            }
            sync();
        } else if (targetD != autoD || !problem.isEmpty() && !"power".equals(problem)) {
            auto = 0;
            targetD = -1;
            sync();
        }
    }

    private void halt() {
        if (velAxis < 0) return;
        velAxis = -1;
        velDir = 0;
        syncMotion();
    }

    private void syncMotion() {
        setChanged();
        if (level instanceof ServerLevel sl) {
            Packet<ClientGamePacketListener> pkt = getUpdatePacket();
            for (ServerPlayer sp : sl.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false)) sp.connection.send(pkt);
        }
    }

    private String check(int axis, int dir) {
        return switch (axis) {
            case BRIDGE -> bridgeCheck(dir);
            case TROLLEY -> trolley + dir < 1 || trolley + dir > span - 1 ? "end"
                    : !columnFree(column(trolley + dir), depth, load.size()) || !trolleyFree(trolley + dir) ? "blocked" : "";
            default -> (dir < 0 ? depth == 0 : depth >= MAX_DEPTH) ? "end" : dir > 0 && !free(hookPos().below(1 + load.size())) ? "blocked" : "";
        };
    }

    private void move(int axis, int dir, boolean snap) {
        if (level == null) return;
        if (axis == HOOK && (off[BRIDGE] != 0 || off[TROLLEY] != 0)) {
            off[BRIDGE] = off[TROLLEY] = 0;
            syncMotion();
        }
        float o = off[axis], n = o + dir * SPEED;
        boolean leaving = o * dir <= 0 && n * dir > 0, stop = false;
        if (o * dir < 0 && n * dir >= 0 && snap) {
            n = 0;
            stop = true;
        } else if (leaving || n * dir > 0.5f) {
            String c = check(axis, dir);
            if (!c.isEmpty()) {
                setProblem(c);
                n = leaving ? 0 : 0.5f * dir;
                stop = true;
                if (n == o) {
                    if (moveAxis < 0) lastDir[axis] = -dir;
                    halt();
                    return;
                }
            }
        }
        boolean changed = !stop && !problem.isEmpty() || velAxis != (stop ? -1 : axis) || velDir != dir;
        if (!stop) problem = "";
        lastDir[axis] = dir;
        energy.consume(moveCost());
        velAxis = stop ? -1 : axis;
        velDir = dir;
        float moved = n - o;
        if (axis != HOOK) {
            Direction w = wDir(), r = axis == BRIDGE ? railDir() : spanDir();
            AABB box = axis == BRIDGE ? AABB.encapsulatingFullBlocks(worldPosition.relative(w, -2), column(span).relative(w, 2).above(4))
                    : AABB.encapsulatingFullBlocks(column(trolley - 1).relative(w, -1).above(2), column(trolley + 1).relative(w, 1).above(4));
            double minY = worldPosition.getY() + (axis == BRIDGE ? 1.0 : 2.8);
            moveRiders(level, level.getEntitiesOfClass(Entity.class, box, e -> !e.isSpectator() && !e.isPassenger() && e.getY() >= minY), r, moved);
        }
        if (n * dir > 0.5f) {
            off[axis] = n - dir;
            if (axis == BRIDGE) {
                moveBridge(dir);
                return;
            }
            if (axis == TROLLEY) {
                trolley += dir;
                refreshHelpers(trolley - 2, trolley + 2);
            } else depth += dir;
            changed = true;
        } else off[axis] = n;
        if (changed || level.getGameTime() % 10 == 0) syncMotion();
    }

    private boolean columnFree(BlockPos col, int d, int n) {
        for (int i = 1; i <= 1 + d + n; i++) if (!free(col.below(i))) return false;
        return true;
    }

    private String bridgeCheck(int dir) {
        if (level == null) return "blocked";
        Direction r = railDir();
        BlockPos m2 = worldPosition.relative(r, dir), p = worldPosition.relative(spanDir(), span), p2 = p.relative(r, dir);
        if (partnerBe() == null) return "blocked";
        if (!rail(level, m2.below(), r.getAxis()) || !rail(level, p2.below(), r.getAxis())) return "end";
        boolean ok = (free(m2) || own(m2)) && (free(p2) || own(p2)) && cellsFree(helperCells(m2, trolley, 0, span), worldPosition, p)
                && columnFree(m2.relative(spanDir(), trolley), depth, load.size());
        return ok ? "" : "blocked";
    }

    private void moveBridge(int dir) {
        if (level == null) return;
        Direction r = railDir();
        BlockPos m2 = worldPosition.relative(r, dir), p = worldPosition.relative(spanDir(), span), p2 = p.relative(r, dir);
        CraneEndBlockEntity pb = partnerBe();
        if (pb == null) return;
        HolderLookup.Provider reg = level.registryAccess();
        CompoundTag mt = saveWithoutMetadata(reg), pt = pb.saveWithoutMetadata(reg);
        BlockState ms = getBlockState(), ps = level.getBlockState(p);
        Level lv = level;
        BlockPos m = worldPosition;
        removeHelpers(m);
        unregister();
        MOVING = true;
        try {
            lv.removeBlockEntity(m);
            lv.setBlock(m, Blocks.AIR.defaultBlockState(), 3);
            lv.removeBlockEntity(p);
            lv.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            lv.setBlock(m2, ms, 3);
            lv.setBlock(p2, ps, 3);
            if (lv.getBlockEntity(p2) instanceof CraneEndBlockEntity np) {
                np.loadWithComponents(pt, reg);
                np.sync();
            }
            if (lv.getBlockEntity(m2) instanceof CraneEndBlockEntity nm) {
                nm.loadWithComponents(mt, reg);
                nm.register();
                nm.placeHelpers();
                nm.sync();
            }
        } finally {
            MOVING = false;
        }
    }

    private static void moveRiders(Level lv, List<Entity> riders, Direction r, double dist) {
        if (!(lv instanceof ServerLevel) || dist == 0) return;
        double dx = r.getStepX() * dist, dz = r.getStepZ() * dist;
        for (Entity e : riders) if (!(e instanceof Player)) e.teleportTo(e.getX() + dx, e.getY(), e.getZ() + dz);
    }

    private boolean canLift(BlockState s, BlockPos p) {
        if (level == null || s.isAir() || s.getBlock() instanceof LiquidBlock || s.getDestroySpeed(level, p) < 0) return false;
        if (s.getBlock() instanceof CraneEndBlock || s.getBlock() instanceof CraneRailBlock || s.getBlock() instanceof CraneBridgeBlock) return false;
        if (s.getBlock() instanceof FuelRodBlock || s.getBlock() instanceof FuelRodHeadBlock)
            return !s.getValue(ReactorProps.ROD_FORMED) && !s.getValue(ReactorProps.DRIVEN);
        if (s.getBlock() instanceof com.sqc.nuclearsq.machine.big.RbmkInsertBlock) return false;
        return true;
    }

    private void grab() {
        if (level == null) return;
        BlockPos h = hookPos();
        if (!load.isEmpty()) {
            String docked = com.sqc.nuclearsq.machine.big.RbmkDock.give(level, h.below(1 + load.size()), load, loadTags);
            if (docked != null) {
                if (!docked.isEmpty()) {
                    setProblem(docked);
                    return;
                }
                rodLoad = false;
                problem = "";
                level.playSound(null, h, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, 0.8f);
                sync();
                return;
            }
            for (int i = 0; i < load.size(); i++) if (!free(h.below(1 + i))) {
                setProblem("blocked");
                return;
            }
            for (int i = 0; i < load.size(); i++) put(h.below(1 + i), load.get(i), loadTags.get(i));
            load.clear();
            loadTags.clear();
            rodLoad = false;
            problem = "";
            level.playSound(null, h, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6f, 0.8f);
            sync();
            return;
        }
        BlockPos t = h.below();
        BlockState s = level.getBlockState(t);
        String docked = com.sqc.nuclearsq.machine.big.RbmkDock.take(level, t, load, loadTags);
        if (docked != null) {
            if (!docked.isEmpty()) {
                setProblem(docked);
                return;
            }
            rodLoad = false;
        } else if (s.getBlock() instanceof com.sqc.nuclearsq.machine.big.RbmkInsertBlock) {
            if (!com.sqc.nuclearsq.machine.big.RbmkInsertBlock.column(level, t)) {
                setProblem("not_insert");
                return;
            }
            take(t, com.sqc.nuclearsq.machine.big.RbmkInsert.CELLS, false);
        } else if (s.getBlock() instanceof FuelRodHeadBlock && rods(t.below())) {
            if (s.getValue(ReactorProps.DRIVEN) || BigMachineBlockEntity.rodClamped(level, t)) {
                setProblem("clamped");
                return;
            }
            if (!s.getValue(ReactorProps.ROD_FORMED)) {
                setProblem("rod_unformed");
                return;
            }
            take(t, ROD_CELLS, true);
            dockLoad();
        } else if (canLift(s, t)) {
            take(t, 1, false);
        } else {
            setProblem(s.getBlock() instanceof FuelRodHeadBlock ? "clamped" : "no_load");
            return;
        }
        problem = "";
        level.playSound(null, h, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 0.8f);
        sync();
    }

    private boolean rods(BlockPos top) {
        if (level == null) return false;
        for (int i = 0; i < FuelRodHeadBlock.ROD_BLOCKS; i++) {
            BlockState st = level.getBlockState(top.below(i));
            if (!(st.getBlock() instanceof FuelRodBlock) || st.getValue(ReactorProps.DRIVEN)) return false;
        }
        return true;
    }

    private void dockLoad() {
        int hull = 4;
        for (int i = 1; i < load.size(); i++) {
            int t = FuelRodBlock.tier(load.get(i));
            if (t > 0) hull = Math.min(hull, t);
        }
        for (int i = 0; i < load.size(); i++) {
            BlockState st = load.get(i).setValue(ReactorProps.ROD_FORMED, true).setValue(ReactorProps.DRIVEN, false);
            if (st.hasProperty(ReactorProps.GLOWING)) st = st.setValue(ReactorProps.GLOWING, true);
            if (st.hasProperty(FuelRodHeadBlock.HULL)) st = st.setValue(FuelRodHeadBlock.HULL, hull);
            load.set(i, st);
        }
    }

    private void take(BlockPos top, int n, boolean rod) {
        if (level == null) return;
        HolderLookup.Provider reg = level.registryAccess();
        rodLoad = rod;
        for (int i = 0; i < n; i++) {
            BlockPos p = top.below(i);
            BlockState st = level.getBlockState(p);
            BlockEntity be = level.getBlockEntity(p);
            load.add(st);
            loadTags.add(be == null ? new CompoundTag() : be.saveWithoutMetadata(reg));
            if (rod) level.setBlock(p, st.setValue(ReactorProps.ROD_FORMED, false), 2);
        }
        for (int i = 0; i < n; i++) {
            BlockPos p = top.below(i);
            level.removeBlockEntity(p);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), rod ? 2 : 3);
        }
    }

    public void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putBoolean("formed", formed);
        tag.putBoolean("master", master);
        tag.putInt("span", span);
        tag.putString("axis", spanAxis.getName());
        if (id != null) tag.putUUID("crane_id", id);
        tag.putInt("trolley", trolley);
        tag.putInt("depth", depth);
        tag.putBoolean("rod", rodLoad);
        ListTag states = new ListTag(), tags = new ListTag();
        for (int i = 0; i < load.size(); i++) {
            states.add(NbtUtils.writeBlockState(load.get(i)));
            tags.add(loadTags.get(i));
        }
        tag.put("load", states);
        tag.put("load_tags", tags);
        tag.putInt("move_axis", moveAxis);
        tag.putInt("move_dir", moveDir);
        tag.putLong("last_cmd", lastCmd);
        tag.putInt("cooldown", cooldown);
        tag.putInt("vel_axis", velAxis);
        tag.putInt("vel_dir", velDir);
        tag.putBoolean("grid", grid);
        tag.putFloat("off_b", off[BRIDGE]);
        tag.putFloat("off_t", off[TROLLEY]);
        tag.putFloat("off_d", off[HOOK]);
        tag.putIntArray("last_dir", lastDir);
        tag.putString("problem", problem);
        tag.putInt("target_t", targetT);
        tag.putInt("target_d", targetD);
        tag.putInt("target_b", targetB);
        tag.putBoolean("helpers", helpers);
        tag.putInt("auto", auto);
        tag.putInt("auto_d", autoD);
        tag.putInt("auto_home", autoHome);
        tag.putBoolean("list", list);
        tag.putInt("list_depth", listDepth);
        if (listGoal != null) tag.putLong("list_goal", listGoal.asLong());
        if (lowerAt != null) tag.putLong("lower_at", lowerAt.asLong());
        if (!head.isEmpty()) tag.put("head", head.save(reg));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        energy.set(tag.getInt("energy"));
        formed = tag.getBoolean("formed");
        master = tag.getBoolean("master");
        span = Math.max(0, Math.min(MAX_SPAN, tag.getInt("span")));
        spanAxis = "z".equals(tag.getString("axis")) ? Direction.Axis.Z : Direction.Axis.X;
        id = tag.hasUUID("crane_id") ? tag.getUUID("crane_id") : tag.hasUUID("id") ? tag.getUUID("id") : null;
        trolley = Math.max(1, tag.getInt("trolley"));
        depth = Math.max(0, Math.min(MAX_DEPTH, tag.getInt("depth")));
        rodLoad = tag.getBoolean("rod");
        load.clear();
        loadTags.clear();
        ListTag states = tag.getList("load", Tag.TAG_COMPOUND), tags = tag.getList("load_tags", Tag.TAG_COMPOUND);
        for (int i = 0; i < states.size(); i++) {
            load.add(NbtUtils.readBlockState(reg.lookupOrThrow(Registries.BLOCK), states.getCompound(i)));
            loadTags.add(i < tags.size() ? tags.getCompound(i) : new CompoundTag());
        }
        moveAxis = tag.contains("move_axis") ? tag.getInt("move_axis") : -1;
        moveDir = tag.getInt("move_dir");
        lastCmd = tag.getLong("last_cmd");
        cooldown = tag.getInt("cooldown");
        velAxis = tag.contains("vel_axis") ? tag.getInt("vel_axis") : -1;
        velDir = tag.getInt("vel_dir");
        grid = tag.getBoolean("grid");
        off[BRIDGE] = Math.max(-0.5f, Math.min(0.5f, tag.getFloat("off_b")));
        off[TROLLEY] = Math.max(-0.5f, Math.min(0.5f, tag.getFloat("off_t")));
        off[HOOK] = Math.max(-0.5f, Math.min(0.5f, tag.getFloat("off_d")));
        int[] ld = tag.getIntArray("last_dir");
        for (int i = 0; i < 3; i++) lastDir[i] = i < ld.length ? ld[i] : 0;
        problem = tag.getString("problem");
        targetT = tag.contains("target_t") ? tag.getInt("target_t") : -1;
        targetD = tag.contains("target_d") ? tag.getInt("target_d") : -1;
        targetB = tag.contains("target_b") ? tag.getInt("target_b") : Integer.MIN_VALUE;
        auto = tag.getInt("auto");
        autoD = tag.getInt("auto_d");
        autoHome = tag.getInt("auto_home");
        list = tag.getBoolean("list");
        listDepth = tag.getInt("list_depth");
        listGoal = tag.contains("list_goal") ? BlockPos.of(tag.getLong("list_goal")) : null;
        lowerAt = tag.contains("lower_at") ? BlockPos.of(tag.getLong("lower_at")) : null;
        head = tag.contains("head") ? ItemStack.parseOptional(reg, tag.getCompound("head")) : ItemStack.EMPTY;
        register();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag tag = saveWithoutMetadata(reg);
        tag.remove("load_tags");
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
