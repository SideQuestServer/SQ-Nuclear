package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.assembler.AssemblyRecipe;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.ProductionTier;
import com.sqc.nuclearsq.module.ModuleBonus;
import com.sqc.nuclearsq.module.ModuleKind;
import com.sqc.nuclearsq.particle.ParticleClasses;
import com.sqc.nuclearsq.registry.HeavyAssemblyRegistry;
import com.sqc.nuclearsq.registry.SmallPartsRegistry;
import com.sqc.nuclearsq.storage.ComputeModuleItem;
import com.sqc.nuclearsq.storage.DriveItem;
import com.sqc.nuclearsq.storage.StorageValues;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class PortHeadroomTests {
    private PortHeadroomTests() {}

    private static final int HARDEST_BLOCK = 55;

    @GameTest(template = "floor", batch = "port_headroom", timeoutTicks = 20)
    public static void energyPortTakesFullUpgradeDemand(GameTestHelper h) {
        RecipeManager rm = h.getLevel().getRecipeManager();
        List<String> bad = new ArrayList<>();
        for (BigMachine m : BigMachine.values()) {
            if (m.energy == null || m.energy.maxReceive() <= 0) continue;
            long need = demand(rm, m);
            if (m.energy.maxReceive() < need) bad.add(m.id + " " + m.energy.maxReceive() + " < " + need);
        }
        if (!bad.isEmpty()) throw new GameTestAssertException("Strom-Port zu klein: " + String.join(", ", bad));
        h.succeed();
    }

    private static long demand(RecipeManager rm, BigMachine m) {
        int use = m.energy.use();
        if (m == BigMachine.QUARRY) return quarry(m);
        if (m.isGreenhouse()) return (long) use * Math.max(100, m.extra("fert_use_pct")) / 100 + (long) m.extra("module_max") * m.extra("module_fe_t");
        if (m.isServerRack() && m != BigMachine.PATTERN_RACK) return use + (long) m.extra("slots") * slotMax();
        if (m == BigMachine.COMPONENT_ASSEMBLER) {
            StorageValues.Assembler a = StorageValues.assembler();
            return (long) m.extra("fe_per_tick") * a.power(a.tempoMax()) / 100 * a.maxLanes();
        }
        if (m == BigMachine.QUANTUM_COMPUTER) return (long) m.extra("fe_per_tick") * Math.max(1, m.extra("max_lanes"));
        if (!BigCrafter.usesModules(m)) return use;
        long base = m == BigMachine.PARTICLE_ASSEMBLER ? particle(m) : recipeMax(rm, m);
        long fe = base * new ModuleBonus(ModuleKind.MAX, ModuleKind.MAX, 0).energyPct() / 100;
        if (ProductionTier.handles(m)) fe = fe * tierMax(m) / 100;
        return use + fe;
    }

    private static long recipeMax(RecipeManager rm, BigMachine m) {
        int max = Math.max(m.extra("fe_per_tick"), m.extra("fe_per_tick_reactor"));
        if (m.recipeKind() != null) {
            for (var r : rm.getAllRecipesFor(m.recipeKind().type())) max = Math.max(max, r.value().energyPerTick());
        }
        if (m == BigMachine.KILN) max = Math.max(max, BigCrafter.KILN_SMELT_FE);
        if (m == BigMachine.BLAST_FURNACE) max = Math.max(max, BigCrafter.BLAST_SMELT_FE);
        if (m == BigMachine.HEAVY_ASSEMBLER) {
            for (var r : rm.getAllRecipesFor(HeavyAssemblyRegistry.TYPE.get())) max = Math.max(max, r.value().energyPerTick());
        }
        if (m == BigMachine.REACTOR_ASSEMBLER || m == BigMachine.COMPUTE_ASSEMBLER) {
            for (var r : AssemblyRecipe.all(rm)) max = Math.max(max, r.value().energyPerTick());
        }
        for (var r : rm.getAllRecipesFor(SmallPartsRegistry.TYPE.get())) {
            if (smallMachine(r.value().result()) == m) max = Math.max(max, r.value().energyPerTick());
        }
        return max;
    }

    private static BigMachine smallMachine(ItemStack result) {
        if (result.is(BigCrafter.SOLDER_PRODUCTS)) return BigMachine.SOLDER_MACHINE;
        if (result.is(BigCrafter.CNC_PRODUCTS)) return BigMachine.CNC_MILL;
        if (result.is(BigCrafter.CLEAN_ROOM_PRODUCTS)) return BigMachine.CLEAN_ROOM;
        if (result.is(BigCrafter.MICRO_PRODUCTS)) return BigMachine.MICRO_ASSEMBLER;
        return BigMachine.SMALL_PARTS_ASSEMBLER;
    }

    private static int tierMax(BigMachine m) {
        StorageValues.Production p = StorageValues.production();
        int max = 100;
        for (int v : ProductionTier.turbo(m) ? p.turboPower() : p.normalPower()) max = Math.max(max, v);
        return max;
    }

    private static long particle(BigMachine m) {
        ParticleClasses pc = ParticleClasses.get();
        ParticleClasses.Upgrade[] ups = ParticleClasses.Upgrade.values();
        int base = Math.max(1, m.extra("fe_per_tick"));
        long max = 0;
        for (int mask = 0; mask < 1 << ups.length; mask++) {
            int[] levels = new int[ups.length];
            for (int i = 0; i < ups.length; i++) levels[i] = (mask >> i & 1) == 1 ? pc.max(ups[i]) : 0;
            for (int tier = 0; tier <= ParticleClasses.ALL; tier++) max = Math.max(max, pc.energy(base, levels, tier));
        }
        return max;
    }

    private static long quarry(BigMachine m) {
        int chips = Math.max(1, m.extra("max_chips"));
        long pct = 100L + (long) (m.extra("chip_speed_energy_pct") + m.extra("chip_output_energy_pct")) * chips;
        long idle = m.energy.use() * pct / 100;
        long block = (m.extra("fe_per_block") + (long) HARDEST_BLOCK * m.extra("fe_per_hardness")) * pct / 100;
        int ticks = Math.max(0, m.extra("ticks_per_block") - m.extra("chip_speed_ticks") * chips - 1) + 1;
        return idle + block / ticks;
    }

    private static int slotMax() {
        int max = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof DriveItem d) max = Math.max(max, d.limits().fePerTick());
            else if (item instanceof ComputeModuleItem c) max = Math.max(max, c.values().fePerTick());
        }
        return max;
    }
}
