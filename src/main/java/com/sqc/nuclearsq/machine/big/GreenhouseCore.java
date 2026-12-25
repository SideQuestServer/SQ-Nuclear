package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.machine.MachineEnergy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TallFlowerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.FarmlandWaterManager;
import net.neoforged.neoforge.common.ticket.AABBTicket;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

public class GreenhouseCore {
    public static final int SEED_SLOTS = 9, FERT_SLOTS = 3, OUT_SLOTS = 27, CYCLE = 40, TREE_MAX = 2048, TREE_STAND = 2400, CHOP_PER_TICK = 1, SPREAD_MAX = 8;

    private final BigMachineBlockEntity be;
    private final BigMachine machine;
    private final MachineEnergy energy;
    private final ItemStackHandler seeds, fert, out, mods;
    private final List<ItemStack> pending = new ArrayList<>();
    private boolean auto, wet, dirty;
    private int fertTicks, scan, ripe, plants, ripeCount, plantCount, factor, soil, soilCount, hint;
    private AABBTicket water;
    private final List<BlockPos> lights = new ArrayList<>();
    private final ArrayDeque<BlockPos> felling = new ArrayDeque<>();
    private final List<BlockPos> fellBases = new ArrayList<>();
    private final List<ItemStack> fellDrops = new ArrayList<>();
    private final java.util.Map<Long, Long> grown = new java.util.HashMap<>();
    private final java.util.Map<Block, Integer> spreadCount = new java.util.HashMap<>(), spreadLast = new java.util.HashMap<>(), spreadLeft = new java.util.HashMap<>();
    private long harvested;
    private double acc;
    private String state = "idle";

    public GreenhouseCore(BigMachineBlockEntity be, MachineEnergy energy) {
        this.be = be;
        this.machine = be.machine();
        this.energy = energy;
        this.seeds = handler(SEED_SLOTS, 0);
        this.fert = handler(FERT_SLOTS, 1);
        this.out = handler(OUT_SLOTS, 2);
        this.mods = handler(1, 3);
    }

    private ItemStackHandler handler(int size, int kind) {
        return new ItemStackHandler(size) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return kind == 0 ? plantable(stack) : kind == 1 ? fertValue(stack) > 0 : kind == 3 ? isModule(stack) : true;
            }

            @Override
            public int getSlotLimit(int slot) {
                return kind == 3 ? Math.max(1, machine.extra("module_max")) : super.getSlotLimit(slot);
            }

            @Override
            protected void onContentsChanged(int slot) {
                be.setChanged();
            }
        };
    }

    public static final int SHOWER_START = 1000, SHOWER_TICKS = 600;

    public static boolean shower(Level level) {
        long t = level.getGameTime() % 24000L;
        return t >= SHOWER_START && t < SHOWER_START + SHOWER_TICKS;
    }

    static int lampPx(BigMachine m) {
        int rise = m.w < 7 ? 16 : m.w < 13 ? 20 : 26;
        return (m.h - 1) * 16 + 12 - rise - 4;
    }

    static int doorX(BigMachine m) {
        int cx = m.w < 7 ? 3 : m.w / 2;
        return (24 + 32 * ((cx - 1) / 2)) / 16;
    }

    static int gablePx(BigMachine m) {
        int rise = m.w < 7 ? 16 : m.w < 13 ? 20 : 26;
        int top = (m.h - 1) * 16 + 12;
        return (top - rise + top) / 2 + 2;
    }

    static List<Integer> lampXs(BigMachine m) {
        List<Integer> xs = new ArrayList<>();
        int ridges = m.w < 7 ? 1 : 2, half = (m.w - 1) * 16 / ridges / 2;
        for (int k = 0; k < ridges; k++) xs.add(((2 * k + 1) * half + 8) / 16);
        return xs;
    }

    static List<Double> pipeXs(BigMachine m) {
        List<Double> xs = new ArrayList<>();
        int ridges = m.w < 7 ? 1 : 2;
        double half = (m.w - 1) * 16.0 / ridges / 2;
        for (int k = 0; k < ridges; k++) xs.add((2 * k + 1) * half / 16.0);
        return xs;
    }

    public static boolean night(Level level) {
        long t = level.getDayTime() % 24000L;
        return t >= 13000L && t < 23000L;
    }

    public static void drip(Level level, BigMachineBlockEntity be) {
        BigMachine m = be.machine();
        boolean rain = shower(level);
        double y = (lampPx(m) - 3) / 16.0;
        int rows = Math.max(m.d - 1, 4) / 4 * 4;
        for (double fx : pipeXs(m)) {
            int x = (int) Math.floor(fx);
            double t = fx - x;
            for (int z = 1; z < rows; z++) {
                if (z % 4 == 0 || level.random.nextInt(rain ? 3 : 60) != 0) continue;
                BlockPos a = m.structure.world(be.getBlockPos(), be.formedRot(), x, 0, z);
                BlockPos b = m.structure.world(be.getBlockPos(), be.formedRot(), x + 1, 0, z);
                double px = a.getX() + (b.getX() - a.getX()) * t, pz = a.getZ() + (b.getZ() - a.getZ()) * t;
                level.addParticle(rain ? net.minecraft.core.particles.ParticleTypes.FALLING_WATER : net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER,
                        px + 0.4 + level.random.nextDouble() * 0.2, a.getY() + y, pz + 0.4 + level.random.nextDouble() * 0.2, 0, 0, 0);
            }
        }
    }

    public static boolean handles(BigMachine m) {
        return m.isGreenhouse();
    }

    public static boolean plantable(ItemStack stack) {
        if (stack.is(ItemTags.SAPLINGS)) return true;
        if (!(stack.getItem() instanceof BlockItem bi)) return false;
        Block b = bi.getBlock();
        return b instanceof CropBlock || b instanceof StemBlock || b instanceof PitcherCropBlock || b instanceof NetherWartBlock
                || b instanceof SaplingBlock || b instanceof SweetBerryBushBlock || b instanceof SugarCaneBlock || b instanceof CactusBlock
                || b instanceof BambooSaplingBlock || b instanceof CocoaBlock || b instanceof FlowerBlock || b instanceof TallFlowerBlock || b instanceof MushroomBlock;
    }

    private static boolean flower(BlockState st) {
        return st.getBlock() instanceof FlowerBlock || st.getBlock() instanceof TallFlowerBlock && st.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER
                || st.getBlock() instanceof MushroomBlock;
    }

    public static boolean isModule(ItemStack stack) {
        return stack.is(com.sqc.nuclearsq.greenhouse.GreenhouseRegistry.GROWTH_MODULE.get());
    }

    public int modules() {
        return Math.min(mods.getStackInSlot(0).getCount(), Math.max(0, machine.extra("module_max")));
    }

    public int moduleUse() {
        return modules() * machine.extra("module_fe_t");
    }

    public static boolean isFertilizer(ItemStack stack) {
        return stack.is(Items.BONE_MEAL) || stack.is(Items.BONE_BLOCK) || stack.is(com.sqc.nuclearsq.registry.CatalogRegistry.COMPOST.get())
                || stack.is(com.sqc.nuclearsq.registry.CatalogRegistry.AMMONIA_FERTILIZER.get()) || ComposterBlock.COMPOSTABLES.getFloat(stack.getItem()) > 0;
    }

    public int fertValue(ItemStack stack) {
        int base = Math.max(1, machine.extra("fert_ticks"));
        if (stack.is(Items.BONE_MEAL) || stack.is(com.sqc.nuclearsq.registry.CatalogRegistry.COMPOST.get())) return base;
        if (stack.is(Items.BONE_BLOCK)) return base * 9;
        if (stack.is(com.sqc.nuclearsq.registry.CatalogRegistry.AMMONIA_FERTILIZER.get())) return base * 4;
        float c = ComposterBlock.COMPOSTABLES.getFloat(stack.getItem());
        return c <= 0 ? 0 : Math.max(1, Math.round(base * c / 7f));
    }

    public ItemStackHandler seeds() { return seeds; }

    public ItemStackHandler fertilizer() { return fert; }

    public ItemStackHandler output() { return out; }

    public ItemStackHandler moduleSlot() { return mods; }

    public String state() { return state; }

    public boolean auto() { return auto; }

    public int factor() { return factor; }

    public int fertSeconds() { return fertTicks / 20; }

    public int ripe() { return ripe; }

    public int plants() { return plants; }

    public int hint() { return hint; }

    public void release() {
        if (water != null) {
            water.invalidate();
            water = null;
        }
    }

    public void unlight(Level level) {
        for (BlockPos p : lights) if (level.getBlockState(p).is(Blocks.LIGHT)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        lights.clear();
    }

    private void light(ServerLevel sl, boolean on) {
        if (!on) {
            if (!lights.isEmpty()) unlight(sl);
            return;
        }
        if (sl.getGameTime() % 40 != 0) return;
        int y = (gablePx(machine) - 6) / 16, rows = Math.max(machine.d - 1, 4) / 4 * 4;
        BlockState lamp = Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15);
        List<BlockPos> outside = new ArrayList<>();
        outside.add(at(doorX(machine), 3, -1));
        if (machine.w >= 13) outside.add(at(doorX(machine), 3, machine.d));
        for (BlockPos p : outside) {
            BlockState st = sl.getBlockState(p);
            if (st.isAir()) {
                sl.setBlock(p, lamp, 3);
                if (!lights.contains(p)) lights.add(p);
            } else if (st.is(Blocks.LIGHT) && !lights.contains(p)) {
                lights.add(p);
            }
        }
        for (int x : lampXs(machine)) {
            for (int z = 1; z < rows && z < machine.d - 1; z++) {
                if (z % 4 == 0) continue;
                BlockPos p = at(x, y, z);
                BlockState st = sl.getBlockState(p);
                if (st.isAir()) {
                    sl.setBlock(p, lamp, 3);
                    if (!lights.contains(p)) lights.add(p);
                } else if (st.is(Blocks.LIGHT) && !lights.contains(p)) {
                    lights.add(p);
                }
            }
        }
    }

    private void hydrate(ServerLevel sl, boolean on) {
        if (!on) {
            release();
            return;
        }
        if (water != null) return;
        BlockPos a = at(1, -1, 1), c = at(machine.w - 2, machine.h - 2, machine.d - 2);
        water = FarmlandWaterManager.addAABBTicket(sl, new AABB(Math.min(a.getX(), c.getX()), a.getY(), Math.min(a.getZ(), c.getZ()),
                Math.max(a.getX(), c.getX()) + 1, c.getY() + 1, Math.max(a.getZ(), c.getZ()) + 1));
    }

    private boolean cropSeeds() {
        for (int i = 0; i < seeds.getSlots(); i++) {
            ItemStack st = seeds.getStackInSlot(i);
            if (!st.isEmpty() && !st.is(ItemTags.SAPLINGS) && !(st.getItem() instanceof BlockItem bi
                    && (bi.getBlock() instanceof CactusBlock || bi.getBlock() instanceof SugarCaneBlock || bi.getBlock() instanceof MushroomBlock))) return true;
        }
        return false;
    }

    private int hintNow() {
        boolean any = false;
        for (int i = 0; i < seeds.getSlots() && !any; i++) any = !seeds.getStackInSlot(i).isEmpty();
        if (!auto) return any ? 1 : 0;
        if (!any) return 3;
        if (soil == 0 && plants == 0) return 2;
        return 0;
    }

    public long harvested() { return harvested; }

    public boolean canAuto() {
        if (energy.getEnergyStored() < Math.max(1, machine.energy.use())) return false;
        for (int i = 0; i < seeds.getSlots(); i++) if (!seeds.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    public void setAuto(boolean on) {
        if (on && !canAuto()) return;
        auto = on;
        hint = hintNow();
        dirty = true;
        be.setChanged();
    }

    public boolean takeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }

    private void setState(String s) {
        if (!s.equals(state)) {
            state = s;
            dirty = true;
        }
    }

    public int tick(Level level, boolean formed, boolean enabled) {
        if (!(level instanceof ServerLevel sl) || !formed || be.formedRot() < 0) {
            factor = 0;
            release();
            if (level != null && !level.isClientSide && !lights.isEmpty()) unlight(level);
            return 0;
        }
        if (!enabled) {
            factor = 0;
            release();
            light(sl, false);
            return 0;
        }
        flush();
        int use = plants == 0 && (!auto || hintNow() != 0) ? 0 : machine.energy.use();
        if (fertTicks > 0) use = use * Math.max(100, machine.extra("fert_use_pct")) / 100;
        if (use > 0) use += moduleUse();
        if (energy.getEnergyStored() < use) {
            factor = 0;
            wet = false;
            release();
            light(sl, false);
            setState("no_power");
            return 0;
        }
        energy.drain(use);
        int rate = Math.max(1, machine.extra("water_mb_t"));
        FluidTank w = be.tank("water_in");
        wet = w != null && w.getFluidAmount() >= rate;
        if (wet) w.drain(rate, IFluidHandler.FluidAction.EXECUTE);
        hydrate(sl, wet);
        light(sl, wet);
        if (wet && fertTicks <= 0) refill();
        factor = !wet ? 0 : night(sl) ? 1 : fertTicks > 0 ? machine.extra("fert_factor") : machine.extra("factor");
        if (auto) chop(sl);
        if (wet) {
            grow(sl, factor);
            if (fertTicks > 0 && !night(sl)) fertTicks--;
        }
        scan(sl);
        setState(!wet ? "no_water" : !pending.isEmpty() ? "output_full" : "running");
        return wet ? 1 : 0;
    }

    private void refill() {
        for (int i = 0; i < fert.getSlots(); i++) {
            ItemStack st = fert.getStackInSlot(i);
            int v = fertValue(st);
            if (v <= 0) continue;
            fert.extractItem(i, 1, false);
            fertTicks += v;
            return;
        }
    }

    private BlockPos at(int x, int y, int z) {
        return machine.structure.world(be.getBlockPos(), be.formedRot(), x, y, z);
    }

    private boolean inside(BlockPos lo, BlockPos hi, BlockPos p) {
        return p.getX() >= lo.getX() && p.getX() <= hi.getX() && p.getY() >= lo.getY() && p.getY() <= hi.getY()
                && p.getZ() >= lo.getZ() && p.getZ() <= hi.getZ();
    }

    private void grow(ServerLevel sl, int f) {
        if (f <= 1) return;
        int iw = machine.w - 2, ih = machine.h - 1, id = machine.d - 2;
        int speed = sl.getGameRules().getInt(GameRules.RULE_RANDOMTICKING);
        acc += (f - 1) * speed * (double) (iw * ih * id) / 4096.0 * (100 + modules() * machine.extra("module_pct")) / 100.0;
        int n = 0;
        while (acc >= 1 && n++ < 512) {
            acc -= 1;
            BlockPos p = at(1 + sl.random.nextInt(iw), sl.random.nextInt(ih), 1 + sl.random.nextInt(id));
            BlockState st = sl.getBlockState(p);
            Block b = st.getBlock();
            if (b instanceof SaplingBlock sap && !(b instanceof MangrovePropaguleBlock)) {
                if (sl.getBlockState(p.below()).getBlock() instanceof FarmBlock) sl.setBlock(p.below(), Blocks.DIRT.defaultBlockState(), 3);
                if (sl.random.nextInt(7) == 0) sap.advanceTree(sl, p, st, sl.random);
            } else if (b instanceof CropBlock || b instanceof StemBlock || b instanceof PitcherCropBlock || b instanceof NetherWartBlock
                    || b instanceof SugarCaneBlock || b instanceof CactusBlock || b instanceof BambooStalkBlock || b instanceof BambooSaplingBlock
                    || b instanceof SweetBerryBushBlock || b instanceof CocoaBlock || b instanceof MangrovePropaguleBlock) {
                if (st.isRandomlyTicking()) st.randomTick(sl, p, sl.random);
                if (b instanceof StemBlock) keepFruitInside(sl, p, st, false);
            } else if (flower(st) && spreadLast.getOrDefault(b, 0) < SPREAD_MAX && sl.random.nextInt(8) == 0) {
                bloom(sl, p, st);
            }
        }
        if (acc > 1) acc = 0;
    }

    private void scan(ServerLevel sl) {
        int iw = machine.w - 2, ih = machine.h, id = machine.d - 2;
        int total = iw * ih * id, per = (total + CYCLE - 1) / CYCLE;
        BlockPos lo = null, hi = null;
        for (int k = 0; k < per; k++) {
            if (scan >= total) {
                scan = 0;
                ripe = ripeCount;
                plants = plantCount;
                soil = soilCount;
                ripeCount = 0;
                plantCount = 0;
                soilCount = 0;
                spreadLast.clear();
                spreadLast.putAll(spreadCount);
                spreadCount.clear();
                spreadLeft.clear();
                for (var e : spreadLast.entrySet()) if (e.getValue() >= SPREAD_MAX) spreadLeft.put(e.getKey(), e.getValue());
                int h = hintNow();
                if (h != hint) {
                    hint = h;
                    dirty = true;
                }
            }
            int i = scan++;
            int x = 1 + i % iw, z = 1 + (i / iw) % id, y = i / (iw * id) - 1;
            BlockPos p = at(x, y, z);
            BlockState st = sl.getBlockState(p);
            if (st.isAir()) continue;
            Block b = st.getBlock();
            if (b == Blocks.SNOW || b == Blocks.POWDER_SNOW || b == Blocks.SNOW_BLOCK || b == Blocks.ICE) {
                sl.setBlock(p, b == Blocks.ICE ? Blocks.WATER.defaultBlockState() : y == -1 ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
                continue;
            }
            if (y == -1 && b == Blocks.GRASS_BLOCK && st.getValue(net.minecraft.world.level.block.SnowyDirtBlock.SNOWY) && sl.getBlockState(p.above()).isAir()) {
                st = st.setValue(net.minecraft.world.level.block.SnowyDirtBlock.SNOWY, false);
                sl.setBlock(p, st, 3);
            }
            boolean tree = y == -1 && treeSpot(x, z) && saplings();
            if (b instanceof FarmBlock) {
                if (wet && st.getValue(FarmBlock.MOISTURE) < FarmBlock.MAX_MOISTURE) sl.setBlock(p, st.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), 2);
                boolean free = y < machine.h - 2 && sl.getBlockState(p.above()).isAir();
                if (free) soilCount++;
                if (tree) {
                    if (auto && free && pending.isEmpty() && treeRoom(sl, p)) {
                        sl.setBlock(p, Blocks.DIRT.defaultBlockState(), 3);
                        sapling(sl, p.above());
                    }
                    continue;
                }
                if (auto && free && pending.isEmpty()) plant(sl, p.above());
                continue;
            }
            if (y == -1 && (b == Blocks.DIRT || b == Blocks.GRASS_BLOCK) && sl.getBlockState(p.above()).isAir()) {
                soilCount++;
                if (tree) {
                    if (auto && wet && pending.isEmpty() && treeRoom(sl, p)) sapling(sl, p.above());
                    continue;
                }
                if (auto && wet && pending.isEmpty() && cropSeeds()) {
                    sl.setBlock(p, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), 3);
                    plant(sl, p.above());
                }
                continue;
            }
            if ((b == Blocks.SOUL_SAND || st.is(BlockTags.SAND) || st.is(BlockTags.MUSHROOM_GROW_BLOCK)) && y < machine.h - 2 && sl.getBlockState(p.above()).isAir()) {
                soilCount++;
                if (auto && pending.isEmpty()) plant(sl, p.above());
                continue;
            }
            if (y < 0) continue;
            if (b instanceof AttachedStemBlock && keepFruitInside(sl, p, st, true)) continue;
            boolean ready = ready(sl, p, st);
            if (plant(st)) plantCount++;
            if (flower(st)) spreadCount.merge(b, 1, Integer::sum);
            if (ready) ripeCount++;
            if (!ready || !auto || !pending.isEmpty()) continue;
            if (lo == null) {
                BlockPos a = at(1, -1, 1), c = at(machine.w - 2, machine.h - 2, machine.d - 2);
                lo = new BlockPos(Math.min(a.getX(), c.getX()), a.getY(), Math.min(a.getZ(), c.getZ()));
                hi = new BlockPos(Math.max(a.getX(), c.getX()), c.getY(), Math.max(a.getZ(), c.getZ()));
            }
            harvest(sl, p, st, lo, hi);
        }
    }

    private static boolean plant(BlockState st) {
        Block b = st.getBlock();
        return b instanceof CropBlock || b instanceof StemBlock || b instanceof PitcherCropBlock || b instanceof NetherWartBlock
                || b instanceof SaplingBlock || b instanceof SweetBerryBushBlock || b instanceof SugarCaneBlock || b instanceof CactusBlock
                || b instanceof BambooStalkBlock || b instanceof BambooSaplingBlock || b instanceof CocoaBlock || st.is(BlockTags.LOGS) || flower(st);
    }

    private boolean ready(ServerLevel sl, BlockPos p, BlockState st) {
        Block b = st.getBlock();
        if (b instanceof CropBlock crop) return crop.isMaxAge(st);
        if (b instanceof NetherWartBlock) return st.getValue(NetherWartBlock.AGE) >= 3;
        if (b instanceof SweetBerryBushBlock) return st.getValue(SweetBerryBushBlock.AGE) >= 3;
        if (b instanceof CocoaBlock) return st.getValue(CocoaBlock.AGE) >= 2;
        if (b == Blocks.PUMPKIN || b == Blocks.MELON) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockState n = sl.getBlockState(p.relative(d));
                if (n.getBlock() instanceof AttachedStemBlock && n.getValue(AttachedStemBlock.FACING) == d.getOpposite()) return true;
            }
            return false;
        }
        if (b instanceof SugarCaneBlock || b instanceof CactusBlock || b instanceof BambooStalkBlock) {
            return sl.getBlockState(p.below()).is(b) && !sl.getBlockState(p.above()).is(b);
        }
        if (st.is(BlockTags.LOGS)) return sl.getBlockState(p.below()).is(BlockTags.DIRT);
        if (flower(st)) return spreadLeft.getOrDefault(b, 0) > 1;
        return false;
    }

    private void harvest(ServerLevel sl, BlockPos p, BlockState st, BlockPos lo, BlockPos hi) {
        Block b = st.getBlock();
        if (st.is(BlockTags.LOGS)) {
            if (!felling.isEmpty()) return;
            long now = sl.getGameTime();
            Long since = grown.putIfAbsent(p.asLong(), now);
            if (since == null || now - since < TREE_STAND) return;
            grown.remove(p.asLong());
            fell(sl, p, lo, hi);
            return;
        }
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(st, sl, p, null));
        if (b instanceof CropBlock crop) {
            ItemStack seed = b.getCloneItemStack(sl, p, st);
            sl.setBlock(p, take(drops, seed) ? crop.getStateForAge(0) : Blocks.AIR.defaultBlockState(), 3);
        } else if (b instanceof NetherWartBlock) {
            sl.setBlock(p, take(drops, new ItemStack(Items.NETHER_WART)) ? st.setValue(NetherWartBlock.AGE, 0) : Blocks.AIR.defaultBlockState(), 3);
        } else if (b instanceof SweetBerryBushBlock) {
            drops.clear();
            drops.add(new ItemStack(Items.SWEET_BERRIES, 2 + sl.random.nextInt(2)));
            sl.setBlock(p, st.setValue(SweetBerryBushBlock.AGE, 1), 3);
        } else if (b instanceof CocoaBlock) {
            sl.setBlock(p, take(drops, new ItemStack(Items.COCOA_BEANS)) ? st.setValue(CocoaBlock.AGE, 0) : Blocks.AIR.defaultBlockState(), 3);
        } else {
            sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            if (flower(st)) {
                spreadLeft.merge(b, -1, Integer::sum);
                spreadCount.merge(b, -1, Integer::sum);
            }
        }
        harvested += count(drops);
        for (ItemStack d : drops) add(d);
    }

    private boolean take(List<ItemStack> drops, ItemStack seed) {
        if (seed.isEmpty()) return false;
        for (ItemStack d : drops) {
            if (ItemStack.isSameItemSameComponents(d, seed) && !d.isEmpty()) {
                d.shrink(1);
                return true;
            }
        }
        for (int i = 0; i < seeds.getSlots(); i++) {
            if (ItemStack.isSameItemSameComponents(seeds.getStackInSlot(i), seed)) {
                seeds.extractItem(i, 1, false);
                return true;
            }
        }
        return false;
    }

    private boolean treeSpot(int x, int z) {
        return spot(x, machine.w) && spot(z, machine.d);
    }

    private static boolean spot(int v, int size) {
        int c = size / 2, a = 0, b = 0;
        for (int i = 2; i <= size - 3; i++) {
            if (Math.floorMod(i - c, 4) == 0) a++;
            if (Math.floorMod(i - c, 4) == 2) b++;
        }
        return Math.floorMod(v - c, 4) == (a >= b ? 0 : 2) && v >= 2 && v <= size - 3;
    }

    private boolean saplings() {
        for (int i = 0; i < seeds.getSlots(); i++) if (seeds.getStackInSlot(i).is(ItemTags.SAPLINGS)) return true;
        return false;
    }

    private boolean treeRoom(ServerLevel sl, BlockPos ground) {
        if (machine.h - 2 < 6) return false;
        for (int dy = 1; dy <= 5; dy++) if (!sl.getBlockState(ground.above(dy)).isAir()) return false;
        return true;
    }

    private void sapling(ServerLevel sl, BlockPos p) {
        for (int i = 0; i < seeds.getSlots(); i++) {
            ItemStack st = seeds.getStackInSlot(i);
            if (st.isEmpty() || !st.is(ItemTags.SAPLINGS) || !(st.getItem() instanceof BlockItem bi)) continue;
            BlockState s = bi.getBlock().defaultBlockState();
            if (!s.canSurvive(sl, p)) continue;
            sl.setBlock(p, s, 3);
            seeds.extractItem(i, 1, false);
            return;
        }
    }

    private static boolean stem(BlockState st) {
        return st.getBlock() instanceof StemBlock || st.getBlock() instanceof AttachedStemBlock;
    }

    private boolean nearStem(ServerLevel sl, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = p.relative(d);
            BlockState st = sl.getBlockState(n);
            if (stem(st) || flower(st)) return true;
        }
        return false;
    }

    private boolean interior(BlockPos q) {
        BlockPos a = at(1, -1, 1), c = at(machine.w - 2, machine.h - 2, machine.d - 2);
        return q.getX() >= Math.min(a.getX(), c.getX()) && q.getX() <= Math.max(a.getX(), c.getX())
                && q.getZ() >= Math.min(a.getZ(), c.getZ()) && q.getZ() <= Math.max(a.getZ(), c.getZ());
    }

    private boolean keepFruitInside(ServerLevel sl, BlockPos p, BlockState old, boolean keep) {
        BlockState st = sl.getBlockState(p);
        if (!(st.getBlock() instanceof AttachedStemBlock)) return false;
        BlockPos f = p.relative(st.getValue(AttachedStemBlock.FACING));
        if (interior(f)) return false;
        BlockState fruit = sl.getBlockState(f);
        if (fruit.is(Blocks.PUMPKIN) || fruit.is(Blocks.MELON)) {
            if (keep) for (ItemStack d : Block.getDrops(fruit, sl, f, null)) add(d);
            sl.setBlock(f, Blocks.AIR.defaultBlockState(), 3);
        }
        Block stem = st.is(Blocks.ATTACHED_MELON_STEM) ? Blocks.MELON_STEM : Blocks.PUMPKIN_STEM;
        sl.setBlock(p, old.getBlock() instanceof StemBlock ? old : stem.defaultBlockState().setValue(StemBlock.AGE, StemBlock.MAX_AGE), 3);
        return true;
    }

    private boolean fruitRoom(ServerLevel sl, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = p.relative(d);
            if (!interior(n)) continue;
            BlockState below = sl.getBlockState(n.below());
            if (sl.getBlockState(n).isAir() && (below.getBlock() instanceof FarmBlock || below.is(BlockTags.DIRT))) return true;
        }
        return false;
    }

    private void plant(ServerLevel sl, BlockPos p) {
        if (nearStem(sl, p)) return;
        for (int i = 0; i < seeds.getSlots(); i++) {
            ItemStack st = seeds.getStackInSlot(i);
            if (st.isEmpty() || !(st.getItem() instanceof BlockItem bi) || st.is(ItemTags.SAPLINGS)) continue;
            Block b = bi.getBlock();
            if (b instanceof SaplingBlock || b instanceof CocoaBlock || b instanceof BambooSaplingBlock || b instanceof SweetBerryBushBlock) continue;
            if ((b instanceof StemBlock || b instanceof FlowerBlock || b instanceof TallFlowerBlock || b instanceof MushroomBlock) && !fruitRoom(sl, p)) continue;
            BlockState s = b.defaultBlockState();
            if (!s.canSurvive(sl, p) || b instanceof TallFlowerBlock && !sl.getBlockState(p.above()).isAir()) continue;
            if (b instanceof TallFlowerBlock) DoublePlantBlock.placeAt(sl, s, p, 3);
            else sl.setBlock(p, s, 3);
            seeds.extractItem(i, 1, false);
            return;
        }
    }

    private void bloom(ServerLevel sl, BlockPos p, BlockState st) {
        List<BlockPos> free = new ArrayList<>();
        boolean tall = st.getBlock() instanceof TallFlowerBlock;
        BlockState s = st.getBlock().defaultBlockState();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = p.relative(d);
            if (!interior(n) || !sl.getBlockState(n).isAir() || tall && !sl.getBlockState(n.above()).isAir()) continue;
            BlockState below = sl.getBlockState(n.below());
            if ((below.getBlock() instanceof FarmBlock || below.is(BlockTags.DIRT)) && s.canSurvive(sl, n)) free.add(n);
        }
        if (free.isEmpty()) return;
        BlockPos n = free.get(sl.random.nextInt(free.size()));
        if (tall) DoublePlantBlock.placeAt(sl, s, n, 3);
        else sl.setBlock(n, s, 3);
        be.setChanged();
    }

    private void fell(ServerLevel sl, BlockPos start, BlockPos lo, BlockPos hi) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        List<BlockPos> parts = new ArrayList<>();
        List<BlockPos> bases = new ArrayList<>();
        queue.add(start);
        seen.add(start);
        int leaves = 0;
        while (!queue.isEmpty() && parts.size() < TREE_MAX) {
            BlockPos p = queue.poll();
            BlockState st = sl.getBlockState(p);
            boolean log = st.is(BlockTags.LOGS);
            if (log) {
                if (sl.getBlockState(p.below()).is(BlockTags.DIRT)) bases.add(p);
            } else if (st.getBlock() instanceof LeavesBlock) {
                if (st.getValue(LeavesBlock.PERSISTENT)) continue;
                leaves++;
            } else if (!(st.getBlock() instanceof CocoaBlock || st.getBlock() instanceof VineBlock || st.getBlock() instanceof MangrovePropaguleBlock)) {
                continue;
            }
            parts.add(p);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (!log && Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != 1) continue;
                        BlockPos n = p.offset(dx, dy, dz);
                        if (!inside(lo, hi, n) || n.getY() < lo.getY() + 1 || !seen.add(n)) continue;
                        BlockState ns = sl.getBlockState(n);
                        if (ns.is(BlockTags.LOGS) || ns.getBlock() instanceof LeavesBlock || ns.getBlock() instanceof CocoaBlock
                                || ns.getBlock() instanceof VineBlock || ns.getBlock() instanceof MangrovePropaguleBlock) queue.add(n);
                    }
                }
            }
        }
        if (leaves == 0) return;
        parts.sort((a, c) -> Integer.compare(c.getY(), a.getY()));
        felling.addAll(parts);
        fellBases.clear();
        fellBases.addAll(bases);
        fellDrops.clear();
    }

    private void chop(ServerLevel sl) {
        if (felling.isEmpty()) return;
        for (int n = 0; n < CHOP_PER_TICK && !felling.isEmpty(); n++) {
            BlockPos p = felling.poll();
            BlockState st = sl.getBlockState(p);
            if (!(st.is(BlockTags.LOGS) || st.getBlock() instanceof LeavesBlock || st.getBlock() instanceof CocoaBlock
                    || st.getBlock() instanceof VineBlock || st.getBlock() instanceof MangrovePropaguleBlock)) continue;
            fellDrops.addAll(Block.getDrops(st, sl, p, null));
            sl.levelEvent(2001, p, Block.getId(st));
            sl.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
        if (!felling.isEmpty()) return;
        for (BlockPos base : fellBases) replant(sl, base, fellDrops);
        harvested += count(fellDrops);
        for (ItemStack d : fellDrops) add(d);
        fellBases.clear();
        fellDrops.clear();
    }

    private void replant(ServerLevel sl, BlockPos base, List<ItemStack> drops) {
        for (ItemStack d : drops) {
            if (d.isEmpty() || !d.is(ItemTags.SAPLINGS) || !(d.getItem() instanceof BlockItem bi)) continue;
            BlockState s = bi.getBlock().defaultBlockState();
            if (!s.canSurvive(sl, base)) continue;
            sl.setBlock(base, s, 3);
            d.shrink(1);
            return;
        }
        for (int i = 0; i < seeds.getSlots(); i++) {
            ItemStack st = seeds.getStackInSlot(i);
            if (st.isEmpty() || !st.is(ItemTags.SAPLINGS) || !(st.getItem() instanceof BlockItem bi)) continue;
            BlockState s = bi.getBlock().defaultBlockState();
            if (!s.canSurvive(sl, base)) continue;
            sl.setBlock(base, s, 3);
            seeds.extractItem(i, 1, false);
            return;
        }
    }

    private static int count(List<ItemStack> list) {
        int n = 0;
        for (ItemStack s : list) n += s.getCount();
        return n;
    }

    private void add(ItemStack st) {
        if (st.isEmpty()) return;
        ItemStack left = ItemHandlerHelper.insertItemStacked(out, st.copy(), false);
        if (!left.isEmpty()) pending.add(left);
    }

    private void flush() {
        while (!pending.isEmpty()) {
            ItemStack left = ItemHandlerHelper.insertItemStacked(out, pending.get(0), false);
            if (!left.isEmpty()) {
                pending.set(0, left);
                return;
            }
            pending.remove(0);
        }
    }

    public List<ItemStack> contents() {
        List<ItemStack> list = new ArrayList<>();
        for (ItemStackHandler h : new ItemStackHandler[] {seeds, fert, out, mods}) {
            for (int i = 0; i < h.getSlots(); i++) {
                if (!h.getStackInSlot(i).isEmpty()) list.add(h.getStackInSlot(i).copy());
                h.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        list.addAll(pending);
        pending.clear();
        return list;
    }

    public void save(CompoundTag root, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("seeds", seeds.serializeNBT(registries));
        tag.put("fert", fert.serializeNBT(registries));
        tag.put("out", out.serializeNBT(registries));
        tag.put("mods", mods.serializeNBT(registries));
        tag.putBoolean("auto", auto);
        tag.putInt("fertTicks", fertTicks);
        tag.putLong("harvested", harvested);
        ListTag list = new ListTag();
        for (ItemStack st : pending) if (!st.isEmpty()) list.add(st.save(registries));
        tag.put("pending", list);
        tag.putLongArray("lights", lights.stream().mapToLong(BlockPos::asLong).toArray());
        root.put("greenhouse", tag);
    }

    public void load(CompoundTag root, HolderLookup.Provider registries) {
        CompoundTag tag = root.getCompound("greenhouse");
        if (tag.contains("seeds")) seeds.deserializeNBT(registries, tag.getCompound("seeds"));
        if (tag.contains("fert")) fert.deserializeNBT(registries, tag.getCompound("fert"));
        if (tag.contains("out")) out.deserializeNBT(registries, tag.getCompound("out"));
        if (tag.contains("mods")) mods.deserializeNBT(registries, tag.getCompound("mods"));
        auto = tag.getBoolean("auto");
        fertTicks = tag.getInt("fertTicks");
        harvested = tag.getLong("harvested");
        pending.clear();
        for (Tag t : tag.getList("pending", Tag.TAG_COMPOUND)) ItemStack.parse(registries, t).ifPresent(pending::add);
        lights.clear();
        for (long l : tag.getLongArray("lights")) lights.add(BlockPos.of(l));
    }
}
