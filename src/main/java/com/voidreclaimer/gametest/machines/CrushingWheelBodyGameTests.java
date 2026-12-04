package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelBlock;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelBlockEntity;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Crushing Wheels crush a body that drifts into their gap (replay-1127: a Mech went from 20 health to dead, "was processed by
 * Crushing Wheels"). It is Create's own harm and the body's harm rules let it through, so the Codex's Machines page warns of it;
 * this holds the rule that line states.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrushingWheelBodyGameTests {
    private CrushingWheelBodyGameTests() {}

    /** Two turning Crushing Wheels a block apart, a body in the gap between them: it takes harm, as the Codex says. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void turningCrushingWheelsHurtABodyThatDriftsIntoTheirGap(GameTestHelper helper) {
        BlockPos gap = new BlockPos(612_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, gap, 4, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockState wheel = AllBlocks.CRUSHING_WHEEL.getDefaultState().setValue(CrushingWheelBlock.AXIS, Direction.Axis.Z);
            space.setBlock(gap.west(), wheel, 3);
            space.setBlock(gap.east(), wheel, 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, gap.getX() + 0.5, gap.getY() + 0.1, gap.getZ() + 0.5);
            TestPlayers.endSpawnProtection(player);
            step(helper, space, gap, player, player.getHealth(), 0);
        });
    }

    /**
     * One tick of the test, which asks for the next with a new lambda: Create stops a wheel with no source, so both are turned every
     * tick, opposite ways. The way that makes the pair work is Create's to say, so the test turns them one way for 40 ticks and then
     * the other, and once the gap's controller works it drifts the body into it as a move through the block would.
     */
    private static void step(GameTestHelper helper, ServerLevel space, BlockPos gap, ServerPlayer player, float full, int tick) {
        float rpm = tick < 40 ? 64f : -64f;
        if (space.getBlockEntity(gap.west()) instanceof CrushingWheelBlockEntity west
                && space.getBlockEntity(gap.east()) instanceof CrushingWheelBlockEntity east) {
            west.setSpeed(rpm);
            east.setSpeed(-rpm);
        }
        BlockState controller = space.getBlockState(gap);
        boolean working = controller.getBlock() instanceof CrushingWheelControllerBlock && controller.getValue(CrushingWheelControllerBlock.VALID);
        if (working) {
            ((CrushingWheelControllerBlock) controller.getBlock()).entityInside(controller, space, gap, player);
        }
        if (player.getHealth() < full) {
            TestPlayers.remove(player);
            space.setBlock(gap.west(), Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(gap.east(), Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
            return;
        }
        if (tick >= 300) {
            TestPlayers.remove(player);
            helper.fail("a body in the gap of turning Crushing Wheels took no harm in 300 ticks: health " + player.getHealth() + " of " + full
                    + "; the gap holds " + controller + (working ? "" : " (no working controller)"));
            return;
        }
        helper.runAfterDelay(1, () -> step(helper, space, gap, player, full, tick + 1));
    }
}
