package com.sqc.nuclearsq.compat.sable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataGroups;
import com.sqc.nuclearsq.door.DoorPanelBlock;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachineControllerBlock;
import com.sqc.nuclearsq.portal.PortalBlock;
import com.sqc.nuclearsq.spent.LargeCastorBlock;
import com.sqc.nuclearsq.spent.LargeCastorBlockEntity;
import com.sqc.nuclearsq.transport.GridNode;
import com.sqc.nuclearsq.transport.GridNodeBlockEntity;
import com.sqc.nuclearsq.transport.GridRegistry;
import com.sqc.nuclearsq.turbine.TurbineControllerBlock;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

public final class SableMove {
    private SableMove() {}

    private static final Set<String> KEYS = Set.of("source", "pos", "camera", "selected", "controller", "src", "dst", "dsts", "Links", "Panels",
            "Airlock", "Door0", "Door1", "Stops", "Here", "hottest");

    private static final Long2LongOpenHashMap MOVED = new Long2LongOpenHashMap();
    private static final Map<BlockPos, CompoundTag> CASTORS = new HashMap<>();
    private static Rotation turn = Rotation.NONE;

    public static void begin(ServerLevel level, Iterable<BlockPos> blocks, UnaryOperator<BlockPos> to, Rotation rotation) {
        clear();
        for (BlockPos p : blocks) takeDown(level, p);
        turn = rotation;
        for (BlockPos p : blocks) MOVED.put(p.asLong(), to.apply(p).asLong());
        for (BlockPos p : blocks) {
            BlockState s = level.getBlockState(p);
            if (level.getBlockEntity(p) instanceof GridNodeBlockEntity n) cut(level, n);
            if (rotation != Rotation.NONE && s.getBlock() instanceof LargeCastorBlock && level.getBlockEntity(p) instanceof LargeCastorBlockEntity be) {
                CASTORS.put(to.apply(p), be.saveWithFullMetadata(level.registryAccess()));
            }
        }
        DataGroups.move(level, MOVED);
    }

    private static void takeDown(ServerLevel level, BlockPos p) {
        MachineKits.Placement kit = MachineKits.owner(level, p);
        Block b = level.getBlockState(p).getBlock();
        if (kit != null) MachineKits.dismantle(level, kit, true);
        else if (b instanceof BigMachineControllerBlock || b instanceof TurbineControllerBlock || b instanceof PortalBlock) level.destroyBlock(p, true);
    }

    public static void end(ServerLevel level) {
        CASTORS.forEach((p, tag) -> {
            var be = LargeCastorBlock.entity(level, p, level.getBlockState(p));
            if (be != null) be.loadWithComponents(tag, level.registryAccess());
        });
        clear();
    }

    private static void clear() {
        MOVED.clear();
        CASTORS.clear();
        turn = Rotation.NONE;
    }

    private static void cut(ServerLevel level, GridNodeBlockEntity n) {
        int wires = 0;
        for (BlockPos o : List.copyOf(n.links())) {
            if (MOVED.containsKey(o.asLong())) continue;
            GridNode other = GridNode.node(level, o);
            if (other != null && other.removeLink(n.nodePos())) wires += GridNode.wireCost(n.nodePos(), o);
            n.removeLink(o);
        }
        for (; wires > 0; wires -= 64) Block.popResource(level, n.nodePos(), new ItemStack(GridRegistry.WIRE.get(), Math.min(64, wires)));
    }

    public static CompoundTag fix(CompoundTag tag) {
        if (MOVED.isEmpty() || !tag.getString("id").startsWith(NuclearSQ.MODID + ":")) return tag;
        walk(tag);
        if (turn != Rotation.NONE) turn(tag);
        return tag;
    }

    private static void walk(CompoundTag tag) {
        for (String key : List.copyOf(tag.getAllKeys())) tag.put(key, walk(tag.get(key), KEYS.contains(key)));
    }

    private static Tag walk(Tag t, boolean pos) {
        if (t instanceof CompoundTag c) walk(c);
        else if (t instanceof ListTag l) l.replaceAll(e -> walk(e, pos));
        else if (pos && t instanceof LongTag l) return LongTag.valueOf(map(l.getAsLong()));
        else if (pos && t instanceof LongArrayTag a) return new LongArrayTag(java.util.Arrays.stream(a.getAsLongArray()).map(SableMove::map).toArray());
        else if (pos && t instanceof IntArrayTag a && a.size() == 3) {
            int[] v = a.getAsIntArray();
            BlockPos p = BlockPos.of(map(BlockPos.asLong(v[0], v[1], v[2])));
            return new IntArrayTag(new int[]{p.getX(), p.getY(), p.getZ()});
        }
        return t;
    }

    private static long map(long p) {
        return MOVED.getOrDefault(p, p);
    }

    private static void turn(CompoundTag tag) {
        if (tag.contains("Modes") && tag.contains("Conn")) {
            int modes = tag.getInt("Modes"), out = 0;
            for (Direction d : Direction.values()) out |= (modes >> 2 * d.ordinal() & 3) << 2 * turn.rotate(d).ordinal();
            tag.putInt("Modes", out);
            CompoundTag f = tag.getCompound("Filters"), g = new CompoundTag();
            for (Direction d : Direction.values()) if (f.contains(d.getName())) g.put(turn.rotate(d).getName(), f.get(d.getName()));
            if (!g.isEmpty()) tag.put("Filters", g);
        }
        if (tag.contains("src")) tag.put("srcSide", side(tag.getByte("srcSide")));
        byte[] sides = tag.getByteArray("dstSides");
        for (int i = 0; i < sides.length; i++) sides[i] = side(sides[i]).getAsByte();
        if (tag.contains("Panels") && tag.contains("Turn")) {
            BlockState s = DoorPanelBlock.turned(com.sqc.nuclearsq.door.DoorRegistry.HANGAR_PANEL.get().defaultBlockState()
                    .setValue(DoorPanelBlock.AXIS, Direction.Axis.values()[tag.getInt("Axis")])
                    .setValue(DoorPanelBlock.FLIP, tag.getBoolean("Flip")).setValue(DoorPanelBlock.TURN, Direction.from2DDataValue(tag.getInt("Turn"))), turn);
            tag.putInt("Axis", s.getValue(DoorPanelBlock.AXIS).ordinal());
            tag.putBoolean("Flip", s.getValue(DoorPanelBlock.FLIP));
            tag.putInt("Turn", s.getValue(DoorPanelBlock.TURN).get2DDataValue());
        }
        for (Tag l : tag.getList("loads", Tag.TAG_COMPOUND)) ((CompoundTag) l).put("move", side(((CompoundTag) l).getByte("move")));
    }

    private static ByteTag side(byte d) {
        return ByteTag.valueOf((byte) turn.rotate(Direction.from3DDataValue(d)).get3DDataValue());
    }
}
