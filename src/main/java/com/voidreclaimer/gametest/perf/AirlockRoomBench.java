package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AirlockRooms;
import com.voidreclaimer.hull.AirlockRoom;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What one look for a closed room costs ({@link AirlockRoom#around}, room-air-seal): a room of 200 blocks, one of 4,096 (the most it looks
 * through) and open space, where it gives up at 4,096. The first look of each is timed alone, before the game has warmed to it, and then 200
 * more. Logged as {@code BENCH airlock room:} lines in {@code build/gametest-main.log}. Runs only when named:
 * {@code tools/gametest.sh main aLookForAClosedRoomBench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AirlockRoomBench {
    private static final int TIMES = 200;

    private AirlockRoomBench() {}

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_12_airlock_room")
    public static void aLookForAClosedRoomBench(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(1_926_000, 80, 0);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 3);
        TickCostBench.untilTicking(helper, space, List.of(at), 0, () -> {
            for (int[] size : new int[][] {{10, 4, 5}, {16, 16, 16}, {0, 0, 0}}) {
                int blocks = size[0] * size[1] * size[2];
                ShipCostBench.clear(space, at, 20, 20, 20);
                BlockPos floor = at.offset(-size[0] / 2, -size[1] / 2, -size[2] / 2);
                if (blocks > 0) {
                    AirlockRooms.shell(space, floor, size[0], size[1], size[2]);
                }
                long started = System.nanoTime();
                AirlockRoom.Found found = AirlockRoom.around(space, floor);
                double first = (System.nanoTime() - started) / 1.0E6;
                helper.assertTrue(found.loaded() && found.closed() == blocks > 0, "a room of " + blocks + " blocks is " + found);
                double[] look = TickCostBench.time(TIMES, () -> AirlockRoom.around(space, floor));
                TickCostBench.log("airlock room", String.format(Locale.ROOT, "%s: first look %.3f ms, then %.3f ms mean, %.3f ms worst of %d",
                        blocks > 0 ? "closed, " + blocks + " blocks" : "open to space, to the cap of " + AirlockRoom.MOST, first, look[0], look[1], TIMES));
            }
            ShipCostBench.clear(space, at, 20, 20, 20);
            held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            helper.succeed();
        });
    }
}
