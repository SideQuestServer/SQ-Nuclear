package com.sqc.nuclearsq.games;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class GamesArena {
    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "games"));
    public static final int SWORD = 0, BOW = 1, SPLEEF = 2, MODES = 3;
    public static final String[] IDS = {"sword", "bow", "spleef"}, TABS = {"pvp", "bow", "spleef"}, HOW = {"how", "how_bow", "how_spleef"};
    public static final int FLOOR = 64, HALF = 15, WALL = 6, CLEAR = 24, SPACING = 100;

    private GamesArena() {}

    public static int ox(int mode) {
        return mode * SPACING;
    }

    public static Games.Spot spot(int mode, int side) {
        return side == 0 ? new Games.Spot(ox(mode) + 0.5, FLOOR + 1, -10.5, 0f, 0f) : new Games.Spot(ox(mode) + 0.5, FLOOR + 1, 11.5, 180f, 0f);
    }

    public static AABB box(int mode) {
        int w = HALF + 1;
        return new AABB(ox(mode) - w, FLOOR - 40, -w, ox(mode) + w + 1, FLOOR + WALL + 4, w + 1);
    }

    public static boolean inside(int mode, BlockPos p) {
        return Math.abs(p.getX() - ox(mode)) <= HALF && Math.abs(p.getZ()) <= HALF && p.getY() >= FLOOR - 1 && p.getY() <= FLOOR + WALL;
    }

    private static BlockState s(Block b) {
        return b.defaultBlockState();
    }

    public static void build(ServerLevel l, int mode) {
        int o = ox(mode);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int cx = (o - CLEAR) >> 4; cx <= (o + CLEAR) >> 4; cx++) for (int cz = -2; cz <= 1; cz++) l.getChunk(cx, cz);
        for (int x = -CLEAR; x <= CLEAR; x++)
            for (int z = -CLEAR; z <= CLEAR; z++)
                for (int y = FLOOR - 2; y <= FLOOR + WALL + 4; y++) l.setBlock(p.set(o + x, y, z), s(Blocks.AIR), 2);
        int w = HALF + 1;
        for (int x = -w; x <= w; x++) {
            for (int z = -w; z <= w; z++) {
                int ax = Math.abs(x), az = Math.abs(z);
                boolean edge = ax == w || az == w;
                if (mode != SPLEEF || edge) l.setBlock(p.set(o + x, FLOOR - 1, z), s(Blocks.STONE_BRICKS), 2);
                BlockState floor = edge ? s(Blocks.STONE_BRICKS) : mode == SPLEEF ? s(Blocks.SNOW_BLOCK)
                        : ax == HALF || az == HALF ? s(Blocks.POLISHED_ANDESITE)
                        : x == 0 || z == 0 ? s(Blocks.POLISHED_DIORITE) : (ax + az) % 6 == 0 ? s(Blocks.SEA_LANTERN) : s(Blocks.SMOOTH_STONE);
                l.setBlock(p.set(o + x, FLOOR, z), floor, 2);
                if (!edge) continue;
                for (int y = 1; y <= WALL; y++) {
                    BlockState wall = y == WALL ? s(Blocks.CHISELED_STONE_BRICKS) : (ax == w && az == w) ? s(Blocks.POLISHED_ANDESITE) : s(Blocks.STONE_BRICKS);
                    l.setBlock(p.set(o + x, FLOOR + y, z), wall, 2);
                }
                for (int y = WALL + 1; y <= WALL + 3; y++) l.setBlock(p.set(o + x, FLOOR + y, z), s(Blocks.BARRIER), 2);
            }
        }
        if (mode == BOW) cover(l, p, o);
        if (mode != SPLEEF) {
            pad(l, p, spot(mode, 0), s(Blocks.RED_CONCRETE));
            pad(l, p, spot(mode, 1), s(Blocks.BLUE_CONCRETE));
        }
    }

    private static void cover(ServerLevel l, BlockPos.MutableBlockPos p, int o) {
        int[][] walls = {{-6, -4, 3}, {6, -4, 3}, {-6, 4, 3}, {6, 4, 3}, {0, 0, 2}, {-11, 0, 2}, {11, 0, 2}};
        for (int[] c : walls) {
            for (int d = -1; d <= 1; d++) {
                for (int y = 1; y <= c[2]; y++) {
                    BlockPos at = c[1] == 0 ? p.set(o + c[0], FLOOR + y, d * 2) : p.set(o + c[0] + d, FLOOR + y, c[1]);
                    l.setBlock(at, s(y == c[2] ? Blocks.STONE_BRICK_SLAB : Blocks.MOSSY_STONE_BRICKS), 2);
                }
            }
        }
    }

    private static void pad(ServerLevel l, BlockPos.MutableBlockPos p, Games.Spot s, BlockState color) {
        int cx = (int) Math.floor(s.x()), cz = (int) Math.floor(s.z());
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) l.setBlock(p.set(cx + x, FLOOR, cz + z), x == 0 && z == 0 ? s(Blocks.GOLD_BLOCK) : color, 2);
    }

    public static void refill(ServerLevel l, int mode) {
        if (mode != SPLEEF || !l.dimension().equals(DIM)) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int o = ox(mode);
        for (int x = -HALF; x <= HALF; x++)
            for (int z = -HALF; z <= HALF; z++)
                if (l.getBlockState(p.set(o + x, FLOOR, z)).isAir()) l.setBlock(p, s(Blocks.SNOW_BLOCK), 2);
    }

    public static void clean(ServerLevel l, int mode) {
        if (!l.dimension().equals(DIM)) return;
        for (AbstractArrow a : l.getEntitiesOfClass(AbstractArrow.class, box(mode))) a.discard();
        for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box(mode))) e.discard();
    }
}
