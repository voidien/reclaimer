package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.RandomTickWatch;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug randomtick watch} on a real level (backlog item n1201g-randomtick-count): farmland near a test player, at a raised random
 * tick speed, is counted its random ticks; stone beside it, in the same section and so picked as often, is counted none, for the game gives
 * a pick that lands on stone no tick. The watch ends by itself after its ticks, and the hook's flag is off before and after. The speed is
 * the whole server's, so the test has a batch of its own.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RandomTickWatchGameTests {
    private RandomTickWatchGameTests() {}

    private static final String BATCH = "debug_randomtick_watch";
    /** A quarter of a section's blocks a tick: one block is given about one random tick in four ticks. */
    private static final int SPEED = 1_024;
    /** About 10 random ticks expected at {@link #SPEED}; none at all comes about once in 22,000 runs. */
    private static final int TICKS = 40;

    /** A test that failed halfway left the fast random ticks on, or a watch running: put back the GameTest server's 0 and end it. */
    @AfterBatch(batch = BATCH)
    public static void stopTheRandomTicksAgain(ServerLevel level) {
        GameRules.IntegerValue rule = level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING);
        if (rule.get() == SPEED) {
            rule.set(0, level.getServer());
        }
        RandomTickWatch.stop();
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void debugRandomTickWatchCountsTheTicksFarmlandGetsAndNoneForStoneBesideIt(GameTestHelper helper) {
        BlockPos farmland = new BlockPos(699_000, 80, 2_000);
        BlockPos stone = farmland.east();
        TestAreas.inLoadedArea(helper, farmland, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(farmland.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(farmland, Blocks.FARMLAND.defaultBlockState(), 3);
            // A crop keeps the farmland from drying to dirt, which does not random tick.
            level.setBlock(farmland.above(), Blocks.WHEAT.defaultBlockState(), 3);
            level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, farmland.getX() + 3.5, farmland.getY() + 2, farmland.getZ() + 0.5);
            GameRules.IntegerValue rule = level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING);
            int speedBefore = rule.get();
            rule.set(SPEED, level.getServer());
            boolean onBefore = RandomTickWatch.on;
            List<RandomTickWatch.Result> results = new ArrayList<>();
            String refused = RandomTickWatch.arm(level, farmland, TICKS, results::add);
            boolean onWhile = RandomTickWatch.on;
            List<Boolean> onAfter = new ArrayList<>();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(results.size() == 1, "the farmland's watch has not ended"))
                    .thenExecute(() -> {
                        onAfter.add(RandomTickWatch.on);
                        helper.assertTrue(RandomTickWatch.arm(level, stone, TICKS, results::add) == null, "the stone's watch did not start");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(results.size() == 2, "the stone's watch has not ended"))
                    .thenExecute(() -> {
                        onAfter.add(RandomTickWatch.on);
                        // Clean up first, so a failed check leaves nothing for the next run.
                        rule.set(speedBefore, level.getServer());
                        TestPlayers.remove(player);
                        for (BlockPos at : List.of(farmland.above(), farmland, stone, farmland.below())) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        }
                        RandomTickWatch.Result ticked = results.get(0);
                        RandomTickWatch.Result still = results.get(1);
                        List<String> lines = new ArrayList<>(RandomTickWatch.lines(ticked));
                        lines.addAll(RandomTickWatch.lines(still));
                        helper.assertTrue(refused == null, "the farmland's watch did not start: " + refused);
                        helper.assertTrue(!onBefore && onWhile && onAfter.equals(List.of(false, false)),
                                "the hook's flag is not off before, on during and off after each watch: " + onBefore + ", " + onWhile + ", " + onAfter);
                        helper.assertTrue(ticked.ticks() == TICKS && still.ticks() == TICKS, "a watch did not run its " + TICKS + " ticks: " + lines);
                        helper.assertTrue(ticked.speedSum() == (long) SPEED * TICKS, "the farmland's expected sum: " + lines);
                        helper.assertTrue(ticked.blockTicks() > 0 && ticked.fluidTicks() == 0, "the farmland was counted no random tick: " + lines);
                        helper.assertTrue(ticked.blockTicks() < TICKS * 2, "the farmland was counted more ticks than it can have had: " + lines);
                        helper.assertTrue(ticked.block().equals("minecraft:farmland") && ticked.sectionTicks(), "the farmland's watch read: " + lines);
                        helper.assertTrue(still.count() == 0 && still.block().equals("minecraft:stone") && still.sectionTicks(),
                                "stone in a ticking section was counted a random tick: " + lines);
                    })
                    .thenSucceed();
        });
    }
}
