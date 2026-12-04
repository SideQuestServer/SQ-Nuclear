package com.sqc.nuclearsq.tool;

import java.util.LinkedHashMap;
import java.util.Map;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.VeinMiner;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class PickaxeEvents {
    private PickaxeEvents() {}

    private static boolean veining;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (veining || e.isCanceled() || !(e.getPlayer() instanceof ServerPlayer sp)
                || !(e.getLevel() instanceof Level level)) {
            return;
        }
        boolean keyHeld = VeinMiner.isHeld(sp);
        ItemStack tool = sp.getMainHandItem();
        if (!(tool.getItem() instanceof SteelPickaxeItem)) return;
        BlockState state = e.getState();
        Block block = state.getBlock();
        BlockPos origin = e.getPos().immutable();
        Map<BlockPos, Block> extra = new LinkedHashMap<>();
        boolean area = keyHeld && PickaxeUpgrade.AREA.level(tool) > 0;
        if ((!keyHeld || area) && !sp.isShiftKeyDown() && PickaxeUpgrade.VEIN.level(tool) > 0
                && (state.is(Tags.Blocks.ORES) || BuiltInRegistries.BLOCK.getKey(block).getPath().contains("_ore"))) {
            for (BlockPos p : VeinMiner.collect(level, origin, block, SteelPickaxeItem.veinSize(tool))) extra.put(p, block);
        }
        if (area) {
            float hardness = state.getDestroySpeed(level, origin);
            Vec3 look = sp.getLookAngle();
            Direction.Axis axis = Direction.getNearest(look.x, look.y, look.z).getAxis();
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) continue;
                    BlockPos p = switch (axis) {
                        case X -> origin.offset(0, a, b);
                        case Y -> origin.offset(a, 0, b);
                        case Z -> origin.offset(a, b, 0);
                    };
                    BlockState s = level.getBlockState(p);
                    float h = s.getDestroySpeed(level, p);
                    if (s.isAir() || h < 0 || h > hardness || tool.getDestroySpeed(s) <= 1.0f
                            || !tool.isCorrectToolForDrops(s) || extra.containsKey(p)) {
                        continue;
                    }
                    extra.put(p, s.getBlock());
                }
            }
        }
        if (extra.isEmpty()) return;
        sp.server.tell(new TickTask(sp.server.getTickCount() + 1, () -> {
            if (sp.isRemoved() || sp.level() != level || level.getBlockState(origin).is(block)) return;
            veining = true;
            try {
                for (Map.Entry<BlockPos, Block> next : extra.entrySet()) {
                    ItemStack held = sp.getMainHandItem();
                    if (sp.isRemoved() || !(held.getItem() instanceof SteelPickaxeItem)) break;
                    if (!level.getBlockState(next.getKey()).is(next.getValue())) continue;
                    sp.gameMode.destroyBlock(next.getKey());
                }
            } finally {
                veining = false;
            }
        }));
    }

    public static boolean areaActive(ServerPlayer sp) {
        ItemStack tool = sp.getMainHandItem();
        return tool.getItem() instanceof SteelPickaxeItem && PickaxeUpgrade.AREA.level(tool) > 0;
    }

    @SubscribeEvent
    public static void onDrops(BlockDropsEvent e) {
        ItemStack tool = e.getTool();
        if (!(e.getBreaker() instanceof Player player) || !(tool.getItem() instanceof SteelPickaxeItem)
                || PickaxeUpgrade.MAGNET.level(tool) == 0) {
            return;
        }
        e.getDrops().removeIf(drop -> {
            ItemStack stack = drop.getItem();
            player.getInventory().add(stack);
            return stack.isEmpty();
        });
        if (e.getDroppedExperience() > 0) {
            player.giveExperiencePoints(e.getDroppedExperience());
            e.setDroppedExperience(0);
        }
    }
}
