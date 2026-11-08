package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.ModDimensions;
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
 * Black hole spike (a), the owner's order of 2026-11-08 (`docs/design/plans.md`, "Black holes and the Matter Extractor"): does a
 * Sable ship pulled toward a point once a tick hold a real orbit? A 3 x 3 iron ship starts {@link #RADIUS} blocks from a centre
 * with the speed of a circular orbit, and each tick it gains the pull's speed toward the centre (an inverse-square pull, as a
 * black hole's would be). Each lap's smallest and largest radius, and its drift out of the orbit's plane, go to the log; the test
 * fails only if the orbit is lost (the radius leaves 75 to 125% of where it started). A measurement, kept as a bench: `tools/gametest.sh aero blackHoleOrbitBench`. Measured 2026-11-08: the radius ran 39.39 to 40.65 blocks, the same every lap for four laps, with no drift out of the plane.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class BlackHoleSpikeGameTests {
    private BlackHoleSpikeGameTests() {}

    private static final BlockPos CENTRE = new BlockPos(277_000, 200, 3_000);
    private static final double RADIUS = 40;
    /** Blocks a second: one lap in about 10 s. */
    private static final double SPEED = 25;
    /** The pull's strength, GM: the speed of a circular orbit at {@link #RADIUS} is {@link #SPEED}. */
    private static final double GM = SPEED * SPEED * RADIUS;
    private static final int TICKS = 800;

    /** The orbit under test, once its ship is up: the ship, and the radius and height seen each tick. */
    private static final class Orbit {
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship;
        final List<Double> radius = new ArrayList<>();
        final List<Double> height = new ArrayList<>();
        int ticks;
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void blackHoleOrbitBench(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos start = CENTRE.offset((int) RADIUS, 0, 0);
        int reach = (int) RADIUS + 8;
        for (int cx = (CENTRE.getX() - reach) >> 4; cx <= (CENTRE.getX() + reach) >> 4; cx++) {
            for (int cz = (CENTRE.getZ() - reach) >> 4; cz <= (CENTRE.getZ() + reach) >> 4; cz++) {
                space.setChunkForced(cx, cz, true);
            }
        }
        double drag = Config.SHIP_CLOUD_DRAG.get();
        Orbit orbit = new Orbit();
        // At the test's top level, so it runs every tick of the test: the pull, then the measurement.
        helper.onEachTick(() -> {
            if (orbit.ship == null || orbit.ship.isRemoved() || orbit.ticks >= TICKS) {
                return;
            }
            Vector3d at = orbit.ship.logicalPose().position();
            Vec3 toCentre = Vec3.atCenterOf(CENTRE).subtract(at.x, at.y, at.z);
            double r = Math.sqrt(toCentre.x * toCentre.x + toCentre.z * toCentre.z);
            Vec3 pull = toCentre.normalize().scale(GM / toCentre.lengthSqr() / 20.0);
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(orbit.ship)
                    .addLinearAndAngularVelocity(new Vector3d(pull.x, pull.y, pull.z), new Vector3d());
            orbit.radius.add(r);
            orbit.height.add(at.y - Vec3.atCenterOf(CENTRE).y);
            orbit.ticks++;
        });
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, start);
            for (BlockPos p : BlockPos.betweenClosed(CENTRE.offset(-reach, -3, -reach), CENTRE.offset(reach, 3, reach))) {
                if (!space.getBlockState(p).isAir()) {
                    space.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 2);
                }
            }
            AeronauticsGameTests.command(server, space, start, "fill " + (start.getX() - 1) + " " + start.getY() + " " + (start.getZ() - 1) + " "
                    + (start.getX() + 1) + " " + start.getY() + " " + (start.getZ() + 1) + " minecraft:iron_block");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, start, "sable assemble connected " + start.getX() + " " + start.getY() + " " + start.getZ());
                AeronauticsGameTests.nameShip(server, space, start);
                helper.runAfterDelay(5, () -> {
                    Config.SHIP_CLOUD_DRAG.set(0.0);
                    var ship = nearest(space, start);
                    helper.assertTrue(ship != null, "no ship was assembled");
                    com.voidreclaimer.debug.ShipSpeed.set(ship, new Vec3(0, 0, SPEED));
                    orbit.ship = ship;
                    helper.runAfterDelay(TICKS + 5, () -> {
                        Config.SHIP_CLOUD_DRAG.set(drag);
                        report(orbit);
                        AeronauticsGameTests.removeShip(server, space, start);
                        double min = orbit.radius.stream().mapToDouble(Double::doubleValue).min().orElse(0);
                        double max = orbit.radius.stream().mapToDouble(Double::doubleValue).max().orElse(0);
                        helper.assertTrue(orbit.radius.size() >= TICKS - 5, "the orbit was measured for only " + orbit.radius.size() + " ticks");
                        helper.assertTrue(min > 0.75 * RADIUS && max < 1.25 * RADIUS, "the orbit was lost: its radius ran from " + min + " to " + max);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** The ship assembled at {@code pos}, found through Sable's API. */
    private static dev.ryanhcode.sable.sublevel.ServerSubLevel nearest(ServerLevel space, BlockPos pos) {
        dev.ryanhcode.sable.sublevel.ServerSubLevel best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (ship.isRemoved()) {
                continue;
            }
            var at = ship.logicalPose().position();
            double distance = Vec3.atCenterOf(pos).distanceToSqr(at.x, at.y, at.z);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = ship;
            }
        }
        return best;
    }

    /** Each lap's smallest and largest radius and its height drift, into the log. */
    private static void report(Orbit orbit) {
        int lap = (int) Math.round(2 * Math.PI * RADIUS / SPEED * 20);
        for (int from = 0; from < orbit.radius.size(); from += lap) {
            int to = Math.min(orbit.radius.size(), from + lap);
            var radii = orbit.radius.subList(from, to);
            var heights = orbit.height.subList(from, to);
            VoidReclaimer.LOGGER.info("Orbit spike, lap {} (ticks {} to {}): radius {} to {}, height {} to {}", from / lap + 1, from, to,
                    String.format("%.3f", radii.stream().mapToDouble(Double::doubleValue).min().orElse(0)),
                    String.format("%.3f", radii.stream().mapToDouble(Double::doubleValue).max().orElse(0)),
                    String.format("%.3f", heights.stream().mapToDouble(Double::doubleValue).min().orElse(0)),
                    String.format("%.3f", heights.stream().mapToDouble(Double::doubleValue).max().orElse(0)));
        }
    }
}
