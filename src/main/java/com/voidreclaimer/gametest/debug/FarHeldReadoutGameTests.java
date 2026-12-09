package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FarHeldReadout;
import com.voidreclaimer.link.FarMenus;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The chunks a far screen holds, in {@code debug far held} (debug-claims-held, the owner's idea t1128a-far-held-debug). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarHeldReadoutGameTests {
    private FarHeldReadoutGameTests() {}

    /**
     * The test's own chunk, loaded by the test's other tickets, is not listed until a far screen's ticket holds it; then it is, as a cable
     * run's chunk for the run's ticket, and as a machine's once the machine's stronger ticket holds it too.
     */
    @GameTest(template = "empty")
    public static void debugFarHeldListsTheChunksAFarScreenHolds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos chunk = new ChunkPos(helper.absolutePos(BlockPos.ZERO));
        String row = "  chunk " + chunk.x + " " + chunk.z + " (";
        helper.assertTrue(FarHeldReadout.FULL_LEVEL == net.minecraft.server.level.ChunkLevel.byStatus(net.minecraft.server.level.FullChunkStatus.FULL),
                "a full chunk's ticket level is not " + FarHeldReadout.FULL_LEVEL);
        try {
            helper.assertTrue(lines(level).stream().noneMatch(line -> line.startsWith(row)), "listed before a far screen held it: " + lines(level));
            level.getChunkSource().addRegionTicket(FarMenus.screenTicket(), chunk, 0, chunk);
            List<String> run = lines(level);
            helper.assertTrue(run.stream().anyMatch(line -> line.startsWith(row) && line.endsWith("a cable run's, loaded, not ticking")), "the run's chunk: " + run);
            level.getChunkSource().addRegionTicket(FarMenus.screenTicket(), chunk, 2, chunk);
            List<String> machine = lines(level);
            helper.assertTrue(machine.stream().anyMatch(line -> line.startsWith(row) && line.endsWith("a machine's, ticking, 2 chunks round")), "the machine's chunk: " + machine);
        } finally {
            level.getChunkSource().removeRegionTicket(FarMenus.screenTicket(), chunk, 0, chunk);
            level.getChunkSource().removeRegionTicket(FarMenus.screenTicket(), chunk, 2, chunk);
        }
        helper.succeed();
    }

    private static List<String> lines(ServerLevel level) {
        return FarHeldReadout.lines(level.dimension().location().toString(), FarHeldReadout.held(level));
    }
}
