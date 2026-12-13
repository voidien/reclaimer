package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.RayReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug ray}: the rangefinder's ray with no computer or sensor (the owner's Build it on n1213a-idea-debug-ray). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RayReadoutGameTests {
    private RayReadoutGameTests() {}

    /**
     * A ray east meets the stone five blocks off, 4.5 from the start block's centre, and says it was not cut; a ray north with a reach of
     * 2,000 blocks is cut short of the first chunk that is not loaded and names it, and loads no chunk on the way.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugRayNamesWhatItMetAndWhereAnUnloadedChunkCutIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(291_208, 120, 6_008);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            BlockPos stone = pos.east(5);
            space.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            try {
                List<String> east = RayReadout.lines(space, pos, 1, 0, 0, 20);
                helper.assertTrue(east.get(2).startsWith("Not cut") && east.get(3).startsWith("Hit minecraft:stone")
                        && east.get(3).contains(", 4.500 blocks from the centre, a world block"), "the ray east: " + east);
                int far = pos.getZ() + 2_000;
                helper.assertTrue(!space.getChunkSource().hasChunk(pos.getX() >> 4, far >> 4), "the chunk 2,000 blocks north is loaded already");
                List<String> north = RayReadout.lines(space, pos, 0, 0, 1, 2_000);
                helper.assertTrue(north.get(1).contains("NOT LOADED") && north.get(2).startsWith("Cut at") && north.get(3).equals("Met nothing"),
                        "the ray north: " + north);
                helper.assertTrue(!space.getChunkSource().hasChunk(pos.getX() >> 4, far >> 4), "debug ray loaded a chunk it read");
                helper.assertTrue(RayReadout.lines(space, pos, 0, 0, 0, 20).get(0).startsWith("No ray"), "a direction with no length made a ray");
            } finally {
                space.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }
}
