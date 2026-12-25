package com.sqc.nuclearsq.undead;

import com.sqc.nuclearsq.NuclearConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class CorpseFeature extends Feature<NoneFeatureConfiguration> {
    public CorpseFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        int chunks = NuclearConfig.value(NuclearConfig.CORPSE_CHUNKS);
        if (chunks <= 0 || r.nextInt(chunks) != 0) return false;
        BlockPos flat = null;
        boolean lean = r.nextBoolean();
        for (int i = 0; i < 48; i++) {
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ctx.origin().offset(r.nextInt(16), 0, r.nextInt(16)));
            if (!free(level, p)) continue;
            for (Direction d : Direction.Plane.HORIZONTAL.shuffledCopy(r)) {
                if (lean && i < 24 && CorpseBlock.leans(level, p, d) && free(level, p.relative(d))) return put(level, p, d, true, r);
            }
            if (flat == null && even(level, p)) flat = p;
        }
        return flat != null && put(level, flat, Direction.Plane.HORIZONTAL.getRandomDirection(r), false, r);
    }

    private static boolean free(WorldGenLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p), b = level.getBlockState(p.below());
        return (s.isAir() || s.is(BlockTags.REPLACEABLE) && s.getFluidState().isEmpty()) && b.isFaceSturdy(level, p.below(), Direction.UP) && b.getFluidState().isEmpty();
    }

    private static boolean even(WorldGenLevel level, BlockPos p) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (!free(level, p.offset(x, 0, z))) return false;
        return true;
    }

    private static boolean put(WorldGenLevel level, BlockPos p, Direction facing, boolean sitting, RandomSource r) {
        int k = r.nextInt(100);
        CorpseBlock b = (k < 60 ? UndeadRegistry.CORPSE_ZOMBIE : k < 90 ? UndeadRegistry.CORPSE_SURVIVOR : UndeadRegistry.CORPSE_SUIT).get();
        level.setBlock(p, b.defaultBlockState().setValue(CorpseBlock.FACING, facing).setValue(CorpseBlock.SITTING, sitting), 2);
        if (level.getBlockEntity(p) instanceof CorpseBlockEntity be) be.setType(b.pick(r, sitting));
        BlockPos up = p.above();
        if (level.getBlockState(up).is(BlockTags.REPLACEABLE)) level.setBlock(up, Blocks.AIR.defaultBlockState(), 2);
        return true;
    }
}
