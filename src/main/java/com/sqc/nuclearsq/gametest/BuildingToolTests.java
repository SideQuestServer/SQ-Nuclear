package com.sqc.nuclearsq.gametest;

import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.storage.StorageRegistry;
import com.sqc.nuclearsq.storage.WifiAdapterBlockEntity;
import com.sqc.nuclearsq.tool.BuildingInfo;
import com.sqc.nuclearsq.tool.BuildingJobs;
import com.sqc.nuclearsq.tool.BuildingStore;
import com.sqc.nuclearsq.tool.BuildingTemplate;
import com.sqc.nuclearsq.tool.BuildingToolItem;
import com.sqc.nuclearsq.tool.ToolRegistry;
import com.sqc.nuclearsq.tool.ToolbenchBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class BuildingToolTests {
    private BuildingToolTests() {}

    private static final String FLOOR = "floor";

    private static ServerPlayer player(GameTestHelper h, ItemStack tool) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "nsq_building"));
        BlockPos at = h.absolutePos(new BlockPos(0, 3, 0));
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        p.getAbilities().instabuild = false;
        p.getInventory().clearContent();
        BuildingToolItem.setEnergy(tool, BuildingToolItem.capacity());
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return p;
    }

    private static void click(GameTestHelper h, ServerPlayer p, BlockPos rel, boolean shift) {
        BlockPos abs = h.absolutePos(rel);
        p.setShiftKeyDown(shift);
        ItemStack tool = p.getMainHandItem();
        tool.getItem().onItemUseFirst(tool, new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
        p.setShiftKeyDown(false);
    }

    private static int count(ServerPlayer p, Item item) {
        return BuildingToolItem.count(p.getInventory(), item);
    }

    @GameTest(template = FLOOR, batch = "building_tool_build", timeoutTicks = 40)
    public static void columnBuildsPickedBlockAndUndoReturnsIt(GameTestHelper h) {
        BlockPos base = new BlockPos(2, 3, 2);
        for (int y = 1; y <= 3; y++) h.setBlock(base.above(y), Blocks.AIR);
        h.setBlock(base, Blocks.STONE);
        h.setBlock(base.north(), Blocks.GLASS);
        ItemStack tool = new ItemStack(ToolRegistry.BUILDING_TOOL.get());
        BuildingToolItem.set(tool, new BuildingToolItem.Settings(BuildingToolItem.BUILD, BuildingToolItem.ALL, 0, false, 9, 9, BuildingToolItem.V_COLUMN, 3, Optional.empty()));
        ServerPlayer p = player(h, tool);
        click(h, p, base.north(), true);
        if (BuildingToolItem.settings(tool).block().map(BlockState::getBlock).orElse(null) != Blocks.GLASS) throw new GameTestAssertException("Shift + Rechtsklick hat Glas nicht gewaehlt");
        p.getInventory().add(new ItemStack(Items.GLASS, 2));
        click(h, p, base, false);
        h.runAfterDelay(3, () -> {
            boolean built = h.getBlockState(base.above()).is(Blocks.GLASS) && h.getBlockState(base.above(2)).is(Blocks.GLASS) && h.getBlockState(base.above(3)).isAir();
            int left = count(p, Items.GLASS);
            BuildingJobs.undo(p);
            h.runAfterDelay(3, () -> {
                boolean gone = h.getBlockState(base.above()).isAir() && h.getBlockState(base.above(2)).isAir();
                int back = count(p, Items.GLASS);
                if (!built || left != 0) throw new GameTestAssertException("Saeule nicht gebaut: " + built + ", Glas uebrig " + left);
                if (!gone || back != 2) throw new GameTestAssertException("Rueckgaengig: weg " + gone + ", Glas zurueck " + back);
                h.succeed();
            });
        });
    }

    @GameTest(template = FLOOR, batch = "building_tool_copy", timeoutTicks = 40)
    public static void copyByStartAndEndPastesAtFullCost(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 3, 1), b = new BlockPos(2, 3, 2);
        for (BlockPos q : BlockPos.betweenClosed(a, b.above())) h.setBlock(q, Blocks.AIR);
        h.setBlock(a, Blocks.STONE);
        h.setBlock(new BlockPos(2, 3, 1), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE));
        h.setBlock(new BlockPos(1, 3, 2), Blocks.LAVA_CAULDRON);
        ItemStack tool = new ItemStack(ToolRegistry.BUILDING_TOOL.get());
        BuildingToolItem.set(tool, BuildingToolItem.Settings.DEFAULT.withMode(BuildingToolItem.COPY));
        ServerPlayer p = player(h, tool);
        click(h, p, a, false);
        if (BuildingToolItem.info(tool) != null) throw new GameTestAssertException("Kopie schon nach dem Start");
        click(h, p, b, true);
        BuildingInfo info = BuildingToolItem.info(tool);
        BuildingTemplate t = info == null ? null : BuildingStore.get(h.getLevel().getServer()).get(info.id());
        if (t == null || info.count() != 3 || t.palette.contains(Blocks.LAVA_CAULDRON.defaultBlockState()) || !t.palette.contains(Blocks.CAULDRON.defaultBlockState())) {
            throw new GameTestAssertException("Kopie falsch: " + (info == null ? "keine" : info.count() + " Bloecke"));
        }
        BuildingToolItem.set(tool, BuildingToolItem.settings(tool).withMode(BuildingToolItem.PASTE));
        p.getInventory().add(new ItemStack(Items.STONE, 1));
        p.getInventory().add(new ItemStack(Items.CAULDRON, 1));
        p.getInventory().add(new ItemStack(Items.SMOOTH_STONE_SLAB, 1));
        click(h, p, a, false);
        h.runAfterDelay(10, () -> {
            boolean none = h.getBlockState(a.above()).isAir();
            p.getInventory().add(new ItemStack(Items.SMOOTH_STONE_SLAB, 1));
            click(h, p, a, false);
            h.runAfterDelay(3, () -> {
                boolean all = h.getBlockState(a.above()).is(Blocks.STONE) && h.getBlockState(new BlockPos(2, 4, 1)).is(Blocks.SMOOTH_STONE_SLAB)
                        && h.getBlockState(new BlockPos(1, 4, 2)).is(Blocks.CAULDRON);
                int slabs = count(p, Items.SMOOTH_STONE_SLAB);
                if (!none) throw new GameTestAssertException("Mit einer Stufe zu wenig wurde trotzdem gebaut");
                if (!all || slabs != 0) throw new GameTestAssertException("Einfuegen: gesetzt " + all + ", Stufen uebrig " + slabs);
                h.succeed();
            });
        });
    }

    @GameTest(template = FLOOR, batch = "building_tool_faces", timeoutTicks = 40)
    public static void lichenCostsPerFaceAndVinesComeWithoutBerries(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 4, 4), b = a.east();
        for (int z = 4; z <= 8; z += 4) for (int x = 1; x <= 2; x++) {
            h.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
            h.setBlock(new BlockPos(x, 4, z), Blocks.AIR);
            h.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
        }
        h.setBlock(a, Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.DOWN, true).setValue(BlockStateProperties.UP, true));
        h.setBlock(b, Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, true));
        ItemStack tool = new ItemStack(ToolRegistry.BUILDING_TOOL.get());
        ServerPlayer p = player(h, tool);
        p.getInventory().add(new ItemStack(Items.GLOW_LICHEN, 4));
        p.getInventory().add(new ItemStack(Items.GLOW_BERRIES, 4));
        BuildingToolItem.copyArea(p, h.getLevel(), tool, h.absolutePos(a), h.absolutePos(b));
        BuildingToolItem.paste(p, h.getLevel(), tool, BuildingToolItem.settings(tool), h.absolutePos(a.south(4)));
        h.runAfterDelay(4, () -> {
            int lichen = count(p, Items.GLOW_LICHEN), berries = count(p, Items.GLOW_BERRIES);
            boolean bare = h.getBlockState(b.south(4)) == Blocks.CAVE_VINES.defaultBlockState();
            BuildingJobs.undo(p);
            h.runAfterDelay(4, () -> {
                if (lichen != 2 || berries != 3 || !bare) throw new GameTestAssertException("Uebrig: " + lichen + " Leuchtflechten, " + berries + " Leuchtbeeren, ohne Beeren " + bare);
                if (count(p, Items.GLOW_LICHEN) != 4 || count(p, Items.GLOW_BERRIES) != 4) throw new GameTestAssertException("Rueckgaengig: " + count(p, Items.GLOW_LICHEN) + " Leuchtflechten, " + count(p, Items.GLOW_BERRIES) + " Leuchtbeeren");
                h.succeed();
            });
        });
    }

    @GameTest(template = FLOOR, batch = "building_tool_round", timeoutTicks = 20)
    public static void roundShapesHaveExpectedSize(GameTestHelper h) {
        BlockPos base = new BlockPos(7, 3, 7);
        for (BlockPos q : BlockPos.betweenClosed(base.offset(-2, 0, -2), base.offset(2, 4, 2))) h.setBlock(q, Blocks.AIR);
        h.setBlock(base, Blocks.STONE);
        ServerPlayer p = player(h, new ItemStack(ToolRegistry.BUILDING_TOOL.get()));
        int[] kinds = {BuildingToolItem.CIRCLE, BuildingToolItem.DISC, BuildingToolItem.SPHERE}, want = {9, 9, 18};
        for (int i = 0; i < kinds.length; i++) {
            BuildingToolItem.Settings s = new BuildingToolItem.Settings(BuildingToolItem.BUILD, BuildingToolItem.ALL, 0, false, 9, 9, kinds[i], 1, Optional.empty());
            int n = BuildingToolItem.buildTargets(h.getLevel(), p, h.absolutePos(base), Direction.UP, s, 1000).size();
            if (n != want[i]) throw new GameTestAssertException("Bau-Art " + kinds[i] + ": " + n + " statt " + want[i]);
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "building_tool_sphere", timeoutTicks = 40)
    public static void heldClickBuildsOneSphereAndUndoRemovesIt(GameTestHelper h) {
        BlockPos base = new BlockPos(7, 3, 7);
        Iterable<BlockPos> area = BlockPos.betweenClosed(base.offset(-4, 0, -4), base.offset(4, 8, 4));
        for (BlockPos q : area) h.setBlock(q, Blocks.AIR);
        h.setBlock(base, Blocks.STONE);
        ItemStack tool = new ItemStack(ToolRegistry.BUILDING_TOOL.get());
        BuildingToolItem.set(tool, new BuildingToolItem.Settings(BuildingToolItem.BUILD, BuildingToolItem.ALL, 0, false, 9, 9, BuildingToolItem.SPHERE, 3, Optional.empty()));
        ServerPlayer p = player(h, tool);
        p.getInventory().add(new ItemStack(Items.STONE, 64));
        p.getInventory().add(new ItemStack(Items.STONE, 64));
        p.getInventory().add(new ItemStack(Items.STONE, 64));
        click(h, p, base, false);
        h.runAfterDelay(4, () -> {
            int built = 128 + 64 - count(p, Items.STONE);
            if (built <= 0) throw new GameTestAssertException("Kugel nicht gebaut");
            click(h, p, base.above(), false);
            h.runAfterDelay(4, () -> {
                if (128 + 64 - count(p, Items.STONE) != built) throw new GameTestAssertException("Gehaltener Klick hat ein zweites Mal gebaut");
                BuildingJobs.undo(p);
                h.runAfterDelay(4, () -> {
                    for (BlockPos q : area) if (!q.equals(base) && !h.getBlockState(q).isAir()) throw new GameTestAssertException("Rest nach Rueckgaengig bei " + q);
                    if (count(p, Items.STONE) != 192) throw new GameTestAssertException("Bloecke nicht zurueck: " + count(p, Items.STONE));
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = FLOOR, batch = "building_tool_cooldown", timeoutTicks = 20)
    public static void cooldownBlocksActionsInsideTheWindow(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        boolean first = BuildingJobs.ready(id, 100, 10), spam = BuildingJobs.ready(id, 105, 10), later = BuildingJobs.ready(id, 110, 10), off = BuildingJobs.ready(id, 110, 0);
        if (!first || spam || !later || !off) throw new GameTestAssertException("Abklingzeit: " + first + " " + spam + " " + later + " " + off);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "building_tool_power", timeoutTicks = 60)
    public static void buildingUsesPowerAndStopsWhenEmpty(GameTestHelper h) {
        BlockPos base = new BlockPos(2, 3, 2);
        for (int y = 1; y <= 5; y++) h.setBlock(base.above(y), Blocks.AIR);
        h.setBlock(base, Blocks.STONE);
        ItemStack tool = new ItemStack(ToolRegistry.BUILDING_TOOL.get());
        BuildingToolItem.set(tool, new BuildingToolItem.Settings(BuildingToolItem.BUILD, BuildingToolItem.ALL, 0, false, 9, 9, BuildingToolItem.V_COLUMN, 5, Optional.empty()));
        ServerPlayer p = player(h, tool);
        int fe = NuclearConfig.value(NuclearConfig.BUILDING_TOOL_ENERGY_PER_BLOCK);
        BuildingToolItem.setEnergy(tool, 3 * fe + fe / 2);
        p.getInventory().add(new ItemStack(Items.STONE, 5));
        click(h, p, base, false);
        h.runAfterDelay(10, () -> {
            if (!h.getBlockState(base.above(3)).is(Blocks.STONE) || !h.getBlockState(base.above(4)).isAir()) throw new GameTestAssertException("Strom fuer 3 Bloecke hat nicht genau 3 gebaut");
            if (BuildingToolItem.energy(tool) != fe / 2 || count(p, Items.STONE) != 2) throw new GameTestAssertException("Rest " + BuildingToolItem.energy(tool) + " FE, " + count(p, Items.STONE) + " Stein");
            click(h, p, base.above(3), false);
            h.runAfterDelay(10, () -> {
                if (!h.getBlockState(base.above(4)).isAir()) throw new GameTestAssertException("Ohne Strom gebaut");
                BuildingToolItem.set(tool, BuildingToolItem.settings(tool).withMode(BuildingToolItem.ERASE));
                click(h, p, base.above(3), false);
                BuildingJobs.undo(p);
                h.runAfterDelay(10, () -> {
                    if (!h.getBlockState(base.above()).isAir() || count(p, Items.STONE) != 5) throw new GameTestAssertException("Rueckgaengig ohne Strom geht nicht");
                    BuildingJobs.redo(p);
                    h.runAfterDelay(3, () -> {
                        if (!h.getBlockState(base.above()).isAir()) throw new GameTestAssertException("Wiederholen ohne Strom gebaut");
                        var cap = tool.getCapability(Capabilities.EnergyStorage.ITEM);
                        if (cap == null || cap.receiveEnergy(1000, false) != 1000 || cap.extractEnergy(1000, true) != 0) throw new GameTestAssertException("Laden am Item geht nicht");
                        if (BuildingToolItem.energy(tool) != fe / 2 + 1000) throw new GameTestAssertException("Ladung falsch: " + BuildingToolItem.energy(tool));
                        h.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = FLOOR, batch = "building_tool_survival", timeoutTicks = 20)
    public static void survivalSizesAreCapped(GameTestHelper h) {
        ItemStack tool = new ItemStack(ToolRegistry.BUILDING_TOOL.get());
        ServerPlayer p = player(h, tool);
        int max = NuclearConfig.value(NuclearConfig.BUILDING_TOOL_SURVIVAL_BUILD), copy = NuclearConfig.value(NuclearConfig.BUILDING_TOOL_SURVIVAL_COPY);
        for (int kind = 0; kind < BuildingToolItem.KINDS; kind++) {
            if (kind == BuildingToolItem.FREE || kind == BuildingToolItem.LINE || kind == BuildingToolItem.FILL || kind == BuildingToolItem.TO_ME) continue;
            BuildingToolItem.Settings s = BuildingToolItem.resize(p, new BuildingToolItem.Settings(BuildingToolItem.ERASE, BuildingToolItem.ALL, 0, false, 9, 9, kind, 5, Optional.empty()), 1024, 1024, 64);
            int side = kind == BuildingToolItem.SURFACE ? s.w() : kind >= BuildingToolItem.CIRCLE ? 2 * s.range() + 1 : s.range();
            if (side > max || side < max - 1) throw new GameTestAssertException("Bau-Art " + kind + " im Ueberleben " + side + " statt " + max);
        }
        BuildingToolItem.Settings big = new BuildingToolItem.Settings(BuildingToolItem.BUILD, BuildingToolItem.ALL, 0, false, 500, 500, BuildingToolItem.SURFACE, 32, Optional.empty());
        p.getAbilities().instabuild = true;
        if (!BuildingToolItem.fit(p, big).equals(big)) throw new GameTestAssertException("Kreativ wird begrenzt");
        BlockPos lo = h.absolutePos(new BlockPos(2, 3, 2));
        h.getLevel().setBlockAndUpdate(lo, Blocks.STONE.defaultBlockState());
        BuildingToolItem.copyArea(p, h.getLevel(), tool, lo, lo.above(copy));
        BuildingInfo made = BuildingToolItem.info(tool);
        p.getAbilities().instabuild = false;
        if (made == null) throw new GameTestAssertException("Kreativ kopiert nicht " + (copy + 1) + " hoch");
        BuildingToolItem.paste(p, h.getLevel(), tool, BuildingToolItem.settings(tool), lo.above());
        if (BuildingJobs.busy(p)) throw new GameTestAssertException("Zu grosse Kopie im Ueberleben eingefuegt");
        BuildingToolItem.clearTemplate(p, tool);
        BuildingToolItem.copyArea(p, h.getLevel(), tool, lo, lo.above(copy));
        if (BuildingToolItem.info(tool) != null) throw new GameTestAssertException("Zu grosser Bereich im Ueberleben kopiert");
        BuildingToolItem.copyArea(p, h.getLevel(), tool, lo, lo.above(copy - 1));
        if (BuildingToolItem.info(tool) == null) throw new GameTestAssertException("Erlaubter Bereich nicht kopiert");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "building_tool_charge", timeoutTicks = 20)
    public static void wifiAdapterChargesTheTool(GameTestHelper h) {
        ItemStack tool = new ItemStack(ToolRegistry.BUILDING_TOOL.get());
        ServerPlayer p = player(h, tool);
        BuildingToolItem.setEnergy(tool, 0);
        BlockPos at = h.absolutePos(new BlockPos(1, 3, 1));
        h.getLevel().setBlockAndUpdate(at, StorageRegistry.WIFI_ADAPTER.get().defaultBlockState());
        WifiAdapterBlockEntity a = WifiAdapterBlockEntity.at(h.getLevel(), at);
        while (a.energy().receiveEnergy(100_000, false) > 0) ;
        h.getLevel().addFreshEntity(p);
        h.runAfterDelay(12, () -> {
            p.discard();
            int got = BuildingToolItem.energy(tool);
            if (got < BuildingToolItem.FIELD_RATE * 10) throw new GameTestAssertException("Adapter laedt das Werkzeug nicht: " + got);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "building_tool_plain", timeoutTicks = 20)
    public static void onlyPlainItemsAreMaterial(GameTestHelper h) {
        ServerPlayer p = player(h, new ItemStack(ToolRegistry.BUILDING_TOOL.get()));
        ItemStack named = new ItemStack(Items.STONE, 5), box = new ItemStack(Items.SHULKER_BOX);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("x"));
        box.set(net.minecraft.core.component.DataComponents.CONTAINER,
                net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(new ItemStack(Items.DIAMOND))));
        p.getInventory().add(named.copy());
        p.getInventory().add(box.copy());
        p.getInventory().add(new ItemStack(Items.STONE, 2));
        int stone = BuildingToolItem.count(p.getInventory(), Items.STONE), boxes = BuildingToolItem.count(p.getInventory(), Items.SHULKER_BOX);
        if (stone != 2 || boxes != 0) throw new GameTestAssertException("Zaehlt " + stone + " Stein und " + boxes + " Kisten");
        BuildingToolItem.take(p.getInventory(), Items.STONE, 3);
        BuildingToolItem.take(p.getInventory(), Items.SHULKER_BOX, 1);
        if (!p.getInventory().contains(s -> ItemStack.matches(s, named)) || !p.getInventory().contains(s -> ItemStack.matches(s, box)))
            throw new GameTestAssertException("Benannter Stein oder gefuellte Kiste verbraucht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "building_tool_harvest", timeoutTicks = 60)
    public static void eraseUndoBringsNoHarvestBack(GameTestHelper h) {
        ServerPlayer p = player(h, new ItemStack(ToolRegistry.BUILDING_TOOL.get()));
        BlockState[] full = {Blocks.COMPOSTER.defaultBlockState().setValue(BlockStateProperties.LEVEL_COMPOSTER, 8),
                Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3),
                Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, true)};
        long[] pos = new long[full.length];
        int[] idx = new int[full.length];
        for (int i = 0; i < full.length; i++) {
            BlockPos rel = new BlockPos(2 + 2 * i, 4, 4);
            h.setBlock(rel.below(), Blocks.GRASS_BLOCK);
            if (i == 2) h.setBlock(rel.above(), Blocks.STONE);
            h.setBlock(rel, full[i]);
            pos[i] = h.absolutePos(rel).asLong();
            idx[i] = i;
        }
        BuildingJobs.erase(p, h.getLevel(), pos.clone(), idx, full, false);
        h.runAfterDelay(20, () -> {
            for (BlockState st : full) if (count(p, st.getBlock().asItem()) != 1) throw new GameTestAssertException("Abreissen gibt nicht 1 " + st.getBlock());
            BuildingJobs.undo(p);
            h.runAfterDelay(20, () -> {
                for (int i = 0; i < full.length; i++) {
                    BlockState now = h.getLevel().getBlockState(BlockPos.of(pos[i]));
                    if (now != BuildingToolItem.fresh(full[i]) || count(p, now.getBlock().asItem()) != 0) throw new GameTestAssertException("Rueckgaengig bringt " + now);
                }
                h.succeed();
            });
        });
    }

    @GameTest(template = FLOOR, batch = "building_tool_bench", timeoutTicks = 20)
    public static void toolbenchIsNotErased(GameTestHelper h) {
        ServerPlayer p = player(h, new ItemStack(ToolRegistry.BUILDING_TOOL.get()));
        BlockState bench = ToolRegistry.TOOLBENCH.get().defaultBlockState();
        for (BlockState st : new BlockState[]{bench, bench.setValue(ToolbenchBlock.SECOND, true)}) {
            if (BuildingToolItem.erasable(st)) throw new GameTestAssertException("Building Tool nimmt " + st);
        }
        if (!BuildingToolItem.erasable(Blocks.STONE.defaultBlockState())) throw new GameTestAssertException("Building Tool nimmt keinen Stein");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "building_tool_vanilla", timeoutTicks = 100)
    public static void eraseGivesOnlyWhatVanillaGives(GameTestHelper h) {
        ServerPlayer p = player(h, new ItemStack(ToolRegistry.BUILDING_TOOL.get()));
        BlockState[] st = {Blocks.CAKE.defaultBlockState().setValue(BlockStateProperties.BITES, 6), Blocks.CAKE.defaultBlockState(),
                Blocks.BUDDING_AMETHYST.defaultBlockState(), Blocks.REINFORCED_DEEPSLATE.defaultBlockState(), Blocks.POWDER_SNOW.defaultBlockState()};
        long[] pos = new long[st.length];
        int[] idx = new int[st.length];
        for (int i = 0; i < st.length; i++) {
            BlockPos rel = new BlockPos(1 + 2 * i, 4, 4);
            h.setBlock(rel.below(), Blocks.STONE);
            h.setBlock(rel, st[i]);
            pos[i] = h.absolutePos(rel).asLong();
            idx[i] = i;
        }
        BuildingJobs.erase(p, h.getLevel(), pos.clone(), idx, st, false);
        h.runAfterDelay(20, () -> {
            for (long at : pos) if (!h.getLevel().getBlockState(BlockPos.of(at)).isAir()) throw new GameTestAssertException("Nicht abgerissen");
            only(p, 1);
            BuildingJobs.undo(p);
            h.runAfterDelay(20, () -> {
                only(p, 0);
                int cakes = 0;
                for (int i = 0; i < st.length; i++) {
                    BlockState now = h.getLevel().getBlockState(BlockPos.of(pos[i]));
                    if (i > 1 && now != st[i]) throw new GameTestAssertException("Rueckgaengig bringt " + now + " statt " + st[i]);
                    if (now.is(Blocks.CAKE)) cakes++;
                }
                if (cakes != 1) throw new GameTestAssertException(cakes + " Kuchen statt 1 zurueck");
                BuildingJobs.redo(p);
                h.runAfterDelay(20, () -> {
                    only(p, 1);
                    h.succeed();
                });
            });
        });
    }

    private static void only(ServerPlayer p, int cakes) {
        if (count(p, Items.CAKE) != cakes) throw new GameTestAssertException(count(p, Items.CAKE) + " Kuchen statt " + cakes);
        for (Item it : new Item[]{Items.BUDDING_AMETHYST, Items.REINFORCED_DEEPSLATE, Items.POWDER_SNOW_BUCKET})
            if (count(p, it) != 0) throw new GameTestAssertException("Building Tool gibt " + it);
    }

    @GameTest(template = FLOOR, batch = "building_tool_cake", timeoutTicks = 80)
    public static void eatenCakeIsNotReturned(GameTestHelper h) {
        ServerPlayer p = player(h, new ItemStack(ToolRegistry.BUILDING_TOOL.get()));
        if (BuildingToolItem.placeable(Blocks.CAKE.defaultBlockState().setValue(BlockStateProperties.BITES, 3)) != Blocks.CAKE.defaultBlockState())
            throw new GameTestAssertException("Kopiert angebissenen Kuchen");
        BlockPos rel = new BlockPos(3, 4, 4);
        h.setBlock(rel.below(), Blocks.STONE);
        h.setBlock(rel, Blocks.STONE);
        p.getInventory().add(new ItemStack(Items.CAKE));
        BuildingJobs.replace(p, h.getLevel(), new long[]{h.absolutePos(rel).asLong()}, new int[]{0}, new BlockState[]{Blocks.STONE.defaultBlockState()}, Blocks.CAKE.defaultBlockState(), false);
        h.runAfterDelay(20, () -> {
            if (!h.getBlockState(rel).is(Blocks.CAKE) || count(p, Items.CAKE) != 0 || count(p, Items.STONE) != 1) throw new GameTestAssertException("Nicht ersetzt");
            h.setBlock(rel, Blocks.CAKE.defaultBlockState().setValue(BlockStateProperties.BITES, 5));
            BuildingJobs.undo(p);
            h.runAfterDelay(20, () -> {
                if (!h.getBlockState(rel).is(Blocks.STONE) || count(p, Items.CAKE) != 0) throw new GameTestAssertException("Gegessener Kuchen kommt zurueck");
                h.succeed();
            });
        });
    }
}
