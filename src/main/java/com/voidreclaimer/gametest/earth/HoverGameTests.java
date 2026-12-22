package com.voidreclaimer.gametest.earth;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightPhysics;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ServerFlightHandler;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Hover flight on ruined Earth: which bodies fly, what hovering costs, and when falling hurts. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HoverGameTests {
    private static final int TICKS = 40;

    private HoverGameTests() {}

    private static void tick(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.doTick();
        }
    }

    private static void setEnergy(ServerPlayer player, float energy, boolean lowPower) {
        EnergyData old = player.getData(ModAttachments.ENERGY);
        player.setData(ModAttachments.ENERGY, new EnergyData(energy, old.capacity(), lowPower));
    }

    private static float energy(ServerPlayer player) {
        return player.getData(ModAttachments.ENERGY).energy();
    }

    private static void setDampener(ServerPlayer player, boolean on) {
        player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withDampener(on));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void bodiesFlyOnThrustersWithWeightOnRuinedEarth(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, 8.5, 120, 8.5);
        try {
            helper.assertTrue(Handling.of(player).thrust() > 0.0, "the starter body has no thrust");
            helper.assertTrue(ThrusterFlight.isActive(player), "a body with thrust does not fly on Earth");
            double expected = player.getAttributeValue(Attributes.GRAVITY) * Config.HOVER_WEIGHT_FACTOR.get();
            helper.assertTrue(expected > 0.0 && Math.abs(ThrusterFlight.weight(player) - expected) < 1.0E-9,
                    "weight is not gravity times the factor: " + ThrusterFlight.weight(player));
            // Creative keeps vanilla flight, as in deep space.
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            helper.assertFalse(ThrusterFlight.isActive(player), "a creative player was put on thrusters");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void hoveringCostsTheShareOfThrustSpentOnWeight(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, 8.5, 120, 40.5);
        try {
            // The server simulates vanilla gravity on this fake player (a real one is moved by its client), and the
            // fall would cost braking energy: keep it still so only the hover cost is measured.
            player.setNoGravity(true);
            tick(player, 20);
            // The same minute with the dampener off costs no hover energy, so the difference is the hover cost.
            setDampener(player, false);
            setEnergy(player, 50f, false);
            tick(player, TICKS);
            float without = 50f - energy(player);

            setDampener(player, true);
            setEnergy(player, 50f, false);
            tick(player, TICKS);
            float with = 50f - energy(player);

            double share = FlightPhysics.hoverShare(Handling.of(player), ThrusterFlight.weight(player), true, true);
            helper.assertTrue(share > 0.0 && share <= 1.0, "no hover share: " + share);
            double expected = Config.THRUST_ENERGY_COST.get() * share * TICKS / FlightStats.TICKS_PER_SECOND
                    * com.voidreclaimer.body.Bodies.stats(player).energyUse();
            helper.assertTrue(Math.abs((with - without) - expected) < 0.05 * expected + 0.01,
                    "hover cost " + (with - without) + " expected " + expected + " (share " + share + ", with " + with + ", without " + without
                            + ", weight " + ThrusterFlight.weight(player) + ", stats " + Handling.of(player) + ")");
            helper.assertTrue(ServerFlightHandler.hoverShare(player) == share, "the server and the physics disagree on the share");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void controlledLandingsAreSafeAndFreeFallsHurt(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, 8.5, 120, 72.5);
        try {
            setEnergy(player, 50f, false);
            setDampener(player, true);
            helper.assertTrue(fall(player).isCanceled(), "a controlled landing (power on, dampener on) hurt");

            setDampener(player, false);
            helper.assertFalse(fall(player).isCanceled(), "a free fall with the dampener off did not hurt");

            setDampener(player, true);
            setEnergy(player, 0f, true);
            helper.assertFalse(fall(player).isCanceled(), "a fall in low power mode did not hurt");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    private static LivingFallEvent fall(ServerPlayer player) {
        return NeoForge.EVENT_BUS.post(new LivingFallEvent(player, 12f, 1f));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void onlyBodiesWithLegsWalkUntilTheirThrustersAreEngaged(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, 8.5, 120, 104.5);
        try {
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
            helper.assertTrue(Bodies.walks(player), "the Mech preset does not walk");
            helper.assertTrue(Handling.of(player).thrust() > 0.0, "the Mech preset has no thrust");
            helper.assertFalse(ThrusterFlight.isActive(player), "a Mech that has not engaged is on thrusters");
            player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE.withEngaged(true));
            helper.assertTrue(ThrusterFlight.isActive(player), "an engaged Mech is not on thrusters");
            player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);
            helper.assertFalse(ThrusterFlight.isActive(player), "a disengaged Mech is on thrusters");

            // Everything else flies all the time, engaged or not.
            for (var chassis : java.util.List.of(BuiltinBodies.DRONE, TestBodies.FREIGHTER)) {
                Bodies.store(player, TestBodies.of(helper, chassis, true));
                helper.assertFalse(Bodies.walks(player), chassis.location() + " walks");
                helper.assertTrue(ThrusterFlight.isActive(player), chassis.location() + " is not on thrusters on Earth");
            }
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMechAlwaysFliesInZeroG(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 25_000.5, 80, 0.5);
        try {
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
            helper.assertTrue(Bodies.walks(player), "the Mech preset does not walk");
            helper.assertTrue(ThrusterFlight.isActive(player), "a Mech in deep space is not on thrusters without engaging");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * Ties whole bodies to the config default: at the default weight factor each of these can hold itself up
     * and has thrust left to steer. (The leviathan, with a tenth of the others' thrust per mass, is deliberately not asked.)
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void everyPlayerBodyCanHoverAtTheDefaultWeight(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 27_000.5, 80, 0.5);
        try {
            double weight = Attributes.GRAVITY.value().getDefaultValue() * Config.HOVER_WEIGHT_FACTOR.getDefault();
            for (var chassis : java.util.List.of(BuiltinBodies.DRONE, BuiltinBodies.MECH, BuiltinBodies.COLOSSUS, TestBodies.FREIGHTER, TestBodies.SKIFF)) {
                for (boolean full : new boolean[] {false, true}) {
                    Bodies.store(player, TestBodies.of(helper, chassis, full));
                    double acceleration = Handling.of(player).acceleration();
                    helper.assertTrue(acceleration > weight, chassis.location().getPath() + " (full=" + full + ") cannot hover at the default weight: "
                            + acceleration + " <= " + weight);
                    helper.assertTrue(FlightPhysics.hoverShare(Handling.of(player), weight, true, true) < 1.0,
                            chassis.location().getPath() + " spends all its thrust on weight");
                }
            }
            // The numbers the comment of hoverWeightFactor gives, which the player reads in the config screen.
            java.util.Map.of(BuiltinBodies.DRONE, "Drone 0.015", BuiltinBodies.MECH, "Mech 0.023", BuiltinBodies.COLOSSUS, "Colossus 0.016").forEach((chassis, words) -> {
                Bodies.store(player, Bodies.preset(chassis, true));
                double said = Double.parseDouble(words.substring(words.indexOf(' ') + 1));
                double is = Handling.of(player).acceleration();
                helper.assertTrue(Math.abs(is - said) < 0.0006, "the comment says " + words + ", and a full one has " + is);
                String comment = Config.HOVER_WEIGHT_FACTOR.getSpec().getComment();
                helper.assertTrue(comment.contains(words), "the comment does not say " + words + ": " + comment);
            });
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A server with {@code allow-flight} off (a dedicated server's default) kicks a player who floats longer than its gravity allows; a body
     * hovering on its thrusters on Earth is never kicked ({@code FlyingKickMixin}), and the limit stays vanilla's for one that is not.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyOnItsThrustersIsNeverKickedForFlying(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, 8.5, 120, 136.5);
        try {
            ServerGamePacketListenerImplAccessor connection = (ServerGamePacketListenerImplAccessor) player.connection;
            helper.assertTrue(ThrusterFlight.isActive(player), "the starter body does not fly on Earth");
            helper.assertValueEqual(connection.void_reclaimer$maxFlyingTicks(player), Integer.MAX_VALUE, "ticks a hovering body may float");
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            helper.assertFalse(ThrusterFlight.isActive(player), "a creative player is on thrusters");
            helper.assertValueEqual(connection.void_reclaimer$maxFlyingTicks(player), 80, "vanilla's limit off thrusters, at Earth's gravity");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * Nobody in deep space is kicked for floating (deep-space-no-float-kick): there a field pulls any way, so vanilla's count of moves
     * not going down means nothing; a body off its thrusters under a field's pull was kicked in the rock orbit scene on a dedicated server.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyInDeepSpaceIsNeverKickedForFloating(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 8.5, 120, 136.5);
        try {
            ServerGamePacketListenerImplAccessor connection = (ServerGamePacketListenerImplAccessor) player.connection;
            // Off its thrusters and under a pull it could stand under, as a held body or one coasting in a rock's field is.
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            helper.assertFalse(ThrusterFlight.isActive(player), "a creative player is on thrusters");
            var gravity = player.getAttribute(Attributes.GRAVITY);
            gravity.removeModifier(com.voidreclaimer.space.ZeroGravity.GRAVITY_MODIFIER_ID);
            helper.assertTrue(player.getGravity() > 0.07, "the player still has no gravity: " + player.getGravity());
            helper.assertValueEqual(connection.void_reclaimer$maxFlyingTicks(player), Integer.MAX_VALUE, "ticks a body in deep space may float");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
