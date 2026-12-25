package com.sqc.nuclearsq.lift;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.machine.DeviceMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.level.BlockEvent;

public class LiftDriveBlockEntity extends BlockEntity {
    public static final int BUFFER = 1_000_000, MAX_IN = 20_000, FE_PER_BLOCK = 4, MAX_STOPS = 16, MIN_SPEED = 1, MAX_SPEED = 20, SPEED = 4;
    public static final int DATA = 7 + 3 * MAX_STOPS, SPEED_CODE = 1000;
    static final Map<UUID, LiftDriveBlockEntity> LOADED = new HashMap<>();
    static final Set<UUID> MOVING = new HashSet<>();
    private static final Comparator<BlockPos> ORDER = Comparator.comparingInt((BlockPos p) -> p.getY()).thenComparingInt(p -> p.getX()).thenComparingInt(p -> p.getZ());

    @Nullable
    private UUID id;
    @Nullable
    private UUID owner;
    private final List<BlockPos> stops = new ArrayList<>();
    @Nullable
    private BlockPos here;
    private int speed = SPEED;
    private String problem = "";

    private final class Buffer extends EnergyStorage {
        Buffer() {
            super(BUFFER, MAX_IN, 0);
        }

        void set(int v) {
            energy = Math.max(0, Math.min(BUFFER, v));
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int r = super.receiveEnergy(amount, simulate);
            if (r > 0 && !simulate) setChanged();
            return r;
        }
    }

    private final Buffer energy = new Buffer();

    public LiftDriveBlockEntity(BlockPos pos, BlockState state) {
        super(LiftRegistry.DRIVE_BE.get(), pos, state);
    }

    @Nullable
    public UUID id() {
        if (id == null) register();
        return id;
    }

    public IEnergyStorage energy() {
        return energy;
    }

    public int stored() {
        return energy.getEnergyStored();
    }

    public List<BlockPos> stops() {
        return stops;
    }

    public int speed() {
        return speed;
    }

    public String problem() {
        return problem;
    }

    public List<BlockPos> chain() {
        List<BlockPos> rest = new ArrayList<>(stops);
        rest.add(worldPosition);
        rest.sort(ORDER);
        List<BlockPos> out = new ArrayList<>(rest.size());
        BlockPos cur = rest.remove(0);
        out.add(cur);
        while (!rest.isEmpty()) {
            int best = 0;
            for (int i = 1; i < rest.size(); i++) if (rest.get(i).distSqr(cur) < rest.get(best).distSqr(cur)) best = i;
            cur = rest.remove(best);
            out.add(cur);
        }
        return out;
    }

    private void order() {
        List<BlockPos> c = chain();
        c.remove(worldPosition);
        stops.clear();
        stops.addAll(c);
    }

    @Nullable
    public static LiftDriveBlockEntity find(UUID id) {
        LiftDriveBlockEntity be = LOADED.get(id);
        return be != null && !be.isRemoved() && be.level != null ? be : null;
    }

    public static boolean moving(UUID id) {
        return MOVING.contains(id);
    }

    void register() {
        if (level == null || level.isClientSide) return;
        if (id == null) {
            id = UUID.randomUUID();
            setChanged();
        }
        LOADED.values().removeIf(v -> v == this);
        LOADED.put(id, this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        register();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (id != null && LOADED.get(id) == this) LOADED.remove(id);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (id != null && LOADED.get(id) == this) LOADED.remove(id);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public Component addStop(BlockPos pos) {
        int i = stops.indexOf(pos);
        if (i >= 0) return Component.translatable("message.nuclearsq.lift.linked", i + 1);
        if (stops.size() >= MAX_STOPS) return Component.translatable("message.nuclearsq.lift.full", MAX_STOPS);
        stops.add(pos.immutable());
        order();
        changed();
        return Component.translatable("message.nuclearsq.lift.linked", stops.indexOf(pos) + 1);
    }

    public void removeStop(BlockPos pos) {
        if (!stops.remove(pos)) return;
        order();
        if (pos.equals(here)) here = null;
        changed();
    }

    public int indexOf(BlockPos stop) {
        return stops.indexOf(stop);
    }

    @Nullable
    public BlockPos locate() {
        if (level == null) return null;
        if (here != null && stops.contains(here) && level.isLoaded(here) && !LiftStructure.collect(level, here).noFloor()) return here;
        for (BlockPos s : stops) {
            if (!level.isLoaded(s) || LiftStructure.collect(level, s).noFloor()) continue;
            here = s;
            setChanged();
            return s;
        }
        return null;
    }

    public boolean busy() {
        return id != null && MOVING.contains(id);
    }

    public int at() {
        if (busy()) return -1;
        BlockPos p = locate();
        return p == null ? -1 : stops.indexOf(p);
    }

    @Nullable
    public Component next(int dir) {
        if (stops.isEmpty()) return Component.translatable("message.nuclearsq.lift.no_stops");
        if (busy()) return Component.translatable("message.nuclearsq.lift.moving");
        int a = at();
        return go(a < 0 ? 0 : Math.floorMod(a + dir, stops.size()));
    }

    public void setSpeed(int v) {
        speed = Math.max(MIN_SPEED, Math.min(MAX_SPEED, v));
        changed();
    }

    public static long cost(int parts, double len) {
        return (long) Math.ceil(parts * FE_PER_BLOCK * len / LiftPlatformEntity.SPEED);
    }

    @Nullable
    public Component go(int index) {
        if (!(level instanceof ServerLevel sl) || id() == null) return null;
        if (busy()) return Component.translatable("message.nuclearsq.lift.moving");
        if (index < 0 || index >= stops.size()) return Component.translatable("message.nuclearsq.lift.no_stop");
        BlockPos target = stops.get(index);
        if (level.isLoaded(target) && !(level.getBlockState(target).getBlock() instanceof LiftStopBlock)) {
            removeStop(target);
            return Component.translatable("message.nuclearsq.lift.no_stop");
        }
        BlockPos start = locate();
        if (start == null) return fail("blocked", Component.translatable("message.nuclearsq.lift.no_floor"));
        if (start.equals(target)) {
            problem = "";
            setChanged();
            return Component.translatable("message.nuclearsq.lift.here", index + 1);
        }
        LiftStructure st = LiftStructure.collect(sl, start);
        if (st.error() != null) return fail("blocked", st.error());
        List<BlockPos> chain = chain();
        int a = chain.indexOf(start), b = chain.indexOf(target);
        List<BlockPos> route = new ArrayList<>();
        for (int i = a; ; i += a < b ? 1 : -1) {
            route.add(chain.get(i).subtract(start));
            if (i == b) break;
        }
        double len = LiftPlatformEntity.length(route);
        long cost = cost(st.parts().size(), len);
        if (cost > energy.getEnergyStored()) return fail("power", Component.translatable("message.nuclearsq.lift.no_power", cost));
        BlockPos hit = st.blocker(sl, route, new java.util.HashSet<>(chain));
        if (hit != null) return fail("blocked", Component.translatable("message.nuclearsq.lift.blocked", hit.getX(), hit.getY(), hit.getZ()));
        BlockPos locked = protectedAt(sl, st.parts(), target.subtract(start));
        if (locked != null) return fail("blocked", Component.translatable(owner == null ? "message.nuclearsq.lift.protected_owner" : "message.nuclearsq.lift.protected", locked.getX(), locked.getY(), locked.getZ()));
        energy.set((int) (energy.getEnergyStored() - cost));
        here = target;
        problem = "";
        setChanged();
        LiftPlatformEntity.launch(sl, start, id, st, route, speed / 20.0);
        return Component.translatable("message.nuclearsq.lift.started", index + 1);
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        setChanged();
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    private static boolean probing;

    public static boolean probing() {
        return probing;
    }

    @Nullable
    private BlockPos protectedAt(ServerLevel sl, List<BlockPos> parts, BlockPos shift) {
        boolean was = probing;
        probing = true;
        try {
            return probe(sl, parts, shift);
        } finally {
            probing = was;
        }
    }

    @Nullable
    private BlockPos probe(ServerLevel sl, List<BlockPos> parts, BlockPos shift) {
        FakePlayer fp = owner == null ? FakePlayerFactory.getMinecraft(sl) : FakePlayerFactory.get(sl, new GameProfile(owner, "[NSQ Lift]"));
        for (BlockPos p : parts) {
            BlockEvent.BreakEvent ev = new BlockEvent.BreakEvent(sl, p, sl.getBlockState(p), fp);
            NeoForge.EVENT_BUS.post(ev);
            if (ev.isCanceled()) return p;
        }
        for (BlockPos p : parts) {
            BlockPos q = p.offset(shift);
            BlockEvent.EntityPlaceEvent ev = new BlockEvent.EntityPlaceEvent(BlockSnapshot.create(sl.dimension(), sl, q), sl.getBlockState(q.below()), fp);
            NeoForge.EVENT_BUS.post(ev);
            if (ev.isCanceled()) return q;
        }
        return null;
    }

    @Nullable
    public Component control(int value) {
        if (value >= SPEED_CODE) {
            setSpeed(value - SPEED_CODE);
            return Component.translatable("message.nuclearsq.lift.speed", speed);
        }
        return go(value);
    }

    private Component fail(String p, Component msg) {
        problem = p;
        setChanged();
        return msg;
    }

    public boolean usableBy(Player p) {
        if (p.distanceToSqr(worldPosition.getCenter()) <= 64) return true;
        if (here != null && p.distanceToSqr(here.getCenter()) <= 24 * 24) return true;
        for (BlockPos s : stops) if (p.distanceToSqr(s.getCenter()) <= 64) return true;
        return busy() && !p.level().getEntitiesOfClass(LiftPlatformEntity.class, p.getBoundingBox().inflate(24), e -> id.equals(e.drive())).isEmpty();
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int i) {
                int e = stored();
                if (i == 0) return e & 0xFFFF;
                if (i == 1) return e >>> 16;
                if (i == 2) return stops.size();
                if (i == 3) return speed;
                if (i == 4) return switch (problem) {
                    case "power" -> 1;
                    case "blocked" -> 2;
                    default -> 0;
                };
                if (i == 5) return at() + 1;
                if (i == 6) return busy() ? 1 : 0;
                int k = (i - 7) / 3, a = (i - 7) % 3;
                if (k >= stops.size()) return 0;
                BlockPos d = stops.get(k).subtract(worldPosition);
                return (a == 0 ? d.getX() : a == 1 ? d.getY() : d.getZ()) & 0xFFFF;
            }

            @Override public void set(int i, int v) { }
            @Override public int getCount() { return DATA; }
        };
    }

    public void openTerminal(ServerPlayer sp) {
        locate();
        DeviceMenu.open(sp, worldPosition, DeviceMenu.LIFT, menuData(), Component.translatable("gui.nuclearsq.lift.title"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag t = new CompoundTag();
        t.putLongArray("Stops", stops.stream().mapToLong(BlockPos::asLong).toArray());
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider reg) {
        readStops(pkt.getTag());
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider reg) {
        readStops(tag);
    }

    private void readStops(CompoundTag tag) {
        stops.clear();
        for (long l : tag.getLongArray("Stops")) stops.add(BlockPos.of(l));
        order();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if (id != null) tag.putUUID("Id", id);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("Speed", speed);
        tag.putString("Problem", problem);
        if (here != null) tag.putLong("Here", here.asLong());
        tag.putLongArray("Stops", stops.stream().mapToLong(BlockPos::asLong).toArray());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        id = tag.hasUUID("Id") ? tag.getUUID("Id") : null;
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        energy.set(tag.getInt("Energy"));
        speed = tag.contains("Speed") ? Math.max(MIN_SPEED, Math.min(MAX_SPEED, tag.getInt("Speed"))) : SPEED;
        problem = tag.getString("Problem");
        here = tag.contains("Here") ? BlockPos.of(tag.getLong("Here")) : null;
        readStops(tag);
    }
}
