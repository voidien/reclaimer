package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.BayDiffReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.station.BayCopies;
import com.voidreclaimer.station.BayCopy;
import com.voidreclaimer.blockwear.Ghosts;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** {@code debug bay diff} on a real vessel: a block lost since its copy reads as one a hold would mark, and reading leaves no ghost. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BayDiffGameTests {
    private BayDiffGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockLostSinceTheCopyReadsAsMarkedAndNothingIsMarked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_538_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 1, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top.east(), Blocks.GLASS.defaultBlockState(), 3));
            UUID id = deck.ship().getUniqueId();
            helper.runAfterDelay(5, () -> {
                BayCopies.forget(space, id);
                Ghosts.forget(space, id);
                BayCopies.Outcome taken = BayCopies.taken(space, deck.ship());
                BayCopy copy = BayCopies.of(space, id).orElse(null);
                space.setBlock(BayWorkGameTests.plot(deck, 1, 0), Blocks.AIR.defaultBlockState(), 3);
                // One more broken as a crash breaks it, leaving a ghost: the diff counts it as a ghost already, not as a place to mark.
                Ghosts.breakLeaving(space, BlockPos.containing(deck.top().add(-1, -0.5, 0)), false, null);
                int ghostsBefore = Ghosts.places(space, id).size();
                BayCopies.Diff diff = BayCopies.diff(space, deck.ship()).orElse(null);
                boolean noGhost = Ghosts.places(space, id).size() == ghostsBefore;
                boolean sameCopy = copy != null && copy.equals(BayCopies.of(space, id).orElse(null));
                String lines = diff == null ? "no diff" : String.join(" | ", BayDiffReadout.lines("deck", diff));
                BayCopies.forget(space, id);
                Ghosts.forget(space, id);
                deck.remove(space);
                helper.assertTrue(taken.kind() == BayCopies.Kind.SAVED && copy != null, "no copy was taken: " + taken);
                helper.assertTrue(diff != null && diff.copied() == copy.size() && diff.held() == copy.size() - 2 && diff.ghosts() == 1 && diff.empty() == 1
                        && diff.reached() == 1 && diff.marked() == 1 && !diff.split() && diff.notIts() == 0 && diff.unloaded() == 0,
                        "the lost glass does not read as one block a hold would mark, beside one ghost already: " + lines);
                helper.assertTrue(lines.contains("A hold would leave 1 ghost;"), "the readout says otherwise: " + lines);
                helper.assertTrue(ghostsBefore == 1, "breaking a deck block left " + ghostsBefore + " ghosts");
                helper.assertTrue(noGhost, "reading the diff left a ghost");
                helper.assertTrue(sameCopy, "reading the diff changed the copy");
                helper.succeed();
            });
        });
    }
}
