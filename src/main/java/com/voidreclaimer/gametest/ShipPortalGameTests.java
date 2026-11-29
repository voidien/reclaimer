package com.voidreclaimer.gametest;

import static com.voidreclaimer.gametest.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.AeronauticsGameTests.command;

import com.voidreclaimer.earth.AtmosphericPortals;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * north of it is shoved south through the pane.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipPortalGameTests {
    private static final int WIDTH = 12, HEIGHT = 6;
    private static final int CROSS_TICKS = 80;

    private ShipPortalGameTests() {}

    /** A small ship with its pilot flies south into the pane and comes out on ruined Earth, still moving, pilot seated. */
    @GameTest(template = "empty", timeoutTicks = 600)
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
                    helper.succeed();
                });
            });
        });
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
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A body held in a ship's frame (Mag Boots, a Gravity Generator) is aboard it, though Sable never tracks a held body: it is the ship's
     * crew, so a crossing takes it along, and a lit pane it stands in leaves it to its ship rather than sending it alone to the far side
     * of Earth, 500 blocks from where its ship comes out (known issue crew-ahead-crosses-alone, found in the test client on 2026-11-29).
     * A body held to the world's own blocks is aboard nothing: it is no crew and still goes through the pane by itself, and so does one
     * floating free.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_portal_crew")
    public static void aBodyHeldAboardIsItsShipsCrewAndThePaneLeavesItToTheShip(GameTestHelper helper) {
        BlockPos origin = new BlockPos(122_000, 200, 3_000);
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
            command(server, space, ship, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=south]");
            command(server, space, ship, "sable assemble connected " + x + " " + y + " " + z);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, ship);
                String name = "vr_test_" + ship.getX();
                ServerSubLevel body = StationGameTests.shipNamed(space, name);
                helper.assertTrue(body != null, "no ship");
                // On the deck's bow corner, held to it: the spot a body reaches the pane from before its ship's middle does.
                Vec3 bow = Vec3.atBottomCenterOf(ship.offset(1, 1, 1));
                ServerPlayer aboard = TestPlayers.survivalInDeepSpace(helper, bow.x, bow.y, bow.z);
                com.voidreclaimer.space.hold.Holds.hold(aboard, body, net.minecraft.core.Direction.UP, HeldDecks.PULL);
                ServerPlayer grounded = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 3.5, origin.getY() + 1, origin.getZ() + 0.5);
                com.voidreclaimer.space.hold.Holds.holdInWorld(grounded, net.minecraft.core.Direction.UP, HeldDecks.PULL,
                        com.voidreclaimer.space.hold.HoldRule.axis(net.minecraft.core.Direction.UP));
                ServerPlayer free = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 5.5, origin.getY() + 1, origin.getZ() + 0.5);
                var crew = com.voidreclaimer.earth.ShipPortalTravel.crewOf(space, body);
                boolean[] aboardOf = {com.voidreclaimer.earth.ShipPortalTravel.aboardAVessel(aboard), com.voidreclaimer.earth.ShipPortalTravel.aboardAVessel(grounded),
                        com.voidreclaimer.earth.ShipPortalTravel.aboardAVessel(free)};
                // Each body stood in the pane: the portal's own test of whether it sets a body on its way.
                BlockPos pane = origin.east(1).above(1);
                var paneState = space.getBlockState(pane);
                boolean lit = paneState.is(ModBlocks.ATMOSPHERIC_PORTAL.get());
                for (ServerPlayer player : new ServerPlayer[] {aboard, grounded, free}) {
                    player.portalProcess = null;
                    paneState.entityInside(space, pane, player);
                }
                boolean[] sent = {aboard.portalProcess != null, grounded.portalProcess != null, free.portalProcess != null};
                String facts = "crew " + crew.stream().map(p -> p == aboard ? "aboard" : p == grounded ? "grounded" : p == free ? "free" : "other").toList()
                        + ", aboard a vessel " + java.util.Arrays.toString(aboardOf) + ", set on its way by the pane " + java.util.Arrays.toString(sent)
                        + " (held aboard, held to the world, free), pane lit " + lit;
                for (ServerPlayer player : new ServerPlayer[] {aboard, grounded, free}) {
                    player.portalProcess = null;
                    com.voidreclaimer.space.hold.Holds.release(player);
                    TestPlayers.remove(player);
                }
                command(server, space, ship, "sable remove @e[name=" + name + ",limit=1]");
                helper.assertTrue(lit, "no pane to stand in: " + facts);
                helper.assertTrue(crew.contains(aboard), "a body held in the ship's frame is not its crew, so a crossing would leave it behind: " + facts);
                helper.assertTrue(!crew.contains(grounded) && !crew.contains(free), "a body not aboard is counted as crew: " + facts);
                helper.assertTrue(aboardOf[0] && !aboardOf[1] && !aboardOf[2], "aboard a vessel should be the held one only: " + facts);
                helper.assertTrue(!sent[0], "the pane sent a body held aboard its ship on alone: " + facts);
                helper.assertTrue(sent[1] && sent[2], "the pane no longer sends a body held to the world, or one free: " + facts);
                helper.succeed();
            });
        });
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
            CompoundTag docked = new CompoundTag();
            docked.putLongArray("docked", new long[] {ship.north().asLong()});
            space.getBlockEntity(ship.above()).loadWithComponents(docked, space.registryAccess());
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
                    helper.assertTrue(left != null && arrived == null, "a ship with something docked crossed: left=" + (left != null) + " arrived=" + (arrived != null));
                    // Turned back, it leaves Earth's way home as it was (the mod review, 2026-11-06): not through this frame.
                    var exit = earth.getData(com.voidreclaimer.registry.ModAttachments.PORTAL_LINKS).exit();
                    helper.assertFalse(exit.isPresent() && exit.get().base().distanceTo(Vec3.atCenterOf(origin)) < 32,
                            "a ship turned back moved Earth's way home to its portal: " + exit);
                    helper.succeed();
                });
            });
        });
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
    private static int[] clearLooseHull(ServerLevel earth) {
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

    private static void whenLoaded(GameTestHelper helper, ServerLevel level, BlockPos pos, int budget, Runnable then) {
        if (level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) && level.isLoaded(pos)) {
            helper.runAfterDelay(2, then);
        } else if (budget <= 0) {
            helper.fail("the chunk at " + pos + " never loaded in " + level.dimension().location());
        } else {
            helper.runAfterDelay(1, () -> whenLoaded(helper, level, pos, budget - 1, then));
        }
    }

    private static void force(ServerLevel space, BlockPos origin) {
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                space.setChunkForced((origin.getX() >> 4) + cx, (origin.getZ() >> 4) + cz, true);
            }
        }
    }

    /** A ring of portal frame around a WIDTH x HEIGHT opening whose bottom-left pane is {@code origin}, width along X. */
    private static void buildFrame(ServerLevel level, BlockPos origin) {
        for (int across = -1; across <= WIDTH; across++) {
            for (int up = -1; up <= HEIGHT; up++) {
                boolean interior = across >= 0 && across < WIDTH && up >= 0 && up < HEIGHT;
                boolean corner = (across == -1 || across == WIDTH) && (up == -1 || up == HEIGHT);
                if (!interior && !corner) {
                    level.setBlock(origin.east(across).above(up), ModBlocks.PORTAL_FRAME.get().defaultBlockState(), 3);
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
}
