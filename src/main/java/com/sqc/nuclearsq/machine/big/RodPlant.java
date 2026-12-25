package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.machine.MachineEnergy;
import com.sqc.nuclearsq.reactor.FuelRodBlock;
import com.sqc.nuclearsq.reactor.FuelRodBlockEntity;
import com.sqc.nuclearsq.reactor.FuelRodBlockItem;
import com.sqc.nuclearsq.reactor.FuelRodHeadBlock;
import com.sqc.nuclearsq.reactor.FuelSort;
import com.sqc.nuclearsq.reactor.ReactorProps;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class RodPlant {
    public static final int IDLE = 0, WORKING = 1, NO_HULLS = 2, NO_DOCKER = 3, NO_FUEL = 4, BLOCKED = 5, NO_POWER = 6,
            OUTPUT_FULL = 7, HOT = 8, READY = 9, NO_ROD = 10, LIFTING = 11;
    private static final int HULLS = FuelRodHeadBlock.ROD_BLOCKS;

    public static boolean handles(BigMachine m) {
        return m.isRodPlant();
    }

    private final BigMachine machine;
    private final ItemStackHandler input, output;
    private final Runnable changed;
    private int progress, status;
    private boolean pulling, lifting;

    public RodPlant(BigMachine machine, Runnable changed) {
        this.machine = machine;
        this.changed = changed;
        boolean make = machine == BigMachine.FUEL_ASSEMBLY_PLANT;
        input = new ItemStackHandler(make ? 10 : 0) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot < 4 ? FuelSort.ofCore(stack) != null || FuelSort.simpleRod(stack) : isHull(stack) || dockerTier(stack) > 0;
            }

            @Override
            protected void onContentsChanged(int slot) { changed.run(); }
        };
        output = new ItemStackHandler(make ? 0 : 8) {
            @Override
            protected void onContentsChanged(int slot) { changed.run(); }
        };
    }

    public boolean making() { return machine == BigMachine.FUEL_ASSEMBLY_PLANT; }
    public int status() { return status; }
    public int progressPercent() { return progress * 100 / Math.max(1, workTicks()); }
    public boolean pulling() { return pulling; }

    private int workTicks() {
        return Math.max(1, machine.extra("work_ticks"));
    }

    public int stroke() {
        return pulling ? BigMachineBlockEntity.ROD_MAX : 0;
    }

    @Nullable
    public IItemHandler at(BigMachine.Port p) {
        return switch (p.name()) {
            case "core_in" -> range(input, 0, 4, true);
            case "hull_in" -> range(input, 4, 10, true);
            case "scrap_out" -> range(output, 0, 4, false);
            case "fuel_out" -> range(output, 4, 8, false);
            default -> null;
        };
    }

    public boolean hatchOpen(RodShaft s) {
        if (s.headY() < 0) return !making();
        if (making()) return true;
        return !(s.locked() && s.shown() >= s.headY() - RodShaft.FULL_HEAD_Y - 0.01f);
    }

    static boolean isHull(ItemStack stack) {
        return stack.getItem() instanceof FuelRodBlockItem && FuelRodBlockItem.unloaded(stack);
    }

    static int hullTier(ItemStack stack) {
        return stack.getItem() instanceof BlockItem bi ? FuelRodBlock.tier(bi.getBlock().defaultBlockState()) : 0;
    }

    static int dockerTier(ItemStack stack) {
        return stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof FuelRodHeadBlock h ? h.maxHull() : 0;
    }

    int tick(Level level, BlockPos base, RodShaft s, BigMachineBlockEntity be, MachineEnergy energy, boolean enabled) {
        int was = status;
        int done = making() ? make(level, base, s, be, energy, enabled) : strip(level, base, s, energy, enabled);
        if (status != was) changed.run();
        return done;
    }

    private int make(Level level, BlockPos base, RodShaft s, BigMachineBlockEntity be, MachineEnergy energy, boolean enabled) {
        if (lifting) {
            if (s.headY() >= 0 && (s.shown() > 0.001f || s.busy(0))) {
                status = LIFTING;
                return 1;
            }
            lifting = false;
            s.setLocked(false);
            changed.run();
        }
        if (s.headY() >= 0 || !free(level, base)) {
            progress = 0;
            status = BLOCKED;
            return 0;
        }
        Plan plan = plan();
        if (plan.problem != 0) {
            progress = 0;
            status = plan.problem;
            return 0;
        }
        if (!enabled) {
            status = IDLE;
            return 0;
        }
        int use = machine.energy == null ? 0 : machine.energy.use();
        if (energy != null && energy.getEnergyStored() < use) {
            status = NO_POWER;
            return 0;
        }
        if (energy != null) energy.drain(use);
        status = WORKING;
        if (++progress < workTicks()) return 1;
        progress = 0;
        build(level, base, plan);
        s.scan(level, base, true, be.maxHeadY());
        if (s.headY() >= 0) {
            s.raise(s.headY() - RodShaft.FULL_HEAD_Y);
            s.setLocked(true);
            lifting = true;
        }
        changed.run();
        return 1;
    }

    private boolean free(Level level, BlockPos base) {
        for (int y = RodShaft.FULL_HEAD_Y; y <= RodShaft.FULL_HEAD_Y + HULLS; y++) {
            if (!level.getBlockState(base.above(y)).canBeReplaced()) return false;
        }
        return true;
    }

    private record Plan(int problem, int tier, Block hull, Block docker, FuelSort sort, boolean simple) {
        static Plan fail(int problem) { return new Plan(problem, 0, null, null, null, false); }
    }

    private Plan plan() {
        int[] hulls = new int[5];
        Block[] hullBlock = new Block[5];
        for (int i = 4; i < 10; i++) {
            ItemStack st = input.getStackInSlot(i);
            int t = isHull(st) ? hullTier(st) : 0;
            if (t <= 0) continue;
            hulls[t] += st.getCount();
            hullBlock[t] = ((BlockItem) st.getItem()).getBlock();
        }
        int problem = NO_HULLS;
        for (int t = 1; t <= 4; t++) {
            if (hulls[t] < HULLS) continue;
            Block docker = docker(t);
            if (docker == null) {
                problem = NO_DOCKER;
                continue;
            }
            FuelSort sort = null;
            boolean simple = false;
            for (FuelSort f : FuelSort.values()) {
                if (f.minTier <= t && count(f, false) >= HULLS * FuelSort.CORES_PER_HULL) {
                    sort = f;
                    break;
                }
            }
            if (sort == null && count(null, true) >= HULLS * FuelSort.RODS_PER_HULL) {
                sort = FuelSort.URANIUM;
                simple = true;
            }
            if (sort == null) {
                problem = NO_FUEL;
                continue;
            }
            return new Plan(0, t, hullBlock[t], docker, sort, simple);
        }
        return Plan.fail(problem);
    }

    @Nullable
    private Block docker(int tier) {
        Block best = null;
        int bestTier = 99;
        for (int i = 4; i < 10; i++) {
            ItemStack st = input.getStackInSlot(i);
            int d = dockerTier(st);
            if (d >= tier && d < bestTier) {
                bestTier = d;
                best = ((BlockItem) st.getItem()).getBlock();
            }
        }
        return best;
    }

    private int count(@Nullable FuelSort sort, boolean simple) {
        int n = 0;
        for (int i = 0; i < 4; i++) {
            ItemStack st = input.getStackInSlot(i);
            if (simple ? FuelSort.simpleRod(st) : FuelSort.ofCore(st) == sort) n += st.getCount();
        }
        return n;
    }

    private void take(java.util.function.Predicate<ItemStack> what, int n, int from, int to) {
        for (int i = from; i < to && n > 0; i++) {
            ItemStack st = input.getStackInSlot(i);
            if (st.isEmpty() || !what.test(st)) continue;
            int k = Math.min(n, st.getCount());
            input.extractItem(i, k, false);
            n -= k;
        }
    }

    private void build(Level level, BlockPos base, Plan plan) {
        take(st -> isHull(st) && hullTier(st) == plan.tier, HULLS, 4, 10);
        take(st -> st.getItem() instanceof BlockItem bi && bi.getBlock() == plan.docker, 1, 4, 10);
        if (plan.simple) take(FuelSort::simpleRod, HULLS * FuelSort.RODS_PER_HULL, 0, 4);
        else take(st -> FuelSort.ofCore(st) == plan.sort, HULLS * FuelSort.CORES_PER_HULL, 0, 4);
        BlockState hull = plan.hull.defaultBlockState().setValue(ReactorProps.ROD_FORMED, true)
                .setValue(ReactorProps.GLOWING, true).setValue(ReactorProps.DRIVEN, true);
        for (int i = 0; i < HULLS; i++) {
            BlockPos p = base.above(RodShaft.FULL_HEAD_Y + i);
            level.setBlock(p, hull, 3);
            if (level.getBlockEntity(p) instanceof FuelRodBlockEntity f) f.load(plan.sort, plan.simple);
        }
        BlockState head = plan.docker.defaultBlockState().setValue(ReactorProps.ROD_FORMED, true)
                .setValue(ReactorProps.GLOWING, true).setValue(ReactorProps.DRIVEN, true).setValue(FuelRodHeadBlock.HULL, plan.tier);
        level.setBlock(base.above(RodShaft.FULL_HEAD_Y + HULLS), head, 3);
    }

    public boolean pull(RodShaft s, Level level, BlockPos base) {
        if (making() || pulling || s.headY() != RodShaft.FULL_HEAD_Y + HULLS) return false;
        if (rodState(level, base, s) == HOT) {
            status = HOT;
            changed.run();
            return false;
        }
        pulling = true;
        s.setLocked(true);
        changed.run();
        return true;
    }

    private int rodState(Level level, BlockPos base, RodShaft s) {
        for (int i = 1; i <= HULLS; i++) {
            if (!(level.getBlockEntity(base.above(s.headY() - i)) instanceof FuelRodBlockEntity f)) return NO_ROD;
            if (!f.isUnloaded() && !f.isCooled() && f.getRemaining() < FuelRodBlockEntity.UNIT) return HOT;
        }
        return READY;
    }

    private int strip(Level level, BlockPos base, RodShaft s, MachineEnergy energy, boolean enabled) {
        if (s.headY() < 0) {
            pulling = false;
            progress = 0;
            status = NO_ROD;
            return 0;
        }
        if (!pulling) {
            progress = 0;
            if (s.headY() != RodShaft.FULL_HEAD_Y + HULLS) status = BLOCKED;
            else status = rodState(level, base, s);
            if (s.locked()) s.setLocked(false);
            return 0;
        }
        if (s.busy(stroke()) || s.shown() < s.headY() - RodShaft.FULL_HEAD_Y - 0.001f) {
            status = LIFTING;
            return 1;
        }
        List<ItemStack> parts = parts(level, base, s);
        if (!fits(parts)) {
            status = OUTPUT_FULL;
            return 0;
        }
        if (!enabled) {
            status = IDLE;
            return 0;
        }
        int use = machine.energy == null ? 0 : machine.energy.use();
        if (energy != null && energy.getEnergyStored() < use) {
            status = NO_POWER;
            return 0;
        }
        if (energy != null) energy.drain(use);
        status = WORKING;
        if (++progress < workTicks()) return 1;
        progress = 0;
        for (int i = 0; i <= HULLS; i++) {
            BlockPos p = base.above(s.headY() - i);
            level.removeBlockEntity(p);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        for (ItemStack st : parts) insert(output, st);
        pulling = false;
        s.scan(level, base, true, s.headY());
        changed.run();
        return 1;
    }

    private List<ItemStack> parts(Level level, BlockPos base, RodShaft s) {
        List<ItemStack> out = new ArrayList<>();
        BlockState head = level.getBlockState(base.above(s.headY()));
        out.add(new ItemStack(head.getBlock()));
        out.add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("nuclearsq", "zircaloy_scrap_sqc")), HULLS));
        for (int i = 1; i <= HULLS; i++) {
            if (!(level.getBlockEntity(base.above(s.headY() - i)) instanceof FuelRodBlockEntity f) || f.isUnloaded()) continue;
            if (f.isCooled()) out.add(new ItemStack(f.sort().spent()));
            else if (f.getRemaining() >= FuelRodBlockEntity.UNIT) out.add(f.isSimple()
                    ? new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("nuclearsq", "fuel_rod_sqc")), FuelSort.RODS_PER_HULL)
                    : new ItemStack(f.sort().core(), FuelSort.CORES_PER_HULL));
        }
        return out;
    }

    private static boolean scrapSide(ItemStack st) {
        return dockerTier(st) > 0 || BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().equals("zircaloy_scrap_sqc");
    }

    private boolean fits(List<ItemStack> parts) {
        ItemStackHandler copy = new ItemStackHandler(output.getSlots());
        for (int i = 0; i < output.getSlots(); i++) copy.setStackInSlot(i, output.getStackInSlot(i).copy());
        for (ItemStack st : parts) if (!insert(copy, st.copy()).isEmpty()) return false;
        return true;
    }

    private static ItemStack insert(ItemStackHandler h, ItemStack st) {
        int from = scrapSide(st) ? 0 : 4;
        for (int i = from; i < from + 4 && !st.isEmpty(); i++) st = h.insertItem(i, st, false);
        return st;
    }

    static IItemHandler range(ItemStackHandler h, int from, int to, boolean in) {
        return new IItemHandler() {
            @Override public int getSlots() { return to - from; }
            @Override public ItemStack getStackInSlot(int slot) { return h.getStackInSlot(from + slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return in ? h.insertItem(from + slot, stack, simulate) : stack; }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return in ? ItemStack.EMPTY : h.extractItem(from + slot, amount, simulate); }
            @Override public int getSlotLimit(int slot) { return h.getSlotLimit(from + slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return in && h.isItemValid(from + slot, stack); }
        };
    }

    public void dropAll(Level level, BlockPos pos) {
        for (ItemStackHandler h : new ItemStackHandler[] {input, output}) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack st = h.getStackInSlot(i);
                if (!st.isEmpty()) Block.popResource(level, pos, st.copy());
                h.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    public CompoundTag save(HolderLookup.Provider reg) {
        CompoundTag t = new CompoundTag();
        t.put("in", input.serializeNBT(reg));
        t.put("out", output.serializeNBT(reg));
        t.putInt("progress", progress);
        t.putBoolean("pulling", pulling);
        t.putBoolean("lifting", lifting);
        return t;
    }

    public void load(CompoundTag t, HolderLookup.Provider reg) {
        if (t.contains("in")) input.deserializeNBT(reg, t.getCompound("in"));
        if (t.contains("out")) output.deserializeNBT(reg, t.getCompound("out"));
        progress = t.getInt("progress");
        pulling = t.getBoolean("pulling");
        lifting = t.getBoolean("lifting");
    }
}
