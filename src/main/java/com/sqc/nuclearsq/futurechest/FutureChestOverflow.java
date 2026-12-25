package com.sqc.nuclearsq.futurechest;

import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.KitMarks;
import com.sqc.nuclearsq.kit.MachineKits;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class FutureChestOverflow {
    private FutureChestOverflow() {}

    private static final int RANGE = 3, STEP = 40;

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount % STEP == 7 && p.isAlive() && !p.isSpectator()) check(p);
    }

    public static void check(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!(st.getItem() instanceof FutureChestItem)) continue;
            ItemContainerContents in = st.getOrDefault(FutureChestRegistry.CONTENTS.get(), ItemContainerContents.EMPTY);
            if (in.getSlots() <= FutureChestBlockEntity.BASE_SIZE) continue;
            NonNullList<ItemStack> up = NonNullList.withSize(FutureChestBlockEntity.UPGRADE_SLOTS, ItemStack.EMPTY);
            st.getOrDefault(FutureChestRegistry.UPGRADES.get(), ItemContainerContents.EMPTY).copyInto(up);
            NonNullList<ItemStack> items = NonNullList.withSize(Math.max(FutureChestBlockEntity.MAX_SIZE, in.getSlots()), ItemStack.EMPTY);
            in.copyInto(items);
            if (!unpack(p, items, FutureChestBlockEntity.capacity(up.get(FutureChestBlockEntity.SLOT_CAPACITY)))) continue;
            st.set(FutureChestRegistry.CONTENTS.get(), ItemContainerContents.fromItems(items));
            inv.setChanged();
        }
    }

    public static boolean unpack(ServerPlayer p, List<ItemStack> items, int capacity) {
        boolean changed = false;
        int free = 0, boxes = 0, slot = 0;
        ChestBlockEntity box = null;
        for (int i = capacity; i < items.size(); i++) {
            ItemStack s = items.get(i);
            if (s.isEmpty()) continue;
            while (free < capacity && !items.get(free).isEmpty()) free++;
            if (free < capacity) {
                items.set(free, s);
            } else {
                if (box == null || slot >= box.getContainerSize()) {
                    box = place(p);
                    if (box == null) break;
                    boxes++;
                    slot = 0;
                }
                box.setItem(slot++, s);
            }
            items.set(i, ItemStack.EMPTY);
            changed = true;
        }
        if (boxes > 0) p.sendSystemMessage(Component.translatable("message.nuclearsq.future_chest.overflow", boxes));
        return changed;
    }

    @Nullable
    private static ChestBlockEntity place(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockState chest = Blocks.CHEST.defaultBlockState();
        for (BlockPos pos : BlockPos.withinManhattan(p.blockPosition(), RANGE, RANGE, RANGE)) {
            if (!level.isLoaded(pos) || !level.isInWorldBounds(pos) || !level.mayInteract(p, pos)) continue;
            if (!level.getBlockState(pos).isAir() || !MachineKits.free(level, pos) || KitMarks.marked(level, pos) || !level.getFluidState(pos).isEmpty()) continue;
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            if (level.getBlockState(pos.above()).isRedstoneConductor(level, pos.above())) continue;
            if (!level.isUnobstructed(chest, pos, CollisionContext.empty())) continue;
            BlockPos at = pos.immutable();
            net.neoforged.neoforge.common.util.BlockSnapshot snap = net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, at);
            if (!level.setBlock(at, chest, Block.UPDATE_ALL)) continue;
            if (net.neoforged.neoforge.event.EventHooks.onBlockPlace(p, snap, Direction.UP)) {
                level.setBlock(at, snap.getState(), Block.UPDATE_ALL);
                continue;
            }
            if (level.getBlockEntity(at) instanceof ChestBlockEntity be) return be;
        }
        return null;
    }
}
