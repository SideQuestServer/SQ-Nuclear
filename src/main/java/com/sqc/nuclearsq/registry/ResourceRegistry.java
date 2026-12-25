package com.sqc.nuclearsq.registry;

import com.sqc.nuclearsq.NuclearSQ;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.Registries;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ResourceRegistry {
    private ResourceRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, NuclearSQ.MODID);
    public static final DeferredHolder<Feature<?>, OreDepositFeature> ORE_DEPOSIT = FEATURES.register("ore_deposit", OreDepositFeature::new);

    private record Ore(String name, String drop, boolean gem) {}

    private static final List<Ore> ORES = List.of(
            new Ore("uranium", "raw_uranium_sqc", false),
            new Ore("lead", "raw_lead_sqc", false),
            new Ore("tin", "raw_tin_sqc", false),
            new Ore("osmium", "raw_osmium_sqc", false),
            new Ore("fluorite", "fluorite_gem_sqc", true),
            new Ore("zircon", "zircon_sqc", true),
            new Ore("borax", "borax_sqc", true),
            new Ore("chromite", "raw_chromite_sqc", false),
            new Ore("bauxite", "raw_bauxite_sqc", false),
            new Ore("rutile", "rutile_sqc", true),
            new Ore("nickel", "raw_nickel_sqc", false),
            new Ore("thorium", "raw_thorium_sqc", false),
            new Ore("salt", "salt_sqc", true),
            new Ore("tungsten", "raw_tungsten_sqc", false),
            new Ore("cobalt", "raw_cobalt_sqc", false),
            new Ore("manganese", "raw_manganese_sqc", false),
            new Ore("silver", "raw_silver_sqc", false));

    public static final Map<String, List<String>> ORE_PROVIDERS = Map.ofEntries(
            Map.entry("uranium", List.of("mekanism", "immersiveengineering", "createnuclear")),
            Map.entry("lead", List.of("mekanism", "thermal", "thermal_foundation", "immersiveengineering")),
            Map.entry("tin", List.of("mekanism", "thermal", "thermal_foundation")),
            Map.entry("osmium", List.of("mekanism")),
            Map.entry("fluorite", List.of("mekanism")),
            Map.entry("zircon", List.of()),
            Map.entry("borax", List.of()),
            Map.entry("chromite", List.of()),
            Map.entry("bauxite", List.of("immersiveengineering")),
            Map.entry("sulfur", List.of()),
            Map.entry("rutile", List.of()),
            Map.entry("nickel", List.of("thermal", "thermal_foundation", "immersiveengineering")),
            Map.entry("thorium", List.of()),
            Map.entry("salt", List.of()),
            Map.entry("tungsten", List.of("modern_industrialization")),
            Map.entry("cobalt", List.of()),
            Map.entry("manganese", List.of()),
            Map.entry("silver", List.of("immersiveengineering", "occultism", "oreganized", "thermal", "thermal_foundation")));

    private static final List<String> POOR = List.of("uranium", "lead", "tin", "osmium", "fluorite", "zircon", "borax", "lithium", "chromite", "bauxite", "rutile", "nickel", "thorium", "iron", "copper", "gold", "salt", "tungsten", "cobalt", "manganese", "silver");
    private static final List<String> NUGGETS = List.of("lead", "tin", "osmium", "lithium", "copper");

    private static final String NETHER_SULFUR = "nether_sulfur_ore_sqc";

    private static final List<String> ITEM_IDS = List.of(
            "lead_ingot_sqc", "tin_ingot_sqc", "osmium_ingot_sqc", "steel_ingot_sqc", "bronze_ingot_sqc",
            "chromite_dust_sqc", "ferrochrome_sqc", "stainless_steel_ingot_sqc", "stainless_steel_sheet_sqc",
            "bauxite_dust_sqc", "alumina_sqc", "aluminum_ingot_sqc", "aluminum_sheet_sqc",
            "rutile_dust_sqc", "fluorotitanate_sqc", "titanium_sponge_sqc", "titanium_ingot_sqc", "titanium_sheet_sqc",
            "nickel_dust_sqc", "nickel_ingot_sqc", "chromium_ingot_sqc",
            "inconel_ingot_sqc", "inconel_sheet_sqc", "titanium_alloy_ingot_sqc", "titanium_alloy_sheet_sqc", "boron_steel_ingot_sqc", "boron_steel_sheet_sqc",
            "tungsten_dust_sqc", "tungsten_ingot_sqc", "tungsten_sheet_sqc",
            "cobalt_dust_sqc", "cobalt_ingot_sqc", "cobalt_sheet_sqc",
            "manganese_dust_sqc", "manganese_ingot_sqc", "manganese_sheet_sqc",
            "silver_dust_sqc", "silver_ingot_sqc", "silver_sheet_sqc",
            "lead_dust_sqc", "tin_dust_sqc", "osmium_dust_sqc", "sulfur_dust_sqc",
            "basic_circuit_sqc", "elite_circuit_sqc", "ultimate_circuit_sqc",
            "hdpe_sheet_sqc", "pvc_sqc", "enriched_carbon_sqc", "refined_obsidian_ingot_sqc", "refined_glowstone_ingot_sqc", "etched_obsidian_sqc",
            "cement_clinker_sqc", "cement_sqc", "tailings_sqc", "heavy_mineral_sand_sqc", "granite_dust_sqc", "sawdust_sqc", "wood_briquette_sqc");

    public static final Map<String, DeferredBlock<Block>> ORE_BLOCKS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<BlockItem>> ORE_ITEMS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> ITEM_MAP = new LinkedHashMap<>();

    static {
        for (Ore o : ORES) {
            for (boolean deep : new boolean[] {false, true}) {
                String id = (deep ? "deepslate_" : "") + o.name + "_ore_sqc";
                DeferredBlock<Block> b = BLOCKS.register(id, () -> ore(o.gem, deep));
                ORE_BLOCKS.put(id, b);
                ORE_ITEMS.put(id, ITEMS.registerSimpleBlockItem(id, b));
            }
            ITEM_MAP.put(o.drop, ITEMS.registerSimpleItem(o.drop));
        }
        DeferredBlock<Block> ns = BLOCKS.register(NETHER_SULFUR, () -> new DropExperienceBlock(UniformInt.of(1, 3), BlockBehaviour.Properties.of()
                .mapColor(MapColor.NETHER).strength(3.0f, 3.0f).sound(SoundType.NETHER_ORE).requiresCorrectToolForDrops()));
        ORE_BLOCKS.put(NETHER_SULFUR, ns);
        ORE_ITEMS.put(NETHER_SULFUR, ITEMS.registerSimpleBlockItem(NETHER_SULFUR, ns));
        for (String id : ITEM_IDS) ITEM_MAP.put(id, ITEMS.registerSimpleItem(id));
        for (String n : POOR) {
            for (boolean deep : new boolean[] {false, true}) {
                String id = (deep ? "deepslate_" : "") + "poor_" + n + "_ore_sqc";
                DeferredBlock<Block> b = BLOCKS.register(id, () -> ore(false, deep));
                ORE_BLOCKS.put(id, b);
                ORE_ITEMS.put(id, ITEMS.registerSimpleBlockItem(id, b));
            }
        }
        for (String n : NUGGETS) ITEM_MAP.put(n + "_nugget_sqc", ITEMS.registerSimpleItem(n + "_nugget_sqc"));
    }

    private static Block ore(boolean gem, boolean deep) {
        BlockBehaviour.Properties p = BlockBehaviour.Properties.of()
                .mapColor(deep ? MapColor.DEEPSLATE : MapColor.STONE)
                .strength(deep ? 4.5f : 3.0f, 3.0f)
                .sound(deep ? SoundType.DEEPSLATE : SoundType.STONE)
                .requiresCorrectToolForDrops();
        return new DropExperienceBlock(gem ? UniformInt.of(2, 5) : ConstantInt.of(0), p);
    }

    public static boolean fromWorld(String id) {
        return ORE_ITEMS.containsKey(id) || ORES.stream().anyMatch(o -> o.drop.equals(id));
    }

    public static boolean replacedByMekanism(String id) {
        return MEKANISM_REPLACED.contains(id) && net.neoforged.fml.ModList.get().isLoaded("mekanism");
    }

    private static final java.util.Set<String> MEKANISM_REPLACED = java.util.Set.of(
            "lead_dust_sqc", "tin_dust_sqc", "osmium_dust_sqc", "sulfur_dust_sqc");

    public static List<ItemLike> tabItems() {
        List<ItemLike> out = new ArrayList<>();
        ORE_ITEMS.values().forEach(d -> out.add(d.get()));
        ITEM_MAP.values().forEach(d -> out.add(d.get()));
        return out;
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        FEATURES.register(modBus);
    }
}
