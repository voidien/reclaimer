package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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

    /** How many laps a Relay alone keeps {@link #blackHoleRelayOrbitBench}'s deck loaded for. */
    private static final int RELAY_LAPS = 3;
    /** How far out its circle is, in edge radii: well outside the inner band, as the station restart pair has it. */
    private static final double RELAY_RADII = 6.0;

    /** {@link #blackHoleRelayOrbitBench}'s deck as it goes round: what it measured, and where it is in the test. */
    private static final class RelayOrbit {
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship;
        com.voidreclaimer.link.RelayBlockEntity relay;
        final Orbit chunks = new Orbit();
        /** 0 building, 1 lit and charged, 2 left to run dark, 3 looked for where it was lost, 4 done. */
        int phase;
        int ticks;
        int lapTicks;
        double circular;
        final List<Double> radius = new ArrayList<>();
        final List<Double> speed = new ArrayList<>();
        int darkAt = -1;
        double ring;
        final List<String> darkLines = new ArrayList<>();
        int lostAt = -1;
        Vec3 lastSeen;
        final Vector3d lastVelocity = new Vector3d();
        Vector3d lostVelocity;
        int backAt = -1;
        double backSpeed = -1;
        /** Of the checks ten ticks after a charge, how many found the Relay had used nothing, and how many there were. */
        int idle;
        int checks;
    }

    /**
     * A lit Relay alone keeps an orbit round a real black hole loaded (black holes Phase 5, PR 10): {@code plans.md} leans on it for a
     * vessel left in orbit, and no Relay test flew a moving ship. A 3 x 3 iron deck with a Relay aboard is launched on a circle 6 edge
     * radii out from the black hole nearest spawn and pulled by it ({@code BlackHolePull}); no chunk near it is forced once the Relay is lit
     * (one 2,000 blocks off is, or the empty level would stop ticking block entities after 300 ticks), so only its ticket
     * ({@code ShipTickets}) keeps the deck loaded, charged each second, for {@link #RELAY_LAPS} laps: never lost, the Relay using its
     * energy all along, its radius within 5% and its speed within 1% of the circle's. Then it is left to run dark: the deck is lost with its chunks, and with
     * them loaded again where it was last seen it comes back at the speed it had ({@code ShipResume}). A bench: about three minutes.
     */
    @GameTest(template = "empty", timeoutTicks = 4_000)
    public static void blackHoleRelayOrbitBench(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = com.voidreclaimer.blackhole.BlackHoles.nearest(space,
                new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        Vec3 centre = hole.centre();
        // Along -x from the middle: the station restart pair uses +x.
        BlockPos from = BlockPos.containing(centre.add(-RELAY_RADII * hole.edge(), 0, 0));
        RelayOrbit orbit = new RelayOrbit();
        double drag = Config.SHIP_CLOUD_DRAG.get();
        around(space, orbit.chunks, new ChunkPos(from));
        helper.onEachTick(() -> {
            if (orbit.phase == 0 || orbit.phase == 4) {
                return;
            }
            orbit.ticks++;
            if (orbit.ship == null || orbit.ship.isRemoved()) {
                if (orbit.lostAt < 0) {
                    orbit.lostAt = orbit.ticks;
                    orbit.lostVelocity = new Vector3d(orbit.lastVelocity);
                    orbit.ship = null;
                }
                // Lost: two seconds on, load the chunks where it was last seen and look for it there.
                int since = orbit.ticks - orbit.lostAt;
                if (orbit.phase == 2 && since == 40) {
                    orbit.phase = 3;
                    around(space, orbit.chunks, new ChunkPos(BlockPos.containing(orbit.lastSeen)));
                } else if (orbit.phase == 3) {
                    var found = nearest(space, BlockPos.containing(orbit.lastSeen));
                    if (found != null) {
                        var at = found.logicalPose().position();
                        if (orbit.lastSeen.distanceTo(new Vec3(at.x, at.y, at.z)) < 24) {
                            orbit.ship = found;
                            orbit.backAt = orbit.ticks;
                        }
                    }
                }
                return;
            }
            var at = orbit.ship.logicalPose().position();
            orbit.lastSeen = new Vec3(at.x, at.y, at.z);
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(orbit.ship).getLinearVelocity(orbit.lastVelocity);
            if (orbit.backAt >= 0) {
                // Three ticks on: the layer gives its speed back in the physics step after the tick it is first seen.
                if (orbit.ticks == orbit.backAt + 3) {
                    orbit.backSpeed = orbit.lastVelocity.length();
                    orbit.phase = 4;
                }
                around(space, orbit.chunks, new ChunkPos(BlockPos.containing(at.x, at.y, at.z)));
                return;
            }
            if (orbit.phase == 1) {
                orbit.radius.add(Math.sqrt(Math.pow(at.x - centre.x, 2) + Math.pow(at.z - centre.z, 2)));
                orbit.speed.add(orbit.lastVelocity.length());
                if (orbit.ticks % 20 == 0 && orbit.relay != null && !orbit.relay.isRemoved()) {
                    orbit.relay.energy().receiveEnergy(Integer.MAX_VALUE, false);
                }
                if (orbit.ticks % 20 == 10 && orbit.relay != null) {
                    // Ten ticks after a charge a Relay that runs holds its buffer less ten ticks' use: one that used nothing has stopped ticking.
                    orbit.checks++;
                    if (orbit.relay.energy().getEnergyStored() >= orbit.relay.energyCapacity()) {
                        orbit.idle++;
                    }
                    if (orbit.ticks % 400 == 10) {
                        VoidReclaimer.LOGGER.info("Relay orbit bench, lit {} ticks: the Relay holds {} FE ten ticks after a charge (one that runs holds {}); deck at {}",
                                orbit.ticks, orbit.relay.energy().getEnergyStored(), orbit.relay.energyCapacity() - 10 * orbit.relay.energyPerTick(),
                                BlockPos.containing(at.x, at.y, at.z).toShortString());
                    }
                }
                if (orbit.ticks >= RELAY_LAPS * orbit.lapTicks) {
                    orbit.phase = 2;
                    orbit.darkAt = orbit.ticks;
                    double[] radii = range(orbit.radius);
                    double[] speeds = range(orbit.speed);
                    VoidReclaimer.LOGGER.info("Relay orbit bench, lit: {} ticks, a lap of {}: radius {} to {} of {}, speed {} to {} of {}", orbit.radius.size(), orbit.lapTicks,
                            String.format(Locale.ROOT, "%.2f", radii[0]), String.format(Locale.ROOT, "%.2f", radii[1]), String.format(Locale.ROOT, "%.2f", orbit.ring),
                            String.format(Locale.ROOT, "%.3f", speeds[0]), String.format(Locale.ROOT, "%.3f", speeds[1]), String.format(Locale.ROOT, "%.3f", orbit.circular));
                }
            } else if (orbit.phase == 2 && (orbit.ticks - orbit.darkAt) % 40 == 0) {
                // Left to run dark: what keeps the deck loaded, if anything does.
                int cx = BlockPos.containing(at.x, at.y, at.z).getX() >> 4;
                int cz = BlockPos.containing(at.x, at.y, at.z).getZ() >> 4;
                orbit.darkLines.add(String.format(Locale.ROOT, "dark %d ticks: Relay %s, lit %s, %d FE; deck at %.0f %.0f %.0f, its chunk loaded %s, %d chunks forced in the level",
                        orbit.ticks - orbit.darkAt, orbit.relay == null ? "gone" : orbit.relay.isRemoved() ? "removed" : "there", orbit.relay != null && orbit.relay.isLit(),
                        orbit.relay == null ? -1 : orbit.relay.energy().getEnergyStored(), at.x, at.y, at.z, space.getChunkSource().hasChunk(cx, cz), space.getForcedChunks().size()));
                if (orbit.relay != null) {
                    BlockPos relayAt = orbit.relay.getBlockPos();
                    var live = space.getBlockEntity(relayAt);
                    orbit.darkLines.set(orbit.darkLines.size() - 1, orbit.darkLines.get(orbit.darkLines.size() - 1) + String.format(Locale.ROOT,
                            "; Relay at %s: the level's own %s%s, ticks blocks there %s, its chunk loaded %s, same level %s",
                            relayAt.toShortString(), live == orbit.relay ? "is it" : live == null ? "is nothing" : "is another",
                            live instanceof com.voidreclaimer.link.RelayBlockEntity other && other != orbit.relay ? " (" + other.energy().getEnergyStored() + " FE, lit " + other.isLit() + ")" : "",
                            space.shouldTickBlocksAt(relayAt), space.getChunkSource().hasChunk(relayAt.getX() >> 4, relayAt.getZ() >> 4), orbit.relay.getLevel() == space));
                }
                VoidReclaimer.LOGGER.info("Relay orbit bench, {}", orbit.darkLines.get(orbit.darkLines.size() - 1));
                if (orbit.ticks - orbit.darkAt >= 600) {
                    // Never lost: end here with what was seen, rather than at the timeout with nothing.
                    orbit.phase = 4;
                }
            }
        });
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, from);
            AeronauticsGameTests.command(server, space, from, "fill " + (from.getX() - 1) + " " + from.getY() + " " + (from.getZ() - 1) + " "
                    + (from.getX() + 1) + " " + from.getY() + " " + (from.getZ() + 1) + " minecraft:iron_block");
            AeronauticsGameTests.command(server, space, from, "setblock " + from.getX() + " " + (from.getY() + 1) + " " + from.getZ() + " void_reclaimer:relay");
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, from, "sable assemble connected " + from.getX() + " " + from.getY() + " " + from.getZ());
                AeronauticsGameTests.nameShip(server, space, from);
                var ship = nearest(space, from);
                helper.assertTrue(ship != null, "no deck was assembled");
                for (BlockPos pos : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                    if (space.getBlockEntity(pos) instanceof com.voidreclaimer.link.RelayBlockEntity relay) {
                        orbit.relay = relay;
                    }
                }
                helper.assertTrue(orbit.relay != null, "no Relay aboard the deck");
                orbit.relay.energy().receiveEnergy(Integer.MAX_VALUE, false);
                helper.startSequence().thenWaitUntil(() -> helper.assertTrue(orbit.relay.isLit(), "the Relay did not light up")).thenExecuteAfter(2, () -> {
                    // From here only the Relay's ticket keeps the deck loaded.
                    for (long chunk : orbit.chunks.forced) {
                        space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
                    }
                    orbit.chunks.forced.clear();
                    // A level with no player and no forced chunk stops ticking block entities after 300 ticks (ServerLevel.tick), the Relay's
                    // with them, and Sable's tickets don't count: one chunk far off the orbit is held forced so the level goes on ticking.
                    ChunkPos awake = new ChunkPos(BlockPos.containing(centre.add(2_000, 0, 0)));
                    space.setChunkForced(awake.x, awake.z, true);
                    orbit.chunks.forced.add(awake.toLong());
                    Config.SHIP_CLOUD_DRAG.set(0.0);
                    var middle = ship.logicalPose().position();
                    double out = Math.sqrt(Math.pow(middle.x - centre.x, 2) + Math.pow(middle.z - centre.z, 2));
                    orbit.circular = com.voidreclaimer.space.OrbitMath.circularSpeed(hole.strength(), out);
                    orbit.lapTicks = (int) Math.ceil(2 * Math.PI * out / orbit.circular * 20);
                    orbit.ring = RELAY_RADII * hole.edge();
                    com.voidreclaimer.debug.DebugAttractor.launch(ship, new Vec3(0, 0, orbit.circular));
                    orbit.ship = ship;
                    orbit.phase = 1;
                }).thenWaitUntil(() -> helper.assertTrue(orbit.phase == 4, "the deck did not come back where it was lost (phase " + orbit.phase + ", lost at "
                        + orbit.lostAt + ", dark from " + orbit.darkAt + ")")).thenExecute(() -> {
                    Config.SHIP_CLOUD_DRAG.set(drag);
                    double[] radii = range(orbit.radius);
                    double[] speeds = range(orbit.speed);
                    double ring = RELAY_RADII * hole.edge();
                    String facts = String.format(Locale.ROOT, "%s of edge %.1f, a circle of %.1f at %.3f b/s, a lap of %d ticks: over %d ticks on its Relay alone the radius ran"
                                    + " %.2f to %.2f and the speed %.3f to %.3f; left dark at tick %d, lost at %d going %.3f b/s, back at %d going %.3f b/s", hole.kindId(), hole.edge(),
                            ring, orbit.circular, orbit.lapTicks, orbit.radius.size(), radii[0], radii[1], speeds[0], speeds[1], orbit.darkAt, orbit.lostAt,
                            orbit.lostVelocity == null ? -1.0 : orbit.lostVelocity.length(), orbit.backAt, orbit.backSpeed);
                    VoidReclaimer.LOGGER.info("Relay orbit bench: {}", facts);
                    if (orbit.ship != null && !orbit.ship.isRemoved()) {
                        AeronauticsGameTests.removeShip(server, space, from);
                    }
                    for (long chunk : orbit.chunks.forced) {
                        space.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
                    }
                    helper.assertTrue(orbit.checks > 0 && orbit.idle == 0, "the Relay stopped using its energy while lit, at " + orbit.idle + " of " + orbit.checks
                            + " checks: " + facts);
                    helper.assertTrue(orbit.darkAt >= RELAY_LAPS * orbit.lapTicks && (orbit.lostAt < 0 || orbit.lostAt > orbit.darkAt), "the deck was lost while its Relay was lit: " + facts);
                    helper.assertTrue(radii[0] > 0.95 * ring && radii[1] < 1.05 * ring, "on its Relay alone the orbit's radius strayed over 5%: " + facts);
                    helper.assertTrue(speeds[0] > 0.99 * orbit.circular && speeds[1] < 1.01 * orbit.circular, "on its Relay alone the orbit's speed strayed over 1%: " + facts);
                    helper.assertTrue(orbit.lostAt >= 0, "the deck stayed loaded for 600 ticks after its Relay was left to run dark: " + facts + "; " + orbit.darkLines);
                    helper.assertTrue(Math.abs(orbit.backSpeed - orbit.lostVelocity.length()) < 0.01 * orbit.lostVelocity.length(),
                            "the deck the dark Relay let go came back at the wrong speed: " + facts);
                    helper.succeed();
                });
            });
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
