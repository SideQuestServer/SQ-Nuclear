package com.sqc.nuclearsq.tool;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class BuildingTemplate {
    public final List<BlockState> palette;
    public final int sx, sy, sz;
    private final int[] cells;

    public BuildingTemplate(List<BlockState> palette, int sx, int sy, int sz, int[] cells) {
        this.palette = palette;
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.cells = cells;
    }

    public int index(int x, int y, int z) {
        return cells[(y * sz + z) * sx + x];
    }

    public int[][] sparse() {
        int n = count();
        int[] at = new int[n], idx = new int[n];
        for (int i = 0, k = 0; i < cells.length; i++) {
            if (cells[i] < 0) continue;
            at[k] = i;
            idx[k++] = cells[i];
        }
        return new int[][] {at, idx};
    }

    public int count() {
        int n = 0;
        for (int c : cells) if (c >= 0) n++;
        return n;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag pal = new ListTag();
        for (BlockState s : palette) pal.add(NbtUtils.writeBlockState(s));
        tag.put("palette", pal);
        tag.putIntArray("size", new int[] {sx, sy, sz});
        tag.putIntArray("cells", cells);
        return tag;
    }

    public static BuildingTemplate load(CompoundTag tag, HolderGetter<Block> blocks) {
        List<BlockState> pal = new ArrayList<>();
        for (Tag t : tag.getList("palette", Tag.TAG_COMPOUND)) pal.add(NbtUtils.readBlockState(blocks, (CompoundTag) t));
        int[] size = tag.getIntArray("size");
        int[] cells = tag.getIntArray("cells");
        if (size.length != 3 || cells.length != size[0] * size[1] * size[2]) return null;
        for (int i = 0; i < cells.length; i++) if (cells[i] >= pal.size()) cells[i] = -1;
        return new BuildingTemplate(List.copyOf(pal), size[0], size[1], size[2], cells);
    }
}
