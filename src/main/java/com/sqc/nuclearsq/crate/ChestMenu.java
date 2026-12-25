package com.sqc.nuclearsq.crate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.economy.BankBuyback;
import com.sqc.nuclearsq.economy.Coins;
import com.sqc.nuclearsq.economy.EconomyData;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public abstract class ChestMenu extends AbstractContainerMenu {
    public static final int BTN_TAKE = 20, BTN_STORE = 21, PANEL = 62;
    public final int capacity;
    protected final Container container;

    protected ChestMenu(MenuType<?> type, int id, Container container, int capacity) {
        super(type, id);
        checkContainerSize(container, capacity);
        this.container = container;
        this.capacity = capacity;
    }

    public abstract int width();

    public abstract int invY();

    @Override
    public boolean clickMenuButton(Player p, int id) {
        int inv = slots.size() - 36, hotbar = slots.size() - 9;
        if (id == BTN_TAKE) {
            for (int i = 0; i < capacity; i++) move(p, i, inv, slots.size());
            return true;
        }
        if (id == BTN_STORE) {
            for (int i = inv; i < hotbar; i++) move(p, i, 0, capacity);
            return true;
        }
        return false;
    }

    private void move(Player p, int from, int to, int end) {
        Slot slot = slots.get(from);
        if (!slot.hasItem() || !slot.mayPickup(p)) return;
        ItemStack stack = slot.getItem();
        if (!moveItemStackTo(stack, to, end, false)) return;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
    }

    public void sort(List<Item> names, @Nullable MinecraftServer market) {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < capacity; i++) {
            ItemStack s = container.getItem(i).copy();
            if (s.getCount() > container.getMaxStackSize(s)) return;
            for (ItemStack o : all) {
                if (s.isEmpty()) break;
                if (!ItemStack.isSameItemSameComponents(o, s)) continue;
                int n = Math.min(s.getCount(), container.getMaxStackSize(o) - o.getCount());
                if (n <= 0) continue;
                o.grow(n);
                s.shrink(n);
            }
            if (!s.isEmpty()) all.add(s);
        }
        Map<Item, Integer> rank = new HashMap<>();
        for (Item item : names) rank.putIfAbsent(item, rank.size());
        Comparator<ItemStack> order = Comparator.<ItemStack>comparingInt(s -> rank.getOrDefault(s.getItem(), Integer.MAX_VALUE))
                .thenComparing(BankBuyback::id).thenComparing(s -> s.getHoverName().getString()).thenComparing(s -> -s.getCount());
        if (market != null) {
            Map<Item, Long> price = new HashMap<>();
            ToLongFunction<ItemStack> value = value(market);
            for (ItemStack s : all) price.computeIfAbsent(s.getItem(), k -> value.applyAsLong(s));
            order = Comparator.<ItemStack>comparingLong(s -> -price.get(s.getItem())).thenComparing(order);
        }
        all.sort(order);
        for (int i = 0; i < capacity; i++) container.setItem(i, i < all.size() ? all.get(i) : ItemStack.EMPTY);
    }

    private static ToLongFunction<ItemStack> value(MinecraftServer server) {
        EconomyData d = EconomyData.get(server);
        long now = server.overworld().getGameTime();
        return s -> {
            long coins = Coins.value(s.getItem());
            if (coins > 0) return coins;
            String id = BankBuyback.id(s);
            var last = d.exchange().recent(id, 1);
            return last.isEmpty() ? d.buyback().price(id, now) : last.getFirst().price();
        };
    }
}
