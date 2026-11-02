package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.RepairArm;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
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

    /** A shell that isn't yours is nothing to the arm, and with no dust it does nothing at all. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anArmLeavesOthersShellsAndNeedsDust(GameTestHelper helper) {
        BlockPos origin = new BlockPos(186_400, 300, 400);
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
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
