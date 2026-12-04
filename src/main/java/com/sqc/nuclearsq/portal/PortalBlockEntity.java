package com.sqc.nuclearsq.portal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;

public class PortalBlockEntity extends BlockEntity {
    public static final int IDLE = 0, DIALING = 1, OPEN = 2, INCOMING = 3, FAILED = 4, RINGING = 5;
    public static final int BUFFER = 8_000_000, INPUT = 400_000, DIAL_COST = 2_000_000, DIAL_COST_DIM = 6_000_000, HOLD_COST = 30_000;
    public static final int SPIN = 20, STEP = 20, KAWOOSH = 20, MAX_OPEN = 6000, FAIL_TICKS = 40, CLOSE_TICKS = 10;
    public static final int DIAL_TICKS = SPIN + STEP * (PortalNetwork.LENGTH - 1) + 10;
    public static final int BOOK_SIZE = 12, NAME_LEN = 16;
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    public record Entry(long code, String name) {}

    private static final class PortalEnergy extends EnergyStorage {
        PortalEnergy() {
            super(BUFFER, INPUT, 0);
        }

        void consume(int fe) {
            energy = Math.max(0, energy - fe);
        }

        void set(int fe) {
            energy = Mth.clamp(fe, 0, capacity);
        }
    }

    private final PortalEnergy energy = new PortalEnergy();
    private long code = -1;
    private int state = IDLE;
    private long stateStart, closeStart = -100;
    private int[] dialed = new int[PortalNetwork.LENGTH];
    @Nullable
    private GlobalPos remote;
    private boolean broken, base;
    private final List<Entry> book = new ArrayList<>();

    public PortalBlockEntity(BlockPos pos, BlockState blockState) {
        super(PortalRegistry.PORTAL_BE.get(), pos, blockState);
    }

    public EnergyStorage energyAccess() {
        return energy;
    }

    public int stored() {
        return energy.getEnergyStored();
    }

    public int state() {
        return state;
    }

    public long stateStart() {
        return stateStart;
    }

    public long closeStart() {
        return closeStart;
    }

    public int[] dialed() {
        return dialed;
    }

    public long code() {
        return code;
    }

    public List<Entry> book() {
        return book;
    }

    public boolean base() {
        return base;
    }

    void makeBase() {
        base = true;
        placed();
    }

    private void remember(long c) {
        if (book.stream().anyMatch(e -> e.code() == c)) return;
        if (book.size() >= BOOK_SIZE) book.remove(0);
        addEntry(c, "");
    }

    public Component addEntry(long target, String name) {
        if (!PortalNetwork.valid(PortalNetwork.decode(target)) || target < 0) return Component.translatable("message.nuclearsq.portal.bad_address");
        String n = name.strip();
        if (n.length() > NAME_LEN) n = n.substring(0, NAME_LEN);
        for (int i = 0; i < book.size(); i++) {
            if (book.get(i).code() == target) {
                book.set(i, new Entry(target, n));
                sync();
                return Component.translatable("message.nuclearsq.portal.saved");
            }
        }
        if (book.size() >= BOOK_SIZE) return Component.translatable("message.nuclearsq.portal.book_full", BOOK_SIZE);
        book.add(new Entry(target, n));
        sync();
        return Component.translatable("message.nuclearsq.portal.saved");
    }

    public void removeEntry(int index) {
        if (index >= 0 && index < book.size()) {
            book.remove(index);
            sync();
        }
    }

    public int[] address() {
        return code < 0 ? new int[PortalNetwork.LENGTH] : PortalNetwork.decode(code);
    }

    public Direction facing() {
        return getBlockState().getValue(PortalBlock.FACING);
    }

    public int locked(long now) {
        if (state == OPEN || state == INCOMING) return PortalNetwork.LENGTH;
        if (state != DIALING && state != RINGING) return 0;
        long t = now - stateStart;
        int n = 0;
        for (int i = 0; i < PortalNetwork.LENGTH; i++) if (t >= SPIN + (long) STEP * i) n++;
        return n;
    }

    public int comparator() {
        return switch (state) {
            case DIALING -> 5;
            case OPEN -> 15;
            case INCOMING, RINGING -> 10;
            default -> 0;
        };
    }

    public boolean formed() {
        if (level == null) return false;
        Direction f = facing();
        for (int i = 1; i < PortalBlock.CELLS.length; i++) {
            BlockState s = level.getBlockState(PortalBlock.cellPos(worldPosition, f, i));
            if (!s.is(PortalRegistry.PORTAL.get()) || s.getValue(PortalBlock.PART) != i || s.getValue(PortalBlock.FACING) != f) return false;
        }
        return true;
    }

    private GlobalPos here() {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    public void placed() {
        if (level instanceof ServerLevel sl) {
            PortalNetwork net = PortalNetwork.get(sl.getServer());
            if (code >= 0) net.remove(code, here());
            code = net.assign(here(), sl.random);
            book.clear();
            sync();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) {
            PortalNetwork net = PortalNetwork.get(sl.getServer());
            GlobalPos owner = code < 0 ? null : net.find(code);
            if (code < 0 || PortalNetwork.fixed(code) || !PortalNetwork.validCode(code) || (owner != null && !owner.equals(here()))) {
                if (code >= 0 && here().equals(owner)) net.remove(code, here());
                code = net.assign(here(), sl.random);
                setChanged();
            } else net.put(code, here());
        }
    }

    public void broken() {
        if (broken || !(level instanceof ServerLevel sl)) return;
        broken = true;
        disconnect(true);
        if (code >= 0) PortalNetwork.get(sl.getServer()).remove(code, here());
    }

    public Component statusLine() {
        String key = switch (state) {
            case DIALING -> "dialing";
            case OPEN -> "open";
            case INCOMING, RINGING -> "incoming";
            case FAILED -> "failed";
            default -> "idle";
        };
        return Component.translatable("message.nuclearsq.portal.status", Component.translatable("gui.nuclearsq.portal.state." + key),
                String.format("%,d", energy.getEnergyStored()), String.format("%,d", BUFFER));
    }

    @Nullable
    private static PortalBlockEntity at(ServerLevel any, @Nullable GlobalPos gp) {
        if (gp == null) return null;
        ServerLevel l = any.getServer().getLevel(gp.dimension());
        if (l == null) return null;
        ChunkPos cp = new ChunkPos(gp.pos());
        l.getChunkSource().addRegionTicket(TicketType.PORTAL, cp, 3, gp.pos());
        l.getChunk(cp.x, cp.z);
        return l.getBlockEntity(gp.pos()) instanceof PortalBlockEntity p ? p : null;
    }

    @Nullable
    private static GlobalPos lookup(ServerLevel sl, long tc) {
        return tc == PortalNetwork.TUNNEL ? PortalTunnel.base(sl.getServer()) : tc == PortalNetwork.METEOR ? PortalMeteor.base(sl.getServer()) : PortalNetwork.get(sl.getServer()).find(tc);
    }

    public Component dial(int[] target) {
        if (!(level instanceof ServerLevel)) return Component.empty();
        if (!formed()) return Component.translatable("message.nuclearsq.portal.not_formed");
        if (state != IDLE) return Component.translatable("message.nuclearsq.portal.busy");
        if (!PortalNetwork.valid(target)) return Component.translatable("message.nuclearsq.portal.bad_address");
        if (!base && energy.getEnergyStored() < DIAL_COST) return Component.translatable("message.nuclearsq.portal.no_power", String.format("%,d", DIAL_COST));
        dialed = target.clone();
        remote = null;
        long tc = PortalNetwork.encode(target);
        GlobalPos gp = tc == code ? null : lookup((ServerLevel) level, tc);
        PortalBlockEntity dest = gp == null ? null : at((ServerLevel) level, gp);
        setState(DIALING);
        if (dest != null && dest != this && dest.state == IDLE && dest.formed()) {
            remote = gp;
            dest.remote = here();
            dest.dialed = address();
            dest.state = RINGING;
            dest.stateStart = dest.level.getGameTime() - (level.getGameTime() - stateStart);
            dest.sync();
        }
        return Component.translatable("message.nuclearsq.portal.dialing");
    }

    public void close() {
        if (state == OPEN || state == DIALING) disconnect(false);
        else if (state == RINGING && level instanceof ServerLevel sl) {
            PortalBlockEntity src = at(sl, remote);
            if (src != null && src.state == DIALING && here().equals(src.remote)) src.disconnect(false);
            else disconnect(false);
        }
        else if (state == INCOMING && level instanceof ServerLevel sl) {
            PortalBlockEntity src = at(sl, remote);
            if (src != null && src.state == OPEN) src.disconnect(false);
            else disconnect(false);
        }
    }

    private void disconnect(boolean silent) {
        if (!(level instanceof ServerLevel sl)) return;
        GlobalPos other = remote;
        boolean wasConnected = state == OPEN || state == INCOMING;
        remote = null;
        if (wasConnected) closeStart = level.getGameTime();
        setState(IDLE);
        if (wasConnected && !silent) level.playSound(null, worldPosition.above(2), com.sqc.nuclearsq.registry.ModSounds.get("portal_close"), SoundSource.BLOCKS, 2f, 1.0f);
        if (other != null) {
            PortalBlockEntity o = at(sl, other);
            if (o != null && here().equals(o.remote) && (o.state == OPEN || o.state == INCOMING || o.state == RINGING)) {
                boolean wasOpen = o.state != RINGING;
                o.remote = null;
                if (wasOpen) o.closeStart = o.level.getGameTime();
                o.setState(IDLE);
                if (wasOpen) o.level.playSound(null, o.worldPosition.above(2), com.sqc.nuclearsq.registry.ModSounds.get("portal_close"), SoundSource.BLOCKS, 2f, 1.0f);
            }
        }
    }

    private void setState(int s) {
        state = s;
        stateStart = level == null ? 0 : level.getGameTime();
        sync();
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel sl)) return;
        long now = level.getGameTime();
        long t = now - stateStart;
        if (now % 20 == 0 && state != IDLE && !formed()) {
            disconnect(false);
            return;
        }
        switch (state) {
            case DIALING -> {
                for (int i = 0; i < PortalNetwork.LENGTH; i++) {
                    if (t == SPIN + (long) STEP * i) {
                        level.playSound(null, worldPosition.above(2), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0f, 0.6f + i * 0.05f);
                    }
                }
                if (t >= DIAL_TICKS) finishDial(sl);
            }
            case FAILED -> {
                if (t >= FAIL_TICKS) setState(IDLE);
            }
            case RINGING -> {
                for (int i = 0; i < PortalNetwork.LENGTH; i++) {
                    if (t == SPIN + (long) STEP * i) {
                        level.playSound(null, worldPosition.above(2), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0f, 0.6f + i * 0.05f);
                    }
                }
                if (now % 20 == 0 || t > DIAL_TICKS + 40) {
                    PortalBlockEntity src = at(sl, remote);
                    if (src == null || src.state != DIALING || !here().equals(src.remote) || t > DIAL_TICKS + 40) {
                        remote = null;
                        setState(IDLE);
                    }
                }
            }
            case OPEN -> {
                if (now % 100 == 0 && remote != null) {
                    ServerLevel rl = sl.getServer().getLevel(remote.dimension());
                    if (rl != null) rl.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(remote.pos()), 3, remote.pos());
                    sl.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(worldPosition), 3, worldPosition);
                }
                if ((!base && energy.getEnergyStored() < HOLD_COST) || t >= MAX_OPEN || level.hasNeighborSignal(worldPosition)) {
                    disconnect(false);
                    return;
                }
                if (!base) energy.consume(HOLD_COST);
                setChanged();
                if (t >= KAWOOSH) transport(sl, now);
            }
            case INCOMING -> {
                if (now % 20 == 0) {
                    PortalBlockEntity src = at(sl, remote);
                    if (src == null || src.state != OPEN || !here().equals(src.remote)) {
                        remote = null;
                        closeStart = now;
                        setState(IDLE);
                        return;
                    }
                }
                if (t >= KAWOOSH) transport(sl, now);
            }
            default -> {
            }
        }
    }

    private void finishDial(ServerLevel sl) {
        long target = PortalNetwork.encode(dialed);
        GlobalPos gp = target == code ? null : lookup(sl, target);
        PortalBlockEntity dest = gp == null ? null : at(sl, gp);
        int cost = base ? 0 : gp != null && !gp.dimension().equals(level.dimension()) ? DIAL_COST_DIM : DIAL_COST;
        boolean ready = dest != null && dest != this && dest.formed()
                && (dest.state == IDLE || (dest.state == RINGING && here().equals(dest.remote)));
        if (!ready || energy.getEnergyStored() < cost) {
            if (dest != null && dest.state == RINGING && here().equals(dest.remote)) {
                dest.remote = null;
                dest.setState(IDLE);
            }
            remote = null;
            setState(FAILED);
            level.playSound(null, worldPosition.above(2), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0f, 0.6f);
            return;
        }
        energy.consume(cost);
        remote = gp;
        setState(OPEN);
        dest.remote = here();
        dest.dialed = address();
        dest.setState(INCOMING);
        if (dest.base) dest.remember(code);
        level.playSound(null, worldPosition.above(2), com.sqc.nuclearsq.registry.ModSounds.get("portal_open"), SoundSource.BLOCKS, 2f, 1.0f);
        dest.level.playSound(null, dest.worldPosition.above(2), com.sqc.nuclearsq.registry.ModSounds.get("portal_open"), SoundSource.BLOCKS, 2f, 1.0f);
    }

    private Vec3 toLocal(Vec3 p) {
        Direction f = facing(), r = f.getCounterClockWise();
        double dx = p.x - (worldPosition.getX() + 0.5), dz = p.z - (worldPosition.getZ() + 0.5);
        return new Vec3(1.5 + dx * r.getStepX() + dz * r.getStepZ(), p.y - worldPosition.getY(), 0.5 + dx * f.getStepX() + dz * f.getStepZ());
    }

    private Vec3 toWorld(Vec3 l) {
        Direction f = facing(), r = f.getCounterClockWise();
        double a = l.x - 1.5, b = l.z - 0.5;
        return new Vec3(worldPosition.getX() + 0.5 + r.getStepX() * a + f.getStepX() * b, worldPosition.getY() + l.y,
                worldPosition.getZ() + 0.5 + r.getStepZ() * a + f.getStepZ() * b);
    }

    public AABB horizonBox() {
        Vec3 a = toWorld(new Vec3(0.5, 1.0, 0.0)), b = toWorld(new Vec3(2.5, 4.0, 1.0));
        return new AABB(a, b);
    }

    private Map<UUID, Double> lastSide = new HashMap<>();

    private void transport(ServerLevel sl, long now) {
        if (remote == null) return;
        Map<UUID, Double> seen = new HashMap<>();
        COOLDOWN.values().removeIf(v -> now - v > 40 || v > now);
        List<Entity> list = sl.getEntities((Entity) null, horizonBox().inflate(1.5), e -> !e.isPassenger() && !e.isVehicle() && e.isAlive() && !e.isSpectator());
        PortalBlockEntity dest = null;
        for (Entity e : list) {
            Vec3 now3 = toLocal(e.position().add(0, e.getBbHeight() / 2, 0));
            Double before = lastSide.get(e.getUUID());
            seen.put(e.getUUID(), now3.z);
            if (COOLDOWN.containsKey(e.getUUID())) continue;
            Vec3 old3 = toLocal(new Vec3(e.xo, e.yo + e.getBbHeight() / 2, e.zo));
            double oldZ = before != null ? Math.max(before, old3.z) : old3.z;
            if (now3.x < 0.5 || now3.x > 2.5 || e.getY() < worldPosition.getY() + 0.9 || e.getY() > worldPosition.getY() + 4.0) continue;
            if (!(oldZ >= 0.5 && now3.z < 0.5)) continue;
            if (dest == null) dest = at(sl, remote);
            if (dest == null) {
                disconnect(false);
                return;
            }
            send(e, now3, dest, now);
        }
        lastSide = seen;
    }

    private void send(Entity e, Vec3 local, PortalBlockEntity dest, long now) {
        ServerLevel tl = (ServerLevel) dest.level;
        Vec3 out = dest.toWorld(new Vec3(3.0 - local.x, Mth.clamp(e.getY() - worldPosition.getY(), 1.0, 3.0), 1.2));
        float turn = dest.facing().toYRot() - facing().getOpposite().toYRot();
        float yaw = Mth.wrapDegrees(e.getYRot() + turn);
        Vec3 v = e.getDeltaMovement().yRot((float) Math.toRadians(-turn));
        COOLDOWN.put(e.getUUID(), now);
        level.playSound(null, e.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.8f, 1.2f);
        if (e instanceof ServerPlayer sp) {
            sp.teleportTo(tl, out.x, out.y, out.z, yaw, sp.getXRot());
            sp.setDeltaMovement(v);
            sp.hurtMarked = true;
        } else {
            e.teleportTo(tl, out.x, out.y, out.z, Set.of(), yaw, e.getXRot());
            if (tl == level) e.setDeltaMovement(v);
        }
        tl.playSound(null, BlockPos.containing(out), SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.8f, 1.2f);
    }

    public void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putLong("code", code);
        tag.putInt("state", state);
        tag.putLong("state_start", stateStart);
        tag.putLong("close_start", closeStart);
        tag.putIntArray("dialed", dialed);
        tag.putBoolean("base", base);
        if (remote != null) {
            tag.putString("remote_dim", remote.dimension().location().toString());
            tag.putLong("remote_pos", remote.pos().asLong());
        }
        ListTag bl = new ListTag();
        for (Entry e : book) {
            CompoundTag c = new CompoundTag();
            c.putLong("code", e.code());
            c.putString("name", e.name());
            bl.add(c);
        }
        tag.put("book", bl);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        energy.set(tag.getInt("energy"));
        code = tag.contains("code") ? tag.getLong("code") : -1;
        state = Mth.clamp(tag.getInt("state"), IDLE, RINGING);
        stateStart = tag.getLong("state_start");
        closeStart = tag.contains("close_start") ? tag.getLong("close_start") : -100;
        int[] d = tag.getIntArray("dialed");
        dialed = d.length == PortalNetwork.LENGTH ? d : new int[PortalNetwork.LENGTH];
        base = tag.getBoolean("base");
        ResourceLocation dim = tag.contains("remote_dim") ? ResourceLocation.tryParse(tag.getString("remote_dim")) : null;
        remote = dim == null ? null : GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(tag.getLong("remote_pos")));
        book.clear();
        ListTag bl = tag.getList("book", Tag.TAG_COMPOUND);
        for (int i = 0; i < bl.size() && book.size() < BOOK_SIZE; i++) {
            CompoundTag c = bl.getCompound(i);
            if (PortalNetwork.valid(PortalNetwork.decode(c.getLong("code")))) book.add(new Entry(c.getLong("code"), c.getString("name")));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        return saveWithoutMetadata(reg);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
