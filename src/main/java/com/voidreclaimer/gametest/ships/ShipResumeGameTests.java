package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.command;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.space.ModDimensions;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * A ship that comes back moves as it went ({@code ship/motion/ShipResume}, the owner's ask of 2026-11-08): Sable wakes one whose chunks
 * load again, or one in a world just opened, with about 90% of its speed, and the layer gives the rest back.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipResumeGameTests {
    private ShipResumeGameTests() {}

    private static final Vec3 DRIFT = new Vec3(12, 0, 0);
    /** Degrees a second, about y. */
    private static final double SPIN = 30;
    private static final BlockPos RESTART_SPOT = new BlockPos(339_008, 200, 3_008);
    private static final BlockPos PARKED_SPOT = new BlockPos(339_008 + 4_000, 200, 3_008);
    private static final UUID RESTART_HOLDER = new UUID(1L, 3L);
    private static final Vec3 RESTART_DRIFT = new Vec3(3, 0, 1);

    /** What the test saw of its ship. */
    private static final class Watch {
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship;
        boolean started;
        int ticks;
        int lostAt = -1;
        int backAt = -1;
        Vec3 lastSeen;
        final Vector3d lastLinear = new Vector3d();
        final Vector3d lastAngular = new Vector3d();
        Vector3d lostLinear;
        Vector3d lostAngular;
        final Set<Long> forced = new HashSet<>();
    }

    /**
     * A drifting, spinning ship flies out of the only chunks kept loaded and is unloaded; two seconds later they are loaded where it was
     * last seen, and it must come back with its speed and spin, not Sable's 90%.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_resume_no_drag")
    public static void aShipThatFliesOutOfItsChunksComesBackAtFullSpeed(GameTestHelper helper) {
        flyOut(helper, 340_008, null, 1.0);
    }

    /** An addon halves what a returning ship is given ({@code ShipResumeEvent}, the test pack's listener): it comes back at half. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_resume_no_drag")
    public static void anAddonChangesTheSpeedsAShipComesBackWith(GameTestHelper helper) {
        flyOut(helper, 350_008, TestEventListeners.RESUME_HALF, 0.5);
    }

    /**
     * Flies a ship out of its loaded chunks and back, and checks it comes back with {@code share} of the speeds it went with. A new spot
     * each run: Sable keeps an unloaded ship apart from chunk saves, so a ship an earlier run lost may still be at the old one.
     */
    private static void flyOut(GameTestHelper helper, int baseX, @javax.annotation.Nullable String named, double share) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int spot = (int) (System.currentTimeMillis() / 1000 % 64);
        BlockPos from = new BlockPos(baseX + spot * 96, 200, 3_008);
        String name = named != null ? named + "_" + from.getX() : "vr_test_" + from.getX();
        Watch watch = new Watch();
        window(space, watch, new ChunkPos(from));
        double drag = Config.SHIP_CLOUD_DRAG.get();
        Runnable tidy = () -> {
            Config.SHIP_CLOUD_DRAG.set(drag);
            if (StationGameTests.shipNamed(space, name) != null) {
                StationGameTests.remove(server, space, from, name);
            }
            for (long chunk : watch.forced) {
                space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
            }
        };
        helper.onEachTick(() -> {
            if (!watch.started) {
                return;
            }
            watch.ticks++;
            if (watch.ship == null || watch.ship.isRemoved()) {
                if (watch.lostAt < 0) {
                    watch.lostAt = watch.ticks;
                    watch.lostLinear = new Vector3d(watch.lastLinear);
                    watch.lostAngular = new Vector3d(watch.lastAngular);
                    watch.ship = null;
                }
                int since = watch.ticks - watch.lostAt;
                if (since == 40) {
                    window(space, watch, new ChunkPos(BlockPos.containing(watch.lastSeen)));
                } else if (since > 40 && watch.backAt < 0) {
                    var found = StationGameTests.shipNamed(space, name);
                    if (found != null && !found.isRemoved()) {
                        watch.ship = found;
                        watch.backAt = watch.ticks;
                    }
                }
                return;
            }
            var at = watch.ship.logicalPose().position();
            watch.lastSeen = new Vec3(at.x, at.y, at.z);
            var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(watch.ship);
            handle.getLinearVelocity(watch.lastLinear);
            handle.getAngularVelocity(watch.lastAngular);
        });
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, from);
            command(server, space, from, "fill " + (from.getX() - 1) + " " + from.getY() + " " + (from.getZ() - 1) + " " + (from.getX() + 1) + " "
                    + from.getY() + " " + (from.getZ() + 1) + " minecraft:iron_block");
            helper.runAfterDelay(2, () -> {
                command(server, space, from, "sable assemble connected " + from.getX() + " " + from.getY() + " " + from.getZ());
                AeronauticsGameTests.nameShip(server, space, from);
                var built = StationGameTests.shipNamed(space, "vr_test_" + from.getX());
                helper.assertTrue(built != null, "the ship was not built");
                built.setName(name);
                // A new ship has no body until Sable's next physics step, so its speed is set a few ticks on.
                helper.runAfterDelay(5, () -> {
                    var ship = StationGameTests.shipNamed(space, name);
                    helper.assertTrue(ship != null, "the ship was not built");
                    Config.SHIP_CLOUD_DRAG.set(0.0);
                    com.voidreclaimer.debug.ShipSpeed.set(ship, DRIFT);
                    com.voidreclaimer.debug.ShipSpeed.spin(ship, new Vec3(0, SPIN, 0));
                    watch.ship = ship;
                    watch.started = true;
                    SpireGameTests.until(helper, 300, () -> watch.backAt >= 0 && watch.ticks >= watch.backAt + 3, () -> {
                        var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(watch.ship);
                        Vector3d linear = handle.getLinearVelocity(new Vector3d());
                        Vector3d angular = handle.getAngularVelocity(new Vector3d());
                        VoidReclaimer.LOGGER.info("Ship resume ({}): lost at tick {} going {} spinning {}; back at tick {} going {} spinning {}", name,
                                watch.lostAt, watch.lostLinear, watch.lostAngular, watch.backAt, linear, angular);
                        tidy.run();
                        Vector3d wantLinear = new Vector3d(watch.lostLinear).mul(share);
                        Vector3d wantAngular = new Vector3d(watch.lostAngular).mul(share);
                        helper.assertTrue(linear.distance(wantLinear) < 0.01 * wantLinear.length(), "it came back going " + linear + ", not " + wantLinear);
                        helper.assertTrue(angular.distance(wantAngular) < 0.01 * wantAngular.length() + 1e-4, "it came back spinning " + angular + ", not " + wantAngular);
                        helper.succeed();
                    }, () -> {
                        tidy.run();
                        helper.fail("the ship " + (watch.lostAt < 0 ? "never left its chunks (last seen " + watch.lastSeen + ")"
                                : "did not come back after tick " + watch.lostAt + " near " + watch.lastSeen));
                    });
                });
            });
        });
    }

    /**
     * A ship removed for good ({@code sable remove}) never comes back, so its speeds go with it; one that only unloads keeps them
     * ({@link #aShipThatFliesOutOfItsChunksComesBackAtFullSpeed}). While it is there, its row is stamped with the game tick it was
     * true at, its level's last physics step's tick (the catch-up's time stamp, n1129d-bh5-catch-up). {@code debug speeds} reads its row
     * as evictable and loaded, then, once kept pinned as a ticketed ship's is, as pinned for good, and after the removal not at all
     * (n1129k-debug-speeds).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShipRemovedForGoodForgetsItsSpeeds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(560_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        String name = "vr_test_" + pos.getX();
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + (pos.getX() - 1) + " " + pos.getY() + " " + (pos.getZ() - 1) + " " + (pos.getX() + 1) + " " + pos.getY()
                    + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos);
                var ship = StationGameTests.shipNamed(space, name);
                helper.assertTrue(ship != null, "the ship was not built");
                UUID id = ship.getUniqueId();
                helper.runAfterDelay(10, () -> {
                    var row = com.voidreclaimer.ship.motion.ShipResume.remembered(space, id);
                    boolean before = row.isPresent();
                    // Its row carries the game tick it was true at, for the catch-up (n1129d-bh5-catch-up): its level's last physics step's.
                    long last = com.voidreclaimer.ship.motion.ShipLayer.lastStepTick(space);
                    String stamp = row.map(one -> one.stamped() ? "stamped " + one.tick() : "not stamped").orElse("no row") + ", the last step at " + last;
                    boolean stampedLast = row.isPresent() && row.get().stamped() && row.get().tick() == last;
                    java.util.List<String> evictable = com.voidreclaimer.ship.motion.ShipResume.speedsReadout(space, 4096);
                    com.voidreclaimer.ship.motion.ShipResume.keepPinned(space, id);
                    java.util.List<String> kept = com.voidreclaimer.ship.motion.ShipResume.speedsReadout(space, 4096);
                    StationGameTests.remove(server, space, pos, name);
                    helper.runAfterDelay(5, () -> {
                        space.setChunkForced(chunkX, chunkZ, false);
                        helper.assertTrue(before, "the ship's speeds were never remembered");
                        helper.assertTrue(stampedLast, "a loaded ship's row is not stamped with its last physics step's tick: " + stamp);
                        helper.assertTrue(com.voidreclaimer.ship.motion.ShipResume.remembered(space, id).isEmpty(),
                                "a ship removed for good kept its speeds");
                        helper.assertTrue(evictable.stream().anyMatch(line -> line.startsWith(name + ": evictable, loaded, at ")),
                                "debug speeds did not read the ship's row as evictable and loaded:\n" + String.join("\n", evictable));
                        helper.assertTrue(kept.stream().anyMatch(line -> line.startsWith(name + ": pinned for good (it had a chunk ticket), loaded, at ")),
                                "debug speeds did not read the kept row as pinned for good:\n" + String.join("\n", kept));
                        java.util.List<String> gone = com.voidreclaimer.ship.motion.ShipResume.speedsReadout(space, 4096);
                        helper.assertTrue(gone.stream().noneMatch(line -> line.startsWith(name + ": ")),
                                "debug speeds still reads the removed ship's row:\n" + String.join("\n", gone));
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** Keeps only the 3 x 3 chunks round {@code middle} forced for this test. */
    private static void window(ServerLevel space, Watch watch, ChunkPos middle) {
        for (long chunk : watch.forced) {
            space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
        }
        watch.forced.clear();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                space.setChunkForced(middle.x + dx, middle.z + dz, true);
                watch.forced.add(ChunkPos.asLong(middle.x + dx, middle.z + dz));
            }
        }
    }

    /** A drifting, spinning ship held loaded by a ticket goes on at its speeds after a restart. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDriftingShipKeepsItsSpeedBeforeRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + (pos.getX() - 1) + " " + pos.getY() + " " + (pos.getZ() - 1) + " " + (pos.getX() + 1) + " " + pos.getY()
                    + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos);
                var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
                helper.assertTrue(ship != null, "the ship was not built");
                helper.assertTrue(ShipTickets.hold(space, ship, RESTART_HOLDER), "the ticket was refused");
                space.setChunkForced(chunkX, chunkZ, false);
                Config.SHIP_CLOUD_DRAG.set(0.0);
                helper.runAfterDelay(5, () -> {
                    com.voidreclaimer.debug.ShipSpeed.set(ship, RESTART_DRIFT);
                    com.voidreclaimer.debug.ShipSpeed.spin(ship, new Vec3(0, SPIN, 0));
                    helper.runAfterDelay(40, helper::succeed);
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDriftingShipKeepsItsSpeedAfterRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String name = "vr_test_" + RESTART_SPOT.getX();
        Config.SHIP_CLOUD_DRAG.set(0.0);
        StationGameTests.whenShip(helper, space, name, true, 40, () -> helper.runAfterDelay(3, () -> {
            var ship = StationGameTests.shipNamed(space, name);
            var handle = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship);
            Vector3d linear = handle.getLinearVelocity(new Vector3d());
            Vector3d angular = handle.getAngularVelocity(new Vector3d());
            VoidReclaimer.LOGGER.info("Ship resume after a restart: going {} spinning {}", linear, angular);
            ShipTickets.release(space, ship, RESTART_HOLDER);
            StationGameTests.remove(server, space, RESTART_SPOT, name);
            Config.SHIP_CLOUD_DRAG.set(Config.SHIP_CLOUD_DRAG.getDefault());
            Vector3d wanted = new Vector3d(RESTART_DRIFT.x, RESTART_DRIFT.y, RESTART_DRIFT.z);
            helper.assertTrue(linear.distance(wanted) < 0.01 * wanted.length(), "after the restart it goes " + linear + ", not " + wanted);
            helper.assertTrue(Math.abs(angular.y - Math.toRadians(SPIN)) < 0.01 * Math.toRadians(SPIN), "after the restart it spins " + angular);
            helper.succeed();
        }));
    }

    /** A parked ship nothing loads after a restart is still known where it was last seen, and by its size: what the HUD Link Mk II's "last seen" marks read. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aParkedShipIsRememberedUnloadedBeforeRestart(GameTestHelper helper) {
        BlockPos pos = PARKED_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + (pos.getX() - 1) + " " + pos.getY() + " " + (pos.getZ() - 1) + " " + (pos.getX() + 1) + " " + pos.getY()
                    + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos);
                helper.assertTrue(StationGameTests.shipNamed(space, "vr_test_" + pos.getX()) != null, "the ship was not built");
                // Long enough for the list to look at it, and then it is let go of.
                helper.runAfterDelay(110, () -> {
                    space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                    helper.runAfterDelay(5, helper::succeed);
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aParkedShipIsRememberedUnloadedAfterRestart(GameTestHelper helper) {
        BlockPos pos = PARKED_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String name = "vr_test_" + pos.getX();
        helper.assertTrue(StationGameTests.shipNamed(space, name) == null, "the ship is loaded, so this proves nothing");
        var known = com.voidreclaimer.ship.motion.ShipResume.stored(space, Vec3.atCenterOf(pos), 8);
        VoidReclaimer.LOGGER.info("Ships remembered unloaded after a restart: {}", known);
        helper.assertTrue(known.size() == 1 && known.getFirst().look().across() > 2.5f && known.getFirst().look().across() < 6 && !known.getFirst().look().rock(),
                "after the restart the ships last seen here are " + known);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        StationGameTests.whenShip(helper, space, name, true, 40, () -> {
            helper.assertTrue(com.voidreclaimer.ship.motion.ShipResume.stored(space, Vec3.atCenterOf(pos), 8).isEmpty(), "a loaded ship is still told as last seen");
            space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
            StationGameTests.remove(server, space, pos, name);
            helper.succeed();
        });
    }
}
