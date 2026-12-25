package com.sqc.nuclearsq.economy;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class EconomyRegistry {
    private EconomyRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);

    private static BlockBehaviour.Properties device() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.0f, 6.0f).sound(SoundType.METAL);
    }

    public static final DeferredBlock<BankServerBlock> SERVER = BLOCKS.register("bank_server_sqc", () -> new BankServerBlock(device()));
    public static final DeferredBlock<LegacyBankTerminal> LEGACY_TERMINAL = BLOCKS.register("bank_terminal_sqc",
            () -> new LegacyBankTerminal(device().noOcclusion().noCollission().noLootTable()));
    public static final DeferredBlock<LegacyBankTerminal> LEGACY_TERMINAL_PANEL = BLOCKS.register("bank_terminal_panel_sqc",
            () -> new LegacyBankTerminal(device().noOcclusion().noCollission().noLootTable()));
    public static final DeferredBlock<BankModemBlock> MODEM = BLOCKS.register("bank_modem_sqc", () -> new BankModemBlock(device().noOcclusion()));
    static {
        ITEMS.registerSimpleBlockItem("bank_server_sqc", SERVER);
        ITEMS.registerSimpleBlockItem("bank_modem_sqc", MODEM);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BankServerBlockEntity>> SERVER_BE =
            BLOCK_ENTITIES.register("bank_server", () -> BlockEntityType.Builder.of(BankServerBlockEntity::new, SERVER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BankModemBlockEntity>> MODEM_BE =
            BLOCK_ENTITIES.register("bank_modem", () -> BlockEntityType.Builder.of(BankModemBlockEntity::new, MODEM.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LegacyBankTerminal.Entity>> LEGACY_TERMINAL_BE =
            BLOCK_ENTITIES.register("bank_terminal", () -> BlockEntityType.Builder.of(LegacyBankTerminal.Entity::new, LEGACY_TERMINAL.get(), LEGACY_TERMINAL_PANEL.get()).build(null));

    public static final DeferredItem<Item> COIN = ITEMS.registerSimpleItem("coin_sqc");
    public static final DeferredItem<Item> COIN_ROLL = ITEMS.registerSimpleItem("coin_roll_sqc");
    public static final DeferredItem<Item> COIN_BAR = ITEMS.registerSimpleItem("coin_bar_sqc");

    public static void register(IEventBus modBus) {
        ITEMS.addAlias(id("bank_terminal_sqc"), id("app_monitor_block_sqc"));
        ITEMS.addAlias(id("bank_terminal_panel_sqc"), id("login_monitor_sqc"));
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        LegacyBankTerminal.listen();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, path);
    }
}
