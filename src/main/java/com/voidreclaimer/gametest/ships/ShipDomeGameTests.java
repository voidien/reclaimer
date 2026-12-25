package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.DomeShape;
import com.voidreclaimer.network.DomeWidthPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** Domes put up aboard a ship (windows-domes, 2026-12-25). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipDomeGameTests {
    private ShipDomeGameTests() {}

    /**
     * On the end of a boom that a dome 9 wide would touch nowhere, none goes up and nothing is paid. With a wall there to stand on it goes up whole,
     * though it reaches into a chunk of the ship's plot that is not made yet.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDomeAboardStandsOnTheShipAndReachesPastItsPlot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_899_000, 200, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        String station = "vr_test_" + pos.getX() + "_station";
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            var built = StationRigs.anchorStation(space.getServer(), space, pos, station);
            helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        BlockPos end = StationRigs.anchorOf(space, station).getBlockPos().east(5);
                        for (BlockPos at = end.west(4); ; at = at.east()) {
                            space.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
                            if (at.getX() >= end.getX() && !space.isLoaded(at.east(3))) {
                                end = at;
                                break;
                            }
                        }
                        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 12.5, pos.getZ() + 0.5);
                        try {
                            int need = DomeShape.of(9).glass(), blocks = DomeShape.of(9).cells().size();
                            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DOME_BUILDER.get()));
                            DomeWidthPayload.take(player, new DomeWidthPayload(9));
                            for (int left = need; left > 0; left -= 64) {
                                player.getInventory().add(new ItemStack(ModItems.VIEWPORT.get(), Math.min(64, left)));
                            }
                            click(player, end);
                            helper.assertTrue(stand(space, end) == 0 && glass(player) == need, "on a boom's end stand " + stand(space, end) + " blocks, and " + glass(player) + " Viewports are left");
                            BlockPos.betweenClosed(end.offset(0, -3, -3), end.offset(0, 3, 3)).forEach(at -> space.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
                            helper.assertTrue(!space.isLoaded(end.east(5)), "the chunk the dome reaches into is made already");
                            click(player, end);
                            helper.assertTrue(stand(space, end) == blocks && glass(player) == 0, "on a wall stand " + stand(space, end) + " of " + blocks + ", and " + glass(player) + " Viewports are left");
                        } finally {
                            TestPlayers.remove(player);
                        }
                    })
                    .thenExecuteAfter(5, () -> StationRigs.remove(space.getServer(), space, pos, station))
                    .thenSucceed();
        });
    }

    private static void click(ServerPlayer player, BlockPos on) {
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(on).relative(Direction.EAST, 0.5), Direction.EAST, on, false));
    }

    private static int glass(ServerPlayer player) {
        return player.getInventory().countItem(ModItems.VIEWPORT.get());
    }

    private static long stand(ServerLevel space, BlockPos on) {
        return BlockPos.betweenClosedStream(on.offset(-1, -6, -6), on.offset(7, 6, 6)).filter(at -> space.getBlockState(at).is(ModBlocks.DOME_GLASS.get())).count();
    }
}
