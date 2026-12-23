package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug lookat}: the eyes turned to an entity, and what a click there would meet (the approved idea n1222z-idea-debug-look-at). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LookAtGameTests {
    private LookAtGameTests() {}

    /**
     * A pig up and to the side of a player who looks the other way: the command turns their view so a ray from the eyes meets its box, says
     * it is within reach with nothing in the way, moves them nowhere, and names a stone put between and a pig past their reach.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugLookatTurnsTheEyesToAnEntityAndNamesWhatIsInTheWay(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_802_000, 120, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            player.setYRot(180f);
            player.setXRot(0f);
            Pig pig = EntityType.PIG.create(space);
            pig.setNoAi(true);
            pig.setNoGravity(true);
            pig.moveTo(pos.getX() - 1.2, pos.getY() + 2.4, pos.getZ() + 1.3);
            space.addFreshEntity(pig);
            Vec3 stood = player.position();
            String command = "void_reclaimer debug lookat " + pig.getStringUUID();
            try {
                List<String> clear = TestCommands.run(player.createCommandSourceStack().withPermission(2), command);
                Vec3 eyes = player.getEyePosition();
                boolean meets = pig.getBoundingBox().clip(eyes, eyes.add(player.getLookAngle().scale(5.0))).isPresent();
                boolean stayed = player.position().distanceTo(stood) < 1.0e-6;
                BlockPos between = BlockPos.containing(eyes.lerp(pig.getBoundingBox().getCenter(), 0.5));
                space.setBlock(between, Blocks.STONE.defaultBlockState(), 3);
                List<String> blocked = TestCommands.run(player.createCommandSourceStack().withPermission(2), command);
                space.setBlock(between, Blocks.AIR.defaultBlockState(), 3);
                pig.moveTo(pos.getX() + 12.0, pos.getY(), pos.getZ());
                List<String> far = TestCommands.run(player.createCommandSourceStack().withPermission(2), command);
                helper.assertTrue(meets && stayed, "the view does not meet the pig, or the player moved: " + meets + ", " + stayed + "; " + clear);
                helper.assertTrue(clear.get(0).contains("minecraft:pig") && clear.get(0).contains("within your reach") && clear.get(1).contains("Nothing in the way"), "in reach: " + clear);
                helper.assertTrue(blocked.get(1).contains("In the way: minecraft:stone"), "behind a stone: " + blocked);
                helper.assertTrue(far.get(0).contains("past your reach") && far.get(1).contains("once you are nearer"), "out of reach: " + far);
            } finally {
                pig.discard();
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
