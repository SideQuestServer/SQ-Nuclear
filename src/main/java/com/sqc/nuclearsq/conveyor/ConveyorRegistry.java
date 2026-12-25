package com.sqc.nuclearsq.conveyor;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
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

public final class ConveyorRegistry {
    private ConveyorRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NuclearSQ.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion();
    }

    public static final DeferredBlock<ConveyorBeltBlock> BELT = BLOCKS.register("conveyor_belt_sqc", () -> new ConveyorBeltBlock(props(), 1));
    public static final DeferredItem<BlockItem> BELT_ITEM = ITEMS.register("conveyor_belt_sqc", () -> new BlockItem(BELT.get(), new Item.Properties()));
    public static final DeferredBlock<ItemLiftBlock> LIFT = BLOCKS.register("item_lift_sqc", () -> new ItemLiftBlock(props(), 1));
    public static final DeferredItem<BlockItem> LIFT_ITEM = ITEMS.register("item_lift_sqc", () -> new BlockItem(LIFT.get(), new Item.Properties()));
    public static final DeferredBlock<ConveyorBeltBlock> FAST_BELT = BLOCKS.register("fast_conveyor_belt_sqc", () -> new ConveyorBeltBlock(props(), 2));
    public static final DeferredItem<BlockItem> FAST_BELT_ITEM = ITEMS.register("fast_conveyor_belt_sqc", () -> new BlockItem(FAST_BELT.get(), new Item.Properties()));
    public static final DeferredBlock<ItemLiftBlock> FAST_LIFT = BLOCKS.register("fast_item_lift_sqc", () -> new ItemLiftBlock(props(), 2));
    public static final DeferredItem<BlockItem> FAST_LIFT_ITEM = ITEMS.register("fast_item_lift_sqc", () -> new BlockItem(FAST_LIFT.get(), new Item.Properties()));
    public static final DeferredBlock<ConveyorBeltBlock> EXPRESS_BELT = BLOCKS.register("express_conveyor_belt_sqc", () -> new ConveyorBeltBlock(props(), 4));
    public static final DeferredItem<BlockItem> EXPRESS_BELT_ITEM = ITEMS.register("express_conveyor_belt_sqc", () -> new BlockItem(EXPRESS_BELT.get(), new Item.Properties()));
    public static final DeferredBlock<ItemLiftBlock> EXPRESS_LIFT = BLOCKS.register("express_item_lift_sqc", () -> new ItemLiftBlock(props(), 4));
    public static final DeferredItem<BlockItem> EXPRESS_LIFT_ITEM = ITEMS.register("express_item_lift_sqc", () -> new BlockItem(EXPRESS_LIFT.get(), new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConveyorBlockEntity>> BE = BLOCK_ENTITIES.register(
            "conveyor", () -> BlockEntityType.Builder.of(ConveyorBlockEntity::new, BELT.get(), LIFT.get(),
                    FAST_BELT.get(), FAST_LIFT.get(), EXPRESS_BELT.get(), EXPRESS_LIFT.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
