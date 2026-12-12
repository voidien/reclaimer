package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.ship.Aboard;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A body that drifts on at a vessel's speed past the vessel's frame ({@code flight.shipFrameRange}) is judged by its own speed against that
 * drift, with no time limit (the play test's {@code mp-sable-carried-pullback}: the server, whose copy of the vessel is ahead of the client's,
 * dropped the frame first and the speed check pulled back a client still flying in it). Moving faster than the drift is still pulled back.
 * Each tick the test puts the player where its client would have it and runs its server tick, as {@code FlightGameTests} does.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipDriftGameTests {
    /**
     * The deck's speed, in tops a tick: four times the body's own top speed, which the speed check would never take in the world, and fast
     * enough that stopping dead off it is more than the check's slack allows (a quarter of the carry, {@code ServerFlightHandler.SHIP_SLACK}).
     */
    private static final double DECK_TOPS = 4.0;
    /** How much faster than its drift the second test's player goes, in tops a tick: past the check's allowance within one window. */
    private static final double FASTER_TOPS = 6.0;
    /** The speed check's window, in ticks ({@code ServerFlightHandler.WINDOW_TICKS}). */
    private static final int WINDOW = 20;
    /** How long after the frame goes the player drifts on, in ticks: well past the speed check's window (20) and the ship-leave grace (10). */
    private static final int DRIFT_TICKS = 60;
    private static final int STOPPED_TICKS = 40;

    private ShipDriftGameTests() {}

    /** A player that drifts on at the deck's speed past its frame for 3 s is not pulled back, nor when it stops dead after. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_drift")
    public static void aBodyDriftingOnAtAVesselsSpeedPastItsFrameIsNotPulledBack(GameTestHelper helper) {
        drift(helper, new BlockPos(407_000, 230, 3_000), DECK_TOPS, onAtTheDeck(0.0), (facts, pulledAt, dropAt) -> {
            helper.assertTrue(facts.startsWith("framed by the deck true"), "the deck never framed the player, so nothing drifted: " + facts);
            helper.assertTrue(dropAt >= 0, "the deck's frame never went: " + facts);
            helper.assertTrue(pulledAt < 0, "pulled back at tick " + pulledAt + ": " + facts);
        });
    }

    /** A player that goes faster than the deck's speed it carried off, once past its frame, is pulled back at the first window's check. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_drift")
    public static void aBodyGoingFasterThanTheVesselsSpeedItCarriedIsPulledBack(GameTestHelper helper) {
        drift(helper, new BlockPos(408_000, 230, 3_000), DECK_TOPS, onAtTheDeck(FASTER_TOPS), (facts, pulledAt, dropAt) -> {
            helper.assertTrue(dropAt >= 0, "the deck's frame never went: " + facts);
            helper.assertTrue(pulledAt > dropAt && pulledAt < dropAt + WINDOW, "a body " + FASTER_TOPS
                    + " tops a tick faster than its drift was not pulled back within a window of the frame going: " + facts);
        });
    }

    /**
     * Off a slow deck (1.5 times its top: a drift no slowing by its top speed could leave), a player whose client dropped the frame too and
     * flies straight back at its own top in the world is judged in the world, where that is its top, and not pulled back (the review's
     * must-fix: the drift had no end for it, and the window read 2.5 tops against the drift).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_drift")
    public static void aBodyFlyingBackAtItsTopOffASlowVesselIsNotPulledBack(GameTestHelper helper) {
        drift(helper, new BlockPos(406_000, 230, 3_000), SLOW_DECK_TOPS, state -> state.carry().normalize().scale(-state.top()), (facts, pulledAt, dropAt) -> {
            helper.assertTrue(facts.startsWith("framed by the deck true"), "the deck never framed the player, so nothing drifted: " + facts);
            helper.assertTrue(dropAt >= 0, "the deck's frame never went: " + facts);
            helper.assertTrue(pulledAt < 0, "pulled back at tick " + pulledAt + ": " + facts);
        });
    }

    /** The slow deck's speed, in tops a tick: under twice the top, where slowing off it by the top is out of a capped client's reach. */
    private static final double SLOW_DECK_TOPS = 1.5;

    /** After the frame goes: on at the deck's speed, plus {@code faster} tops a tick along it. */
    private static java.util.function.Function<State, Vec3> onAtTheDeck(double faster) {
        return state -> state.carry().add(state.carry().normalize().scale(faster * state.top()));
    }

    interface Verdict {
        void check(String facts, int pulledAt, int dropAt);
    }

    /**
     * A deck going up at {@code deckTops} times the body's top a tick, the player just inside the frame's range of it, flying with it and a
     * little outward until the frame goes; then the deck stops and the player moves by {@code after} of its first state (the deck's carry and
     * its top) each tick for {@link #DRIFT_TICKS}, then stops dead for {@link #STOPPED_TICKS}. Ends at the first pull back.
     */
    private static void drift(GameTestHelper helper, BlockPos pos, double deckTops, java.util.function.Function<State, Vec3> after, Verdict verdict) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            ServerPlayer probe = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 40, pos.getZ() + 0.5);
            double top = Handling.of(probe).maxSpeed();
            TestPlayers.remove(probe);
            Vec3 deckSpeed = new Vec3(0.0, deckTops * top * 20.0, 0.0);
            HeldDecks.setMoving(deck, 0.0, deckSpeed);
            helper.runAfterDelay(5, () -> {
                double range = com.voidreclaimer.Config.SHIP_FRAME_RANGE.get();
                var box = deck.ship().boundingBox();
                Vec3 start = new Vec3(box.maxX() + range - 1.0, (box.minY() + box.maxY()) / 2.0, (box.minZ() + box.maxZ()) / 2.0);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, start.x, start.y, start.z);
                var sables = Aboard.trackedBy;
                // Sable tracks the player on the deck for its first tick, as it did the play test's client: the deck becomes its frame.
                Aboard.trackedBy = who -> who == player ? deck.ship() : sables.apply(who);
                try {
                    player.doTick();
                } finally {
                    Aboard.trackedBy = sables;
                }
                Vec3 carry = ShipFrame.speed(player);
                String framed = String.format(Locale.ROOT, "framed by the deck %s, carried %.3f a tick (top %.3f)", ShipFrame.ship(player) == deck.ship(),
                        carry.length(), top);
                State first = new State(player.position(), carry, Vec3.ZERO, top, framed);
                step(helper, deck, player, new State(player.position(), carry, after.apply(first), top, framed), 0, verdict);
            });
        });
    }

    private record State(Vec3 at, Vec3 carry, Vec3 drift, double top, String framed) {}

    private static void step(GameTestHelper helper, HeldDecks.Deck deck, ServerPlayer player, State state, int tick, Verdict verdict) {
        helper.runAfterDelay(1, () -> {
            boolean framed = ShipFrame.ship(player) != null;
            int dropped = framed ? -1 : droppedAt(player, tick);
            Vec3 move;
            if (framed) {
                // With the deck, and a quarter of the top outward: out of the frame's range in a few ticks.
                move = state.carry().add(state.top() * 0.25, 0.0, 0.0);
            } else {
                move = tick - dropped < DRIFT_TICKS ? state.drift() : Vec3.ZERO;
            }
            Vec3 next = state.at().add(move);
            player.setPos(next.x, next.y, next.z);
            player.doTick();
            boolean pulled = player.position().distanceTo(next) > 1.0E-6;
            boolean over = !framed && tick - dropped >= DRIFT_TICKS + STOPPED_TICKS;
            if (pulled || over || tick > 200) {
                String facts = String.format(Locale.ROOT, "%s; the frame went at tick %d; at tick %d %s, %.2f off where it went", state.framed(), dropped, tick,
                        pulled ? "pulled back" : "not pulled back", player.position().distanceTo(next));
                VoidReclaimer.LOGGER.info("SHIP drift: {}", facts);
                DROPS.remove(player);
                TestPlayers.remove(player);
                deck.remove(helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE));
                verdict.check(facts, pulled ? tick : -1, dropped);
                helper.succeed();
                return;
            }
            if (!framed && dropped == tick) {
                // The frame went this tick: the deck stops, so it stays in the loaded chunks; the player drifts on.
                HeldDecks.setMoving(deck, 0.0, deck.speed().scale(-1.0));
            }
            step(helper, deck, player, new State(next, state.carry(), state.drift(), state.top(), state.framed()), tick + 1, verdict);
        });
    }

    private static final java.util.Map<ServerPlayer, Integer> DROPS = new java.util.WeakHashMap<>();

    /** The first tick {@code player} was seen with no frame. */
    private static int droppedAt(ServerPlayer player, int tick) {
        return DROPS.computeIfAbsent(player, who -> tick);
    }
}
