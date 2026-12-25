package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.command;

import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.earth.AtmosphericPortals;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * Ships through the Atmospheric Portal (Aeronautics suite). A lit 12 x 6 frame stands across X in deep space; a ship
 * north of it is shoved south through the pane. Every ship lands before the one gate on Earth, and one is set down further off while another
 * lies there: a test that lands one has a batch of its own.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipPortalGameTests {
    static final int WIDTH = 12, HEIGHT = 6;
    private static final int CROSS_TICKS = 80;
    /** {@code ShipPortalTravel.COOLDOWN_TAG}: a ship turned back (or through) carries it in its user data. */
    private static final String COOLDOWN_TAG = "void_reclaimer_portal_cooldown";

    private ShipPortalGameTests() {}

    /** A small ship with its pilot flies south into the pane and comes out on ruined Earth, still moving, pilot seated. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ship_portal_flies")
    public static void aShipFliesThroughThePortalWithItsPilotAndKeepsGoing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(110_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            // The ship: a bar of three stones with a Helm on top, four blocks north of the pane, centred on the gate.
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + x + " " + y + " " + (z - 1) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=south]");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + (z - 1) + " minecraft:chest");
            ((Container) space.getBlockEntity(ship.above().north())).setItem(0, new ItemStack(Items.DIAMOND, 7));
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                HelmBlockEntity helm = helmOf(space, body);
                helper.assertTrue(helm != null, "no Helm aboard");
                Vec3 where = body.logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, where.x, where.y + 1, where.z);
                ServerPlayer pilot = server.getPlayerList().getPlayer(player.getUUID());
                helper.assertTrue(pilot != null && helm.seat(pilot), "the pilot could not sit");
                var claimed = com.voidreclaimer.ship.identity.ShipRegistry.claim(space, body, 0);
                RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
                // Earth's gate stands on the ground, and gravity soon sets the ship down on it, so its speed is read as it comes out.
                boolean[] cameOutMoving = new boolean[1];
                helper.startSequence().thenWaitUntil(() -> {
                    ServerSubLevel out = StationGameTests.shipNamed(earth, name);
                    RigidBodyHandle handle = out == null ? null : RigidBodyHandle.of(out);
                    helper.assertTrue(handle != null && handle.isValid() && handle.getLinearVelocity(new Vector3d()).z > 2.5, "not out at speed yet");
                }).thenExecute(() -> cameOutMoving[0] = true);
                helper.runAfterDelay(CROSS_TICKS, () -> {
                    ServerSubLevel left = StationGameTests.shipNamed(space, name);
                    ServerSubLevel arrived = StationGameTests.shipNamed(earth, name);
                    ServerPlayer now = server.getPlayerList().getPlayer(player.getUUID());
                    int stones = arrived == null ? 0 : (int) StationAssembly.blocksOf(earth, arrived).stream().filter(p -> earth.getBlockState(p).is(Blocks.STONE)).count();
                    Vector3d velocity = arrived == null ? new Vector3d() : RigidBodyHandle.of(arrived).getLinearVelocity(new Vector3d());
                    boolean pilotAboard = now != null && now.level() == earth && now.getVehicle() instanceof HelmSeat;
                    boolean helmAboard = arrived != null && helmOf(earth, arrived) != null;
                    int diamonds = arrived == null ? 0 : StationAssembly.blocksOf(earth, arrived).stream()
                            .filter(p -> earth.getBlockEntity(p) instanceof Container)
                            .mapToInt(p -> ((Container) earth.getBlockEntity(p)).countItem(Items.DIAMOND)).sum();
                    String blocksAboard = arrived == null ? "" : StationAssembly.blocksOf(earth, arrived).stream()
                            .map(p -> p.toShortString() + ":" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(earth.getBlockState(p).getBlock()).getPath()
                                    + (earth.getBlockEntity(p) == null ? "" : "+be")).toList().toString();
                    String report = "left=" + (left != null) + " arrived=" + (arrived != null) + " stones=" + stones + " v=" + velocity + " pilot in "
                            + (now == null ? "nowhere" : now.level().dimension().location() + " riding " + now.getVehicle())
                            + " seat helm " + (now != null && now.getVehicle() instanceof HelmSeat s ? s.helmPos().toShortString() : "-") + " blocks " + blocksAboard;
                    var registered = arrived == null ? null : com.voidreclaimer.ship.identity.ShipRegistry.of(earth, arrived);
                    TestPlayers.remove(player);
                    if (arrived != null) {
                        command(server, earth, BlockPos.containing(arrived.logicalPose().position().x(), arrived.logicalPose().position().y(), arrived.logicalPose().position().z()), "sable remove @e[name=" + name + ",limit=1]");
                    }
                    if (left != null) {
                        command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
                    }
                    helper.assertTrue(left == null && arrived != null, "the ship did not cross: " + report);
                    helper.assertTrue(stones == 3 && helmAboard, "the ship did not arrive whole: " + report);
                    helper.assertTrue(diamonds == 7, "the chest's 7 diamonds came through as " + diamonds + ": " + report);
                    helper.assertTrue(cameOutMoving[0], "the ship came out without its speed: " + report);
                    helper.assertTrue(pilotAboard, "the pilot did not come along seated: " + report);
                    helper.assertTrue(registered == claimed, "it crossed as " + claimed.registry() + " and is " + (registered == null ? "none" : registered.registry()));
                    takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
                    helper.succeed();
                });
            });
        });
    }

    /** Ticks {@link #aHeldSettleWaitsItsTicksBeforeTheShipIsTurned} holds the settle. */
    private static final int HELD_SETTLE = 30;
    /** That test's frame in deep space; its ship is {@code vr_test_<x + WIDTH / 2>}. */
    private static final BlockPos SETTLE_HOLD_FRAME = new BlockPos(129_300, 200, 3_000);

    /**
     * {@code debug portal settlehold}: with the switch on, an arrived ship's settle (its exact turn, its crew's turn and the crossing
     * record's "settled") waits its ticks, counted, not only till the server has spare time (backlog n1202d-settle-hold-debug).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_portal_settlehold")
    public static void aHeldSettleWaitsItsTicksBeforeTheShipIsTurned(GameTestHelper helper) {
        BlockPos origin = SETTLE_HOLD_FRAME;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        // No pilot's chunks load Earth's side of the gate, and the arrived ship must stay loaded through the held settle.
        force(earth, new BlockPos(0, 0, com.voidreclaimer.earth.PortalTravel.GATE_Z));
        clearLooseHull(earth);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + x + " " + y + " " + (z - 1) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=south]");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                com.voidreclaimer.earth.SettleHold.setExtra(HELD_SETTLE);
                RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
                long[] arrivedAt = new long[1];
                com.voidreclaimer.earth.PortalCrewRecord.Crossing[] crossing = new com.voidreclaimer.earth.PortalCrewRecord.Crossing[1];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(StationGameTests.shipNamed(earth, name) != null, "not across yet"))
                        .thenExecute(() -> {
                            arrivedAt[0] = server.getTickCount();
                            crossing[0] = com.voidreclaimer.earth.PortalCrew.newestFirst().get(0);
                        })
                        .thenIdle(HELD_SETTLE - 10)
                        .thenExecute(() -> helper.assertTrue(crossing[0].settle().startsWith("waiting"),
                                "the settle held " + HELD_SETTLE + " ticks was done " + (server.getTickCount() - arrivedAt[0]) + " ticks after the crossing: "
                                        + crossing[0].settle()))
                        .thenWaitUntil(() -> helper.assertTrue("settled".equals(crossing[0].settle()), "not settled yet: " + crossing[0].settle()))
                        .thenExecute(() -> {
                            long took = server.getTickCount() - arrivedAt[0];
                            settleHoldCleanUp(server);
                            helper.assertTrue(took >= HELD_SETTLE && took <= HELD_SETTLE + 10,
                                    "the settle held " + HELD_SETTLE + " ticks came " + took + " ticks after the crossing");
                            helper.assertTrue(com.voidreclaimer.earth.SettleHold.waiting() == 0, "a held settle still waits");
                        })
                        .thenSucceed();
            });
        });
    }

    /** The switch off, the ship gone from both sides and the frame taken down, after a failed test too. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_portal_settlehold")
    public static void afterSettleHold(ServerLevel level) {
        settleHoldCleanUp(level.getServer());
    }

    /** What {@link #aHeldSettleWaitsItsTicksBeforeTheShipIsTurned} leaves: the switch on, its ship on either side, its lit frame. */
    private static void settleHoldCleanUp(MinecraftServer server) {
        com.voidreclaimer.earth.SettleHold.setExtra(0);
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        String name = "vr_test_" + SETTLE_HOLD_FRAME.east(WIDTH / 2).getX();
        for (ServerLevel level : List.of(space, earth)) {
            ServerSubLevel ship = StationGameTests.shipNamed(level, name);
            if (ship != null) {
                command(server, level, BlockPos.containing(ship.logicalPose().position().x(), ship.logicalPose().position().y(),
                        ship.logicalPose().position().z()), "sable remove @e[name=" + name + ",limit=1]");
            }
        }
        takeDownFrame(server, space, SETTLE_HOLD_FRAME); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
    }

    /**
     * A vessel with a Backup Core whose owner is away flies through the portal: the core's place in the vessel's plot is gone with it, so
     * it is written down for the owner's next login (the owner's answer to {@code n1118g-core-gone-offline}).
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ship_portal_core")
    public static void aCoreThatCrossesThePortalIsWrittenDownForAnOwnerWhoWasAway(GameTestHelper helper) {
        BlockPos origin = new BlockPos(114_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        java.util.UUID owner = java.util.UUID.randomUUID();
        // No pilot's chunks load Earth's side of the gate here, and a vessel that arrives with nobody to see it may land as loose blocks.
        force(earth, new BlockPos(0, 0, com.voidreclaimer.earth.PortalTravel.GATE_Z));
        clearLooseHull(earth);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + x + " " + y + " " + (z - 1) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=south]");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + (z - 1) + " void_reclaimer:backup_core");
            com.voidreclaimer.core.BackupCoreBlockEntity placed = (com.voidreclaimer.core.BackupCoreBlockEntity) space.getBlockEntity(ship.above().north());
            CompoundTag tag = placed.saveWithoutMetadata(space.registryAccess());
            tag.putUUID("owner", owner);
            placed.loadWithComponents(tag, space.registryAccess());
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                net.minecraft.core.GlobalPos[] place = new net.minecraft.core.GlobalPos[1];
                for (BlockPos p : Ships.blocksOf(space, body)) {
                    if (space.getBlockEntity(p) instanceof com.voidreclaimer.core.BackupCoreBlockEntity core) {
                        place[0] = net.minecraft.core.GlobalPos.of(space.dimension(), core.getBlockPos());
                    }
                }
                helper.assertTrue(place[0] != null, "the Backup Core is not aboard");
                // (Assembling the vessel took the core's block out of the world, and wrote that old place down for its absent owner: right, and not this place.)
                helper.assertTrue(!com.voidreclaimer.core.CoresGone.of(server, owner).contains(place[0]), "the ledger held the core's plot place before the crossing");
                RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
                helper.runAfterDelay(CROSS_TICKS, () -> {
                    ServerSubLevel left = StationGameTests.shipNamed(space, name);
                    ServerSubLevel arrived = StationGameTests.shipNamed(earth, name);
                    java.util.List<net.minecraft.core.GlobalPos> written = com.voidreclaimer.core.CoresGone.of(server, owner);
                    if (arrived != null) {
                        command(server, earth, BlockPos.containing(arrived.logicalPose().position().x(), arrived.logicalPose().position().y(), arrived.logicalPose().position().z()), "sable remove @e[name=" + name + ",limit=1]");
                    }
                    if (left != null) {
                        command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
                    }
                    clearLooseHull(earth);
                    // Whether it arrived whole or as loose blocks is the other tests' business; this one is whether the place was written down.
                    helper.assertTrue(left == null, "the vessel did not leave deep space");
                    helper.assertTrue(written.contains(place[0]), "the crossing did not write the core's place " + place[0] + " down for its absent owner: " + written);
                    takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A ship the far side can't assemble still takes its pilot along: its blocks are through and the ship here is gone, so a pilot
     * left behind would float a dimension away from them. The blocks stand loose on ruined Earth, chest and all.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ship_portal_loose")
    public static void aShipTheFarSideCantAssembleTakesItsPilotAlong(GameTestHelper helper) {
        BlockPos origin = new BlockPos(118_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        // The loose hull is plain blocks in Earth's chunks, which nothing else holds: an unloaded one comes back as generated.
        force(earth, new BlockPos(0, 0, com.voidreclaimer.earth.PortalTravel.GATE_Z));
        // A run that failed leaves its loose hull where every ship arrives.
        clearLooseHull(earth);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + x + " " + y + " " + (z - 1) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=south]");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + (z - 1) + " minecraft:chest");
            ((Container) space.getBlockEntity(ship.above().north())).setItem(0, new ItemStack(Items.DIAMOND, 7));
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                HelmBlockEntity helm = helmOf(space, body);
                helper.assertTrue(helm != null, "no Helm aboard");
                Vec3 where = body.logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, where.x, where.y + 1, where.z);
                ServerPlayer pilot = server.getPlayerList().getPlayer(player.getUUID());
                helper.assertTrue(pilot != null && helm.seat(pilot), "the pilot could not sit");
                com.voidreclaimer.earth.ShipPortalTravel.UNASSEMBLED_FOR_TESTS.add(name);
                RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
                helper.runAfterDelay(CROSS_TICKS, () -> {
                    com.voidreclaimer.earth.ShipPortalTravel.UNASSEMBLED_FOR_TESTS.remove(name);
                    ServerSubLevel left = StationGameTests.shipNamed(space, name);
                    ServerSubLevel arrived = StationGameTests.shipNamed(earth, name);
                    ServerPlayer now = server.getPlayerList().getPlayer(player.getUUID());
                    boolean onEarth = now != null && now.level() == earth;
                    BlockPos at = now == null ? BlockPos.ZERO : now.blockPosition();
                    int[] loose = clearLooseHull(earth);
                    int stones = loose[0], helms = loose[1], diamonds = loose[2];
                    boolean withTheHull = onEarth && loose[3] == 1 && at.distManhattan(new BlockPos(loose[4], loose[5], loose[6])) <= 3;
                    String report = "left=" + (left != null) + " arrived=" + (arrived != null) + " pilot in "
                            + (now == null ? "nowhere" : now.level().dimension().location() + " at " + at.toShortString())
                            + " stones=" + stones + " helms=" + helms + " diamonds=" + diamonds
                            + " gate " + earth.getData(com.voidreclaimer.registry.ModAttachments.PORTAL_LINKS).gate().map(g -> g.rect().centerBottom().toString()).orElse("none");
                    TestPlayers.remove(player);
                    if (arrived != null) {
                        command(server, earth, BlockPos.containing(arrived.logicalPose().position().x(), arrived.logicalPose().position().y(), arrived.logicalPose().position().z()),
                                "sable remove @e[name=" + name + ",limit=1]");
                    }
                    if (left != null) {
                        command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
                    }
                    helper.assertTrue(left == null && arrived == null, "the ship should be gone here and loose blocks there: " + report);
                    helper.assertTrue(onEarth, "the pilot stayed behind: " + report);
                    helper.assertTrue(stones == 3 && helms == 1 && diamonds == 7, "the hull did not come through whole: " + report);
                    helper.assertTrue(withTheHull, "the pilot is not at the loose Helm: " + report);
                    takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Who crosses the Atmospheric Portal with a ship (known issue crew-ahead-crosses-alone, found in the test client on 2026-11-29, and its
     * review): a body held on the deck is crew though Sable never tracks a held body, but one a field holds in the ship's frame ten blocks
     * off the hull is not, and a freighter-sized body held aboard is left behind as too big. The pane leaves a crew member to its ship only
     * while the ship is passing through that portal: still beside it, the pane sends it on alone as before, so nobody is kept from the
     * portal by standing on a parked ship. A body held to the world's own blocks, and one floating free, go through by themselves.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_portal_crew")
    public static void aBodyHeldOnAShipIsItsCrewAndThePaneLeavesItToTheShipPassingThrough(GameTestHelper helper) {
        BlockPos origin = new BlockPos(122_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            // A 3 by 3 deck built five blocks off (built touching the frame, its assembly would take the portal in), then moved up so its
            // bow row ends at the pane's face: within the crossing's reach of the plane, its middle not past it.
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=south]");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                var start = body.logicalPose().position();
                RigidBodyHandle.of(body).teleport(new Vector3d(start.x(), start.y(), start.z() + 3), new org.joml.Quaterniond(body.logicalPose().orientation()));
                helper.runAfterDelay(3, () -> crewAtThePane(helper, server, space, origin, ship.south(3), name, body));
            });
        });
    }

    /**
     * The two-player run of 2026-12-24: a passenger who hovers over the deck in the ship's frame, whom Sable counts on no ship, crosses the
     * portal with the ship and keeps its frame beyond, once the ship has its speed again; one flying in the same frame well off the hull
     * stays behind, as does one who hovers by the ship in no frame.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_portal_crew")
    public static void aPassengerHoveringOverTheDeckCrossesWithTheShip(GameTestHelper helper) {
        BlockPos origin = new BlockPos(131_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                ServerPlayer hovering = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y + 1.2, z - 0.5);
                ServerPlayer afar = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y + 8, z - 0.5);
                ServerPlayer passing = TestPlayers.survivalInDeepSpace(helper, x - 0.5, y + 1.2, z - 0.5);
                com.voidreclaimer.flight.ShipFrame.carried(hovering, body.getUniqueId(), Vec3.ZERO);
                com.voidreclaimer.flight.ShipFrame.carried(afar, body.getUniqueId(), Vec3.ZERO);
                AeronauticsGameTests.assertUntracked(helper, hovering, "the hovering passenger");
                // One who stepped off beside the ship, still in its frame, on a block of the world.
                BlockPos ground = new BlockPos(x + 3, y - 1, z + 2);
                space.setBlock(ground, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                ServerPlayer grounded = TestPlayers.survivalInDeepSpace(helper, x + 3.5, y, z + 2.5);
                grounded.setOnGround(true);
                com.voidreclaimer.flight.ShipFrame.carried(grounded, body.getUniqueId(), Vec3.ZERO);
                Vec3 place = body.logicalPose().transformPositionInverse(hovering.position());
                var why = com.voidreclaimer.earth.ShipPortalTravel.whyLines(space, hovering);
                // First to where its bow is still short of the crossing's own reach, and its bounds are there; then it moves in.
                RigidBodyHandle.of(body).teleport(new Vector3d(body.logicalPose().position()).add(0, 0, 1.5), new org.joml.Quaterniond(body.logicalPose().orientation()));
                hovering.setPos(hovering.position().add(0, 0, 1.5));
                boolean[] sent = new boolean[2];
                int[] beyond = new int[1];
                boolean[] cooling = new boolean[1];
                helper.runAfterDelay(3, () -> {
                    RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 1.0), new Vector3d());
                    // The pane, asked of each: the passenger is left to the ship, the one in no frame is sent on alone.
                    BlockPos pane = origin.east(WIDTH / 2).above(1);
                    var paneState = space.getBlockState(pane);
                    for (int i = 0; i < 2; i++) {
                        ServerPlayer asked = i == 0 ? hovering : passing;
                        asked.portalProcess = null;
                        paneState.entityInside(space, pane, asked);
                        sent[i] = asked.portalProcess != null;
                        asked.portalProcess = null;
                    }
                });
                helper.startSequence().thenWaitUntil(() -> {
                    // Seen each tick, as a player's own connection does, so the places on both sides are read.
                    if (hovering.level() == earth && beyond[0] == 0) {
                        cooling[0] = hovering.isOnPortalCooldown();
                    }
                    // A real client confirms its place beyond some ticks late, and in that tick has been pushed clear of the hull it was set down
                    // against: a block in one tick, which is no speed of its own.
                    boolean late = hovering.level() == earth && ++beyond[0] <= 3;
                    if (!late) {
                        TestPlayers.acceptTeleports(hovering);
                        if (beyond[0] == 4) {
                            hovering.setPos(hovering.position().add(0, 0.9, 0));
                        }
                    }
                    hovering.doTick();
                    ServerSubLevel out = StationGameTests.shipNamed(earth, name);
                    helper.assertTrue(out != null, "the ship has not crossed");
                    helper.assertTrue(hovering.level() == earth, "the ship crossed and left its hovering passenger behind");
                    helper.assertTrue(out.getUniqueId().equals(com.voidreclaimer.flight.ShipFrame.carried(hovering)),
                            "the passenger is through but not in the ship's frame: " + com.voidreclaimer.flight.ShipFrame.readout(hovering));
                }).thenExecute(() -> {
                    ServerSubLevel out = StationGameTests.shipNamed(earth, name);
                    double off = com.voidreclaimer.flight.ShipFrame.distanceTo(out, hovering.position());
                    String facts = "off the hull " + off + ", was at " + place + "; the one afar in " + afar.level().dimension().location()
                            + ", the one in no frame in " + passing.level().dimension().location() + ", the one on the ground in " + grounded.level().dimension().location() + "; " + why;
                    boolean stayed = afar.level() == space && passing.level() == space && grounded.level() == space;
                    String added = com.voidreclaimer.flight.AddedSpeed.line(hovering);
                    var speed = java.util.regex.Pattern.compile("kick\\): ([\\d.]+) b/s").matcher(added);
                    double kick = speed.find() ? Double.parseDouble(speed.group(1)) : -1;
                    for (ServerPlayer player : new ServerPlayer[] {hovering, afar, passing, grounded}) {
                        TestPlayers.remove(player);
                    }
                    command(server, earth, BlockPos.containing(out.logicalPose().position().x(), out.logicalPose().position().y(), out.logicalPose().position().z()),
                            "sable remove @e[name=" + name + ",limit=1]");
                    takeDownFrame(space.getServer(), space, origin);
                    space.setBlock(ground, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    helper.assertTrue(!sent[0] && sent[1], "the pane sent the passenger on alone " + sent[0] + ", the one in no frame " + sent[1] + ": " + facts);
                    helper.assertTrue(off < 1.0, "the passenger is set down off the ship: " + facts);
                    helper.assertTrue(cooling[0], "the pane beyond could send the passenger straight back");
                    helper.assertTrue(kick >= 0 && kick < 5, "the ship goes 1 b/s, and falls on Earth, and the passenger was sent " + added);
                    helper.assertTrue(stayed, "one not aboard was taken along: " + facts);
                    helper.assertTrue(why.stream().anyMatch(line -> line.contains("hovering in its frame") && line.endsWith(": crew")), "debug portal why: " + why);
                }).thenSucceed();
            });
        });
    }

    /**
     * A ship whose blocks all lie on one side of its plot's centre block, as every ship's do once it has crossed, flies north into the pane, so
     * it lands turned half round: clear of the gate and centred across it (portal-lands-clear; it was turned back, the far side "not clear").
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_portal_clear")
    public static void aShipWithItsCentreBlockAtOneEndLandsClearOfTheGate(GameTestHelper helper) {
        BlockPos origin = new BlockPos(132_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            BlockPos end = origin.east(WIDTH / 2).above(1).south(3);
            int x = end.getX(), y = end.getY(), z = end.getZ();
            command(server, space, end, "fill " + x + " " + y + " " + z + " " + (x + 4) + " " + y + " " + (z + 8) + " minecraft:stone");
            command(server, space, end, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, end);
                String name = "vr_test_" + end.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                var plot = body.getPlot();
                String centre = "centre block " + plot.getCenterBlock().toShortString() + " of a hull " + plot.getBoundingBox();
                boolean oneEnd = plot.getCenterBlock().getZ() == plot.getBoundingBox().minZ() && plot.getCenterBlock().getX() == plot.getBoundingBox().minX();
                // A passenger, whose chunks keep the arrived ship loaded.
                ServerPlayer aboard = TestPlayers.survivalInDeepSpace(helper, x + 2.5, y + 1.2, z + 4.5);
                com.voidreclaimer.flight.ShipFrame.carried(aboard, body.getUniqueId(), Vec3.ZERO);
                RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, -3.0), new Vector3d());
                double[] landed = new double[3];
                helper.startSequence().thenWaitUntil(() -> {
                    TestPlayers.acceptTeleports(aboard);
                    ServerSubLevel out = StationGameTests.shipNamed(earth, name);
                    helper.assertTrue(out != null && out.boundingBox() != null, "the ship has not crossed (" + centre + "), its cooldown "
                            + java.util.Optional.ofNullable(StationGameTests.shipNamed(space, name)).map(ServerSubLevel::getUserDataTag).orElse(null));
                    landed[0] = out.boundingBox().minZ();
                    landed[1] = (out.boundingBox().minX() + out.boundingBox().maxX()) / 2.0;
                    landed[2] = StationAssembly.blocksOf(earth, out).size();
                }).thenExecute(() -> {
                    Vec3 gate = earth.getData(com.voidreclaimer.registry.ModAttachments.PORTAL_LINKS).gate().orElseThrow().rect().centerBottom();
                    ServerSubLevel out = StationGameTests.shipNamed(earth, name);
                    TestPlayers.remove(aboard);
                    command(server, earth, BlockPos.containing(out.logicalPose().position().x(), out.logicalPose().position().y(), out.logicalPose().position().z()),
                            "sable remove @e[name=" + name + ",limit=1]");
                    takeDownFrame(space.getServer(), space, origin);
                    String facts = "its near side at z " + landed[0] + ", its middle at x " + landed[1] + ", " + landed[2] + " blocks; the gate at " + gate + "; " + centre;
                    helper.assertTrue(oneEnd, "the centre block is not at the hull's end, so this shows nothing: " + facts);
                    helper.assertTrue(landed[2] == 45, "the ship did not arrive whole: " + facts);
                    helper.assertTrue(landed[0] > gate.z + 1.0 && landed[0] < gate.z + 4.0, "the ship is not set down just clear of the gate: " + facts);
                    helper.assertTrue(Math.abs(landed[1] - gate.x) < 1.01, "the ship is not centred across the gate: " + facts);
                }).thenSucceed();
            });
        });
    }

    /**
     * Two players' ships through one portal: while the first still lies where it came out, the second is set down at the nearest clear spot
     * before the gate, whole and with its passenger over the same block of it (land-beside; before, it was turned back). Somebody stands to
     * the right of the first ship and a block lies to its left, so that spot is further out.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "ship_portal_in_the_way")
    public static void aShipIsSetDownBesideAnotherThatLiesWhereItWouldLand(GameTestHelper helper) {
        BlockPos origin = new BlockPos(133_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        BlockPos at = origin.east(WIDTH / 2).above(1).south(3);
        String[] names = new String[2];
        ServerPlayer[] aboard = new ServerPlayer[1];
        // The first ship comes out with the speed it went in with, and Earth pulls it: held where it came out, as one that cannot fly on lies there.
        Still lies = new Still();
        Runnable hold = () -> lies.hold(StationGameTests.shipNamed(earth, names[0]));
        var stand = new net.minecraft.world.entity.decoration.ArmorStand(earth, 0, 0, 0);
        BlockPos[] stone = new BlockPos[1];
        String[] facts = new String[1];
        // The passenger from its ship's middle, on the last tick before it crossed: a test player floats where it is while its ship flies on.
        Vec3[] offMiddle = new Vec3[1];
        String[] told = new String[1];
        boolean[] ok = new boolean[3];
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            slab(server, space, at);
        }).thenIdle(2).thenExecute(() -> names[0] = send(helper, server, space, at, "_first")).thenWaitUntil(() ->
                helper.assertTrue(StationGameTests.shipNamed(earth, names[0]) != null, "the first ship has not crossed")).thenExecuteFor(20, hold).thenExecute(() -> {
            stand.setNoGravity(true);
            stand.setPos(lies.at.x - 7.0, lies.at.y, lies.at.z);
            earth.addFreshEntity(stand);
            stone[0] = BlockPos.containing(lies.at.x + 7.0, lies.at.y, lies.at.z);
            earth.setBlock(stone[0], Blocks.STONE.defaultBlockState(), 2);
            slab(server, space, at);
        }).thenExecuteFor(2, hold).thenExecute(() -> {
            names[1] = send(helper, server, space, at, "_second");
            aboard[0] = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY() + 1.2, at.getZ() + 2.5);
            com.voidreclaimer.flight.ShipFrame.carried(aboard[0], StationGameTests.shipNamed(space, names[1]).getUniqueId(), Vec3.ZERO);
        }).thenWaitUntil(() -> {
            hold.run();
            TestPlayers.acceptTeleports(aboard[0]);
            ServerSubLevel second = StationGameTests.shipNamed(space, names[1]);
            if (second != null) {
                var middle = second.logicalPose().position();
                offMiddle[0] = aboard[0].position().subtract(middle.x(), middle.y(), middle.z());
            }
            helper.assertTrue(second == null || second.getUserDataTag() != null && !second.getUserDataTag().isEmpty(), "the second ship has not reached the portal");
        }).thenExecute(() -> {
            ServerSubLevel first = StationGameTests.shipNamed(earth, names[0]), second = StationGameTests.shipNamed(earth, names[1]);
            ok[0] = first != null;
            facts[0] = "the first ship at " + lies.at;
            List<String> landings = com.voidreclaimer.gametest.TestCommands.run(server, "void_reclaimer debug portal landings");
            String second0 = landings.stream().filter(line -> line.contains(names[1] + ": ")).findFirst().orElse("none in " + landings);
            told[0] = second0.matches("\\d+\\.\\d s ago, " + names[1] + ": set down in void_reclaimer:ruined_earth at .*, \\d+ further out of the spot before the gate: the ship \"" + names[0]
                    + "\" is in the way") ? "" : second0;
            if (second != null) {
                var middle = second.logicalPose().position();
                double across = middle.x() - lies.at.x, out = middle.z() - lies.at.z;
                int blocks = StationAssembly.blocksOf(earth, second).size();
                Vec3 passenger = aboard[0].position().subtract(middle.x(), middle.y(), middle.z());
                facts[0] += ", the second " + across + " across and " + out + " out from it, " + blocks + " blocks, its passenger in " + aboard[0].level().dimension().location()
                        + " at " + passenger + " from its middle, before " + offMiddle[0];
                ok[1] = blocks == 25 && Math.abs(across) < 1.0 && out > 6.5 && out < 9.5;
                // Turned half round with the hull.
                ok[2] = aboard[0].level() == earth && passenger.distanceTo(new Vec3(-offMiddle[0].x, offMiddle[0].y, -offMiddle[0].z)) < 0.5;
            }
            TestPlayers.remove(aboard[0]);
            stand.discard();
            earth.setBlock(stone[0], Blocks.AIR.defaultBlockState(), 2);
            removeEverywhere(server, space, earth, at, names);
            takeDownFrame(server, space, origin);
            forceGate(earth, false);
            helper.assertTrue(ok[0], "the first ship is not where it came out, so this shows nothing: " + facts[0]);
            helper.assertTrue(ok[1], "the second ship is not set down whole at the nearest clear spot, straight out from the first: " + facts[0]);
            helper.assertTrue(ok[2], "the second ship's passenger is not where it was aboard: " + facts[0]);
            helper.assertTrue(told[0].isEmpty(), "debug portal landings does not say where the second ship was put and why: " + told[0]);
        }).thenSucceed();
    }

    /**
     * A vessel before the gate whose box reaches over every spot looked at, one of its blocks where a newcomer would land: the newcomer is
     * turned back and told whose vessel it is, as before there was any spot but the one (land-beside).
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "ship_portal_no_clear_spot")
    public static void aShipIsTurnedBackWhenNoSpotBeforeTheGateIsClear(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_834_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        BlockPos at = origin.east(WIDTH / 2).above(1).south(3);
        String wide = "vr_test_" + at.getX() + "_wide";
        String[] name = new String[1];
        ServerPlayer[] aboard = new ServerPlayer[1];
        List<List<net.minecraft.network.protocol.Packet<?>>> told = new ArrayList<>();
        Still lies = new Still();
        Runnable hold = () -> lies.hold(StationGameTests.shipNamed(earth, wide));
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> helper.assertTrue(gateTicks(earth), "Earth's gate does not tick")).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            beams(server, earth, 0, -5);
        }).thenIdle(2).thenExecute(() -> {
            nameBeams(helper, server, earth, 0, -5, wide);
            slab(server, space, at);
        }).thenExecuteFor(2, hold).thenExecute(() -> {
            name[0] = send(helper, server, space, at, "_newcomer");
            aboard[0] = TestPlayers.survivalInDeepSpace(helper, at.getX() + 2.5, at.getY() + 1.2, at.getZ() + 2.5);
            com.voidreclaimer.flight.ShipFrame.carried(aboard[0], StationGameTests.shipNamed(space, name[0]).getUniqueId(), Vec3.ZERO);
            told.add(TestPlayers.recordPackets(aboard[0], net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class));
        }).thenWaitUntil(() -> {
            hold.run();
            ServerSubLevel ship = StationGameTests.shipNamed(space, name[0]);
            helper.assertTrue(ship == null || ship.getUserDataTag() != null && !ship.getUserDataTag().isEmpty(), "the newcomer has not reached the portal");
        }).thenExecute(() -> {
            boolean stayed = StationGameTests.shipNamed(space, name[0]) != null && StationGameTests.shipNamed(earth, name[0]) == null;
            List<String> words = saidKeys(told.get(0));
            List<String> landings = com.voidreclaimer.gametest.TestCommands.run(server, "void_reclaimer debug portal landings");
            TestPlayers.stopRecording(aboard[0]);
            TestPlayers.remove(aboard[0]);
            removeEverywhere(server, space, earth, at, name[0], wide);
            takeDownFrame(server, space, origin);
            forceGate(earth, false);
            helper.assertTrue(stayed, "the newcomer crossed, with no clear spot before the gate");
            helper.assertTrue(words.contains("bar message.void_reclaimer.ship_portal.ship_there"), "its passenger is not told which vessel is in the way: " + words);
            helper.assertTrue(landings.stream().anyMatch(line -> line.contains(name[0] + ": turned back in void_reclaimer:deep_space, told \"") && line.endsWith("the ship \"" + wide + "\" is in the way")),
                    "debug portal landings does not say what turned it back: " + landings);
            BlockPos top = new BlockPos(0, earth.getMaxBuildHeight() - 1, 0);
            helper.assertTrue(!com.voidreclaimer.earth.ShipPortalTravel.blocked(earth, top) && com.voidreclaimer.earth.ShipPortalTravel.blocked(earth, top.above()),
                    "a hull may be set down over the world's top, or not up to it");
        }).thenSucceed();
    }

    /**
     * The first ship was put away with its chunks, nobody being near, so it is on no list of ships: it is seen all the same, while it is
     * still in Sable's memory and once it is only on the disk (portal-ship-in-the-way, found in review), and the second is set down beside it.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "ship_portal_put_away")
    public static void aShipIsSetDownBesideAnotherPutAwayWhereItWouldLand(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_821_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        BlockPos at = origin.east(WIDTH / 2).above(1).south(3);
        String[] names = new String[2];
        net.minecraft.world.phys.AABB[] lay = new net.minecraft.world.phys.AABB[1];
        java.util.UUID[] id = new java.util.UUID[1];
        List<String> stored = new ArrayList<>();
        var steps = helper.startSequence().thenIdle(5).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            slab(server, space, at);
        }).thenIdle(2).thenExecute(() -> names[0] = send(helper, server, space, at, "_first")).thenWaitUntil(() -> {
            ServerSubLevel first = StationGameTests.shipNamed(earth, names[0]);
            helper.assertTrue(first != null && RigidBodyHandle.of(first) != null && RigidBodyHandle.of(first).isValid(), "the first ship is not through");
        }).thenIdle(5).thenExecute(() -> {
            // Kept still where it came out, then left by everybody: nothing holds its chunks now.
            ServerSubLevel first = StationGameTests.shipNamed(earth, names[0]);
            RigidBodyHandle body = RigidBodyHandle.of(first);
            body.addLinearAndAngularVelocity(body.getLinearVelocity(new Vector3d()).negate(), body.getAngularVelocity(new Vector3d()).negate());
            forceGate(earth, false);
        }).thenWaitUntil(() -> {
            ServerSubLevel first = StationGameTests.shipNamed(earth, names[0]);
            if (first != null) {
                id[0] = first.getUniqueId();
                var box = first.boundingBox();
                lay[0] = new net.minecraft.world.phys.AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
            }
            helper.assertTrue(first == null, "the first ship is not put away: "
                    + com.voidreclaimer.gametest.RestartTests.heldBy(earth, new net.minecraft.world.level.ChunkPos(BlockPos.containing(lay[0].getCenter()))));
        }).thenExecute(() -> {
            var map = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(earth).getHoldingChunkMap();
            stored.add("in memory " + (map.getHoldingSubLevel(id[0]) != null) + " seen " + !com.voidreclaimer.ship.StoredShips.touching(earth, lay[0]).isEmpty());
            stored.add("over it seen " + !com.voidreclaimer.ship.StoredShips.touching(earth, lay[0].move(0.0, 40.0, 0.0)).isEmpty());
        }).thenWaitUntil(() -> {
            // A save or two on, Sable has written it and dropped it from its memory.
            var map = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(earth).getHoldingChunkMap();
            map.saveAll();
            helper.assertTrue(map.getHoldingSubLevel(id[0]) == null, "Sable still holds the first ship in memory: " + stored);
        }).thenExecute(() -> {
            stored.add("on the disk seen " + !com.voidreclaimer.ship.StoredShips.touching(earth, lay[0]).isEmpty());
            slab(server, space, at);
        });
        ServerPlayer[] aboard = new ServerPlayer[1];
        steps.thenIdle(2).thenExecute(() -> {
            names[1] = send(helper, server, space, at, "_second");
            // A passenger, whose chunks bring the first ship back beside the second.
            aboard[0] = TestPlayers.survivalInDeepSpace(helper, at.getX() + 2.5, at.getY() + 1.2, at.getZ() + 2.5);
            com.voidreclaimer.flight.ShipFrame.carried(aboard[0], StationGameTests.shipNamed(space, names[1]).getUniqueId(), Vec3.ZERO);
        }).thenWaitUntil(() -> {
            ServerSubLevel second = StationGameTests.shipNamed(space, names[1]);
            helper.assertTrue(second == null || second.getUserDataTag() != null && !second.getUserDataTag().isEmpty(), "the second ship has not reached the portal");
        }).thenExecute(() -> {
            ServerSubLevel second = StationGameTests.shipNamed(earth, names[1]);
            var box = second == null ? null : second.boundingBox();
            // Two blocks between the hulls, less what the second has moved since.
            stored.add("clear of it " + (box != null && !lay[0].inflate(1.5).intersects(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())));
        }).thenWaitUntil(() -> {
            TestPlayers.acceptTeleports(aboard[0]);
            helper.assertTrue(StationGameTests.shipNamed(earth, names[0]) != null, "the first ship has not come back: " + stored);
        }).thenExecute(() -> {
            ServerSubLevel first = StationGameTests.shipNamed(earth, names[0]), second = StationGameTests.shipNamed(earth, names[1]);
            stored.add("whole " + StationAssembly.blocksOf(earth, first).size() + " and " + (second == null ? 0 : StationAssembly.blocksOf(earth, second).size()));
            TestPlayers.remove(aboard[0]);
            removeEverywhere(server, space, earth, at, names);
            takeDownFrame(server, space, origin);
            letFarSideGo(earth);
            helper.assertTrue(stored.equals(List.of("in memory true seen true", "over it seen false", "on the disk seen true", "clear of it true", "whole 25 and 25")),
                    "the second ship is not set down beside the one put away: " + stored);
        }).thenSucceed();
    }

    /**
     * A ship put away beyond the gate whose box reaches over every spot looked at, but none of whose blocks a newcomer would touch, turns the
     * newcomer back once and no more: the far side stays loaded until the newcomer has cooled down and comes again, so by then its blocks can
     * be asked (found in review: the far side was let go first, and the newcomer was turned back for ever).
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "ship_portal_put_away_beside")
    public static void aShipPutAwayOverEverySpotTurnsANewcomerBackOnce(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_826_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        BlockPos at = origin.east(WIDTH / 2).above(1).south(3);
        String beside = "vr_test_" + at.getX() + "_beside";
        String[] name = new String[1];
        Still waits = new Still(), lies = new Still();
        Runnable hold = () -> lies.hold(StationGameTests.shipNamed(earth, beside));
        List<String> seen = new ArrayList<>();
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> helper.assertTrue(gateTicks(earth), "Earth's gate does not tick")).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            beams(server, earth, 6, 2);
        }).thenIdle(2).thenExecute(() -> nameBeams(helper, server, earth, 6, 2, beside)).thenExecuteFor(10, hold).thenExecute(() -> forceGate(earth, false)).thenWaitUntil(() -> {
            hold.run();
            helper.assertTrue(StationGameTests.shipNamed(earth, beside) == null, "the beams beyond are not put away");
        }).thenExecute(() -> slab(server, space, at)).thenIdle(2).thenExecute(() -> {
            name[0] = send(helper, server, space, at, "_newcomer");
            waits.mark(StationGameTests.shipNamed(space, name[0]));
        }).thenWaitUntil(() -> {
            ServerSubLevel ship = StationGameTests.shipNamed(space, name[0]);
            helper.assertTrue(ship == null || ship.getUserDataTag() != null && !ship.getUserDataTag().isEmpty(), "the newcomer has not reached the portal");
        }).thenExecute(() -> seen.add("turned back " + (StationGameTests.shipNamed(space, name[0]) != null))).thenExecuteFor(110, () -> {
            // Kept where it set out from while it cools down.
            waits.hold(StationGameTests.shipNamed(space, name[0]));
            hold.run();
        }).thenExecute(() -> {
            seen.add("the beams loaded " + (StationGameTests.shipNamed(earth, beside) != null));
            ServerSubLevel ship = StationGameTests.shipNamed(space, name[0]);
            if (ship != null) {
                RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(0, 0, -3.0), new Vector3d());
            }
        }).thenExecuteFor(60, hold).thenExecute(() -> {
            seen.add("crossed " + (StationGameTests.shipNamed(space, name[0]) == null && StationGameTests.shipNamed(earth, name[0]) != null));
            removeEverywhere(server, space, earth, at, name[0], beside);
            takeDownFrame(server, space, origin);
            letFarSideGo(earth);
            helper.assertTrue(seen.equals(List.of("turned back true", "the beams loaded true", "crossed true")), "the newcomer that touches only the box: " + seen);
        }).thenSucceed();
    }

    /**
     * The same, where the ship put away over the gate lies against another that reaches seven chunks off: Sable brings back neither until both
     * can load, so the far one's chunks are held too (known issue portal-roped-ship-stays-put-away). Asked in Sable's memory and on the disk.
     */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "ship_portal_put_away_joined")
    public static void aShipPutAwayWithOneFarOffIsBroughtBackForTheNextTry(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_827_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        forceFar(earth, true);
        BlockPos at = origin.east(WIDTH / 2).above(1).south(3);
        String beside = "vr_test_" + at.getX() + "_joined", far = "vr_test_" + at.getX() + "_far";
        String[] name = new String[1];
        Still waits = new Still(), lies = new Still(), liesFar = new Still();
        Runnable hold = () -> {
            lies.hold(StationGameTests.shipNamed(earth, beside));
            liesFar.hold(StationGameTests.shipNamed(earth, far));
        };
        // Over the spot a ship lands on, well under the far one.
        net.minecraft.world.phys.AABB spot = new net.minecraft.world.phys.AABB(-4, com.voidreclaimer.earth.RuinedTerrain.BASE_Y + 2, 0, 4, com.voidreclaimer.earth.RuinedTerrain.BASE_Y + 6, 8);
        java.util.function.Supplier<String> asked = () -> com.voidreclaimer.ship.StoredShips.touching(earth, spot).size() + " touch, "
                + com.voidreclaimer.ship.StoredShips.comeBackWith(earth, spot).size() + " come back";
        List<String> seen = new ArrayList<>();
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> helper.assertTrue(gateTicks(earth) && earth.isPositionEntityTicking(new BlockPos(FAR_END, 80, 12)),
                "Earth's gate does not tick")).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            beams(server, earth, 6, 2);
        }).thenIdle(2).thenExecute(() -> nameBeams(helper, server, earth, 6, 2, beside)).thenExecuteFor(5, hold).thenExecute(() -> {
            // Over the beams, with one leg down into their box and no block of theirs touched.
            BlockPos top = new BlockPos(20, BEAMS_Y + 3, 12);
            command(server, earth, top, "fill 20 " + (BEAMS_Y + 3) + " 12 " + FAR_END + " " + (BEAMS_Y + 3) + " 12 minecraft:stone");
            command(server, earth, top, "fill 20 " + (BEAMS_Y - 1) + " 12 20 " + (BEAMS_Y + 3) + " 12 minecraft:stone");
            command(server, earth, top, "sable assemble connected 20 " + (BEAMS_Y + 3) + " 12");
        }).thenExecuteFor(2, hold).thenExecute(() -> {
            // By how far it reaches: its middle is too far from any of its ends for nameShip, which took the beams.
            ServerSubLevel ship = null;
            for (var one : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(earth).getAllSubLevels()) {
                if (one instanceof ServerSubLevel other && !beside.equals(other.getName()) && other.boundingBox().maxX() > FAR_END - 2 && other.boundingBox().minX() < 22) {
                    ship = other;
                }
            }
            int blocks = ship == null ? 0 : StationAssembly.blocksOf(earth, ship).size();
            helper.assertTrue(blocks == FAR_END - 20 + 1 + 4, "the far ship is not one of 125 blocks but " + blocks);
            ship.setName(far);
        }).thenExecuteFor(10, hold).thenExecute(() -> {
            forceGate(earth, false);
            forceFar(earth, false);
        }).thenWaitUntil(() -> {
            hold.run();
            helper.assertTrue(StationGameTests.shipNamed(earth, beside) == null && StationGameTests.shipNamed(earth, far) == null, "the ships beyond are not put away");
        }).thenExecute(() -> seen.add("in memory " + asked.get())).thenWaitUntil(() -> {
            var map = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(earth).getHoldingChunkMap();
            map.saveAll();
            helper.assertTrue(((com.voidreclaimer.mixin.SableHoldingChunkMapAccessor) map).void_reclaimer$held().values().stream()
                    .noneMatch(one -> one.data().bounds().maxY() > BEAMS_Y && one.data().bounds().minX() < FAR_END && one.data().bounds().maxX() > -33),
                    "Sable still holds the ships in memory");
        }).thenExecute(() -> {
            seen.add("on the disk " + asked.get());
            slab(server, space, at);
        }).thenIdle(2).thenExecute(() -> {
            name[0] = send(helper, server, space, at, "_newcomer");
            waits.mark(StationGameTests.shipNamed(space, name[0]));
        }).thenWaitUntil(() -> {
            ServerSubLevel ship = StationGameTests.shipNamed(space, name[0]);
            helper.assertTrue(ship == null || ship.getUserDataTag() != null && !ship.getUserDataTag().isEmpty(), "the newcomer has not reached the portal");
        }).thenExecute(() -> seen.add("turned back " + (StationGameTests.shipNamed(space, name[0]) != null))).thenExecuteFor(110, () -> {
            waits.hold(StationGameTests.shipNamed(space, name[0]));
            hold.run();
        }).thenExecute(() -> {
            seen.add("loaded " + (StationGameTests.shipNamed(earth, beside) != null) + " " + (StationGameTests.shipNamed(earth, far) != null));
            ServerSubLevel ship = StationGameTests.shipNamed(space, name[0]);
            if (ship != null) {
                RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(0, 0, -3.0), new Vector3d());
            }
        }).thenExecuteFor(60, hold).thenExecute(() -> {
            seen.add("crossed " + (StationGameTests.shipNamed(space, name[0]) == null && StationGameTests.shipNamed(earth, name[0]) != null));
            removeEverywhere(server, space, earth, at, name[0], beside, far);
            takeDownFrame(server, space, origin);
            letFarSideGo(earth);
            helper.assertTrue(seen.equals(List.of("in memory 1 touch, 2 come back", "on the disk 1 touch, 2 come back", "turned back true", "loaded true true", "crossed true")),
                    "the newcomer at a ship put away with one far off: " + seen);
        }).thenSucceed();
    }

    /** The far end of the ship that reaches away from Earth's gate, seven chunks past those {@link #forceGate} holds. */
    private static final int FAR_END = 140;

    /** Holds the chunks out to {@link #FAR_END}, or lets them go. */
    private static void forceFar(ServerLevel earth, boolean held) {
        for (int x = 2; x <= FAR_END >> 4; x++) {
            earth.setChunkForced(x, 0, held);
        }
    }

    /** A passenger who hovers beside the flank that comes to lie towards the parked ship is set down clear of that one too: the spot is a block further off. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_portal_room_aboard")
    public static void aPassengerBesideTheHullIsNotSetDownInTheShipNextToIt(GameTestHelper helper) {
        // At rest a twentieth of a block to the side, so that no rounding decides the spot: 7 across is just too near for the passenger, 8 is not.
        besideOne(helper, new BlockPos(1_822_400, 200, 3_000), 0, 0.05, (first, second, passenger) -> {
            double across = first.getCenter().x - second.getCenter().x;
            helper.assertTrue(Math.abs(across - 8) < 0.6 && !passenger.intersects(first), "the ship is set down " + across
                    + " across, not 8, its passenger at " + passenger + ", the one parked there at " + first);
        });
    }

    /** With both sides taken a ship is not set down close ahead of one that flies out faster than it does itself, but past its way. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_portal_way_ahead")
    public static void aShipIsNotSetDownCloseAheadOfAFasterOne(GameTestHelper helper) {
        besideOne(helper, new BlockPos(1_822_800, 200, 3_000), 8, 0, (first, second, passenger) -> {
            double across = Math.abs(first.getCenter().x - second.getCenter().x);
            helper.assertTrue(across > 6.4, "the ship is set down " + across + " across and " + (second.getCenter().z - first.getCenter().z)
                    + " out, in the way of the one that flies on");
        });
    }

    /** One that flies out no faster than the ship set down ahead of it is no reason to go further: at like speeds, straight ahead is clear. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_portal_way_alike")
    public static void aShipIsSetDownAheadOfOneThatFliesAsFast(GameTestHelper helper) {
        besideOne(helper, new BlockPos(1_823_200, 200, 3_000), SENT, 0, (first, second, passenger) -> {
            double across = Math.abs(first.getCenter().x - second.getCenter().x), out = second.getCenter().z - first.getCenter().z;
            helper.assertTrue(across < 0.6 && out > 6 && out < 9, "the ship is set down " + across + " across and " + out + " out, not straight ahead");
        });
    }

    /** What {@link #besideOne} is asked for: the first ship's box, the second's and its passenger's, as the second has just been set down. */
    private interface Beside {
        void check(net.minecraft.world.phys.AABB first, net.minecraft.world.phys.AABB second, net.minecraft.world.phys.AABB passenger);
    }

    /**
     * One ship lies before the gate, {@code aside} blocks to the side of where it landed, on its way out at {@code speed} blocks a second though held
     * in its place, and a second comes through with a passenger hovering 2 blocks off the flank that comes to lie towards the first's right. At a
     * speed a stone lies to each side of the first.
     */
    private static void besideOne(GameTestHelper helper, BlockPos origin, double speed, double aside, Beside asked) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        BlockPos at = origin.east(WIDTH / 2).above(1).south(3);
        String[] names = new String[2];
        ServerPlayer[] aboard = new ServerPlayer[1];
        Still lies = new Still();
        Runnable hold = () -> {
            ServerSubLevel first = StationGameTests.shipNamed(earth, names[0]);
            if (first != null && lies.at == null) {
                lies.mark(first);
                lies.at.x += aside;
            }
            lies.hold(first);
            if (first != null && speed != 0) {
                RigidBodyHandle.of(first).addLinearAndAngularVelocity(new Vector3d(0, 0, speed), new Vector3d());
            }
        };
        List<BlockPos> stones = new ArrayList<>();
        List<net.minecraft.world.phys.AABB> boxes = new ArrayList<>();
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            slab(server, space, at);
        }).thenIdle(2).thenExecute(() -> names[0] = send(helper, server, space, at, "_first")).thenWaitUntil(() ->
                helper.assertTrue(StationGameTests.shipNamed(earth, names[0]) != null, "the first ship has not crossed")).thenExecuteFor(20, hold).thenExecute(() -> {
            for (int side = -7; speed != 0 && side <= 7; side += 14) {
                stones.add(BlockPos.containing(lies.at.x + side, lies.at.y, lies.at.z));
            }
            stones.forEach(stone -> earth.setBlock(stone, Blocks.STONE.defaultBlockState(), 2));
            slab(server, space, at);
        }).thenExecuteFor(2, hold).thenExecute(() -> {
            names[1] = send(helper, server, space, at, "_second");
            aboard[0] = TestPlayers.survivalInDeepSpace(helper, at.getX() - 2.0, at.getY() + 0.2, at.getZ() + 2.5);
            com.voidreclaimer.flight.ShipFrame.carried(aboard[0], StationGameTests.shipNamed(space, names[1]).getUniqueId(), Vec3.ZERO);
        }).thenWaitUntil(() -> {
            hold.run();
            TestPlayers.acceptTeleports(aboard[0]);
            helper.assertTrue(StationGameTests.shipNamed(earth, names[1]) != null, "the second ship has not crossed");
        }).thenExecute(() -> {
            boolean came = aboard[0].level() == earth;
            boxes.add(boxOf(StationGameTests.shipNamed(earth, names[0])));
            boxes.add(boxOf(StationGameTests.shipNamed(earth, names[1])));
            boxes.add(aboard[0].getBoundingBox());
            TestPlayers.remove(aboard[0]);
            stones.forEach(stone -> earth.setBlock(stone, Blocks.AIR.defaultBlockState(), 2));
            removeEverywhere(server, space, earth, at, names);
            takeDownFrame(server, space, origin);
            forceGate(earth, false);
            helper.assertTrue(came, "the passenger was left behind");
            asked.check(boxes.get(0), boxes.get(1), boxes.get(2));
        }).thenSucceed();
    }

    private static net.minecraft.world.phys.AABB boxOf(ServerSubLevel ship) {
        var box = ship.boundingBox();
        return new net.minecraft.world.phys.AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    /** Two ships side by side reach the portal in the same look: both cross, the second set down clear of the first, which has only just been put together. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_portal_abreast")
    public static void twoShipsAbreastBothCrossAndLandApart(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_822_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        List<BlockPos> at = List.of(origin.above(1).south(3), origin.east(6).above(1).south(3));
        List<String> names = new ArrayList<>();
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            at.forEach(one -> slab(server, space, one));
        }).thenIdle(2).thenExecute(() -> at.forEach(one -> names.add(send(helper, server, space, one, "_abreast")))).thenWaitUntil(() ->
                helper.assertTrue(names.stream().anyMatch(name -> StationGameTests.shipNamed(earth, name) != null), "neither ship has crossed")).thenExecute(() -> {
            List<net.minecraft.world.phys.AABB> boxes = new ArrayList<>();
            for (String name : names) {
                ServerSubLevel ship = StationGameTests.shipNamed(earth, name);
                if (ship != null) {
                    var box = ship.boundingBox();
                    boxes.add(new net.minecraft.world.phys.AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
                }
            }
            removeEverywhere(server, space, earth, at.get(0), names.toArray(String[]::new));
            takeDownFrame(server, space, origin);
            helper.assertTrue(boxes.size() == 2 && !boxes.get(0).inflate(1.0).intersects(boxes.get(1)), "of two that came at once, these crossed: " + boxes);
        }).thenSucceed();
    }

    /**
     * Two long ships side by side, both askew, reach the portal in the same look. Each is put together square to the blocks and swings to its exact
     * way two ticks later: the second is set down clear of what the first swings into, and with room for its own swing (the review of land-beside).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_portal_abreast_askew")
    public static void twoShipsAskewAbreastSwingClearOfEachOther(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_845_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        List<BlockPos> at = List.of(origin.east(2).above(2).south(3), origin.east(8).above(2).south(3));
        List<String> names = new ArrayList<>();
        // A row in the way of a ship landing right before the gate, so wide that both go past it, further out: the first is moved too.
        List<BlockPos> stones = java.util.stream.IntStream.rangeClosed(-14, 14).mapToObj(x -> new BlockPos(x, com.voidreclaimer.earth.RuinedTerrain.BASE_Y + 2, -5)).toList();
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            stones.forEach(one -> earth.setBlock(one, Blocks.STONE.defaultBlockState(), 2));
            at.forEach(one -> {
                command(server, space, one, "fill " + one.getX() + " " + one.getY() + " " + one.getZ() + " " + one.getX() + " " + one.getY() + " " + (one.getZ() + 6) + " minecraft:stone");
                command(server, space, one, "sable assemble connected " + one.getX() + " " + one.getY() + " " + one.getZ());
            });
        }).thenIdle(2).thenExecute(() -> at.forEach(one -> {
            String name = send(helper, server, space, one, "_askew");
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            RigidBodyHandle.of(ship).teleport(new Vector3d(ship.logicalPose().position()), new org.joml.Quaterniond().rotateY(Math.toRadians(30)));
            names.add(name);
        })).thenWaitUntil(() ->
                helper.assertTrue(names.stream().anyMatch(name -> StationGameTests.shipNamed(earth, name) != null), "neither ship has crossed")).thenIdle(4).thenExecute(() -> {
            List<net.minecraft.world.phys.AABB> boxes = new ArrayList<>();
            for (String name : names) {
                ServerSubLevel ship = StationGameTests.shipNamed(earth, name);
                if (ship != null) {
                    var box = ship.boundingBox();
                    boxes.add(new net.minecraft.world.phys.AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
                }
            }
            removeEverywhere(server, space, earth, at.get(0), names.toArray(String[]::new));
            takeDownFrame(server, space, origin);
            stones.forEach(one -> earth.setBlock(one, Blocks.AIR.defaultBlockState(), 2));
            forceGate(earth, false);
            helper.assertTrue(boxes.size() == 2, "of two that came at once, these crossed: " + boxes);
            helper.assertTrue(stones.stream().noneMatch(one -> boxes.stream().anyMatch(box -> box.minX < one.getX() + 1 && box.maxX > one.getX() && box.minZ < -4 && box.maxZ > -5)),
                    "a ship came out where the stones lie, so the first was not moved: " + boxes);
            helper.assertTrue(boxes.stream().allMatch(box -> box.getXsize() > 3.5), "the ships did not swing askew, so this shows nothing: " + boxes);
            helper.assertTrue(!boxes.get(0).inflate(1.0).intersects(boxes.get(1)), "one swung to within a block of the other: " + boxes);
        }).thenSucceed();
    }

    /** A ship that comes askew where a wall stands on each side of its landing spot is set down where its ends swing clear of them (known issue portal-tilted-ship-swings-into-another). */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "ship_portal_swing_beside")
    public static void aShipThatWouldSwingIntoAWallLandsBesideIt(GameTestHelper helper) {
        askewBetweenWalls(helper, new BlockPos(1_846_000, 200, 3_000), false);
    }

    /** As above with no clear spot before the gate: it takes its own spot all the same, as it did before, rather than be turned back. */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "ship_portal_swing_no_other")
    public static void aShipThatWouldSwingIntoAWallStillCrossesWithNoOtherSpot(GameTestHelper helper) {
        askewBetweenWalls(helper, new BlockPos(1_847_000, 200, 3_000), true);
    }

    /**
     * Sends a ship seven blocks long, yawed 30°, through to see where it lands, then a second like it with a wall along each side of that spot,
     * which its blocks clear as they are set down and its ends do not once it is turned; {@code beams}: every other spot is taken.
     */
    private static void askewBetweenWalls(GameTestHelper helper, BlockPos origin, boolean beams) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        BlockPos at = origin.east(WIDTH / 2).above(2).south(3);
        String wide = "vr_test_" + at.getX() + "_wide";
        String[] names = new String[2];
        Vector3d[] spot = new Vector3d[2];
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
        Still over = new Still();
        Runnable hold = () -> over.hold(StationGameTests.shipNamed(earth, wide));
        java.util.function.IntConsumer sendAskew = i -> {
            names[i] = send(helper, server, space, at, "_askew" + i);
            ServerSubLevel ship = StationGameTests.shipNamed(space, names[i]);
            RigidBodyHandle.of(ship).teleport(new Vector3d(ship.logicalPose().position()), new org.joml.Quaterniond().rotateY(Math.toRadians(30)));
        };
        Runnable build = () -> {
            command(server, space, at, "fill " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + at.getX() + " " + at.getY() + " " + (at.getZ() + 6) + " minecraft:stone");
            command(server, space, at, "sable assemble connected " + at.getX() + " " + at.getY() + " " + at.getZ());
        };
        java.util.function.IntConsumer crossed = i -> {
            hold.run();
            ServerSubLevel ship = StationGameTests.shipNamed(earth, names[i]);
            ServerSubLevel back = StationGameTests.shipNamed(space, names[i]);
            helper.assertTrue(ship != null || i == 1 && back != null && back.getUserDataTag() != null && !back.getUserDataTag().isEmpty(), "ship " + i + " has not crossed");
            spot[i] = ship == null ? null : new Vector3d(ship.logicalPose().position());
        };
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> helper.assertTrue(gateTicks(earth), "Earth's gate does not tick")).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            build.run();
        }).thenIdle(2).thenExecute(() -> sendAskew.accept(0)).thenWaitUntil(() -> crossed.accept(0)).thenIdle(4).thenExecute(() -> {
            removeEverywhere(server, space, earth, at, names[0]);
            BlockPos middle = BlockPos.containing(spot[0].x, spot[0].y, spot[0].z);
            for (int along = -4; along <= 4; along++) {
                for (int side = -1; side <= 1; side += 2) {
                    BlockPos wall = middle.offset(side, 0, along);
                    was.put(wall, earth.getBlockState(wall));
                    earth.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
                }
            }
            if (beams) {
                beams(server, earth, 20, -5);
            }
            build.run();
        }).thenIdle(2).thenExecute(() -> {
            if (beams) {
                nameBeams(helper, server, earth, 20, -5, wide);
            }
            sendAskew.accept(1);
        }).thenWaitUntil(() -> crossed.accept(1)).thenExecute(() -> {
            was.forEach((wall, state) -> earth.setBlock(wall, state, 2));
            removeEverywhere(server, space, earth, at, names[1], wide);
            takeDownFrame(server, space, origin);
            forceGate(earth, false);
            String facts = "the first set down at " + spot[0] + ", the second between walls at " + spot[1];
            helper.assertTrue(spot[1] != null, "the second ship was turned back: " + facts);
            double moved = Math.hypot(spot[1].x - spot[0].x, spot[1].z - spot[0].z);
            helper.assertTrue(beams ? moved < 0.5 : moved > 2.5, (beams ? "with no other spot it did not take its own: " : "it was set down where its ends swing into the walls: ") + facts);
        }).thenSucceed();
    }

    /** Holds the chunks round Earth's gate, where every ship lands, or lets them go: with nobody there, a ship is put away as it lands. */
    private static void forceGate(ServerLevel earth, boolean held) {
        for (int x = -2; x <= 1; x++) {
            for (int z = -2; z <= 1; z++) {
                earth.setChunkForced(x, z, held);
            }
        }
    }

    /** Lets go of what a turned-back ship keeps loaded round Earth's gate for half a minute, or the next batch's test finds the gate still ticking. */
    private static void letFarSideGo(ServerLevel earth) {
        for (int x = -2; x <= FAR_END >> 4; x++) {
            for (int z = -2; z <= 1; z++) {
                for (int reach = 1; reach <= com.voidreclaimer.earth.ShipPortalTravel.MOST_FAR_CHUNKS; reach++) {
                    var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                    earth.getChunkSource().removeRegionTicket(com.voidreclaimer.earth.ShipPortalTravel.FAR_SIDE, chunk, reach, chunk);
                }
            }
        }
    }

    /** Whether the chunks {@link #forceGate} holds all tick. */
    private static boolean gateTicks(ServerLevel earth) {
        for (int x = -2; x <= 1; x++) {
            for (int z = -2; z <= 1; z++) {
                if (!earth.isPositionEntityTicking(new BlockPos(x * 16, 80, z * 16))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** How high over Earth's gate the {@link #beams} go: over every hill round it. */
    private static final int BEAMS_Y = com.voidreclaimer.earth.RuinedTerrain.BASE_Y + 18;

    /**
     * Two beams crossed over Earth's gate, with a leg down at {@code x}, {@code z} to the row a ship lands in, put together as one ship: its box
     * reaches over every spot looked for, and its leg alone is as low as a ship landing there.
     */
    private static void beams(MinecraftServer server, ServerLevel earth, int x, int z) {
        BlockPos top = new BlockPos(x, BEAMS_Y, z);
        command(server, earth, top, "fill -32 " + BEAMS_Y + " " + z + " 31 " + BEAMS_Y + " " + z + " minecraft:stone");
        command(server, earth, top, "fill " + x + " " + BEAMS_Y + " -8 " + x + " " + BEAMS_Y + " 30 minecraft:stone");
        command(server, earth, top, "fill " + x + " " + (com.voidreclaimer.earth.RuinedTerrain.BASE_Y + 2) + " " + z + " " + x + " " + BEAMS_Y + " " + z + " minecraft:stone");
        command(server, earth, top, "sable assemble connected " + x + " " + BEAMS_Y + " " + z);
    }

    /** Names the ship {@link #beams} just put together, and fails when it is not all of them. */
    private static void nameBeams(GameTestHelper helper, MinecraftServer server, ServerLevel earth, int x, int z, String name) {
        AeronauticsGameTests.nameShip(server, earth, new BlockPos(x, BEAMS_Y, z));
        ServerSubLevel beams = StationGameTests.shipNamed(earth, "vr_test_" + x);
        int blocks = beams == null ? 0 : StationAssembly.blocksOf(earth, beams).size();
        helper.assertTrue(blocks == 64 + 38 + 16, "the beams beyond are not one ship of 118 blocks but " + blocks);
        beams.setName(name);
    }

    /** Keeps a ship at rest where it first saw it, as one that cannot fly on lies there: Earth pulls every ship. */
    private static final class Still {
        Vector3d at;
        private org.joml.Quaterniond turned;

        void mark(ServerSubLevel ship) {
            at = new Vector3d(ship.logicalPose().position());
            turned = new org.joml.Quaterniond(ship.logicalPose().orientation());
        }

        void hold(ServerSubLevel ship) {
            RigidBodyHandle body = ship == null ? null : RigidBodyHandle.of(ship);
            if (body == null || !body.isValid()) {
                return;
            }
            if (at == null) {
                mark(ship);
            }
            body.teleport(new Vector3d(at), new org.joml.Quaterniond(turned));
            body.addLinearAndAngularVelocity(body.getLinearVelocity(new Vector3d()).negate(), body.getAngularVelocity(new Vector3d()).negate());
        }
    }

    /** Removes the ships of these names on both sides of the portal. */
    private static void removeEverywhere(MinecraftServer server, ServerLevel space, ServerLevel earth, BlockPos at, String... names) {
        for (String name : names) {
            command(server, space, at, "sable remove @e[name=" + name + ",limit=1]");
            command(server, earth, new BlockPos(0, 80, 0), "sable remove @e[name=" + name + ",limit=1]");
        }
    }

    /** A 5 by 5 stone ship at {@code at}, put together. */
    private static void slab(MinecraftServer server, ServerLevel space, BlockPos at) {
        int x = at.getX(), y = at.getY(), z = at.getZ();
        command(server, space, at, "fill " + x + " " + y + " " + z + " " + (x + 4) + " " + y + " " + (z + 4) + " minecraft:stone");
        command(server, space, at, "sable assemble connected " + x + " " + y + " " + z);
    }

    /** How fast {@link #send} sends a ship, blocks a second. */
    private static final double SENT = 3.0;

    /** Names the ship just put together at {@code at} and sends it north into the pane; its name. */
    private static String send(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos at, String which) {
        AeronauticsGameTests.nameShip(server, space, at);
        ServerSubLevel ship = StationGameTests.shipNamed(space, "vr_test_" + at.getX());
        helper.assertTrue(ship != null, "no ship to send: " + which);
        ship.setName("vr_test_" + at.getX() + which);
        RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(0, 0, -SENT), new Vector3d());
        return ship.getName();
    }

    /**
     * A ship the portal turns back drifts on through the pane, and the pane sent whoever was aboard to the far side alone. A ship too wide for the
     * gate is turned back; a body held aboard it, standing in the pane, is left alone while the ship cools down, and one aboard nothing is sent as
     * ever. Once the ship has cooled down, at rest, the pane sends the body aboard too: a ship parked in a portal keeps nobody from using it.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "ship_portal_turned_back_crew")
    public static void theCrewOfAShipTurnedBackIsNotSentOnAlone(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_824_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        force(space, origin);
        BlockPos at = origin.east(WIDTH / 2).above(1).north(5);
        BlockPos pane = origin.east(WIDTH / 2).above(1);
        String name = "vr_test_" + at.getX();
        ServerPlayer[] bodies = new ServerPlayer[2];
        java.util.function.IntFunction<Boolean> sent = i -> {
            bodies[i].portalProcess = null;
            space.getBlockState(pane).entityInside(space, pane, bodies[i]);
            boolean on = bodies[i].portalProcess != null;
            bodies[i].portalProcess = null;
            return on;
        };
        java.util.function.LongSupplier cooldown = () -> {
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            return ship == null || ship.getUserDataTag() == null ? 0 : ship.getUserDataTag().getLong(COOLDOWN_TAG) - space.getGameTime();
        };
        List<String> facts = new java.util.ArrayList<>();
        boolean[] ok = new boolean[3];
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            int x = at.getX(), y = at.getY(), z = at.getZ();
            command(server, space, at, "fill " + (x - WIDTH / 2 - 2) + " " + y + " " + z + " " + (x + WIDTH / 2 + 1) + " " + y + " " + z + " minecraft:stone");
            command(server, space, at, "sable assemble connected " + x + " " + y + " " + z);
        }).thenIdle(2).thenExecute(() -> {
            AeronauticsGameTests.nameShip(server, space, at);
            RigidBodyHandle.of(StationGameTests.shipNamed(space, name)).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
        }).thenWaitUntil(() -> helper.assertTrue(cooldown.getAsLong() > 0, "the ship has not been turned back")).thenExecute(() -> {
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            handle.addLinearAndAngularVelocity(handle.getLinearVelocity(new Vector3d()).negate(), handle.getAngularVelocity(new Vector3d()).negate());
            var middle = ship.logicalPose().position();
            handle.teleport(new Vector3d(middle.x(), middle.y(), origin.getZ() - 1.5), new org.joml.Quaterniond(ship.logicalPose().orientation()));
        }).thenIdle(3).thenExecute(() -> {
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            for (int i = 0; i < 2; i++) {
                bodies[i] = TestPlayers.survivalInDeepSpace(helper, pane.getX() + 0.5, pane.getY(), origin.getZ() - 0.3);
            }
            com.voidreclaimer.space.hold.Holds.hold(bodies[0], ship, net.minecraft.core.Direction.UP, HeldDecks.PULL);
            boolean crew = com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, ship).contains(bodies[0]);
            boolean aboardSent = sent.apply(0);
            boolean freeSent = sent.apply(1);
            List<String> why = com.voidreclaimer.earth.ShipPortalTravel.whyLines(space, bodies[0]);
            facts.add("turned back, " + cooldown.getAsLong() + " ticks to go: crew " + crew + ", aboard sent " + aboardSent + ", free sent " + freeSent + ", why " + why);
            ok[0] = cooldown.getAsLong() > 0 && crew && !aboardSent && freeSent && why.stream().anyMatch(line -> line.contains("yes, just turned back"));
        }).thenWaitUntil(() -> helper.assertTrue(cooldown.getAsLong() < 0, "the ship is still cooling down")).thenExecute(() -> {
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            boolean crew = com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, ship).contains(bodies[0]);
            boolean aboardSent = sent.apply(0);
            facts.add("cooled down, at rest: crew " + crew + ", aboard sent " + aboardSent);
            ok[1] = crew && aboardSent;
            // A long or slow ship whose stern is still in the pane once the five seconds are over: neither the mark nor its middle says it any more.
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            var middle = ship.logicalPose().position();
            handle.teleport(new Vector3d(middle.x(), middle.y(), origin.getZ() + 0.5), new org.joml.Quaterniond(ship.logicalPose().orientation()));
            var data = ship.getUserDataTag();
            data.putLong(COOLDOWN_TAG, space.getGameTime() + 100);
            ship.setUserDataTag(data);
        }).thenIdle(2).thenExecute(() -> {
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            boolean restSent = sent.apply(0);
            RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(0, 0, 0.2), new Vector3d());
            boolean movingSent = sent.apply(0), freeSent = sent.apply(1);
            facts.add("across the plane, no mark: at rest aboard sent " + restSent + ", moving aboard sent " + movingSent + ", free sent " + freeSent);
            ok[2] = restSent && !movingSent && freeSent;
        }).thenIdle(2).thenExecute(() -> {
            // Its stern just out of the plane: a body at the very edge is still in the pane.
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            var middle = ship.logicalPose().position();
            handle.teleport(new Vector3d(middle.x(), middle.y(), origin.getZ() + 1.3), new org.joml.Quaterniond(ship.logicalPose().orientation()));
        }).thenWaitUntil(() -> {
            double past = StationGameTests.shipNamed(space, name).boundingBox().minZ() - origin.getZ() - 0.5;
            helper.assertTrue(past > 0.0, "the ship's stern is " + past + " past the plane");
        }).thenExecute(() -> {
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            boolean sternSent = sent.apply(0), freeSent = sent.apply(1);
            double past = ship.boundingBox().minZ() - origin.getZ() - 0.5;
            facts.add("its stern " + past + " past the plane: aboard sent " + sternSent + ", free sent " + freeSent);
            ok[2] &= past > 0.0 && past < 0.5 && !sternSent && freeSent;
            com.voidreclaimer.space.hold.Holds.release(bodies[0]);
            for (ServerPlayer body : bodies) {
                TestPlayers.remove(body);
            }
            command(server, space, at, "sable remove @e[name=" + name + ",limit=1]");
            takeDownFrame(server, space, origin);
            helper.assertTrue(ok[0], "the pane does not leave a turned-back ship's crew to it, and nobody else: " + facts);
            helper.assertTrue(ok[1], "a ship parked by the portal keeps its crew from using it: " + facts);
            helper.assertTrue(ok[2], "the pane does not leave the crew to a ship that moves while it lies across the plane, or keeps a parked one's: " + facts);
        }).thenSucceed();
    }

    /**
     * A crew member standing out ahead of its ship's bow (on the bow's face in Mag Boots, or a big body at the edge) reaches the pane while
     * the hull is still two blocks off the plane, out of a crossing's own reach: the pane still leaves it to the ship moving in (the review
     * of 2026-11-29, the pane's window {@code HELD_NEAR} wider than the crossing's).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_portal_crew")
    public static void aCrewMemberOutAheadOfTheBowIsKeptForItsShip(GameTestHelper helper) {
        BlockPos origin = new BlockPos(123_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                // Its bow's face two blocks short of the pane's middle: a crossing does not count it at the plane yet.
                var start = body.logicalPose().position();
                RigidBodyHandle.of(body).teleport(new Vector3d(start.x(), start.y(), start.z() + 1.5), new org.joml.Quaterniond(body.logicalPose().orientation()));
                helper.runAfterDelay(3, () -> {
                    // Level with the deck, out ahead of the bow's face (now 1.5 short of the pane's block) with its box's front at the pane.
                    ServerPlayer outAhead = TestPlayers.survivalInDeepSpace(helper, ship.getX() + 0.5, ship.getY(), origin.getZ() - 0.3);
                    com.voidreclaimer.space.hold.Holds.hold(outAhead, body, net.minecraft.core.Direction.UP, HeldDecks.PULL);
                    RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 1.0), new Vector3d());
                    BlockPos pane = origin.east(WIDTH / 2).above(1);
                    var paneState = space.getBlockState(pane);
                    boolean lit = paneState.is(ModBlocks.ATMOSPHERIC_PORTAL.get());
                    boolean crew = com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, body).contains(outAhead);
                    outAhead.portalProcess = null;
                    paneState.entityInside(space, pane, outAhead);
                    boolean sent = outAhead.portalProcess != null;
                    var bounds = body.boundingBox();
                    String facts = "pane lit " + lit + ", crew " + crew + ", sent " + sent + ", the hull's bow face at z " + (bounds == null ? "?" : bounds.maxZ())
                            + ", the pane's middle at z " + (origin.getZ() + 0.5);
                    outAhead.portalProcess = null;
                    com.voidreclaimer.space.hold.Holds.release(outAhead);
                    TestPlayers.remove(outAhead);
                    command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
                    helper.assertTrue(lit && crew, "no pane, or the body ahead of the bow is no crew: " + facts);
                    helper.assertTrue(!sent, "the pane sent a crew member out ahead of its ship's bow on alone, the hull two blocks off: " + facts);
                    takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
                    helper.succeed();
                });
            });
        });
    }

    /** Each message in {@code told} (system chat packets) as "chat KEY", or "bar KEY" for one on the action bar. */
    private static java.util.List<String> saidKeys(java.util.List<net.minecraft.network.protocol.Packet<?>> told) {
        java.util.List<String> keys = new java.util.ArrayList<>();
        for (var packet : told) {
            if (packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket said) {
                String key = said.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words ? words.getKey()
                        : said.content().getString();
                keys.add((said.overlay() ? "bar " : "chat ") + key);
            }
        }
        return keys;
    }

    private static void crewAtThePane(GameTestHelper helper, MinecraftServer server, ServerLevel space, BlockPos origin, BlockPos ship, String name,
            ServerSubLevel body) {
        net.minecraft.core.Direction up = net.minecraft.core.Direction.UP;
        Vec3 bow = Vec3.atBottomCenterOf(ship.offset(1, 1, 1));
        ServerPlayer aboard = TestPlayers.survivalInDeepSpace(helper, bow.x, bow.y, bow.z);
        com.voidreclaimer.space.hold.Holds.hold(aboard, body, up, HeldDecks.PULL);
        ServerPlayer freighter = TestPlayers.survivalInDeepSpace(helper, bow.x - 2, bow.y, bow.z);
        com.voidreclaimer.body.Bodies.store(freighter, TestBodies.of(helper, TestBodies.FREIGHTER));
        com.voidreclaimer.space.hold.Holds.hold(freighter, body, up, HeldDecks.PULL);
        ServerPlayer afield = TestPlayers.survivalInDeepSpace(helper, bow.x, bow.y + 10, bow.z - 4);
        com.voidreclaimer.space.hold.Holds.hold(afield, body, up, HeldDecks.PULL);
        ServerPlayer grounded = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 3.5, origin.getY() + 1, origin.getZ() + 0.5);
        com.voidreclaimer.space.hold.Holds.holdInWorld(grounded, up, HeldDecks.PULL, com.voidreclaimer.space.hold.HoldRule.axis(up));
        ServerPlayer free = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 5.5, origin.getY() + 1, origin.getZ() + 0.5);
        ServerPlayer[] all = {aboard, freighter, afield, grounded, free};
        String[] names = {"aboard", "freighter", "afield", "grounded", "free"};
        BlockPos pane = origin.east(1).above(1);
        var paneState = space.getBlockState(pane);
        boolean lit = paneState.is(ModBlocks.ATMOSPHERIC_PORTAL.get());
        java.util.function.Function<java.util.List<ServerPlayer>, String> named = list -> list.stream()
                .map(p -> names[java.util.Arrays.asList(all).indexOf(p)]).toList().toString();
        // The held ones are crew only by our own count: Sable must not already track them, or the count is not what is tested.
        AeronauticsGameTests.assertUntracked(helper, aboard, "the body held on the deck");
        AeronauticsGameTests.assertUntracked(helper, freighter, "the freighter-sized body held on the deck");
        var crew = com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, body);
        var across = new java.util.ArrayList<>(crew);
        // What the crossing tells each: the one it leaves is told the vessel went without it, never the pane's words, which send it down aboard one.
        var toldFreighter = TestPlayers.recordPackets(freighter, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
        var toldAboard = TestPlayers.recordPackets(aboard, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
        com.voidreclaimer.earth.ShipPortalTravel.leaveTheTooBig(space, across);
        java.util.List<String> leftWords = saidKeys(toldFreighter);
        java.util.List<String> crewWords = saidKeys(toldAboard);
        TestPlayers.stopRecording(freighter);
        TestPlayers.stopRecording(aboard);
        // The pane's own test of whether it sets each on its way: with the ship still beside it, then moving through it.
        java.util.function.Supplier<String> sent = () -> {
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < all.length; i++) {
                all[i].portalProcess = null;
                paneState.entityInside(space, pane, all[i]);
                out.append(names[i]).append(all[i].portalProcess != null ? " sent" : " kept").append(i < all.length - 1 ? ", " : "");
            }
            return out.toString();
        };
        String still = sent.get();
        RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 1.0), new Vector3d());
        String passing = sent.get();
        // debug portal why, read now: the held one's reasons, the one a field holds far off, and one aboard nothing.
        java.util.List<String> whyAboard = com.voidreclaimer.earth.ShipPortalTravel.whyLines(space, aboard);
        java.util.List<String> whyAfield = com.voidreclaimer.earth.ShipPortalTravel.whyLines(space, afield);
        java.util.List<String> whyFree = com.voidreclaimer.earth.ShipPortalTravel.whyLines(space, free);
        String facts = "crew " + named.apply(crew) + ", across " + named.apply(across) + "; still: " + still + "; passing through: " + passing + "; pane lit " + lit;
        for (ServerPlayer player : all) {
            player.portalProcess = null;
            com.voidreclaimer.space.hold.Holds.release(player);
            TestPlayers.remove(player);
        }
        command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
        helper.assertTrue(lit, "no pane to stand in: " + facts);
        helper.assertTrue(crew.contains(aboard) && crew.contains(freighter), "a body held on the deck is not its crew, so a crossing would leave it behind: " + facts);
        helper.assertTrue(!crew.contains(afield), "a body a field holds ten blocks off the hull is counted as crew, and would be set down off the arrived hull: " + facts);
        helper.assertTrue(!crew.contains(grounded) && !crew.contains(free), "a body not aboard is counted as crew: " + facts);
        helper.assertTrue(across.contains(aboard) && !across.contains(freighter), "the crossing should take the held body and leave the freighter, too big for the portal: " + facts);
        helper.assertTrue(leftWords.equals(java.util.List.of("chat message.void_reclaimer.ship_portal.left_behind")) && crewWords.isEmpty(),
                "the body left behind should be told in the chat that the vessel went without it, and the crew nothing: " + leftWords + ", crew " + crewWords);
        helper.assertTrue(still.startsWith("aboard sent"), "the pane keeps a body on a ship that is not passing through: " + facts);
        helper.assertTrue(passing.startsWith("aboard kept"), "the pane sent a body held aboard its ship passing through on alone: " + facts);
        helper.assertTrue(passing.contains("afield sent") && passing.contains("grounded sent") && passing.contains("free sent"),
                "the pane no longer sends a body that is not aboard: " + facts);
        helper.assertTrue(whyAboard.stream().anyMatch(line -> line.contains("held in its frame, 0.0 off its blocks") && line.endsWith(": crew"))
                && whyAboard.stream().anyMatch(line -> line.contains("the pane leaves") && line.contains("to it: yes")),
                "debug portal why does not say the held one is crew and left to its ship: " + whyAboard);
        helper.assertTrue(whyAfield.stream().anyMatch(line -> line.endsWith(": not crew"))
                && whyAfield.stream().noneMatch(line -> line.contains("to it: yes")), "debug portal why calls the far one crew: " + whyAfield);
        helper.assertTrue(whyFree.stream().anyMatch(line -> line.contains("aboard no ship")), "debug portal why for a free body: " + whyFree);
        takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
        helper.succeed();
    }

    /**
     * A crew member held on a wall of a ship the far side can't assemble lands clear of the loose hull (known issue
     * held-crew-off-the-deck-crosses-into-the-hull): its spot is where a let-go would set it, lifted along its up until its upright box is
     * clear of the ship's blocks (`Holds.clearSpot`), not its feet on the wall, which would put half its box in the wall's loose block.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ship_portal_wall")
    public static void aCrewMemberHeldOnAWallLandsClearOfTheLooseHull(GameTestHelper helper) {
        BlockPos origin = new BlockPos(134_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(earth, new BlockPos(0, 0, com.voidreclaimer.earth.PortalTravel.GATE_Z));
        clearLooseHull(earth);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            // A deck of three stones along the way it goes, and a wall of two on its middle: the body is held on the wall's east face.
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + x + " " + y + " " + (z - 1) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "fill " + x + " " + (y + 1) + " " + z + " " + x + " " + (y + 2) + " " + z + " minecraft:stone");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                // Moved up so its bow's face is half a block short of the pane's middle: it crosses within a tick or two, before the body, a
                // test player nobody moves, falls behind the wall it is held on.
                var start = body.logicalPose().position();
                RigidBodyHandle.of(body).teleport(new Vector3d(start.x(), start.y(), start.z() + 2.5), new org.joml.Quaterniond(body.logicalPose().orientation()));
                helper.runAfterDelay(3, () -> heldOnTheWall(helper, server, space, earth, origin, ship, name, body));
            });
        });
    }

    private static void heldOnTheWall(GameTestHelper helper, MinecraftServer server, ServerLevel space, ServerLevel earth, BlockPos origin, BlockPos built, String name,
            ServerSubLevel body) {
        int x = built.getX(), y = built.getY();
        double z = built.getZ() + 2.5;
        BlockPos ship = built;
        // Its feet on the wall's east face, its up the ship's east: upright, half its box would be in the wall.
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x + 1.0, y + 1.1, z + 0.5);
        com.voidreclaimer.space.hold.Holds.hold(player, body, net.minecraft.core.Direction.EAST, HeldDecks.PULL);
        Vec3 spot = com.voidreclaimer.space.hold.Holds.clearSpot(player);
        // One hung under the deck, its up the world's down: its upright box is a whole body's height in the deck and the wall, more than
        // a let-go lifts; its clear spot is under the deck by that height (it is taken away before the crossing).
        ServerPlayer under = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y, z + 0.5);
        com.voidreclaimer.space.hold.Holds.hold(under, body, net.minecraft.core.Direction.DOWN, HeldDecks.PULL);
        Vec3 underSpot = com.voidreclaimer.space.hold.Holds.clearSpot(under);
        com.voidreclaimer.space.hold.Holds.release(under);
        TestPlayers.remove(under);
        helper.assertTrue(underSpot.y <= y - 1.8 + 1e-6, "the body hung under the deck is not set down clear below it: " + underSpot + " (the deck's underside at y " + y + ")");
        helper.assertTrue(com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, body).contains(player), "the body held on the wall is not crew");
        com.voidreclaimer.earth.ShipPortalTravel.UNASSEMBLED_FOR_TESTS.add(name);
        RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 1), new Vector3d());
        helper.runAfterDelay(CROSS_TICKS, () -> {
            com.voidreclaimer.earth.ShipPortalTravel.UNASSEMBLED_FOR_TESTS.remove(name);
            ServerPlayer now = server.getPlayerList().getPlayer(player.getUUID());
            boolean onEarth = now != null && now.level() == earth;
            net.minecraft.world.phys.AABB box = now == null ? null : now.getBoundingBox();
            boolean clear = onEarth && earth.noCollision(box);
            String report = "the clear spot " + spot + " (its feet at " + player.position() + " before), on Earth " + onEarth + " at "
                    + (now == null ? "nowhere" : now.position()) + ", its box clear of blocks " + clear;
            TestPlayers.remove(player);
            clearLooseHull(earth);
            ServerSubLevel left = StationGameTests.shipNamed(space, name);
            if (left != null) {
                command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
            }
            helper.assertTrue(spot.x > x + 1.25, "the clear spot is not lifted off the wall's face: " + report);
            helper.assertTrue(onEarth, "the body held on the wall stayed behind: " + report);
            helper.assertTrue(clear, "the body held on the wall landed with its box in the loose hull: " + report);
            takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
            helper.succeed();
        });
    }

    /**
     * A crew member hung under the hull of a ship the far side can't assemble lands clear of the ground (known issue
     * crew-under-hull-lands-in-ground): set down below the hull by its clear spot, it would by the hull's own lowest block land a block or
     * two into the gate's floor, so the far side places the hull by its crew's lowest feet as well.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ship_portal_under")
    public static void aCrewMemberHungUnderTheHullLandsClearOfTheGround(GameTestHelper helper) {
        BlockPos origin = new BlockPos(136_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(earth, new BlockPos(0, 0, com.voidreclaimer.earth.PortalTravel.GATE_Z));
        clearLooseHull(earth);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            // A deck of three stones along the way it goes, two blocks above the opening's floor so a body hangs under it inside the opening.
            BlockPos ship = origin.east(WIDTH / 2).above(2).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + x + " " + y + " " + (z - 1) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                // Moved up so its bow's face is half a block short of the pane's middle: it crosses within a tick or two.
                var start = body.logicalPose().position();
                RigidBodyHandle.of(body).teleport(new Vector3d(start.x(), start.y(), start.z() + 2.5), new org.joml.Quaterniond(body.logicalPose().orientation()));
                helper.runAfterDelay(3, () -> {
                    double zNow = z + 2.5;
                    // Its feet on the deck's underside, its up the world's down.
                    ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y, zNow + 0.5);
                    com.voidreclaimer.space.hold.Holds.hold(player, body, net.minecraft.core.Direction.DOWN, HeldDecks.PULL);
                    Vec3 spot = com.voidreclaimer.space.hold.Holds.clearSpot(player);
                    helper.assertTrue(com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, body).contains(player), "the body hung under the deck is not crew");
                    // Ground under where the hull lands beyond Earth's gate, its top the gate's floor row, as ruined Earth has: by the
                    // hull's lowest block alone, the body hung under it would be set down in it.
                    BlockPos base = BlockPos.containing(com.voidreclaimer.earth.PortalTravel.ensureGate(earth, WIDTH, HEIGHT).centerBottom());
                    java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
                    for (BlockPos at : BlockPos.betweenClosed(base.offset(-7, -2, 1), base.offset(7, 0, 9))) {
                        was.put(at.immutable(), earth.getBlockState(at));
                        earth.setBlock(at, Blocks.SMOOTH_STONE.defaultBlockState(), 2);
                    }
                    com.voidreclaimer.earth.ShipPortalTravel.UNASSEMBLED_FOR_TESTS.add(name);
                    RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 1), new Vector3d());
                    helper.runAfterDelay(CROSS_TICKS, () -> {
                        com.voidreclaimer.earth.ShipPortalTravel.UNASSEMBLED_FOR_TESTS.remove(name);
                        ServerPlayer now = server.getPlayerList().getPlayer(player.getUUID());
                        boolean onEarth = now != null && now.level() == earth;
                        boolean clear = onEarth && earth.noCollision(now.getBoundingBox());
                        int[] loose = clearLooseHull(earth);
                        // The ground put back as it was.
                        was.forEach((at, state) -> earth.setBlock(at, state, 2));
                        String report = "its clear spot " + spot + ", on Earth " + onEarth + " at " + (now == null ? "nowhere" : now.position())
                                + ", its box clear of blocks " + clear + " (the ground's top at y " + (base.getY() + 1) + "); the loose hull's stones " + loose[0];
                        TestPlayers.remove(player);
                        ServerSubLevel left = StationGameTests.shipNamed(space, name);
                        if (left != null) {
                            command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
                        }
                        helper.assertTrue(spot.y <= y - 1.8 + 1e-6, "the body hung under the deck is not set down below it: " + report);
                        helper.assertTrue(onEarth, "the body hung under the deck stayed behind: " + report);
                        helper.assertTrue(clear, "the body hung under the deck landed in the ground or the hull: " + report);
                        takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * Who is held near enough to a turned ship to be its crew is measured in the ship's own frame (known issue
     * held-crew-turned-ship-loose-box): round a 12-long hull turned 45° the ship's world box reaches far past its blocks at the corners, and a
     * body a field holds in such a corner, some six blocks off the hull, is no crew; one held on the hull itself still is.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_portal_turned")
    public static void aBodyHeldInATurnedShipsCornerIsNoCrew(GameTestHelper helper) {
        BlockPos origin = new BlockPos(135_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            int x = origin.getX(), y = origin.getY(), z = origin.getZ();
            command(server, space, origin, "fill " + (x - 6) + " " + y + " " + z + " " + (x + 5) + " " + y + " " + z + " minecraft:stone");
            command(server, space, origin, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, origin);
                String name = "vr_test_" + origin.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                var middle = body.logicalPose().position();
                RigidBodyHandle.of(body).teleport(new Vector3d(middle.x(), middle.y(), middle.z()), new org.joml.Quaterniond().rotateY(Math.toRadians(45)));
                helper.runAfterDelay(3, () -> {
                    var bounds = body.boundingBox();
                    var now = body.logicalPose().position();
                    // On the hull: a block above its middle. In the world box's corner: as far from the turned hull as that box allows.
                    ServerPlayer onHull = TestPlayers.survivalInDeepSpace(helper, now.x(), now.y() + 0.5, now.z());
                    ServerPlayer inCorner = TestPlayers.survivalInDeepSpace(helper, bounds.minX() + 0.4, now.y() + 0.5, bounds.minZ() + 0.4);
                    com.voidreclaimer.space.hold.Holds.hold(onHull, body, net.minecraft.core.Direction.UP, HeldDecks.PULL);
                    com.voidreclaimer.space.hold.Holds.hold(inCorner, body, net.minecraft.core.Direction.UP, HeldDecks.PULL);
                    var crew = com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, body);
                    String facts = "world box x " + bounds.minX() + ".." + bounds.maxX() + ", z " + bounds.minZ() + ".." + bounds.maxZ()
                            + "; on the hull crew " + crew.contains(onHull) + ", in the corner crew " + crew.contains(inCorner)
                            + " (its distance to the line of the hull " + Math.abs((inCorner.getX() - now.x()) + (inCorner.getZ() - now.z())) / Math.sqrt(2) + ")";
                    for (ServerPlayer player : new ServerPlayer[] {onHull, inCorner}) {
                        com.voidreclaimer.space.hold.Holds.release(player);
                        TestPlayers.remove(player);
                    }
                    command(server, space, origin, "sable remove @e[name=" + name + ",limit=1]");
                    helper.assertTrue(crew.contains(onHull), "a body held on the turned hull is no crew: " + facts);
                    helper.assertTrue(!crew.contains(inCorner), "a body held in the turned ship's world-box corner, far off its blocks, is crew: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A tilted ship's crew turns with its hull (known issue held-crew-tilted-ship-turned-after): the far side builds the hull grid-aligned,
     * sets the crew down by it, and turns it to its exact tilt about its middle a moment later. A body held on the stern wall of a hull
     * pitched 20°, some six blocks from its middle, stands where it stood in the ship's own frame once the arrived hull shows its turn, its
     * box in none of the hull's blocks, and looks where it looked in that frame (n1201d-tilted-crew-look). Read on that first tick: from then on Earth's gravity and the crossing's speed move the hull, and a
     * test player, which nothing ticks, stays where it was put.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ship_portal_tilted")
    public static void aTiltedShipsCrewTurnsWithItsHull(GameTestHelper helper) {
        BlockPos origin = new BlockPos(137_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(earth, new BlockPos(0, 0, com.voidreclaimer.earth.PortalTravel.GATE_Z));
        clearLooseHull(earth);
        force(space, origin);
        // A deck of eleven stones along the way it goes, its bow a block short of the pane, and a gold block on its stern stone: the stern wall.
        BlockPos ship = origin.east(WIDTH / 2).above(3).north(7);
        force(space, ship);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            clearArea(server, space, ship);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + x + " " + y + " " + (z - 5) + " " + x + " " + y + " " + (z + 5) + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + (z - 5) + " minecraft:gold_block");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                // Pitched 20° bow down, about its middle: the stern stands two blocks higher than its middle, the bow as much lower. Moved up a
                // block too, so its bow is within reach of the pane and it crosses within a tick or two of being pushed.
                var middle = body.logicalPose().position();
                RigidBodyHandle.of(body).teleport(new Vector3d(middle.x(), middle.y(), middle.z() + 1.0), new org.joml.Quaterniond().rotateX(Math.toRadians(20)));
                helper.runAfterDelay(3, () -> heldOnTheTiltedStern(helper, server, space, earth, origin, ship, name, body));
            });
        });
    }

    private static void heldOnTheTiltedStern(GameTestHelper helper, MinecraftServer server, ServerLevel space, ServerLevel earth, BlockPos frame, BlockPos built,
            String name, ServerSubLevel body) {
        BlockPos gold = blockOf(space, body, Blocks.GOLD_BLOCK);
        helper.assertTrue(gold != null, "no gold block aboard");
        // Its feet in the middle of the stern's face (the deck's last stone and the gold block on it), its up the ship's north: out of that face.
        Vec3 feet = body.logicalPose().transformPosition(new Vec3(gold.getX() + 0.5, gold.getY(), gold.getZ()));
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, feet.x, feet.y, feet.z);
        com.voidreclaimer.space.hold.Holds.hold(player, body, net.minecraft.core.Direction.NORTH, HeldDecks.PULL);
        // It looks toward the bow, a little to the side and up, in the ship's frame: off the axis of the hull's pitch, so a look kept in the
        // world, or tipped twice, would be off by the pitch (n1201d-tilted-crew-look). The ship's frame comes through unturned here: the
        // ship heads south through a gate facing south, so its blocks are laid down as they were.
        Vec3 lookInShip = new Vec3(0.4, 0.3, 1.0).normalize();
        Vec3 lookInWorld = body.logicalPose().transformNormal(lookInShip);
        player.setYRot((float) Math.toDegrees(Math.atan2(-lookInWorld.x, lookInWorld.z)));
        player.setXRot((float) -Math.toDegrees(Math.asin(lookInWorld.y)));
        // Where the crossing sets it down, in the ship's frame, from the stern's gold block; and how far that is from the hull's middle.
        Vec3 local = body.logicalPose().transformPositionInverse(com.voidreclaimer.space.hold.Holds.clearSpot(player));
        Vec3 before = local.subtract(Vec3.atLowerCornerOf(gold));
        var turnsAbout = body.logicalPose().rotationPoint();
        double lever = local.distanceTo(new Vec3(turnsAbout.x(), turnsAbout.y(), turnsAbout.z()));
        helper.assertTrue(com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, body).contains(player), "the body held on the stern wall is not crew");
        // Nothing of Earth's under where the hull lands and turns: its bow goes two blocks lower, and ground there would push it about.
        BlockPos base = BlockPos.containing(com.voidreclaimer.earth.PortalTravel.ensureGate(earth, WIDTH, HEIGHT).centerBottom());
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
        for (BlockPos at : BlockPos.betweenClosed(base.offset(-3, -6, 1), base.offset(3, 0, 16))) {
            was.put(at.immutable(), earth.getBlockState(at));
            earth.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        String[] seen = new String[1];
        double[] off = {Double.NaN};
        double[] lookOff = {Double.NaN};
        boolean[] inHull = new boolean[1];
        boolean[] inWorld = new boolean[1];
        String[] record = new String[1];
        RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 1), new Vector3d());
        // The first tick the arrived hull shows its turn: the body's spot in its frame then, and whether its box is in a block.
        helper.startSequence().thenWaitUntil(() -> {
            ServerSubLevel out = StationGameTests.shipNamed(earth, name);
            helper.assertTrue(out != null && turnOf(out) > Math.toRadians(15), "the arrived ship has not turned yet");
        }).thenExecute(() -> {
            ServerSubLevel out = StationGameTests.shipNamed(earth, name);
            ServerPlayer now = server.getPlayerList().getPlayer(player.getUUID());
            BlockPos goldThere = blockOf(earth, out, Blocks.GOLD_BLOCK);
            if (now == null || now.level() != earth || goldThere == null) {
                seen[0] = "the body on Earth " + (now != null && now.level() == earth) + ", the gold block aboard " + goldThere;
                return;
            }
            Vec3 after = out.logicalPose().transformPositionInverse(now.position()).subtract(Vec3.atLowerCornerOf(goldThere));
            off[0] = after.distanceTo(before);
            lookOff[0] = angle(lookInShip, out.logicalPose().transformNormalInverse(Vec3.directionFromRotation(now.getXRot(), now.getYRot())));
            java.util.Set<BlockPos> hull = new java.util.HashSet<>(StationAssembly.blocksOf(earth, out));
            net.minecraft.world.phys.AABB box = now.getBoundingBox().deflate(0.02);
            for (int i = 0; i <= 2; i++) {
                for (int j = 0; j <= 4; j++) {
                    for (int k = 0; k <= 2; k++) {
                        Vec3 point = new Vec3(box.minX + box.getXsize() * i / 2.0, box.minY + box.getYsize() * j / 4.0, box.minZ + box.getZsize() * k / 2.0);
                        inHull[0] |= hull.contains(BlockPos.containing(out.logicalPose().transformPositionInverse(point)));
                    }
                }
            }
            inWorld[0] = !earth.noCollision(box);
            // debug portal crew's record of this crossing (n1201d-portal-crew-readout): held before, no move and no turn in the ship's frame.
            var crossing = com.voidreclaimer.earth.PortalCrew.newestFirst().stream().filter(c -> c.ship().equals(name)).findFirst().orElse(null);
            var member = crossing == null || crossing.crew().size() != 1 ? null : crossing.crew().get(0);
            record[0] = crossing == null ? "no record of the crossing" : String.join(" / ", com.voidreclaimer.earth.PortalCrewRecord.lines(java.util.List.of(crossing), 1));
            if (member == null || !(member.moved() < 0.3 && member.turned() < 1.0 && member.heldBefore())) {
                record[0] = "off: " + record[0];
            }
            seen[0] = String.format(java.util.Locale.ROOT, "the hull turned %.1f°; the body %.2f blocks off its spot in the ship's frame (%s from the gold block, "
                    + "%s before), at %s; its box in the hull %b, in a world block %b; its look %.2f° off where it looked in the ship's frame",
                    Math.toDegrees(turnOf(out)), off[0], after, before, now.position(), inHull[0], inWorld[0], lookOff[0]);
            // Gone at once: left to fall onto Earth's ground it would crash, break up and leave a piece behind.
            var at = out.logicalPose().position();
            command(server, earth, BlockPos.containing(at.x(), at.y(), at.z()), "sable remove @e[name=" + name + ",limit=1]");
        });
        helper.runAfterDelay(CROSS_TICKS, () -> {
            ServerSubLevel out = StationGameTests.shipNamed(earth, name);
            if (out != null) {
                var at = out.logicalPose().position();
                command(server, earth, BlockPos.containing(at.x(), at.y(), at.z()), "sable remove @e[name=" + name + ",limit=1]");
            }
            if (StationGameTests.shipNamed(space, name) != null) {
                command(server, space, built, "sable remove @e[name=" + name + ",limit=1]");
            }
            takeDownFrame(server, space, frame);
            TestPlayers.remove(player);
            was.forEach((at, state) -> earth.setBlock(at, state, 2));
            String report = (seen[0] == null ? "the arrived hull never showed its turn (arrived " + (out != null) + ")" : seen[0])
                    + "; held " + String.format(java.util.Locale.ROOT, "%.1f", lever) + " blocks from the hull's middle";
            helper.assertTrue(seen[0] != null && !Double.isNaN(off[0]), "the tilted ship and its crew did not come through: " + report);
            helper.assertTrue(lever > 5.0, "the body is held too near the hull's middle to show the turn: " + report);
            helper.assertTrue(off[0] < 0.3, "the crew did not turn with its tilted hull: " + report);
            helper.assertTrue(lookOff[0] < 1.0, "the crew's view did not come through with its tilted hull: " + report);
            helper.assertTrue(!inHull[0] && !inWorld[0], "the crew's box is in a block once the hull turned: " + report);
            helper.assertTrue(record[0] != null && !record[0].startsWith("off: "), "debug portal crew's record does not read a held body that kept its place: " + record[0]);
            helper.succeed();
        });
    }

    /**
     * Through a gate facing west, a ship yawed off a quarter turn comes out on Earth with its crew looking where it looked in the ship's
     * frame (n1201d-tilted-crew-look; the review of tilted-crew-view, idea n1201f-side-gate-crossing-test). The ship flies west, bow first,
     * 20° off the way it goes and built along X, so the gate's quarter turn (west to south), the ship's own two quarter turns and the
     * blocks' three all differ, and the hull keeps a 20° yaw to give it a moment after it lands. The pilot looks straight down, the top of
     * its screen 30° off the bow, where a look has no yaw of its own (the review's case); a body held on the stern wall looks ahead, to the
     * side and up. Each look, the held one's spot and the bow are read in the ship's own frame from two blocks aboard, so nothing here
     * leans on the crossing's own maths; the bow also stays as far off the way the ship goes as it was. Read on the first tick the arrived
     * hull shows its turn.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ship_portal_side")
    public static void aShipThroughASideGateKeepsItsCrewsView(GameTestHelper helper) {
        BlockPos origin = new BlockPos(141_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(earth, new BlockPos(0, 0, com.voidreclaimer.earth.PortalTravel.GATE_Z));
        clearLooseHull(earth);
        force(space, origin);
        // A deck of five stones along X east of a frame across Z, a Helm on its middle facing its bow (east, in its plot), a gold block on
        // its stern stone and an emerald block on its bow stone: the two blocks give the ship's own frame on both sides.
        BlockPos ship = origin.east(5).above(1).south(WIDTH / 2);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            clearArea(server, space, ship);
            buildFrame(space, origin, Direction.SOUTH);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame across Z did not light");
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + (x - 2) + " " + y + " " + z + " " + (x + 2) + " " + y + " " + z + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=east]");
            command(server, space, ship, "setblock " + (x - 2) + " " + (y + 1) + " " + z + " minecraft:gold_block");
            command(server, space, ship, "setblock " + (x + 2) + " " + (y + 1) + " " + z + " minecraft:emerald_block");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                // Yawed 200° about its middle: its bow (east in its plot) points west, 20° toward the south.
                var middle = body.logicalPose().position();
                RigidBodyHandle.of(body).teleport(new Vector3d(middle.x(), middle.y(), middle.z()), new org.joml.Quaterniond().rotateY(Math.toRadians(200)));
                helper.runAfterDelay(3, () -> crewThroughTheSideGate(helper, server, space, earth, origin, ship, name, body));
            });
        });
    }

    private static void crewThroughTheSideGate(GameTestHelper helper, MinecraftServer server, ServerLevel space, ServerLevel earth, BlockPos frame,
            BlockPos built, String name, ServerSubLevel body) {
        var pose = body.logicalPose();
        BlockPos gold = blockOf(space, body, Blocks.GOLD_BLOCK);
        BlockPos emerald = blockOf(space, body, Blocks.EMERALD_BLOCK);
        HelmBlockEntity helm = helmOf(space, body);
        helper.assertTrue(gold != null && emerald != null && helm != null, "the gold block, the emerald block or the Helm is not aboard");
        Vec3 bowWas = pose.transformNormal(Vec3.atLowerCornerOf(emerald.subtract(gold)).normalize());
        // The pilot, seated, looks straight down, the top of its screen 30° off the bow.
        Vec3 seatAt = pose.transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
        ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seatAt.x, seatAt.y + 1, seatAt.z);
        helper.assertTrue(helm.seat(pilot), "the pilot could not sit");
        Vec3 topInShip = new Vec3(Math.cos(Math.toRadians(30)), 0, Math.sin(Math.toRadians(30)));
        Vec3 top = pose.transformNormal(onShipAxes(topInShip, gold, emerald));
        pilot.setYRot((float) Math.toDegrees(Math.atan2(-top.x, top.z)));
        pilot.setXRot(90f);
        // A body held on the stern wall, its feet in the middle of the stern's face, looking ahead, to the side and up.
        Vec3 feet = pose.transformPosition(new Vec3(gold.getX(), gold.getY(), gold.getZ() + 0.5));
        ServerPlayer held = TestPlayers.survivalInDeepSpace(helper, feet.x, feet.y, feet.z);
        com.voidreclaimer.space.hold.Holds.hold(held, body, Direction.WEST, HeldDecks.PULL);
        Vec3 look = pose.transformNormal(onShipAxes(new Vec3(1.0, 0.3, 0.4).normalize(), gold, emerald));
        held.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
        held.setXRot((float) -Math.toDegrees(Math.asin(look.y)));
        List<ServerPlayer> crew = com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, body);
        helper.assertTrue(crew.contains(pilot) && crew.contains(held), "the pilot or the held body is not crew");
        // Before: each look and the held one's spot (where the crossing sets it down) in the ship's frame, and the bow off the way it goes.
        Vec3[] was = {
                inShipAxes(pose.transformNormalInverse(Vec3.directionFromRotation(pilot.getXRot(), pilot.getYRot())), gold, emerald),
                inShipAxes(pose.transformNormalInverse(Vec3.directionFromRotation(pilot.getXRot() - 90f, pilot.getYRot())), gold, emerald),
                inShipAxes(pose.transformNormalInverse(Vec3.directionFromRotation(held.getXRot(), held.getYRot())), gold, emerald),
                inShipAxes(pose.transformPositionInverse(com.voidreclaimer.space.hold.Holds.clearSpot(held)).subtract(Vec3.atCenterOf(gold)), gold, emerald)};
        double bowOffWas = yawOff(bowWas, new Vec3(-1, 0, 0));
        String[] seen = new String[1];
        double[] off = {Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN};
        boolean[] seated = new boolean[1];
        // Each turn the crossing tells their clients, just before the teleport it turns their look by (CrewTurnPayload): none to the pilot.
        Vec3 heldLookWas = Vec3.directionFromRotation(held.getXRot(), held.getYRot());
        List<net.minecraft.network.protocol.Packet<?>> pilotSent = TestPlayers.recordPackets(pilot, TOLD_KINDS);
        List<net.minecraft.network.protocol.Packet<?>> heldSent = TestPlayers.recordPackets(held, TOLD_KINDS);
        String[] told = new String[1];
        RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(-2, 0, 0), new Vector3d());
        helper.startSequence().thenWaitUntil(() -> {
            ServerSubLevel out = StationGameTests.shipNamed(earth, name);
            helper.assertTrue(out != null && turnOf(out) > Math.toRadians(15), "the arrived ship has not turned yet");
        }).thenExecute(() -> {
            ServerSubLevel out = StationGameTests.shipNamed(earth, name);
            ServerPlayer pilotNow = server.getPlayerList().getPlayer(pilot.getUUID());
            ServerPlayer heldNow = server.getPlayerList().getPlayer(held.getUUID());
            BlockPos goldThere = blockOf(earth, out, Blocks.GOLD_BLOCK);
            BlockPos emeraldThere = blockOf(earth, out, Blocks.EMERALD_BLOCK);
            if (pilotNow == null || pilotNow.level() != earth || heldNow == null || heldNow.level() != earth || goldThere == null || emeraldThere == null) {
                seen[0] = "the pilot on Earth " + (pilotNow != null && pilotNow.level() == earth) + ", the held one " + (heldNow != null && heldNow.level() == earth)
                        + ", the gold block aboard " + goldThere + ", the emerald block " + emeraldThere;
                return;
            }
            var now = out.logicalPose();
            Vec3[] is = {
                    inShipAxes(now.transformNormalInverse(Vec3.directionFromRotation(pilotNow.getXRot(), pilotNow.getYRot())), goldThere, emeraldThere),
                    inShipAxes(now.transformNormalInverse(Vec3.directionFromRotation(pilotNow.getXRot() - 90f, pilotNow.getYRot())), goldThere, emeraldThere),
                    inShipAxes(now.transformNormalInverse(Vec3.directionFromRotation(heldNow.getXRot(), heldNow.getYRot())), goldThere, emeraldThere),
                    inShipAxes(now.transformPositionInverse(heldNow.position()).subtract(Vec3.atCenterOf(goldThere)), goldThere, emeraldThere)};
            off[0] = angle(was[0], is[0]);
            off[1] = angle(was[1], is[1]);
            off[2] = angle(was[2], is[2]);
            off[3] = was[3].distanceTo(is[3]);
            double bowOff = yawOff(now.transformNormal(Vec3.atLowerCornerOf(emeraldThere.subtract(goldThere)).normalize()), new Vec3(0, 0, 1));
            off[4] = Math.abs(Mth.wrapDegrees(bowOff - bowOffWas));
            seated[0] = pilotNow.getVehicle() instanceof HelmSeat;
            told[0] = toldNothing("the seated pilot", pilotSent) + "; " + toldThroughTheCrossing("the held one", heldSent, heldLookWas, Vec3.directionFromRotation(heldNow.getXRot(), heldNow.getYRot()));
            seen[0] = String.format(java.util.Locale.ROOT, "the hull turned %.1f°; in the ship's frame the pilot's look %.2f° off and the top of its screen %.2f° off "
                    + "(yaw %.1f, pitch %.1f), the held one's look %.2f° off and its spot %.2f blocks off (%s, %s before); the bow %.1f° off the way it "
                    + "goes (%.1f° before); the pilot seated %b", Math.toDegrees(turnOf(out)), off[0], off[1], pilotNow.getYRot(), pilotNow.getXRot(),
                    off[2], off[3], is[3], was[3], bowOff, bowOffWas, seated[0]);
            // Gone at once: left to fall onto Earth's ground it would crash, break up and leave a piece behind.
            var at = now.position();
            command(server, earth, BlockPos.containing(at.x(), at.y(), at.z()), "sable remove @e[name=" + name + ",limit=1]");
        });
        helper.runAfterDelay(CROSS_TICKS, () -> {
            ServerSubLevel out = StationGameTests.shipNamed(earth, name);
            if (out != null) {
                var at = out.logicalPose().position();
                command(server, earth, BlockPos.containing(at.x(), at.y(), at.z()), "sable remove @e[name=" + name + ",limit=1]");
            }
            if (StationGameTests.shipNamed(space, name) != null) {
                command(server, space, built, "sable remove @e[name=" + name + ",limit=1]");
            }
            takeDownFrame(server, space, frame, Direction.SOUTH);
            TestPlayers.stopRecording(pilot);
            TestPlayers.stopRecording(held);
            pilot.stopRiding();
            TestPlayers.remove(pilot);
            TestPlayers.remove(held);
            String report = seen[0] == null ? "the arrived hull never showed its turn (arrived " + (out != null) + ")" : seen[0];
            helper.assertTrue(seen[0] != null && !Double.isNaN(off[0]), "the yawed ship and its crew did not come through the side gate: " + report);
            helper.assertTrue(off[0] < 1.0 && off[1] < 1.0, "the pilot looking at its feet came through the side gate turned: " + report);
            helper.assertTrue(off[2] < 1.0, "the held one's view did not come through the side gate with its ship: " + report);
            helper.assertTrue(off[3] < 0.3, "the held one did not come through the side gate to its spot in the ship's frame: " + report);
            helper.assertTrue(off[4] < 1.0, "the ship came through the side gate turned off the way it goes: " + report);
            helper.assertTrue(seated[0], "the pilot did not come through the side gate seated: " + report);
            helper.assertTrue(told[0] != null && !told[0].contains("WRONG"), "the crew's clients were not told the crossing's turns: " + told[0]);
            helper.succeed();
        });
    }

    /**
     * {@code inShip}, a direction given along the ship's own axes (its bow, from the gold block to the emerald one; its up; its side, the
     * bow across the up), in its plot's coordinates.
     */
    private static Vec3 onShipAxes(Vec3 inShip, BlockPos gold, BlockPos emerald) {
        Vec3 bow = Vec3.atLowerCornerOf(emerald.subtract(gold)).normalize();
        Vec3 up = new Vec3(0, 1, 0);
        return bow.scale(inShip.x).add(up.scale(inShip.y)).add(bow.cross(up).scale(inShip.z));
    }

    /** {@code local}, a vector in the ship's plot, along the ship's own axes as {@link #onShipAxes} gives them: bow, up, side. */
    private static Vec3 inShipAxes(Vec3 local, BlockPos gold, BlockPos emerald) {
        Vec3 bow = Vec3.atLowerCornerOf(emerald.subtract(gold)).normalize();
        Vec3 up = new Vec3(0, 1, 0);
        return new Vec3(local.dot(bow), local.dot(up), local.dot(bow.cross(up)));
    }

    /** How far {@code direction} is turned from {@code way} about the up, in vanilla's degrees (toward the west positive). */
    private static double yawOff(Vec3 direction, Vec3 way) {
        return Mth.wrapDegrees(Math.toDegrees(Math.atan2(-direction.x, direction.z)) - Math.toDegrees(Math.atan2(-way.x, way.z)));
    }

    /**
     * A crew member's view turns with its hull as the far side of the portal gives the hull its exact turn (the owner's answer
     * n1201d-tilted-crew-look, 2026-12-01): one floating free over the stern and the pilot at the Helm each look, in the ship's frame, where
     * they looked before, through a pitch of 20° bow down and then a roll of 25° about the hull's length on top of it; the free one keeps
     * its spot in the ship's frame and the pilot its seat. The turn is the crossing's own ({@code ShipPortalTravel.turnCrew}), given here
     * without a portal.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrewsViewTurnsWithItsHull(GameTestHelper helper) {
        BlockPos origin = new BlockPos(139_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            // A deck of eleven stones along Z with a Helm on its middle, facing the bow (south).
            int x = origin.getX(), y = origin.getY(), z = origin.getZ();
            command(server, space, origin, "fill " + x + " " + y + " " + (z - 5) + " " + x + " " + y + " " + (z + 5) + " minecraft:stone");
            command(server, space, origin, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=south]");
            command(server, space, origin, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, origin);
                String name = "vr_test_" + origin.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                HelmBlockEntity helm = helmOf(space, body);
                helper.assertTrue(helm != null, "no Helm aboard");
                Vec3 seatAt = body.logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
                ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seatAt.x, seatAt.y + 1, seatAt.z);
                ServerPlayer free = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y + 2.0, z - 4.5);
                // Beside the ship but no crew of it: told nothing.
                ServerPlayer bystander = TestPlayers.survivalInDeepSpace(helper, x + 4.5, y + 2.0, z + 0.5);
                String report;
                try {
                    helper.assertTrue(helm.seat(pilot), "the pilot could not sit");
                    // Each looks somewhere off every axis of the turns: the free one ahead, to the side and down, the pilot back, across and up.
                    free.setYRot(30f);
                    free.setXRot(15f);
                    pilot.setYRot(-140f);
                    pilot.setXRot(-10f);
                    helper.assertTrue(com.voidreclaimer.space.hold.Holds.of(free) == null, "the free crew member is held");
                    org.joml.Quaterniond pitched = new org.joml.Quaterniond().rotateX(Math.toRadians(20));
                    org.joml.Quaterniond rolled = new org.joml.Quaterniond(pitched).rotateZ(Math.toRadians(25));
                    report = turnedOnce(server, space, body, "pitched 20°", pitched, free, pilot, bystander) + "; "
                            + turnedOnce(server, space, body, "then rolled 25°", rolled, free, pilot, bystander);
                } finally {
                    pilot.stopRiding();
                    TestPlayers.remove(pilot);
                    TestPlayers.remove(free);
                    TestPlayers.remove(bystander);
                    command(server, space, origin, "sable remove @e[name=" + name + ",limit=1]");
                }
                helper.assertTrue(!report.contains("WRONG"), "the crew's view did not turn with its hull: " + report);
                helper.succeed();
            });
        });
    }

    /**
     * Turns {@code body} to {@code exact} and its crew with it, as the crossing does, and says how far each crew member's look, and the free
     * one's spot, moved in the ship's frame; WRONG where it is over half a degree (or 0.05 blocks), or the pilot lost its seat. The free
     * one's own client must be told the turn just before the teleport that turns its look (CrewTurnPayload, so a flyer's roll goes with
     * it), and the seated pilot and {@code bystander}, no crew, nothing; WRONG otherwise.
     */
    private static String turnedOnce(MinecraftServer server, ServerLevel level, ServerSubLevel body, String what, org.joml.Quaterniondc exact,
            ServerPlayer free, ServerPlayer pilot, ServerPlayer bystander) {
        dev.ryanhcode.sable.companion.math.Pose3d before = new dev.ryanhcode.sable.companion.math.Pose3d(body.logicalPose());
        Vec3 freeSpot = before.transformPositionInverse(free.position());
        Vec3 freeLook = before.transformNormalInverse(Vec3.directionFromRotation(free.getXRot(), free.getYRot()));
        Vec3 pilotLook = before.transformNormalInverse(Vec3.directionFromRotation(pilot.getXRot(), pilot.getYRot()));
        var middle = before.position();
        RigidBodyHandle.of(body).teleport(new Vector3d(middle.x(), middle.y(), middle.z()), exact);
        List<net.minecraft.network.protocol.Packet<?>> freeSent = TestPlayers.recordPackets(free, TOLD_KINDS);
        List<net.minecraft.network.protocol.Packet<?>> pilotSent = TestPlayers.recordPackets(pilot, TOLD_KINDS);
        List<net.minecraft.network.protocol.Packet<?>> bystanderSent = TestPlayers.recordPackets(bystander, TOLD_KINDS);
        try {
            com.voidreclaimer.earth.ShipPortalTravel.turnCrew(server, level, List.of(free, pilot), body.getUniqueId(), before, exact);
        } finally {
            TestPlayers.stopRecording(free);
            TestPlayers.stopRecording(pilot);
            TestPlayers.stopRecording(bystander);
        }
        org.joml.Quaterniond turning = com.voidreclaimer.earth.ShipGate.between(before.orientation(), exact);
        String told = toldOnce("the free one", freeSent, turning) + toldNothing("the pilot", pilotSent)
                + (toldOrder(bystanderSent).isEmpty() ? "" : " WRONG the bystander was sent " + toldOrder(bystanderSent));
        var after = body.logicalPose();
        double hull = Math.toDegrees(2.0 * Math.acos(Math.min(1.0, Math.abs(new org.joml.Quaterniond(after.orientation()).mul(new org.joml.Quaterniond(exact).conjugate()).w()))));
        double freeOff = angle(freeLook, after.transformNormalInverse(Vec3.directionFromRotation(free.getXRot(), free.getYRot())));
        double pilotOff = angle(pilotLook, after.transformNormalInverse(Vec3.directionFromRotation(pilot.getXRot(), pilot.getYRot())));
        double moved = freeSpot.distanceTo(after.transformPositionInverse(free.position()));
        boolean seated = pilot.getVehicle() instanceof HelmSeat;
        boolean wrong = hull > 0.1 || freeOff > 0.5 || pilotOff > 0.5 || moved > 0.05 || !seated;
        return String.format(java.util.Locale.ROOT, "%s%s: the hull %.2f° from its turn; in the ship's frame the free one's look %.2f° off and its spot %.3f off, the pilot's look %.2f° off, seated %b;%s",
                wrong ? "WRONG " : "", what, hull, freeOff, moved, pilotOff, seated, told.isEmpty() ? " the free one told its turn, the pilot nothing" : told);
    }

    /** What a crew turn's test records of a player's packets: the turns told and the teleports, in the order sent. */
    private static final Class<?>[] TOLD_KINDS = {net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket.class,
            net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket.class};

    /**
     * {@code sent}, as F for a crossing's first turn told ({@code CrewTurnPayload}, the set-down's), T for a later one and P for a
     * teleport, in the order sent; nothing else.
     */
    private static String toldOrder(List<net.minecraft.network.protocol.Packet<?>> sent) {
        StringBuilder order = new StringBuilder();
        for (var packet : sent) {
            if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof com.voidreclaimer.network.CrewTurnPayload told) {
                order.append(told.first() ? 'F' : 'T');
            } else if (packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket) {
                order.append('P');
            }
        }
        return order.toString();
    }

    /** The turns told in {@code sent}, in order. */
    private static List<org.joml.Quaterniond> turnsTold(List<net.minecraft.network.protocol.Packet<?>> sent) {
        List<org.joml.Quaterniond> turns = new java.util.ArrayList<>();
        for (var packet : sent) {
            if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof com.voidreclaimer.network.CrewTurnPayload told) {
                turns.add(new org.joml.Quaterniond(told.turn()));
            }
        }
        return turns;
    }

    /** "" when {@code who} was told {@code want} once, just before its one teleport; else what it was sent, marked WRONG. */
    private static String toldOnce(String who, List<net.minecraft.network.protocol.Packet<?>> sent, org.joml.Quaterniondc want) {
        String order = toldOrder(sent);
        List<org.joml.Quaterniond> turns = turnsTold(sent);
        if (order.equals("TP") && Math.abs(turns.get(0).dot(want)) > 1.0 - 1e-6) {
            return "";
        }
        return " WRONG " + who + " was sent " + (order.isEmpty() ? "nothing" : order) + ", told " + turns + " not " + want;
    }

    /**
     * "" when {@code who}, seated at the Helm, was teleported but told no turn (its view has no roll, and after a set-down its client's new
     * player is not a passenger until the seat reaches it, so a turn told would roll the pilot's view by the hull's tilt); else WRONG.
     */
    private static String toldNothing(String who, List<net.minecraft.network.protocol.Packet<?>> sent) {
        String order = toldOrder(sent);
        return order.contains("P") && !order.contains("T") && !order.contains("F") ? "" : " WRONG " + who + " was sent " + (order.isEmpty() ? "nothing" : order);
    }

    /**
     * Whether {@code who}, through a whole crossing, was told each turn of its view just before a teleport (the set-down's marked first,
     * the exact turn's not), and the turns told, one after
     * the other, take its look before ({@code was}) to its look after ({@code is}) within 1° and turn the world's up about nothing but
     * itself (the crossing turns a look by the gate's quarter turns alone); WRONG otherwise.
     */
    private static String toldThroughTheCrossing(String who, List<net.minecraft.network.protocol.Packet<?>> sent, Vec3 was, Vec3 is) {
        String order = toldOrder(sent);
        List<org.joml.Quaterniond> turns = turnsTold(sent);
        org.joml.Quaterniond whole = new org.joml.Quaterniond();
        for (org.joml.Quaterniond turn : turns) {
            whole.premul(turn);
        }
        Vector3d turnedLook = whole.transform(new Vector3d(was.x, was.y, was.z));
        Vector3d turnedUp = whole.transform(new Vector3d(0, 1, 0));
        double lookOff = angle(new Vec3(turnedLook.x, turnedLook.y, turnedLook.z), is);
        double upOff = angle(new Vec3(turnedUp.x, turnedUp.y, turnedUp.z), new Vec3(0, 1, 0));
        // The set-down's turn marked first and the exact turn not, each just before a teleport: a client takes the exact turn only after the first.
        boolean right = turns.size() == 2 && order.matches("P*FP+TP+") && lookOff < 1.0 && upOff < 0.01;
        return String.format(java.util.Locale.ROOT, "%s%s sent %s; the turns told take its look to %.2f° from where it looks, the world's up %.3f° off",
                right ? "" : "WRONG ", who, order, lookOff, upOff);
    }

    private static double angle(Vec3 a, Vec3 b) {
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, a.normalize().dot(b.normalize())))));
    }

    /** How far {@code ship} is turned from grid-aligned, in radians. */
    private static double turnOf(ServerSubLevel ship) {
        return 2.0 * Math.acos(Math.min(1.0, Math.abs(ship.logicalPose().orientation().w())));
    }

    /** The first of {@code ship}'s blocks that is {@code block}, in its plot; null for none. */
    static BlockPos blockOf(ServerLevel level, ServerSubLevel ship, net.minecraft.world.level.block.Block block) {
        for (BlockPos p : StationAssembly.blocksOf(level, ship)) {
            if (level.getBlockState(p).is(block)) {
                return p;
            }
        }
        return null;
    }

    /**
     * A ship holding a visitor stays behind: its clamp's record of the visitor's blocks would mean nothing on the far side. Earth's way home
     * stays as it was.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aShipWithSomethingDockedStaysBehind(GameTestHelper helper) {
        BlockPos origin = new BlockPos(113_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + x + " " + y + " " + (z - 1) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:docking_clamp");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                // The visitor's block is one of the ship's own by now: a clamp forgets any that is not (clamp-holds-on).
                BlockPos clamp = blockOf(space, body, ModBlocks.DOCKING_CLAMP.get());
                CompoundTag docked = new CompoundTag();
                docked.putLongArray("docked", new long[] {clamp.below().north().asLong()});
                space.getBlockEntity(clamp).loadWithComponents(docked, space.registryAccess());
                RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
                helper.runAfterDelay(CROSS_TICKS, () -> {
                    ServerSubLevel left = StationGameTests.shipNamed(space, name);
                    ServerSubLevel arrived = StationGameTests.shipNamed(earth, name);
                    if (arrived != null) {
                        command(server, earth, BlockPos.containing(arrived.logicalPose().position().x(), arrived.logicalPose().position().y(), arrived.logicalPose().position().z()), "sable remove @e[name=" + name + ",limit=1]");
                    }
                    if (left != null) {
                        command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
                    }
                    helper.assertTrue(left != null && arrived == null, "a ship with something docked crossed: left=" + (left != null) + " arrived=" + (arrived != null));
                    // Turned back, it leaves Earth's way home as it was (the mod review, 2026-11-06): not through this frame.
                    var exit = earth.getData(com.voidreclaimer.registry.ModAttachments.PORTAL_LINKS).exit();
                    helper.assertFalse(exit.isPresent() && exit.get().base().distanceTo(Vec3.atCenterOf(origin)) < 32,
                            "a ship turned back moved Earth's way home to its portal: " + exit);
                    takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A ship with another hull joined on by one of Simulated's blocks, here what a swivel bearing turns, is turned back whole: only its own
     * blocks would cross, and the turned part would stay in deep space for good.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aShipWithASwivelBearingsPartOnItIsTurnedBackWhole(GameTestHelper helper) {
        BlockPos origin = new BlockPos(143_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "setblock " + x + " " + y + " " + z + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + z + " simulated:swivel_bearing[facing=up]");
            command(server, space, ship, "setblock " + x + " " + (y + 2) + " " + z + " minecraft:gold_block");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + x;
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                for (net.minecraft.world.level.block.entity.BlockEntity entity : Ships.entitiesOf(space, body)) {
                    if (entity instanceof dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity bearing) {
                        bearing.assemble();
                    }
                }
                helper.runAfterDelay(5, () -> {
                    List<ServerSubLevel> hulls = dev.ryanhcode.sable.api.SubLevelHelper.getConnectedChain(body).stream().map(ServerSubLevel.class::cast).toList();
                    helper.assertTrue(hulls.size() == 2, "the test needs the bearing's part as a hull of its own, but the chain holds " + hulls.size());
                    hulls.forEach(hull -> RigidBodyHandle.of(hull).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d()));
                    helper.runAfterDelay(CROSS_TICKS, () -> {
                        ServerSubLevel arrived = StationGameTests.shipNamed(earth, name);
                        boolean turnedBack = body.getUserDataTag() != null && body.getUserDataTag().contains(COOLDOWN_TAG);
                        String facts = "hulls left=" + hulls.stream().filter(hull -> !hull.isRemoved()).count() + " arrived=" + (arrived != null) + " turnedBack=" + turnedBack;
                        boolean whole = hulls.stream().noneMatch(ServerSubLevel::isRemoved);
                        for (ServerSubLevel hull : hulls) {
                            if (!hull.isRemoved()) {
                                SubLevelContainer.getContainer(space).removeSubLevel(hull, SubLevelRemovalReason.REMOVED);
                            }
                        }
                        if (arrived != null) {
                            SubLevelContainer.getContainer(earth).removeSubLevel(arrived, SubLevelRemovalReason.REMOVED);
                        }
                        takeDownFrame(server, space, origin);
                        helper.assertTrue(whole && arrived == null && turnedBack, "a ship with a swivel bearing's part on it was not turned back whole: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A ship whose Docking Clamp keeps a rock stays behind, as a jump would refuse it, and so does the rock: the joint's far end would stay in
     * deep space and the far clamp would let the rock go as lost (known issue L115). Nothing is lost: the clamp still keeps the rock, joined,
     * and tells no let-go.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aShipWhoseClampKeepsARockStaysBehindWithItsRock(GameTestHelper helper) {
        BlockPos origin = new BlockPos(113_500, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            // The ship: a hull block with a clamp north of it, its face north, away from the pane; the rock, one block, before the face.
            BlockPos hull = origin.east(WIDTH / 2).above(1).north(5);
            String name = "vr_test_" + hull.getX();
            space.setBlock(hull, Blocks.STONE.defaultBlockState(), 2);
            space.setBlock(hull.north(), ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.NORTH), 2);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(hull, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, hull, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the ship was not made");
            ship.setName(name);
            // Placed after the ship is made, so the ship doesn't take it in.
            BlockPos at = hull.north(2);
            space.setBlock(at, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 2);
            ServerSubLevel rock = SubLevelAssemblyHelper.assembleBlocks(space, at, List.of(at), new BoundingBox3i(at, at));
            helper.assertTrue(rock != null, "the rock was not made");
            rock.setName(AsteroidTugBlockEntity.ROCK_NAME);
            DockingClampBlockEntity clamp = null;
            for (BlockPos p : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(p) instanceof DockingClampBlockEntity found) {
                    clamp = found;
                }
            }
            helper.assertTrue(clamp != null, "no clamp aboard the ship");
            DockingClampBlockEntity keeper = clamp;
            keeper.setKeepRocks(true);
            int toldBefore = TestEventListeners.ROCK_KEEPS.size();
            DockingClampBlockEntity.Status kept = keeper.dock();
            UUID id = rock.getUniqueId();
            helper.assertTrue(kept == DockingClampBlockEntity.Status.KEPT && id.equals(keeper.keptRock()) && !keeper.isDocked(), "the clamp did not keep the rock: " + kept);
            // A few ticks for the joint to settle in before a push (a speed given in the tick the joint is made is lost).
            helper.runAfterDelay(5, () -> {
                RigidBodyHandle.of(ship).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
                RigidBodyHandle.of(rock).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
                helper.runAfterDelay(CROSS_TICKS, () -> {
                    ServerSubLevel left = StationGameTests.shipNamed(space, name);
                    ServerSubLevel arrived = StationGameTests.shipNamed(earth, name);
                    boolean shipTurnedBack = left != null && left.getUserDataTag() != null && left.getUserDataTag().contains(COOLDOWN_TAG);
                    boolean rockHere = !rock.isRemoved();
                    boolean rockTurnedBack = rockHere && rock.getUserDataTag() != null && rock.getUserDataTag().contains(COOLDOWN_TAG);
                    boolean stillKept = left != null && id.equals(keeper.keptRock()) && keeper.rockJointHolds() && keeper.status() == DockingClampBlockEntity.Status.KEPT;
                    long letGo = TestEventListeners.ROCK_KEEPS.subList(toldBefore, TestEventListeners.ROCK_KEEPS.size()).stream()
                            .filter(event -> event instanceof com.voidreclaimer.api.event.RockKeptEvent.LetGo && id.equals(event.getRock())).count();
                    String facts = "left=" + (left != null) + " arrived=" + (arrived != null) + " shipTurnedBack=" + shipTurnedBack + " rockHere=" + rockHere
                            + " rockTurnedBack=" + rockTurnedBack + " stillKept=" + stillKept + " status=" + keeper.status() + " letGo=" + letGo;
                    if (left != null) {
                        keeper.release();
                    }
                    var spaceShips = SubLevelContainer.getContainer(space);
                    var earthShips = SubLevelContainer.getContainer(earth);
                    for (ServerSubLevel gone : List.of(ship, rock)) {
                        if (!gone.isRemoved()) {
                            spaceShips.removeSubLevel(gone, SubLevelRemovalReason.REMOVED);
                        }
                    }
                    // What came through, if anything did: this ship, or a rock (no other test sends a rock through).
                    for (ServerSubLevel through : List.copyOf(earthShips.getAllSubLevels())) {
                        if (!through.isRemoved() && (name.equals(through.getName()) || AsteroidTugBlockEntity.ROCK_NAME.equals(through.getName()))) {
                            earthShips.removeSubLevel(through, SubLevelRemovalReason.REMOVED);
                        }
                    }
                    takeDownFrame(server, space, origin);
                    helper.assertTrue(left != null && arrived == null && shipTurnedBack, "a ship whose clamp keeps a rock was not turned back: " + facts);
                    helper.assertTrue(rockHere && rockTurnedBack, "the kept rock was not turned back with its ship: " + facts);
                    helper.assertTrue(stillKept && letGo == 0, "the turned-back ship's clamp lost its rock: " + facts);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * What a Mechanical Bearing and a Clockwork Bearing aboard turn crosses with the ship: assembled, it is an entity, not blocks, and Sable
     * deletes a ship's entities with it, so a ship went through the portal and came out without its propeller (portal-moving-parts).
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ship_portal_bearing")
    public static void whatABearingAboardTurnsCrossesWithTheShip(GameTestHelper helper) {
        BlockPos origin = new BlockPos(142_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        // Nobody crosses with it, so the gate's chunks are held: the ship unloaded there before it was looked at.
        force(earth, new BlockPos(0, 0, com.voidreclaimer.earth.PortalTravel.GATE_Z));
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + x + " " + y + " " + (z - 1) + " " + x + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + (z - 1) + " create:mechanical_bearing[facing=up]");
            command(server, space, ship, "setblock " + x + " " + (y + 2) + " " + (z - 1) + " minecraft:gold_block");
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + (z + 1) + " create:clockwork_bearing[facing=up]");
            command(server, space, ship, "setblock " + x + " " + (y + 2) + " " + (z + 1) + " minecraft:diamond_block");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                for (net.minecraft.world.level.block.entity.BlockEntity entity : com.voidreclaimer.ship.Ships.entitiesOf(space, body)) {
                    if (entity instanceof com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity bearing) {
                        bearing.assemble();
                    } else if (entity instanceof com.simibubi.create.content.contraptions.bearing.ClockworkBearingBlockEntity clock) {
                        clock.assemble();
                    }
                }
                int turning = com.voidreclaimer.ship.MovingParts.aboard(space, body).size();
                helper.assertTrue(turning == 2 && countOn(space, body, Blocks.GOLD_BLOCK) == 0 && countOn(space, body, Blocks.DIAMOND_BLOCK) == 0,
                        "the test needs both bearings turning their block, but " + turning + " turn");
                RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
                helper.runAfterDelay(CROSS_TICKS, () -> {
                    ServerSubLevel left = StationGameTests.shipNamed(space, name);
                    ServerSubLevel arrived = StationGameTests.shipNamed(earth, name);
                    int gold = arrived == null ? 0 : countOn(earth, arrived, Blocks.GOLD_BLOCK);
                    int diamond = arrived == null ? 0 : countOn(earth, arrived, Blocks.DIAMOND_BLOCK);
                    boolean stuck = false;
                    if (arrived != null) {
                        for (net.minecraft.world.level.block.entity.BlockEntity entity : com.voidreclaimer.ship.Ships.entitiesOf(earth, arrived)) {
                            stuck |= entity instanceof com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity bearing && bearing.isRunning();
                        }
                        command(server, earth, BlockPos.containing(arrived.logicalPose().position().x(), arrived.logicalPose().position().y(), arrived.logicalPose().position().z()), "sable remove @e[name=" + name + ",limit=1]");
                    }
                    if (left != null) {
                        command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
                    }
                    takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
                    helper.assertTrue(left == null && arrived != null, "the ship did not cross");
                    helper.assertTrue(gold == 1, "the Mechanical Bearing's gold block came through as " + gold);
                    helper.assertTrue(diamond == 1, "the Clockwork Bearing's diamond block came through as " + diamond);
                    helper.assertFalse(stuck, "the Mechanical Bearing came through as if it still turned something");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * What is fixed to a ship or stands on it goes through the portal with it, turned with the hull: here through a frame across Z, which lays
     * the hull a quarter turn round. Super glue and honey glue over three blocks still cover them, an item frame hangs on its block with its item, and an
     * armor stand stands on its deck; none is left in deep space.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "ship_portal_glue")
    public static void glueFramesAndStandsAboardCrossWithTheShip(GameTestHelper helper) {
        BlockPos origin = new BlockPos(144_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(earth, new BlockPos(0, 0, com.voidreclaimer.earth.PortalTravel.GATE_Z));
        force(space, origin);
        BlockPos ship = origin.east(5).above(1).south(WIDTH / 2);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            clearArea(server, space, ship);
            buildFrame(space, origin, Direction.SOUTH);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame across Z did not light");
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + (x - 1) + " " + y + " " + z + " " + (x + 1) + " " + y + " " + z + " minecraft:stone");
            command(server, space, ship, "setblock " + (x + 1) + " " + y + " " + z + " minecraft:gold_block");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + x;
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                BlockPos gold = blockOf(space, body, Blocks.GOLD_BLOCK);
                BlockPos stern = gold.west(2);
                space.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(space,
                        com.simibubi.create.content.contraptions.glue.SuperGlueEntity.span(stern, gold)));
                space.addFreshEntity(new dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity(space,
                        net.minecraft.world.phys.AABB.encapsulatingFullBlocks(stern, gold)));
                var frame = new net.minecraft.world.entity.decoration.ItemFrame(space, gold.north(), Direction.NORTH);
                frame.setItem(new ItemStack(net.minecraft.world.item.Items.DIAMOND), false);
                space.addFreshEntity(frame);
                var stand = new net.minecraft.world.entity.decoration.ArmorStand(space, stern.getX() + 0.5, stern.getY() + 1.0, stern.getZ() + 0.5);
                stand.setNoGravity(true);
                space.addFreshEntity(stand);
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(frame.isAlive() && stand.isAlive() && dev.ryanhcode.sable.Sable.HELPER.getContaining(stand) == body, "the test needs its frame and stand aboard");
                    RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(-3, 0, 0), new Vector3d());
                    String[] seen = {"the ship did not cross"};
                    helper.startSequence().thenWaitUntil(() -> helper.assertTrue(StationGameTests.shipNamed(earth, name) != null, "the ship has not crossed"))
                            .thenIdle(3).thenExecute(() -> {
                                ServerSubLevel out = StationGameTests.shipNamed(earth, name);
                                seen[0] = out == null ? "the arrived ship was gone" : aboardAfter(earth, out);
                                if (out != null) {
                                    SubLevelContainer.getContainer(earth).removeSubLevel(out, SubLevelRemovalReason.REMOVED);
                                }
                                if (!frame.isRemoved() || !stand.isRemoved()) {
                                    seen[0] += " the frame or the stand is still in deep space;";
                                }
                            }).thenExecute(() -> {
                                takeDownFrame(server, space, origin, Direction.SOUTH);
                                helper.assertTrue(seen[0].isEmpty(), seen[0]);
                            }).thenSucceed();
                });
            });
        });
    }

    /** What is wrong with the glue, the item frame and the armor stand aboard {@code out}, or nothing. */
    private static String aboardAfter(ServerLevel level, ServerSubLevel out) {
        BlockPos gold = blockOf(level, out, Blocks.GOLD_BLOCK);
        List<BlockPos> blocks = StationAssembly.blocksOf(level, out);
        BlockPos stern = blocks.stream().max(java.util.Comparator.comparingDouble(p -> p.distSqr(gold))).orElse(gold);
        var box = net.minecraft.world.phys.AABB.encapsulatingFullBlocks(stern, gold).inflate(3);
        StringBuilder wrong = new StringBuilder();
        if (stern.getX() != gold.getX()) {
            wrong.append(" the hull was not laid a quarter turn round: ").append(gold).append(", ").append(stern).append(';');
        }
        var glue = level.getEntitiesOfClass(com.simibubi.create.content.contraptions.glue.SuperGlueEntity.class, box);
        if (glue.size() != 1 || !blocks.stream().allMatch(glue.get(0)::contains)) {
            wrong.append(" the glue does not cover the hull: ").append(glue.stream().map(g -> g.getBoundingBox().toString()).toList()).append(" over ").append(blocks).append(';');
        }
        var honey = level.getEntitiesOfClass(dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity.class, box);
        if (honey.size() != 1 || !blocks.stream().allMatch(honey.get(0)::contains)
                || !BlockPos.containing(honey.get(0).getBoundingBox().getMinPosition()).equals(honey.get(0).blockMin)) {
            wrong.append(" the honey glue does not cover the hull: ").append(honey.stream().map(g -> g.getBoundingBox() + " noted from " + g.blockMin).toList()).append(';');
        }
        var frames = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, box);
        if (frames.size() != 1 || !frames.get(0).getItem().is(net.minecraft.world.item.Items.DIAMOND)
                || !frames.get(0).getPos().relative(frames.get(0).getDirection().getOpposite()).equals(gold)) {
            wrong.append(" the item frame is not on the gold block at ").append(gold).append(": ")
                    .append(frames.stream().map(f -> f.getPos() + " facing " + f.getDirection() + " with " + f.getItem()).toList()).append(';');
        }
        var stands = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, box);
        if (stands.size() != 1 || stands.get(0).position().distanceTo(Vec3.atBottomCenterOf(stern.above())) > 0.1) {
            wrong.append(" the armor stand is not on the stern at ").append(stern).append(": ").append(stands.stream().map(a -> a.position()).toList()).append(';');
        }
        return wrong.toString();
    }

    /** How many of {@code block} are among {@code ship}'s blocks. */
    private static int countOn(ServerLevel level, ServerSubLevel ship, net.minecraft.world.level.block.Block block) {
        return (int) StationAssembly.blocksOf(level, ship).stream().filter(p -> level.getBlockState(p).is(block)).count();
    }

    /** A ship wider than the gate bumps and stays in deep space. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aShipTooWideForTheGateStaysBehind(GameTestHelper helper) {
        BlockPos origin = new BlockPos(112_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            // A bar of WIDTH + 4 stones across X, five blocks north of the pane.
            BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            command(server, space, ship, "fill " + (x - WIDTH / 2 - 2) + " " + y + " " + z + " " + (x + WIDTH / 2 + 1) + " " + y + " " + z + " minecraft:stone");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 3), new Vector3d());
                helper.runAfterDelay(CROSS_TICKS, () -> {
                    ServerSubLevel left = StationGameTests.shipNamed(space, name);
                    ServerSubLevel arrived = StationGameTests.shipNamed(earth, name);
                    if (arrived != null) {
                        command(server, earth, BlockPos.containing(arrived.logicalPose().position().x(), arrived.logicalPose().position().y(), arrived.logicalPose().position().z()), "sable remove @e[name=" + name + ",limit=1]");
                    }
                    if (left != null) {
                        command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
                    }
                    helper.assertTrue(left != null && arrived == null, "a ship too wide for the gate crossed: left=" + (left != null) + " arrived=" + (arrived != null));
                    takeDownFrame(space.getServer(), space, origin); // off the deep space portal list for later batches (n1201d-portal-frames-left-lit)
                    helper.succeed();
                });
            });
        });
    }

    /** Runs {@code then} once the chunk at {@code pos} is loaded, polling each tick up to {@code budget} ticks (then fails). */
    /**
     * Takes away what a ship that came through unassembled left before Earth's gate (stone, a Helm, a chest and what is in it), and
     * says what was there: stones, Helms, diamonds, then whether a Helm was found and where.
     */
    static int[] clearLooseHull(ServerLevel earth) {
        int[] found = new int[7];
        var gate = earth.getData(com.voidreclaimer.registry.ModAttachments.PORTAL_LINKS).gate();
        if (gate.isEmpty()) {
            return found;
        }
        BlockPos base = BlockPos.containing(gate.get().rect().centerBottom());
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-6, 1, 1), base.offset(6, 8, 20))) {
            net.minecraft.world.level.block.entity.BlockEntity entity = earth.getBlockEntity(p);
            if (earth.getBlockState(p).is(Blocks.STONE)) {
                found[0]++;
            } else if (entity instanceof HelmBlockEntity) {
                found[1]++;
                found[3] = 1;
                found[4] = p.getX();
                found[5] = p.getY();
                found[6] = p.getZ();
            } else if (entity instanceof Container chest) {
                found[2] += chest.countItem(Items.DIAMOND);
                chest.clearContent();
            } else {
                continue;
            }
            earth.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 2);
        }
        return found;
    }

    static void whenLoaded(GameTestHelper helper, ServerLevel level, BlockPos pos, int budget, Runnable then) {
        if (level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) && level.isLoaded(pos)) {
            helper.runAfterDelay(2, then);
        } else if (budget <= 0) {
            helper.fail("the chunk at " + pos + " never loaded in " + level.dimension().location());
        } else {
            helper.runAfterDelay(1, () -> whenLoaded(helper, level, pos, budget - 1, then));
        }
    }

    static void force(ServerLevel space, BlockPos origin) {
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                space.setChunkForced((origin.getX() >> 4) + cx, (origin.getZ() >> 4) + cz, true);
            }
        }
    }

    /**
     * Takes down the frame {@link #buildFrame} put up at {@code origin}, its panes with it: a pane left lit stays on the level's portal list,
     * which every ship's look reads.
     */
    private static void takeDownFrame(MinecraftServer server, ServerLevel level, BlockPos origin) {
        takeDownFrame(server, level, origin, Direction.EAST);
    }

    /** {@link #takeDownFrame(MinecraftServer, ServerLevel, BlockPos)} for a frame {@link #buildFrame(ServerLevel, BlockPos, Direction)} put up along {@code across}. */
    static void takeDownFrame(MinecraftServer server, ServerLevel level, BlockPos origin, Direction across) {
        BlockPos from = origin.relative(across, -1).below();
        BlockPos to = origin.relative(across, WIDTH).above(HEIGHT);
        command(server, level, origin, "fill " + from.getX() + " " + from.getY() + " " + from.getZ() + " " + to.getX() + " " + to.getY() + " " + to.getZ() + " minecraft:air");
    }

    /** A ring of portal frame around a WIDTH x HEIGHT opening whose bottom-left pane is {@code origin}, width along X. */
    private static void buildFrame(ServerLevel level, BlockPos origin) {
        buildFrame(level, origin, Direction.EAST);
    }

    /** {@link #buildFrame(ServerLevel, BlockPos)} with its width along {@code way}: east for a frame across X, south for one across Z. */
    static void buildFrame(ServerLevel level, BlockPos origin, Direction way) {
        for (int across = -1; across <= WIDTH; across++) {
            for (int up = -1; up <= HEIGHT; up++) {
                boolean interior = across >= 0 && across < WIDTH && up >= 0 && up < HEIGHT;
                boolean corner = (across == -1 || across == WIDTH) && (up == -1 || up == HEIGHT);
                if (!interior && !corner) {
                    level.setBlock(origin.relative(way, across).above(up), ModBlocks.PORTAL_FRAME.get().defaultBlockState(), 3);
                }
            }
        }
    }

    private static HelmBlockEntity helmOf(ServerLevel level, ServerSubLevel ship) {
        for (BlockPos p : StationAssembly.blocksOf(level, ship)) {
            if (level.getBlockEntity(p) instanceof HelmBlockEntity helm) {
                return helm;
            }
        }
        return null;
    }

    /** A ship on Earth flying back out through the gate comes out in deep space still moving (no gravity to stop it there). */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aShipFlyingBackOutKeepsItsVelocityInSpace(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        BlockPos exitSpot = new BlockPos(120_000, 200, 3_000);
        force(space, exitSpot);
        com.voidreclaimer.earth.PortalShape.Rect gate = com.voidreclaimer.earth.PortalTravel.ensureGate(earth, WIDTH, HEIGHT);
        BlockPos gateBase = BlockPos.containing(gate.centerBottom());
        force(earth, gateBase);
        // Earth's chunks take longer to come up than the void's: build only once the gate's chunk is really loaded, and
        // well after the other tests' once-per-run ship clean-ups and the outward test's arrival at this same gate.
        BlockPos ship = gateBase.above(3).south(4);
        helper.runAfterDelay(200, () -> whenLoaded(helper, earth, ship, 200, () -> {
            clearArea(server, space, exitSpot);
            // The way back out is this test's own exit: set it only now, after the outward test's crossing has written
            // its exit to the same planet.
            earth.setData(com.voidreclaimer.registry.ModAttachments.PORTAL_LINKS, earth.getData(com.voidreclaimer.registry.ModAttachments.PORTAL_LINKS)
                    .withExit(new com.voidreclaimer.earth.PortalLinks.Exit(ModDimensions.DEEP_SPACE, Vec3.atBottomCenterOf(exitSpot), net.minecraft.core.Direction.NORTH)));
            // A bar of three stones south of the gate, fast enough north to cross before gravity drops it below the opening.
            int x = ship.getX(), y = ship.getY(), z = ship.getZ();
            java.util.List<String> log = new java.util.ArrayList<>();
            log.addAll(command(server, earth, ship, "fill " + (x - 1) + " " + y + " " + z + " " + (x + 1) + " " + y + " " + z + " minecraft:stone"));
            log.addAll(command(server, earth, ship, "sable assemble connected " + x + " " + y + " " + z));
            helper.runAfterDelay(2, () -> {
                String name = "vr_test_" + ship.getX();
                try {
                    AeronauticsGameTests.nameShip(server, earth, ship);
                } catch (IllegalStateException e) {
                    helper.fail(e.getMessage() + "; setup: " + log);
                    return;
                }
                ServerSubLevel body = StationGameTests.shipNamed(earth, name);
                helper.assertTrue(body != null, "no ship on Earth: " + log);
                RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, -10), new Vector3d());
                helper.runAfterDelay(CROSS_TICKS, () -> {
                    ServerSubLevel left = StationGameTests.shipNamed(earth, name);
                    ServerSubLevel arrived = StationGameTests.shipNamed(space, name);
                    Vector3d velocity = arrived == null ? new Vector3d() : RigidBodyHandle.of(arrived).getLinearVelocity(new Vector3d());
                    double distance = arrived == null ? -1 : Vec3.atBottomCenterOf(exitSpot).distanceTo(
                            new Vec3(arrived.logicalPose().position().x(), arrived.logicalPose().position().y(), arrived.logicalPose().position().z()));
                    if (arrived != null) {
                        command(server, space, exitSpot, "sable remove @e[name=" + name + ",limit=1]");
                    }
                    if (left != null) {
                        command(server, earth, ship, "sable remove @e[name=" + name + ",limit=1]");
                    }
                    helper.assertTrue(left == null && arrived != null, "the ship did not come back out: left=" + (left != null) + " arrived=" + (arrived != null));
                    helper.assertTrue(velocity.z < -3.0, "the ship lost its speed north: " + velocity);
                    helper.assertTrue(distance < 64, "the ship came out far from the exit: " + distance);
                    helper.succeed();
                });
            });
        }));
    }

    /**
     * The two-player run of 2026-12-24, back out to deep space: a passenger who stood on the deck, whom Sable tracked there, comes out at rest
     * with no pull to bring them down on it again, and the ship flew on without them. They are given its speed and its frame once it has them.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "ship_portal_stood")
    public static void aPassengerStandingOnTheDeckKeepsTheShipsSpeedInSpace(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        BlockPos exitSpot = new BlockPos(133_000, 200, 3_000);
        force(space, exitSpot);
        forceGate(earth, true);
        com.voidreclaimer.earth.PortalShape.Rect gate = com.voidreclaimer.earth.PortalTravel.ensureGate(earth, WIDTH, HEIGHT);
        BlockPos ship = BlockPos.containing(gate.centerBottom()).above(3).south(4);
        int x = ship.getX(), y = ship.getY(), z = ship.getZ();
        String name = "vr_test_" + x;
        ServerPlayer[] stands = new ServerPlayer[1];
        String[] before = new String[1];
        Vec3[] place = new Vec3[1];
        String[] sentAt = new String[1];
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> helper.assertTrue(gateTicks(earth) && space.isPositionEntityTicking(exitSpot), "the two sides do not tick")).thenExecute(() -> {
            clearArea(server, space, exitSpot);
            earth.setData(com.voidreclaimer.registry.ModAttachments.PORTAL_LINKS, earth.getData(com.voidreclaimer.registry.ModAttachments.PORTAL_LINKS)
                    .withExit(new com.voidreclaimer.earth.PortalLinks.Exit(ModDimensions.DEEP_SPACE, Vec3.atBottomCenterOf(exitSpot), net.minecraft.core.Direction.NORTH)));
            command(server, earth, ship, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, earth, ship, "sable assemble connected " + x + " " + y + " " + z);
        }).thenIdle(2).thenExecute(() -> {
            AeronauticsGameTests.nameShip(server, earth, ship);
            ServerSubLevel body = StationGameTests.shipNamed(earth, name);
            helper.assertTrue(body != null, "no ship on Earth");
            var middle = body.logicalPose().position();
            stands[0] = TestPlayers.survivalOnRuinedEarth(helper, middle.x(), middle.y() + 0.5, middle.z());
            ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension) stands[0]).sable$setTrackingSubLevel(body);
            place[0] = body.logicalPose().transformPositionInverse(stands[0].position());
            before[0] = String.join(" ", com.voidreclaimer.earth.ShipPortalTravel.whyLines(earth, stands[0]));
            RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, -10), new Vector3d());
        }).thenWaitUntil(() -> {
            ServerSubLevel body = StationGameTests.shipNamed(earth, name);
            if (body != null && stands[0].level() == earth) {
                // Carried by its deck, as a standing player's own client moves with it.
                stands[0].setPos(body.logicalPose().transformPosition(place[0]));
                helper.fail("the ship has not crossed");
            }
            helper.assertTrue(stands[0].level() == space, "the ship crossed and its passenger did not");
            TestPlayers.acceptTeleports(stands[0]);
            stands[0].doTick();
            ServerSubLevel out = StationGameTests.shipNamed(space, name);
            helper.assertTrue(out != null && out.getUniqueId().equals(com.voidreclaimer.flight.ShipFrame.carried(stands[0])),
                    "the passenger who stood is through but not in the ship's frame: " + com.voidreclaimer.flight.ShipFrame.readout(stands[0]) + "; before: " + before[0]);
        }).thenExecute(() -> {
            ServerSubLevel out = StationGameTests.shipNamed(space, name);
            double off = com.voidreclaimer.flight.ShipFrame.distanceTo(out, stands[0].position());
            String added = com.voidreclaimer.flight.AddedSpeed.line(stands[0]);
            var speed = java.util.regex.Pattern.compile("kick\\): ([\\d.]+) b/s").matcher(added);
            double kick = speed.find() ? Double.parseDouble(speed.group(1)) : -1;
            double going = RigidBodyHandle.of(out).getLinearVelocity(new Vector3d()).length();
            sentAt[0] = added.replaceAll(".*(server tick \\d+).*", "$1");
            helper.assertTrue(before[0].contains(": crew"), "they were no crew before the crossing: " + before[0]);
            helper.assertTrue(off < 1.0, "the passenger is " + off + " off the ship");
            helper.assertTrue(going > 5 && Math.abs(kick - going) < 1.5, "the ship goes " + going + " b/s, and the passenger was sent " + added);
            // One its deck carries again by then, as Earth's pull does at once, is given nothing on top.
            ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension) stands[0]).sable$setTrackingSubLevel(out);
            TestPlayers.acceptTeleports(stands[0]);
            com.voidreclaimer.ship.motion.RejoinPlace.afterCrossing(stands[0], out.getUniqueId(), new com.voidreclaimer.ship.motion.RejoinPlace.Place(
                    out.logicalPose().transformPositionInverse(stands[0].position()), new Vec3(0, 0, -1)), true);
        }).thenWaitUntil(() -> helper.assertTrue(!com.voidreclaimer.ship.motion.RejoinPlace.waiting(stands[0].getUUID()), "still waiting")).thenExecute(() -> {
            String added = com.voidreclaimer.flight.AddedSpeed.line(stands[0]);
            TestPlayers.remove(stands[0]);
            command(server, space, exitSpot, "sable remove @e[name=" + name + ",limit=1]");
            forceGate(earth, false);
            helper.assertTrue(sentAt[0].startsWith("server tick") && added.contains(sentAt[0]), "one its deck carries was sent the ship's speed again: " + added + ", first at " + sentAt[0]);
        }).thenSucceed();
    }

    /**
     * The two-player run of 2026-12-24: a ship touched the ground just past the portal, and its floating passenger's frame went on at the old speed
     * for three seconds, which drove them into its wall until the hits killed them. The frame follows the ship as it is once the two part.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_portal_coast_ends")
    public static void aFloatingPassengersFrameStopsWithTheShipAfterACrossing(GameTestHelper helper) {
        BlockPos ship = new BlockPos(1_868_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int x = ship.getX(), y = ship.getY(), z = ship.getZ();
        String name = "vr_test_" + x;
        force(space, ship);
        ServerPlayer[] floats = new ServerPlayer[1];
        List<List<net.minecraft.network.protocol.Packet<?>>> told = new java.util.ArrayList<>();
        int[] coasting = new int[3];
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> helper.assertTrue(space.isPositionEntityTicking(ship), "the ship's place does not tick")).thenExecute(() -> {
            command(server, space, ship, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
        }).thenIdle(2).thenExecute(() -> {
            AeronauticsGameTests.nameShip(server, space, ship);
            ServerSubLevel body = StationGameTests.shipNamed(space, name);
            helper.assertTrue(body != null, "no ship");
            RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 7.0), new Vector3d());
        }).thenIdle(3).thenExecute(() -> {
            ServerSubLevel body = StationGameTests.shipNamed(space, name);
            var at = body.logicalPose().position();
            floats[0] = TestPlayers.survivalInDeepSpace(helper, at.x(), at.y() + 2.0, at.z());
            told.add(TestPlayers.recordPackets(floats[0], net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket.class));
            com.voidreclaimer.ship.motion.RejoinPlace.afterCrossing(floats[0], body.getUniqueId(),
                    com.voidreclaimer.ship.motion.RejoinPlace.placeOf(floats[0], floats[0].position(), body), false);
        }).thenExecuteFor(20, () -> {
            TestPlayers.acceptTeleports(floats[0]);
            floats[0].doTick();
        }).thenExecute(() -> {
            // The hull kept its speed, so the coast goes on. Then it stops, as their client stalls with a teleport to answer.
            coasting[0] = com.voidreclaimer.flight.ShipFrame.coastLeft(floats[0]);
            RigidBodyHandle.of(StationGameTests.shipNamed(space, name)).addLinearAndAngularVelocity(new Vector3d(0, 0, -7.0), new Vector3d());
            floats[0].connection.teleport(floats[0].getX(), floats[0].getY(), floats[0].getZ(), floats[0].getYRot(), floats[0].getXRot());
        }).thenIdle(5).thenExecute(() -> coasting[2] = com.voidreclaimer.flight.ShipFrame.coastLeft(floats[0])).thenExecuteFor(5, () -> {
            TestPlayers.acceptTeleports(floats[0]);
            floats[0].doTick();
        }).thenExecute(() -> {
            coasting[1] = com.voidreclaimer.flight.ShipFrame.coastLeft(floats[0]);
            ServerSubLevel body = StationGameTests.shipNamed(space, name);
            boolean kept = com.voidreclaimer.flight.ShipFrame.ship(floats[0]) == body;
            String frame = com.voidreclaimer.flight.ShipFrame.readout(floats[0]);
            int alone = 0;
            for (var packet : told.get(0)) {
                if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket sent
                        && sent.payload() instanceof com.voidreclaimer.network.AddSpeedPayload payload && payload.frame().isPresent() && !payload.frame().get().coasts()) {
                    alone++;
                }
            }
            // The end of a coast keeps the frame's speed till the next tick reads the ship, so a teleport in the same go finds it; another ship's does not.
            Vec3 going = new Vec3(0, 0, 0.35);
            com.voidreclaimer.flight.ShipFrame.carried(floats[0], body.getUniqueId(), going);
            com.voidreclaimer.flight.ShipFrame.keep(floats[0], body.getUniqueId());
            Vec3 same = com.voidreclaimer.flight.ShipFrame.speed(floats[0]);
            com.voidreclaimer.flight.ShipFrame.keep(floats[0], new java.util.UUID(5L, 6L));
            Vec3 other = com.voidreclaimer.flight.ShipFrame.speed(floats[0]);
            TestPlayers.stopRecording(floats[0]);
            TestPlayers.remove(floats[0]);
            command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
            helper.assertTrue(same.equals(going) && other.equals(Vec3.ZERO), "the frame's speed is " + same + " at the end of its coast, and " + other + " on another ship");
            helper.assertTrue(coasting[2] > 0, "the coast ended while their client had a teleport to answer");
            helper.assertTrue(coasting[0] > 0, "the coast ended while the ship kept its speed: " + frame);
            helper.assertTrue(coasting[1] == 0 && kept, "the ship stopped and its passenger's frame coasts on, " + coasting[1] + " ticks to go: " + frame);
            helper.assertTrue(alone == 1, "their client was told " + alone + " times to follow the ship as it is");
        }).thenSucceed();
    }

    /**
     * The two-player runs of 2026-12-24, down to Earth: a passenger over the deck comes out floating just over it. Sent the ship's frame alone,
     * they came out at rest and slid aft: they are sent its speed too (the owner's answer of 2026-12-24). One the deck carries again by then is
     * sent nothing: with the speed on top they slid off the bow when the pilot braked.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_portal_stood_earth")
    public static void aPassengerOverTheDeckKeepsTheShipsSpeedOnEarth(GameTestHelper helper) {
        overTheDeckToEarth(helper, 1_864_000, false);
    }

    /** As above with a Diver, who walks on Earth: the deck has them again at once, and the ship's speed on top would slide them to its bow. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_portal_stood_earth_diver")
    public static void aWalkerFromTheDeckIsNotSentTheShipsSpeedOnEarth(GameTestHelper helper) {
        overTheDeckToEarth(helper, 1_872_000, true);
    }

    /** A ship with one passenger over its deck flies down to Earth: a flying body, sent the ship's speed there, or a Diver, who is not. */
    private static void overTheDeckToEarth(GameTestHelper helper, int at, boolean diver) {
        BlockPos origin = new BlockPos(at, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        force(space, origin);
        forceGate(earth, true);
        BlockPos ship = origin.east(WIDTH / 2).above(1).north(5);
        int x = ship.getX(), y = ship.getY(), z = ship.getZ();
        String name = "vr_test_" + x;
        ServerPlayer[] stands = new ServerPlayer[1];
        Vec3[] place = new Vec3[1];
        String[] before = new String[2];
        String[] first = new String[1];
        Vec3[] going = new Vec3[1];
        double[] off = new double[1];
        // Said at the end, together: a check that fails half way lets the steps after it run, and theirs would be the reason given.
        List<String> wrong = new java.util.ArrayList<>();
        helper.startSequence().thenIdle(5).thenWaitUntil(() -> helper.assertTrue(space.isPositionEntityTicking(origin), "the portal's side does not tick")).thenExecute(() -> {
            clearArea(server, space, origin);
            buildFrame(space, origin);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            command(server, space, ship, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
        }).thenIdle(2).thenExecute(() -> {
            AeronauticsGameTests.nameShip(server, space, ship);
            ServerSubLevel body = StationGameTests.shipNamed(space, name);
            helper.assertTrue(body != null, "no ship");
            stands[0] = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y + 1.5, z + 0.5);
            if (diver) {
                com.voidreclaimer.body.Bodies.store(stands[0], com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DIVER));
            }
            ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension) stands[0]).sable$setTrackingSubLevel(body);
            place[0] = body.logicalPose().transformPositionInverse(stands[0].position());
            before[0] = String.join(" ", com.voidreclaimer.earth.ShipPortalTravel.whyLines(space, stands[0]));
            before[1] = com.voidreclaimer.flight.AddedSpeed.line(stands[0]);
            RigidBodyHandle.of(body).addLinearAndAngularVelocity(new Vector3d(0, 0, 8.0), new Vector3d());
        }).thenWaitUntil(() -> {
            ServerSubLevel body = StationGameTests.shipNamed(space, name);
            if (body != null && stands[0].level() == space) {
                stands[0].setPos(body.logicalPose().transformPosition(place[0]));
                helper.fail("the ship has not crossed");
            }
            ServerSubLevel out = StationGameTests.shipNamed(earth, name);
            helper.assertTrue(stands[0].level() == earth && out != null, "the ship crossed and its passenger did not");
            helper.assertTrue(RigidBodyHandle.of(out).getLinearVelocity(new Vector3d()).length() > 3, "the ship has not been given its speed yet");
        }).thenExecuteFor(20, () -> {
            TestPlayers.acceptTeleports(stands[0]);
            stands[0].doTick();
            ServerSubLevel out = StationGameTests.shipNamed(earth, name);
            // The ship's own speed and the passenger's place on it, at the tick the speed is sent.
            if (going[0] == null && out != null && !com.voidreclaimer.flight.AddedSpeed.line(stands[0]).equals(before[1])) {
                var speed = RigidBodyHandle.of(out).getLinearVelocity(new Vector3d());
                going[0] = new Vec3(speed.x, speed.y, speed.z);
                off[0] = com.voidreclaimer.flight.ShipFrame.distanceTo(out, stands[0].position());
            }
        }).thenExecute(() -> {
            String added = com.voidreclaimer.flight.AddedSpeed.line(stands[0]);
            ServerSubLevel out = StationGameTests.shipNamed(earth, name);
            if (!before[0].contains(": crew")) {
                wrong.add("they were no crew before the crossing: " + before[0]);
            }
            if (com.voidreclaimer.flight.ShipFrame.ship(stands[0]) != out) {
                wrong.add("they are beyond in no frame of the ship's: " + com.voidreclaimer.flight.ShipFrame.readout(stands[0]));
            }
            if (com.voidreclaimer.flight.ThrusterFlight.isActive(stands[0]) == diver) {
                wrong.add(diver ? "the Diver flies on Earth: this tests no walker" : "the Drone does not fly on Earth");
            }
            if (diver) {
                if (!added.equals(before[1])) {
                    wrong.add("one who walks on the deck was sent the ship's speed on top of its carry: " + added);
                }
                return;
            }
            var sent = java.util.regex.Pattern.compile("\\((-?[\\d.]+), (-?[\\d.]+), (-?[\\d.]+)\\) sent").matcher(added);
            if (going[0] == null || !sent.find()) {
                wrong.add("one who floats over the deck on Earth was not sent the ship's speed: " + added);
                return;
            }
            Vec3 kick = new Vec3(Double.parseDouble(sent.group(1)), Double.parseDouble(sent.group(2)), Double.parseDouble(sent.group(3)));
            if (kick.distanceTo(going[0]) > 1.5) {
                wrong.add("the ship goes " + going[0] + " b/s, and the passenger was sent " + added);
            }
            if (off[0] > 1.0) {
                wrong.add("the passenger is " + off[0] + " off the ship as its speed is sent");
            }
            // One the deck carries again by the time their client answers.
            first[0] = added.replaceAll(".*(server tick \\d+).*", "$1");
            ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension) stands[0]).sable$setTrackingSubLevel(out);
            TestPlayers.acceptTeleports(stands[0]);
            com.voidreclaimer.ship.motion.RejoinPlace.afterCrossing(stands[0], out.getUniqueId(),
                    com.voidreclaimer.ship.motion.RejoinPlace.placeOf(stands[0], stands[0].position(), out), true);
        }).thenWaitUntil(() -> helper.assertTrue(!com.voidreclaimer.ship.motion.RejoinPlace.waiting(stands[0].getUUID()), "still waiting")).thenExecute(() -> {
            String added = com.voidreclaimer.flight.AddedSpeed.line(stands[0]);
            TestPlayers.remove(stands[0]);
            command(server, earth, ship, "sable remove @e[name=" + name + ",limit=1]");
            forceGate(earth, false);
            if (first[0] != null && !added.contains(first[0])) {
                wrong.add("one the deck carries was sent the ship's speed on Earth: " + added + ", first at " + first[0]);
            }
            helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        }).thenSucceed();
    }

    /** What the log says of a crossing's passenger besides what they got: flying or walking, and how far over the deck, measured as the ship lies. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theLogSaysHowFarOverTheDeckAPassengerIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(324_600, 230, 4_200);
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.gametest.TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new org.joml.Quaterniond().rotateZ(Math.toRadians(90.0)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 over = deck.world(deck.local(0.0, 3.0, 0.0));
                ServerPlayer flyer = TestPlayers.survivalInDeepSpace(helper, over.x, over.y, over.z);
                String near = com.voidreclaimer.ship.motion.RejoinPlace.stance(flyer, deck.ship());
                Vec3 off = deck.world(deck.local(0.0, 30.0, 0.0));
                flyer.setPos(off);
                String far = com.voidreclaimer.ship.motion.RejoinPlace.stance(flyer, deck.ship());
                TestPlayers.remove(flyer);
                ServerPlayer walker = TestPlayers.join(helper);
                String walks = com.voidreclaimer.ship.motion.RejoinPlace.stance(walker, deck.ship());
                TestPlayers.remove(walker);
                deck.remove(space);
                helper.assertTrue(near.equals("they fly, 3.0 blocks over the deck"), "3 blocks over a deck on its side the log says: " + near);
                helper.assertTrue(far.equals("they fly, no deck within 16 blocks under them"), "30 blocks over it the log says: " + far);
                helper.assertTrue(walks.startsWith("they walk"), "of one with weight and no thrust the log says: " + walks);
                helper.succeed();
            });
        });
    }
}
