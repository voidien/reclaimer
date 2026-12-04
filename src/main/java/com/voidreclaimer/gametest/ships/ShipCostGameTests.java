package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipCost;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The ship-cost readout hears Sable's physics steps and counts a ship's blocks. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipCostGameTests {
    private ShipCostGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_cost")
    public static void theShipCostReadoutTimesSablesPhysics(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(292_400, 230, 3_000);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.command(server, space, pos, "fill " + (pos.getX() - 1) + " " + pos.getY() + " " + (pos.getZ() - 1) + " "
                    + (pos.getX() + 1) + " " + pos.getY() + " " + (pos.getZ() + 1) + " minecraft:iron_block");
            AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.startSequence()
                    .thenIdle(10)
                    .thenExecute(() -> AeronauticsGameTests.nameShip(server, space, pos))
                    .thenWaitUntil(() -> {
                        ShipCost.Summary s = ShipCost.summary();
                        helper.assertTrue(s.ticks() > 0 && s.tickMean() > 0.0, "no ticks timed: " + s);
                        helper.assertTrue(s.stepsPerTick() > 0.0 && s.physicsMean() > 0.0, "no physics steps heard: " + s);
                        List<String> lines = ShipCost.lines(server);
                        helper.assertTrue(lines.stream().anyMatch(line -> line.contains("9 blocks: vr_test_" + pos.getX())), "the ship is not listed with its 9 blocks: " + lines);
                    })
                    .thenExecute(() -> {
                        AeronauticsGameTests.removeShip(server, space, pos);
                        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                    })
                    .thenSucceed();
        });
    }
}
