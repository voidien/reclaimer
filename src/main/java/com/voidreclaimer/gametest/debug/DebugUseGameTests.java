package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.DebugUse;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** {@code debug use <pos>} on a ship's block, given by its world position (the owner's Build it on n1213a-idea-debug-use-plot). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DebugUseGameTests {
    private DebugUseGameTests() {}

    /**
     * A lever on a small deck assembled as a ship and turned a little: its world position reads air, as every ship's block does, and
     * {@code debug use} with that position finds the lever in the ship's plot and pulls it. A world position with no ship over it is
     * left to the world, as before.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugUseOnAShipsBlockByItsWorldPositionUsesItInThePlot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(287_400, 120, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond().rotateY(0.4), (level, top) ->
                    level.setBlock(top, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR), 3));
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
                try {
                    BlockPos world = BlockPos.containing(deck.world(deck.top().add(0.0, 0.3, 0.0)));
                    helper.assertTrue(space.getBlockState(world).isAir(), "the lever's world position should read air: "
                            + space.getBlockState(world));
                    DebugUse.InPlot found = DebugUse.inPlot(space, world);
                    helper.assertTrue(found != null && found.ship() == deck.ship() && space.getBlockState(found.pos()).is(Blocks.LEVER),
                            "debug use should find the lever in the deck's plot from its world position " + world + ": " + found);
                    DebugUse.command(player.createCommandSourceStack(), player, world, false);
                    helper.assertTrue(space.getBlockState(found.pos()).getValue(LeverBlock.POWERED), "debug use did not pull the deck's lever");
                    helper.assertTrue(DebugUse.inPlot(space, world.above(4)) == null, "a world position with no ship over it found a block in a plot");
                } finally {
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }
}
