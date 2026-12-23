package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.WreckDoorBlock;
import com.voidreclaimer.station.StationAssembly;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A wreck's Sealed Door aboard a vessel (wreck-locked-room): a hand still opens it from inside only, though the door lies in the vessel's plot. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WreckDoorShipGameTests {
    private static final List<Direction> WAYS = List.of(Direction.EAST, Direction.NORTH, Direction.SOUTH, Direction.WEST);

    private WreckDoorShipGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDoorAboardAVesselKnowsItsInside(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_728_000, 200, 3_000);
        String name = "Wreck Door " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var result = StationRigs.anchorStation(level.getServer(), level, anchor, name, StationRigs.DECK, (space, deck) -> {
                for (int up = 0; up < WAYS.size(); up++) {
                    space.setBlock(deck.above(1 + up), ModBlocks.WRECK_DOOR.get().defaultBlockState().setValue(WreckDoorBlock.FACING, WAYS.get(up)), 3);
                }
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            // A vessel made this tick has no settled pose.
            helper.runAfterDelay(5, () -> {
                BlockPos doors = StationRigs.anchorOf(level, name).getBlockPos().south().above();
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 4.5, anchor.getY() + 1, anchor.getZ() + 1.5);
                try {
                    for (int up = 0; up < WAYS.size(); up++) {
                        BlockPos door = doors.above(up);
                        Direction out = WAYS.get(up);
                        helper.assertTrue(level.getBlockState(door).is(ModBlocks.WRECK_DOOR.get()) && level.getBlockState(door).getValue(WreckDoorBlock.FACING) == out,
                                "aboard at " + door + " is " + level.getBlockState(door));
                        click(player, level, door, out);
                        helper.assertTrue(!WreckDoorBlock.isOpen(level, door), "a hand outside opened the door facing " + out);
                        click(player, level, door, out.getOpposite());
                        helper.assertTrue(WreckDoorBlock.isOpen(level, door), "a hand inside did not open the door facing " + out);
                    }
                } finally {
                    TestPlayers.remove(player);
                    StationRigs.remove(level.getServer(), level, anchor, name);
                }
                helper.succeed();
            });
        });
    }

    private static void click(ServerPlayer player, ServerLevel level, BlockPos at, Direction face) {
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false));
    }
}
