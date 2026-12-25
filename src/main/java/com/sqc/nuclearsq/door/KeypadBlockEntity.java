package com.sqc.nuclearsq.door;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.machine.MachineAccess;
import com.sqc.nuclearsq.network.DeviceControlPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class KeypadBlockEntity extends BlockEntity implements MachineAccess.Holder {
    public static final int DATA = 6, MIN_LEN = 4, MAX_LEN = 8, MAX_FAILS = 3, MIN_SECONDS = 1, MAX_SECONDS = 120;
    public static final long BLOCK_TICKS = 20L * 30;
    public static final int FLAG_CODE = 1, FLAG_EDIT = 2, FLAG_PIN = 4, FLAG_OPEN = 8, FLAG_BLOCKED = 16, FLAG_LOGIN = 32;
    public static final int R_NONE = 0, R_OPEN = 1, R_WRONG = 2, R_BLOCKED = 3, R_NO_CODE = 4, R_SAVED = 5, R_LENGTH = 6, R_NO_PIN = 7, R_RIGHTS = 8, R_TIME = 9, R_LOGIN = 10;

    private String code = "";
    private int seconds = 5, fails;
    private long blockedUntil, openUntil;
    @Nullable
    private UUID owner;
    private final MachineAccess access = new MachineAccess();
    private final Map<UUID, Integer> results = new HashMap<>();
    private static final long LOGIN_TICKS = 20L * 120;
    private final Map<UUID, Long> logged = new HashMap<>();

    public KeypadBlockEntity(BlockPos pos, BlockState state) {
        super(DoorRegistry.KEYPAD_BE.get(), pos, state);
    }

    @Nullable
    @Override
    public UUID owner() { return owner; }
    @Override
    public MachineAccess access() { return access; }
    public boolean hasCode() { return !code.isEmpty(); }
    public int seconds() { return seconds; }

    public void claim(ServerPlayer sp) {
        if (owner != null) return;
        owner = sp.getUUID();
        setChanged();
    }

    public boolean mayEdit(ServerPlayer sp) {
        return access.can(sp, owner, MachineAccess.USE);
    }

    public boolean mayChange(ServerPlayer sp) {
        return mayEdit(sp) && (!hasCode() || logged.getOrDefault(sp.getUUID(), 0L) > now());
    }

    private int change(ServerPlayer sp) {
        return !mayEdit(sp) ? R_RIGHTS : mayChange(sp) ? R_NONE : R_LOGIN;
    }

    private long now() {
        return level == null ? 0 : level.getGameTime();
    }

    public static int encode(String digits) {
        return digits.length() * 100_000_000 + Integer.parseInt(digits);
    }

    @Nullable
    public static String decode(int v) {
        int len = v / 100_000_000, num = v % 100_000_000;
        if (len < MIN_LEN || len > MAX_LEN || num < 0) return null;
        String s = String.format("%0" + len + "d", num);
        return s.length() == len ? s : null;
    }

    public void openFor(ServerPlayer sp) {
        if (!hasCode() && !mayEdit(sp)) {
            sp.displayClientMessage(Component.translatable("message.nuclearsq.keypad.no_code"), true);
            return;
        }
        results.remove(sp.getUUID());
        logged.remove(sp.getUUID());
        DeviceMenu.open(sp, worldPosition, DeviceMenu.KEYPAD, menuData(sp), Component.translatable("block.nuclearsq.keypad_sqc"));
    }

    public void control(ServerPlayer sp, int action, int value) {
        int denied = action == DeviceControlPayload.KEYPAD_TRY ? R_NONE : change(sp);
        int r = denied != R_NONE ? denied : switch (action) {
            case DeviceControlPayload.KEYPAD_TRY -> enter(sp, decode(value));
            case DeviceControlPayload.KEYPAD_SET -> setCode(sp, decode(value));
            case DeviceControlPayload.KEYPAD_SAME -> setCode(sp, KeypadPins.get(sp.server).pin(sp.getUUID()));
            case DeviceControlPayload.KEYPAD_TIME -> setSeconds(value);
            default -> R_NONE;
        };
        if (r == R_NO_PIN && action == DeviceControlPayload.KEYPAD_SET) r = R_LENGTH;
        results.put(sp.getUUID(), r);
    }

    private int setCode(ServerPlayer sp, @Nullable String pin) {
        if (pin == null) return R_NO_PIN;
        code = pin;
        logged.clear();
        logged.put(sp.getUUID(), now() + LOGIN_TICKS);
        fails = 0;
        blockedUntil = 0;
        KeypadBlock.set(level, worldPosition, KeypadBlock.BLOCKED, false);
        KeypadPins.get(sp.server).put(sp.getUUID(), pin);
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.5f, 1.6f);
        return R_SAVED;
    }

    private int setSeconds(int v) {
        seconds = Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, v));
        setChanged();
        return R_TIME;
    }

    private int enter(ServerPlayer sp, @Nullable String tried) {
        if (!hasCode()) return R_NO_CODE;
        if (now() < blockedUntil) return R_BLOCKED;
        if (code.equals(tried)) {
            logged.put(sp.getUUID(), now() + LOGIN_TICKS);
            fails = 0;
            openUntil = now() + 20L * seconds;
            KeypadBlock.set(level, worldPosition, KeypadBlock.POWERED, true);
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6f, 1.4f);
            setChanged();
            return R_OPEN;
        }
        fails++;
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
        if (fails >= MAX_FAILS) {
            fails = 0;
            blockedUntil = now() + BLOCK_TICKS;
            KeypadBlock.set(level, worldPosition, KeypadBlock.BLOCKED, true);
            warnOwner(sp);
            setChanged();
            return R_BLOCKED;
        }
        setChanged();
        return R_WRONG;
    }

    private void warnOwner(ServerPlayer who) {
        if (owner == null || owner.equals(who.getUUID())) return;
        ServerPlayer o = who.server.getPlayerList().getPlayer(owner);
        if (o != null) o.sendSystemMessage(Component.translatable("message.nuclearsq.keypad.alarm", who.getDisplayName(),
                worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()));
    }

    public void serverTick() {
        long t = now();
        if (openUntil != 0 && t >= openUntil) {
            openUntil = 0;
            KeypadBlock.set(level, worldPosition, KeypadBlock.POWERED, false);
            setChanged();
        }
        if (blockedUntil != 0 && t >= blockedUntil) {
            blockedUntil = 0;
            KeypadBlock.set(level, worldPosition, KeypadBlock.BLOCKED, false);
            setChanged();
        }
    }

    private ContainerData menuData(ServerPlayer sp) {
        return new ContainerData() {
            @Override
            public int get(int i) {
                long t = now();
                return switch (i) {
                    case 0 -> (hasCode() ? FLAG_CODE : 0) | (mayEdit(sp) ? FLAG_EDIT : 0) | (KeypadPins.get(sp.server).pin(sp.getUUID()) != null ? FLAG_PIN : 0)
                            | (openUntil > t ? FLAG_OPEN : 0) | (blockedUntil > t ? FLAG_BLOCKED : 0) | (mayChange(sp) ? FLAG_LOGIN : 0);
                    case 1 -> seconds;
                    case 2 -> blockedUntil > t ? (int) ((blockedUntil - t + 19) / 20) : 0;
                    case 3 -> MAX_FAILS - fails;
                    case 4 -> results.getOrDefault(sp.getUUID(), R_NONE);
                    default -> openUntil > t ? (int) ((openUntil - t + 19) / 20) : 0;
                };
            }

            @Override public void set(int i, int v) { }
            @Override public int getCount() { return DATA; }
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putString("Code", code);
        tag.putInt("Seconds", seconds);
        tag.putInt("Fails", fails);
        tag.putLong("BlockedUntil", blockedUntil);
        tag.putLong("OpenUntil", openUntil);
        if (owner != null) tag.putUUID("owner", owner);
        if (!access.grants().isEmpty()) tag.put("access", access.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        code = tag.getString("Code");
        seconds = tag.contains("Seconds") ? Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, tag.getInt("Seconds"))) : 5;
        fails = tag.getInt("Fails");
        blockedUntil = tag.getLong("BlockedUntil");
        openUntil = tag.getLong("OpenUntil");
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        access.load(tag.getCompound("access"));
    }
}
