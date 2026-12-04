package com.voidreclaimer.gametest.art;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.PonderStructures;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Ponder structures read block by block ({@link PonderStructures#load}) as they place whole. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class PonderStructuresGameTests {
    /** Every block {@code load} gives is the block {@code place} puts there, and no more blocks are placed than it gives. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStructureLoadsAsItPlaces(GameTestHelper helper) {
        BlockPos corner = new BlockPos(275_904, 80, 0);
        TestAreas.inLoadedArea(helper, corner.offset(3, 3, 3), 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<PonderStructures.Part> parts = PonderStructures.load(level, "press");
            BlockPos size = PonderStructures.size("press");
            PonderStructures.place(level, corner, "press");
            for (PonderStructures.Part part : parts) {
                helper.assertTrue(level.getBlockState(corner.offset(part.at())).is(part.state().getBlock()),
                        "press: " + part.at() + " should be " + part.state() + ", is " + level.getBlockState(corner.offset(part.at())));
            }
            long placed = BlockPos.betweenClosedStream(corner, corner.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1))
                    .filter(at -> !level.getBlockState(at).isAir()).count();
            helper.assertTrue(placed == parts.size() && !parts.isEmpty(), "press: " + parts.size() + " parts loaded, " + placed + " blocks placed");
            BlockPos.betweenClosed(corner, corner.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1)).forEach(at -> level.removeBlock(at, false));
            helper.succeed();
        });
    }
}
