package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The far screens list (`link/FarScreenPlaces`): who joins it, and what a loaded chunk can take off it. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarScreensGameTests {
    private FarScreensGameTests() {
    }

    /** Placed by the player joins; set by a command does not until a hand opens it; broken in a loaded chunk leaves, unloaded stays. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMachineJoinsTheFarScreensListWhenPlacedOrOpenedByHand(GameTestHelper helper) {
        BlockPos placed = new BlockPos(178_900, 80, 0);
        BlockPos opened = placed.east(3);
        NaniteGameTests.inLoadedArea(helper, placed, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, placed.getX() + 0.5, placed.getY() + 2, placed.getZ() + 1.5);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            level.setBlock(placed, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(placed.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(opened, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(opened, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.FABRICATOR.get()));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(placed.below()).add(0, 0.5, 0), Direction.UP, placed.below(), false));
            helper.assertTrue(level.getBlockState(placed).is(ModBlocks.FAR_SCREENS), "the Fabricator was not placed: " + level.getBlockState(placed));
            GlobalPos placedAt = GlobalPos.of(level.dimension(), placed);
            GlobalPos openedAt = GlobalPos.of(level.dimension(), opened);
            helper.assertTrue(player.getData(ModAttachments.FAR_SCREENS).has(placedAt), "a placed machine did not join: " + player.getData(ModAttachments.FAR_SCREENS));
            helper.assertTrue(!player.getData(ModAttachments.FAR_SCREENS).has(openedAt), "a machine nobody placed or opened joined");

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(opened), Direction.UP, opened, false));
            player.closeContainer();
            helper.assertTrue(player.getData(ModAttachments.FAR_SCREENS).has(openedAt), "a machine opened by hand did not join");

            GlobalPos unloaded = GlobalPos.of(level.dimension(), new BlockPos(178_900, 80, 900_000));
            FarScreenPlaces.note(player, unloaded);
            level.setBlock(placed, Blocks.AIR.defaultBlockState(), 3);
            FarScreens checked = FarScreenPlaces.checked(player);
            level.setBlock(opened, Blocks.AIR.defaultBlockState(), 3);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(!checked.has(placedAt), "a machine broken in a loaded chunk stayed: " + checked);
            helper.assertTrue(checked.has(openedAt), "a machine still standing left: " + checked);
            helper.assertTrue(checked.has(unloaded), "a machine in a chunk that is not loaded left: " + checked);
            helper.succeed();
        });
    }
}
