package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.TicketsReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationChunks;
import com.voidreclaimer.station.StationCoreBlockEntity;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug tickets} (n1221f-idea-debug-tickets): a station's chunk tickets and whether a loaded Station Core with its id keeps them;
 * a held station id no loaded core has is named as such, with its missed checks; a released one is gone from the list.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TicketsReadoutGameTests {
    private TicketsReadoutGameTests() {}

    private static String lineOf(List<String> lines, UUID station) {
        String id = station.toString().substring(0, 8);
        return lines.stream().filter(line -> line.contains("(" + id + ")")).findFirst().orElse(null);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void ticketsNameEachStationsChunksAndWhetherALoadedCoreKeepsThem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_584_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlockAndUpdate(pos, ModBlocks.STATION_CORE.get().defaultBlockState());
            UUID id = ((StationCoreBlockEntity) space.getBlockEntity(pos)).id();
            UUID gone = UUID.randomUUID();
            ChunkPos chunk = new ChunkPos(pos);
            ChunkPos far = new ChunkPos(chunk.x + 40, chunk.z);
            // A placed core joins the loaded station hearts at its first block-entity tick (NeoForge's onLoad), so the look waits for it.
            helper.startSequence().thenExecuteAfter(2, () -> {
                try {
                    StationChunks.tickCore(space, pos, id);
                    StationChunks.keep(space, gone, LongSet.of(far.toLong()));
                    List<String> lines = TicketsReadout.lines(space);
                    String core = lineOf(lines, id);
                    String orphan = lineOf(lines, gone);
                    helper.assertTrue(lines.get(0).startsWith("Station chunk tickets in void_reclaimer:deep_space: "), "the first line: " + lines.get(0));
                    helper.assertTrue(core != null && core.contains("1 chunk (" + chunk.x + " " + chunk.z + ")")
                            && core.contains("kept by its loaded heart at " + pos.toShortString()), "the core's station reads " + core + " in " + lines);
                    helper.assertTrue(orphan != null && orphan.contains("1 chunk (" + far.x + " " + far.z + ")")
                            && orphan.contains("no loaded Station Core has this id: missed 0 of 3 checks"), "the held id with no core reads " + orphan);
                    helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("Ships held in void_reclaimer:deep_space: ")), "no ships line: " + lines);
                    StationChunks.release(space, gone);
                    helper.assertTrue(lineOf(TicketsReadout.lines(space), gone) == null, "a released id is still listed: " + TicketsReadout.lines(space));
                } finally {
                    StationChunks.release(space, gone);
                    space.removeBlock(pos, false);
                    StationChunks.release(space, id);
                }
            }).thenSucceed();
        });
    }
}
