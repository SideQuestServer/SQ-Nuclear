package com.sqc.nuclearsq.economy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class Jobs {
    public static final int MAX_PER_PLAYER = 10, MAX_TOTAL = 300;
    public static final long MAX_QTY = 64L * 36, LIFE = 7 * EconomyData.DAY;

    public static final class Job {
        public final int id;
        public final UUID owner;
        public final String good;
        public final long qty, reward, created;

        Job(int id, UUID owner, String good, long qty, long reward, long created) {
            this.id = id;
            this.owner = owner;
            this.good = good;
            this.qty = qty;
            this.reward = reward;
            this.created = created;
        }
    }

    private final EconomyData d;
    private final Map<Integer, Job> open = new LinkedHashMap<>();
    private int next = 1;

    Jobs(EconomyData d) {
        this.d = d;
    }

    public List<Job> list() {
        return new ArrayList<>(open.values());
    }

    public long escrowTotal() {
        long sum = 0;
        for (Job j : open.values()) sum += j.reward;
        return sum;
    }

    private static void credit(EconomyData.Account a, long amount) {
        long room = EconomyData.MAX_AMOUNT - a.balance;
        long toBalance = Math.max(0, Math.min(room, amount));
        a.balance += toBalance;
        a.proceeds = Math.addExact(a.proceeds, amount - toBalance);
    }

    public static Item item(String good) {
        Item it = Exchange.itemOf(good);
        return it == Items.AIR || !Exchange.tradable(new ItemStack(it)) ? Items.AIR : it;
    }

    public Job create(UUID owner, String good, long qty, long reward, long now) {
        Item it = item(good);
        if (it == Items.AIR) throw new BankException("item");
        if (qty < 1 || qty > MAX_QTY) throw new BankException("qty");
        if (reward < 1 || reward > EconomyData.MAX_AMOUNT) throw new BankException("amount must be at least 1");
        EconomyData.Account a = d.account(owner);
        int mine = 0;
        for (Job j : open.values()) if (j.owner.equals(owner)) mine++;
        if (mine >= MAX_PER_PLAYER || open.size() >= MAX_TOTAL) throw new BankException("limit");
        if (a.balance < reward) throw new BankException("not enough money (balance " + a.balance + ", needed " + reward + ")");
        a.balance -= reward;
        Job j = new Job(next++, owner, BuiltInRegistries.ITEM.getKey(it).toString(), qty, reward, now);
        open.put(j.id, j);
        d.book(owner, now, "job_post", null, -reward);
        d.log(now, "job #" + j.id + " " + a.name + " wants " + qty + "x " + j.good + " for " + reward);
        d.setDirty();
        return j;
    }

    public void cancel(UUID me, int id, long now) {
        Job j = open.get(id);
        if (j == null) throw new BankException("gone");
        if (!j.owner.equals(me)) throw new BankException("not_own");
        open.remove(id);
        credit(d.account(me), j.reward);
        d.book(me, now, "job_back", null, j.reward);
        d.log(now, "job #" + id + " cancelled");
        d.setDirty();
    }

    private static boolean plain(ItemStack s, Item it) {
        return s.is(it) && s.getComponentsPatch().isEmpty();
    }

    public static long count(Inventory inv, String good) {
        Item it = item(good);
        long n = 0;
        if (it == Items.AIR) return 0;
        for (ItemStack s : inv.items) if (plain(s, it)) n += s.getCount();
        return n;
    }

    public void deliver(UUID me, Inventory inv, int id, long now) {
        Job j = open.get(id);
        if (j == null) throw new BankException("gone");
        if (j.owner.equals(me)) throw new BankException("own");
        Item it = item(j.good);
        if (it == Items.AIR) throw new BankException("item");
        if (count(inv, j.good) < j.qty) throw new BankException("items");
        EconomyData.Account worker = d.account(me), owner = d.account(j.owner);
        long left = j.qty;
        for (int i = 0; i < inv.items.size() && left > 0; i++) {
            ItemStack s = inv.items.get(i);
            if (!plain(s, it)) continue;
            int take = (int) Math.min(left, s.getCount());
            s.shrink(take);
            left -= take;
        }
        inv.setChanged();
        long rest = j.qty;
        int max = new ItemStack(it).getMaxStackSize();
        while (rest > 0) {
            int n = (int) Math.min(rest, max);
            owner.pickup.add(new ItemStack(it, n));
            rest -= n;
        }
        open.remove(id);
        credit(worker, j.reward);
        d.book(me, now, "job_reward", j.owner, j.reward);
        d.trade(me, j.reward);
        d.trade(j.owner, j.reward);
        EconomyData.notifier.note(j.owner, Component.translatable("message.nuclearsq.app_note.job", j.qty, new ItemStack(it).getHoverName(), worker.name));
        d.log(now, "job #" + id + " done by " + worker.name);
        d.setDirty();
    }

    void prune(long now) {
        for (Job j : new ArrayList<>(open.values())) {
            if (now - j.created <= LIFE) continue;
            open.remove(j.id);
            EconomyData.Account a = d.accountOrNull(j.owner);
            if (a != null) {
                credit(a, j.reward);
                d.book(j.owner, now, "job_back", null, j.reward);
            }
            d.log(now, "job #" + j.id + " expired");
            d.setDirty();
        }
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("next", next);
        ListTag list = new ListTag();
        for (Job j : open.values()) {
            CompoundTag t = new CompoundTag();
            t.putInt("id", j.id);
            t.putUUID("owner", j.owner);
            t.putString("good", j.good);
            t.putLong("qty", j.qty);
            t.putLong("reward", j.reward);
            t.putLong("cr", j.created);
            list.add(t);
        }
        tag.put("open", list);
        return tag;
    }

    void load(CompoundTag tag) {
        next = Math.max(1, tag.getInt("next"));
        for (Tag e : tag.getList("open", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Job j = new Job(t.getInt("id"), t.getUUID("owner"), t.getString("good"), t.getLong("qty"), t.getLong("reward"), t.getLong("cr"));
            open.put(j.id, j);
        }
    }
}
