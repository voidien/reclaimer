package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.StowageBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A Crew Locker, a Medicine Cabinet and a Cargo Crate store items. That each keeps them once through every way it can go is in
 * {@link RemovalPathsGameTests}, aboard a station in {@link StationGameTests}, and what it can't read in {@code KeptItemsGameTests}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class StowageGameTests {
    private StowageGameTests() {}

    /** Each opens at a right-click with its own rows, takes from a pipe, tells a comparator how full it is, and keeps it all turned and saved. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLockerACabinetAndACrateOpenOnTheirRowsAndKeepWhatIsInThem(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_901_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            Map<Block, Integer> rows = Map.of(ModBlocks.CREW_LOCKER.get(), 2, ModBlocks.MEDICINE_CABINET.get(), 1, ModBlocks.CARGO_CRATE.get(), 1);
            rows.forEach((block, count) -> {
                String what = block.getName().getString();
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
                level.setBlock(at, block.defaultBlockState(), 3);
                StowageBlockEntity stowage = (StowageBlockEntity) level.getBlockEntity(at);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
                helper.assertTrue(player.containerMenu instanceof ChestMenu menu && menu.getContainer() == stowage && menu.getRowCount() == count,
                        what + " opened " + player.containerMenu);
                helper.assertTrue(player.containerMenu.stillValid(player), what + " closes at once");
                player.closeContainer();

                var pipe = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.DOWN);
                helper.assertTrue(pipe != null && pipe.getSlots() == count * 9, what + " shows a pipe " + (pipe == null ? "nothing" : pipe.getSlots() + " slots"));
                helper.assertTrue(level.getBlockState(at).getAnalogOutputSignal(level, at) == 0, what + " is empty and a comparator reads more");
                ItemStack left = ItemHandlerHelper.insertItem(pipe, new ItemStack(Items.ENDER_PEARL, count * 9 * 16 + 1), false);
                helper.assertTrue(left.getCount() == 1 && level.getBlockState(at).getAnalogOutputSignal(level, at) == 15,
                        what + " left " + left + " of one more than it has room for, and a comparator reads " + level.getBlockState(at).getAnalogOutputSignal(level, at));

                level.setBlock(at, level.getBlockState(at).rotate(level, at, Rotation.CLOCKWISE_90), 3);
                StowageBlockEntity again = new StowageBlockEntity(at, level.getBlockState(at));
                again.loadCustomOnly(level.getBlockEntity(at).saveCustomOnly(level.registryAccess()), level.registryAccess());
                helper.assertTrue(again.countItem(Items.ENDER_PEARL) == count * 9 * 16, "turned, saved and loaded, " + what + " has " + again.countItem(Items.ENDER_PEARL));
                stowage.clearContent();
            });
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }
}
