package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.network.NoticePayload;
import com.voidreclaimer.ship.motion.ShipLayer;
import com.voidreclaimer.station.AnchorHold;
import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAnchorMenu;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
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
     * An Anchor that holds but cannot pay a whole stop (its empty reserve fed one FE more than its upkeep each tick, after the level's tick)
     * lets its station drift toward a black hole 5 edge radii away no faster than {@code station.anchorShortFallSpeed} for ten seconds, and
     * holds it still again once it is charged (the owner's answer n1129d-bh5-anchor-empty).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_black_hole")
    public static void anAnchorThatCannotPayLetsItsStationDriftInSlowlyAndHoldsItAgainWhenCharged(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        double cap = Config.ANCHOR_SHORT_FALL_SPEED.get();
        BlockPos pos = BlockPos.containing(hole.centre().add(new Vec3(1, 0, 1).normalize().scale(5 * hole.edge())));
        StationAnchorBlockEntity[] feeding = new StationAnchorBlockEntity[1];
        HeldDecks.Deck[] fed = new HeldDecks.Deck[1];
        double[] fastest = {0};
        // Fed ticks, seconds in which its Anchor paid something at the stops, and seconds looked at.
        int[] ticks = {0, 0, 0};
        helper.onEachTick(() -> {
            if (feeding[0] == null || fed[0] == null || fed[0].ship().isRemoved()) {
                return;
            }
            feeding[0].energy().receiveEnergy(feeding[0].stationUpkeep() + 1, false);
            ticks[0]++;
            // Read at the stops, not here: this tick's feed always leaves charge, but a physics step may have seen none.
            if (ticks[0] % 20 == 0) {
                ticks[2]++;
                if (AnchorHold.paidForStops(space, fed[0].ship()) > 0) {
                    ticks[1]++;
                }
            }
            // Its first fed ticks take off the fall it had before.
            if (ticks[0] > 5) {
                Vec3 at = fed[0].world(fed[0].top());
                fastest[0] = Math.max(fastest[0], speed(fed[0]).dot(hole.centre().subtract(at).normalize()));
            }
        });
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            Vec3 from = deck.world(deck.top());
            fed[0] = deck;
            feeding[0] = anchor;
            boolean[] once = new boolean[2];
            // Scheduled from inside a scheduled step, a step can be run twice (the gametest skill, "Writing GameTests"): once is enough.
            helper.runAfterDelay(200, () -> {
                if (once[0]) {
                    return;
                }
                once[0] = true;
                if (deck.ship().isRemoved()) {
                    // Fallen into the hole within the 10 s: nothing capped its fall.
                    feeding[0] = null;
                    helper.fail(String.format(Locale.ROOT, "an Anchor that cannot pay let its station fall into the black hole within 10 s (fastest seen %.3f b/s, cap %.2f)",
                            fastest[0], cap));
                    return;
                }
                double closer = from.distanceTo(hole.centre()) - deck.world(deck.top()).distanceTo(hole.centre());
                String drift = String.format(Locale.ROOT, "%.1f r out: %.2f blocks closer in 10 s, falling at most %.3f b/s (cap %.2f), paid for stops in %d of %d seconds",
                        deck.world(deck.top()).distanceTo(hole.centre()) / hole.edge(), closer, fastest[0], cap, ticks[1], ticks[2]);
                feeding[0] = null;
                anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
                Vec3 charged = deck.world(deck.top());
                helper.runAfterDelay(20, () -> {
                    if (once[1]) {
                        return;
                    }
                    once[1] = true;
                    Vec3 settled = deck.world(deck.top());
                    helper.runAfterDelay(20, () -> {
                        try {
                            double moved = deck.world(deck.top()).distanceTo(settled);
                            double put = deck.world(deck.top()).distanceTo(charged);
                            String seen = drift + String.format(Locale.ROOT, "; charged, it moved %.4f blocks in its second second, %.4f from where it was charged, at %.4f b/s",
                                    moved, put, speed(deck).length());
                            VoidReclaimer.LOGGER.info("ANCHOR black hole short: {}", seen);
                            helper.assertTrue(ticks[2] >= 9 && ticks[1] == ticks[2], "the fed Anchor paid nothing at the stops in some seconds: " + seen);
                            helper.assertTrue(closer > 0.5, "its stops were paid in full, so nothing drifted: " + seen);
                            // The cap is set at the stop; the next step's pull adds up to a tick of it before the speed is read here.
                            double d = deck.world(deck.top()).distanceTo(hole.centre());
                            double aTick = hole.strength() / (d * d) / 20.0;
                            helper.assertTrue(fastest[0] <= cap + 1.5 * aTick + 0.02, "an Anchor that cannot pay let its station fall faster than the cap and a tick's pull ("
                                    + String.format(Locale.ROOT, "%.3f", aTick) + " b/s): " + seen);
                            helper.assertTrue(closer / 10.0 <= cap + 0.1, "an Anchor that cannot pay let its station drift in faster than the cap on average: " + seen);
                            helper.assertTrue(anchor.holds() && moved < 0.05, "charged again, it does not hold its station still: " + seen);
                            helper.assertTrue(put < 0.25, "charged again, it was put back toward where its Anchor began to run short, not held where it is: " + seen);
                            helper.succeed();
                        } finally {
                            // A station that fell out of its loaded chunks is gone already: removing it again would hide the failure.
                            if (!deck.ship().isRemoved()) {
                                deck.remove(space);
                            }
                        }
                    });
                });
            });
        });
    }

    /**
     * Near a black hole an Anchor's time left counts what holding costs, not its upkeep alone (black holes Phase 5, bh5-anchor-time-left):
     * a charged Anchor held 5 edge radii out pays for the pull's stops each second; when its reserve falls under the low share its owner is
     * told well under the time the upkeep alone would give, and its screen's number for the cost of holding is above nought.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_black_hole")
    public static void anAnchorsTimeLeftCountsABlackHolesPull(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos pos = BlockPos.containing(hole.centre().add(0, 0, -5 * hole.edge()));
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 4.5, pos.getY() + 4, pos.getZ() + 0.5);
            anchor.setOwner(owner.getUUID());
            int lowLine = (int) (Config.ANCHOR_LOW_RESERVE.get() * anchor.energyCapacity());
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            List<CustomPacketPayload> sent = TestPlayers.record(owner, NoticePayload.TYPE);
            // Past the second in which it caught its falling deck: the cost of late is the pull's alone.
            helper.runAfterDelay(30, () -> {
                double cost = anchor.holdCostPerTick();
                int screenCost = new StationAnchorMenu(0, owner.getInventory(), anchor).holdCost();
                AnchorScreenGameTests.setReserve(space, anchor, lowLine - 1_000);
                helper.runAfterDelay(5, () -> {
                    try {
                        String said = AnchorScreenGameTests.lowTime(sent);
                        int upkeepOnly = AnchorRules.secondsLeft(lowLine - 1_000, anchor.energyPerTick());
                        String[] parts = said.split(" ");
                        int saidSeconds = parts.length != 2 ? -1 : Integer.parseInt(parts[1])
                                * switch (parts[0]) {
                                    case "seconds" -> 1;
                                    case "minutes" -> 60;
                                    case "hours" -> 3600;
                                    default -> -1_000_000;
                                };
                        String seen = String.format(Locale.ROOT, "%.1f r out: holding cost %.2f FE a tick beyond the upkeep %d (the screen says %d); told \"%s\" (%d s), the upkeep alone gives %d s",
                                deck.world(deck.top()).distanceTo(hole.centre()) / hole.edge(), cost, anchor.energyPerTick(), screenCost, said, saidSeconds, upkeepOnly);
                        // debug anchor's pull line, read the same tick: where the station is, its band, and both times.
                        var middle = deck.ship().logicalPose().position();
                        Vec3 at = new Vec3(middle.x(), middle.y(), middle.z());
                        double out = at.distanceTo(hole.centre());
                        String band = com.voidreclaimer.space.OrbitRules.band(out, hole.edge(), hole.innerBand(), hole.workingBand(), hole.reach()).name()
                                .toLowerCase(Locale.ROOT);
                        double pull = com.voidreclaimer.blackhole.BlackHolePull.change(hole, at, 1.0).length();
                        String line = anchor.debugLines().stream().filter(one -> one.startsWith("Black hole")).findFirst().orElse("no black hole line");
                        String place = String.format(Locale.ROOT, "pulls the station %.2f b/s\u00b2, %.1f blocks out (%.2f r, %s band)", pull, out, out / hole.edge(), band);
                        String times = String.format(Locale.ROOT, "the reserve lasts %d s with that, %d s on the upkeep alone", anchor.secondsLeft(),
                                AnchorRules.secondsLeft(anchor.energy().getEnergyStored(), anchor.energyPerTick()));
                        seen += "; debug anchor: " + line;
                        // The goggles' and Jade's line, and the update tag that takes it to a client.
                        List<net.minecraft.network.chat.Component> goggles = new ArrayList<>();
                        anchor.addMachineLines(goggles);
                        int shownCost = anchor.holdCostShown();
                        int sentCost = anchor.getUpdateTag(space.registryAccess()).getInt("anchor_hold_cost");
                        boolean costLine = goggles.stream().anyMatch(one -> one.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                                && words.getKey().equals("goggles.void_reclaimer.station_anchor.hold_cost") && words.getArgs().length == 1
                                && Integer.valueOf(shownCost).equals(words.getArgs()[0]));
                        seen += String.format(Locale.ROOT, "; the goggles say a hold cost of %d (sent %d): %s", shownCost, sentCost,
                                goggles.stream().map(net.minecraft.network.chat.Component::getString).toList());
                        VoidReclaimer.LOGGER.info("ANCHOR black hole time left: {}", seen);
                        helper.assertTrue(cost > 0.0 && screenCost > 0, "holding in the pull cost nothing: " + seen);
                        helper.assertTrue(saidSeconds >= 0 && saidSeconds < 0.8 * upkeepOnly, "the owner was told the upkeep's time, not the pull's: " + seen);
                        helper.assertTrue(costLine && shownCost == (int) Math.ceil(anchor.holdCostPerTick()) && sentCost == shownCost,
                                "the goggles do not say what holding against the pull costs: " + seen);
                        helper.assertTrue(line.contains(place) && line.contains(times), "debug anchor does not say the pull, the band and both times (" + place
                                + "; " + times + "): " + seen);
                        helper.succeed();
                    } finally {
                        TestPlayers.stopRecording(owner);
                        TestPlayers.remove(owner);
                        deck.remove(space);
                    }
                });
            });
        });
    }

    /**
     * A computer reads an Anchor's cost of holding and its time left (CC {@code getHoldCost} and {@code getTimeLeft}, the T14's half of
     * black holes Phase 5's step 5): a charged Anchor held 5 edge radii out reads what the Anchor itself counts, the pull's cost above
     * nought and a time left well under what its upkeep alone would give.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_black_hole_cc")
    public static void aComputerReadsAnAnchorsHoldCostAndTimeLeftInAPull(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = hole(helper, space);
        BlockPos pos = BlockPos.containing(hole.centre().add(0, 0, -5 * hole.edge()));
        AnchorHoldGameTests.withAnchoredDeck(helper, pos, (deck, anchor) -> {
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            // Past the second in which it caught its falling deck: the cost of late is the pull's alone.
            helper.runAfterDelay(30, () -> {
                try {
                    var computer = new com.voidreclaimer.compat.cc.StationAnchorPeripheral();
                    double cost = computer.getHoldCost(anchor);
                    int left = computer.getTimeLeft(anchor);
                    int upkeepOnly = AnchorRules.secondsLeft(anchor.storedEnergy(), anchor.energyPerTick());
                    String seen = String.format(Locale.ROOT, "getHoldCost %.3f (the Anchor %.3f), getTimeLeft %d (the Anchor %d), the upkeep %d alone gives %d s",
                            cost, anchor.holdCostPerTick(), left, anchor.secondsLeft(), anchor.energyPerTick(), upkeepOnly);
                    helper.assertTrue(cost == anchor.holdCostPerTick() && left == anchor.secondsLeft(), "a computer reads other numbers than the Anchor's: " + seen);
                    helper.assertTrue(cost > 0.0, "a computer reads no cost of holding in the pull: " + seen);
                    helper.assertTrue(left >= 0 && left < 0.8 * upkeepOnly, "a computer reads the upkeep's time, not the pull's: " + seen);
                    helper.succeed();
                } finally {
                    deck.remove(space);
                }
            });
        });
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
