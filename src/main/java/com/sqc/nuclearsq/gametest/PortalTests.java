package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataNet;
import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.portal.PortalBlock;
import com.sqc.nuclearsq.portal.PortalBlockEntity;
import com.sqc.nuclearsq.portal.PortalDataSource;
import com.sqc.nuclearsq.portal.PortalNetwork;
import com.sqc.nuclearsq.portal.PortalRegistry;
import com.sqc.nuclearsq.portal.PortalTunnel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class PortalTests {
    private PortalTests() {}

    private static PortalBlockEntity place(GameTestHelper h, BlockPos rel) {
        ServerLevel l = h.getLevel();
        BlockPos p = h.absolutePos(rel);
        BlockState s = PortalRegistry.PORTAL.get().defaultBlockState().setValue(PortalBlock.FACING, Direction.SOUTH);
        l.setBlock(p, s, 3);
        PortalRegistry.PORTAL.get().setPlacedBy(l, p, s, null, ItemStack.EMPTY);
        if (!(l.getBlockEntity(p) instanceof PortalBlockEntity be)) throw new GameTestAssertException("Kein Portal bei " + rel);
        return be;
    }

    private static boolean dialerSeesPortal(GameTestHelper h, BlockPos rel) {
        for (DataSource s : DataNet.scan(h.getLevel(), h.absolutePos(rel))) if (s instanceof PortalDataSource) return true;
        return false;
    }

    @GameTest(template = "floor", batch = "portal", timeoutTicks = 40)
    public static void newPortalGetsOwnAddressAndDialerNeedsCable(GameTestHelper h) {
        PortalBlockEntity a = place(h, new BlockPos(3, 1, 3));
        PortalBlockEntity b = place(h, new BlockPos(10, 1, 3));
        if (a.code() < 0 || b.code() < 0 || a.code() == b.code()) throw new GameTestAssertException("Adressen nicht eindeutig: " + a.code() + " / " + b.code());
        if (!PortalNetwork.valid(a.address()) || !PortalNetwork.valid(b.address())) throw new GameTestAssertException("Adresse ungueltig");
        long old = a.code();
        a.placed();
        if (a.code() == old) throw new GameTestAssertException("Neu gesetztes Portal behaelt die alte Adresse");
        PortalNetwork net = PortalNetwork.get(h.getLevel().getServer());
        if (!GlobalPos.of(h.getLevel().dimension(), a.getBlockPos()).equals(net.find(a.code())) || net.find(old) != null)
            throw new GameTestAssertException("Adressnetz nicht aktuell");
        BlockPos dialer = new BlockPos(3, 1, 6);
        h.setBlock(dialer, PortalRegistry.DIALER.get().defaultBlockState());
        if (dialerSeesPortal(h, dialer)) throw new GameTestAssertException("Wahlgeraet findet Portal ohne Datenkabel");
        BlockState cable = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "data_cable_sqc")).defaultBlockState();
        h.setBlock(new BlockPos(3, 1, 4), cable);
        h.setBlock(new BlockPos(3, 1, 5), cable);
        h.runAfterDelay(2, () -> {
            if (!dialerSeesPortal(h, dialer)) throw new GameTestAssertException("Wahlgeraet findet Portal am Datenkabel nicht");
            h.succeed();
        });
    }

    private static void charge(PortalBlockEntity be) {
        for (int i = 0; i < 40; i++) be.energyAccess().receiveEnergy(PortalBlockEntity.INPUT, false);
    }

    @GameTest(template = "floor", batch = "portal_dial", timeoutTicks = 400)
    public static void dialingOpensBothPortals(GameTestHelper h) {
        PortalBlockEntity a = place(h, new BlockPos(3, 1, 3));
        PortalBlockEntity b = place(h, new BlockPos(10, 1, 3));
        charge(a);
        a.dial(b.address());
        if (a.state() != PortalBlockEntity.DIALING) throw new GameTestAssertException("Waehlen startet nicht: " + a.state());
        if (b.state() != PortalBlockEntity.RINGING || b.stateStart() != a.stateStart()) throw new GameTestAssertException("Gegenportal waehlt nicht mit: " + b.state());
        for (int i = 0; i < PortalNetwork.LENGTH; i++) if (b.dialed()[i] != a.address()[i]) throw new GameTestAssertException("Gegenportal zeigt nicht die Anrufer-Symbole");
        if (PortalNetwork.validCode(36L * 36 * 36 * 36 * 36 * 7)) throw new GameTestAssertException("Alte 7-Symbol-Adresse gilt noch");
        h.runAfterDelay(PortalBlockEntity.DIAL_TICKS + 5, () -> {
            if (a.state() != PortalBlockEntity.OPEN) throw new GameTestAssertException("Anrufer nicht offen: " + a.state());
            if (b.state() != PortalBlockEntity.INCOMING) throw new GameTestAssertException("Gegenportal nicht offen: " + b.state());
            h.succeed();
        });
    }

    private static void walkThrough(GameTestHelper h, boolean back) {
        PortalBlockEntity a = place(h, new BlockPos(3, 1, 3));
        PortalBlockEntity b = place(h, new BlockPos(10, 1, 3));
        charge(a);
        a.dial(b.address());
        BlockPos from = (back ? b : a).getBlockPos(), to = (back ? a : b).getBlockPos();
        double x = from.getX() + 0.5, y = from.getY() + 1, z0 = from.getZ() + 3.5;
        int start = PortalBlockEntity.DIAL_TICKS + PortalBlockEntity.KAWOOSH + 2;
        Pig[] pig = new Pig[1];
        h.runAfterDelay(start, () -> {
            pig[0] = h.spawn(EntityType.PIG, h.relativeVec(new Vec3(x, y, z0)));
            pig[0].setNoAi(true);
            pig[0].setNoGravity(true);
            pig[0].setInvulnerable(true);
        });
        for (int i = 1; i <= 24; i++) {
            int k = i;
            h.runAfterDelay(start + k, () -> {
                Pig p = pig[0];
                if (Math.abs(p.getX() - x) > 3) return;
                p.moveTo(x, y, z0 - 0.25 * k, 180, 0);
                p.setOldPosAndRot();
            });
        }
        h.runAfterDelay(start + 30, () -> {
            Pig p = pig[0];
            if (!p.isAlive() || Math.abs(p.getX() - (to.getX() + 0.5)) > 1.5 || p.getZ() < to.getZ() + 0.5)
                throw new GameTestAssertException("Nicht teleportiert: " + p.position() + " " + p.getRemovalReason() + " Ziel " + to);
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "portal_walk", timeoutTicks = 400)
    public static void walkingThroughIsTeleported(GameTestHelper h) {
        walkThrough(h, false);
    }

    @GameTest(template = "floor", batch = "portal_walk_back", timeoutTicks = 400)
    public static void walkingThroughCalledPortalIsTeleportedBack(GameTestHelper h) {
        walkThrough(h, true);
    }

    @GameTest(template = "floor", batch = "portal_tunnel", timeoutTicks = 400)
    public static void miningWorldPortalAnswersWithoutPowerAndKeepsWayBack(GameTestHelper h) {
        if (PortalNetwork.TUNNEL != PortalNetwork.encode(new int[] {0, 1, 2, 3, 4}) || !PortalNetwork.validCode(PortalNetwork.TUNNEL))
            throw new GameTestAssertException("Feste Adresse falsch");
        if (PortalNetwork.METEOR != PortalNetwork.encode(new int[] {31, 32, 33, 34, 35}) || !PortalNetwork.validCode(PortalNetwork.METEOR) || !PortalNetwork.fixed(PortalNetwork.METEOR))
            throw new GameTestAssertException("Meteor-Adresse falsch");
        PortalBlockEntity a = place(h, new BlockPos(3, 1, 3));
        BlockPos bp = PortalTunnel.build(h.getLevel(), h.absolutePos(new BlockPos(10, 1, 3)));
        if (!(h.getLevel().getBlockEntity(bp) instanceof PortalBlockEntity b) || !b.base() || !b.formed()) throw new GameTestAssertException("Zielportal nicht gebaut");
        if (PortalNetwork.fixed(a.code()) || PortalNetwork.fixed(b.code())) throw new GameTestAssertException("Feste Adresse an Portal vergeben");
        if (b.stored() != 0) throw new GameTestAssertException("Zielportal hat Strom");
        BlockState frame = h.getLevel().getBlockState(bp.above(4));
        if (!frame.is(PortalRegistry.PORTAL.get()) || frame.getDestroyProgress(h.makeMockPlayer(GameType.SURVIVAL), h.getLevel(), bp.above(4)) != 0.0f)
            throw new GameTestAssertException("Zielportal zerbrechlich");
        charge(a);
        a.dial(b.address());
        h.runAfterDelay(PortalBlockEntity.DIAL_TICKS + 5, () -> {
            if (a.state() != PortalBlockEntity.OPEN) throw new GameTestAssertException("Anrufer nicht offen: " + a.state());
            if (b.state() != PortalBlockEntity.INCOMING) throw new GameTestAssertException("Zielportal nicht offen: " + b.state());
            if (b.book().stream().noneMatch(e -> e.code() == a.code())) throw new GameTestAssertException("Rueckweg fehlt im Adressbuch");
            a.close();
            b.dial(a.address());
            if (b.state() != PortalBlockEntity.DIALING) throw new GameTestAssertException("Zielportal waehlt ohne Strom nicht zurueck: " + b.state());
            h.succeed();
        });
    }
}
