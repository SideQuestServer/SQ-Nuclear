package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.machine.DeviceMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.ContainerData;

public final class RbmkMenu {
    public static final int MAP = 22;
    public static final int START = 40, STOP = 41, AZ5 = 42, RODS = 43, AUTO = 44, TARGET = 45, MARK = 46;

    private RbmkMenu() {}

    public static void open(ServerPlayer sp, BigMachineBlockEntity be) {
        BigMachineBlockEntity hull = be.rbmkHull();
        RbmkCore.Layout l = hull == null || hull.rbmk() == null ? RbmkCore.SMALL : hull.rbmk().L;
        int kind = l == RbmkCore.LARGE ? DeviceMenu.RBMK_LARGE : l == RbmkCore.MEDIUM ? DeviceMenu.RBMK_MEDIUM : DeviceMenu.RBMK;
        DeviceMenu.open(sp, be.getBlockPos(), kind, data(be, DeviceMenu.count(kind)), Component.translatable(be.getBlockState().getBlock().getDescriptionId()));
    }

    public static int pack(RbmkCore c, int i) {
        int t = c.type(i);
        int fuel = t == RbmkCore.FUEL && c.fuel(i) > 0 ? 1 : 0;
        int heat = Mth.clamp(Math.round(c.temp(i) / 25f), 0, 63);
        int rod = Mth.clamp(Math.round(c.rod(i) * 10), 0, 10);
        return t | fuel << 3 | heat << 4 | rod << 10;
    }

    private static ContainerData data(BigMachineBlockEntity be, int count) {
        return new ContainerData() {
            @Override
            public int get(int i) {
                BigMachineBlockEntity hull = be.rbmkHull();
                RbmkCore c = hull == null ? null : hull.rbmk();
                if (c == null) return 0;
                if (i >= MAP) return i - MAP < c.N ? pack(c, i - MAP) | (hull.rbmkDesk().marked().get(i - MAP) ? 1 << 14 : 0) : 0;
                return switch (i) {
                    case 0 -> 1;
                    case 1 -> c.state();
                    case 2 -> Mth.clamp(Math.round(c.power() * 100), 0, 65535);
                    case 3 -> Math.round(c.rodAverage(RbmkCore.CONTROL) * 100);
                    case 4 -> c.rodTarget();
                    case 5 -> Math.round(c.rodAverage(RbmkCore.SCRAM) * 100);
                    case 6 -> c.auto() ? 1 : 0;
                    case 7 -> c.powerTarget();
                    case 8 -> Math.round(c.avgTemp());
                    case 9 -> Math.round(c.maxTemp());
                    case 10 -> Mth.clamp(c.steamRate(), 0, 65535);
                    case 11 -> Math.round(c.waterRatio() * 100);
                    case 12 -> Mth.clamp(Math.round(c.xenon() * 100), 0, 65535);
                    case 13 -> Math.round(c.voidFrac() * 100);
                    case 14 -> Mth.clamp(Math.round(c.reactivity() * 10000) + 32768, 0, 65535);
                    case 15 -> c.filled();
                    case 16 -> c.count(RbmkCore.BROKEN);
                    case 17 -> DeviceMenu.lo(c.feTick());
                    case 18 -> DeviceMenu.hi(c.feTick());
                    case 19 -> c.started() ? 1 : 0;
                    case 20 -> c.fueled();
                    case 21 -> c.count(RbmkCore.FUEL);
                    default -> 0;
                };
            }

            @Override
            public void set(int i, int v) {
            }

            @Override
            public int getCount() {
                return count;
            }
        };
    }

    public static void command(ServerPlayer sp, BigMachineBlockEntity be, int action, int value) {
        BigMachineBlockEntity hull = be.rbmkHull();
        RbmkCore c = hull == null ? null : hull.rbmk();
        if (c == null) return;
        if (!hull.access().can(sp, hull.owner(), com.sqc.nuclearsq.machine.MachineAccess.USE)) {
            sp.displayClientMessage(Component.translatable("message.nuclearsq.access.denied"), true);
            return;
        }
        switch (action) {
            case START -> {
                Component err = c.start();
                if (err != null) sp.displayClientMessage(err, true);
            }
            case STOP -> c.stop();
            case AZ5 -> c.scram();
            case RODS -> c.setRodTarget(value);
            case AUTO -> c.setAuto(value == 1);
            case TARGET -> c.setPowerTarget(value);
            case MARK -> {
                if (value >= 0 && value / 2 < c.N) hull.rbmkDesk().mark(c, c.L, value / 2, value % 2 == 1);
            }
            default -> { }
        }
        hull.setChanged();
    }
}
