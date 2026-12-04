package com.sqc.nuclearsq.crane;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CraneBridgeBlock extends Block {
    public static final MapCodec<CraneBridgeBlock> CODEC = simpleCodec(CraneBridgeBlock::new);
    public static final int W0 = -2, W1 = 2, H = 3, GRID = (W1 - W0 + 1) * H;
    private static final double[][] GIRDER = {{0, 0.22, -0.55, 1, 1.58, 0.15}, {0, 0.22, 0.85, 1, 1.58, 1.55}, {0, 1.45, -1.65, 1, 1.55, -0.60},
            {0, 1.55, -1.66, 1, 2.5, -1.56}};
    private static final double[][] BODY = {{0.06, 0, -1.13, 0.94, 1.02, 2.13}, {0.3, 0.45, -1.35, 0.7, 0.8, -1.13}, {0.3, 0.45, 2.13, 0.7, 0.8, 2.35},
            {0.32, 0.95, -0.95, 0.68, 1.28, -0.62}, {0.38, 1.0, 0.38, 0.62, 1.22, 0.62}};
    private static final double[][] OVER = {{0, 0.38, -0.80, 0.42, 0.78, -0.30}, {0, 0.38, 1.30, 0.42, 0.78, 1.80}};
    private static final double[][][] CAB = {{}, {{0.30, 1.55, -1.55, 0.90, 2.50, -1.05}}, {{0.0, 1.55, -1.55, 0.60, 2.50, -1.05}}};
    private static final double[][] TROLLEY = {{-0.85, 1.62, -0.48, 1.85, 2.0, 1.48}, {-0.47, 2.0, 0.0, 1.47, 2.85, 1.0}, {1.47, 2.0, 0.10, 1.75, 2.62, 0.90},
            {-0.70, 2.0, 1.0, 0.05, 2.40, 1.40}, {0.85, 2.0, 1.0, 1.40, 2.48, 1.40}};
    private static final int KINDS = 108;
    private static final int[] PART_OF = new int[KINDS * GRID];
    private static final List<Integer> PART_CELL = new ArrayList<>();
    private static final List<VoxelShape[]> PART_SHAPE = new ArrayList<>();

    static {
        Arrays.fill(PART_OF, -1);
        boolean[] used = new boolean[KINDS];
        for (int s = CraneEndBlockEntity.MIN_SPAN; s <= CraneEndBlockEntity.MAX_SPAN; s++)
            for (int t = 1; t < s; t++) for (int k = 0; k <= s; k++) used[kind(s, t, k)] = true;
        for (int code = 0; code < KINDS; code++) {
            if (!used[code]) continue;
            List<double[]> boxes = boxes(code);
            for (int g = 0; g < GRID; g++) {
                if (code / 36 > 0 && g == -W0) continue;
                int wc = W0 + g % (W1 - W0 + 1), yc = g / (W1 - W0 + 1);
                VoxelShape x = Shapes.empty(), z = Shapes.empty();
                for (double[] b : boxes) {
                    double u0 = Math.max(b[0], 0), u1 = Math.min(b[3], 1);
                    double y0 = Math.max(b[1] - yc, 0), y1 = Math.min(b[4] - yc, 1);
                    double w0 = Math.max(b[2] - wc, 0), w1 = Math.min(b[5] - wc, 1);
                    if (u1 <= u0 || y1 <= y0 || w1 <= w0) continue;
                    x = Shapes.or(x, Shapes.box(u0, y0, w0, u1, y1, w1));
                    z = Shapes.or(z, Shapes.box(1 - w1, y0, u0, 1 - w0, y1, u1));
                }
                if (x.isEmpty()) continue;
                PART_OF[code * GRID + g] = PART_SHAPE.size();
                PART_CELL.add(g);
                PART_SHAPE.add(new VoxelShape[] {x.optimize(), z.optimize()});
            }
        }
    }

    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PART_SHAPE.size() - 1);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    private static int kind(int s, int t, int k) {
        int body = k == 0 ? 1 : k == s ? 2 : 0;
        int over = k == 1 ? 1 : k == s - 1 ? 2 : 0;
        int cab = s >= 4 && (k == 1 || k == 2) ? k : 0;
        int d = k - t;
        return body * 36 + over * 12 + cab * 4 + (Math.abs(d) <= 1 ? d + 2 : 0);
    }

    private static double[] mirror(double[] b) {
        return new double[] {1 - b[3], b[1], b[2], 1 - b[0], b[4], b[5]};
    }

    private static List<double[]> boxes(int code) {
        int body = code / 36, over = code / 12 % 3, cab = code / 4 % 3, troll = code % 4;
        List<double[]> out = new ArrayList<>();
        if (body == 0) out.addAll(List.of(GIRDER));
        for (double[] b : BODY) if (body > 0) out.add(body == 1 ? b : mirror(b));
        for (double[] b : OVER) if (over > 0) out.add(over == 1 ? b : mirror(b));
        out.addAll(List.of(CAB[cab]));
        if (troll > 0) for (double[] b : TROLLEY) out.add(new double[] {b[0] - (troll - 2), b[1], b[2], b[3] - (troll - 2), b[4], b[5]});
        return out;
    }

    @Nullable
    public static BlockState state(int s, int t, int k, int g, Direction.Axis axis) {
        int part = PART_OF[kind(s, t, k) * GRID + g];
        return part < 0 ? null : CraneRegistry.BRIDGE.get().defaultBlockState().setValue(PART, part).setValue(AXIS, axis);
    }

    public static int cellW(int g) {
        return W0 + g % (W1 - W0 + 1);
    }

    public static int cellY(int g) {
        return g / (W1 - W0 + 1);
    }

    public CraneBridgeBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(AXIS, Direction.Axis.X));
    }

    public static Direction wDir(Direction.Axis spanAxis) {
        return spanAxis == Direction.Axis.X ? Direction.SOUTH : Direction.WEST;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, AXIS);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return PART_SHAPE.get(state.getValue(PART))[state.getValue(AXIS) == Direction.Axis.X ? 0 : 1];
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int g = PART_CELL.get(state.getValue(PART));
        Direction.Axis axis = state.getValue(AXIS);
        BlockPos row = pos.relative(wDir(axis), -cellW(g)).below(cellY(g));
        for (Direction d : new Direction[] {Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE),
                Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE)}) {
            for (int k = 1; k <= CraneEndBlockEntity.MAX_SPAN; k++) {
                BlockState s = level.getBlockState(row.relative(d, k));
                if (s.getBlock() instanceof CraneEndBlock && s.getValue(CraneEndBlock.FORMED)) return;
            }
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }
}
