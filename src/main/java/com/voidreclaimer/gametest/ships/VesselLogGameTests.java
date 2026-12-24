package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.EditVesselPayload;
import com.voidreclaimer.network.VesselCallsPayload;
import com.voidreclaimer.network.VesselLogPayload;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.identity.ShipRegistry;
import com.voidreclaimer.ship.identity.VesselRegister;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A vessel's log as a player opens and writes it ({@code ship/identity/VesselBlock}), and the name its transponder gives to others. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class VesselLogGameTests {
    /** Longer than a Helm waits between two looks at its vessel. */
    private static final int LOOK = 25;

    private VesselLogGameTests() {}

    private static void use(ServerLevel level, ServerPlayer player, BlockPos pos) {
        level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static EditVesselPayload name(BlockPos pos, String name) {
        return new EditVesselPayload(pos, Optional.of(name), Optional.empty());
    }

    private static EditVesselPayload transponder(BlockPos pos, boolean on) {
        return new EditVesselPayload(pos, Optional.empty(), Optional.of(on));
    }

    /** Sneaking, a use of the Helm opens the log and seats nobody; standing, it seats. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSneakUseOfTheHelmOpensTheLog(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_836_000, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY() + 1, pos.getZ() + 0.5);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel ship = ShipRegistryGameTests.ship(helper, level, pos, true);
            TestPlayers.Recorder sent = TestPlayers.record(player, VesselLogPayload.TYPE);
            helper.runAfterDelay(LOOK, () -> {
                VesselRegister.Entry entry = ShipRegistryGameTests.entry(helper, level, ship);
                BlockPos helm = ShipRegistryGameTests.helmOf(level, ship).getBlockPos();
                // In flight the sneak key is thrust down: only a click on a block of this tag still counts as a sneaking one.
                helper.assertTrue(com.voidreclaimer.flight.FlightSneakUse.sneakClicks(player, level.getBlockState(helm)), "in flight a sneaking click on the Helm is not one");
                player.setShiftKeyDown(true);
                use(level, player, helm);
                VesselLogPayload log = sent.lastSent(VesselLogPayload.class);
                boolean seated = player.isPassenger();
                player.setShiftKeyDown(false);
                use(level, player, helm);
                boolean then = player.isPassenger();
                int logs = sent.count(VesselLogPayload.class);
                player.stopRiding();
                ShipRegistryGameTests.remove(level, ship);
                TestPlayers.remove(player);
                helper.assertTrue(log != null && log.log().number() == entry.number() && log.name().equals(entry.name()) && log.transponder() && log.pos().equals(helm),
                        "the log sent is " + log + " for " + entry.registry());
                helper.assertTrue(!seated && then && logs == 1, "sneaking it seated: " + seated + ", standing: " + then + ", logs sent: " + logs);
                helper.succeed();
            });
        });
    }

    /** Whoever is in reach names the vessel and works its transponder; one far off, or a spectator, does neither. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void onlyWithinReachIsTheLogWritten(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_836_100, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY() + 1, pos.getZ() + 0.5);
        ServerPlayer far = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 40.5, pos.getY() + 1, pos.getZ() + 0.5);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel ship = ShipRegistryGameTests.ship(helper, level, pos, true);
            helper.runAfterDelay(LOOK, () -> {
                VesselRegister.Entry entry = ShipRegistryGameTests.entry(helper, level, ship);
                BlockPos helm = ShipRegistryGameTests.helmOf(level, ship).getBlockPos();
                String first = entry.name();
                boolean farWrote = EditVesselPayload.receive(far, name(helm, "Stolen")) || EditVesselPayload.receive(far, transponder(helm, false));
                String afterFar = entry.name() + entry.quiet();
                boolean named = EditVesselPayload.receive(near, name(helm, "  \u00a7cGrey\nLady "));
                boolean off = EditVesselPayload.receive(near, transponder(helm, false));
                String now = entry.name() + entry.quiet() + ship.getName();
                near.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                boolean watcher = EditVesselPayload.receive(near, name(helm, "Ghost"));
                ShipRegistryGameTests.remove(level, ship);
                TestPlayers.remove(near);
                TestPlayers.remove(far);
                helper.assertTrue(!farWrote && afterFar.equals(first + false), "40 blocks off it was written to: " + afterFar);
                helper.assertTrue(named && off && now.equals("cGreyLadytruecGreyLady"), "in reach it became " + now);
                helper.assertTrue(!watcher && entry.name().equals("cGreyLady"), "a spectator renamed it");
                helper.succeed();
            });
        });
    }

    /** Players are told a vessel's name while its transponder is on, and that it is gone once it is off. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aTransponderGivesTheNameToOthers(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_836_200, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY() + 1, pos.getZ() + 0.5);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel ship = ShipRegistryGameTests.ship(helper, level, pos, true);
            TestPlayers.Recorder sent = TestPlayers.record(player, VesselCallsPayload.TYPE);
            String[] joined = new String[1];
            helper.startSequence().thenExecuteAfter(2 * LOOK, () -> {
                VesselRegister.Entry entry = ShipRegistryGameTests.entry(helper, level, ship);
                VesselCallsPayload calls = sent.lastSent(VesselCallsPayload.class);
                helper.assertTrue(calls != null && entry.name().equals(calls.names().get(ship.getUniqueId())), "nobody was told of " + entry.name());
                ServerPlayer late = TestPlayers.join(helper);
                TestPlayers.Recorder toLate = TestPlayers.record(late, VesselCallsPayload.TYPE);
                net.neoforged.neoforge.event.EventHooks.firePlayerLoggedIn(late);
                VesselCallsPayload first = toLate.lastSent(VesselCallsPayload.class);
                joined[0] = first == null ? null : first.names().get(ship.getUniqueId());
                TestPlayers.remove(late);
                helper.assertTrue(entry.name().equals(joined[0]), "one who joins is told " + joined[0]);
                helper.assertTrue(EditVesselPayload.receive(player, transponder(ShipRegistryGameTests.helmOf(level, ship).getBlockPos(), false)), "it could not be turned off");
            }).thenExecuteAfter(LOOK, () -> {
                VesselCallsPayload calls = sent.lastSent(VesselCallsPayload.class);
                String still = calls.names().get(ship.getUniqueId());
                ShipRegistryGameTests.remove(level, ship);
                TestPlayers.remove(player);
                helper.assertTrue(still == null, "turned off, it still calls itself " + still);
            }).thenSucceed();
        });
    }

    /** A vessel made a station keeps its Helm, but the Helm has no log to open: a station is no vessel. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStationsHelmHasNoLog(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_836_300, 200, 3_000);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            ServerSubLevel ship = ShipRegistryGameTests.ship(helper, level, pos, true);
            helper.runAfterDelay(LOOK, () -> {
                HelmBlockEntity helm = ShipRegistryGameTests.helmOf(level, ship);
                VesselRegister.Entry entry = helm.vesselEntry();
                StationAssembly.mark(ship, new com.voidreclaimer.station.StationCoreBlockEntity(helm.getBlockPos().above(2),
                        com.voidreclaimer.registry.ModBlocks.STATION_CORE.get().defaultBlockState()));
                VesselRegister.Entry after = helm.vesselEntry();
                ShipRegistryGameTests.remove(level, ship);
                helper.assertTrue(entry != null, "as a vessel it had none, so this proves nothing");
                helper.assertTrue(after == null, "a station's Helm still opens the log of " + (after == null ? "" : after.registry()));
                helper.succeed();
            });
        });
    }
}
