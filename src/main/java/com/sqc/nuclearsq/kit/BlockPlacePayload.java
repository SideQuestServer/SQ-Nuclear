package com.sqc.nuclearsq.kit;

import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.conveyor.ConveyorBlock;

import io.netty.buffer.ByteBuf;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record BlockPlacePayload(BlockPos pos, Direction facing) implements CustomPacketPayload {
    public static final Type<BlockPlacePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "block_place"));
    public static final StreamCodec<ByteBuf, BlockPlacePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BlockPlacePayload::pos,
            ByteBufCodecs.VAR_INT.map(Direction::from2DDataValue, Direction::get2DDataValue), BlockPlacePayload::facing,
            BlockPlacePayload::new);

    public static final class Turned extends BlockPlaceContext {
        private final Direction facing;

        private Turned(Player player, ItemStack stack, BlockPos pos, Direction facing) {
            super(player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            this.facing = facing;
        }

        @Override
        public Direction getHorizontalDirection() {
            return facing;
        }
    }

    private static final Map<ServerPlayer, Integer> LAST = new WeakHashMap<>();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BlockPlacePayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || sp.isSpectator()) return;
            int now = sp.server.getTickCount();
            Integer last = LAST.get(sp);
            if (last != null && now - last < 2) return;
            LAST.put(sp, now);
            place(sp, msg.pos(), msg.facing());
        });
    }

    @Nullable
    public static ConveyorBlock block(ItemStack stack) {
        return stack.getItem() instanceof BlockItem i && i.getBlock() instanceof ConveyorBlock b ? b : null;
    }

    public static boolean near(Player player, BlockPos pos) {
        return player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) <= NuclearConfig.kitRange();
    }

    @Nullable
    public static BlockState state(Player player, BlockPos pos, Direction facing) {
        Level level = player.level();
        ItemStack stack = player.getMainHandItem();
        ConveyorBlock b = block(stack);
        if (b == null || !level.isLoaded(pos) || !MachineKits.free(level, pos) || KitMarks.marked(level, pos)) return null;
        BlockState s = b.getStateForPlacement(new Turned(player, stack, pos, facing));
        return s != null && s.canSurvive(level, pos) && level.isUnobstructed(s, pos, CollisionContext.of(player)) ? s : null;
    }

    public static boolean place(ServerPlayer sp, BlockPos pos, Direction facing) {
        Level level = sp.level();
        ItemStack stack = sp.getMainHandItem();
        if (!sp.mayBuild() || !near(sp, pos)) return false;
        BlockState s = state(sp, pos, facing);
        if (s == null || !level.mayInteract(sp, pos)) return false;
        BlockSnapshot snap = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, s, Block.UPDATE_ALL_IMMEDIATE)) return false;
        BlockEvent.EntityPlaceEvent ev = new BlockEvent.EntityPlaceEvent(snap, level.getBlockState(pos.below()), sp);
        NeoForge.EVENT_BUS.post(ev);
        if (ev.isCanceled()) {
            snap.restore();
            return false;
        }
        CriteriaTriggers.PLACED_BLOCK.trigger(sp, pos, stack);
        sp.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        SoundType sound = s.getSoundType(level, pos, sp);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8f);
        stack.consume(1, sp);
        return true;
    }
}
