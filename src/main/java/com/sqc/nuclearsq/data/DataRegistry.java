package com.sqc.nuclearsq.data;

import java.util.List;
import java.util.function.Function;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DataRegistry {
    private DataRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NuclearSQ.MODID);

    private static BlockBehaviour.Properties device() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2.0f, 6.0f).sound(SoundType.METAL)
                .noOcclusion();
    }

    private static <B extends Block> DeferredBlock<B> block(String id, Function<BlockBehaviour.Properties, B> f, BlockBehaviour.Properties p) {
        DeferredBlock<B> b = BLOCKS.register(id, () -> f.apply(p));
        ITEMS.registerSimpleBlockItem(id, b);
        return b;
    }

    public static final DeferredBlock<DataCableBlock> CABLE = block("data_cable_sqc", DataCableBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.5f).sound(SoundType.WOOL).noOcclusion().dynamicShape());
    public static final DeferredBlock<DataTerminalBlock> TERMINAL = block("data_terminal_sqc", DataTerminalBlock::new, device());
    public static final DeferredBlock<DataTerminalBlock> TERMINAL_PANEL = block("data_terminal_panel_sqc", p -> new DataTerminalBlock(p, true), device());
    public static final DeferredBlock<DataConsoleBlock> CONSOLE = block("data_console_sqc", DataConsoleBlock::new, device());
    public static final DeferredBlock<LogbookBlock> LOGBOOK = block("data_logbook_sqc", LogbookBlock::new, device());
    public static final DeferredBlock<PowerMonitorBlock> POWER = block("data_power_sqc", PowerMonitorBlock::new, device());
    public static final DeferredBlock<PowerMonitorBlock> POWER_BLOCK = block("data_power_block_sqc", p -> new PowerMonitorBlock(p, false), device());
    public static final DeferredBlock<LogbookBlock> LOGBOOK_BLOCK = BLOCKS.register("data_logbook_block_sqc", () -> new LogbookBlock(device(), false));
    public static final DeferredBlock<DataInstrumentLegacyBlock> GAUGE = block("data_gauge_sqc",
            p -> new DataInstrumentLegacyBlock(p, DataInstrumentBlock.GAUGE), device());
    public static final DeferredBlock<DataInstrumentLegacyBlock> BAR = block("data_bar_sqc",
            p -> new DataInstrumentLegacyBlock(p, DataInstrumentBlock.BAR), device());
    public static final DeferredBlock<DataInstrumentLegacyBlock> DISPLAY = block("data_display_sqc",
            p -> new DataInstrumentLegacyBlock(p, DataInstrumentBlock.DISPLAY), device());
    public static final DeferredBlock<DataInstrumentBlock> VALUE = block("data_value_sqc", p -> new DataInstrumentBlock(p, false), device());
    public static final DeferredBlock<DataInstrumentBlock> VALUE_PANEL = block("data_value_panel_sqc", p -> new DataInstrumentBlock(p, true), device());
    public static final DeferredBlock<DataMultiBlock> MULTI = block("data_multi_sqc", DataMultiBlock::new, device());
    public static final DeferredBlock<DataControlBlock> BUTTON = block("data_button_sqc",
            p -> new DataSwitchBlock(p, DataControlBlock.BUTTON), device());
    public static final DeferredBlock<DataControlBlock> LEVER = block("data_lever_sqc",
            p -> new DataSwitchBlock(p, DataControlBlock.LEVER), device());
    public static final DeferredBlock<DataControlBlock> SLIDER = block("data_slider_sqc",
            p -> new DataControlBlock(p, DataControlBlock.SLIDER), device());
    public static final DeferredBlock<ControlWallBlock> WALL = block("control_wall_sqc", ControlWallBlock::new,
            device().lightLevel(s -> 6));
    public static final DeferredBlock<ControlWallBlock> WALL_PANEL = block("control_wall_panel_sqc", p -> new ControlWallBlock(p, true),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<AlarmBoardBlock> ALARM = block("alarm_board_sqc", p -> new AlarmBoardBlock(p, false),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<AlarmBoardBlock> ALARM_PANEL = block("alarm_board_panel_sqc", p -> new AlarmBoardBlock(p, true),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<TrendRecorderBlock> TREND = block("trend_recorder_sqc", p -> new TrendRecorderBlock(p, false),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<TrendRecorderBlock> TREND_PANEL = block("trend_recorder_panel_sqc", p -> new TrendRecorderBlock(p, true),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<CoreMapBlock> CORE_MAP = block("core_map_sqc", p -> new CoreMapBlock(p, false),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<CoreMapBlock> CORE_MAP_PANEL = block("core_map_panel_sqc", p -> new CoreMapBlock(p, true),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<RadiationMapBlock> RADIATION_MAP = block("radiation_map_sqc", p -> new RadiationMapBlock(p, false),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<RadiationMapBlock> RADIATION_MAP_PANEL = block("radiation_map_panel_sqc", p -> new RadiationMapBlock(p, true),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<FlowDiagramBlock> FLOW_DIAGRAM = block("flow_diagram_sqc", p -> new FlowDiagramBlock(p, false),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<FlowDiagramBlock> FLOW_DIAGRAM_PANEL = block("flow_diagram_panel_sqc", p -> new FlowDiagramBlock(p, true),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<TextDisplayBlock> TEXT_DISPLAY = block("text_display_sqc", p -> new TextDisplayBlock(p, false),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<TextDisplayBlock> TEXT_DISPLAY_PANEL = block("text_display_panel_sqc", p -> new TextDisplayBlock(p, true),
            device().lightLevel(s -> 6));
    public static final DeferredBlock<AreaMonitorBlock> AREA_MONITOR = block("area_monitor_sqc", AreaMonitorBlock::new,
            device().lightLevel(s -> s.getValue(AreaMonitorBlock.ALARM) ? 7 : 0));
    public static final DeferredBlock<AreaSensorBlock> AREA_SENSOR = block("area_sensor_sqc", AreaSensorBlock::new,
            device().lightLevel(s -> s.getValue(AreaMonitorBlock.ALARM) ? 7 : 0));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DataInstrumentBlockEntity>> INSTRUMENT_BE =
            BLOCK_ENTITIES.register("data_instrument", () -> BlockEntityType.Builder.of(DataInstrumentBlockEntity::new,
                    GAUGE.get(), BAR.get(), DISPLAY.get(), VALUE.get(), VALUE_PANEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DataMultiBlockEntity>> MULTI_BE =
            BLOCK_ENTITIES.register("data_multi", () -> BlockEntityType.Builder.of(DataMultiBlockEntity::new, MULTI.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LogbookBlockEntity>> LOGBOOK_BE =
            BLOCK_ENTITIES.register("data_logbook", () -> BlockEntityType.Builder.of(LogbookBlockEntity::new, LOGBOOK.get(), LOGBOOK_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerMonitorBlockEntity>> POWER_BE =
            BLOCK_ENTITIES.register("data_power", () -> BlockEntityType.Builder.of(PowerMonitorBlockEntity::new, POWER.get(), POWER_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DataControlBlockEntity>> CONTROL_BE =
            BLOCK_ENTITIES.register("data_control", () -> BlockEntityType.Builder.of(DataControlBlockEntity::new,
                    BUTTON.get(), LEVER.get(), SLIDER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ControlWallBlockEntity>> WALL_BE =
            BLOCK_ENTITIES.register("control_wall", () -> BlockEntityType.Builder.of(ControlWallBlockEntity::new, WALL.get(), WALL_PANEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AlarmBoardBlockEntity>> ALARM_BE =
            BLOCK_ENTITIES.register("alarm_board", () -> BlockEntityType.Builder.of(AlarmBoardBlockEntity::new, ALARM.get(), ALARM_PANEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrendRecorderBlockEntity>> TREND_BE =
            BLOCK_ENTITIES.register("trend_recorder", () -> BlockEntityType.Builder.of(TrendRecorderBlockEntity::new, TREND.get(), TREND_PANEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoreMapBlockEntity>> CORE_MAP_BE =
            BLOCK_ENTITIES.register("core_map", () -> BlockEntityType.Builder.of(CoreMapBlockEntity::new, CORE_MAP.get(), CORE_MAP_PANEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RadiationMapBlockEntity>> RADIATION_MAP_BE =
            BLOCK_ENTITIES.register("radiation_map", () -> BlockEntityType.Builder.of(RadiationMapBlockEntity::new, RADIATION_MAP.get(), RADIATION_MAP_PANEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlowDiagramBlockEntity>> FLOW_DIAGRAM_BE =
            BLOCK_ENTITIES.register("flow_diagram", () -> BlockEntityType.Builder.of(FlowDiagramBlockEntity::new, FLOW_DIAGRAM.get(), FLOW_DIAGRAM_PANEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TextDisplayBlockEntity>> TEXT_DISPLAY_BE =
            BLOCK_ENTITIES.register("text_display", () -> BlockEntityType.Builder.of(TextDisplayBlockEntity::new, TEXT_DISPLAY.get(), TEXT_DISPLAY_PANEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AreaMonitorBlockEntity>> AREA_MONITOR_BE =
            BLOCK_ENTITIES.register("area_monitor", () -> BlockEntityType.Builder.of(AreaMonitorBlockEntity::new, AREA_MONITOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AreaSensorBlockEntity>> AREA_SENSOR_BE =
            BLOCK_ENTITIES.register("area_sensor", () -> BlockEntityType.Builder.of(AreaSensorBlockEntity::new, AREA_SENSOR.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<DataTerminalMenu>> TERMINAL_MENU =
            MENUS.register("data_terminal", () -> IMenuTypeExtension.create(DataTerminalMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<DataConsoleMenu>> CONSOLE_MENU =
            MENUS.register("data_console", () -> IMenuTypeExtension.create(DataConsoleMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<LogbookMenu>> LOGBOOK_MENU =
            MENUS.register("data_logbook", () -> IMenuTypeExtension.create(LogbookMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<PowerMonitorMenu>> POWER_MENU =
            MENUS.register("data_power", () -> IMenuTypeExtension.create(PowerMonitorMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<DataMultiMenu>> MULTI_MENU =
            MENUS.register("data_multi", () -> IMenuTypeExtension.create(DataMultiMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<ControlWallMenu>> WALL_MENU =
            MENUS.register("control_wall", () -> IMenuTypeExtension.create(ControlWallMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<DataValueMenu>> VALUE_MENU =
            MENUS.register("data_value", () -> IMenuTypeExtension.create(DataValueMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<TrendMenu>> TREND_MENU =
            MENUS.register("trend_recorder", () -> IMenuTypeExtension.create(TrendMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<TextDisplayMenu>> TEXT_DISPLAY_MENU =
            MENUS.register("text_display", () -> IMenuTypeExtension.create(TextDisplayMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<CoreMapMenu>> CORE_MAP_MENU =
            MENUS.register("core_map", () -> IMenuTypeExtension.create(CoreMapMenu::new));

    public static List<DeferredBlock<? extends Block>> blocks() {
        return List.of(CABLE, TERMINAL, TERMINAL_PANEL, CONSOLE, POWER, POWER_BLOCK, VALUE_PANEL, VALUE, BUTTON, LEVER, SLIDER, WALL, WALL_PANEL, ALARM, ALARM_PANEL, TREND, TREND_PANEL, CORE_MAP, CORE_MAP_PANEL, RADIATION_MAP, RADIATION_MAP_PANEL, FLOW_DIAGRAM, FLOW_DIAGRAM_PANEL, TEXT_DISPLAY, TEXT_DISPLAY_PANEL, AREA_MONITOR, AREA_SENSOR);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
    }
}
