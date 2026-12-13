package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.debug.OrbitBurn;
import com.voidreclaimer.debug.OrbitScene;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3dc;

/**
 * A body in an orbiting deck's frame, idle with its dampener on, stays where it is on the deck (frame-tidal-hold, the owner's report of
 * 2026-12-12 on {@code scene orbit launch}): the deck falls by the pull at its middle, the body feels the pull where it is, and the
 * difference, the tide, is held by the dampener ({@code ThrusterFlight.step}) instead of creeping the body off at blocks a minute.
 * A batch of its own: it builds round a real hole another test may fly near.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class BlackHoleFrameTideGameTests {
    private BlackHoleFrameTideGameTests() {}

    /** Blocks off the deck's middle along the line to the hole, either way, and above it. */
    private static final double OFF = 5;
    private static final double UP = 3;
    /** Ticks after the burn ends before the bodies are put out, so the frame's speed reading has a full window of the orbit. */
    private static final int SETTLE_TICKS = 30;
    /** Ticks the bodies float: 15 s, over a third of a lap. */
    private static final int FLOAT_TICKS = 300;
    /**
     * The most a held body may move from its place on the deck, in blocks: they moved under 0.05; with the whole pull added after the step,
     * unbraked, they wandered a block (a tick's fall ahead of the deck, round a lap) and the tide (about 0.27 b/s² 5 blocks in or out) crept them.
     */
    private static final double MOST_OFF = 0.25;
    /**
     * How far above the deck the body with its dampener off starts: clear of the deck's Gravity Generator (every scene deck has one since
     * 2026-12-12, its field {@link OrbitScene#FIELD} blocks round it), which it would fall in, as it should.
     */
    private static final double UP_FREE = 24;
    /** Ticks that body is watched: the tide swings it toward the deck's plane, and in 120 ticks it is still 13 blocks up, out of the field. */
    private static final int FREE_TICKS = 120;
    /**
     * The most that body may move from its place in the deck's coordinates: the tide's swing toward the deck's plane, its height times one less
     * the cosine of the orbit's angular speed times the time (10.6 blocks), and a block; one that did not fall with the deck would fall
     * 30 blocks behind it in that time.
     */
    private static double mostSwing(BlackHoles.Hole hole, double radius) {
        double omega = Math.sqrt(hole.strength() / (radius * radius * radius));
        return UP_FREE * (1 - Math.cos(omega * FREE_TICKS / 20.0)) + 1.0;
    }

    /**
     * Once the launch deck is in orbit ({@link OrbitScene#LAUNCH_EDGES} edges out, the owner's scene), three idle bodies with their
     * dampeners on, {@link #OFF} blocks toward the hole, away from it and straight above the middle, each {@link #UP} above the deck, flown
     * each tick by their own flight step as a client flies them, stay within {@link #MOST_OFF} blocks of their place in the deck's own
     * coordinates for {@link #FLOAT_TICKS} ticks; a fourth above the middle with its dampener off falls with the deck, the tide alone moving
     * it, within {@link #mostSwing} over {@link #FREE_TICKS} ticks from {@link #UP_FREE} above.
     */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "hole_frame_tide")
    public static void idleBodiesInAnOrbitingDecksFrameStayWhereTheyAre(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        BlackHoles.Hole hole = OrbitScene.nearestSmall(space, spawn);
        helper.assertTrue(hole != null, "no small black hole within " + OrbitScene.HOLE_SEARCH_REGIONS + " regions of spawn");
        Vec3 c = hole.centre();
        int radius = (int) Math.round(OrbitScene.LAUNCH_EDGES * hole.edge());
        List<long[]> forced = force(space, BlockPos.containing(c), radius + 24);
        String[] names = {"toward the hole", "away from the hole", "above the middle", "above the middle, dampener off"};
        ServerPlayer[] bodies = new ServerPlayer[names.length];
        for (int i = 0; i < bodies.length; i++) {
            bodies[i] = TestPlayers.survivalInDeepSpace(helper, c.x + radius, c.y + 40 + 3 * i, c.z);
        }
        ServerSubLevel[] deck = new ServerSubLevel[1];
        long[] burnedAt = {-1};
        Vec3[] places = new Vec3[names.length];
        Vec3[] speeds = new Vec3[names.length];
        double[] mostOff = new double[names.length];
        int[] floated = {-1};
        Runnable tidy = () -> {
            for (ServerPlayer body : bodies) {
                TestPlayers.remove(body);
            }
            OrbitScene.removeAll(space, OrbitScene.LAUNCH_PREFIX);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        // At the test's top level, so it runs every tick.
        helper.onEachTick(() -> {
            ServerSubLevel ship = deck[0];
            if (ship == null) {
                return;
            }
            if (ship.isRemoved()) {
                deck[0] = null;
                tidy.run();
                helper.fail("the deck was removed");
                return;
            }
            if (burnedAt[0] < 0) {
                OrbitBurn.Ended ended = OrbitBurn.ended(ship.getUniqueId());
                if (ended != null) {
                    if (!ended.reached()) {
                        deck[0] = null;
                        tidy.run();
                        helper.fail("the burn did not end in orbit: " + ended);
                        return;
                    }
                    burnedAt[0] = space.getGameTime();
                }
                return;
            }
            Vector3dc at = ship.logicalPose().position();
            Vec3 middle = new Vec3(at.x(), at.y(), at.z());
            if (floated[0] < 0) {
                if (space.getGameTime() - burnedAt[0] < SETTLE_TICKS) {
                    return;
                }
                Vec3 out = middle.subtract(c).multiply(1, 0, 1).normalize();
                Vec3[] offsets = {out.scale(-OFF), out.scale(OFF), Vec3.ZERO, Vec3.ZERO};
                for (int i = 0; i < bodies.length; i++) {
                    ServerPlayer body = bodies[i];
                    body.setData(ModAttachments.ENERGY, new EnergyData(50f, body.getData(ModAttachments.ENERGY).capacity(), false));
                    body.setData(ModAttachments.FLIGHT_SETTINGS, FlightSettings.DEFAULT.withDampener(i < 3));
                    Vec3 centre = middle.add(offsets[i]).add(0, i < 3 ? UP : UP_FREE, 0);
                    body.setPos(centre.x, centre.y - body.getBbHeight() / 2.0, centre.z);
                    // Taken off the deck, as a body that stood on it and flew up: Sable counts it as on the deck for this one tick.
                    var tracked = Aboard.trackedBy;
                    Aboard.trackedBy = player -> player == body ? ship : tracked.apply(player);
                    try {
                        ShipFrame.tick(body);
                    } finally {
                        Aboard.trackedBy = tracked;
                    }
                    ShipFrame.tick(body);
                    if (ShipFrame.ship(body) != ship) {
                        deck[0] = null;
                        tidy.run();
                        helper.fail("the body " + names[i] + " is not in the deck's frame: " + ShipFrame.readout(body) + " GRAV " + com.voidreclaimer.space.GravityAt.on(body) + " weight " + ThrusterFlight.weight(body));
                        return;
                    }
                    speeds[i] = ShipFrame.speed(body);
                }
                floated[0] = 0;
                return;
            }
            for (int i = 0; i < bodies.length; i++) {
                ServerPlayer body = bodies[i];
                ShipFrame.tick(body);
                // The client's flight, as the tick runs it: the step, then the move (nothing to hit up here).
                speeds[i] = ThrusterFlight.step(body, speeds[i], FlightInput.NONE);
                Vec3 feet = body.position().add(speeds[i]);
                body.setPos(feet.x, feet.y, feet.z);
                // Its place is taken after its first move: the deck went on a tick's travel (half a block) as the body was put out.
                Vec3 local = ship.logicalPose().transformPositionInverse(body.getBoundingBox().getCenter());
                if (places[i] == null) {
                    places[i] = local;
                }
                if (i < 3 || floated[0] < FREE_TICKS) {
                    mostOff[i] = Math.max(mostOff[i], local.distanceTo(places[i]));
                }
            }
            if (++floated[0] < FLOAT_TICKS) {
                return;
            }
            deck[0] = null;
            StringBuilder facts = new StringBuilder();
            for (int i = 0; i < bodies.length; i++) {
                Vec3 relative = speeds[i].subtract(ShipFrame.speed(bodies[i])).scale(20);
                facts.append(String.format(Locale.ROOT, "%s%s: moved at most %.3f blocks, going %.3f b/s against the deck at the end", i == 0 ? "" : "; ",
                        names[i], mostOff[i], relative.length()));
            }
            VoidReclaimer.LOGGER.info("Frame tide: {} ticks at {} blocks round a hole of edge {}: {}", FLOAT_TICKS, radius, hole.edge(), facts);
            tidy.run();
            for (int i = 0; i < bodies.length; i++) {
                helper.assertTrue(mostOff[i] < (i < 3 ? MOST_OFF : mostSwing(hole, radius)), (i < 3 ? "an idle body with its dampener on did not stay put"
                        : "a body with its dampener off did not fall with the deck") + " in the orbiting deck's frame: " + facts);
            }
            helper.succeed();
        });
        // A while for the forced chunks to load, and with them any deck an earlier run left, which building takes away.
        helper.runAfterDelay(40, () -> {
            OrbitScene.buildLaunch(space, hole, OrbitScene.LAUNCH_EDGES);
            deck[0] = named(space, OrbitScene.LAUNCH_PREFIX + radius);
            if (deck[0] == null) {
                tidy.run();
                helper.fail("the scene built no deck " + OrbitScene.LAUNCH_PREFIX + radius);
            }
        });
    }

    /** Forces every chunk within {@code r} blocks of {@code centre} each way. */
    private static List<long[]> force(ServerLevel space, BlockPos centre, int r) {
        List<long[]> forced = new ArrayList<>();
        for (int cx = (centre.getX() - r) >> 4; cx <= (centre.getX() + r) >> 4; cx++) {
            for (int cz = (centre.getZ() - r) >> 4; cz <= (centre.getZ() + r) >> 4; cz++) {
                space.setChunkForced(cx, cz, true);
                forced.add(new long[] {cx, cz});
            }
        }
        return forced;
    }

    private static ServerSubLevel named(ServerLevel space, String name) {
        for (var sub : SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && name.equals(ship.getName())) {
                return ship;
            }
        }
        return null;
    }
}
