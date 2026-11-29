package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.ship.motion.ShipLayer;
import com.voidreclaimer.station.AnchorHold;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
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
import org.joml.Vector3d;

/**
 * A Station Anchor holding its station in a real black hole's reach (black holes Phase 5, PR 3): what it does today, pinned before
 * anything changes. A charged Anchor holds its deck still against the pull and pays for it from its reserve, beyond its upkeep; an empty
 * one lets the black hole take it. The black hole nearest spawn, its deck 5 edge radii out; a bench (not in any suite) logs the price at
 * 3, 5, 10 and 20 edge radii for the price rows.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AnchorBlackHoleGameTests {
    private AnchorBlackHoleGameTests() {}

    private static BlackHoles.Hole hole(GameTestHelper helper, ServerLevel space) {
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    private static Vec3 speed(HeldDecks.Deck deck) {
        Vector3d v = RigidBodyHandle.of(deck.ship()).getLinearVelocity(new Vector3d());
        return new Vec3(v.x, v.y, v.z);
    }

    /** What the Anchors paid for stops over the last second, read from {@code debug anchor}'s line. */
    private static long paidForStops(ServerLevel space, HeldDecks.Deck deck) {
        for (String line : AnchorHold.stopLines(space, deck.ship())) {
            if (line.startsWith("Paid for stops in the last second: ")) {
                return Long.parseLong(line.substring("Paid for stops in the last second: ".length()).split(" ")[0]);
            }
        }
        return -1;
    }

    /**
     * A charged Anchor holds its station still in a black hole's pull, 5 edge radii out: over 5 seconds the deck moves under a tenth of a
     * block, and its reserve falls by more than the upkeep, the pull's stops paid for each second.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_black_hole")
    public static void aChargedAnchorHoldsItsStationInABlackHolesPull(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos pos = BlockPos.containing(hole.centre().add(5 * hole.edge(), 0, 0));
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            // Taking hold stops the second's fall since it was assembled; then it is held where it was caught.
            helper.runAfterDelay(10, () -> {
                Vec3 from = deck.world(deck.top());
                int before = anchor.storedEnergy();
                long start = space.getGameTime();
                helper.runAfterDelay(100, () -> {
                    try {
                        double moved = deck.world(deck.top()).distanceTo(from);
                        long ticks = space.getGameTime() - start;
                        long spent = before - anchor.storedEnergy();
                        long upkeep = (ticks + 1) * anchor.energyPerTick();
                        long stops = paidForStops(space, deck);
                        String seen = String.format(Locale.ROOT, "%s of edge %.1f, %.1f r out: moved %.4f blocks in %d ticks, spent %d FE (upkeep %d), %d FE for stops in the last second, %d left",
                                hole.kindId(), hole.edge(), from.distanceTo(hole.centre()) / hole.edge(), moved, ticks, spent, upkeep, stops, anchor.storedEnergy());
                        VoidReclaimer.LOGGER.info("ANCHOR black hole hold: {}", seen);
                        helper.assertTrue(anchor.holds(), "the Anchor let go: " + seen);
                        helper.assertTrue(moved < 0.1, "the held deck moved: " + seen);
                        helper.assertTrue(stops > 0 && spent > upkeep, "the pull's stops were not paid for: " + seen);
                        helper.succeed();
                    } finally {
                        deck.remove(space);
                    }
                });
            });
        });
    }

    /** An empty Anchor holds nothing: the black hole pulls its deck in from 5 edge radii out, as it pulls any vessel, faster than a second of the pull gives. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_black_hole")
    public static void anEmptyAnchorLetsABlackHolePullItsStationIn(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos pos = BlockPos.containing(hole.centre().add(-5 * hole.edge(), 0, 0));
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            Vec3 from = deck.world(deck.top());
            helper.runAfterDelay(40, () -> {
                try {
                    Vec3 now = deck.world(deck.top());
                    Vec3 toward = hole.centre().subtract(now).normalize();
                    double closer = from.distanceTo(hole.centre()) - now.distanceTo(hole.centre());
                    double falling = speed(deck).dot(toward);
                    // Falling for three seconds since it was assembled: faster than a second of the pull where it is now gives.
                    double d = now.distanceTo(hole.centre());
                    double pull = hole.strength() / (d * d);
                    String seen = String.format(Locale.ROOT, "%s of edge %.1f, %.1f r out: %.3f blocks closer, falling at %.3f b/s, the pull %.3f b/s^2, reserve %d",
                            hole.kindId(), hole.edge(), d / hole.edge(), closer, falling, pull, anchor.storedEnergy());
                    VoidReclaimer.LOGGER.info("ANCHOR black hole empty: {}", seen);
                    helper.assertTrue(!anchor.holds(), "an empty Anchor holds: " + seen);
                    helper.assertTrue(falling > pull && closer > 1.0, "the black hole did not pull the empty Anchor's deck in: " + seen);
                    helper.succeed();
                } finally {
                    deck.remove(space);
                }
            });
        });
    }

    /**
     * A body in a station an Anchor holds still feels the black hole's pull (black holes Phase 5, bh5-held-body-pull, the kept default of
     * 2026-11-13): the ship does not fall, so a dampener holding the body to it left it hanging in a pull it should feel. 5 edge radii out,
     * where the pull is more than the share of a body's thrust its dampener holds against, a body in the deck's frame stays by the deck
     * while its Anchor is empty and the deck falls; once the Anchor holds the deck still, the body falls toward the black hole as a free
     * body does, and the server tells its client that its frame is held.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_black_hole")
    public static void aBodyInAHeldStationFeelsTheBlackHolesPull(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos pos = BlockPos.containing(hole.centre().add(0, 0, 5 * hole.edge()));
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            ServerPlayer body = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
            List<net.minecraft.network.protocol.common.custom.CustomPacketPayload> told = TestPlayers.record(body,
                    com.voidreclaimer.network.BlackHoleNearPayload.TYPE);
            Runnable end = () -> {
                TestPlayers.stopRecording(body);
                TestPlayers.remove(body);
                deck.remove(space);
            };
            body.setData(com.voidreclaimer.registry.ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(50f,
                    body.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).capacity(), false));
            HeldDecks.heldAt(space, deck, body, deck.local(0, 0, 0));
            com.voidreclaimer.flight.ShipFrame.tick(body);
            Vec3 pull = com.voidreclaimer.blackhole.BlackHoleGravity.perTick(body);
            boolean fallsWhileFree = com.voidreclaimer.flight.ShipFrame.fallsWith(body);
            Vec3 byDeck = drift(body);
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            // Past the catch, and past the frame speed's window of the deck's fall.
            helper.runAfterDelay(45, () -> {
                try {
                    com.voidreclaimer.flight.ShipFrame.tick(body);
                    boolean fallsWhileHeld = com.voidreclaimer.flight.ShipFrame.fallsWith(body);
                    Vec3 inHeld = drift(body);
                    Vec3 toward = hole.centre().subtract(body.position()).normalize();
                    boolean heldTold = told.stream().map(payload -> (com.voidreclaimer.network.BlackHoleNearPayload) payload)
                            .reduce((first, second) -> second).map(com.voidreclaimer.network.BlackHoleNearPayload::frameHeld).orElse(false);
                    String seen = String.format(Locale.ROOT, "the pull %.5f a tick; a second of steps from rest in the frame: %.5f a tick off the deck while it fell (falls with it: %s), "
                            + "%.5f (%.5f toward the black hole) once held (falls with it: %s); the client told held: %s, of %d words", pull.length(), byDeck.length(),
                            fallsWhileFree, inHeld.length(), inHeld.dot(toward), fallsWhileHeld, heldTold, told.size());
                    VoidReclaimer.LOGGER.info("ANCHOR black hole body: {}", seen);
                    helper.assertTrue(anchor.holds(), "the Anchor did not hold: " + seen);
                    helper.assertTrue(fallsWhileFree && byDeck.length() < 2 * pull.length(), "a body in the falling deck did not stay by it: " + seen);
                    helper.assertTrue(!fallsWhileHeld && inHeld.dot(toward) > 10 * pull.length(), "a body in the held deck did not fall toward the black hole: " + seen);
                    helper.assertTrue(heldTold, "its client was not told its frame is held: " + seen);
                    helper.succeed();
                } finally {
                    end.run();
                }
            });
        });
    }

    /** A second of the body's own flight steps from rest in its frame, no input: how far from its frame's speed it then goes, a tick. */
    private static Vec3 drift(ServerPlayer body) {
        Vec3 frame = com.voidreclaimer.flight.ShipFrame.speed(body);
        Vec3 velocity = frame;
        for (int i = 0; i < 20; i++) {
            velocity = com.voidreclaimer.flight.ThrusterFlight.step(body, velocity, com.voidreclaimer.flight.FlightInput.NONE);
        }
        return velocity.subtract(frame);
    }

    /**
     * The price of holding a station in a black hole's pull, for the price rows (black holes Phase 5): an Anchor-held deck at 3, 5, 10 and
     * 20 edge radii of the black hole nearest spawn, each held for 2 seconds on a full reserve. Logs each deck's mass, the pull there, what
     * the stops cost a second beyond the upkeep, and the physics steps a tick. Measures, checks nothing: {@code tools/gametest.sh main
     * anAnchorInABlackHolesPullBench}, then grep the log for {@code ANCHOR bench}.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "anchor_black_hole_bench")
    public static void anAnchorInABlackHolesPullBench(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        double[] radii = {3, 5, 10, 20};
        List<String> lines = new ArrayList<>();
        bench(helper, space, hole, radii, 0, lines);
    }

    private static void bench(GameTestHelper helper, ServerLevel space, BlackHoles.Hole hole, double[] radii, int at, List<String> lines) {
        if (at == radii.length) {
            lines.forEach(line -> VoidReclaimer.LOGGER.info("ANCHOR bench: {}", line));
            helper.succeed();
            return;
        }
        double r = radii[at];
        BlockPos pos = BlockPos.containing(hole.centre().add(0, 0, r * hole.edge()));
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(10, () -> {
                int before = anchor.storedEnergy();
                long start = space.getGameTime();
                helper.runAfterDelay(40, () -> {
                    long ticks = space.getGameTime() - start;
                    long spent = before - anchor.storedEnergy();
                    long upkeep = ticks * anchor.energyPerTick();
                    double d = deck.world(deck.top()).distanceTo(hole.centre());
                    double mass = deck.ship().getMassTracker().getMass();
                    lines.add(String.format(Locale.ROOT, "%s of edge %.1f at %.1f r (%.0f blocks): mass %.1f, pull %.3f b/s^2, stops %.0f FE/s (%.1f FE/t) beyond an upkeep of %d FE/t, %d physics steps a tick, %d of %d FE left",
                            hole.kindId(), hole.edge(), d / hole.edge(), d, mass, hole.strength() / (d * d), (spent - upkeep) * 20.0 / ticks, (spent - upkeep) / (double) ticks,
                            anchor.energyPerTick(), ShipLayer.stepsPerTick(space), anchor.storedEnergy(), anchor.energyCapacity()));
                    deck.remove(space);
                    bench(helper, space, hole, radii, at + 1, lines);
                });
            });
        });
    }
}
