package com.sqc.nuclearsq.machine.big;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RbmkInsertBlock extends Block implements EntityBlock {
    public static final IntegerProperty KIND = IntegerProperty.create("kind", RbmkCore.GRAPHITE, RbmkCore.SENSOR);
    public static final BooleanProperty HEAD = BooleanProperty.create("head");
    private static final VoxelShape BODY = Block.box(4.5, 0, 4.5, 11.5, 16, 11.5);
    private static final VoxelShape TOP = Shapes.or(BODY, Block.box(1.5, 14, 1.5, 14.5, 16, 14.5));

    public RbmkInsertBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(KIND, RbmkCore.FUEL).setValue(HEAD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KIND, HEAD);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(HEAD) ? TOP : BODY;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HEAD) ? new RbmkInsertBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || !state.getValue(HEAD) || type != ReactorRegistry.RBMK_INSERT_BE.get()) return null;
        return (l, p, s, be) -> ((RbmkInsertBlockEntity) be).serverTick();
    }

    public static List<BlockState> states(int kind) {
        List<BlockState> out = new ArrayList<>();
        BlockState s = ReactorRegistry.RBMK_INSERT.get().defaultBlockState().setValue(KIND, kind);
        for (int i = 0; i < RbmkInsert.CELLS; i++) out.add(s.setValue(HEAD, i == 0));
        return out;
    }

    public static CompoundTag headTag(RbmkInsert ins) {
        CompoundTag t = new CompoundTag();
        t.put("insert", ins.save());
        return t;
    }

    public static boolean column(List<BlockState> load) {
        if (load.size() != RbmkInsert.CELLS || !(load.get(0).getBlock() instanceof RbmkInsertBlock) || !load.get(0).getValue(HEAD)) return false;
        int k = load.get(0).getValue(KIND);
        for (int i = 1; i < load.size(); i++) {
            BlockState s = load.get(i);
            if (!(s.getBlock() instanceof RbmkInsertBlock) || s.getValue(HEAD) || s.getValue(KIND) != k) return false;
        }
        return true;
    }

    public static boolean column(Level level, BlockPos head) {
        BlockState h = level.getBlockState(head);
        if (!(h.getBlock() instanceof RbmkInsertBlock) || !h.getValue(HEAD)) return false;
        for (int i = 1; i < RbmkInsert.CELLS; i++) {
            BlockState s = level.getBlockState(head.below(i));
            if (!(s.getBlock() instanceof RbmkInsertBlock) || s.getValue(HEAD) || s.getValue(KIND) != h.getValue(KIND)) return false;
        }
        return true;
    }

    @Nullable
    public static RbmkInsert read(Level level, BlockPos head) {
        return level.getBlockEntity(head) instanceof RbmkInsertBlockEntity be ? be.insert() : null;
    }

    public static boolean free(Level level, BlockPos bottom) {
        for (int i = 0; i < RbmkInsert.CELLS; i++) if (!level.getBlockState(bottom.above(i)).canBeReplaced()) return false;
        return true;
    }

    public static void place(Level level, BlockPos bottom, RbmkInsert ins) {
        List<BlockState> st = states(ins.kind());
        for (int i = RbmkInsert.CELLS - 1; i >= 0; i--) level.setBlock(bottom.above(RbmkInsert.CELLS - 1 - i), st.get(i), 3);
        if (level.getBlockEntity(bottom.above(RbmkInsert.CELLS - 1)) instanceof RbmkInsertBlockEntity be) be.set(ins);
    }

    public static void remove(Level level, BlockPos head) {
        for (int i = 0; i < RbmkInsert.CELLS; i++) {
            BlockPos p = head.below(i);
            if (level.getBlockState(p).getBlock() instanceof RbmkInsertBlock) {
                level.removeBlockEntity(p);
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    @Nullable
    private static BlockPos headOf(Level level, BlockPos pos) {
        for (int i = 0; i < RbmkInsert.CELLS; i++) {
            BlockState s = level.getBlockState(pos.above(i));
            if (!(s.getBlock() instanceof RbmkInsertBlock)) return null;
            if (s.getValue(HEAD)) return pos.above(i);
        }
        return null;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            BlockPos head = headOf(level, pos);
            if (head != null) {
                RbmkInsert ins = read(level, head);
                if (ins != null && !player.getAbilities().instabuild) Block.popResource(level, pos, ins.item());
                for (int i = 0; i < RbmkInsert.CELLS; i++) {
                    BlockPos p = head.below(i);
                    if (!p.equals(pos) && level.getBlockState(p).getBlock() instanceof RbmkInsertBlock) {
                        level.removeBlockEntity(p);
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(RbmkCore.item(state.getValue(KIND)));
    }
}
