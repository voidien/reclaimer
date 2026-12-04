package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.SwarmMend;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.RepairArm;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a Repair Arm mends, and what it costs. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RepairArmGameTests {
    private RepairArmGameTests() {}

    private static BodyData worn(BodyData body, String socket) {
        return body.withSection(socket, Wear.withCondition(body.section(socket), 0.5f));
    }

    private static boolean use(ServerPlayer player) {
        player.getCooldowns().removeCooldown(ModItems.REPAIR_ARM.get());
        return ToolModules.REPAIR_ARM.get().use(player, new ItemStack(ModItems.REPAIR_ARM.get()), false, false);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anArmMendsTheShellAheadAndThenItsOwnBody(GameTestHelper helper) {
        BlockPos origin = new BlockPos(186_000, 300, 400);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.DUST, DustData.of(5000, 5000, 5000, 5000));
            player.setYRot(0f);
            player.setXRot(0f);
            String socket = Bodies.data(player).sections().keySet().iterator().next();
            Bodies.store(player, worn(Bodies.data(player), socket));
            helper.assertTrue(socket.equals(RepairArm.mostWorn(Bodies.data(player))), "the worn section was not found");

            // Dead ahead, and the view starts at the eyes.
            BodyHost shell = BodyHost.spawn(player.serverLevel(), player.getEyePosition().add(0.0, -0.5, 4.0), HostRole.SHELL, worn(Bodies.preset(BuiltinBodies.DRONE), socket), player.getUUID());
            DustData before = player.getData(ModAttachments.DUST);
            helper.assertTrue(use(player), "it did not mend the shell");
            helper.assertTrue(Wear.condition(Bodies.data(shell).section(socket)) == 1f, "the shell is still worn");
            helper.assertTrue(Wear.condition(Bodies.data(player).section(socket)) == 0.5f, "it mended the body with a shell ahead");
            helper.assertTrue(!player.getData(ModAttachments.DUST).equals(before), "the shell's repair was free");

            // The shell has nothing left, and says so: the arm doesn't reach past it.
            helper.assertTrue(!use(player), "it mended a sound shell");

            shell.discard();
            helper.assertTrue(use(player), "it did not mend its own body");
            helper.assertTrue(Wear.condition(Bodies.data(player).section(socket)) == 1f, "the body is still worn");
            helper.assertTrue(!use(player), "it mended a sound body");
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * i045: a worn block the arm is aimed at is mended a stage as the Nanite Swarm mends one, at its price in dust, with the arm's own cause
     * ({@code void_reclaimer:repair_arm}), before the arm's own worn body; once the block is whole the arm mends its body.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anArmMendsAWornBlockItIsAimedAtBeforeItsOwnBody(GameTestHelper helper) {
        BlockPos origin = new BlockPos(186_800, 300, 400);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            player.setData(ModAttachments.DUST, DustData.of(5000, 5000, 5000, 5000));
            player.setYRot(0f);
            player.setXRot(0f);
            String socket = Bodies.data(player).sections().keySet().iterator().next();
            Bodies.store(player, worn(Bodies.data(player), socket));
            var set = ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow();
            BlockState damaged = set.block().get().defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.DAMAGED);
            // Dead ahead of the eyes, two blocks off.
            BlockPos ahead = BlockPos.containing(player.getEyePosition().add(0.0, 0.0, 2.0));
            space.setBlock(ahead, damaged, 3);
            TestEventListeners.MEND_CAUSES.put(ahead, BlockWearStage.SWARM);
            DustData before = player.getData(ModAttachments.DUST);
            DustData priced = SwarmMend.cost(space, damaged).takeFrom(before);
            boolean first = use(player);
            int once = BlockWearStage.of(space.getBlockState(ahead));
            ResourceLocation cause = TestEventListeners.MEND_CAUSES.get(ahead);
            DustData after = player.getData(ModAttachments.DUST);
            float bodyThen = Wear.condition(Bodies.data(player).section(socket));
            boolean second = use(player);
            int twice = BlockWearStage.of(space.getBlockState(ahead));
            boolean third = use(player);
            float bodyAfter = Wear.condition(Bodies.data(player).section(socket));
            TestEventListeners.MEND_CAUSES.remove(ahead);
            space.setBlock(ahead, Blocks.AIR.defaultBlockState(), 3);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(first && once == BlockWearStage.WORN, "the damaged block aimed at was left at stage " + once);
            helper.assertTrue(BlockWearStage.REPAIR_ARM.equals(cause), "the mend's cause was " + cause);
            helper.assertTrue(after.equals(priced), "it cost " + before + " -> " + after + ", not the Swarm's price " + priced);
            helper.assertTrue(bodyThen == 0.5f, "it mended the body with a worn block aimed at");
            helper.assertTrue(second && twice == BlockWearStage.WHOLE, "the second use left the block at stage " + twice);
            helper.assertTrue(third && bodyAfter == 1f, "with the block whole it did not mend its body: " + bodyAfter);
            helper.succeed();
        });
    }

    /** A shell that isn't yours is nothing to the arm, and with no dust it does nothing at all. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anArmLeavesOthersShellsAndNeedsDust(GameTestHelper helper) {
        BlockPos origin = new BlockPos(186_400, 300, 400);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.DUST, DustData.of(5000, 5000, 5000, 5000));
            player.setYRot(0f);
            player.setXRot(0f);
            String socket = Bodies.data(player).sections().keySet().iterator().next();
            BodyHost theirs = BodyHost.spawn(player.serverLevel(), player.getEyePosition().add(0.0, -0.5, 4.0), HostRole.SHELL, worn(Bodies.preset(BuiltinBodies.DRONE), socket), java.util.UUID.randomUUID());
            helper.assertTrue(!use(player), "it worked with nothing of its own to mend");
            helper.assertTrue(Wear.condition(Bodies.data(theirs).section(socket)) == 0.5f, "it mended someone else's shell");
            theirs.discard();

            Bodies.store(player, worn(Bodies.data(player), socket));
            player.setData(ModAttachments.DUST, DustData.of(0, 0, 0, 0));
            helper.assertTrue(!use(player), "it mended for nothing");
            helper.assertTrue(Wear.condition(Bodies.data(player).section(socket)) == 0.5f, "the section mended with no dust");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
