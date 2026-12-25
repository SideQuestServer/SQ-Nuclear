package com.sqc.nuclearsq.lift;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

public class LiftPlatformEntity extends Entity implements IEntityWithComplexSpawn {
    public static final double SPEED = 0.2;
    private static final int MOVE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final EntityDataAccessor<Float> PROGRESS = SynchedEntityData.defineId(LiftPlatformEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> PLACED = SynchedEntityData.defineId(LiftPlatformEntity.class, EntityDataSerializers.BOOLEAN);

    public record Part(BlockPos rel, BlockState state, @Nullable CompoundTag be) {}

    private final List<Part> parts = new ArrayList<>();
    private BlockPos origin = BlockPos.ZERO, delta = BlockPos.ZERO;
    private final List<BlockPos> path = new ArrayList<>();
    private double length, progress, speed = SPEED;
    @Nullable
    private UUID drive;
    private boolean done;
    private static final Set<LiftPlatformEntity> MOVING = java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private int linger;
    private int minX, minZ, maxX, maxZ, minY, maxY;

    public LiftPlatformEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static double length(List<BlockPos> path) {
        double l = 0;
        for (int i = 1; i < path.size(); i++) l += Math.sqrt(path.get(i).distSqr(path.get(i - 1)));
        return l;
    }

    private void path(List<BlockPos> p) {
        path.clear();
        path.addAll(p);
        if (path.isEmpty() || !path.get(0).equals(BlockPos.ZERO)) path.add(0, BlockPos.ZERO);
        delta = path.get(path.size() - 1);
        length = length(path);
    }

    @Nullable
    public UUID drive() {
        return drive;
    }

    public List<Part> parts() {
        return parts;
    }

    static void launch(ServerLevel level, BlockPos origin, UUID drive, LiftStructure st, List<BlockPos> route, double speed) {
        LiftPlatformEntity e = new LiftPlatformEntity(LiftRegistry.PLATFORM.get(), level);
        List<BlockPos> order = new ArrayList<>(st.parts());
        order.sort(Comparator.comparingInt((BlockPos p) -> p.getY()).reversed());
        for (BlockPos p : order) {
            BlockEntity be = level.getBlockEntity(p);
            CompoundTag tag = be != null ? be.saveWithFullMetadata(level.registryAccess()) : null;
            e.parts.add(new Part(p.subtract(origin), level.getBlockState(p), tag));
        }
        for (BlockPos p : order) {
            if (level.getBlockEntity(p) != null) level.removeBlockEntity(p);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), MOVE_FLAGS);
        }
        e.origin = origin.immutable();
        e.path(route);
        e.speed = speed;
        e.drive = drive;
        e.bounds();
        e.setPos(origin.getX(), origin.getY(), origin.getZ());
        LiftDriveBlockEntity.MOVING.add(drive);
        level.addFreshEntity(e);
    }

    private void bounds() {
        minX = minZ = minY = Integer.MAX_VALUE;
        maxX = maxZ = maxY = Integer.MIN_VALUE;
        for (Part p : parts) {
            minX = Math.min(minX, p.rel().getX());
            maxX = Math.max(maxX, p.rel().getX());
            minZ = Math.min(minZ, p.rel().getZ());
            maxZ = Math.max(maxZ, p.rel().getZ());
            minY = Math.min(minY, p.rel().getY());
            maxY = Math.max(maxY, p.rel().getY());
        }
        if (parts.isEmpty()) minX = minZ = maxX = maxZ = minY = maxY = 0;
    }

    private Vec3 at(double p) {
        double left = Math.max(0, p);
        for (int i = 1; i < path.size(); i++) {
            BlockPos a = path.get(i - 1), b = path.get(i);
            double l = Math.sqrt(b.distSqr(a));
            if (left <= l || i == path.size() - 1) {
                double t = l <= 0 ? 1 : Math.min(1, left / l);
                return new Vec3(origin.getX() + a.getX() + (b.getX() - a.getX()) * t, origin.getY() + a.getY() + (b.getY() - a.getY()) * t,
                        origin.getZ() + a.getZ() + (b.getZ() - a.getZ()) * t);
            }
            left -= l;
        }
        return new Vec3(origin.getX() + delta.getX(), origin.getY() + delta.getY(), origin.getZ() + delta.getZ());
    }

    @Override
    protected AABB makeBoundingBox() {
        return new AABB(getX() + minX, getY() + minY, getZ() + minZ, getX() + maxX + 1, getY() + minY + 1, getZ() + maxZ + 1);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return new AABB(getX() + minX, getY() + minY, getZ() + minZ, getX() + maxX + 1, getY() + maxY + 1, getZ() + maxZ + 1);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 192 * 192;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PROGRESS, 0f);
        builder.define(PLACED, false);
    }

    @Override
    public void tick() {
        synchronized (MOVING) {
            if (!placed() && !done && !isRemoved()) MOVING.add(this);
            else MOVING.remove(this);
        }
        if (length <= 0) {
            if (!level().isClientSide) discard();
            return;
        }
        if (!level().isClientSide && done) {
            if (++linger > 2) discard();
            return;
        }
        Vec3 old = position();
        if (level().isClientSide) {
            double synced = entityData.get(PROGRESS);
            progress = Math.min(length, progress + speed);
            if (Math.abs(progress - synced) > Math.max(0.6, speed * 3)) progress = synced;
        } else {
            progress = Math.min(length, progress + speed);
            entityData.set(PROGRESS, (float) progress);
        }
        Vec3 now = at(progress);
        setPos(now.x, now.y, now.z);
        carry(old, now.subtract(old));
        if (!level().isClientSide && progress >= length) finish();
    }

    private void carry(Vec3 old, Vec3 d) {
        if (d.lengthSqr() == 0) return;
        double pad = 2.5 + speed * 8;
        AABB area = new AABB(old.x + minX - 0.3, old.y + minY + 0.5, old.z + minZ - 0.3, old.x + maxX + 1.3, old.y + maxY + 2.5, old.z + maxZ + 1.3);
        AABB guard = shield(area, d, pad);
        double floor = getY() + minY + 1;
        for (Entity e : level().getEntities(this, guard)) {
            if (e.isPassenger() || e instanceof LiftPlatformEntity) continue;
            if (e instanceof Player p) {
                if (level().isClientSide && !p.isLocalPlayer()) continue;
                if (p.getAbilities().flying) continue;
                if (p instanceof ServerPlayer sp) {
                    sp.resetFallDistance();
                    ((com.sqc.nuclearsq.mixin.ServerGamePacketListenerAccessor) sp.connection).nuclearsq$setAboveGroundTickCount(0);
                }
            } else if (level().isClientSide) continue;
            if (!area.intersects(e.getBoundingBox())) continue;
            e.setPos(e.getX() + d.x, e.getY() + d.y, e.getZ() + d.z);
            e.resetFallDistance();
            boolean rider = e instanceof Player;
            if (e.getY() < floor && e.getY() > floor - 1.0) {
                e.setPos(e.getX(), floor, e.getZ());
                if (!rider && e.getDeltaMovement().y < 0) e.setDeltaMovement(e.getDeltaMovement().multiply(1, 0, 1));
                e.setOnGround(true);
            } else if (rider && e.getY() - floor < 1.0e-3) e.setOnGround(true);
            else if (!rider && d.y > 0 && e.getDeltaMovement().y < 0) e.setDeltaMovement(e.getDeltaMovement().multiply(1, 0, 1));
        }
    }

    public static AABB shield(AABB area, Vec3 d, double pad) {
        return area.expandTowards(d.normalize().scale(-pad)).inflate(0.5, 0.0, 0.5);
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        if (length > 0 && progress < length) {
            Vec3 old = position(), end = at(length);
            carry(old, end.subtract(old));
        }
    }

    private void finish() {
        if (done) return;
        done = true;
        Level level = level();
        BlockPos base = origin.offset(delta);
        List<Part> order = new ArrayList<>(parts);
        order.sort(Comparator.comparingInt(p -> p.rel().getY()));
        for (Part part : order) {
            BlockPos q = base.offset(part.rel());
            BlockState here = level.getBlockState(q);
            if (!LiftStructure.free(here)) {
                if (here.getDestroySpeed(level, q) < 0) {
                    Block.popResource(level, q, new ItemStack(part.state().getBlock()));
                    spill(level, q, part);
                    continue;
                }
                level.destroyBlock(q, true);
            }
            level.setBlock(q, part.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (part.be() != null) {
                BlockEntity be = level.getBlockEntity(q);
                if (be != null) {
                    be.loadWithComponents(part.be(), level.registryAccess());
                    be.setChanged();
                }
            }
        }
        for (Part part : order) {
            BlockPos q = base.offset(part.rel());
            level.updateNeighborsAt(q, part.state().getBlock());
            BlockState now = level.getBlockState(q);
            if (now.getBlock() instanceof LiftFloorBlock) {
                level.setBlock(q, Block.updateFromNeighbourShapes(now, level, q), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                now.updateNeighbourShapes(level, q, Block.UPDATE_CLIENTS);
            }
        }
        if (drive != null) LiftDriveBlockEntity.MOVING.remove(drive);
        entityData.set(PLACED, true);
    }

    public boolean placed() {
        return entityData.get(PLACED);
    }

    public static boolean through(BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!(level instanceof Level l) || !(ctx instanceof EntityCollisionContext ec) || ec.getEntity() == null || ec.getEntity() instanceof LiftPlatformEntity) return false;
        synchronized (MOVING) {
            if (MOVING.isEmpty()) return false;
            for (LiftPlatformEntity c : MOVING)
                if (c.level() == l && !c.isRemoved() && !c.placed() && c.onPath(pos) && c.room().intersects(ec.getEntity().getBoundingBox())) return true;
        }
        return false;
    }

    private boolean onPath(BlockPos pos) {
        for (BlockPos n : path) if (origin.offset(n).equals(pos)) return true;
        return false;
    }

    private AABB room() {
        AABB box = getBoundingBox();
        return new AABB(box.minX - 0.3, box.minY, box.minZ - 0.3, box.maxX + 0.3, getY() + maxY + 3, box.maxZ + 0.3);
    }

    @Override
    public boolean shouldBeSaved() {
        return !done && super.shouldBeSaved();
    }

    private static void spill(Level level, BlockPos q, Part part) {
        if (part.be() == null || !(part.state().getBlock() instanceof net.minecraft.world.level.block.EntityBlock eb)) return;
        BlockEntity be = eb.newBlockEntity(q, part.state());
        if (be == null) return;
        be.loadWithComponents(part.be(), level.registryAccess());
        if (be instanceof net.minecraft.world.Container c) net.minecraft.world.Containers.dropContents(level, q, c);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && !done && reason == RemovalReason.KILLED) finish();
        if (!level().isClientSide && drive != null && reason.shouldDestroy()) LiftDriveBlockEntity.MOVING.remove(drive);
        super.remove(reason);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!level().isClientSide && drive != null && !done) LiftDriveBlockEntity.MOVING.add(drive);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
    }

    @Override
    public boolean canBeCollidedWith() {
        return level().isClientSide;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        origin = BlockPos.of(tag.getLong("Origin"));
        List<BlockPos> route = new ArrayList<>();
        for (long l : tag.getLongArray("Path")) route.add(BlockPos.of(l));
        if (route.isEmpty()) route.add(BlockPos.of(tag.getLong("Delta")));
        path(route);
        speed = tag.contains("Speed") ? tag.getDouble("Speed") : SPEED;
        progress = tag.getDouble("Progress");
        drive = tag.hasUUID("Drive") ? tag.getUUID("Drive") : null;
        parts.clear();
        var blocks = level().holderLookup(Registries.BLOCK);
        for (Tag t : tag.getList("Parts", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            parts.add(new Part(BlockPos.of(c.getLong("P")), NbtUtils.readBlockState(blocks, c.getCompound("S")), c.contains("B") ? c.getCompound("B") : null));
        }
        bounds();
        entityData.set(PROGRESS, (float) progress);
        setPos(getX(), getY(), getZ());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Origin", origin.asLong());
        tag.putLong("Delta", delta.asLong());
        tag.putLongArray("Path", path.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putDouble("Speed", speed);
        tag.putDouble("Progress", progress);
        if (drive != null) tag.putUUID("Drive", drive);
        ListTag list = new ListTag();
        for (Part p : parts) {
            CompoundTag c = new CompoundTag();
            c.putLong("P", p.rel().asLong());
            c.put("S", NbtUtils.writeBlockState(p.state()));
            if (p.be() != null) c.put("B", p.be());
            list.add(c);
        }
        tag.put("Parts", list);
    }

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buf) {
        buf.writeLong(origin.asLong());
        buf.writeVarInt(path.size());
        for (BlockPos b : path) buf.writeLong(b.asLong());
        buf.writeDouble(speed);
        buf.writeDouble(progress);
        buf.writeVarInt(parts.size());
        for (Part p : parts) {
            buf.writeLong(p.rel().asLong());
            buf.writeVarInt(Block.getId(p.state()));
        }
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buf) {
        origin = BlockPos.of(buf.readLong());
        int k = buf.readVarInt();
        List<BlockPos> route = new ArrayList<>();
        for (int i = 0; i < k; i++) route.add(BlockPos.of(buf.readLong()));
        path(route);
        speed = buf.readDouble();
        progress = buf.readDouble();
        int n = buf.readVarInt();
        parts.clear();
        for (int i = 0; i < n; i++) parts.add(new Part(BlockPos.of(buf.readLong()), Block.stateById(buf.readVarInt()), null));
        bounds();
        Vec3 p = at(progress);
        setPos(p.x, p.y, p.z);
        xo = xOld = p.x;
        yo = yOld = p.y;
        zo = zOld = p.z;
    }
}
