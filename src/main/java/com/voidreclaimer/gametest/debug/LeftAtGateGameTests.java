package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.LeftAtGate;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a batch leaves at the gate on Earth is taken away, and laid at the door of the test that left it ({@link LeftAtGate}). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class LeftAtGateGameTests {
    private LeftAtGateGameTests() {}

    /**
     * Three ships high over Earth, made in one tick: one near the gate that this test made and gave no name, one there made while no test's code ran, whose
     * name a ship of this test's in deep space has, as one that came through has, and one beyond the gate's reach, which stays.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "left_at_gate")
    public static void aShipLeftAtTheGateIsTakenAwayAndItsTestNamed(GameTestHelper helper) {
        BlockPos inSpace = new BlockPos(1_867_000, 200, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper), earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos near = new BlockPos(40, 290, 40), through = new BlockPos(-40, 290, 40), far = new BlockPos(160, 290, 40);
        for (BlockPos each : List.of(near, through, far)) {
            earth.setChunkForced(each.getX() >> 4, each.getZ() >> 4, true);
        }
        TestAreas.inLoadedArea(helper, inSpace, 2, () -> {
            ServerSubLevel own = ship(earth, near, null), sent = ship(space, inSpace, "gate_through");
            ServerSubLevel[] came = new ServerSubLevel[1];
            LeftAtGate.run(null, () -> came[0] = ship(earth, through, "gate_through"));
            ServerSubLevel away = ship(earth, far, "gate_far");
            String line = LeftAtGate.takeAway("some_batch", List.of("one", "other"), earth.getServer());
            boolean gone = own.isRemoved() && came[0].isRemoved(), kept = !away.isRemoved() && !sent.isRemoved();
            String none = LeftAtGate.takeAway("some_batch", List.of("one", "other"), earth.getServer());
            LeftAtGate.run(null, () -> came[0] = ship(earth, through, "gate_unknown"));
            String unknown = LeftAtGate.takeAway("some_batch", List.of("one", "other"), earth.getServer());
            for (ServerSubLevel each : List.of(own, sent, came[0], away)) {
                if (!each.isRemoved()) {
                    SubLevelContainer.getContainer(each.getLevel()).removeSubLevel(each, SubLevelRemovalReason.REMOVED);
                }
            }
            String test = "ashipleftatthegateistakenawayanditstestnamed";
            helper.assertTrue(gone && kept, "taken away: " + gone + ", the others kept: " + kept);
            helper.assertTrue(line != null && line.startsWith("VR_LEFT_AT_GATE after batch some_batch: 2 left") && !line.contains("gate_far"), "the line reads " + line);
            helper.assertTrue(named(line, "unnamed", test) && named(line, "gate_through", test), "not laid at this test's door: " + line);
            helper.assertTrue(none == null, "with none left it still said " + none);
            helper.assertTrue(unknown != null && unknown.endsWith("left by one of one, other"), "a ship no test made reads " + unknown);
            helper.succeed();
        });
    }

    private static boolean named(String line, String ship, String test) {
        return line.toLowerCase(java.util.Locale.ROOT).matches(".*" + ship + " \\([0-9a-f]{8}\\) at [-0-9 ]+, left by [a-z.]*" + test + "(;.*)?");
    }

    private static ServerSubLevel ship(ServerLevel level, BlockPos at, String name) {
        level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, level, 10, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, at, gathered.blocks(), gathered.boundingBox());
        if (name != null) {
            ship.setName(name);
        }
        return ship;
    }
}
