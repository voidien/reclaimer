package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.blackhole.BlackHoleGravity;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightReport;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.InteriorSpeedLimit;
import com.voidreclaimer.flight.ServerFlightHandler;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The speed limit near vessels ({@code flight/InteriorSpeedLimit}; the owner's answer of 2026-12-13, n1213a-q-interior-speed) through a
 * real body's flight step beside a real Sable deck: inside the deck's bounds thrust stops at {@code flight.interiorSpeedLimit} from the deck's
 * frame, a body arriving faster is braked at the dampener's rate, and the key, a limit of 0, the bounds and a rock's name each let it go.
 * The flight step runs on the client in play; here it runs on a test player, with the frame given by a carry ({@link ShipFrame#carried}),
 * so the deck seems to go 6 b/s without moving.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InteriorSpeedGameTests {
    private static final String BATCH = "interior_speed_limit";
    private static final int TICKS = 200;
    private static final FlightInput FORWARD = FlightInput.of(true, false, false, false, false, false);

    private InteriorSpeedGameTests() {}

    @AfterBatch(batch = BATCH)
    public static void putTheLimitBack(ServerLevel level) {
        Config.INTERIOR_SPEED_LIMIT.set(Config.INTERIOR_SPEED_LIMIT.getDefault());
        InteriorSpeedLimit.wanted = player -> true;
    }

    /** The speed from the frame after {@link #TICKS} steps with W held, from rest in the frame. */
    private static double thrustFor(ServerPlayer player, Vec3 frame) {
        Vec3 velocity = frame;
        for (int i = 0; i < TICKS; i++) {
            velocity = ThrusterFlight.step(player, velocity, FORWARD);
        }
        return velocity.subtract(frame).length();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void thrustInsideAVesselStopsAtTheLimitFromIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(1_213_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> {});
            // Sable puts a new ship's world bounds in place on its next ticks.
            helper.runAfterDelay(5, () -> inside(helper, space, at, deck));
        });
    }

    private static void inside(GameTestHelper helper, ServerLevel space, BlockPos at, HeldDecks.Deck deck) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5);
        try {
            player.setData(ModAttachments.ENERGY, new EnergyData(50f, player.getData(ModAttachments.ENERGY).capacity(), false));
            player.setYRot(0f);
            player.setXRot(0f);
            helper.assertTrue(DustField.of(space).sample(player.getBoundingBox().getCenter()).density() <= 0.0, "the spot is in a dust cloud");
            helper.assertTrue(BlackHoleGravity.perTick(player).lengthSqr() == 0.0, "a black hole pulls at the spot");
            Vec3 frame = new Vec3(0.3, 0.0, 0.0);
            ShipFrame.carried(player, deck.ship().getUniqueId(), frame);
            FlightStats stats = Handling.of(player);
            double limit = InteriorSpeedLimit.limitPerTick();
            String facts = String.format(Locale.ROOT, "limit %.3f, top %.3f, thrust %.4f, brake %.4f a tick; %s", limit, stats.maxSpeed(),
                    stats.acceleration(), stats.brakeDeceleration(), ShipFrame.readout(player));
            helper.assertTrue(Math.abs(limit - 4.0 / FlightStats.TICKS_PER_SECOND) < 1e-12, "the default limit is not 4 b/s: " + facts);
            helper.assertTrue(stats.maxSpeed() > 2.0 * limit && stats.acceleration() > 0.0, "the body is too slow to test the limit: " + facts);
            helper.assertTrue(InteriorSpeedLimit.around(player) == deck.ship(), "the body is not inside the deck's bounds: " + facts);

            double held = thrustFor(player, frame);
            helper.assertTrue(Math.abs(held - limit) < 1e-9, "thrust inside the deck's bounds went " + held + " from it, not the limit: " + facts);
            helper.assertTrue(InteriorSpeedLimit.holding(player), "the HUD's word would not show the limit holding: " + facts);
            String said = String.join("\n", FlightReport.lines(player));
            helper.assertTrue(said.contains("Speed limit near vessels, by the server's frame: applies"), "debug flight does not say it applies:\n" + said);

            player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withDampener(false));
            Vec3 fast = frame.add(0.0, 0.0, 0.5);
            double braked = ThrusterFlight.step(player, fast, FlightInput.NONE).subtract(frame).length();
            helper.assertTrue(Math.abs(braked - (0.5 - stats.brakeDeceleration())) < 1e-9,
                    "a body coming in at 10 b/s with the dampener off went " + braked + " a tick after, not one brake less: " + facts);
            player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withDampener(true));

            InteriorSpeedLimit.wanted = body -> false;
            double keyOff = thrustFor(player, frame);
            InteriorSpeedLimit.wanted = body -> true;
            helper.assertTrue(keyOff > 1.5 * limit, "with the key off thrust still stopped at " + keyOff + ": " + facts);

            Config.INTERIOR_SPEED_LIMIT.set(0.0);
            double none = thrustFor(player, frame);
            Config.INTERIOR_SPEED_LIMIT.set(Config.INTERIOR_SPEED_LIMIT.getDefault());
            helper.assertTrue(none > 1.5 * limit, "with a limit of 0 thrust still stopped at " + none + ": " + facts);

            String name = deck.ship().getName();
            deck.ship().setName(DriftingRocks.NAME);
            boolean rockAround = InteriorSpeedLimit.around(player) != null;
            deck.ship().setName(name);
            helper.assertTrue(!rockAround, "a drifting rock's bounds count as a vessel's: " + facts);

            player.setPos(at.getX() + 8.5, at.getY() + 1.0, at.getZ() + 0.5);
            helper.assertTrue(ShipFrame.ship(player) == deck.ship() && InteriorSpeedLimit.around(player) == null,
                    "eight blocks off the deck the frame went, or the body still counts as inside: " + ShipFrame.readout(player));
            double outside = thrustFor(player, frame);
            helper.assertTrue(outside > 1.5 * limit, "outside the deck's bounds thrust still stopped at " + outside + ": " + facts);
            helper.succeed();
        } finally {
            putTheLimitBack(space);
            deck.remove(space);
            TestPlayers.remove(player);
        }
    }

    /**
     * The limit braking a body down to it costs energy as the dampener's brake (the owner's answer of 2026-12-13,
     * n1213a-q-interior-speed-energy): once a tick where both brake, on top of thrust while thrust is held, and nothing at the limit, for a
     * player whose client does not want it, or outside the vessel's bounds.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void limitBrakingChargesLikeTheDampenersBrake(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(1_214_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> charged(helper, at, deck, space));
        });
    }

    private static void charged(GameTestHelper helper, BlockPos at, HeldDecks.Deck deck, ServerLevel space) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5);
        try {
            ShipFrame.carried(player, deck.ship().getUniqueId(), new Vec3(0.3, 0.0, 0.0));
            helper.assertTrue(InteriorSpeedLimit.around(player) == deck.ship(), "the body is not inside the deck's bounds: " + ShipFrame.readout(player));
            double use = Bodies.stats(player).energyUse();
            double brake = Config.BRAKE_ENERGY_COST.get() / FlightStats.TICKS_PER_SECOND * use;
            double thrust = Config.THRUST_ENERGY_COST.get() / FlightStats.TICKS_PER_SECOND * use;
            double limit = InteriorSpeedLimit.limitPerTick();
            double fast = 0.5;
            FlightInput still = FlightInput.NONE.withSpeedLimit(true);
            FlightInput pushing = FORWARD.withSpeedLimit(true);

            expect(helper, player, false, still, fast, brake, "braked by the limit alone, dampener off");
            expect(helper, player, true, still, fast, brake, "braked by the limit and the dampener at once");
            expect(helper, player, false, pushing, fast, thrust + brake, "thrusting while the limit brakes");
            expect(helper, player, false, still, limit, 0.0, "riding at the limit, dampener off");
            expect(helper, player, false, pushing, limit, thrust, "thrusting at the limit");
            expect(helper, player, false, FlightInput.NONE, fast, 0.0, "fast, with the limit not wanted, dampener off");
            expect(helper, player, false, FORWARD, fast, thrust, "thrusting fast, with the limit not wanted");

            player.setPos(at.getX() + 8.5, at.getY() + 1.0, at.getZ() + 0.5);
            expect(helper, player, false, still, fast, 0.0, "fast outside the deck's bounds, dampener off");
            helper.succeed();
        } finally {
            putTheLimitBack(space);
            deck.remove(space);
            TestPlayers.remove(player);
        }
    }

    /** One tick's charge at {@code speed} blocks a tick from the frame, against what it should be. */
    private static void expect(GameTestHelper helper, ServerPlayer player, boolean dampener, FlightInput input, double speed, double cost,
                               String what) {
        player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withDampener(dampener));
        player.setData(ModAttachments.FLIGHT_INPUT, input);
        player.setData(ModAttachments.ENERGY, new EnergyData(50f, player.getData(ModAttachments.ENERGY).capacity(), false));
        ServerFlightHandler.chargeEnergy(player, speed);
        double spent = 50.0 - player.getData(ModAttachments.ENERGY).energy();
        helper.assertTrue(Math.abs(spent - cost) < 1e-4, String.format(Locale.ROOT, "%s: a tick cost %.5f energy, not %.5f", what, spent, cost));
    }
}
