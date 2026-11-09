package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.DebugAttractor;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * The test black hole ({@code debug/DebugAttractor}), a step of the ship layer: a ship launched at a circular orbit's speed round it
 * stays on that circle. A level holds one attractor, so this one is far from every other test (360,000 and up, a new spot each run,
 * more than its reach apart), is cleared when the test ends, and runs in a batch of its own, as does the orbit scene's.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class DebugAttractorGameTests {
    private DebugAttractorGameTests() {}

    private static final double EDGE = 8;
    private static final int RADIUS = 60;
    private static final int TICKS = 200;

    // Each test that sets the level's one attractor runs in a batch of its own: batches run one after another.
    @GameTest(template = "empty", timeoutTicks = 320, batch = "attractor_orbit")
    public static void aShipLaunchedRoundTheTestBlackHoleKeepsItsOrbit(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos centre = new BlockPos(360_008 + (int) (System.currentTimeMillis() / 1000 % 32) * 400, 200, 3_008);
        BlockPos from = centre.offset(RADIUS, 0, 0);
        Vec3 middle = Vec3.atCenterOf(centre);
        int r = RADIUS + 8;
        List<long[]> forced = new ArrayList<>();
        for (int cx = (centre.getX() - r) >> 4; cx <= (centre.getX() + r) >> 4; cx++) {
            for (int cz = (centre.getZ() - r) >> 4; cz <= (centre.getZ() + r) >> 4; cz++) {
                space.setChunkForced(cx, cz, true);
                forced.add(new long[] {cx, cz});
            }
        }
        double drag = Config.SHIP_CLOUD_DRAG.get();
        List<Double> radii = new ArrayList<>();
        List<Double> angles = new ArrayList<>();
        ServerSubLevel[] ship = new ServerSubLevel[1];
        boolean[] measuring = new boolean[1];
        // At the test's top level, so it runs every tick: only the measurement; the pull is the ship layer's.
        helper.onEachTick(() -> {
            if (measuring[0] && ship[0] != null && !ship[0].isRemoved() && radii.size() < TICKS) {
                Vector3d at = ship[0].logicalPose().position();
                radii.add(Math.sqrt(Math.pow(at.x - middle.x, 2) + Math.pow(at.z - middle.z, 2)));
                angles.add(Math.atan2(at.z - middle.z, at.x - middle.x));
            }
        });
        Runnable tidy = () -> {
            DebugAttractor.set(space, null);
            Config.SHIP_CLOUD_DRAG.set(drag);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        helper.runAfterDelay(5, () -> {
            for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -3, -r), centre.offset(r, 3, r))) {
                if (!space.getBlockState(p).isAir()) {
                    space.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 2);
                }
            }
            AeronauticsGameTests.command(server, space, from, "fill " + (from.getX() - 1) + " " + from.getY() + " " + (from.getZ() - 1) + " "
                    + (from.getX() + 1) + " " + from.getY() + " " + (from.getZ() + 1) + " minecraft:iron_block");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, from, "sable assemble connected " + from.getX() + " " + from.getY() + " " + from.getZ());
                AeronauticsGameTests.nameShip(server, space, from);
                ship[0] = named(space, "vr_test_" + from.getX());
                if (ship[0] == null) {
                    tidy.run();
                    helper.fail("no ship was assembled");
                    return;
                }
                Config.SHIP_CLOUD_DRAG.set(0.0);
                DebugAttractor.Attractor attractor = new DebugAttractor.Attractor(middle, EDGE);
                DebugAttractor.set(space, attractor);
                // Through the launch, which waits for Sable to make the new ship's body.
                DebugAttractor.launch(ship[0], new Vec3(0, 0, OrbitMath.circularSpeed(attractor.strength(), RADIUS)));
                helper.runAfterDelay(10, () -> measuring[0] = true);
                helper.runAfterDelay(TICKS + 20, () -> {
                    tidy.run();
                    double low = radii.stream().mapToDouble(Double::doubleValue).min().orElse(0);
                    double high = radii.stream().mapToDouble(Double::doubleValue).max().orElse(0);
                    VoidReclaimer.LOGGER.info("Debug attractor orbit: {} ticks measured, radius {} to {}, {} radians round", radii.size(),
                            String.format("%.3f", low), String.format("%.3f", high),
                            String.format("%.3f", angles.isEmpty() ? 0 : angles.get(angles.size() - 1) - angles.get(0)));
                    if (ship[0] != null && !ship[0].isRemoved()) {
                        AeronauticsGameTests.removeShip(server, space, from);
                    }
                    helper.assertTrue(radii.size() >= TICKS - 5, "the orbit was measured for only " + radii.size() + " ticks");
                    // Under a lap, so the angle doesn't wrap: a still ship would keep its radius too.
                    double turned = angles.isEmpty() ? 0 : Math.abs(angles.get(angles.size() - 1) - angles.get(0));
                    double expected = OrbitMath.circularSpeed(OrbitMath.strength(EDGE), RADIUS) * (radii.size() - 1) / 20.0 / RADIUS;
                    helper.assertTrue(turned > 0.8 * expected, "it went " + turned + " radians round, not " + expected);
                    helper.assertTrue(low > RADIUS - 5 && high < RADIUS + 5, "the orbit was lost: its radius ran from " + low + " to " + high);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The orbit scene: three decks with a Helm each, named for their radii, go round the test black hole on their circles, the
     * readout names each as bound, and building again leaves three, not six. All of it kept loaded, as the owner's view above it does.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "attractor_scene")
    public static void theOrbitSceneSendsThreeDecksRoundTheTestBlackHole(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos centre = com.voidreclaimer.debug.TestScenes.origin(com.voidreclaimer.debug.TestScenes.Scene.ORBIT);
        Vec3 middle = Vec3.atCenterOf(centre);
        int r = com.voidreclaimer.debug.OrbitScene.RADII[com.voidreclaimer.debug.OrbitScene.RADII.length - 1] + 16;
        List<long[]> forced = new ArrayList<>();
        for (int cx = (centre.getX() - r) >> 4; cx <= (centre.getX() + r) >> 4; cx++) {
            for (int cz = (centre.getZ() - r) >> 4; cz <= (centre.getZ() + r) >> 4; cz++) {
                space.setChunkForced(cx, cz, true);
                forced.add(new long[] {cx, cz});
            }
        }
        double drag = Config.SHIP_CLOUD_DRAG.get();
        int decks = com.voidreclaimer.debug.OrbitScene.RADII.length;
        List<List<Double>> radii = new ArrayList<>();
        double[] turned = new double[decks];
        double[] lastAngle = new double[decks];
        for (int i = 0; i < decks; i++) {
            radii.add(new ArrayList<>());
            lastAngle[i] = Double.NaN;
        }
        ServerSubLevel[] ships = new ServerSubLevel[decks];
        boolean[] measuring = new boolean[1];
        helper.onEachTick(() -> {
            if (!measuring[0]) {
                return;
            }
            for (int i = 0; i < decks; i++) {
                if (ships[i] == null || ships[i].isRemoved() || radii.get(i).size() >= TICKS) {
                    continue;
                }
                Vector3d at = ships[i].logicalPose().position();
                radii.get(i).add(Math.sqrt(Math.pow(at.x - middle.x, 2) + Math.pow(at.z - middle.z, 2)));
                double angle = Math.atan2(at.z - middle.z, at.x - middle.x);
                if (!Double.isNaN(lastAngle[i])) {
                    // Each tick's turn, unwrapped, so the inner deck's more than half a lap adds up.
                    turned[i] += Math.IEEEremainder(angle - lastAngle[i], 2 * Math.PI);
                }
                lastAngle[i] = angle;
            }
        });
        Runnable tidy = () -> {
            com.voidreclaimer.debug.OrbitScene.removeAll(space);
            DebugAttractor.set(space, null);
            Config.SHIP_CLOUD_DRAG.set(drag);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        // A while for the forced chunks to load, and with them any deck an earlier run left, which building takes away.
        helper.runAfterDelay(40, () -> {
            Config.SHIP_CLOUD_DRAG.set(0.0);
            com.voidreclaimer.debug.TestScenes.build(space, com.voidreclaimer.debug.TestScenes.Scene.ORBIT, null);
            com.voidreclaimer.debug.TestScenes.build(space, com.voidreclaimer.debug.TestScenes.Scene.ORBIT, null);
            for (int i = 0; i < decks; i++) {
                ships[i] = named(space, com.voidreclaimer.debug.OrbitScene.PREFIX + com.voidreclaimer.debug.OrbitScene.RADII[i]);
            }
            long count = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                    .filter(s -> !s.isRemoved() && s.getName() != null && s.getName().startsWith(com.voidreclaimer.debug.OrbitScene.PREFIX)).count();
            if (count != decks || java.util.Arrays.stream(ships).anyMatch(java.util.Objects::isNull)) {
                tidy.run();
                helper.fail("built twice, the scene has " + count + " decks, not " + decks);
                return;
            }
            for (ServerSubLevel ship : ships) {
                boolean helm = false;
                for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                    helm |= space.getBlockState(at).is(com.voidreclaimer.registry.ModBlocks.HELM.get());
                }
                if (!helm) {
                    tidy.run();
                    helper.fail(ship.getName() + " has no Helm");
                    return;
                }
            }
            helper.runAfterDelay(10, () -> measuring[0] = true);
            helper.runAfterDelay(TICKS + 20, () -> {
                List<String> readout = com.voidreclaimer.debug.OrbitReadout.lines(space);
                tidy.run();
                readout.forEach(line -> VoidReclaimer.LOGGER.info("Orbit scene readout: {}", line));
                double gm = OrbitMath.strength(com.voidreclaimer.debug.OrbitScene.EDGE);
                for (int i = 0; i < decks; i++) {
                    int radius = com.voidreclaimer.debug.OrbitScene.RADII[i];
                    List<Double> seen = radii.get(i);
                    double low = seen.stream().mapToDouble(Double::doubleValue).min().orElse(0);
                    double high = seen.stream().mapToDouble(Double::doubleValue).max().orElse(0);
                    double expected = OrbitMath.circularSpeed(gm, radius) * (seen.size() - 1) / 20.0 / radius;
                    VoidReclaimer.LOGGER.info("Orbit scene, deck {}: {} ticks, radius {} to {}, {} radians round of {}", radius, seen.size(),
                            String.format("%.3f", low), String.format("%.3f", high), String.format("%.3f", turned[i]), String.format("%.3f", expected));
                    helper.assertTrue(seen.size() >= TICKS - 5, "deck " + radius + " was measured for only " + seen.size() + " ticks");
                    helper.assertTrue(low > 0.9 * radius && high < 1.1 * radius, "deck " + radius + " lost its orbit: its radius ran from " + low + " to " + high);
                    helper.assertTrue(turned[i] > 0.8 * expected, "deck " + radius + " went " + turned[i] + " radians round, not " + expected);
                    String name = com.voidreclaimer.debug.OrbitScene.PREFIX + radius + ":";
                    helper.assertTrue(readout.stream().anyMatch(line -> line.startsWith(name) && line.contains("a lap of")),
                            "the readout doesn't show " + name + " bound: " + readout);
                }
                helper.succeed();
            });
        });
    }

    private static ServerSubLevel named(ServerLevel space, String name) {
        for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && name.equals(ship.getName())) {
                return ship;
            }
        }
        return null;
    }
}
