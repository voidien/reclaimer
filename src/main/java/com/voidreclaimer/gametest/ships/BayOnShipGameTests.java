package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.BayHoldRules;
import com.voidreclaimer.station.BayHolds;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBayBlockEntity.Status;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A Repair Bay built aboard a ship (bay-on-ship, PR 1 of the plan in {@code ships-and-stations.md}, the owner's answer on
 * n1218k-q-bay-on-ship): the frame and the bay are assembled into a carrier, the bay forms in the carrier's plot, and a deck put inside its
 * box in the world, read through the carrier's pose, is held.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BayOnShipGameTests {
    private BayOnShipGameTests() {}

    /** A carrier lying as built: its bay forms and holds a deck put in the middle of its box. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBayAboardAShipFormsAndHoldsADeckInside(GameTestHelper helper) {
        carrierHolds(helper, new BlockPos(1_551_008, 120, 8), new Quaterniond());
    }

    /** The same carrier turned a quarter about up: the deck, put in the middle of the box where it now is in the world, is held. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aTurnedCarriersBayHoldsADeckInside(GameTestHelper helper) {
        carrierHolds(helper, new BlockPos(1_551_008, 120, 60), new Quaterniond().rotateY(Math.PI / 2));
    }

    /**
     * The carrier flies off at 5 blocks a second, turning at 0.3 radians a second about up, with the deck held (bay-on-ship-hold): over 4
     * seconds the deck stays within 0.1 of the place it was held at, read in the carrier's plot, and is held by a joint all the while; and
     * the carrier may not jump with it held ({@code Jumps.joined}).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFlyingCarrierKeepsItsHeldDeckInPlace(GameTestHelper helper) {
        carrierHolds(helper, new BlockPos(1_551_008, 120, 120), new Quaterniond(), true, 0);
    }

    /**
     * A carrier flying at 10 blocks a second, over {@code repairBay.captureSpeed}, takes a deck put in its box flying with it: the speed a
     * bay aboard a ship judges is the vessel's against the carrier (bay-on-ship-hold).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFlyingCarriersBayTakesADeckKeepingPace(GameTestHelper helper) {
        carrierHolds(helper, new BlockPos(1_551_008, 120, 180), new Quaterniond(), false, 10);
    }

    private static void carrierHolds(GameTestHelper helper, BlockPos min, Quaterniond turn) {
        carrierHolds(helper, min, turn, false, 0);
    }

    private static void carrierHolds(GameTestHelper helper, BlockPos min, Quaterniond turn, boolean fly, double pace) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos max = min.offset(8, 6, 8);
        TestAreas.inEntityTickingArea(helper, space, min.offset(4, 0, 4), 3, () -> {
            RepairBayGameTests.clear(space, min.offset(-2, -2, -2), max.offset(2, 2, 2));
            RepairBayGameTests.build(space, min, max, min);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(min, space, 4000, null);
            ServerSubLevel carrier = SubLevelAssemblyHelper.assembleBlocks(space, min, gathered.blocks(), gathered.boundingBox());
            carrier.setName("Bay carrier " + min.getZ());
            RigidBodyHandle.of(carrier).teleport(new Vector3d(carrier.logicalPose().position()), turn);
            HeldDecks.Deck deck = HeldDecks.build(space, min.offset(0, 0, 30), 1, new Quaterniond(), (level, top) -> {});
            RepairBayGameTests.clear(space, min.offset(-2, -2, 28), min.offset(2, 2, 32));
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity bay = null;
                for (BlockPos at : Ships.blocksOf(space, carrier)) {
                    if (space.getBlockEntity(at) instanceof RepairBayBlockEntity found) {
                        bay = found;
                    }
                }
                if (bay == null) {
                    tidy(space, carrier, deck);
                    helper.fail("no Repair Bay aboard the carrier");
                    return;
                }
                RepairBayBlockEntity aboard = bay;
                String[] seen = new String[1];
                String[] flight = new String[1];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(aboard.status() == Status.FORMED, "the bay aboard reads " + aboard.status()))
                        .thenExecute(() -> {
                            // The middle of the box, in the carrier's plot, taken into the world through its pose; the deck turned as the carrier.
                            Vec3 middle = carrier.logicalPose().transformPosition(BayHoldRules.box(aboard.box()).getCenter());
                            RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(middle.x, middle.y, middle.z), new Quaterniond(turn));
                            if (pace > 0) {
                                RigidBodyHandle.of(carrier).addLinearAndAngularVelocity(new Vector3d(pace, 0, 0), new Vector3d());
                                RigidBodyHandle.of(deck.ship()).addLinearAndAngularVelocity(new Vector3d(pace, 0, 0), new Vector3d());
                            }
                        })
                        .thenWaitUntil(() -> helper.assertTrue(aboard.status() == Status.HOLDING && deck.ship().getUniqueId().equals(aboard.held()),
                                "the bay aboard reads " + aboard.status() + ", holding " + aboard.held()))
                        .thenExecute(() -> seen[0] = aboard.status() + " " + carrier.getUniqueId().equals(aboard.held()) + " " + readsAboard(space, aboard, carrier))
                        .thenExecute(() -> {
                            if (fly) {
                                fly(helper, space, carrier, deck, aboard, flight);
                            }
                        })
                        .thenIdle(fly ? FLIGHT + 2 : 1)
                        .thenExecute(() -> {
                            tidy(space, carrier, deck);
                            helper.assertTrue("HOLDING false true".equals(seen[0]), "the bay holds (status, the carrier itself, debug bay names the carrier and is near): " + seen[0]);
                            helper.assertTrue(!fly || flight[0] == null, "a flying carrier's held deck " + flight[0]);
                        })
                        .thenSucceed();
            });
        });
    }

    /** How long the carrier flies, in ticks. */
    private static final int FLIGHT = 80;

    /**
     * Sets the carrier flying and turning, and reads each tick for {@link #FLIGHT} ticks how far the held deck is from its kept place in
     * the carrier's plot; puts in {@code failed} what went wrong if it strays over 0.1, its joint is gone, the bay lets it go or the
     * carrier did not move.
     */
    private static void fly(GameTestHelper helper, ServerLevel space, ServerSubLevel carrier, HeldDecks.Deck deck, RepairBayBlockEntity bay,
            String[] failed) {
        Vector3d start = new Vector3d(carrier.logicalPose().position());
        Vector3d kept = carrier.logicalPose().transformPositionInverse(new Vector3d(deck.ship().logicalPose().position()));
        RigidBodyHandle.of(carrier).addLinearAndAngularVelocity(new Vector3d(5, 0, 0), new Vector3d(0, 0.3, 0));
        double[] worst = new double[1];
        String[] broke = new String[1];
        for (int tick = 1; tick <= FLIGHT; tick++) {
            int now = tick;
            helper.runAfterDelay(tick, () -> {
                if (broke[0] != null || deck.ship().isRemoved() || carrier.isRemoved()) {
                    return;
                }
                Vector3d there = carrier.logicalPose().transformPosition(new Vector3d(kept));
                worst[0] = Math.max(worst[0], there.distance(deck.ship().logicalPose().position()));
                if (!BayHolds.joined(space, deck.ship().getUniqueId()) || bay.held() == null) {
                    broke[0] = "at tick " + now + " joined " + BayHolds.joined(space, deck.ship().getUniqueId()) + ", held " + bay.held();
                }
            });
        }
        helper.runAfterDelay(FLIGHT + 1, () -> {
            double moved = start.distance(carrier.logicalPose().position());
            String said = String.format(java.util.Locale.ROOT, "strayed %.3f, carrier moved %.1f, %s", worst[0], moved, broke[0] == null ? "held throughout" : broke[0]);
            boolean refused = com.voidreclaimer.ship.jump.Jumps.joined(space, carrier);
            if (worst[0] > 0.1 || moved < 10 || broke[0] != null || !refused) {
                failed[0] = said + (refused ? "" : ", and the carrier could jump with it held");
            }
        });
    }

    /**
     * Whether {@code debug bay}, read from beside the bay in the world, names the carrier the bay is aboard and puts it 0.0 blocks away
     * (its place read in the world, not in the carrier's far plot).
     */
    private static boolean readsAboard(ServerLevel space, RepairBayBlockEntity bay, ServerSubLevel carrier) {
        Vec3 beside = Ships.worldCentre(space, bay.getBlockPos());
        for (String line : com.voidreclaimer.debug.BaysReadout.lines(space, beside)) {
            if (line.startsWith("Repair Bay at") && line.contains(", aboard '" + carrier.getName() + "'")) {
                return line.contains(", 0.0 blocks away");
            }
        }
        return false;
    }

    private static void tidy(ServerLevel space, ServerSubLevel carrier, HeldDecks.Deck deck) {
        deck.remove(space);
        if (!carrier.isRemoved()) {
            SubLevelContainer.getContainer(space).removeSubLevel(carrier, SubLevelRemovalReason.REMOVED);
        }
    }
}
