package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.BayTestBox;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.BayHolds;
import com.voidreclaimer.station.RepairBayBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** {@code debug bay hold}: the box it builds round a vessel forms and holds it; a blocked edge builds nothing. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BayTestBoxGameTests {
    private BayTestBoxGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theTestBoxFormsRoundAVesselAndHoldsItAndABlockedEdgeBuildsNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_537_008, 120, 8);
        BlockPos min = pos.offset(-8, -8, -8);
        BlockPos max = pos.offset(8, 8, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 1, () -> {
            RepairBayGameTests.clear(space, min, max);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {});
            UUID vessel = deck.ship().getUniqueId();
            BlockPos[] corners = new BlockPos[2];
            Runnable end = () -> {
                deck.remove(space);
                RepairBayGameTests.clear(space, min, max);
            };
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        // A block on the would-be frame first: refused, and nothing placed.
                        BlockPos[] box = BayTestBox.corners(com.voidreclaimer.ship.motion.ShipCatchUp.box(deck.ship()), BayTestBox.MARGIN);
                        space.setBlock(box[1], Blocks.STONE.defaultBlockState(), 3);
                        BayTestBox.Built blocked = BayTestBox.build(space, deck.ship(), BayTestBox.MARGIN);
                        boolean framePlaced = space.getBlockState(box[0]).is(ModBlocks.REPAIR_BAY_FRAME.get());
                        space.setBlock(box[1], Blocks.AIR.defaultBlockState(), 3);
                        if (blocked.bay() != null || framePlaced || !blocked.said().contains(box[1].toShortString())) {
                            end.run();
                            helper.fail("a blocked edge still built (" + blocked.said() + "), or a frame block was placed: " + framePlaced);
                        }
                        BayTestBox.Built built = BayTestBox.build(space, deck.ship(), BayTestBox.MARGIN);
                        if (built.bay() == null) {
                            end.run();
                            helper.fail("nothing was built: " + built.said());
                        }
                        corners[0] = built.min();
                        corners[1] = built.bay();
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        boolean formed = space.getBlockEntity(corners[1]) instanceof RepairBayBlockEntity bay && bay.isFormed();
                        String status = space.getBlockEntity(corners[1]) instanceof RepairBayBlockEntity bay ? bay.status().toString() : "no bay";
                        boolean held = BayHolds.isHeld(space, vessel);
                        end.run();
                        helper.assertTrue(formed, "the test box did not form: " + status);
                        helper.assertTrue(held, "the formed test box does not hold the vessel: " + status);
                    })
                    .thenSucceed();
        });
    }
}
