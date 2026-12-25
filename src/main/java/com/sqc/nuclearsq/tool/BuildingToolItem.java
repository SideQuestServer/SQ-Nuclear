package com.sqc.nuclearsq.tool;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.VeinMiner;
import com.sqc.nuclearsq.compat.ftbchunks.FtbChunksCompat;
import com.sqc.nuclearsq.compat.sable.SableCompat;
import com.sqc.nuclearsq.nanobot.NanoGadget;
import com.sqc.nuclearsq.registry.ModDataComponents;
import com.sqc.nuclearsq.storage.StorageFormat;

import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.level.BlockEvent;

public class BuildingToolItem extends Item {
    public static final int BUILD = 0, COPY = 1, PASTE = 2, ERASE = 3, REPLACE = 4, MODES = 5, ANIMS = 4, SLOTS = 5;
    public static final int ALL = 0, FIRST = 1, SECOND = 2;

    public static final int SURFACE = 0, TO_ME = 1, V_COLUMN = 2, H_COLUMN = 3, V_WALL = 4, H_WALL = 5, STAIRS = 6, GRID = 7, CIRCLE = 8, DISC = 9, SPHERE = 10,
            CUBE = 11, CYLINDER = 12, FREE = 13, LINE = 14, FILL = 15, KINDS = 16;
    private static final Set<String> RESET = Set.of("age", "level", "honey_level", "charges", "bites");
    private static final IntegerProperty[] COUNTED = {BlockStateProperties.CANDLES, BlockStateProperties.PICKLES, BlockStateProperties.EGGS,
            BlockStateProperties.FLOWER_AMOUNT, BlockStateProperties.LAYERS};

    public record Settings(int mode, int lock, int rot, boolean mirror, int w, int h, int kind, int range, Optional<BlockState> block, int anim, boolean solid) {
        public Settings {
            if (kind == FREE) kind = CYLINDER;
        }

        public Settings(int mode, int lock, int rot, boolean mirror, int w, int h, int kind, int range, Optional<BlockState> block) {
            this(mode, lock, rot, mirror, w, h, kind, range, block, 0, false);
        }

        public static final Settings DEFAULT = new Settings(BUILD, ALL, 0, false, 9, 9, SURFACE, 5, Optional.empty());

        public static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, MODES - 1).optionalFieldOf("mode", BUILD).forGetter(Settings::mode),
                Codec.intRange(0, 2).optionalFieldOf("lock", ALL).forGetter(Settings::lock),
                Codec.intRange(0, 3).optionalFieldOf("rot", 0).forGetter(Settings::rot),
                Codec.BOOL.optionalFieldOf("mirror", false).forGetter(Settings::mirror),
                Codec.intRange(1, 1024).optionalFieldOf("w", 9).forGetter(Settings::w),
                Codec.intRange(1, 1024).optionalFieldOf("h", 9).forGetter(Settings::h),
                Codec.intRange(0, KINDS - 1).optionalFieldOf("kind", SURFACE).forGetter(Settings::kind),
                Codec.intRange(1, 64).optionalFieldOf("range", 5).forGetter(Settings::range),
                BlockState.CODEC.optionalFieldOf("block").forGetter(Settings::block),
                Codec.intRange(0, ANIMS - 1).optionalFieldOf("anim", 0).forGetter(Settings::anim),
                Codec.BOOL.optionalFieldOf("solid", false).forGetter(Settings::solid)).apply(i, Settings::new));

        public static final StreamCodec<ByteBuf, Settings> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

        public Settings withMode(int v) {
            return new Settings(v, lock, rot, mirror, w, h, kind, range, block, anim, solid);
        }

        public Settings withLock(int v) {
            return new Settings(mode, v, rot, mirror, w, h, kind, range, block, anim, solid);
        }

        public Settings withRot(int v) {
            return new Settings(mode, lock, v, mirror, w, h, kind, range, block, anim, solid);
        }

        public Settings withMirror(boolean v) {
            return new Settings(mode, lock, rot, v, w, h, kind, range, block, anim, solid);
        }

        public Settings withKind(int v) {
            return new Settings(mode, lock, rot, mirror, w, h, v, range, block, anim, solid);
        }

        public Settings withBlock(Optional<BlockState> v) {
            return new Settings(mode, lock, rot, mirror, w, h, kind, range, v, anim, solid);
        }

        public Settings withAnim(int v) {
            return new Settings(mode, lock, rot, mirror, w, h, kind, range, block, v, solid);
        }

        public Settings withSolid(boolean v) {
            return new Settings(mode, lock, rot, mirror, w, h, kind, range, block, anim, v);
        }
    }

    public BuildingToolItem(Properties props) {
        super(props);
    }

    public static Settings settings(ItemStack stack) {
        return stack.getOrDefault(ToolRegistry.BUILDING_SETTINGS.get(), Settings.DEFAULT);
    }

    @Nullable
    public static BuildingInfo info(ItemStack stack) {
        return stack.get(ToolRegistry.BUILDING_TEMPLATE.get());
    }

    @Nullable
    public static BlockPos corner(ItemStack stack) {
        return stack.get(ToolRegistry.BUILDING_CORNER.get());
    }

    @Nullable
    public static BlockPos corner2(ItemStack stack) {
        return stack.get(ToolRegistry.BUILDING_CORNER2.get());
    }

    @Nullable
    public static BlockPos anchor(ItemStack stack) {
        return stack.get(ToolRegistry.BUILDING_ANCHOR.get());
    }

    public static void set(ItemStack stack, Settings s) {
        stack.set(ToolRegistry.BUILDING_SETTINGS.get(), s);
    }

    public static final int REACH = 64, MAX_RECEIVE = 20_000, FIELD_RATE = 2_000;

    public static int capacity() {
        return NuclearConfig.value(NuclearConfig.BUILDING_TOOL_ENERGY_CAPACITY);
    }

    public static int energy(ItemStack stack) {
        return stack.getItem() instanceof BuildingToolItem ? Mth.clamp(stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0), 0, capacity()) : 0;
    }

    public static void setEnergy(ItemStack stack, int fe) {
        stack.set(ModDataComponents.STORED_ENERGY.get(), Mth.clamp(fe, 0, capacity()));
    }

    public static IEnergyStorage storage(ItemStack stack) {
        return new ComponentEnergyStorage(stack, ModDataComponents.STORED_ENERGY.get(), capacity(), MAX_RECEIVE, 0);
    }

    private static long energy(Player p) {
        long sum = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) sum += energy(p.getInventory().getItem(i));
        return sum;
    }

    public static int affordable(Player p) {
        int fe = NuclearConfig.value(NuclearConfig.BUILDING_TOOL_ENERGY_PER_BLOCK);
        return fe == 0 || p.getAbilities().instabuild ? Integer.MAX_VALUE : (int) Math.min(Integer.MAX_VALUE, energy(p) / fe);
    }

    static void drain(Player p, int blocks) {
        if (p.getAbilities().instabuild) return;
        long need = (long) blocks * NuclearConfig.value(NuclearConfig.BUILDING_TOOL_ENERGY_PER_BLOCK);
        for (int i = 0; i < p.getInventory().getContainerSize() && need > 0; i++) {
            ItemStack s = p.getInventory().getItem(i);
            int take = (int) Math.min(need, energy(s));
            if (take <= 0) continue;
            setEnergy(s, energy(s) - take);
            need -= take;
        }
    }

    static boolean powered(ServerPlayer sp, int blocks) {
        if (affordable(sp) >= blocks) return true;
        msg(sp, "no_energy", StorageFormat.count((long) blocks * NuclearConfig.value(NuclearConfig.BUILDING_TOOL_ENERGY_PER_BLOCK)), StorageFormat.count(energy(sp)));
        return false;
    }

    static boolean claimed(Player p, Level level, BlockPos pos) {
        return !(p instanceof ServerPlayer) || p.getAbilities().instabuild || !NuclearConfig.value(NuclearConfig.BUILDING_TOOL_OWN_CLAIM)
                || FtbChunksCompat.ownClaim(p.getUUID(), level, SableCompat.toWorld(level, pos));
    }

    private static int cap(Player p, int max, net.neoforged.neoforge.common.ModConfigSpec.IntValue survival) {
        return p.getAbilities().instabuild ? max : Math.min(max, NuclearConfig.value(survival));
    }

    public static Settings fit(Player p, Settings s) {
        int size = cap(p, 1024, NuclearConfig.BUILDING_TOOL_SURVIVAL_BUILD);
        boolean round = s.kind() >= CIRCLE && s.kind() <= CYLINDER || s.kind() == FILL;
        return new Settings(s.mode(), s.lock(), s.rot(), s.mirror(), Math.min(size, s.w()), Math.min(size, s.h()), s.kind(),
                Math.min(round ? (size - 1) / 2 : size, s.range()), s.block(), s.anim(), s.solid());
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return NuclearConfig.value(NuclearConfig.BUILDING_TOOL_ENERGY_PER_BLOCK) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * energy(stack) / capacity());
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x3AB8FF;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return player.getEyePosition().distanceToSqr(SableCompat.toWorld(player.level(), net.minecraft.world.phys.Vec3.atCenterOf(pos))) <= 49;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!ctx.isSecondaryUseActive() && (level.getBlockState(ctx.getClickedPos()).getBlock() instanceof com.sqc.nuclearsq.machine.big.BigShellBlock b
                && b.machine() == com.sqc.nuclearsq.machine.big.BigMachine.CHARGING_STATION || level.getBlockEntity(ctx.getClickedPos()) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be && be.bays() != null)) return InteractionResult.PASS;
        if (level.isClientSide || !(ctx.getPlayer() instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ServerLevel sl = (ServerLevel) level;
        Settings s = settings(stack);
        BlockPos pos = ctx.getClickedPos();
        Direction face = ctx.getClickedFace();
        boolean shift = sp.isShiftKeyDown();
        switch (s.mode()) {
            case BUILD -> {
                if (shift) pick(sp, sl, stack, s, pos);
                else if (!BuildingJobs.held(sp)) build(sp, sl, stack, s, pos, face);
            }
            case COPY -> corner(sp, sl, stack, pos, shift);
            case ERASE -> {
                if (!BuildingJobs.held(sp)) erase(sp, sl, s, pos, face);
            }
            case REPLACE -> {
                if (!BuildingJobs.held(sp)) replace(sp, sl, s, pos, face);
            }
            default -> {
                BlockPos anchor = anchor(stack);
                if (shift) {
                    if (anchor != null) clearAnchor(sp, stack);
                    else setAnchor(sp, stack, pos.relative(face));
                } else if (VeinMiner.isHeld(sp)) {
                    mirror(sp, stack, s);
                } else if (!BuildingJobs.held(sp)) {
                    paste(sp, sl, stack, s, anchor != null ? anchor : pos.relative(face));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static void mirror(ServerPlayer sp, ItemStack stack, Settings s) {
        set(stack, s.withMirror(!s.mirror()));
        msg(sp, s.mirror() ? "mirror_off" : "mirror_on");
    }

    static void pick(ServerPlayer sp, ServerLevel level, ItemStack stack, Settings s, BlockPos pos) {
        ItemStack off = sp.getOffhandItem();
        if (off.is(Items.WATER_BUCKET) || off.is(Items.LAVA_BUCKET)) {
            BlockState fluid = (off.is(Items.WATER_BUCKET) ? Blocks.WATER : Blocks.LAVA).defaultBlockState();
            set(stack, s.withBlock(Optional.of(fluid)));
            msg(sp, "picked", fluid.getBlock().getName());
            return;
        }
        if (sp.getOffhandItem().getItem() instanceof net.minecraft.world.item.BlockItem bi && buildable(bi.getBlock().defaultBlockState())) {
            set(stack, s.withBlock(Optional.of(bi.getBlock().defaultBlockState())));
            msg(sp, "picked", bi.getBlock().getName());
            return;
        }
        BlockState st = level.getBlockState(pos);
        if (!copyable(level, pos, st)) {
            msg(sp, "no_item");
            return;
        }
        set(stack, s.withBlock(Optional.of(placeable(st))));
        msg(sp, "picked", st.getBlock().getName());
    }

    public static void setAnchor(ServerPlayer sp, ItemStack stack, BlockPos pos) {
        stack.set(ToolRegistry.BUILDING_ANCHOR.get(), pos.immutable());
        msg(sp, "anchor_on", pos.getX(), pos.getY(), pos.getZ());
    }

    public static void clearAnchor(ServerPlayer sp, ItemStack stack) {
        stack.remove(ToolRegistry.BUILDING_ANCHOR.get());
        msg(sp, "anchor_off");
    }

    public record Area(BlockPos min, BlockPos max, Direction.Axis u, Direction.Axis v, int w, int h) {
        public BlockPos at(int i, int j) {
            return min.relative(u, i).relative(v, j);
        }
    }

    public static Area buildArea(BlockPos clicked, Direction face, Settings s) {
        Direction.Axis u, v;
        if (face.getAxis() == Direction.Axis.Y) {
            u = Direction.Axis.X;
            v = Direction.Axis.Z;
        } else {
            u = face.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            v = Direction.Axis.Y;
        }
        int w = s.lock() == SECOND ? 1 : s.w(), h = s.lock() == FIRST ? 1 : s.h();
        BlockPos front = clicked.relative(face);
        BlockPos min = front.relative(u, -(w - 1) / 2).relative(v, -(h - 1) / 2);
        BlockPos max = min.relative(u, w - 1).relative(v, h - 1);
        return new Area(min, max, u, v, w, h);
    }

    private static List<BlockPos> shape(Player player, BlockPos clicked, Direction face, Settings s) {
        List<BlockPos> out = new ArrayList<>();
        Direction look = player.getDirection(), side = look.getClockWise();
        boolean vert = face.getAxis() == Direction.Axis.Y;
        BlockPos front = clicked.relative(face);
        int r = Math.min(s.range(), NuclearConfig.value(NuclearConfig.BUILDING_TOOL_MAX_RANGE)), c = (r - 1) / 2;
        switch (s.kind()) {
            case TO_ME -> {
                int d = (player.blockPosition().get(face.getAxis()) - clicked.get(face.getAxis())) * face.getAxisDirection().getStep();
                for (int i = 0; i < Math.min(d - 1, cap(player, NuclearConfig.value(NuclearConfig.BUILDING_TOOL_MAX_RANGE), NuclearConfig.BUILDING_TOOL_SURVIVAL_BUILD)); i++) out.add(front.relative(face, i));
            }
            case V_COLUMN -> {
                for (int i = 0; i < r; i++) out.add(vert ? front.relative(face, i) : front.above(i - c));
            }
            case H_COLUMN -> {
                for (int i = 0; i < r; i++) out.add(front.relative(vert ? look : face, i));
            }
            case V_WALL -> {
                for (int i = 0; i < r; i++) for (int j = 0; j < r; j++) {
                    out.add(vert ? front.relative(face, i).relative(side, j - c) : front.relative(face, i).above(j - c));
                }
            }
            case H_WALL -> {
                for (int i = 0; i < r; i++) for (int j = 0; j < r; j++) {
                    out.add(vert ? front.offset(i - c, 0, j - c) : front.relative(face, i).relative(face.getClockWise(), j - c));
                }
            }
            case STAIRS -> {
                boolean down = player.getY() < clicked.getY();
                for (int i = 0; i < r; i++) out.add(vert ? front.relative(look, i).relative(face, i) : front.relative(face, i).above(down ? -i : i));
            }
            case CIRCLE, DISC -> {
                Direction.Axis n = s.lock() == FIRST ? Direction.Axis.Y : s.lock() == SECOND ? look.getAxis() : face.getAxis();
                BlockPos m = n == face.getAxis() ? front : front.relative(face, r);
                for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) {
                    if ((i != 0 || j != 0) && !round(i * i + j * j, r, s.kind() == DISC)) continue;
                    out.add(n == Direction.Axis.Y ? m.offset(i, 0, j) : n == Direction.Axis.X ? m.offset(0, i, j) : m.offset(i, j, 0));
                }
            }
            case SPHERE -> {
                BlockPos m = front.relative(face, r);
                for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) for (int k = -r; k <= r; k++) {
                    if (round(i * i + j * j + k * k, r, s.solid())) out.add(m.offset(i, j, k));
                }
            }
            case CUBE -> {
                BlockPos m = front.relative(face, r);
                for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) for (int k = -r; k <= r; k++) {
                    if (s.solid() || Math.max(Math.abs(i), Math.max(Math.abs(j), Math.abs(k))) == r) out.add(m.offset(i, j, k));
                }
            }
            case CYLINDER -> {
                Direction.Axis n = s.lock() == FIRST ? Direction.Axis.Y : s.lock() == SECOND ? look.getAxis() : face.getAxis();
                Direction dir = n == face.getAxis() ? face : Direction.fromAxisAndDirection(n, Direction.AxisDirection.POSITIVE);
                BlockPos base = n == face.getAxis() ? front : front.relative(face, r).relative(dir, -r);
                int hgt = 2 * r + 1;
                for (int t = 0; t < hgt; t++) {
                    BlockPos m = base.relative(dir, t);
                    for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) {
                        if ((i != 0 || j != 0 || r > 0) && !round(i * i + j * j, r, s.solid())) continue;
                        out.add(n == Direction.Axis.Y ? m.offset(i, 0, j) : n == Direction.Axis.X ? m.offset(0, i, j) : m.offset(i, j, 0));
                    }
                }
            }
            case LINE -> {
                BlockPos a = corner(BuildingToolMenu.tool(player));
                if (a == null) {
                    out.add(front);
                } else {
                    int dx = front.getX() - a.getX(), dy = front.getY() - a.getY(), dz = front.getZ() - a.getZ();
                    int n = Math.min(cap(player, 257, NuclearConfig.BUILDING_TOOL_SURVIVAL_BUILD) - 1, Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))));
                    for (int t = 0; t <= n; t++) {
                        double f = n == 0 ? 0 : t / (double) n;
                        out.add(a.offset((int) Math.round(dx * f), (int) Math.round(dy * f), (int) Math.round(dz * f)));
                    }
                }
            }
            case FILL -> {
                Level level = player.level();
                java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
                Set<BlockPos> seen = new java.util.HashSet<>();
                if (level.getBlockState(front).canBeReplaced()) {
                    queue.add(front);
                    seen.add(front);
                }
                while (!queue.isEmpty() && out.size() < NuclearConfig.value(NuclearConfig.BUILDING_TOOL_FILL_MAX)) {
                    BlockPos p = queue.poll();
                    out.add(p);
                    for (Direction d : Direction.values()) {
                        BlockPos q = p.relative(d);
                        if (q.getY() > front.getY() || front.getY() - q.getY() > r || Math.abs(q.getX() - front.getX()) > r || Math.abs(q.getZ() - front.getZ()) > r) continue;
                        if (!seen.add(q) || !level.isLoaded(q) || !level.getBlockState(q).canBeReplaced()) continue;
                        queue.add(q);
                    }
                }
            }
            default -> {
                Area a = buildArea(clicked, face, new Settings(s.mode(), ALL, 0, false, r, r, GRID, r, s.block()));
                for (int j = 0; j < r; j += 2) for (int i = 0; i < r; i += 2) out.add(a.at(i, j));
            }
        }
        if (s.rot() == 0 || s.kind() == LINE || s.kind() == FILL || s.kind() == TO_ME) return out;
        List<BlockPos> turned = new ArrayList<>(out.size());
        for (BlockPos p : out) {
            int dx = p.getX() - front.getX(), dz = p.getZ() - front.getZ();
            for (int k = 0; k < s.rot(); k++) {
                int t = dx;
                dx = -dz;
                dz = t;
            }
            turned.add(new BlockPos(front.getX() + dx, p.getY(), front.getZ() + dz));
        }
        return turned;
    }

    private static boolean round(int d2, int r, boolean filled) {
        return 4 * d2 < (2 * r + 1) * (2 * r + 1) && (filled || 4 * d2 >= (2 * r - 1) * (2 * r - 1));
    }

    public static boolean usesLock(int kind) {
        return kind == SURFACE || kind == CIRCLE || kind == DISC || kind == CYLINDER;
    }

    public static boolean usesSolid(int kind) {
        return kind == SPHERE || kind == CUBE || kind == CYLINDER;
    }

    public static Item item(BlockState st) {
        return st.is(Blocks.WATER) ? Items.WATER_BUCKET : st.is(Blocks.LAVA) ? Items.LAVA_BUCKET : st.getBlock().asItem();
    }

    private static boolean fluid(BlockState st) {
        return st.is(Blocks.WATER) || st.is(Blocks.LAVA);
    }

    public static List<BlockPos> buildTargets(Level level, Player player, BlockPos clicked, Direction face, Settings s, int limit) {
        s = fit(player, s);
        BlockState state = level.getBlockState(clicked);
        List<BlockPos> out = new ArrayList<>();
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return out;
        if (s.kind() != SURFACE) {
            for (BlockPos p : shape(player, clicked, face, s)) {
                if (out.size() >= limit) break;
                if (level.isLoaded(p) && !level.isOutsideBuildHeight(p) && level.getBlockState(p).canBeReplaced() && claimed(player, level, p)) out.add(p);
            }
            return out;
        }
        Area a = buildArea(clicked, face, s);
        Direction back = face.getOpposite();
        for (int j = 0; j < a.h() && out.size() < limit; j++) {
            for (int i = 0; i < a.w() && out.size() < limit; i++) {
                BlockPos p = a.at(i, j);
                if (!level.isLoaded(p) || !level.getBlockState(p).canBeReplaced()) continue;
                if (level.getBlockState(p.relative(back)).is(state.getBlock()) && claimed(player, level, p)) out.add(p);
            }
        }
        return out;
    }

    public static Area eraseArea(BlockPos clicked, Direction face, Settings s) {
        return buildArea(clicked.relative(face.getOpposite()), face, s);
    }

    public static boolean erasable(BlockState st) {
        return buildable(st) && !fluid(st) && !st.hasBlockEntity() && !st.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && !st.hasProperty(BlockStateProperties.BED_PART)
                && !st.hasProperty(ToolbenchBlock.SECOND);
    }

    public static List<BlockPos> eraseTargets(Level level, Player player, BlockPos clicked, Direction face, Settings s, int limit) {
        return areaTargets(level, player, clicked, face, s, limit, BuildingToolItem::erasable);
    }

    public static List<BlockPos> replaceTargets(Level level, Player player, BlockPos clicked, Direction face, Settings s, int limit) {
        BlockState from = level.getBlockState(clicked);
        BlockState to = s.block().orElse(null);
        if (to == null || !erasable(from) || from.is(to.getBlock())) return List.of();
        return areaTargets(level, player, clicked, face, s, limit, st -> st.is(from.getBlock()) && erasable(st));
    }

    private static List<BlockPos> areaTargets(Level level, Player player, BlockPos clicked, Direction face, Settings s, int limit,
            java.util.function.Predicate<BlockState> ok) {
        s = fit(player, s);
        limit = Math.min(limit, affordable(player));
        List<BlockPos> all = new ArrayList<>(), out = new ArrayList<>();
        if (s.kind() == SURFACE) {
            Area a = eraseArea(clicked, face, s);
            for (int j = 0; j < a.h(); j++) for (int i = 0; i < a.w(); i++) all.add(a.at(i, j));
        } else {
            all = shape(player, clicked.relative(face.getOpposite()), face, s);
        }
        for (BlockPos p : all) {
            if (out.size() >= limit) break;
            if (level.isLoaded(p) && ok.test(level.getBlockState(p)) && claimed(player, level, p)) out.add(p);
        }
        return out;
    }

    static void erase(ServerPlayer sp, ServerLevel level, Settings s, BlockPos pos, Direction face) {
        if (BuildingJobs.busy(sp)) {
            msg(sp, "busy");
            return;
        }
        if (!powered(sp, 1)) return;
        List<BlockPos> targets = eraseTargets(level, sp, pos, face, s, Integer.MAX_VALUE);
        if (targets.isEmpty()) {
            msg(sp, claimed(sp, level, pos) ? "nothing" : "no_claim");
            return;
        }
        long[] at = new long[targets.size()];
        int[] idx = new int[at.length];
        List<BlockState> states = new ArrayList<>();
        Map<BlockState, Integer> ids = new HashMap<>();
        for (int i = 0; i < at.length; i++) {
            at[i] = targets.get(i).asLong();
            idx[i] = ids.computeIfAbsent(level.getBlockState(targets.get(i)), st -> {
                states.add(st);
                return states.size() - 1;
            });
        }
        BuildingJobs.erase(sp, level, at, idx, states.toArray(new BlockState[0]), sp.getAbilities().instabuild);
    }

    static void replace(ServerPlayer sp, ServerLevel level, Settings s, BlockPos pos, Direction face) {
        if (BuildingJobs.busy(sp)) {
            msg(sp, "busy");
            return;
        }
        BlockState to = s.block().orElse(null);
        if (to == null || !buildable(to)) {
            msg(sp, "no_item");
            return;
        }
        boolean creative = sp.getAbilities().instabuild;
        int limit = creative ? Integer.MAX_VALUE : count(sp.getInventory(), item(to)) / cost(to);
        if (limit <= 0) {
            msg(sp, "missing", cost(to), Component.translatable(item(to).getDescriptionId()));
            return;
        }
        if (!powered(sp, 1)) return;
        List<BlockPos> targets = replaceTargets(level, sp, pos, face, s, limit);
        if (targets.isEmpty()) {
            msg(sp, claimed(sp, level, pos) ? "nothing" : "no_claim");
            return;
        }
        long[] at = new long[targets.size()];
        for (int i = 0; i < at.length; i++) at[i] = targets.get(i).asLong();
        BuildingJobs.replace(sp, level, at, new int[at.length], new BlockState[] {level.getBlockState(pos)}, to, creative);
    }

    static boolean swap(ServerPlayer sp, ServerLevel level, BlockPos pos, BlockState from, BlockState to, boolean creative, boolean undo) {
        if (!level.isLoaded(pos)) return false;
        int cost = undo ? refund(to, false) : cost(to);
        BlockState cur = level.getBlockState(pos);
        if (!(cur.is(from.getBlock()) || from.is(BlockTags.DIRT) && cur.is(BlockTags.DIRT)) || !sp.mayBuild() || !level.mayInteract(sp, pos)) return false;
        if (!creative && count(sp.getInventory(), item(to)) < cost) return false;
        BlockEvent.BreakEvent br = new BlockEvent.BreakEvent(level, pos, cur, sp);
        NeoForge.EVENT_BUS.post(br);
        if (br.isCanceled()) return false;
        BlockSnapshot snap = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, to, 3)) return false;
        BlockEvent.EntityPlaceEvent ev = new BlockEvent.EntityPlaceEvent(snap, level.getBlockState(pos.below()), sp);
        NeoForge.EVENT_BUS.post(ev);
        if (ev.isCanceled()) {
            snap.restore();
            return false;
        }
        if (!creative) {
            take(sp.getInventory(), item(to), cost);
            ItemStack back = new ItemStack(item(from), refund(cur, undo));
            if (!sp.getInventory().add(back)) sp.drop(back, false);
        }
        return true;
    }

    public static BlockState buildState(Level level, BlockPos clicked, Settings s) {
        return s.block().orElseGet(() -> placeable(level.getBlockState(clicked)));
    }

    public static boolean buildable(BlockState state) {
        if (fluid(state)) return true;
        return state.getBlock().asItem() != Items.AIR && state.getBlock().defaultDestroyTime() >= 0 && !(state.getBlock() instanceof LiquidBlock);
    }

    public static Optional<BlockState> nextBlock(Player player, Optional<BlockState> current) {
        List<BlockState> found = new ArrayList<>();
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof net.minecraft.world.item.BlockItem bi) {
                BlockState st = bi.getBlock().defaultBlockState();
                if (buildable(st) && !found.contains(st)) found.add(st);
            }
        }
        int at = current.isPresent() ? found.indexOf(current.get().getBlock().defaultBlockState()) : -1;
        if (current.isPresent() && at < 0) return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
        return at + 1 < found.size() ? Optional.of(found.get(at + 1)) : Optional.empty();
    }

    static void build(ServerPlayer sp, ServerLevel level, ItemStack stack, Settings s, BlockPos pos, Direction face) {
        BlockState state = buildState(level, pos, s);
        Item item = item(state);
        if (!buildable(state)) {
            msg(sp, "no_item");
            return;
        }
        if (BuildingJobs.busy(sp)) {
            msg(sp, "busy");
            return;
        }
        boolean creative = sp.getAbilities().instabuild;
        int limit = creative ? Integer.MAX_VALUE : count(sp.getInventory(), item) / cost(state);
        if (limit <= 0) {
            msg(sp, "missing", cost(state), Component.translatable(item.getDescriptionId()));
            return;
        }
        if (!powered(sp, 1)) return;
        if (s.kind() == LINE && corner(stack) == null) {
            BlockPos a = pos.relative(face);
            stack.set(ToolRegistry.BUILDING_CORNER.get(), a);
            msg(sp, "line_start", a.getX(), a.getY(), a.getZ());
            return;
        }
        List<BlockPos> targets = buildTargets(level, sp, pos, face, s, Math.min(limit, affordable(sp)));
        if (s.kind() == LINE) stack.remove(ToolRegistry.BUILDING_CORNER.get());
        if (targets.isEmpty()) {
            msg(sp, claimed(sp, level, pos.relative(face)) ? "nothing" : "no_claim");
            return;
        }
        long[] at = new long[targets.size()];
        for (int i = 0; i < at.length; i++) at[i] = targets.get(i).asLong();
        BuildingJobs.start(sp, level, at, new int[at.length], new BlockState[] {state}, creative);
    }

    public static Settings resize(Player p, Settings s, int w, int h, int range) {
        int max = NuclearConfig.value(NuclearConfig.BUILDING_TOOL_MAX_BUILD), maxRange = NuclearConfig.value(NuclearConfig.BUILDING_TOOL_MAX_RANGE);
        return fit(p, new Settings(s.mode(), s.lock(), s.rot(), s.mirror(), Math.max(1, Math.min(max, w)), Math.max(1, Math.min(max, h)), s.kind(),
                Math.max(1, Math.min(maxRange, range)), s.block(), s.anim(), s.solid()));
    }

    private static void corner(ServerPlayer sp, ServerLevel level, ItemStack stack, BlockPos pos, boolean end) {
        stack.set((end ? ToolRegistry.BUILDING_CORNER2 : ToolRegistry.BUILDING_CORNER).get(), pos.immutable());
        BlockPos a = corner(stack), b = corner2(stack);
        if (a == null || b == null) {
            msg(sp, end ? "corner2" : "corner", pos.getX(), pos.getY(), pos.getZ());
            return;
        }
        copyArea(sp, level, stack, a, b);
    }

    public static void copyArea(ServerPlayer sp, ServerLevel level, ItemStack stack, BlockPos first, BlockPos pos) {
        int max = cap(sp, NuclearConfig.value(NuclearConfig.BUILDING_TOOL_MAX_SIZE), NuclearConfig.BUILDING_TOOL_SURVIVAL_COPY);
        stack.set(ToolRegistry.BUILDING_CORNER.get(), first.immutable());
        stack.set(ToolRegistry.BUILDING_CORNER2.get(), pos.immutable());
        BlockPos lo = BlockPos.min(first, pos), hi = BlockPos.max(first, pos);
        int sx = hi.getX() - lo.getX() + 1, sy = hi.getY() - lo.getY() + 1, sz = hi.getZ() - lo.getZ() + 1;
        if (sx > max || sy > max || sz > max) {
            msg(sp, "too_big", sx, sy, sz, max);
            return;
        }
        if (!level.hasChunksAt(lo, hi)) {
            msg(sp, "unloaded");
            return;
        }
        List<BlockState> palette = new ArrayList<>();
        Map<BlockState, Integer> ids = new HashMap<>();
        int[] cells = new int[sx * sy * sz];
        int count = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
            p.set(lo.getX() + x, lo.getY() + y, lo.getZ() + z);
            BlockState st = level.getBlockState(p);
            int i = (y * sz + z) * sx + x;
            if (!copyable(level, p, st)) {
                cells[i] = -1;
                continue;
            }
            cells[i] = ids.computeIfAbsent(placeable(st), k -> {
                palette.add(k);
                return palette.size() - 1;
            });
            count++;
        }
        if (count == 0) {
            msg(sp, "copy_empty");
            return;
        }
        BuildingStore store = BuildingStore.get(sp.server);
        BuildingInfo old = info(stack);
        if (old != null) store.remove(old.id());
        UUID id = UUID.randomUUID();
        store.put(id, new BuildingTemplate(List.copyOf(palette), sx, sy, sz, cells));
        stack.set(ToolRegistry.BUILDING_TEMPLATE.get(), new BuildingInfo(id, sx, sy, sz, count));
        msg(sp, "copied", count);
    }

    public static java.util.Map<String, BuildingInfo> slots(ItemStack stack) {
        return stack.getOrDefault(ToolRegistry.BUILDING_SLOTS.get(), java.util.Map.of());
    }

    static void saveSlot(ServerPlayer sp, ItemStack stack, int slot) {
        BuildingInfo cur = info(stack);
        BuildingStore store = BuildingStore.get(sp.server);
        BuildingTemplate t = cur == null ? null : store.get(cur.id());
        if (t == null) {
            msg(sp, "no_template");
            return;
        }
        Map<String, BuildingInfo> map = new HashMap<>(slots(stack));
        BuildingInfo old = map.get(Integer.toString(slot));
        if (old != null) store.remove(old.id());
        UUID id = UUID.randomUUID();
        store.put(id, t);
        map.put(Integer.toString(slot), new BuildingInfo(id, cur.sx(), cur.sy(), cur.sz(), cur.count()));
        stack.set(ToolRegistry.BUILDING_SLOTS.get(), Map.copyOf(map));
        msg(sp, "slot_saved", slot + 1);
    }

    static void loadSlot(ServerPlayer sp, ItemStack stack, int slot) {
        BuildingInfo saved = slots(stack).get(Integer.toString(slot));
        BuildingStore store = BuildingStore.get(sp.server);
        BuildingTemplate t = saved == null ? null : store.get(saved.id());
        if (t == null) {
            msg(sp, "slot_empty", slot + 1);
            return;
        }
        BuildingInfo old = info(stack);
        if (old != null) store.remove(old.id());
        UUID id = UUID.randomUUID();
        store.put(id, t);
        stack.set(ToolRegistry.BUILDING_TEMPLATE.get(), new BuildingInfo(id, saved.sx(), saved.sy(), saved.sz(), saved.count()));
        msg(sp, "slot_loaded", slot + 1);
    }

    public static void clearTemplate(ServerPlayer sp, ItemStack stack) {
        BuildingInfo old = info(stack);
        if (old == null) return;
        BuildingStore.get(sp.server).remove(old.id());
        stack.remove(ToolRegistry.BUILDING_TEMPLATE.get());
        msg(sp, "template_cleared");
    }

    public static boolean copyable(Level level, BlockPos p, BlockState st) {
        if (st.isAir() || st.getBlock() instanceof LiquidBlock || st.getBlock().asItem() == Items.AIR) return false;
        return st.getDestroySpeed(level, p) >= 0;
    }

    public static BlockPos pastePos(BlockPos anchor, Settings s, BlockPos rel) {
        return anchor.offset(NanoGadget.transform(rel, s.rot(), s.mirror()));
    }

    public static void paste(ServerPlayer sp, ServerLevel level, ItemStack stack, Settings s, BlockPos anchor) {
        BuildingInfo info = info(stack);
        BuildingTemplate t = info == null ? null : BuildingStore.get(sp.server).get(info.id());
        if (t == null) {
            msg(sp, "no_template");
            return;
        }
        if (BuildingJobs.busy(sp)) {
            msg(sp, "busy");
            return;
        }
        int max = cap(sp, Integer.MAX_VALUE, NuclearConfig.BUILDING_TOOL_SURVIVAL_COPY);
        if (t.sx > max || t.sy > max || t.sz > max) {
            msg(sp, "too_big", t.sx, t.sy, t.sz, max);
            return;
        }
        BlockState[] turned = new BlockState[t.palette.size()];
        for (int i = 0; i < turned.length; i++) turned[i] = NanoGadget.transform(t.palette.get(i), s.rot(), s.mirror());
        LongArrayList pos = new LongArrayList();
        IntArrayList idx = new IntArrayList();
        Map<Item, Integer> need = new LinkedHashMap<>();
        int[] costs = new int[turned.length];
        for (int i = 0; i < turned.length; i++) costs[i] = cost(turned[i]);
        for (int y = 0; y < t.sy; y++) for (int z = 0; z < t.sz; z++) for (int x = 0; x < t.sx; x++) {
            int i = t.index(x, y, z);
            if (i < 0) continue;
            BlockPos p = pastePos(anchor, s, new BlockPos(x, y, z));
            if (!level.isLoaded(p) || level.isOutsideBuildHeight(p)) {
                msg(sp, "unloaded");
                return;
            }
            if (!level.getBlockState(p).canBeReplaced()) continue;
            if (!claimed(sp, level, p)) {
                msg(sp, "no_claim");
                return;
            }
            pos.add(p.asLong());
            idx.add(i);
            need.merge(turned[i].getBlock().asItem(), costs[i], Integer::sum);
        }
        if (pos.isEmpty()) {
            msg(sp, "nothing");
            return;
        }
        boolean creative = sp.getAbilities().instabuild;
        if (!creative) {
            for (Map.Entry<Item, Integer> n : need.entrySet()) {
                int missing = n.getValue() - count(sp.getInventory(), n.getKey());
                if (missing > 0) {
                    msg(sp, "missing", missing, Component.translatable(n.getKey().getDescriptionId()));
                    return;
                }
            }
        }
        if (!powered(sp, pos.size())) return;
        stack.remove(ToolRegistry.BUILDING_ANCHOR.get());
        BuildingJobs.start(sp, level, pos.toLongArray(), idx.toIntArray(), turned, creative);
    }

    public static BlockState placeable(BlockState st) {
        st = fresh(st);
        return st.hasProperty(BlockStateProperties.WATERLOGGED) ? st.setValue(BlockStateProperties.WATERLOGGED, false) : st;
    }

    public static BlockState fresh(BlockState st) {
        if (st.getBlock() instanceof AbstractCauldronBlock) return Blocks.CAULDRON.defaultBlockState();
        if (st.hasProperty(BlockStateProperties.BERRIES)) st = st.setValue(BlockStateProperties.BERRIES, false);
        for (Property<?> p : st.getProperties()) {
            if (p instanceof IntegerProperty ip && RESET.contains(p.getName())) st = st.setValue(ip, java.util.Collections.min(ip.getPossibleValues()));
        }
        return st;
    }

    public static int cost(BlockState st) {
        if (st.hasProperty(BlockStateProperties.SLAB_TYPE) && st.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE) return 2;
        for (IntegerProperty p : COUNTED) if (st.hasProperty(p)) return st.getValue(p);
        if (st.getBlock() instanceof MultifaceBlock) return Math.max(1, MultifaceBlock.availableFaces(st).size());
        return 1;
    }

    public static int refund(BlockState st, boolean paid) {
        if (st.hasProperty(BlockStateProperties.BITES) && st.getValue(BlockStateProperties.BITES) > 0) return 0;
        return !paid && (st.is(Blocks.BUDDING_AMETHYST) || st.is(Blocks.REINFORCED_DEEPSLATE) || st.is(Blocks.POWDER_SNOW)) ? 0 : cost(st);
    }

    static boolean place(ServerPlayer sp, ServerLevel level, BlockPos pos, BlockState st, boolean creative, boolean erased) {
        Item item = item(st);
        int cost = erased ? refund(st, false) : cost(st);
        BlockState cur = level.getBlockState(pos);
        if (!cur.canBeReplaced() || !sp.mayBuild() || !level.mayInteract(sp, pos) || !st.canSurvive(level, pos)
                || !level.isUnobstructed(st, pos, CollisionContext.of(sp))) {
            return false;
        }
        if (!creative && count(sp.getInventory(), item) < cost) return false;
        BlockSnapshot snap = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, st, 3)) return false;
        BlockEvent.EntityPlaceEvent ev = new BlockEvent.EntityPlaceEvent(snap, level.getBlockState(pos.below()), sp);
        NeoForge.EVENT_BUS.post(ev);
        if (ev.isCanceled()) {
            snap.restore();
            return false;
        }
        if (!creative) {
            take(sp.getInventory(), item, cost);
            if (fluid(st)) {
                ItemStack empty = new ItemStack(Items.BUCKET, cost);
                if (!sp.getInventory().add(empty)) sp.drop(empty, false);
            }
        }
        return true;
    }

    static boolean unplace(ServerPlayer sp, ServerLevel level, BlockPos pos, BlockState st, boolean creative, boolean erase) {
        if (!level.isLoaded(pos)) return false;
        BlockState cur = level.getBlockState(pos);
        if (!(cur.is(st.getBlock()) || st.is(BlockTags.DIRT) && cur.is(BlockTags.DIRT)) || !sp.mayBuild() || !level.mayInteract(sp, pos)) return false;
        BlockEvent.BreakEvent ev = new BlockEvent.BreakEvent(level, pos, cur, sp);
        NeoForge.EVENT_BUS.post(ev);
        if (ev.isCanceled() || !(fluid(cur) ? level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3) : level.removeBlock(pos, false))) return false;
        if (!creative && (!fluid(cur) || count(sp.getInventory(), Items.BUCKET) > 0)) {
            if (fluid(cur)) take(sp.getInventory(), Items.BUCKET, 1);
            ItemStack back = new ItemStack(item(st), refund(cur, !erase));
            if (!sp.getInventory().add(back)) sp.drop(back, false);
        }
        return true;
    }

    public static int count(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item) && s.getComponentsPatch().isEmpty()) n += s.getCount();
        }
        return n;
    }

    public static void take(Inventory inv, Item item, int n) {
        for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item) && s.getComponentsPatch().isEmpty()) {
                int k = Math.min(n, s.getCount());
                s.shrink(k);
                n -= k;
            }
        }
    }

    static void done(ServerPlayer sp, ServerLevel level, BlockPos pos, BlockState st, int placed, boolean undo, boolean erase) {
        if (placed <= 0) {
            msg(sp, "nothing");
            return;
        }
        level.playSound(null, pos, undo != erase ? st.getSoundType().getBreakSound() : st.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0f, 1.0f);
        msg(sp, undo ? "undone" : erase ? "erased" : "placed", placed);
    }

    static void msg(ServerPlayer sp, String key, Object... args) {
        sp.displayClientMessage(Component.translatable("message.nuclearsq.building_tool." + key, args), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        Settings s = settings(stack);
        tip.add(Component.translatable("gui.nuclearsq.building_tool.tooltip_mode", Component.translatable("gui.nuclearsq.building_tool.mode." + s.mode()))
                .withStyle(ChatFormatting.GOLD));
        if (isBarVisible(stack)) tip.add(Component.translatable("tooltip.nuclearsq.wifi.energy", StorageFormat.count(energy(stack)), StorageFormat.count(capacity()))
                .withStyle(ChatFormatting.AQUA));
        BuildingInfo t = info(stack);
        if (t != null) tip.add(Component.translatable("gui.nuclearsq.building_tool.tooltip_template", t.sx(), t.sy(), t.sz()).withStyle(ChatFormatting.GRAY));
    }
}
