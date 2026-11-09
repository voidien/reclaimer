package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * Black hole spikes, the owner's order of 2026-11-08 (`docs/design/plans.md`, "Black holes and the Matter Extractor"): does a Sable
 * ship pulled toward a point once a tick hold a real orbit? A 3 x 3 iron ship starts some way from a centre with a chosen speed,
 * and each tick it gains an inverse-square pull's speed toward the centre, as a black hole's would be. Each lap's smallest and
 * largest radius, and its drift out of the orbit's plane, go to the log as {@code Orbit spike} lines. Benches: each runs only when
 * named, as {@code tools/gametest.sh aero <name>}.
 * <ul>
 * <li>{@link #blackHoleOrbitBench}: a circle of 40 blocks, all of it loaded. Measured 2026-11-08: the radius ran 39.39 to 40.65
 * blocks, the same every lap for four laps, with no drift out of the plane.</li>
 * <li>{@link #blackHoleEllipseBench}: an ellipse from 30 to 60 blocks, all of it loaded: are its closest and farthest passes where
 * the maths puts them, lap after lap?</li>
 * <li>{@link #blackHoleFollowedChunksBench}: the circle with only a 3 x 3 window of chunks round the ship kept loaded, moved as it
 * flies (what a Relay aboard, or a rider, would do).</li>
 * <li>{@link #blackHoleUnloadedChunksBench}: the circle with only its start loaded: what happens to a ship that flies out of the
 * loaded area.</li>
 * </ul>
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class BlackHoleSpikeGameTests {
    private BlackHoleSpikeGameTests() {}

    private static final double RADIUS = 40;
    /** Blocks a second: one lap of the circle in about 10 s. */
    private static final double SPEED = 25;
    /** The pull's strength, GM: the speed of a circular orbit at {@link #RADIUS} is {@link #SPEED}. */
    private static final double GM = SPEED * SPEED * RADIUS;
    private static final int TICKS = 800;
    /** The ellipse: its closest and farthest passes. */
    private static final double PERI = 30;
    private static final double APO = 60;

    /** Which chunks are kept loaded while the ship flies: the whole orbit, a window that follows the ship, or the start only. */
    private static final int WHOLE_ORBIT = 0;
    private static final int FOLLOW_SHIP = 1;
    private static final int START_ONLY = 2;

    /** One flight: the ship, what was seen each tick, and the chunks forced for it. */
    private static final class Orbit {
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship;
        final List<Double> radius = new ArrayList<>();
        final List<Double> height = new ArrayList<>();
        final Set<Long> forced = new HashSet<>();
        boolean started;
        int ticks;
        /** The tick the ship was gone, or -1. */
        int lostAt = -1;
        /** The tick a lost ship was found again once its chunks were loaded, or -1; and its speed then. */
        int backAt = -1;
        double backSpeed;
        Vec3 lastSeen;
        Vec3 lostNear;
        Vec3 foundAt;
        Vector3d lastVelocity = new Vector3d();
        Vector3d lostVelocity;
        Vector3d backVelocity;
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void blackHoleOrbitBench(GameTestHelper helper) {
        fly(helper, new BlockPos(277_000, 200, 3_000), RADIUS, SPEED, WHOLE_ORBIT, RADIUS + 8, orbit -> {
            double[] range = range(orbit.radius);
            helper.assertTrue(orbit.radius.size() >= TICKS - 5, "the orbit was measured for only " + orbit.radius.size() + " ticks");
            helper.assertTrue(range[0] > 0.75 * RADIUS && range[1] < 1.25 * RADIUS, "the orbit was lost: its radius ran from " + range[0] + " to " + range[1]);
        });
    }

    /** Starts at the closest pass with the speed that carries it out to {@link #APO}: vis-viva, v^2 = GM (2/r - 1/a). */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void blackHoleEllipseBench(GameTestHelper helper) {
        double a = (PERI + APO) / 2;
        double speed = Math.sqrt(GM * (2 / PERI - 1 / a));
        fly(helper, new BlockPos(278_000, 200, 3_000), PERI, speed, WHOLE_ORBIT, APO + 8, orbit -> {
            double[] range = range(orbit.radius);
            helper.assertTrue(orbit.radius.size() >= TICKS - 5, "the ellipse was measured for only " + orbit.radius.size() + " ticks");
            helper.assertTrue(Math.abs(range[0] - PERI) < 0.1 * PERI && Math.abs(range[1] - APO) < 0.1 * APO,
                    "the ellipse ran from " + range[0] + " to " + range[1] + ", not " + PERI + " to " + APO);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void blackHoleFollowedChunksBench(GameTestHelper helper) {
        fly(helper, new BlockPos(279_000, 200, 3_000), RADIUS, SPEED, FOLLOW_SHIP, RADIUS + 8, orbit -> {
            double[] range = range(orbit.radius);
            helper.assertTrue(orbit.lostAt < 0, "the ship was lost at tick " + orbit.lostAt + " near " + orbit.lastSeen + " with its chunks following it");
            helper.assertTrue(orbit.radius.size() >= TICKS - 5, "the orbit was measured for only " + orbit.radius.size() + " ticks");
            helper.assertTrue(range[0] > 0.75 * RADIUS && range[1] < 1.25 * RADIUS, "the orbit was lost: its radius ran from " + range[0] + " to " + range[1]);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void blackHoleUnloadedChunksBench(GameTestHelper helper) {
        // A new spot each run, 128 blocks apart: Sable keeps ships apart from chunks, so an earlier run's lost ship may still be at the old one.
        int spot = (int) (System.currentTimeMillis() / 1000 % 40);
        fly(helper, new BlockPos(280_000 + spot * 128, 200, 3_000), RADIUS, SPEED, START_ONLY, RADIUS + 8, orbit -> {
            VoidReclaimer.LOGGER.info("Orbit spike, start only loaded: the ship was {} (tick {}, near {}); with its chunks loaded again {}; it ended near {}",
                    orbit.lostAt < 0 ? "never lost" : "lost", orbit.lostAt, orbit.lostNear,
                    orbit.backAt < 0 ? "it was not there" : "it was back at tick " + orbit.backAt + " at " + orbit.foundAt + " moving at "
                            + String.format("%.2f", orbit.backSpeed) + " b/s", orbit.lastSeen);
            VoidReclaimer.LOGGER.info("Orbit spike, start only loaded: velocity when lost {}, when back {}", orbit.lostVelocity, orbit.backVelocity);
            helper.assertTrue(orbit.lostAt >= 0, "a ship flying out of the loaded chunks was kept: measured for " + orbit.radius.size() + " ticks");
            // With ship/motion/ShipResume it comes back as it went, so the orbit goes on where it was (before it: 90% of its speed, and it sank).
            helper.assertTrue(orbit.backAt >= 0, "the ship did not come back when its chunks were loaded again");
            helper.assertTrue(Math.abs(orbit.backSpeed - orbit.lostVelocity.length()) < 0.01 * orbit.lostVelocity.length(),
                    "it came back at " + orbit.backSpeed + " b/s, not " + orbit.lostVelocity.length());
            double[] after = range(orbit.radius.subList(Math.min(orbit.radius.size(), orbit.lostAt + 5), orbit.radius.size()));
            helper.assertTrue(after[0] > 0.9 * RADIUS && after[1] < 1.1 * RADIUS, "after it came back its orbit ran from " + after[0] + " to " + after[1]);
        });
    }

    /** Builds the ship, gives it {@code speed} along +z at {@code start} blocks out along +x, pulls it for {@link #TICKS} ticks, then checks. */
    private static void fly(GameTestHelper helper, BlockPos centre, double start, double speed, int loading, double reach, Consumer<Orbit> check) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos from = centre.offset((int) start, 0, 0);
        int r = (int) Math.ceil(reach);
        Orbit orbit = new Orbit();
        if (loading == WHOLE_ORBIT) {
            for (int cx = (centre.getX() - r) >> 4; cx <= (centre.getX() + r) >> 4; cx++) {
                for (int cz = (centre.getZ() - r) >> 4; cz <= (centre.getZ() + r) >> 4; cz++) {
                    force(space, orbit, cx, cz);
                }
            }
        } else {
            around(space, orbit, new ChunkPos(from));
        }
        double drag = Config.SHIP_CLOUD_DRAG.get();
        Vec3 middle = Vec3.atCenterOf(centre);
        // At the test's top level, so it runs every tick of the test: the pull, the measurement, and the loaded window.
        helper.onEachTick(() -> {
            if (!orbit.started || orbit.ticks >= TICKS) {
                return;
            }
            orbit.ticks++;
            if (orbit.ship == null || orbit.ship.isRemoved()) {
                if (orbit.lostAt < 0) {
                    orbit.lostAt = orbit.ticks;
                    orbit.lostNear = orbit.lastSeen;
                    orbit.lostVelocity = new Vector3d(orbit.lastVelocity);
                    orbit.ship = null;
                }
                // Lost with only its start loaded: two seconds on, load its chunks where it was last seen and look for it there.
                if (loading == START_ONLY && orbit.lastSeen != null && orbit.backAt < 0) {
                    int since = orbit.ticks - orbit.lostAt;
                    if (since == 40) {
                        around(space, orbit, new ChunkPos(BlockPos.containing(orbit.lastSeen)));
                    } else if (since > 40) {
                        var found = nearest(space, BlockPos.containing(orbit.lastSeen));
                        if (found != null && orbit.lastSeen.distanceTo(new Vec3(found.logicalPose().position().x, found.logicalPose().position().y,
                                found.logicalPose().position().z)) < 24) {
                            orbit.ship = found;
                            orbit.backAt = orbit.ticks;

                            orbit.foundAt = new Vec3(found.logicalPose().position().x, found.logicalPose().position().y, found.logicalPose().position().z);
                        }
                    }
                }
                return;
            }
            Vector3d at = orbit.ship.logicalPose().position();
            orbit.lastSeen = new Vec3(at.x, at.y, at.z);
            // The speed it came back with, three ticks on: the layer gives it back in the physics step after the tick it is first seen.
            if (orbit.backAt >= 0 && (orbit.ticks - orbit.backAt) % 10 == 3 && orbit.ticks - orbit.backAt < 80) {
                VoidReclaimer.LOGGER.info("Orbit spike, back {} ticks: speed {}, radius {}", orbit.ticks - orbit.backAt,
                        String.format("%.3f", dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(orbit.ship).getLinearVelocity(new Vector3d()).length()),
                        String.format("%.3f", Math.sqrt(Math.pow(at.x - middle.x, 2) + Math.pow(at.z - middle.z, 2))));
            }
            if (orbit.backAt >= 0 && orbit.ticks == orbit.backAt + 3) {
                orbit.backVelocity = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(orbit.ship).getLinearVelocity(new Vector3d());
                orbit.backSpeed = orbit.backVelocity.length();
            }
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(orbit.ship).getLinearVelocity(orbit.lastVelocity);
            Vec3 toCentre = middle.subtract(at.x, at.y, at.z);
            Vec3 pull = toCentre.normalize().scale(GM / toCentre.lengthSqr() / 20.0);
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(orbit.ship)
                    .addLinearAndAngularVelocity(new Vector3d(pull.x, pull.y, pull.z), new Vector3d());
            orbit.radius.add(Math.sqrt(toCentre.x * toCentre.x + toCentre.z * toCentre.z));
            orbit.height.add(at.y - middle.y);
            if (loading == FOLLOW_SHIP || orbit.backAt >= 0) {
                around(space, orbit, new ChunkPos(BlockPos.containing(at.x, at.y, at.z)));
            }
        });
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, from);
            if (loading == WHOLE_ORBIT) {
                for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -3, -r), centre.offset(r, 3, r))) {
                    if (!space.getBlockState(p).isAir()) {
                        space.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
            AeronauticsGameTests.command(server, space, from, "fill " + (from.getX() - 1) + " " + from.getY() + " " + (from.getZ() - 1) + " "
                    + (from.getX() + 1) + " " + from.getY() + " " + (from.getZ() + 1) + " minecraft:iron_block");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, from, "sable assemble connected " + from.getX() + " " + from.getY() + " " + from.getZ());
                AeronauticsGameTests.nameShip(server, space, from);
                helper.runAfterDelay(5, () -> {
                    Config.SHIP_CLOUD_DRAG.set(0.0);
                    var ship = nearest(space, from);
                    helper.assertTrue(ship != null, "no ship was assembled");
                    com.voidreclaimer.debug.ShipSpeed.set(ship, new Vec3(0, 0, speed));
                    orbit.ship = ship;
                    orbit.started = true;
                    helper.runAfterDelay(TICKS + 5, () -> {
                        Config.SHIP_CLOUD_DRAG.set(drag);
                        report(orbit, centre, start, speed);
                        if (orbit.ship != null && !orbit.ship.isRemoved()) {
                            AeronauticsGameTests.removeShip(server, space, from);
                        }
                        for (long chunk : orbit.forced) {
                            space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
                        }
                        check.accept(orbit);
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void force(ServerLevel space, Orbit orbit, int cx, int cz) {
        if (orbit.forced.add(ChunkPos.asLong(cx, cz))) {
            space.setChunkForced(cx, cz, true);
        }
    }

    /** Keeps the 3 x 3 chunks round {@code middle} forced, and lets go of any other this flight forced. */
    private static void around(ServerLevel space, Orbit orbit, ChunkPos middle) {
        Set<Long> wanted = new HashSet<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                wanted.add(ChunkPos.asLong(middle.x + dx, middle.z + dz));
            }
        }
        for (long chunk : wanted) {
            force(space, orbit, ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
        }
        orbit.forced.removeIf(chunk -> {
            if (wanted.contains(chunk)) {
                return false;
            }
            space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
            return true;
        });
    }

    private static double[] range(List<Double> values) {
        return new double[] {values.stream().mapToDouble(Double::doubleValue).min().orElse(0),
                values.stream().mapToDouble(Double::doubleValue).max().orElse(0)};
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

    /** Each lap's smallest and largest radius and its height drift, into the log. A lap's length comes from the orbit's size: T = 2 pi sqrt(a^3 / GM). */
    private static void report(Orbit orbit, BlockPos centre, double start, double speed) {
        double a = 1 / (2 / start - speed * speed / GM);
        int lap = (int) Math.round(2 * Math.PI * Math.sqrt(a * a * a / GM) * 20);
        VoidReclaimer.LOGGER.info("Orbit spike at {}: started {} blocks out at {} b/s, a lap of {} ticks", centre.getX(), start, String.format("%.2f", speed), lap);
        for (int from = 0; from < orbit.radius.size(); from += lap) {
            int to = Math.min(orbit.radius.size(), from + lap);
            double[] radii = range(orbit.radius.subList(from, to));
            double[] heights = range(orbit.height.subList(from, to));
            VoidReclaimer.LOGGER.info("Orbit spike at {}, lap {} (ticks {} to {}): radius {} to {}, height {} to {}", centre.getX(), from / lap + 1, from, to,
                    String.format("%.3f", radii[0]), String.format("%.3f", radii[1]), String.format("%.3f", heights[0]), String.format("%.3f", heights[1]));
        }
    }
}
