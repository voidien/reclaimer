package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameScenes;
import com.voidreclaimer.debug.GateTimer;
import com.voidreclaimer.debug.SceneArrival;
import com.voidreclaimer.debug.Speedway;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.launch.LaunchComplex;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The test scenes really build what they promise, also when built twice. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TestScenesGameTests {
    private TestScenesGameTests() {}

    /** A parked shell and another player's body are in the way like any block, and the extension point hears about the hit. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBigBodyStopsAtOtherBodies(GameTestHelper helper) {
        BlockPos origin = new BlockPos(95_200, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.SHUTTLE));
            player.setYRot(0f);
            player.setXRot(0f);
            var ahead = new net.minecraft.world.phys.Vec3(0.0, 0.0, 2.0);
            helper.assertTrue(com.voidreclaimer.body.BoxCollision.resolve(player, ahead) == ahead, "something is in the way already");
            // A Drone shell ahead of the nose, whose own vanilla box is all that is in the way.
            var shell = com.voidreclaimer.link.BodyHost.spawn(space, player.position().add(0.0, 1.5, 9.0), com.voidreclaimer.link.HostRole.SHELL,
                    com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), player.getUUID());
            TestEventListeners.COLLISIONS.remove(player.getUUID());
            double allowed = com.voidreclaimer.body.BoxCollision.resolve(player, ahead).z;
            helper.assertTrue(allowed < 2.0, "the Shuttle went through a shell");
            Double hit = TestEventListeners.COLLISIONS.get(player.getUUID());
            helper.assertTrue(hit != null && Math.abs(hit - 2.0) < 1e-6, "a head-on hit at 2.0 a tick lost " + hit);
            shell.discard();
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A Titan shell, and a body ahead of its nose looking back at it, further from the shell's feet than its vanilla box reaches. */
    private static void flyAtATitansNose(GameTestHelper helper, BlockPos origin, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> flyer) {
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY() + 13.0, origin.getZ() + 44.5);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(flyer));
            player.setYRot(180f);
            player.setXRot(0f);
            var ahead = new net.minecraft.world.phys.Vec3(0.0, 0.0, -2.0);
            var shell = com.voidreclaimer.link.BodyHost.spawn(space, origin.getBottomCenter(), com.voidreclaimer.link.HostRole.SHELL,
                    com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN), player.getUUID());
            shell.setYRot(0f);
            shell.setXRot(0f);
            double start = player.getZ();
            for (int tick = 0; tick < 12 && com.voidreclaimer.body.BoxCollision.resolve(player, ahead).z <= -1.9; tick++) {
                player.setPos(player.position().add(ahead));
            }
            double stopped = player.getZ();
            helper.assertTrue(start - stopped < 22.0, "it flew " + (start - stopped) + " blocks, into the saucer");
            helper.assertTrue(com.voidreclaimer.body.BoxCollision.resolve(player, ahead).z > -1.9, "nothing stopped it");
            helper.assertTrue(stopped - origin.getZ() > 20.0, "it stopped at " + (stopped - origin.getZ()) + " blocks from the Titan's feet, not at its nose");
            shell.discard();
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShuttleStopsAtATitansNoseFarFromItsVanillaBox(GameTestHelper helper) {
        flyAtATitansNose(helper, new BlockPos(95_600, 300, 0), com.voidreclaimer.body.BuiltinBodies.SHUTTLE);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDroneStopsAtATitansNose(GameTestHelper helper) {
        flyAtATitansNose(helper, new BlockPos(96_000, 300, 0), com.voidreclaimer.body.BuiltinBodies.DRONE);
    }

    /** The view jumps a quarter turn: a Titan's nose follows slowly and thrust goes with it, and a Mech is there at once. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBigBodyTurnsWithWeightAndThrustFollowsTheNose(GameTestHelper helper) {
        BlockPos origin = new BlockPos(94_800, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN));
            player.setYRot(0f);
            player.setXRot(0f);
            com.voidreclaimer.body.BodyTurning.turn(player);
            player.setYRot(90f);
            for (int tick = 0; tick < 10; tick++) {
                player.tickCount++;
                com.voidreclaimer.body.BodyTurning.turn(player);
            }
            float turned = com.voidreclaimer.body.BodyTurning.of(player).yaw();
            helper.assertTrue(turned > 1f && turned < 30f, "half a second after a quarter turn the Titan has turned " + turned);
            var input = com.voidreclaimer.flight.FlightInput.of(true, false, false, false, false, false);
            var thrust = com.voidreclaimer.flight.ThrusterFlight.step(player, net.minecraft.world.phys.Vec3.ZERO, input);
            helper.assertTrue(thrust.z > Math.abs(thrust.x), "thrust went along the view, not the nose: " + thrust);

            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH));
            player.tickCount++;
            com.voidreclaimer.body.BodyTurning.turn(player);
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.of(player).yaw() == 90f, "a Mech lags its view");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static double halfTurn(GameTestHelper helper, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> chassis) {
        var body = com.voidreclaimer.body.Bodies.preview(com.voidreclaimer.body.Bodies.preset(chassis), helper.getLevel().registryAccess());
        double rate = com.voidreclaimer.body.BodyHeading.degreesPerTick(body.stats(),
                com.voidreclaimer.body.BodyHeading.TURN_FACTOR, com.voidreclaimer.body.BodyHeading.SLOWEST_TURN, com.voidreclaimer.body.BodyHeading.FASTEST_TURN);
        return 180.0 / (rate * com.voidreclaimer.api.body.FlightStats.TICKS_PER_SECOND);
    }

    private static double fullHalfTurn(GameTestHelper helper, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> chassis) {
        var body = com.voidreclaimer.body.Bodies.preview(com.voidreclaimer.body.Bodies.preset(chassis, true), helper.getLevel().registryAccess());
        double rate = com.voidreclaimer.body.BodyHeading.degreesPerTick(body.stats(),
                com.voidreclaimer.body.BodyHeading.TURN_FACTOR, com.voidreclaimer.body.BodyHeading.SLOWEST_TURN, com.voidreclaimer.body.BodyHeading.FASTEST_TURN);
        return 180.0 / (rate * com.voidreclaimer.api.body.FlightStats.TICKS_PER_SECOND);
    }

    /** The owner's numbers for a half turn, from the bodies as built, so a change to a section or a mass can't drift from them unseen. */
    @GameTest(template = "empty")
    public static void theBuiltInBodiesTakeTheOwnersTimeToTurn(GameTestHelper helper) {
        double shuttle = halfTurn(helper, com.voidreclaimer.body.BuiltinBodies.SHUTTLE);
        double ship = halfTurn(helper, com.voidreclaimer.body.BuiltinBodies.SHIP);
        double titan = halfTurn(helper, com.voidreclaimer.body.BuiltinBodies.TITAN);
        double colossus = halfTurn(helper, com.voidreclaimer.body.BuiltinBodies.COLOSSUS);
        helper.assertTrue(Math.abs(colossus - 3.0) < 0.1, "Colossus " + colossus + ", full body " + fullHalfTurn(helper, com.voidreclaimer.body.BuiltinBodies.COLOSSUS));
        helper.assertTrue(Math.abs(shuttle - 1.5) < 0.1, "Shuttle " + shuttle);
        helper.assertTrue(Math.abs(ship - 4.0) < 0.1, "Ship " + ship);
        helper.assertTrue(Math.abs(titan - 12.0) < 0.2, "Titan " + titan);
        helper.succeed();
    }

    /** The flying client says where the body points. The server believes it only as far as the body could turn, and anyone else stops at where it says. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theServerHoldsAHeardHeadingToTheBodysRate(GameTestHelper helper) {
        BlockPos origin = new BlockPos(96_400, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            var titan = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(titan, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN));
            titan.setYRot(0f);
            titan.setXRot(0f);
            titan.doTick();
            // In the order they arrive: the packet that moved the view, then the heading, which has only just left where the view was.
            titan.setYRot(120f);
            com.voidreclaimer.body.BodyTurning.heard(titan, true, 0.5f, 0f, 0f);
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.of(titan).yaw() == 0.5f, "the first word was dragged to " + com.voidreclaimer.body.BodyTurning.of(titan).yaw());
            com.voidreclaimer.body.BodyTurning.heard(titan, false, 0f, 0f, 0f);
            titan.setYRot(0f);
            titan.doTick();
            titan.setYRot(90f);
            com.voidreclaimer.body.BodyTurning.heard(titan, true, 90f, 0f, 0f);
            float believed = com.voidreclaimer.body.BodyTurning.of(titan).yaw();
            helper.assertTrue(believed > 0f && believed < 2f, "a Titan was believed to have turned " + believed + " degrees in a tick");
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.of((net.minecraft.world.entity.LivingEntity) titan).yaw() == believed, "the two lookups differ");
            com.voidreclaimer.body.BodyTurning.heard(titan, true, Float.NaN, 0f, 0f);
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.of(titan).yaw() == believed, "a heading of NaN got through");
            com.voidreclaimer.body.BodyTurning.heard(titan, false, 0f, 0f, 0f);
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.of(titan).yaw() == titan.getYRot(), "a body that caught up still lags");
            var drone = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(drone, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE));
            com.voidreclaimer.body.BodyTurning.heard(drone, true, 90f, 0f, 0f);
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.of(drone).yaw() == drone.getYRot(), "a Drone has no heading of its own");
            // A small body's roll is kept, as a big one's caught-up roll is, so the others' clients draw it rolled (remote-small-roll).
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.heardRoll(drone) == 0f, "a Drone that said a heading kept a roll of " + com.voidreclaimer.body.BodyTurning.heardRoll(drone));
            com.voidreclaimer.body.BodyTurning.heard(drone, false, 0f, 0f, 30f);
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.heardRoll(drone) == 30f, "a Drone's roll of 30 was heard as " + com.voidreclaimer.body.BodyTurning.heardRoll(drone));
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.of(drone).yaw() == drone.getYRot(), "a rolled Drone has a heading of its own");
            com.voidreclaimer.body.BodyTurning.heard(drone, false, 0f, 0f, 0f);
            helper.assertTrue(com.voidreclaimer.body.BodyTurning.heardRoll(drone) == 0f, "a Drone's last word of no roll left " + com.voidreclaimer.body.BodyTurning.heardRoll(drone));
            TestPlayers.remove(titan);
            TestPlayers.remove(drone);
            helper.succeed();
        });
    }

    /**
     * A big body's hit boxes roll with its flight roll (the owner's answer of 2026-11-09): the roll its client tells the server turns the
     * server's boxes, so a Ship rolled a quarter turn stands as tall as it was wide; and a big body's own turn follows its view's roll at
     * its turn rate, as it does the view's yaw and pitch.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRolledBigBodysBoxesRollWithIt(GameTestHelper helper) {
        BlockPos origin = new BlockPos(96_600, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            var ship = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(ship, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.SHIP));
            ship.setYRot(0f);
            ship.setXRot(0f);
            com.voidreclaimer.body.BodyTurning.heard(ship, false, 0f, 0f, 0f);
            net.minecraft.world.phys.AABB level = extent(com.voidreclaimer.body.BoxCollision.footprint(ship));
            com.voidreclaimer.body.BodyTurning.heard(ship, false, 0f, 0f, 90f);
            net.minecraft.world.phys.AABB rolled = extent(com.voidreclaimer.body.BoxCollision.footprint(ship));
            String facts = String.format(java.util.Locale.ROOT, "level %.3f wide and %.3f tall, rolled %.3f wide and %.3f tall, heard roll %.1f",
                    level.getXsize(), level.getYsize(), rolled.getXsize(), rolled.getYsize(), com.voidreclaimer.body.BodyTurning.of(ship).roll());
            com.voidreclaimer.VoidReclaimer.LOGGER.info("Rolled boxes: {}", facts);
            helper.assertTrue(Math.abs(level.getXsize() - level.getYsize()) > 0.5, "a Ship as wide as it is tall proves nothing: " + facts);
            helper.assertTrue(Math.abs(rolled.getXsize() - level.getYsize()) < 0.05 && Math.abs(rolled.getYsize() - level.getXsize()) < 0.05,
                    "the server's boxes did not roll a quarter turn: " + facts);
            // The overlap check (BodyTurning.place) too: a slab of blocks above the level Ship, across its rolled width and its length, that
            // only its rolled boxes reach.
            var space = ship.serverLevel();
            int rowY = (int) Math.floor((level.maxY + rolled.maxY) / 2.0);
            java.util.List<BlockPos> row = new java.util.ArrayList<>();
            for (int x = (int) Math.floor(rolled.minX); x <= (int) Math.floor(rolled.maxX); x++) {
                for (int z = (int) Math.floor(level.minZ); z <= (int) Math.floor(level.maxZ); z++) {
                    row.add(new BlockPos(x, rowY, z));
                }
            }
            row.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3));
            double rolledIn = com.voidreclaimer.body.BoxCollision.overlap(ship);
            com.voidreclaimer.body.BodyTurning.heard(ship, false, 0f, 0f, 0f);
            double levelIn = com.voidreclaimer.body.BoxCollision.overlap(ship);
            row.forEach(at -> space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3));
            helper.assertTrue(levelIn == 0.0 && rolledIn > 0.1, "the overlap check's boxes did not roll: level " + levelIn + " deep, rolled " + rolledIn
                    + " deep, slab at y " + rowY + " (level top " + level.maxY + ", rolled top " + rolled.maxY + "); " + facts);
            // A Titan's own turn: its view rolls a quarter turn, and it follows at its rate, under a degree a tick.
            var titan = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 40.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(titan, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN));
            titan.setYRot(0f);
            titan.setXRot(0f);
            titan.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_ROLL, 0f);
            com.voidreclaimer.body.BodyTurning.turn(titan);
            titan.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_ROLL, 90f);
            com.voidreclaimer.body.BodyTurning.turn(titan);
            com.voidreclaimer.body.BodyHeading turned = com.voidreclaimer.body.BodyTurning.of(titan);
            helper.assertTrue(turned.roll() > 0f && turned.roll() < 1f && Math.abs(turned.yaw()) < 1e-3f && Math.abs(turned.pitch()) < 1e-3f,
                    "a Titan's heading did not follow its view's roll at its rate: " + turned);
            TestPlayers.remove(ship);
            TestPlayers.remove(titan);
            helper.succeed();
        });
    }

    /** The box round every corner of {@code boxes}. */
    private static net.minecraft.world.phys.AABB extent(java.util.List<com.voidreclaimer.body.BodyBoxes.Box> boxes) {
        net.minecraft.world.phys.AABB out = null;
        for (com.voidreclaimer.body.BodyBoxes.Box box : boxes) {
            for (net.minecraft.world.phys.Vec3 corner : com.voidreclaimer.body.BodyBoxes.corners(box)) {
                net.minecraft.world.phys.AABB at = new net.minecraft.world.phys.AABB(corner, corner);
                out = out == null ? at : out.minmax(at);
            }
        }
        return out;
    }

    /** The server sees a Ship parked deep in a wall it was clear of, and after two seconds sends it back. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyHeldDeepInAWallGoesBack(GameTestHelper helper) {
        BlockPos origin = new BlockPos(96_800, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.SHIP));
            player.setYRot(0f);
            player.setXRot(0f);
            var start = player.position();
            for (int tick = 0; tick < 12; tick++) {
                player.tickCount++;
                player.doTick();
            }
            helper.assertTrue(player.position().distanceTo(start) < 0.1, "a body in the open moved");
            BlockPos wall = origin.offset(0, 0, 40);
            for (int x = -8; x <= 8; x++) {
                for (int y = -8; y <= 16; y++) {
                    for (int z = -4; z <= 0; z++) {
                        space.setBlock(wall.offset(x, y, z), Blocks.STONE.defaultBlockState(), 3);
                    }
                }
            }
            player.setPos(wall.getX() + 0.5, wall.getY() + 1.0, wall.getZ() - 2.5);
            player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_TRACKER).record(player.position(), 1);
            var deep = player.position();
            int ticks = 0;
            while (ticks < 80 && player.position().distanceTo(start) > 1.0) {
                player.setPos(deep);
                player.tickCount++;
                player.doTick();
                ticks++;
            }
            helper.assertTrue(player.position().distanceTo(start) <= 1.0, "after " + ticks + " ticks in a wall the body is still at " + player.position());
            helper.assertTrue(ticks >= 30, "it went back after only " + ticks + " ticks");
            BlockPos.betweenClosed(wall.offset(-8, -8, -4), wall.offset(8, 16, 0)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A body moved in one step is pointing at its view, not swinging round from where it was. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTeleportedBigBodyPointsAtItsView(GameTestHelper helper) {
        BlockPos origin = new BlockPos(94_600, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN));
            player.setYRot(0f);
            player.setXRot(0f);
            com.voidreclaimer.body.BodyTurning.turn(player);
            player.setYRot(120f);
            player.setPos(player.position().add(0.0, 0.0, 200.0));
            player.tickCount++;
            com.voidreclaimer.body.BodyTurning.turn(player);
            float yaw = com.voidreclaimer.body.BodyTurning.of(player).yaw();
            helper.assertTrue(yaw == 120f, "the body still swings from its old heading: " + yaw);
            player.setYRot(0f);
            player.setPos(player.position().add(0.0, 0.0, 2.0));
            player.tickCount++;
            com.voidreclaimer.body.BodyTurning.turn(player);
            float flying = com.voidreclaimer.body.BodyTurning.of(player).yaw();
            helper.assertTrue(flying > 100f, "flying on is not a teleport, yet the heading went to " + flying);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A Titan's nose stops at a wall its vanilla box is nowhere near; the same flight is free for a Drone, and past a section that has gone. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBigBodyStopsAtAWallItsVanillaBoxWouldMiss(GameTestHelper helper) {
        BlockPos origin = new BlockPos(94_400, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN));
            // Yaw 0 looks along +Z, and a Titan's saucer reaches about 30 blocks that way.
            player.setYRot(0f);
            player.setXRot(0f);
            BlockPos wall = origin.offset(0, 13, 31);
            for (int x = -3; x <= 3; x++) {
                for (int y = -3; y <= 3; y++) {
                    space.setBlock(wall.offset(x, y, 0), Blocks.STONE.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                }
            }
            net.minecraft.world.phys.Vec3 ahead = new net.minecraft.world.phys.Vec3(0.0, 0.0, 2.0);
            double allowed = com.voidreclaimer.body.BoxCollision.resolve(player, ahead).z;
            helper.assertTrue(allowed >= 0.0 && allowed < 2.0, "the Titan's saucer moved " + allowed + " of 2 into a wall in front of it");
            var sideways = new net.minecraft.world.phys.Vec3(2.0, 0.0, 0.0);
            helper.assertTrue(com.voidreclaimer.body.BoxCollision.resolve(player, sideways) == sideways, "a wall ahead stopped a move along it");
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE));
            helper.assertTrue(com.voidreclaimer.body.BoxCollision.resolve(player, ahead) == ahead, "a Drone has no boxes, so nothing should change for it");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** The overlay reads the same boxes collision will, so a stone in the saucer has to show. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theBoxOverlayShowsABigBodyAndWhatItTouches(GameTestHelper helper) {
        BlockPos origin = new BlockPos(93_800, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN));
            space.getChunkSource().move(player);
            var shapes = new com.voidreclaimer.debug.DebugShapes();
            var facts = new java.util.ArrayList<String>();
            com.voidreclaimer.debug.BoxOverlay.add(space, player.position(), 8.0, shapes, facts);
            helper.assertTrue(facts.stream().anyMatch(fact -> fact.contains("19 boxes, 0 in a block")), "free: " + facts);
            helper.assertTrue(shapes.lines().stream().anyMatch(line -> line.colour() == com.voidreclaimer.debug.BoxOverlay.FREE), "no green box drawn");
            var ahead = com.voidreclaimer.body.BodyBoxes.place(com.voidreclaimer.body.Bodies.view(player).chassis(), socket -> true, player.position(), player.getYRot(), player.getXRot(), 1.0).get(0).middle();
            BlockPos stone = BlockPos.containing(ahead.x(), ahead.y(), ahead.z());
            space.setBlock(stone, Blocks.STONE.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            var touching = new java.util.ArrayList<String>();
            var red = new com.voidreclaimer.debug.DebugShapes();
            com.voidreclaimer.debug.BoxOverlay.add(space, player.position(), 8.0, red, touching);
            space.setBlock(stone, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            // The heading line (p1116-debug-batch): on its view while nothing is heard; then a turn its client said it lags by, 5 ticks ago.
            float yaw = player.getYRot();
            float pitch = player.getXRot();
            String onView = String.format(java.util.Locale.ROOT, "  heading: yaw %.1f, pitch %.1f, roll 0.0, on its view, nothing heard", yaw, pitch);
            player.setData(com.voidreclaimer.registry.ModAttachments.BODY_HEARD,
                    new com.voidreclaimer.body.BodyTurning.Heard(true, yaw + 30f, pitch, 0f, space.getServer().getTickCount() - 5));
            var lagging = new java.util.ArrayList<String>();
            com.voidreclaimer.debug.BoxOverlay.add(space, player.position(), 8.0, new com.voidreclaimer.debug.DebugShapes(), lagging);
            com.voidreclaimer.debug.BoxOverlay.clientSees(space, player.getUUID(), new com.voidreclaimer.body.BodyHeading(yaw + 40f, pitch, 0f), true, lagging);
            TestPlayers.remove(player);
            helper.assertTrue(touching.stream().anyMatch(fact -> fact.contains("in a block") && !fact.contains(" 0 in a block")), "a stone in the body was not seen: " + touching);
            helper.assertTrue(red.lines().stream().anyMatch(line -> line.colour() == com.voidreclaimer.debug.BoxOverlay.TOUCHING), "no red box drawn");
            helper.assertTrue(facts.contains(onView), "no heading line on its view (" + onView + "): " + facts);
            helper.assertTrue(lagging.stream().anyMatch(fact -> fact.startsWith(String.format(java.util.Locale.ROOT, "  heading: yaw %.1f,", yaw + 30f))
                    && fact.endsWith("behind its view by 30.0°, heard 5 ticks ago")), "no heading line for a heard lag: " + lagging);
            helper.assertTrue(lagging.stream().anyMatch(fact -> fact.startsWith("Client sees ") && fact.endsWith("its own turn, 10.0° from the server's heading")),
                    "no client line 10 degrees off: " + lagging);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFlightThroughTheSpeedwayIsTimed(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.SPEEDWAY);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            TestScenes.build(space, TestScenes.Scene.SPEEDWAY, null);
            TestScenes.build(space, TestScenes.Scene.SPEEDWAY, null);
            GateTimer.Gate first = TestScenes.speedwayGates(origin).get(0);
            BlockPos centre = BlockPos.containing(first.x(), first.y(), first.z());
            helper.assertTrue(space.getBlockState(centre.offset(1, TestScenes.GATE_HALF + 1, 0)).is(Blocks.LIME_CONCRETE), "no green frame on the first gate");
            helper.assertTrue(space.getBlockState(centre).isAir(), "the first gate has no hole");
            var player = TestPlayers.survivalInDeepSpace(helper, first.x(), first.y(), first.z() - 1);
            player.doTick();
            player.setPos(first.x(), first.y(), first.z() + 1);
            player.doTick();
            helper.assertTrue(Speedway.run(player) != null && Speedway.run(player).running(), "flying through the first gate did not start the clock");
            Speedway.close();
            helper.assertTrue(Speedway.run(player) == null, "closing the course left a run behind");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theArenaIsAFloorWithWallsAndLampsAtEveryEighthBlock(GameTestHelper helper) {
        // A small one: a full arena is 64 chunks of 254 sections each, which the test server need not hold.
        BlockPos origin = new BlockPos(93_500, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 4, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            TestScenes.arena(space, origin, 8, 6);
            helper.assertTrue(space.getBlockState(origin).is(Blocks.SEA_LANTERN), "no lamp at the centre");
            helper.assertTrue(space.getBlockState(origin.offset(1, 0, 1)).is(Blocks.WHITE_CONCRETE), "the floor is not pale");
            helper.assertTrue(space.getBlockState(origin.offset(1, 3, 8)).is(Blocks.WHITE_CONCRETE), "no back wall");
            helper.assertTrue(space.getBlockState(origin.offset(-8, 3, 1)).is(Blocks.WHITE_CONCRETE), "no side wall");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theLaunchSceneIsAssembledAndLoadedEvenBuiltTwice(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.LAUNCH);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            TestScenes.build(space, TestScenes.Scene.LAUNCH, null);
            TestScenes.build(space, TestScenes.Scene.LAUNCH, null);
            helper.assertTrue(space.getBlockEntity(origin) instanceof LaunchControllerBlockEntity controller && controller.assembled(),
                    "the complex is not assembled");
            // Left assembled it goes on firing into the sphere every test shares, and each satellite stretches every seat's reach.
            LaunchComplex.disassemble((LaunchControllerBlockEntity) space.getBlockEntity(origin));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theDroneSceneHasOneFerryAndOneMinerEvenBuiltTwice(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.DRONES);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            TestScenes.build(space, TestScenes.Scene.DRONES, null);
            TestScenes.build(space, TestScenes.Scene.DRONES, null);
            var drones = space.getEntitiesOfClass(HelperDrone.class, new AABB(origin).inflate(32));
            helper.assertTrue(drones.size() == 2, "drones: " + drones.size());
            helper.assertTrue(drones.stream().filter(d -> d.links().mining()).count() == 1, "no single miner");
            drones.forEach(HelperDrone::discard);
            helper.succeed();
        });
    }

    /**
     * n1119o-scene-pileup: building the frames scene again takes its pigs wherever they are, not only within the scene's reach of the cube:
     * a pig tagged for it 560,000 blocks off goes, and one that is not tagged stays. Its own batch, since taking the scene down takes the
     * ships of a scene another test is building.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "scene_pileup")
    public static void aRebuiltFramesSceneTakesAPigThatDriftedFarFromIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos far = new BlockPos(560_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, space, far, 2, () -> {
            var drifted = net.minecraft.world.entity.EntityType.PIG.create(space);
            drifted.moveTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5, 0f, 0f);
            drifted.addTag(com.voidreclaimer.debug.FrameScenes.TAG);
            space.addFreshEntity(drifted);
            var bystander = net.minecraft.world.entity.EntityType.PIG.create(space);
            bystander.moveTo(far.getX() + 2.5, far.getY(), far.getZ() + 0.5, 0f, 0f);
            space.addFreshEntity(bystander);
            com.voidreclaimer.debug.FrameScenes.remove(space, TestScenes.origin(TestScenes.Scene.FRAMES));
            helper.assertTrue(drifted.isRemoved(), "a pig of the scene, far from it, stayed when the scene was rebuilt");
            helper.assertTrue(!bystander.isRemoved(), "a pig of no scene was taken with them");
            bystander.discard();
            helper.succeed();
        });
    }

    /** The frames scene builds a cube station and two decks, and with holding on every pig on them is held in a ship's frame and stands. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "scene_frames")
    public static void theFramesSceneHoldsItsPigs(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.FRAMES);
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        // The cube and each deck in chunks that tick entities: a pig in a chunk that doesn't never ticks, so nothing would hold it.
        TestAreas.inEntityTickingArea(helper, space, origin, 2, () -> TestAreas.inEntityTickingArea(helper, space, origin.offset(com.voidreclaimer.debug.FrameScenes.DECK_AT, 0, 0), 2,
                () -> TestAreas.inEntityTickingArea(helper, space, origin.offset(com.voidreclaimer.debug.FrameScenes.SPINNER_AT, 0, 0), 2, () -> {
            TestScenes.build(space, TestScenes.Scene.FRAMES, null);
            helper.runAfterDelay(100, () -> {
                var pigs = space.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(origin).inflate(com.voidreclaimer.debug.FrameScenes.REACH),
                        e -> e.getTags().contains(com.voidreclaimer.debug.FrameScenes.TAG));
                long held = pigs.stream().filter(pig -> com.voidreclaimer.space.hold.Holds.of(pig) != null && com.voidreclaimer.space.hold.Holds.of(pig).grounded).count();
                helper.assertTrue(com.voidreclaimer.debug.FrameScenes.ships(space).size() == 3, "the scene built " + com.voidreclaimer.debug.FrameScenes.ships(space).size() + " ships, not 3");
                String each = pigs.stream().map(pig -> {
                    var hold = com.voidreclaimer.space.hold.Holds.of(pig);
                    return String.format(java.util.Locale.ROOT, "(%.1f %.1f %.1f) ticks %d, Sable %s, pull %s: %s", pig.getX() - origin.getX(), pig.getY() - origin.getY(), pig.getZ() - origin.getZ(),
                            pig.tickCount, dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(pig) != null, com.voidreclaimer.space.ZeroGravity.pullOn(pig),
                            hold == null ? "not held" : "up " + hold.up + (hold.grounded ? " standing" : " in the air") + " pull " + hold.pull);
                }).toList().toString();
                helper.assertTrue(pigs.size() == 6 && held == 6, held + " of " + pigs.size() + " pigs are held and standing: " + each);
                helper.assertTrue(pigs.stream().allMatch(pig -> ((net.minecraft.world.entity.LivingEntity) pig).getHealth() == ((net.minecraft.world.entity.LivingEntity) pig).getMaxHealth()),
                        "a pig was hurt, as one standing on the ceiling would suffocate in vanilla's box: " + each);
                // The fields stay on: each generator's buffer is kept full by the endless source behind it, where a full buffer alone runs
                // down in a minute or two and the scene's fields would go dark.
                java.util.List<String> buffers = new java.util.ArrayList<>();
                java.util.List<Integer> radii = new java.util.ArrayList<>();
                for (var ship : com.voidreclaimer.debug.FrameScenes.ships(space)) {
                    for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                        if (space.getBlockEntity(at) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity generator) {
                            radii.add(generator.radius());
                            buffers.add((generator.energy().getEnergyStored() + generator.energyPerTick()) + "/" + generator.energyCapacity());
                        }
                    }
                }
                // Within a tick's spend of full (its own spend is added back above; a deck's field of 24 spends more than 50 a tick):
                // 100 ticks on a full buffer alone would spend 660 FE or more.
                helper.assertTrue(buffers.size() == 8 && buffers.stream().allMatch(b -> Integer.parseInt(b.split("/")[1]) - Integer.parseInt(b.split("/")[0]) <= 50),
                        "the scene's generators are not kept full: " + buffers);
                // Each deck's one field is wide enough for a Shuttle to fit in whole, and so to park on the deck.
                helper.assertTrue(radii.stream().filter(r -> r == 24).count() == 2, "the two decks' fields don't reach 24 blocks: " + radii);
                com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                takeDownFrames(helper, space, origin);
                helper.succeed();
            });
        })));
    }

    /**
     * The frames scene's box variant (n1119o-scene-box-field): the 45° deck's generator makes a box field in the deck's middle, the two
     * pigs in the box are pulled flat onto the turned deck and stand there held, and the third, on the deck's rim past the box's side,
     * is outside the field and feels nothing: the box's side on a turned ship, which only a {@code /fill} trick showed before.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "scene_frames_box")
    public static void theFramesSceneCanMakeABoxFieldOnItsTurnedDeck(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.FRAMES);
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, origin, 2, () -> TestAreas.inEntityTickingArea(helper, space, origin.offset(com.voidreclaimer.debug.FrameScenes.DECK_AT, 0, 0), 2,
                () -> TestAreas.inEntityTickingArea(helper, space, origin.offset(com.voidreclaimer.debug.FrameScenes.SPINNER_AT, 0, 0), 2, () -> {
            com.voidreclaimer.debug.FrameScenes.build(space, origin, true);
            helper.runAfterDelay(100, () -> {
                BlockPos deckAt = origin.offset(com.voidreclaimer.debug.FrameScenes.DECK_AT, 0, 0);
                var pigs = space.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(deckAt).inflate(12),
                        e -> e.getTags().contains(com.voidreclaimer.debug.FrameScenes.TAG));
                var rim = pigs.stream().filter(pig -> pig.getTags().contains(com.voidreclaimer.debug.FrameScenes.RIM_TAG)).toList();
                var inside = pigs.stream().filter(pig -> !pig.getTags().contains(com.voidreclaimer.debug.FrameScenes.RIM_TAG)).toList();
                String each = pigs.stream().map(pig -> {
                    var hold = com.voidreclaimer.space.hold.Holds.of(pig);
                    return String.format(java.util.Locale.ROOT, "%s (%.1f %.1f %.1f) pull %s, %s", pig.getTags().contains(com.voidreclaimer.debug.FrameScenes.RIM_TAG) ? "rim" : "in",
                            pig.getX() - deckAt.getX(), pig.getY() - deckAt.getY(), pig.getZ() - deckAt.getZ(), com.voidreclaimer.space.ZeroGravity.pullOn(pig),
                            hold == null ? "not held" : (hold.grounded ? "standing" : "in the air"));
                }).toList().toString();
                helper.assertTrue(com.voidreclaimer.debug.FrameScenes.ships(space).size() == 3, "the scene built " + com.voidreclaimer.debug.FrameScenes.ships(space).size() + " ships, not 3");
                java.util.List<com.voidreclaimer.station.GravityGeneratorBlockEntity> boxes = new java.util.ArrayList<>();
                for (var ship : com.voidreclaimer.debug.FrameScenes.ships(space)) {
                    for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                        if (space.getBlockEntity(at) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity generator && generator.isBox()) {
                            boxes.add(generator);
                        }
                    }
                }
                helper.assertTrue(boxes.size() == 1 && boxes.get(0).width() == com.voidreclaimer.debug.FrameScenes.BOX_ACROSS && boxes.get(0).height() == com.voidreclaimer.debug.FrameScenes.BOX_HEIGHT
                        && boxes.get(0).depth() == com.voidreclaimer.debug.FrameScenes.BOX_ALONG, "the scene's one box field is not the box it says: " + boxes.size() + " boxes");
                helper.assertTrue(pigs.size() == 3 && rim.size() == 1 && inside.size() == 2, "the 45° deck has " + pigs.size() + " pigs, " + rim.size() + " on its rim: " + each);
                helper.assertTrue(inside.stream().allMatch(pig -> com.voidreclaimer.space.ZeroGravity.pullOn(pig).lengthSqr() > 0.0 && com.voidreclaimer.space.hold.Holds.of(pig) != null
                        && com.voidreclaimer.space.hold.Holds.of(pig).grounded), "a pig in the box is not pulled onto the deck and standing: " + each);
                helper.assertTrue(com.voidreclaimer.space.ZeroGravity.pullOn(rim.get(0)).lengthSqr() == 0.0, "the rim pig is pulled though it stands outside the box: " + each);
                com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                takeDownFrames(helper, space, origin);
                helper.succeed();
            });
        })));
    }

    /**
     * Takes the frames scene down at the end of a test (its three ships, its pigs and its blocks) and checks that its ships and pigs
     * went. Left standing, the three ships stayed loaded for the rest of the run, in the forced chunks round the scene, after both frames
     * batches.
     */
    private static void takeDownFrames(GameTestHelper helper, ServerLevel space, BlockPos origin) {
        FrameScenes.remove(space, origin);
        var ships = FrameScenes.ships(space);
        helper.assertTrue(ships.isEmpty(), "the frames scene left " + ships.size() + " ships: " + ships.stream().map(ship -> String.valueOf(ship.getName())).toList());
        long pigs = java.util.stream.StreamSupport.stream(space.getAllEntities().spliterator(), false).filter(e -> !e.isRemoved() && e.getTags().contains(FrameScenes.TAG)).count();
        helper.assertTrue(pigs == 0, "the frames scene left " + pigs + " pigs");
    }

    /** Takes the frames scene down and puts holding back after the frames batch, which runs after a failure too. */
    @AfterBatch(batch = "scene_frames")
    public static void afterFrames(ServerLevel level) {
        afterAFramesBatch(level);
    }

    /** Takes the frames scene down and puts holding back after the box batch, which runs after a failure too. */
    @AfterBatch(batch = "scene_frames_box")
    public static void afterFramesBox(ServerLevel level) {
        afterAFramesBatch(level);
    }

    private static void afterAFramesBatch(ServerLevel level) {
        com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
        ServerLevel space = level.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        if (space != null) {
            FrameScenes.remove(space, TestScenes.origin(TestScenes.Scene.FRAMES));
        }
    }

    /**
     * The boots scene builds its deck, its wall and its ring, twice over still three; the deck has its stone strip, Viewport and iron
     * where the scene says; the ring keeps its spin, and with holding on its pig drifts out to the rim and is held there by the spin.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "scene_boots")
    public static void theBootsSceneSpinsItsRing(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.BOOTS);
        BlockPos ringAt = origin.offset(com.voidreclaimer.debug.BootsScene.RING_OFFSET, 0, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, origin, 2, () -> TestAreas.inEntityTickingArea(helper, space,
                origin.offset(com.voidreclaimer.debug.BootsScene.WALL_OFFSET, 0, 0), 2, () -> TestAreas.inEntityTickingArea(helper, space, ringAt, 2, () -> {
            TestScenes.build(space, TestScenes.Scene.BOOTS, null);
            TestScenes.build(space, TestScenes.Scene.BOOTS, null);
            helper.runAfterDelay(300, () -> {
                var ships = com.voidreclaimer.debug.BootsScene.ships(space);
                var ring = ships.stream().filter(ship -> ship.getName().endsWith("ring")).findFirst().orElse(null);
                var deck = ships.stream().filter(ship -> ship.getName().endsWith("deck")).findFirst().orElse(null);
                double spin = ring == null ? 0.0 : dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ring).getAngularVelocity(new org.joml.Vector3d()).length();
                var pigs = space.getEntities((net.minecraft.world.entity.Entity) null, new AABB(ringAt).inflate(40),
                        e -> e.getTags().contains(com.voidreclaimer.debug.BootsScene.TAG));
                var hold = pigs.size() == 1 ? com.voidreclaimer.space.hold.Holds.of(pigs.get(0)) : null;
                String pigFacts = pigs.size() + " pigs; " + (hold == null ? "not held" : "spin " + hold.spin + ", standing " + hold.grounded + ", up " + hold.up + ", feet " + hold.feet)
                        + (pigs.isEmpty() ? "" : ", at " + pigs.get(0).position().subtract(net.minecraft.world.phys.Vec3.atCenterOf(ringAt)));
                long magnetic = 0;
                long stone = 0;
                boolean viewport = false;
                if (deck != null) {
                    // The deck's blocks as the ship has them, found from where its middle was built.
                    net.minecraft.world.phys.Vec3 middle = deck.logicalPose().transformPositionInverse(net.minecraft.world.phys.Vec3.atCenterOf(origin));
                    for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(middle.add(-4, 0, -4)), BlockPos.containing(middle.add(4, 0, 4)))) {
                        var state = space.getBlockState(at);
                        magnetic += state.is(com.voidreclaimer.registry.ModTags.MAGNETIC) ? 1 : 0;
                        stone += state.is(net.minecraft.world.level.block.Blocks.SMOOTH_STONE) ? 1 : 0;
                        viewport |= state.is(com.voidreclaimer.registry.ModBlocks.VIEWPORT.get());
                    }
                }
                String deckFacts = magnetic + " magnetic, " + stone + " stone, viewport " + viewport;
                com.voidreclaimer.Config.HOLD_BODIES.set(com.voidreclaimer.Config.HOLD_BODIES.getDefault());
                pigs.forEach(pig -> {
                    com.voidreclaimer.space.hold.Holds.release(pig);
                    pig.discard();
                });
                var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space);
                ships.forEach(ship -> container.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED));
                helper.assertTrue(ships.size() == 3, "the scene built twice has " + ships.size() + " ships, not 3");
                helper.assertTrue(stone == 9 && viewport && magnetic >= 71, "the deck is not hull with a stone strip and a Viewport: " + deckFacts);
                helper.assertTrue(Math.abs(spin - com.voidreclaimer.debug.BootsScene.RING_SPIN) < 0.1, "the ring turns at " + spin + " rad/s");
                helper.assertTrue(hold != null && hold.spin && hold.grounded && ring != null && hold.ship.equals(ring.getUniqueId()),
                        "the ring's spin does not stand its pig on the rim: " + pigFacts);
                helper.succeed();
            });
        })));
    }

    /**
     * The ship-against-rock scene (n1128f-scene-ship-against-rock), built twice over still one ship: its deck rests against the rock's
     * east face, top level with the rock's, and stays there; the pig on the deck stands on it held in the world's frame by the rock's
     * field, the path a body walking off the rock takes. Taken down, it leaves no ship and no pig.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "scene_ship_rock")
    public static void theShipRockSceneRestsItsDeckAgainstTheRockUnderTheRocksField(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.SHIP_ROCK);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, origin, 2, () -> {
            TestScenes.build(space, TestScenes.Scene.SHIP_ROCK, null);
            TestScenes.build(space, TestScenes.Scene.SHIP_ROCK, null);
            var built = com.voidreclaimer.debug.ShipRockScene.ships(space);
            // Where the deck's west middle block went in its plot, read in the tick it was built, where it still stands as built.
            net.minecraft.world.phys.Vec3 builtAt = net.minecraft.world.phys.Vec3.atCenterOf(origin);
            net.minecraft.world.phys.Vec3 plot = built.size() == 1 ? built.get(0).logicalPose().transformPositionInverse(builtAt) : null;
            helper.runAfterDelay(60, () -> {
                var ships = com.voidreclaimer.debug.ShipRockScene.ships(space);
                var deck = ships.size() == 1 ? ships.get(0) : null;
                net.minecraft.world.phys.Vec3 now = deck == null || plot == null ? null : deck.logicalPose().transformPosition(plot);
                double off = now == null ? Double.NaN : now.distanceTo(builtAt);
                double speed = deck == null ? Double.NaN : com.voidreclaimer.gametest.HeldDecks.speedOf(deck).length();
                boolean rock = space.getBlockState(origin.west()).is(com.voidreclaimer.registry.ModBlocks.ASTEROID_SILICATE.get());
                var pigs = space.getEntities((net.minecraft.world.entity.Entity) null, new AABB(origin).inflate(40),
                        e -> e.getTags().contains(com.voidreclaimer.debug.ShipRockScene.TAG));
                var onDeck = pigs.stream().filter(pig -> pig.getX() > origin.getX() + 0.5).findFirst().orElse(null);
                var hold = onDeck == null ? null : com.voidreclaimer.space.hold.Holds.of(onDeck);
                double above = onDeck == null ? Double.NaN : onDeck.getY() - (origin.getY() + 1);
                String facts = String.format(java.util.Locale.ROOT, "%d ships, deck's west middle %s (built %s, %.3f off), speed %.3f, rock beside %s, %d pigs, deck pig %s, %s, %.3f over the deck",
                        ships.size(), now, builtAt, off, speed, rock, pigs.size(), onDeck == null ? "none" : onDeck.position(),
                        hold == null ? "not held" : "held, world " + com.voidreclaimer.space.hold.Holds.isWorld(hold.ship) + ", standing " + hold.grounded, above);
                com.voidreclaimer.debug.ShipRockScene.remove(space, origin);
                long left = pigs.stream().filter(pig -> !pig.isRemoved()).count();
                int shipsLeft = com.voidreclaimer.debug.ShipRockScene.ships(space).size();
                helper.assertTrue(ships.size() == 1, "the scene built twice is not one ship: " + facts);
                helper.assertTrue(off < 0.05 && speed < 0.02, "the deck did not stay against the rock where it was built: " + facts);
                helper.assertTrue(rock, "the rock is not against the deck's west face: " + facts);
                helper.assertTrue(pigs.size() == 2 && hold != null && com.voidreclaimer.space.hold.Holds.isWorld(hold.ship) && hold.grounded
                        && Math.abs(above) < 0.1, "the pig on the deck does not stand on it held in the world's frame: " + facts);
                helper.assertTrue(shipsLeft == 0 && left == 0, "taken down, the scene left " + shipsLeft + " ships and " + left + " pigs");
                helper.succeed();
            });
        });
    }

    /**
     * The portal scenes (known issue L227): built twice, {@code portal_loose} has one ship, named for the far side to leave loose, at its
     * place north of a lit portal, still while there is time to be held to its deck and then drifting south into it at the scene's speed;
     * {@code portal} built after it takes that ship away and leaves one that crosses whole. Both ships are taken away long before they reach
     * the portal, and both portals are taken down at the end, their panes off the level's list.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "scene_portal")
    public static void thePortalScenesDriftAShipAtALitPortal(GameTestHelper helper) {
        BlockPos loose = TestScenes.origin(TestScenes.Scene.PORTAL_LOOSE);
        BlockPos whole = TestScenes.origin(TestScenes.Scene.PORTAL);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, loose, 2, () -> TestAreas.inEntityTickingArea(helper, space, whole, 2, () -> {
            TestScenes.build(space, TestScenes.Scene.PORTAL_LOOSE, null);
            // Built again as the command does: the old ship goes, and the new one is built once the settle is over.
            helper.runAfterDelay(5, () -> {
                TestScenes.removeOldShips(space, TestScenes.Scene.PORTAL_LOOSE, loose);
                helper.runAfterDelay(TestScenes.SETTLE_TICKS, () -> rebuiltPortal(helper, space, loose));
            });
        }));
    }

    private static void rebuiltPortal(GameTestHelper helper, ServerLevel space, BlockPos loose) {
        TestScenes.build(space, TestScenes.Scene.PORTAL_LOOSE, null);
        helper.runAfterDelay(20, () -> {
            var still = com.voidreclaimer.debug.PortalScene.ships(space);
            double waiting = still.size() == 1 ? dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(still.get(0)).getLinearVelocity(new org.joml.Vector3d()).length() : -1;
            helper.runAfterDelay(com.voidreclaimer.debug.PortalScene.START_TICKS, () -> portalDrifts(helper, space, loose, waiting));
        });
    }

    /** Takes down a portal scene's portal, {@code origin} its lower west inside corner: each pane goes, and off the level's list with it. */
    private static void unlight(ServerLevel space, BlockPos origin) {
        com.voidreclaimer.earth.AtmosphericPortals.rectAround(space, origin).ifPresent(rect -> rect.forEach(pane -> space.setBlock(pane,
                Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL)));
    }

    /** Whether {@code pane} is in the opening of the portal scene's portal whose lower west inside corner is {@code origin}. */
    private static boolean inScenePortal(BlockPos origin, BlockPos pane) {
        return pane.getZ() == origin.getZ() && pane.getX() >= origin.getX() && pane.getX() < origin.getX() + com.voidreclaimer.debug.PortalScene.WIDTH
                && pane.getY() >= origin.getY() && pane.getY() < origin.getY() + com.voidreclaimer.debug.PortalScene.HEIGHT;
    }

    private static void portalDrifts(GameTestHelper helper, ServerLevel space, BlockPos loose, double waiting) {
        var ships = com.voidreclaimer.debug.PortalScene.ships(space);
        var ship = ships.size() == 1 ? ships.get(0) : null;
        org.joml.Vector3d velocity = ship == null ? new org.joml.Vector3d()
                : dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new org.joml.Vector3d());
        net.minecraft.world.phys.Vec3 at = ship == null ? net.minecraft.world.phys.Vec3.ZERO
                : new net.minecraft.world.phys.Vec3(ship.logicalPose().position().x(), ship.logicalPose().position().y(), ship.logicalPose().position().z());
        net.minecraft.world.phys.Vec3 start = net.minecraft.world.phys.Vec3.atCenterOf(com.voidreclaimer.debug.PortalScene.deckMiddle(loose));
        boolean lit = com.voidreclaimer.earth.AtmosphericPortals.rectAround(space, loose.offset(com.voidreclaimer.debug.PortalScene.WIDTH / 2, 1, 0))
                .filter(rect -> rect.width() == com.voidreclaimer.debug.PortalScene.WIDTH && rect.height() == com.voidreclaimer.debug.PortalScene.HEIGHT).isPresent();
        boolean marked = ship != null && com.voidreclaimer.earth.ShipPortalTravel.UNASSEMBLED_FOR_TESTS.contains(ship.getName());
        String looseFacts = ships.size() + " ships, " + (ship == null ? "none" : ship.getName() + " at " + at + " from " + start + ", moving " + velocity) + ", lit " + lit + ", marked " + marked;
        TestScenes.build(space, TestScenes.Scene.PORTAL, null);
        var after = com.voidreclaimer.debug.PortalScene.ships(space);
        String wholeName = after.size() == 1 ? after.get(0).getName() : after.size() + " ships";
        boolean wholeMarked = after.size() == 1 && com.voidreclaimer.earth.ShipPortalTravel.UNASSEMBLED_FOR_TESTS.contains(after.get(0).getName());
        var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space);
        com.voidreclaimer.debug.PortalScene.ships(space).forEach(s -> container.removeSubLevel(s, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED));
        com.voidreclaimer.earth.ShipPortalTravel.UNASSEMBLED_FOR_TESTS.remove(com.voidreclaimer.debug.PortalScene.LOOSE_NAME);
        // The two lit portals go too, so their 144 panes leave the level's list: left lit, they were looked at for ships on every later
        // tick of the run, which made every batch after this one slower (the 11-29 verify slowdown, docs/progress/portal-scan.md).
        BlockPos whole = TestScenes.origin(TestScenes.Scene.PORTAL);
        unlight(space, loose);
        unlight(space, whole);
        long leftListed = space.getData(com.voidreclaimer.registry.ModAttachments.PORTAL_PANES).panes().stream()
                .filter(pane -> inScenePortal(loose, pane) || inScenePortal(whole, pane)).count();
        helper.assertTrue(leftListed == 0, "the portal scenes left " + leftListed + " of their panes on the level's list");
        helper.assertTrue(ship != null && com.voidreclaimer.debug.PortalScene.LOOSE_NAME.equals(ship.getName()), "the loose scene built twice: " + looseFacts);
        helper.assertTrue(lit, "the loose scene's portal is not lit: " + looseFacts);
        helper.assertTrue(marked, "the loose scene's ship is not left loose on the far side: " + looseFacts);
        helper.assertTrue(waiting == 0.0, "the loose scene's ship does not wait at its start to be boarded: " + waiting + " b/s a second after it was built");
        helper.assertTrue(Math.abs(velocity.z - com.voidreclaimer.debug.PortalScene.SPEED) < 0.05 && Math.abs(velocity.x) < 0.05 && Math.abs(velocity.y) < 0.05,
                "the loose scene's ship does not drift south into the portal: " + looseFacts);
        helper.assertTrue(Math.abs(at.x - start.x) < 1.5 && at.z > start.z - 0.5 && at.z < start.z + 3, "the loose scene's ship is not where it starts: " + looseFacts);
        helper.assertTrue(com.voidreclaimer.debug.PortalScene.WHOLE_NAME.equals(wholeName) && !wholeMarked,
                "the whole scene built after it should leave one ship that crosses whole, not " + wholeName + " (marked " + wholeMarked + ")");
        helper.succeed();
    }

    /**
     * The portal flyer scene (idea n1202c-scene-portal-flyer, known issue flyer-roll-crossing): its ship is pitched 20° bow down north of a
     * lit portal, in line with it; the player over the stern corner of the deck, a hand's breadth above it along the deck's up, is a Mech-class
     * body on thrusters with the dampener off, its flight roll 30° and the server hearing that roll; as the ship starts to drift the flyer
     * is given its speed. The ship and the portal go at the end.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "scene_portal_flyer")
    public static void thePortalFlyerSceneRollsAMechOverATiltedDeck(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.PORTAL_FLYER);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, origin, 2, () -> {
            var player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY() + 4, origin.getZ() - 20.5);
            TestScenes.View view = TestScenes.build(space, TestScenes.Scene.PORTAL_FLYER, player.getUUID());
            // As the scene command does once it is built.
            player.teleportTo(space, view.at().x, view.at().y, view.at().z, view.yaw(), view.pitch());
            helper.runAfterDelay(5, () -> {
                String built = portalFlyerFacts(space, origin, player);
                helper.runAfterDelay(com.voidreclaimer.debug.PortalScene.START_TICKS, () -> {
                    double pushed = player.getDeltaMovement().z;
                    var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space);
                    com.voidreclaimer.debug.PortalFlyerScene.ships(space).forEach(s -> container.removeSubLevel(s, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED));
                    unlight(space, origin);
                    TestPlayers.remove(player);
                    helper.assertTrue(!built.contains("WRONG"), "the portal flyer scene: " + built);
                    helper.assertTrue(Math.abs(pushed - com.voidreclaimer.debug.PortalScene.SPEED / 20.0) < 0.005,
                            "the flyer was not given the ship's speed as it began to drift: " + pushed + " a tick; " + built);
                    helper.succeed();
                });
            });
        });
    }

    /** What the portal flyer scene built, each fact marked WRONG where it is not the scene's. */
    private static String portalFlyerFacts(ServerLevel space, BlockPos origin, ServerPlayer player) {
        StringBuilder facts = new StringBuilder();
        var ships = com.voidreclaimer.debug.PortalFlyerScene.ships(space);
        if (ships.size() != 1) {
            return "WRONG " + ships.size() + " ships";
        }
        var ship = ships.get(0);
        var pose = ship.logicalPose();
        net.minecraft.world.phys.Vec3 up = pose.transformNormal(new net.minecraft.world.phys.Vec3(0, 1, 0));
        net.minecraft.world.phys.Vec3 bow = pose.transformNormal(new net.minecraft.world.phys.Vec3(0, 0, 1));
        double tilt = Math.toDegrees(Math.acos(Math.min(1.0, up.y)));
        mark(facts, Math.abs(tilt - com.voidreclaimer.debug.PortalFlyerScene.TILT) < 1.0 && bow.y < 0 && Math.abs(bow.x) < 0.02,
                String.format(java.util.Locale.ROOT, "tilt %.2f°, bow %s", tilt, bow));
        boolean lit = com.voidreclaimer.earth.AtmosphericPortals.rectAround(space, origin.offset(com.voidreclaimer.debug.PortalScene.WIDTH / 2, 1, 0))
                .filter(rect -> rect.width() == com.voidreclaimer.debug.PortalScene.WIDTH && rect.height() == com.voidreclaimer.debug.PortalScene.HEIGHT).isPresent();
        var middle = pose.position();
        boolean ahead = middle.z() < origin.getZ() - 5 && Math.abs(middle.x() - (origin.getX() + com.voidreclaimer.debug.PortalScene.WIDTH / 2 + 0.5)) < 1.5;
        mark(facts, lit && ahead, "portal lit " + lit + ", ship at " + middle + " north of it " + ahead);
        // Over the deck: in the ship's own frame its feet are OVER_DECK above the deck's top and within the deck's corners.
        var box = ship.getPlot().getBoundingBox();
        net.minecraft.world.phys.Vec3 local = pose.transformPositionInverse(player.position());
        double over = box == null ? Double.NaN : local.y - (box.minY() + 1);
        boolean onDeck = box != null && Math.abs(over - 0.3) < 0.05 && local.x > box.minX() && local.x < box.maxX() + 1 && local.z > box.minZ() && local.z < box.maxZ() + 1;
        mark(facts, onDeck, String.format(java.util.Locale.ROOT, "feet %.2f over the deck in its frame, on it %b", over, onDeck));
        boolean mech = com.voidreclaimer.body.BuiltinBodies.MECH_SIZE.equals(com.voidreclaimer.body.Bodies.view(player).chassis().sizeClass());
        boolean flying = com.voidreclaimer.flight.ThrusterFlight.isActive(player);
        boolean dampener = player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_SETTINGS).dampener();
        mark(facts, mech && flying && !dampener, "Mech class " + mech + ", on thrusters " + flying + ", dampener " + dampener);
        float roll = player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_ROLL);
        float heard = com.voidreclaimer.body.BodyTurning.heardRoll(player);
        mark(facts, Math.abs(roll - com.voidreclaimer.debug.PortalFlyerScene.ROLL) < 0.5 && Math.abs(heard - com.voidreclaimer.debug.PortalFlyerScene.ROLL) < 0.5,
                "roll " + roll + ", heard " + heard);
        return facts.toString();
    }

    private static void mark(StringBuilder facts, boolean right, String fact) {
        facts.append(right ? "" : "WRONG ").append(fact).append("; ");
    }

    /**
     * With the mouse turning a big body itself (client config {@code camera.craftMouseTurn}, the {@code direct_turn} attachment), a
     * Titan whose view turns just under its rate each tick points where its view does, tick by tick; eased, as with the option off, it
     * trails that view by several degrees.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "craft_mouse_turn")
    public static void aBigBodyTheMouseTurnsKeepsToItsView(GameTestHelper helper) {
        var titan = TestPlayers.survivalInDeepSpace(helper, 330_400.5, 300, 0.5);
        com.voidreclaimer.body.Bodies.store(titan, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN));
        double rate = com.voidreclaimer.body.BodyTurning.degreesPerTick(titan);
        double[] worst = new double[2];
        for (int mode = 0; mode < 2; mode++) {
            titan.setData(com.voidreclaimer.registry.ModAttachments.DIRECT_TURN, mode == 0);
            titan.setData(com.voidreclaimer.registry.ModAttachments.BODY_TURN, com.voidreclaimer.body.BodyTurning.State.NONE);
            titan.setYRot(0f);
            titan.setXRot(0f);
            titan.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_ROLL, 0f);
            com.voidreclaimer.body.BodyTurning.turn(titan);
            for (int tick = 1; tick <= 40; tick++) {
                titan.tickCount++;
                titan.setYRot((float) (tick * rate * 0.9));
                com.voidreclaimer.body.BodyTurning.turn(titan);
                com.voidreclaimer.body.BodyHeading view = new com.voidreclaimer.body.BodyHeading(titan.getYRot(), 0f);
                worst[mode] = Math.max(worst[mode], com.voidreclaimer.body.BodyTurning.of(titan).degreesTo(view));
            }
        }
        String facts = String.format(java.util.Locale.ROOT, "rate %.3f degrees a tick; furthest behind its view: direct %.4f, eased %.4f", rate, worst[0], worst[1]);
        com.voidreclaimer.VoidReclaimer.LOGGER.info("CRAFT turn: {}", facts);
        TestPlayers.remove(titan);
        helper.assertTrue(Double.isFinite(rate) && worst[0] < 0.01, "a Titan the mouse turns fell behind its view: " + facts);
        helper.assertTrue(worst[1] > 3 * rate, "an eased Titan kept to its view, so the test shows nothing: " + facts);
        helper.succeed();
    }
    /**
     * A scene that takes its old ships away is built half a second after they go (idea t1122b-scene-rebuild-settle): the {@code scene frames}
     * command run where the scene stands takes the three decks of the first build away at once, and builds the new three
     * {@link TestScenes#SETTLE_TICKS} ticks later, not in the tick the old ones went (ships assembled then are pushed about by the removal).
     * Its own batch.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "scene_settle")
    public static void aSceneThatReplacesItsShipsBuildsTheNewOnesAfterTheOldGoAndSettle(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.FRAMES);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        forceChunks(space, origin, true);
        ServerPlayer player = TestPlayers.join(helper);
        waitFor(helper, 300, () -> SceneArrival.chunksLoaded(space, origin, SceneArrival.RADIUS), "the chunks round the frames scene never loaded", () -> {
            TestScenes.build(space, TestScenes.Scene.FRAMES, null);
            helper.assertTrue(FrameScenes.ships(space).size() == 3, "the first build has " + FrameScenes.ships(space).size() + " ships, not 3");
            java.util.Set<Object> first = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            first.addAll(FrameScenes.ships(space));
            long before = space.getGameTime();
            server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), "void_reclaimer scene frames");
            helper.assertTrue(FrameScenes.ships(space).isEmpty(), "the old ships were not taken away at once, or the new ones were built in the same tick: "
                    + FrameScenes.ships(space).stream().map(ship -> String.valueOf(ship.getName())).toList());
            helper.assertTrue(SceneArrival.waiting(player.getUUID()), "the scene is not waiting to be built");
            // The request is watched, not the level's ships: frames ships of an earlier test in the same run come back from storage a tick after
            // the old ones go, and the first run of this test in the whole suite took them for the new build.
            waitFor(helper, 100, () -> !SceneArrival.waiting(player.getUUID()), "the scene was not built again", () -> {
                long waited = space.getGameTime() - before;
                var ships = FrameScenes.ships(space);
                int count = ships.size();
                boolean oldBack = ships.stream().anyMatch(first::contains);
                FrameScenes.remove(space, origin);
                forceChunks(space, origin, false);
                TestPlayers.remove(player);
                helper.assertTrue(waited >= TestScenes.SETTLE_TICKS, "the new ships were built " + waited + " ticks after the old went, not " + TestScenes.SETTLE_TICKS + " or more");
                helper.assertTrue(count >= 3 && !oldBack, "the scene has " + count + " ships after the wait (not 3 or more), or one of the old is back: " + oldBack);
                helper.succeed();
            });
        });
    }

    /** Forces (or lets go) the chunks of the frames scene: its spinner stands {@link FrameScenes#SPINNER_AT} blocks east, and a ship built in chunks that are not loaded is unloaded the tick after. */
    private static void forceChunks(ServerLevel space, BlockPos origin, boolean force) {
        int east = (FrameScenes.SPINNER_AT + FrameScenes.DECK_FIELD) / 16 + 1;
        for (int dx = -SceneArrival.RADIUS; dx <= east; dx++) {
            for (int dz = -SceneArrival.RADIUS; dz <= SceneArrival.RADIUS; dz++) {
                space.setChunkForced((origin.getX() >> 4) + dx, (origin.getZ() >> 4) + dz, force);
            }
        }
    }

    private static void waitFor(GameTestHelper helper, int ticks, BooleanSupplier done, String failure, Runnable then) {
        if (done.getAsBoolean()) {
            then.run();
        } else if (ticks <= 0) {
            helper.fail(failure);
        } else {
            helper.runAfterDelay(1, () -> waitFor(helper, ticks - 1, done, failure, then));
        }
    }
}
