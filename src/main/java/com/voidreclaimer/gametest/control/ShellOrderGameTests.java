package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.ShellOrder;
import com.voidreclaimer.link.ShellOrders;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A shell nobody is in does as it was told. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShellOrderGameTests {
    private ShellOrderGameTests() {}

    private static void finish(GameTestHelper helper, ServerPlayer player, BodyHost shell) {
        shell.discard();
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aShellFollowsAndComesBackAndHolds(GameTestHelper helper) {
        BlockPos origin = new BlockPos(181_200, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 40.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            helper.assertTrue(shell.order() == ShellOrder.HOLD, "a new shell has an order");
            ShellOrders.give(player, shell.getUUID(), ShellOrder.FOLLOW);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(shell.order() == ShellOrder.FOLLOW, "the order did not arrive"))
                    .thenWaitUntil(() -> helper.assertTrue(shell.distanceTo(player) < 25.0, "it is " + shell.distanceTo(player) + " off"))
                    .thenExecute(() -> {
                        helper.assertTrue(shell.order() == ShellOrder.FOLLOW, "it stopped following when it got there");
                        CompoundTag saved = new CompoundTag();
                        shell.addAdditionalSaveData(saved);
                        helper.assertTrue(saved.getString("order").equals("follow"), "the order is not saved: " + saved.getString("order"));
                        ShellOrders.give(player, shell.getUUID(), ShellOrder.COME_BACK);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(shell.order() == ShellOrder.HOLD && shell.distanceTo(player) < 25.0, "it has not come back: " + shell.order() + " " + shell.distanceTo(player)))
                    .thenExecute(() -> {
                        Vec3 at = shell.position();
                        player.teleportTo(space, origin.getX() + 0.5, origin.getY(), origin.getZ() - 30.5, java.util.Set.of(), 0f, 0f);
                        helper.runAfterDelay(30, () -> {
                            helper.assertTrue(shell.position().equals(at), "a holding shell moved");
                            finish(helper, player, shell);
                        });
                    });
        });
    }

    /** The fastest shell holds its own chunks all the way, with nothing else holding them, and the list keeps up with it. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aFastShellOutrunsNothingAndStaysOnTheList(GameTestHelper helper) {
        BlockPos origin = new BlockPos(182_000, 300, 1_000);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            // The owner is held at the far end, and the shell's own chunks are all that keep it going in between.
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 900.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            BodyHost shell = BodyHost.spawn(space, Vec3.atCenterOf(origin), HostRole.SHELL, TestBodies.of(helper, TestBodies.SKIFF), player.getUUID());
            ShellOrders.give(player, shell.getUUID(), ShellOrder.FOLLOW);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        // The world outlives a failed run, and a shell left out here, in chunks that weren't loaded at the start, would stop this one.
                        space.getEntitiesOfClass(BodyHost.class, shell.getBoundingBox().inflate(64.0), found -> found != shell).forEach(BodyHost::discard);
                        double flown = shell.position().distanceTo(Vec3.atCenterOf(origin));
                        helper.assertTrue(!shell.isRemoved(), "the shell outran its chunks: " + shell.getRemovalReason() + " after " + flown);
                        helper.assertTrue(flown > 200.0, "it has flown " + flown);
                    })
                    .thenExecute(() -> {
                        var listed = com.voidreclaimer.link.Links.state(player).known(shell.getUUID()).orElseThrow().at().position();
                        helper.assertTrue(listed.distanceTo(shell.position()) < 30.0, "the list says " + listed + ", and it is at " + shell.position());
                        finish(helper, player, shell);
                    });
        });
    }

    /** Orders fly by the hit boxes: a long body stops at a wall and doesn't go through it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBigShellStopsAtAWall(GameTestHelper helper) {
        BlockPos origin = new BlockPos(181_800, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            // The world outlives a failed run, and a shell left here would stop this one.
            space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(origin).inflate(128.0)).forEach(BodyHost::discard);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 96.0), HostRole.SHELL, TestBodies.of(helper, TestBodies.FREIGHTER), player.getUUID());
            for (int x = -12; x <= 12; x++) {
                for (int y = -12; y <= 12; y++) {
                    space.setBlock(origin.offset(x, y, 30), Blocks.STONE.defaultBlockState(), 3);
                }
            }
            // Past what the test holds: the order has to find it, and it has to hold its own chunks from there.
            ShellOrders.give(player, shell.getUUID(), ShellOrder.FOLLOW);
            helper.runAfterDelay(200, () -> {
                double reached = shell.getZ() - origin.getZ();
                for (int x = -12; x <= 12; x++) {
                    for (int y = -12; y <= 12; y++) {
                        space.setBlock(origin.offset(x, y, 30), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
                helper.assertTrue(reached > 38.0 && reached < 90.0, "its middle stopped " + reached + " from the owner, with the wall at 30 and a long nose ahead of it");
                finish(helper, player, shell);
            });
        });
    }
}
