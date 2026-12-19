package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.BayHoldRules;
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

    private static void carrierHolds(GameTestHelper helper, BlockPos min, Quaterniond turn) {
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
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(aboard.status() == Status.FORMED, "the bay aboard reads " + aboard.status()))
                        .thenExecute(() -> {
                            // The middle of the box, in the carrier's plot, taken into the world through its pose; the deck turned as the carrier.
                            Vec3 middle = carrier.logicalPose().transformPosition(BayHoldRules.box(aboard.box()).getCenter());
                            RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(middle.x, middle.y, middle.z), new Quaterniond(turn));
                        })
                        .thenWaitUntil(() -> helper.assertTrue(aboard.status() == Status.HOLDING && deck.ship().getUniqueId().equals(aboard.held()),
                                "the bay aboard reads " + aboard.status() + ", holding " + aboard.held()))
                        .thenExecute(() -> seen[0] = aboard.status() + " " + carrier.getUniqueId().equals(aboard.held()))
                        .thenExecute(() -> {
                            tidy(space, carrier, deck);
                            helper.assertTrue("HOLDING false".equals(seen[0]), "the bay holds (status, the carrier itself): " + seen[0]);
                        })
                        .thenSucceed();
            });
        });
    }

    private static void tidy(ServerLevel space, ServerSubLevel carrier, HeldDecks.Deck deck) {
        deck.remove(space);
        if (!carrier.isRemoved()) {
            SubLevelContainer.getContainer(space).removeSubLevel(carrier, SubLevelRemovalReason.REMOVED);
        }
    }
}
