package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.EchoRock;
import com.voidreclaimer.dust.SensorPulse;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A pulse's echo points through a rock: its mark is drawn dimmer (the owner's answer of 2026-11-25, row {@code n1124f-echo-through-rock}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class EchoRockGameTests {
    /**
     * The look along an echo's heading finds the first block with a collision shape (a stone, not a torch or water on the way), says
     * nothing for a clear heading, and counts the rock as between only when it is nearer than the cloud's strength allows.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRockOnAnEchosHeadingIsFoundAndATorchOrWaterOrAClearWayIsNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(689_008, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            // A corridor east of the eyes, cleared first: the world keeps what an earlier run left.
            for (int dx = 1; dx <= 14; dx++) {
                level.setBlock(pos.east(dx), Blocks.AIR.defaultBlockState(), 2);
            }
            level.setBlock(pos.east(3), Blocks.TORCH.defaultBlockState(), 2);
            level.setBlock(pos.east(4), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(pos.east(6), Blocks.STONE.defaultBlockState(), 2);
            Vec3 eyes = Vec3.atCenterOf(pos);
            OptionalDouble rock = EchoRock.firstBlock(level, eyes, new Vec3(1, 0, 0));
            helper.assertTrue(rock.isPresent() && Math.abs(rock.getAsDouble() - 6.0) < 0.01,
                    "the stone six blocks east is the first rock, past a torch and water: " + rock);
            helper.assertTrue(EchoRock.firstBlock(level, eyes, new Vec3(0, 1, 0)).isEmpty(), "nothing up: " + EchoRock.firstBlock(level, eyes, new Vec3(0, 1, 0)));
            helper.assertTrue(EchoRock.firstBlock(level, eyes, Vec3.ZERO).isEmpty(), "no heading, no rock");
            helper.assertTrue(EchoRock.between(level, eyes, new Vec3(5, 0, 0), SensorPulse.Strength.STRONG, 2048.0), "a strong echo from the east has the rock between");
            helper.assertTrue(!EchoRock.between(level, eyes, new Vec3(0, 1, 0), SensorPulse.Strength.STRONG, 2048.0), "a clear heading has none");
            // A strong echo of a pulse of 16 blocks is under 4 blocks away: the rock six out lies beyond it.
            helper.assertTrue(!EchoRock.between(level, eyes, new Vec3(1, 0, 0), SensorPulse.Strength.STRONG, 16.0), "a rock past the cloud is not between");
            helper.assertTrue(EchoRock.between(level, eyes, new Vec3(1, 0, 0), SensorPulse.Strength.FAINT, 16.0), "a faint echo's cloud can lie beyond it");
            level.setBlock(pos.east(6), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.east(3), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.east(4), Blocks.AIR.defaultBlockState(), 2);
            helper.succeed();
        });
    }
}
