package com.sqc.nuclearsq.accelerator;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AcceleratorRegistry {
    private AcceleratorRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NuclearSQ.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NuclearSQ.MODID);

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 30.0f).sound(SoundType.METAL)
                .pushReaction(PushReaction.BLOCK).noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false);
    }

    public static final DeferredBlock<AcceleratorHiddenBlock> FRAME = BLOCKS.register("accelerator_frame_sqc", () -> new AcceleratorHiddenBlock(props(), false));
    public static final DeferredBlock<AcceleratorHiddenBlock> PANEL = BLOCKS.register("accelerator_panel_sqc", () -> new AcceleratorHiddenBlock(props(), true));
    public static final DeferredBlock<AcceleratorSegmentBlock> SEGMENT = BLOCKS.register("accelerator_segment_sqc", () -> new AcceleratorSegmentBlock(props()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AcceleratorSegmentBlockEntity>> SEGMENT_BE = BLOCK_ENTITIES.register("accelerator_segment",
            () -> BlockEntityType.Builder.of(AcceleratorSegmentBlockEntity::new, SEGMENT.get()).build(null));

    public static boolean isPart(Block b) {
        return b == FRAME.get() || b == PANEL.get() || b == SEGMENT.get();
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
