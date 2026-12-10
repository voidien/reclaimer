package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.EnergyCacheReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.machine.ChargingPadBlockEntity;
import com.voidreclaimer.machine.SolarPanelBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug energycache <pos>} read from a real level (row n1202a-energy-cache-readout): a Solar Panel beside a Charging Pad reads as
 * built with the pad's handle on its east side, the same as the level's; a pad swapped in with nobody told (as a mod that forgets to
 * invalidate would leave it) reads as stale; the caches dropped read as not built; a block with no cache says so.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EnergyCacheReadoutGameTests {
    private EnergyCacheReadoutGameTests() {}

    private static final BlockPos PANEL = new BlockPos(712_000, 80, 8);

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugEnergyCacheShowsTheEastHandleAndMarksASilentSwapStale(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, PANEL, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos east = PANEL.east();
            for (BlockPos pos : new BlockPos[] {PANEL, east}) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(PANEL, ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
            level.setBlock(east, ModBlocks.CHARGING_PAD.get().defaultBlockState(), 3);
            SolarPanelBlockEntity panel = (SolarPanelBlockEntity) level.getBlockEntity(PANEL);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(panel.neighbourEnergy().built(), "the panel has not asked its cache for a side"))
                    .thenExecute(() -> {
                        List<String> lines = run(level);
                        helper.assertTrue(lines.get(0).startsWith("Energy cache of void_reclaimer:solar_panel at " + PANEL.getX() + " 80 8: built at tick "),
                                "the head line: " + lines);
                        helper.assertTrue(lines.get(1).startsWith("  next built afresh at tick " + panel.neighbourEnergy().rebuildAt()), "the rebuild line: " + lines);
                        String eastLine = line(lines, "  east: ");
                        helper.assertTrue(eastLine != null && eastLine.contains(": holds ") && eastLine.endsWith("; the level now: the same"),
                                "the east side's line: " + lines);
                        helper.assertTrue(lines.get(lines.size() - 1).startsWith("  no cache (looked up straight, or never asked): ")
                                && !lines.get(lines.size() - 1).contains("east"), "east listed as uncached: " + lines);
                        // A pad swapped in with nobody told, as another mod that forgets to invalidate its capability would leave it.
                        ChargingPadBlockEntity hidden = new ChargingPadBlockEntity(east, level.getBlockState(east));
                        hidden.setLevel(level);
                        level.getChunkAt(east).getBlockEntities().put(east.immutable(), hidden);
                        String stale = line(run(level), "  east: ");
                        helper.assertTrue(stale != null && stale.contains(", STALE"), "a pad swapped in silently is not marked stale: " + stale);
                        panel.neighbourEnergy().drop();
                        List<String> dropped = EnergyCacheReadout.lines(level, PANEL);
                        helper.assertTrue(dropped.size() == 1 && dropped.get(0).contains(": not built ("), "dropped caches: " + dropped);
                        List<String> none = EnergyCacheReadout.lines(level, PANEL.above());
                        helper.assertTrue(none.size() == 1 && none.get(0).contains("keeps no neighbour energy cache"), "a block with no cache: " + none);
                        level.setBlock(east, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(PANEL, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    private static List<String> run(ServerLevel level) {
        return TestCommands.run(level.getServer().createCommandSourceStack().withLevel(level).withPosition(Vec3.atCenterOf(PANEL)).withPermission(4),
                "void_reclaimer debug energycache " + PANEL.getX() + " " + PANEL.getY() + " " + PANEL.getZ());
    }

    private static String line(List<String> lines, String start) {
        return lines.stream().filter(one -> one.startsWith(start)).findFirst().orElse(null);
    }
}
