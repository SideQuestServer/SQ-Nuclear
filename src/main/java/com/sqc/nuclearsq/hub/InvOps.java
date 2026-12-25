package com.sqc.nuclearsq.hub;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.ComputeNet;
import com.sqc.nuclearsq.hub.HubPayloads.Op;
import com.sqc.nuclearsq.hub.HubPayloads.State;
import com.sqc.nuclearsq.storage.ItemKey;
import com.sqc.nuclearsq.storage.StorageAccess;
import com.sqc.nuclearsq.storage.StorageNet;
import com.sqc.nuclearsq.storage.WifiLink;
import com.sqc.nuclearsq.storage.WifiTerminalItem;
import com.sqc.nuclearsq.storage.WifiValues;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class InvOps {
    private InvOps() {}

    private static final Map<UUID, ItemStack> TRASH = new HashMap<>();

    static void forget(UUID id) {
        TRASH.remove(id);
    }

    private static ItemStack terminal(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof WifiTerminalItem && WifiLink.check(p, s) == WifiLink.Status.OK) return s;
        }
        return ItemStack.EMPTY;
    }

    @Nullable
    private static StorageAccess access(ServerPlayer p, boolean pay) {
        ItemStack t = terminal(p);
        GlobalPos link = t.isEmpty() ? null : WifiTerminalItem.link(t);
        ServerLevel l = link == null ? null : p.server.getLevel(link.dimension());
        if (l == null || !ComputeNet.status(l, link.pos()).served() || WifiTerminalItem.energy(t) < WifiValues.terminal().openCost()) return null;
        if (pay) WifiTerminalItem.drain(t, WifiValues.terminal().openCost());
        return StorageNet.access(l, link.pos());
    }

    static void run(ServerPlayer p, Op op, int slot) {
        if (p.containerMenu != p.inventoryMenu || p.isSpectator()) return;
        Inventory inv = p.getInventory();
        switch (op) {
            case SORT -> sort(inv);
            case STORE_ALL, STORE_SLOT, REFILL -> {
                if (op == Op.STORE_SLOT && (slot < 0 || slot >= inv.getContainerSize() || inv.getItem(slot).isEmpty())) return;
                StorageAccess a = access(p, true);
                if (a == null) {
                    p.displayClientMessage(Component.translatable("message.nuclearsq.inv.no_storage").withStyle(ChatFormatting.RED), false);
                    return;
                }
                if (op == Op.REFILL) refill(inv, a);
                else if (op == Op.STORE_ALL) store(inv, a, 9, 36);
                else store(inv, a, slot, slot + 1);
                count(p, slot);
            }
            case TRASH -> {
                ItemStack carried = p.containerMenu.getCarried();
                if (!carried.isEmpty()) {
                    TRASH.put(p.getUUID(), carried);
                    p.containerMenu.setCarried(ItemStack.EMPTY);
                } else {
                    ItemStack back = TRASH.remove(p.getUUID());
                    if (back != null) p.containerMenu.setCarried(back);
                }
                CompoundTag c = new CompoundTag();
                ItemStack in = TRASH.get(p.getUUID());
                if (in != null) c.put("item", in.save(p.registryAccess()));
                PacketDistributor.sendToPlayer(p, new State("trash", c));
            }
            case COUNT -> count(p, slot);
            default -> {
                return;
            }
        }
        p.inventoryMenu.broadcastChanges();
    }

    private static void count(ServerPlayer p, int slot) {
        ItemStack s = slot < 0 || slot >= p.getInventory().getContainerSize() ? ItemStack.EMPTY : p.getInventory().getItem(slot);
        StorageAccess a = access(p, false);
        CompoundTag c = new CompoundTag();
        c.putInt("slot", slot);
        c.putLong("n", a == null ? -1 : s.isEmpty() ? 0 : a.count(ItemKey.of(s)));
        PacketDistributor.sendToPlayer(p, new State("count", c));
    }

    public static void store(Inventory inv, StorageAccess a, int from, int to) {
        for (int i = from; i < to; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && !(s.getItem() instanceof WifiTerminalItem)) inv.setItem(i, a.insert(s, false));
        }
    }

    public static void refill(Inventory inv, StorageAccess a) {
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || s.getCount() >= s.getMaxStackSize()) continue;
            s.grow((int) a.extract(ItemKey.of(s), s.getMaxStackSize() - s.getCount(), false));
            inv.setItem(i, s);
        }
    }

    public static void sort(Inventory inv) {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 9; i < 36; i++) {
            ItemStack s = inv.getItem(i).copy();
            for (ItemStack o : all) {
                if (s.isEmpty()) break;
                if (!ItemStack.isSameItemSameComponents(o, s)) continue;
                int n = Math.min(s.getCount(), o.getMaxStackSize() - o.getCount());
                if (n <= 0) continue;
                o.grow(n);
                s.shrink(n);
            }
            if (!s.isEmpty()) all.add(s);
        }
        all.sort(Comparator.<ItemStack>comparingInt(s -> ItemGroups.of(s).ordinal())
                .thenComparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString())
                .thenComparing(s -> -s.getCount()));
        for (int i = 9; i < 36; i++) inv.setItem(i, i - 9 < all.size() ? all.get(i - 9) : ItemStack.EMPTY);
    }
}
