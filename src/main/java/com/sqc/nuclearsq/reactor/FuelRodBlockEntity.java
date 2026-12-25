package com.sqc.nuclearsq.reactor;

import com.sqc.nuclearsq.gamedata.GameData;
import com.sqc.nuclearsq.radiation.RadiationManager;
import com.sqc.nuclearsq.radiation.RadiationValues;
import com.sqc.nuclearsq.registry.ModDataComponents;
import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FuelRodBlockEntity extends BlockEntity {
    public static final int UNIT = 14400;
    static final int OLD_UNIT = 1000;

    public static final double SV_H = RadiationValues.FRESH_ROD_SV_H;

    public static double svH(int remaining, boolean cooled) {
        int r = Mth.clamp(remaining, 0, UNIT);
        if (r <= 0 && cooled) return RadiationValues.COOLED_ROD_SV_H;
        double rest = r / (double) UNIT;
        return RadiationValues.FRESH_ROD_SV_H * rest + RadiationValues.SPENT_ROD_SV_H * (1 - rest);
    }

    private int remaining = UNIT;
    private boolean cooled;
    private boolean unloaded;
    private double cool;
    private long coolAt = -1;
    private FuelSort sort = FuelSort.URANIUM;
    private float burnAcc;
    private boolean simple;

    public FuelRodBlockEntity(BlockPos pos, BlockState state) {
        super(ReactorRegistry.FUEL_ROD_BE.get(), pos, state);
    }

    public int getRemaining() {
        return remaining;
    }

    public boolean burnOne() {
        if (remaining <= 0) return false;
        burnAcc += 1f / sort.runtime;
        while (burnAcc >= 1f && remaining > 0) {
            burnAcc -= 1f;
            remaining--;
        }
        if (remaining <= 0) burnAcc = 0f;
        setChanged();
        syncState();
        return true;
    }

    public void setRemaining(int value) {
        remaining = Mth.clamp(value, 0, UNIT);
        setChanged();
        syncState();
    }

    public boolean isCooled() {
        return cooled && remaining <= 0 && !unloaded;
    }

    public FuelSort sort() {
        return sort;
    }

    public void load(FuelSort value, boolean fromRods) {
        sort = value;
        simple = fromRods;
        remaining = UNIT;
        unloaded = false;
        cooled = false;
        burnAcc = 0f;
        setChanged();
        syncState();
    }

    public boolean isSimple() {
        return simple;
    }

    public boolean isUnloaded() {
        return unloaded;
    }

    public void setCooled(boolean value) {
        cooled = value;
        setChanged();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel sl)) return;
        if (Math.floorMod(sl.getGameTime() + worldPosition.asLong(), 20L) != 0) return;
        if (unloaded) return;
        long now = sl.getGameTime();
        boolean wet = wet(sl, worldPosition);
        if (remaining <= 0 && !cooled) {
            long dt = coolAt < 0 ? 20 : Math.max(0, now - coolAt);
            cool += dt / (double) Math.max(1, GameData.cooling().part(wet ? "rod_cool_ticks_water" : "rod_cool_ticks_air", wet ? 720000 : 1728000));
            if (cool >= 1) {
                cool = 0;
                cooled = true;
            }
            setChanged();
        }
        coolAt = now;
        if (wet && shielded(sl, worldPosition)) return;
        RadiationManager.emit(sl, worldPosition, svH(remaining, isCooled()));
    }

    static boolean wet(net.minecraft.world.level.Level lv, BlockPos p) {
        return lv.getFluidState(p).is(FluidTags.WATER);
    }

    static boolean shielded(net.minecraft.world.level.Level lv, BlockPos pos) {
        BlockPos p = pos.above();
        for (int i = 0; i < 16 && (lv.getBlockState(p).getBlock() instanceof FuelRodBlock || lv.getBlockState(p).getBlock() instanceof FuelRodHeadBlock); i++) p = p.above();
        int need = Math.max(1, GameData.cooling().part("rod_shield_water_blocks", 3));
        for (int n = 0; n < need; n++, p = p.above()) {
            if (!wet(lv, p)) return false;
        }
        return true;
    }

    public void syncState() {
        if (level == null || level.isClientSide) return;
        BlockState s = getBlockState();
        int charge = Mth.clamp((int) Math.ceil(remaining * 4.0 / UNIT), 0, 4);
        if (s.getValue(FuelRodBlock.CHARGE) != charge) {
            level.setBlock(worldPosition, s.setValue(FuelRodBlock.CHARGE, charge), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("remaining", remaining);
        tag.putInt("unit", UNIT);
        if (cooled) tag.putBoolean("cooled", true);
        if (unloaded) tag.putBoolean("unloaded", true);
        if (cool > 0) tag.putDouble("cool", cool);
        if (coolAt >= 0) tag.putLong("cool_at", coolAt);
        if (sort != FuelSort.URANIUM) tag.putString("sort", sort.id);
        if (burnAcc > 0f) tag.putFloat("burn", burnAcc);
        if (simple) tag.putBoolean("simple", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("remaining")) {
            int r = tag.getInt("remaining");
            int unit = tag.contains("unit") ? tag.getInt("unit") : OLD_UNIT;
            if (unit != UNIT && unit > 0) r = (int) ((long) r * UNIT / unit);
            remaining = Mth.clamp(r, 0, UNIT);
        }
        cooled = tag.getBoolean("cooled");
        unloaded = tag.getBoolean("unloaded");
        cool = tag.getDouble("cool");
        coolAt = tag.contains("cool_at") ? tag.getLong("cool_at") : -1;
        sort = tag.contains("sort") ? FuelSort.byId(tag.getString("sort")) : tag.getBoolean("mox") ? FuelSort.MOX : FuelSort.URANIUM;
        burnAcc = tag.getFloat("burn");
        simple = tag.getBoolean("simple");
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (remaining < UNIT) components.set(ModDataComponents.FUEL_CHARGE.get(), remaining);
        if (unloaded) components.set(ModDataComponents.FUEL_UNLOADED.get(), net.minecraft.util.Unit.INSTANCE);
        if (sort != FuelSort.URANIUM) components.set(ModDataComponents.FUEL_SORT.get(), sort.id);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Integer charge = input.get(ModDataComponents.FUEL_CHARGE.get());
        if (charge != null) remaining = Mth.clamp(charge, 0, UNIT);
        unloaded = input.get(ModDataComponents.FUEL_UNLOADED.get()) != null;
        sort = FuelRodBlockItem.sort(input.get(ModDataComponents.FUEL_SORT.get()), input.get(ModDataComponents.FUEL_MOX.get()) != null);
        if (unloaded) remaining = 0;
    }
}
