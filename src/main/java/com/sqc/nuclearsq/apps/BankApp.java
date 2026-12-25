package com.sqc.nuclearsq.apps;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.sqc.nuclearsq.economy.BankBuyback;
import com.sqc.nuclearsq.economy.BankException;
import com.sqc.nuclearsq.economy.BankNet;
import com.sqc.nuclearsq.economy.Coins;
import com.sqc.nuclearsq.economy.EconomyData;
import com.sqc.nuclearsq.economy.Exchange;
import com.sqc.nuclearsq.network.PacketLimit;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class BankApp {
    private BankApp() {}

    private static final String[][] ERRORS = {
            {"not enough money", "money"}, {"no account named", "who"}, {"belongs to more than one", "who"}, {"cannot send money to yourself", "self"},
            {"cannot ask yourself", "self"}, {"cannot lend money to yourself", "self"}, {"would be too large", "too_large"},
            {"amount must be", "amount"}, {"amount too large", "amount"}, {"interest must be", "interest"}, {"term must be", "days"},
            {"has expired", "expired"}, {"too many open entries", "open_limit"}, {"too many requests", "slow"}, {"no open", "gone"},
            {"no active loan", "gone"}};

    private static final java.util.Set<String> OWN = java.util.Set.of("empty", "data", "not_bought", "limit", "no_coins", "nothing", "inventory", "no_withdraw");

    public static void handle(BankPayloads.Action a, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && PacketLimit.allow(sp, "app_bank", 6)) apply(sp, a);
        });
    }

    static String key(BankException e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        if (OWN.contains(m)) return m;
        for (String[] k : ERRORS) if (m.startsWith(k[0]) || m.contains(k[0])) return k[1];
        return "error";
    }

    public static String apply(ServerPlayer sp, BankPayloads.Action a) {
        BlockPos pos = a.pos();
        if (!LoginMonitor.inReach(sp, pos)) return "far";
        String msg = "";
        boolean ok = false;
        if (a.op() != BankPayloads.OPEN) {
            if (!BankNet.online(sp.level(), pos)) msg = "offline";
            else if (!AppSessions.use(sp)) msg = "not_in";
            else {
                try {
                    msg = act(sp, a);
                    ok = true;
                } catch (BankException e) {
                    msg = key(e);
                } catch (ArithmeticException e) {
                    msg = "amount";
                }
            }
        }
        if (ok) sp.level().playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.5f, 1.3f);
        send(sp, pos, msg, ok);
        return msg;
    }

    private static long now(ServerPlayer sp) {
        return sp.server.overworld().getGameTime();
    }

    static long coins(Inventory inv) {
        long sum = 0;
        for (int i = 0; i < inv.items.size(); i++) sum += Coins.value(inv.items.get(i));
        return sum;
    }

    private static String act(ServerPlayer sp, BankPayloads.Action a) {
        EconomyData d = EconomyData.get(sp.server);
        long now = now(sp);
        UUID me = sp.getUUID();
        d.touch(me, sp.getGameProfile().getName());
        d.throttle(me, now);
        switch (a.op()) {
            case BankPayloads.CLAIM -> {
                long money = d.claimMoney(me);
                int moved = 0;
                List<ItemStack> pickup = d.pickup(me);
                for (Iterator<ItemStack> it = pickup.iterator(); it.hasNext(); ) {
                    ItemStack s = it.next();
                    sp.getInventory().add(s);
                    if (s.isEmpty()) {
                        it.remove();
                        moved++;
                    } else break;
                }
                if (money == 0 && moved == 0) throw new BankException(pickup.isEmpty() ? "nothing" : "inventory");
                d.setDirty();
                return "claimed";
            }
            case BankPayloads.DEPOSIT -> {
                Inventory inv = sp.getInventory();
                long sum = coins(inv);
                if (sum <= 0) throw new BankException("no_coins");
                d.deposit(me, sum, now);
                for (int i = 0; i < inv.items.size(); i++) if (Coins.value(inv.items.get(i)) > 0) inv.items.set(i, ItemStack.EMPTY);
                inv.setChanged();
                return "deposited";
            }
            case BankPayloads.WITHDRAW -> throw new BankException("no_withdraw");
            case BankPayloads.TRANSFER -> {
                d.transfer(me, a.name(), a.amount(), now);
                return "sent";
            }
            case BankPayloads.REQUEST -> {
                d.requestMoney(me, a.name(), a.amount(), null, now);
                return "requested";
            }
            case BankPayloads.ANSWER_REQ -> {
                d.answerRequest(me, a.x(), a.y() == 1, now);
                return a.y() == 1 ? "paid" : "declined";
            }
            case BankPayloads.CANCEL_REQ -> {
                d.cancelRequest(me, a.x(), now);
                return "cancelled";
            }
            case BankPayloads.LOAN_OFFER -> {
                d.offerLoan(me, a.name(), a.amount(), a.x(), a.y(), now);
                return "loan_offered";
            }
            case BankPayloads.ANSWER_LOAN -> {
                d.answerLoan(me, a.x(), a.y() == 1, now);
                return a.y() == 1 ? "loan_taken" : "declined";
            }
            case BankPayloads.CANCEL_LOAN -> {
                d.cancelLoan(me, a.x(), now);
                return "cancelled";
            }
            case BankPayloads.REPAY -> {
                d.repayLoan(me, a.x(), now);
                return "repaid";
            }
            case BankPayloads.SELL -> {
                ItemStack hand = sp.getMainHandItem();
                BankBuyback.Sale s = d.buyback().sell(me, hand, now);
                hand.shrink(s.units());
                if (hand.isEmpty()) sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                return "sold";
            }
            default -> throw new BankException("error");
        }
    }

    public static void send(ServerPlayer sp, BlockPos pos, String msg, boolean ok) {
        if (sp.connection == null) return;
        EconomyData d = EconomyData.get(sp.server);
        UUID me = sp.getUUID();
        long now = now(sp);
        boolean in = AppSessions.loggedIn(sp);
        long balance = 0, proceeds = 0;
        int pickups = 0;
        List<BankPayloads.Req> reqs = new ArrayList<>();
        List<BankPayloads.Loan> loans = new ArrayList<>();
        List<BankPayloads.Line> ledger = new ArrayList<>();
        List<BankPayloads.Price> prices = new ArrayList<>();
        long left = 0, hand = 0;
        if (in) {
            EconomyData.Account acc = d.touch(me, sp.getGameProfile().getName());
            balance = acc.balance;
            proceeds = acc.proceeds;
            pickups = acc.pickup.size();
            for (EconomyData.Request r : d.requestsOf(me)) {
                if (r.status != EconomyData.Status.OPEN) continue;
                boolean incoming = r.to.equals(me);
                reqs.add(new BankPayloads.Req(r.id, d.name(incoming ? r.from : r.to), r.amount, r.note, incoming));
            }
            for (EconomyData.Loan l : d.loansOf(me)) {
                if (l.status != EconomyData.Status.OPEN && l.status != EconomyData.Status.ACTIVE) continue;
                boolean lender = l.lender.equals(me);
                boolean active = l.status == EconomyData.Status.ACTIVE;
                loans.add(new BankPayloads.Loan(l.id, d.name(lender ? l.borrower : l.lender), l.amount, active ? l.owed() : l.repay(), l.interest,
                        l.days, active ? l.due - now : 0, lender, active));
            }
            for (EconomyData.Ledger l : acc.ledger) {
                ledger.add(new BankPayloads.Line(Math.max(0, now - l.time()), l.kind(), l.other() == null ? "" : l.other(), l.delta()));
            }
            for (Map.Entry<String, Long> e : d.buyback().list(now)) {
                prices.add(new BankPayloads.Price(new ItemStack(Exchange.itemOf(e.getKey())), e.getValue()));
            }
            left = d.buyback().left(me, now);
            ItemStack h = sp.getMainHandItem();
            if (!h.isEmpty() && h.getComponentsPatch().isEmpty()) hand = d.buyback().price(BankBuyback.id(h), now);
        }
        PacketDistributor.sendToPlayer(sp, new BankPayloads.State(pos, in, BankNet.link(sp.level(), pos).ordinal(), balance, proceeds, pickups,
                coins(sp.getInventory()), reqs, loans, ledger, prices, left, hand, msg, ok));
    }
}
