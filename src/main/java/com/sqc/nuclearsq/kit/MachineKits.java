package com.sqc.nuclearsq.kit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.multiblock.Waterlog;
import com.sqc.nuclearsq.registry.ModDataComponents;
import com.sqc.nuclearsq.registry.MultiblockRegistry;
import com.sqc.nuclearsq.turbine.TurbineShapes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

public final class MachineKits {
    private MachineKits() {}

    public record Def(String id, MultiblockStructure structure, int[][] shellCells, @Nullable Block shell) {
        public Block controller() {
            return structure.block('@');
        }
    }

    public record Placement(Def def, BlockPos anchor, int rot) {
        public List<MultiblockStructure.Cell> cells() {
            return def.structure.cells(anchor, rot);
        }

        public List<BlockPos> shellCells() {
            List<BlockPos> out = new ArrayList<>();
            for (int[] c : def.shellCells) {
                if (def.structure.charAt(c[0], c[1], c[2]) != ' ') continue;
                out.add(def.structure.world(anchor, rot, c[0], c[1], c[2]));
            }
            return out;
        }

        public List<BlockPos> footprint() {
            List<BlockPos> out = new ArrayList<>();
            for (MultiblockStructure.Cell c : cells()) out.add(c.pos());
            out.addAll(shellCells());
            return out;
        }
    }

    private static Map<String, Def> defs;

    public static synchronized Map<String, Def> all() {
        if (defs == null) {
            Map<String, Def> m = new LinkedHashMap<>();
            m.put("turbine", new Def("turbine", MultiblockStructure.TURBINE, TurbineShapes.CELLS, MultiblockRegistry.TURBINE_SHELL.get()));
            for (BigMachine bm : BigMachine.values()) {
                m.put(bm.id, new Def(bm.id, bm.structure, bm.cells, bm.shellBlock()));
            }
            defs = m;
        }
        return defs;
    }

    @Nullable
    public static Def def(String id) {
        return all().get(id);
    }

    public static Placement placement(Def def, BlockPos target, Direction look) {
        return placement(def, target, MultiblockStructure.rotFor(look));
    }

    public static Placement placement(Def def, BlockPos target, int rot) {
        MultiblockStructure s = def.structure;
        BlockPos off = s.world(BlockPos.ZERO, rot, s.width() / 2, 0, 0);
        return new Placement(def, target.subtract(off), rot);
    }

    public static Placement placement(Level level, Def def, BlockPos target, Direction look) {
        return placement(level, def, target, MultiblockStructure.rotFor(look));
    }

    public static Placement placement(Level level, Def def, BlockPos target, int rot) {
        if (def.id.equals(BigMachine.CONTAINMENT.id)) {
            BigMachineBlockEntity drive = BigMachineBlockEntity.driveUnder(level, target);
            if (drive != null) {
                return new Placement(def, BigMachineBlockEntity.containmentAnchor(drive.getBlockPos(), drive.formedRot()), drive.formedRot());
            }
        }
        if (def.id.equals(BigMachine.CONTROL_ROD_DRIVE.id)) {
            BigMachineBlockEntity hull = BigMachineBlockEntity.containmentAround(level, target);
            if (hull != null) return new Placement(def, BigMachineBlockEntity.driveAnchorIn(hull.getBlockPos(), hull.formedRot()), hull.formedRot());
        }
        return placement(def, target, rot);
    }

    public static double distance(Placement pl, net.minecraft.world.phys.Vec3 eye) {
        List<BlockPos> f = pl.footprint();
        if (f.isEmpty()) return eye.distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(pl.anchor()));
        int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
        for (BlockPos p : f) {
            x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
        }
        return distance(x0, y0, z0, x1 + 1, y1 + 1, z1 + 1, eye);
    }

    public static double distance(double x0, double y0, double z0, double x1, double y1, double z1, net.minecraft.world.phys.Vec3 eye) {
        double dx = Math.max(0, Math.max(x0 - eye.x, eye.x - x1));
        double dy = Math.max(0, Math.max(y0 - eye.y, eye.y - y1));
        double dz = Math.max(0, Math.max(z0 - eye.z, eye.z - z1));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static boolean free(Level level, BlockPos p) {
        if (level.isOutsideBuildHeight(p)) return false;
        BlockState st = level.getBlockState(p);
        return st.isAir() || st.canBeReplaced() || st.getFluidState().is(net.minecraft.tags.FluidTags.WATER) && st.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock;
    }

    public static List<BlockPos> blocked(Level level, Placement pl, @Nullable Player player) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : pl.footprint()) {
            if (!level.isLoaded(p) || !free(level, p) || KitMarks.marked(level, p) || (player != null && !level.mayInteract(player, p))) out.add(p);
        }
        return out;
    }

    private static net.minecraft.world.level.levelgen.structure.BoundingBox box(BigMachine m, BlockPos ctrl, int rot) {
        return net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(m.structure.world(ctrl, rot, 0, 0, 0), m.structure.world(ctrl, rot, m.w - 1, m.h - 1, m.d - 1));
    }

    public static int windGap(Level level, Placement pl) {
        for (BigMachine m : BigMachine.values()) {
            if (!m.isWind() || !m.id.equals(pl.def.id)) continue;
            int gap = 0;
            for (BigMachineBlockEntity o : windNear(level, m, pl.anchor(), pl.rot(), false)) gap = Math.max(gap, Math.max(m.w, o.machine().w));
            return gap;
        }
        return 0;
    }

    static int windRot(Level level, BigMachineBlockEntity be) {
        Placement marked = KitMarks.at(level, be.getBlockPos());
        return marked != null ? marked.rot() : be.formedRot() >= 0 ? be.formedRot() : be.hiddenRot();
    }

    @Nullable
    static List<BigMachineBlockEntity> windNear(Level level, BigMachine own, BlockPos anchor, int rot, boolean complete) {
        int most = 0;
        for (BigMachine m : BigMachine.values()) if (m.isWind()) most = Math.max(most, m.w);
        var mine = box(own, anchor, rot);
        int r = most * 2;
        List<BigMachineBlockEntity> out = new ArrayList<>();
        for (int cx = mine.minX() - r >> 4; cx <= mine.maxX() + r >> 4; cx++) {
            for (int cz = mine.minZ() - r >> 4; cz <= mine.maxZ() + r >> 4; cz++) {
                var chunk = level.getChunkSource().getChunk(cx, cz, false);
                if (chunk == null) {
                    if (complete) return null;
                    continue;
                }
                for (var be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof BigMachineBlockEntity o) || !o.machine().isWind() || o.getBlockPos().equals(anchor)) continue;
                    int turn = windRot(level, o);
                    if (turn >= 0 && mine.inflatedBy(Math.max(own.w, o.machine().w)).intersects(box(o.machine(), o.getBlockPos(), turn))) out.add(o);
                }
            }
        }
        return out;
    }

    public static void place(Level level, Placement pl) {
        place(level, pl, null);
    }

    public static boolean place(Level level, Placement pl, @Nullable Entity placer) {
        int flags = pl.def.structure.size >= BigMachineBlockEntity.QUIET_CELLS ? BigMachineBlockEntity.QUIET : Block.UPDATE_ALL;
        List<BlockSnapshot> snaps = new ArrayList<>();
        if (placer != null) {
            for (BlockPos p : pl.footprint()) snaps.add(BlockSnapshot.create(level.dimension(), level, p));
        }
        MultiblockStructure.Cell ctrl = null;
        for (MultiblockStructure.Cell c : pl.cells()) {
            if (c.c() == '@') {
                ctrl = c;
                continue;
            }
            level.setBlock(c.pos(), Waterlog.at(c.block().defaultBlockState(), level, c.pos()), flags);
        }
        if (ctrl != null) level.setBlock(ctrl.pos(), Waterlog.at(ctrl.block().defaultBlockState(), level, ctrl.pos()), Block.UPDATE_ALL);
        if (placer != null && !snaps.isEmpty() && EventHooks.onMultiBlockPlace(placer, snaps, Direction.UP)) {
            for (int i = snaps.size() - 1; i >= 0; i--) snaps.get(i).restore(flags);
            return false;
        }
        if (ctrl != null && placer instanceof net.minecraft.world.entity.player.Player pp
                && level.getBlockEntity(ctrl.pos()) instanceof BigMachineBlockEntity be) be.setOwner(pp.getUUID());
        KitMarks.mark(level, pl);
        level.playSound(null, pl.anchor(), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        return true;
    }

    private static Set<Block> parts;

    public static synchronized boolean isPart(BlockState st) {
        if (parts == null) {
            Set<Block> s = new HashSet<>();
            for (Def d : all().values()) {
                for (MultiblockStructure.Cell c : d.structure.cells(BlockPos.ZERO, 0)) {
                    if (c.block() == net.minecraft.world.level.block.Blocks.WATER) continue;
                    s.add(c.block());
                    if (c.alt() != net.minecraft.world.level.block.Blocks.AIR) s.add(c.alt());
                }
                if (d.shell != null) s.add(d.shell);
            }
            parts = s;
        }
        return parts.contains(st.getBlock());
    }

    @Nullable
    public static Placement owner(Level level, BlockPos pos) {
        return KitMarks.owner(level, pos);
    }

    public static int storedEnergy(Level level, BlockPos ctrl) {
        return level.getBlockEntity(ctrl) instanceof BigMachineBlockEntity be && be.battery() != null ? be.battery().store().getEnergyStored() : 0;
    }

    public static void restoreEnergy(Level level, Placement pl, int fe) {
        if (fe > 0 && level.getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity be && be.battery() != null) {
            be.battery().store().setStored(fe);
            be.setChanged();
        }
    }

    public static void restoreFluid(Level level, Placement pl, net.neoforged.neoforge.fluids.SimpleFluidContent fluid) {
        if (!fluid.isEmpty() && level.getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity be && be.machine().isStorageTank()
                && be.tank("fluid_in") != null) {
            be.tank("fluid_in").fill(fluid.copy(), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            be.setChanged();
        }
    }

    public static void restoreColor(Level level, Placement pl, @Nullable net.minecraft.world.item.DyeColor color) {
        if (color != null && level.getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity be && be.machine() == BigMachine.VENT_STACK) be.setBands(color);
    }

    public static boolean mayDismantle(ServerLevel level, Placement pl, Player player, BlockPos clicked) {
        return player.mayBuild() && level.mayInteract(player, clicked) && level.mayInteract(player, pl.anchor()) && mayTake(level, pl, player);
    }

    public static boolean mayTake(Level level, Placement pl, @Nullable Player player) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp) || !(level.getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity be)) return true;
        return be.access().canBuild(sp, be.owner());
    }

    public static void dismantle(ServerLevel level, Placement pl, boolean dropKit) {
        BlockPos ctrl = pl.anchor();
        int fe = storedEnergy(level, ctrl);
        int bands = level.getBlockEntity(ctrl) instanceof BigMachineBlockEntity be ? be.bands() : -1;
        KitMarks.unmark(level, pl);
        KitMarks.remember(level, pl);
        level.setBlock(ctrl, Waterlog.leftover(level.getBlockState(ctrl)), Block.UPDATE_ALL);
        for (MultiblockStructure.Cell c : pl.cells()) {
            BlockState st = level.getBlockState(c.pos());
            if (c.ok(st)) level.setBlock(c.pos(), Waterlog.leftover(st), Block.UPDATE_ALL);
        }
        if (pl.def.shell != null) {
            for (BlockPos p : pl.shellCells()) {
                BlockState st = level.getBlockState(p);
                if (st.is(pl.def.shell)) level.setBlock(p, Waterlog.leftover(st), Block.UPDATE_ALL);
            }
        }
        if (dropKit) {
            var kit = KitRegistry.KITS.get(pl.def.id);
            if (kit != null) {
                ItemStack stack = new ItemStack(kit.get());
                if (fe > 0) stack.set(ModDataComponents.STORED_ENERGY.get(), fe);
                if (bands >= 0) stack.set(net.minecraft.core.component.DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.byId(bands));
                Block.popResource(level, ctrl, stack);
            }
        }
        level.playSound(null, ctrl, SoundEvents.ANVIL_BREAK, SoundSource.BLOCKS, 0.7f, 1.1f);
    }
}
