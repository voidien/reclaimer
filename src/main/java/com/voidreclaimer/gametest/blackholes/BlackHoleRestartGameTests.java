package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.debug.DebugAttractor;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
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
 * A station on an orbit round a real black hole outlasts a crash (black holes Phase 5, PR 11). {@code anOrbitOutlastsACrash} covers a
 * bare ship round the test attractor; this is a station (a Station Core aboard) on a circle round the black hole nearest spawn, pulled by
 * {@code BlackHolePull}. It is saved, flies on two seconds and the JVM halts with nothing more saved; Sable wakes it where the save had it
 * with about 90% of its speed, which would drop it into a lower orbit, and {@code ship/motion/ShipResume} gives the rest back.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class BlackHoleRestartGameTests {
    private BlackHoleRestartGameTests() {}

    /** How far out the circle is, in edge radii: well outside the inner band. */
    private static final double RADII = 6.0;
    /** How long the orbit is watched after the station wakes. */
    private static final int TICKS = 100;
    /** How far round the circle, in radians, the chunks kept loaded go: the station's arc before the crash and after it, and some over. */
    private static final double ARC = 1.8;

    private static BlackHoles.Hole hole(GameTestHelper helper, ServerLevel space) {
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    /** Where the station starts: {@link #RADII} edge radii out along +x from the black hole's middle. */
    private static BlockPos start(BlackHoles.Hole hole) {
        return BlockPos.containing(hole.centre().add(RADII * hole.edge(), 0, 0));
    }

    /** The chunks along the station's arc, from +x toward +z, two chunks either side of it. */
    private static Set<Long> arcChunks(BlackHoles.Hole hole) {
        Set<Long> chunks = new HashSet<>();
        double radius = RADII * hole.edge();
        for (double angle = 0.0; angle <= ARC; angle += 4.0 / radius) {
            BlockPos at = BlockPos.containing(hole.centre().add(radius * Math.cos(angle), 0, radius * Math.sin(angle)));
            ChunkPos chunk = new ChunkPos(at);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    chunks.add(ChunkPos.asLong(chunk.x + dx, chunk.z + dz));
                }
            }
        }
        return chunks;
    }

    private static void force(ServerLevel space, Set<Long> chunks, boolean on) {
        for (long chunk : chunks) {
            space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), on);
        }
    }

    private static double horizontal(Vector3d at, Vec3 centre) {
        return Math.sqrt(Math.pow(at.x - centre.x, 2) + Math.pow(at.z - centre.z, 2));
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "black_hole_station_crash")
    public static void aStationsOrbitOutlastsACrashBeforeRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos from = start(hole);
        // Forced chunks are saved with the level, so the station's chunks load with the world after the crash.
        force(space, arcChunks(hole), true);
        helper.runAfterDelay(5, () -> {
            for (BlockPos p : BlockPos.betweenClosed(from.offset(-4, -3, -4), from.offset(4, 4, 4))) {
                if (!space.getBlockState(p).isAir()) {
                    space.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 2);
                }
            }
            AeronauticsGameTests.command(server, space, from, "fill " + (from.getX() - 1) + " " + from.getY() + " " + (from.getZ() - 1) + " "
                    + (from.getX() + 1) + " " + from.getY() + " " + (from.getZ() + 1) + " minecraft:iron_block");
            AeronauticsGameTests.command(server, space, from, "setblock " + from.getX() + " " + (from.getY() + 1) + " " + from.getZ()
                    + " void_reclaimer:station_core[facing=north]");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, from, "sable assemble connected " + from.getX() + " " + from.getY() + " " + from.getZ());
                AeronauticsGameTests.nameShip(server, space, from);
                ServerSubLevel ship = named(space, "vr_test_" + from.getX());
                helper.assertTrue(ship != null, "no station was assembled");
                Config.SHIP_CLOUD_DRAG.set(0.0);
                Vector3d at = ship.logicalPose().position();
                double radius = horizontal(at, hole.centre());
                // Along +z at the circle's speed where its middle is: the black hole pulls it round from there.
                DebugAttractor.launch(ship, new Vec3(0, 0, OrbitMath.circularSpeed(hole.strength(), radius)));
                helper.runAfterDelay(40, () -> {
                    server.saveEverything(true, true, true);
                    Vector3d saved = ship.logicalPose().position();
                    VoidReclaimer.LOGGER.info("Station orbit crash: {} of edge {}, saved at {} ({} blocks out) going {}", hole.kindId(), hole.edge(), saved,
                            String.format(Locale.ROOT, "%.2f", horizontal(saved, hole.centre())),
                            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d()));
                    helper.runAfterDelay(40, RestartTests::crash);
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "black_hole_station_crash")
    public static void aStationsOrbitOutlastsACrashAfterRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos from = start(hole);
        String name = "vr_test_" + from.getX();
        Vec3 centre = hole.centre();
        Config.SHIP_CLOUD_DRAG.set(0.0);
        Set<Long> chunks = arcChunks(hole);
        Runnable tidy = () -> {
            Config.SHIP_CLOUD_DRAG.set(Config.SHIP_CLOUD_DRAG.getDefault());
            if (named(space, name) != null) {
                StationGameTests.remove(server, space, from, name);
            }
            force(space, chunks, false);
        };
        List<Double> radii = new ArrayList<>();
        ServerSubLevel[] ship = new ServerSubLevel[1];
        helper.onEachTick(() -> {
            if (ship[0] != null && !ship[0].isRemoved() && radii.size() < TICKS) {
                radii.add(horizontal(ship[0].logicalPose().position(), centre));
            }
        });
        StationGameTests.whenShip(helper, space, name, true, 40, () -> helper.runAfterDelay(3, () -> {
            ship[0] = named(space, name);
            Vector3d at = ship[0].logicalPose().position();
            double out = horizontal(at, centre);
            double circular = OrbitMath.circularSpeed(hole.strength(), out);
            Vector3d linear = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship[0]).getLinearVelocity(new Vector3d());
            String woke = String.format(Locale.ROOT, "%s of edge %.1f: woke %.2f blocks out (%.2f r) going %.3f b/s of a circular %.3f", hole.kindId(), hole.edge(), out,
                    out / hole.edge(), linear.length(), circular);
            VoidReclaimer.LOGGER.info("Station orbit crash: {}", woke);
            if (Math.abs(linear.length() - circular) > 0.02 * circular) {
                tidy.run();
                helper.fail("after the crash the station goes at the wrong speed: " + woke);
                return;
            }
            helper.runAfterDelay(TICKS + 5, () -> {
                tidy.run();
                double low = radii.stream().mapToDouble(Double::doubleValue).min().orElse(0);
                double high = radii.stream().mapToDouble(Double::doubleValue).max().orElse(0);
                double radius = RADII * hole.edge();
                VoidReclaimer.LOGGER.info("Station orbit crash: {} ticks after waking, radius {} to {} (the circle's {})", radii.size(),
                        String.format(Locale.ROOT, "%.3f", low), String.format(Locale.ROOT, "%.3f", high), String.format(Locale.ROOT, "%.1f", radius));
                helper.assertTrue(radii.size() >= TICKS - 5, "the orbit was measured for only " + radii.size() + " ticks");
                helper.assertTrue(low > radius - 5 && high < radius + 5, "after the crash the station's orbit was lost: its radius ran from " + low + " to " + high
                        + " of " + radius + "; " + woke);
                helper.succeed();
            });
        }));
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
