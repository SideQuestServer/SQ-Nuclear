package com.sqc.nuclearsq.explosion;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sqc.nuclearsq.explosion.wreck.WreckBlockEntity;
import com.sqc.nuclearsq.network.WreckDebrisPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DebrisFlightJob implements BlastJob {
    public static final double GRAVITY = 0.06, DRAG = 0.985;
    private static final int MAX_AGE = 400;
    private static final double SEND_RANGE = 512;

    public static final class Piece {
        static final Codec<Piece> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockState.CODEC.fieldOf("state").forGetter(p -> p.state),
                Codec.DOUBLE.fieldOf("x").forGetter(p -> p.x),
                Codec.DOUBLE.fieldOf("y").forGetter(p -> p.y),
                Codec.DOUBLE.fieldOf("z").forGetter(p -> p.z),
                Codec.DOUBLE.fieldOf("vx").forGetter(p -> p.vx),
                Codec.DOUBLE.fieldOf("vy").forGetter(p -> p.vy),
                Codec.DOUBLE.fieldOf("vz").forGetter(p -> p.vz),
                Codec.FLOAT.fieldOf("size").forGetter(p -> p.size),
                Codec.BOOL.fieldOf("lands").forGetter(p -> p.lands),
                Codec.DOUBLE.optionalFieldOf("sv", 0.0).forGetter(p -> p.sv)
        ).apply(i, Piece::new));

        final BlockState state;
        double x, y, z, vx, vy, vz;
        final float size;
        final boolean lands;
        final double sv;

        public Piece(BlockState state, double x, double y, double z, double vx, double vy, double vz, float size, boolean lands, double sv) {
            this.state = state;
            this.x = (float) x; this.y = (float) y; this.z = (float) z;
            this.vx = (float) vx; this.vy = (float) vy; this.vz = (float) vz;
            this.size = size;
            this.lands = lands;
            this.sv = sv;
        }
    }

    public static final MapCodec<DebrisFlightJob> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockPos.CODEC.fieldOf("center").forGetter(j -> j.center),
            Piece.CODEC.listOf().fieldOf("pieces").forGetter(j -> j.pieces),
            Codec.INT.fieldOf("age").forGetter(j -> j.age)
    ).apply(i, DebrisFlightJob::new));
    public static final Type<DebrisFlightJob> TYPE = new Type<>("debris_flight", CODEC);

    private final BlockPos center;
    private final List<Piece> pieces;
    private int age;

    private DebrisFlightJob(BlockPos center, List<Piece> pieces, int age) {
        this.center = center;
        this.pieces = new ArrayList<>(pieces);
        this.age = age;
    }

    public static void launch(ServerLevel lv, BlockPos center, List<Piece> pieces) {
        if (pieces.isEmpty()) return;
        List<WreckDebrisPayload.Piece> out = new ArrayList<>(pieces.size());
        for (Piece p : pieces)
            out.add(new WreckDebrisPayload.Piece(Block.getId(p.state), (float) p.x, (float) p.y, (float) p.z,
                    (float) p.vx, (float) p.vy, (float) p.vz, p.size, p.lands));
        Vec3 c = Vec3.atCenterOf(center);
        PacketDistributor.sendToPlayersNear(lv, null, c.x, c.y, c.z, SEND_RANGE, new WreckDebrisPayload(out));
        BlastJobs.add(lv, new DebrisFlightJob(center, pieces, 0));
    }

    @Override
    public Type<?> type() {
        return TYPE;
    }

    @Override
    public boolean tick(ServerLevel lv, BlastJobs.Budget budget) {
        if (++age > MAX_AGE) return true;
        for (int i = pieces.size() - 1; i >= 0; i--) {
            Piece p = pieces.get(i);
            p.vy -= GRAVITY;
            p.vx *= DRAG; p.vy *= DRAG; p.vz *= DRAG;
            double nx = p.x + p.vx, ny = p.y + p.vy, nz = p.z + p.vz;
            BlockPos at = BlockPos.containing(nx, ny - p.size * 0.5, nz);
            if (at.getY() < lv.getMinBuildHeight() || !lv.isLoaded(at)) {
                pieces.remove(i);
                continue;
            }
            if (p.vy < 0 && !lv.getBlockState(at).getCollisionShape(lv, at).isEmpty()) {
                if (p.lands) land(lv, p, at.above());
                pieces.remove(i);
                continue;
            }
            p.x = nx; p.y = ny; p.z = nz;
        }
        return pieces.isEmpty();
    }

    private void land(ServerLevel lv, Piece p, BlockPos at) {
        BlockPos.MutableBlockPos q = at.mutable();
        for (int k = 0; k < 3 && !free(lv, q); k++) q.move(0, 1, 0);
        if (!free(lv, q) || BlastShield.blocked(lv, center, q.getX() >> 4, q.getZ() >> 4)) return;
        lv.setBlock(q, p.state, Block.UPDATE_ALL);
        if (p.sv > 0 && lv.getBlockEntity(q) instanceof WreckBlockEntity be) be.setSv(p.sv);
        lv.levelEvent(2001, q, Block.getId(p.state));
    }

    private static boolean free(ServerLevel lv, BlockPos p) {
        BlockState st = lv.getBlockState(p);
        return st.canBeReplaced() && st.getFluidState().isEmpty();
    }
}
