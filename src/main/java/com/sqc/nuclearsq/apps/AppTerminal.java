package com.sqc.nuclearsq.apps;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.economy.ActionConfirm;
import com.sqc.nuclearsq.economy.BankException;
import com.sqc.nuclearsq.economy.BankNet;
import com.sqc.nuclearsq.economy.Coins;
import com.sqc.nuclearsq.economy.EconomyData;
import com.sqc.nuclearsq.economy.Exchange;
import com.sqc.nuclearsq.economy.Throttle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class AppTerminal {
    public static final int SLOTS = 36;
    public static final String CONFIRM_MESSAGE = "confirmation required: right-click the app monitor within 20 seconds, then repeat the call";

    private static final Map<UUID, ServerPlayer> TEST_PLAYERS = new ConcurrentHashMap<>();
    private static final Map<UUID, ActionConfirm> CONFIRM = new ConcurrentHashMap<>();
    private static final Map<GlobalPos, Throttle> TICKER = new ConcurrentHashMap<>();
    private static final Map<GlobalPos, UUID> USERS = new ConcurrentHashMap<>();

    private final Level level;
    private final BlockPos pos;

    private AppTerminal(Level level, BlockPos pos) {
        this.level = level;
        this.pos = pos.immutable();
    }

    @Nullable
    public static AppTerminal at(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof AppMonitorBlock ? new AppTerminal(level, pos) : null;
    }

    public static void registerTestPlayer(ServerPlayer player) {
        TEST_PLAYERS.put(player.getUUID(), player);
    }

    public static void clearTestPlayers() {
        TEST_PLAYERS.clear();
    }

    public static void clear() {
        CONFIRM.clear();
        TICKER.clear();
        TEST_PLAYERS.clear();
        USERS.clear();
    }

    private static GlobalPos screen(Level level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), AppMonitorBlock.origin(level, pos).immutable());
    }

    public static void use(ServerPlayer p, Level level, BlockPos pos) {
        USERS.put(screen(level, pos), p.getUUID());
    }

    public static boolean confirm(ServerPlayer p) {
        ActionConfirm c = CONFIRM.get(p.getUUID());
        if (c == null || !c.pending(p.level().getGameTime())) return false;
        return c.confirm(p.level().getGameTime());
    }

    public Level getLevel() {
        return level;
    }

    public BlockPos getBlockPos() {
        return pos;
    }

    private long now() {
        return level.getGameTime();
    }

    private boolean near(ServerPlayer p) {
        return p.level() == level && AppSessions.loggedIn(p) && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= LoginMonitor.REACH_SQR;
    }

    @Nullable
    public ServerPlayer currentUser() {
        if (level.getServer() == null) return null;
        UUID id = USERS.get(screen(level, pos));
        if (id == null) return null;
        ServerPlayer p = TEST_PLAYERS.get(id);
        if (p == null) p = level.getServer().getPlayerList().getPlayer(id);
        return p != null && near(p) ? p : null;
    }

    private ServerPlayer user() {
        ServerPlayer p = currentUser();
        if (p == null) throw new BankException("nobody is logged in at this app monitor (log in on the monitor, then stay within 8 blocks)");
        return p;
    }

    public ServerPlayer requireUser() {
        ServerPlayer p = user();
        if (online()) {
            EconomyData d = EconomyData.get(level.getServer());
            d.touch(p.getUUID(), p.getGameProfile().getName());
            d.throttle(p.getUUID(), now());
        }
        return p;
    }

    public void logout() {
        ServerPlayer p = currentUser();
        if (p == null) return;
        AppSessions.logout(p);
        CONFIRM.remove(p.getUUID());
    }

    public void requireConfirmation(String key, Component text) {
        ServerPlayer p = requireUser();
        switch (CONFIRM.computeIfAbsent(p.getUUID(), k -> new ActionConfirm()).check(key, now())) {
            case CONSUMED -> { }
            case NEW_PENDING -> {
                p.displayClientMessage(Component.translatable("message.nuclearsq.app_terminal.confirm", text), true);
                throw new BankException(CONFIRM_MESSAGE);
            }
            case STILL_PENDING -> throw new BankException(CONFIRM_MESSAGE);
        }
    }

    public boolean online() {
        return BankNet.online(level, pos);
    }

    public BankNet.Link link() {
        return BankNet.link(level, pos);
    }

    public EconomyData data() {
        if (!online()) throw new BankException("no connection to a terminal server (put a bank modem next to this app monitor and next to the server)");
        EconomyData d = EconomyData.get(level.getServer());
        d.prune(now());
        return d;
    }

    public EconomyData tickerData() {
        EconomyData d = data();
        TICKER.computeIfAbsent(GlobalPos.of(level.dimension(), pos), k -> new Throttle(10, 20)).hit(now());
        return d;
    }

    public List<ItemStack> items() {
        ServerPlayer p = user();
        return p.getInventory().items;
    }

    public long deposit() {
        ServerPlayer p = requireUser();
        EconomyData d = data();
        Inventory inv = p.getInventory();
        long sum = 0;
        for (ItemStack s : inv.items) sum += Coins.value(s);
        if (sum == 0) throw new BankException("no coins in your inventory");
        d.deposit(p.getUUID(), sum, now());
        for (int i = 0; i < inv.items.size(); i++) if (Coins.value(inv.items.get(i)) > 0) inv.items.set(i, ItemStack.EMPTY);
        inv.setChanged();
        return sum;
    }

    private static boolean fits(Inventory inv, List<ItemStack> stacks) {
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack s : inv.items) copy.add(s.copy());
        for (ItemStack in : stacks) {
            ItemStack rest = in.copy();
            for (int i = 0; i < copy.size() && !rest.isEmpty(); i++) {
                ItemStack cur = copy.get(i);
                if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, rest) && cur.getCount() < cur.getMaxStackSize()) {
                    int n = Math.min(rest.getCount(), cur.getMaxStackSize() - cur.getCount());
                    cur.grow(n);
                    rest.shrink(n);
                }
            }
            for (int i = 0; i < copy.size() && !rest.isEmpty(); i++) {
                if (copy.get(i).isEmpty()) {
                    int n = Math.min(rest.getCount(), rest.getMaxStackSize());
                    copy.set(i, rest.copyWithCount(n));
                    rest.shrink(n);
                }
            }
            if (!rest.isEmpty()) return false;
        }
        return true;
    }

    public void withdraw(long amount) {
        requireUser();
        throw new BankException("coins can no longer be withdrawn, money stays in the account");
    }

    public int listSlot(int slot, long price) {
        ServerPlayer p = requireUser();
        EconomyData d = data();
        if (slot < 1 || slot > SLOTS) throw new BankException("slot must be 1-" + SLOTS);
        ItemStack s = p.getInventory().items.get(slot - 1);
        if (Coins.value(s) > 0) throw new BankException("coins cannot be sold");
        int id = d.listOffer(p.getUUID(), s, price, now()).id;
        p.getInventory().items.set(slot - 1, ItemStack.EMPTY);
        p.getInventory().setChanged();
        return id;
    }

    public long exchangeDeposit() {
        ServerPlayer p = requireUser();
        EconomyData d = data();
        ItemStack hand = p.getMainHandItem();
        if (hand.isEmpty()) throw new BankException("no tradable goods in your hand (it is empty)");
        String id = BuiltInRegistries.ITEM.getKey(hand.getItem()).toString();
        if (!Exchange.isGood(id)) throw new BankException("no tradable goods in your hand (" + id + " is not a tradable good)");
        if (!hand.getComponentsPatch().isEmpty()) throw new BankException("no tradable goods in your hand (" + id + " has extra data)");
        Inventory inv = p.getInventory();
        List<Integer> slots = new ArrayList<>();
        long n = 0;
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (s.is(hand.getItem()) && s.getComponentsPatch().isEmpty()) {
                slots.add(i);
                n += s.getCount();
            }
        }
        d.exchange().depositGoods(p.getUUID(), Map.of(id, n), now());
        for (int i : slots) inv.items.set(i, ItemStack.EMPTY);
        inv.setChanged();
        return n;
    }

    public void exchangeWithdraw(String good, long qty) {
        ServerPlayer p = requireUser();
        EconomyData d = data();
        if (!Exchange.isGood(good)) throw new BankException("unknown good '" + good + "'");
        if (qty < 1 || qty > Exchange.MAX_WITHDRAW) throw new BankException("quantity must be 1-" + Exchange.MAX_WITHDRAW);
        Item item = Exchange.itemOf(good);
        List<ItemStack> stacks = new ArrayList<>();
        long left = qty;
        int max = new ItemStack(item).getMaxStackSize();
        while (left > 0) {
            int c = (int) Math.min(max, left);
            stacks.add(new ItemStack(item, c));
            left -= c;
        }
        if (!fits(p.getInventory(), stacks)) throw new BankException("not enough free space in your inventory");
        d.exchange().withdrawGoods(p.getUUID(), good, qty, now());
        for (ItemStack s : stacks) p.getInventory().add(s);
    }

    public record Claimed(long money, int moved, int waiting) {}

    public Claimed claim() {
        ServerPlayer p = requireUser();
        EconomyData d = data();
        long money = d.claimMoney(p.getUUID());
        int moved = 0;
        List<ItemStack> pickup = d.pickup(p.getUUID());
        for (Iterator<ItemStack> it = pickup.iterator(); it.hasNext(); ) {
            ItemStack s = it.next();
            int before = s.getCount();
            p.getInventory().add(s);
            moved += before - s.getCount();
            if (s.isEmpty()) it.remove();
        }
        d.setDirty();
        return new Claimed(money, moved, pickup.size());
    }
}
