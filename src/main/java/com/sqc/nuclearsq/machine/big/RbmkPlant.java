package com.sqc.nuclearsq.machine.big;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.MachineEnergy;
import com.sqc.nuclearsq.reactor.FuelSort;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class RbmkPlant {
    public static final int IDLE = 0, WORKING = 1, NO_PART = 2, NO_FUEL = 3, PICKUP = 4, NO_POWER = 5, OUTPUT_FULL = 6, HOT = 7,
            NO_INSERT = 8, NO_WATER = 9, COOLING = 10, COOLED = 11, MISPLACED = 12;
    public static final int SPOT_X = 9, SPOT_Y = 4, SPOT_Z = 1;
    public static final int POOL_Y = 9, POOL_WATER = 1000, POOL_BOIL = 5;
    public static final int SCRAP = 4;
    public static final int ANIM_NONE = 0, ANIM_OUT = 1, ANIM_IN = 2;
    public static final int T_OPEN = 20, T_RISE = 80, T_TILT = 160, T_END = 180;

    public static boolean handles(BigMachine m) {
        return m == BigMachine.RBMK_ASSEMBLY_PLANT || m == BigMachine.RBMK_DISASSEMBLY_PLANT || m.isRbmkPool();
    }

    public static int side(BigMachine m) {
        return m == BigMachine.RBMK_POOL_LARGE ? 17 : m == BigMachine.RBMK_POOL_MEDIUM ? 9 : 5;
    }

    public static int slots(BigMachine m) {
        return m.isRbmkPool() ? side(m) * side(m) : 0;
    }

    private final BigMachine machine;
    private final Runnable changed;
    private final ItemStackHandler input, output;
    private final RbmkInsert[] pool;
    private int progress, status, ticks;
    @Nullable private RbmkInsert carry;
    private int anim;
    private long start;

    public RbmkPlant(BigMachine machine, Runnable changed) {
        this.machine = machine;
        this.changed = changed;
        pool = new RbmkInsert[slots(machine)];
        boolean make = machine == BigMachine.RBMK_ASSEMBLY_PLANT;
        input = new ItemStackHandler(make ? 6 : 0) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return accepts(slot, stack);
            }

            @Override
            protected void onContentsChanged(int slot) { changed.run(); }
        };
        output = new ItemStackHandler(machine == BigMachine.RBMK_DISASSEMBLY_PLANT ? 8 : 0) {
            @Override
            protected void onContentsChanged(int slot) { changed.run(); }
        };
    }

    public int status() { return status; }
    public int progressPercent() { return progress * 100 / Math.max(1, workTicks()); }
    public ItemStackHandler input() { return input; }
    public ItemStackHandler output() { return output; }
    public int anim() { return anim; }
    @Nullable public RbmkInsert carry() { return carry; }

    private static float ease(float x) {
        x = Math.max(0f, Math.min(1f, x));
        return x * x * (3f - 2f * x);
    }

    private static float outTime(int anim, boolean carry, float t) {
        if (anim == ANIM_IN) return T_END - t;
        return carry ? Math.min(t, T_TILT) : Math.max(t, T_TILT);
    }

    public static float door(int anim, boolean carry, float t) {
        if (anim == ANIM_NONE) return 0f;
        float o = outTime(anim, carry, t);
        if (o < T_OPEN) return Math.max(0f, o / T_OPEN);
        if (o < T_TILT) return 1f;
        return Math.max(0f, 1f - (o - T_TILT) / (T_END - T_TILT));
    }

    public static float lift(int anim, boolean carry, float t) {
        float o = Math.min(outTime(anim, carry, t), T_TILT);
        return o < T_OPEN ? 0f : ease((o - T_OPEN) / (T_RISE - T_OPEN));
    }

    public static float upright(int anim, boolean carry, float t) {
        float o = Math.min(outTime(anim, carry, t), T_TILT);
        return o < T_RISE ? 0f : ease((o - T_RISE) / (T_TILT - T_RISE));
    }

    public float animTime(long gameTime, float partialTick) {
        return Math.max(0f, gameTime - start + partialTick);
    }

    public CompoundTag animTag() {
        CompoundTag t = new CompoundTag();
        t.putInt("a", anim);
        t.putLong("s", start);
        if (carry != null) t.putInt("k", carry.kind());
        return t;
    }

    public void readAnim(CompoundTag t) {
        anim = t.getInt("a");
        start = t.getLong("s");
        carry = t.contains("k") ? RbmkInsert.fresh(t.getInt("k")) : null;
    }

    private void begin(Level level, BigMachineBlockEntity be, int a, long at) {
        anim = a;
        start = at;
        changed.run();
        level.sendBlockUpdated(be.getBlockPos(), be.getBlockState(), be.getBlockState(), 3);
    }

    @Nullable
    public RbmkInsert slot(int i) { return i >= 0 && i < pool.length ? pool[i] : null; }

    private int workTicks() {
        return Math.max(1, machine.extra("work_ticks"));
    }

    public static boolean accepts(int slot, ItemStack stack) {
        return slot < 4 ? FuelSort.ofCore(stack) != null || FuelSort.simpleRod(stack) : blank(stack);
    }

    static boolean blank(ItemStack st) {
        RbmkInsert ins = RbmkInsert.of(st);
        return ins != null && ins.fuel() == 0 && !ins.spent() && !ins.broken() && !ins.hot();
    }

    @Nullable
    public IItemHandler at(BigMachine.Port p) {
        return switch (p.name()) {
            case "core_in" -> RodPlant.range(input, 0, 4, true);
            case "parts_in" -> RodPlant.range(input, 4, 6, true);
            case "scrap_out" -> RodPlant.range(output, 0, 4, false);
            case "fuel_out" -> RodPlant.range(output, 4, 8, false);
            default -> null;
        };
    }

    public static BlockPos spot(BigMachineBlockEntity be) {
        return be.machine().structure.world(be.getBlockPos(), Math.max(be.formedRot(), 0), SPOT_X, SPOT_Y, SPOT_Z);
    }

    public static BlockPos slotCell(BigMachineBlockEntity be, int rot, int i) {
        int n = side(be.machine());
        return be.machine().structure.world(be.getBlockPos(), rot, 1 + i % n, POOL_Y, 1 + i / n);
    }

    public record PoolHit(BigMachineBlockEntity be, int index) {}

    @Nullable
    public static PoolHit findPool(Level level, BlockPos pos) {
        for (BigMachine m : new BigMachine[] {BigMachine.RBMK_POOL, BigMachine.RBMK_POOL_MEDIUM, BigMachine.RBMK_POOL_LARGE}) {
            int n = side(m);
            for (int rot = 0; rot < 4; rot++) {
                for (int i = 0; i < n * n; i++) {
                    BlockPos off = m.structure.world(BlockPos.ZERO, rot, 1 + i % n, POOL_Y, 1 + i / n);
                    if (level.getBlockEntity(pos.subtract(off)) instanceof BigMachineBlockEntity be && be.machine() == m
                            && be.formedRot() == rot && be.rbmkPlant() != null) return new PoolHit(be, i);
                }
            }
        }
        return null;
    }

    @Nullable
    public RbmkInsert takeSlot(int i) {
        RbmkInsert ins = pool[i];
        pool[i] = null;
        if (ins != null) changed.run();
        return ins;
    }

    public boolean giveSlot(int i, RbmkInsert ins) {
        if (pool[i] != null) return false;
        pool[i] = ins;
        changed.run();
        return true;
    }

    int tick(Level level, BigMachineBlockEntity be, @Nullable MachineEnergy energy, boolean enabled, Map<String, FluidTank> tanks) {
        int was = status;
        int done = switch (machine) {
            case RBMK_ASSEMBLY_PLANT -> make(level, be, energy, enabled);
            case RBMK_DISASSEMBLY_PLANT -> strip(level, be, energy, enabled);
            default -> cool(tanks.get("water_in"), tanks.get("water_in_2"));
        };
        if (status != was) changed.run();
        return done;
    }

    private boolean power(@Nullable MachineEnergy energy) {
        int use = machine.energy == null ? 0 : machine.energy.use();
        if (energy != null && energy.getEnergyStored() < use) return false;
        if (energy != null) energy.drain(use);
        return true;
    }

    private int make(Level level, BigMachineBlockEntity be, @Nullable MachineEnergy energy, boolean enabled) {
        BlockPos spot = spot(be);
        long now = level.getGameTime();
        if (carry != null) {
            if (now - start < T_TILT) {
                status = WORKING;
                return 1;
            }
            if (!RbmkInsertBlock.free(level, spot)) {
                start = now - T_TILT;
                status = PICKUP;
                return 0;
            }
            RbmkInsertBlock.place(level, spot, carry);
            carry = null;
            begin(level, be, ANIM_OUT, now - T_TILT);
            status = WORKING;
            return 1;
        }
        if (anim != ANIM_NONE) {
            if (now - start < T_END) {
                status = WORKING;
                return 1;
            }
            begin(level, be, ANIM_NONE, 0);
        }
        if (!RbmkInsertBlock.free(level, spot)) {
            progress = 0;
            status = PICKUP;
            return 0;
        }
        int part = -1;
        for (int i = 4; i < 6 && part < 0; i++) if (blank(input.getStackInSlot(i))) part = i;
        if (part < 0) {
            progress = 0;
            status = NO_PART;
            return 0;
        }
        int kind = RbmkCore.typeOf(input.getStackInSlot(part));
        FuelSort sort = null;
        boolean simple = false;
        if (kind == RbmkCore.FUEL) {
            for (FuelSort f : FuelSort.values()) {
                if (count(f, false) >= FuelSort.CORES_PER_HULL) {
                    sort = f;
                    break;
                }
            }
            if (sort == null && count(null, true) >= 1) {
                sort = FuelSort.URANIUM;
                simple = true;
            }
            if (sort == null) {
                progress = 0;
                status = NO_FUEL;
                return 0;
            }
        }
        if (!enabled) {
            status = IDLE;
            return 0;
        }
        if (!power(energy)) {
            status = NO_POWER;
            return 0;
        }
        status = WORKING;
        if (++progress < workTicks()) return 1;
        progress = 0;
        input.extractItem(part, 1, false);
        if (kind == RbmkCore.FUEL) {
            FuelSort f = sort;
            if (simple) take(FuelSort::simpleRod, 1);
            else take(st -> FuelSort.ofCore(st) == f, FuelSort.CORES_PER_HULL);
        }
        carry = kind == RbmkCore.FUEL ? new RbmkInsert(kind, RbmkCore.FUEL_UNIT, sort, false, false, 0) : RbmkInsert.fresh(kind);
        begin(level, be, ANIM_OUT, now);
        return 1;
    }

    private int count(@Nullable FuelSort sort, boolean simple) {
        int n = 0;
        for (int i = 0; i < 4; i++) {
            ItemStack st = input.getStackInSlot(i);
            if (simple ? FuelSort.simpleRod(st) : FuelSort.ofCore(st) == sort) n += st.getCount();
        }
        return n;
    }

    private void take(java.util.function.Predicate<ItemStack> what, int n) {
        for (int i = 0; i < 4 && n > 0; i++) {
            ItemStack st = input.getStackInSlot(i);
            if (st.isEmpty() || !what.test(st)) continue;
            int k = Math.min(n, st.getCount());
            input.extractItem(i, k, false);
            n -= k;
        }
    }

    private int strip(Level level, BigMachineBlockEntity be, @Nullable MachineEnergy energy, boolean enabled) {
        long now = level.getGameTime();
        if (carry != null) {
            if (anim != ANIM_NONE) {
                if (now - start < T_END) {
                    status = WORKING;
                    return 1;
                }
                begin(level, be, ANIM_NONE, 0);
            }
            List<ItemStack> parts = parts(carry);
            if (!fits(parts)) {
                status = OUTPUT_FULL;
                return 0;
            }
            if (!enabled) {
                status = IDLE;
                return 0;
            }
            if (!power(energy)) {
                status = NO_POWER;
                return 0;
            }
            status = WORKING;
            if (++progress < workTicks()) return 1;
            progress = 0;
            for (ItemStack st : parts) insert(output, st);
            carry = null;
            begin(level, be, ANIM_NONE, 0);
            return 1;
        }
        BlockPos spot = spot(be);
        BlockPos head = spot.above(RbmkInsert.CELLS - 1);
        if (!RbmkInsertBlock.column(level, head)) {
            progress = 0;
            status = RbmkInsertBlock.free(level, spot) ? NO_INSERT : MISPLACED;
            return 0;
        }
        RbmkInsert ins = RbmkInsertBlock.read(level, head);
        if (ins == null) ins = RbmkInsert.fresh(level.getBlockState(head).getValue(RbmkInsertBlock.KIND));
        if (ins.hot()) {
            progress = 0;
            status = HOT;
            return 0;
        }
        List<ItemStack> parts = parts(ins);
        if (!fits(parts)) {
            status = OUTPUT_FULL;
            return 0;
        }
        if (!enabled) {
            status = IDLE;
            return 0;
        }
        if (!power(energy)) {
            status = NO_POWER;
            return 0;
        }
        status = WORKING;
        progress = 0;
        RbmkInsertBlock.remove(level, head);
        carry = ins;
        begin(level, be, ANIM_IN, now);
        return 1;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("nuclearsq", id));
    }

    public static List<ItemStack> parts(RbmkInsert ins) {
        List<ItemStack> out = new ArrayList<>();
        if (!ins.fuelKind()) {
            out.add(RbmkInsert.fresh(ins.kind()).item());
            return out;
        }
        if (ins.broken()) {
            out.add(new ItemStack(item("zircaloy_scrap_sqc"), SCRAP));
            out.add(new ItemStack(ins.sort().spent(), SCRAP));
            return out;
        }
        out.add(RbmkInsert.fresh(RbmkCore.FUEL).item());
        if (ins.spent()) out.add(new ItemStack(ins.sort().spent(), SCRAP));
        else if (ins.fuel() >= RbmkCore.FUEL_UNIT) out.add(new ItemStack(ins.sort().core(), FuelSort.CORES_PER_HULL));
        return out;
    }

    private static boolean fuelSide(ItemStack st) {
        return RbmkCore.typeOf(st) == RbmkCore.EMPTY && !st.is(item("zircaloy_scrap_sqc"));
    }

    private boolean fits(List<ItemStack> parts) {
        ItemStackHandler copy = new ItemStackHandler(output.getSlots());
        for (int i = 0; i < output.getSlots(); i++) copy.setStackInSlot(i, output.getStackInSlot(i).copy());
        for (ItemStack st : parts) if (!insert(copy, st.copy()).isEmpty()) return false;
        return true;
    }

    private static ItemStack insert(ItemStackHandler h, ItemStack st) {
        int from = fuelSide(st) ? 4 : 0;
        for (int i = from; i < from + 4 && !st.isEmpty(); i++) st = h.insertItem(i, st, false);
        return st;
    }

    private int cool(@Nullable FluidTank water, @Nullable FluidTank water2) {
        if (++ticks % 20 != 0) return status == COOLING ? 1 : 0;
        int hot = 0, any = 0;
        for (RbmkInsert ins : pool) {
            if (ins == null) continue;
            any++;
            if (ins.hot()) hot++;
        }
        if (hot == 0) {
            status = any > 0 ? COOLED : IDLE;
            return 0;
        }
        int boil = hot * POOL_BOIL;
        int have = (water == null ? 0 : water.getFluidAmount()) + (water2 == null ? 0 : water2.getFluidAmount());
        if (water == null || have < POOL_WATER + boil) {
            status = NO_WATER;
            return 0;
        }
        int left = boil - water.drain(boil, IFluidHandler.FluidAction.EXECUTE).getAmount();
        if (left > 0 && water2 != null) water2.drain(left, IFluidHandler.FluidAction.EXECUTE);
        for (int i = 0; i < pool.length; i++) if (pool[i] != null && pool[i].hot()) pool[i] = pool[i].withDecay(pool[i].decay() - 20);
        status = COOLING;
        changed.run();
        return 1;
    }

    public int maxCoolSeconds() {
        int m = 0;
        for (RbmkInsert ins : pool) if (ins != null) m = Math.max(m, ins.coolSeconds());
        return m;
    }

    public byte[] poolView() {
        byte[] v = new byte[pool.length];
        for (int i = 0; i < pool.length; i++) {
            RbmkInsert ins = pool[i];
            if (ins != null) v[i] = (byte) (ins.kind() | (ins.hot() ? 8 : 0) | (ins.broken() ? 16 : 0));
        }
        return v;
    }

    public void dropAll(Level level, BlockPos pos) {
        for (ItemStackHandler h : new ItemStackHandler[] {input, output}) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack st = h.getStackInSlot(i);
                if (!st.isEmpty()) Block.popResource(level, pos, st.copy());
                h.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        for (int i = 0; i < pool.length; i++) {
            if (pool[i] != null) Block.popResource(level, pos, pool[i].item());
            pool[i] = null;
        }
        if (carry != null) Block.popResource(level, pos, carry.item());
        carry = null;
        anim = ANIM_NONE;
    }

    public CompoundTag save(HolderLookup.Provider reg) {
        CompoundTag t = new CompoundTag();
        t.put("in", input.serializeNBT(reg));
        t.put("out", output.serializeNBT(reg));
        t.putInt("progress", progress);
        ListTag l = new ListTag();
        for (int i = 0; i < pool.length; i++) {
            if (pool[i] == null) continue;
            CompoundTag c = pool[i].save();
            c.putInt("slot", i);
            l.add(c);
        }
        t.put("pool", l);
        if (carry != null) t.put("carry", carry.save());
        t.putInt("anim", anim);
        t.putLong("anim_start", start);
        return t;
    }

    public void load(CompoundTag t, HolderLookup.Provider reg) {
        if (t.contains("in")) input.deserializeNBT(reg, t.getCompound("in"));
        if (t.contains("out")) output.deserializeNBT(reg, t.getCompound("out"));
        progress = t.getInt("progress");
        java.util.Arrays.fill(pool, null);
        ListTag l = t.getList("pool", Tag.TAG_COMPOUND);
        for (int k = 0; k < l.size(); k++) {
            CompoundTag c = l.getCompound(k);
            int i = c.getInt("slot");
            if (i >= 0 && i < pool.length) pool[i] = RbmkInsert.load(c);
        }
        carry = t.contains("carry") ? RbmkInsert.load(t.getCompound("carry")) : null;
        anim = t.getInt("anim");
        start = t.getLong("anim_start");
    }
}
