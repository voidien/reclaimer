package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The ambience loops' block tag ({@code client/sound/AmbienceSounds}): a wreck's electrics crackle when the body touches a block of
 * {@code #void_reclaimer:wreck_electrics}. The test pack adds {@code minecraft:sponge} to it, so a datapack can make any block crackle.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AmbienceGameTests {

    private AmbienceGameTests() {}

    /** The relic hull is in the tag from our own data, the sponge from the test pack, and plain stone is not. */
    @GameTest(template = "empty")
    public static void aPackCanAddABlockThatCrackles(GameTestHelper helper) {
        BlockPos hull = new BlockPos(1, 2, 1);
        BlockPos sponge = new BlockPos(2, 2, 1);
        BlockPos stone = new BlockPos(3, 2, 1);
        helper.setBlock(hull, ModBlocks.RELIC_HULL.get());
        helper.setBlock(sponge, Blocks.SPONGE);
        helper.setBlock(stone, Blocks.STONE);
        helper.assertTrue(helper.getBlockState(hull).is(ModTags.WRECK_ELECTRICS), "A relic hull should crackle (our own tag data)");
        helper.assertTrue(helper.getBlockState(sponge).is(ModTags.WRECK_ELECTRICS), "The test pack's sponge should crackle");
        helper.assertFalse(helper.getBlockState(stone).is(ModTags.WRECK_ELECTRICS), "Plain stone should not crackle");
        helper.succeed();
    }
}
