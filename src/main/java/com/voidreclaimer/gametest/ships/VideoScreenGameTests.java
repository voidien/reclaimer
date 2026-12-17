package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.shipcam.CameraLink;
import com.voidreclaimer.shipcam.CameraRules;
import com.voidreclaimer.shipcam.FeedCardItem;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import com.voidreclaimer.shipcam.VideoScreenBlock;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Video Screen (ship cameras PR 4, {@code cam-screen}): screens placed side by side joining into one up to 8 by 6, a broken one
 * leaving the rest cut into rectangles that keep the feed, a part taken as a piston takes it cut a moment later, and the Feed Card giving
 * a screen a copy of its camera. Its peripheral is in {@code CCPeripheralGameTests}; its feed and join through a ship's assembly and a
 * restart in {@code VideoScreenShipGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VideoScreenGameTests {
    private VideoScreenGameTests() {}

    /**
     * A 3 x 3 wall placed screen by screen is one screen; its middle broken leaves four rectangles that keep the feed; and a screen of
     * another way facing beside it never joins.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void videoScreensJoinIntoOneAndABrokenMiddleLeavesRectangles(GameTestHelper helper) {
        BlockPos pos = new BlockPos(927_000, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 5, 4);
            wall(level, pos, 3, 3, Direction.SOUTH);
            for (int c = 0; c < 3; c++) {
                for (int r = 0; r < 3; r++) {
                    assertCell(helper, level, at(pos, c, r), 3, 3, c, r, CameraRules.NO_ID, "in a 3 x 3 wall");
                }
            }
            helper.assertTrue(screen(level, pos).drawsPicture() && !screen(level, at(pos, 1, 1)).drawsPicture(), "only the bottom-left screen draws");
            BlockPos aside = at(pos, 3, 0);
            place(level, aside, Direction.EAST);
            assertCell(helper, level, aside, 1, 1, 0, 0, CameraRules.NO_ID, "a screen facing east beside a wall facing south");
            assertCell(helper, level, pos, 3, 3, 0, 0, CameraRules.NO_ID, "the wall, beside a screen facing east");

            com.voidreclaimer.shipcam.ScreenJoin.setFeed(screen(level, at(pos, 2, 2)), 77);
            level.removeBlock(at(pos, 1, 1), false);
            assertCell(helper, level, at(pos, 0, 0), 3, 1, 0, 0, 77, "the bottom row, its middle broken");
            assertCell(helper, level, at(pos, 2, 0), 3, 1, 2, 0, 77, "the bottom row, its middle broken");
            assertCell(helper, level, at(pos, 0, 2), 1, 2, 0, 1, 77, "the left column above, its middle broken");
            assertCell(helper, level, at(pos, 2, 1), 1, 2, 0, 0, 77, "the right column above, its middle broken");
            assertCell(helper, level, at(pos, 1, 2), 1, 1, 0, 0, 77, "the top middle, its middle broken");
            clear(level, pos, 5, 4);
            helper.succeed();
        });
    }

    /**
     * A wall 9 wide and 7 high, placed row by row: the most one screen takes is 8 by 6, and the rest make their own screens (the top row
     * 8 by 1, the ninth column 1 by 6 and its top 1 by 1).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aJoinedScreenStopsAtEightWideAndSixHigh(GameTestHelper helper) {
        BlockPos pos = new BlockPos(927_000, 120, 40);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 10, 8);
            wall(level, pos, 9, 7, Direction.SOUTH);
            assertCell(helper, level, at(pos, 7, 5), 8, 6, 7, 5, CameraRules.NO_ID, "the top-right of the biggest screen");
            assertCell(helper, level, at(pos, 0, 6), 8, 1, 0, 0, CameraRules.NO_ID, "the seventh row");
            assertCell(helper, level, at(pos, 8, 5), 1, 6, 0, 5, CameraRules.NO_ID, "the ninth column");
            assertCell(helper, level, at(pos, 8, 6), 1, 1, 0, 0, CameraRules.NO_ID, "the top of the ninth column");
            clear(level, pos, 10, 8);
            helper.succeed();
        });
    }

    /**
     * A screen of a joined screen taken as a piston or a contraption takes a block (no break, so not cut at once) leaves the rest cut a
     * moment later, when the screens beside it look.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aScreenTakenAsAPistonTakesItLeavesTheRestCutAMomentLater(GameTestHelper helper) {
        BlockPos pos = new BlockPos(927_000, 120, 80);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 4, 2);
            wall(level, pos, 3, 1, Direction.SOUTH);
            com.voidreclaimer.shipcam.ScreenJoin.setFeed(screen(level, pos), 5);
            level.setBlock(at(pos, 2, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_MOVE_BY_PISTON);
            assertCell(helper, level, pos, 3, 1, 0, 0, 5, "the same tick the third screen was taken");
            helper.runAfterDelay(5, () -> {
                assertCell(helper, level, at(pos, 0, 0), 2, 1, 0, 0, 5, "a moment after the third screen was taken");
                assertCell(helper, level, at(pos, 1, 0), 2, 1, 1, 0, 5, "a moment after the third screen was taken");
                clear(level, pos, 4, 2);
                helper.succeed();
            });
        });
    }

    /**
     * A linked Feed Card used on one screen of a joined screen gives the whole of it a copy of its camera, and keeps the camera itself; used
     * again it says the screen shows it already; an unlinked card changes nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFeedCardGivesAJoinedScreenACopyOfItsCamera(GameTestHelper helper) {
        BlockPos pos = new BlockPos(927_000, 120, 120);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos, 4, 2);
            BlockPos cameraAt = at(pos, 3, 0);
            level.setBlock(cameraAt, ModBlocks.HULL_CAMERA.get().defaultBlockState(), 3);
            HullCameraBlockEntity camera = (HullCameraBlockEntity) level.getBlockEntity(cameraAt);
            wall(level, pos, 2, 1, Direction.SOUTH);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 2.5);
            ItemStack card = new ItemStack(ModItems.FEED_CARD.get());
            FeedCardItem.link(card, camera);
            CameraLink linked = card.get(ModDataComponents.CAMERA_LINK.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, card);
            try {
                FeedCardGameTests.useOn(player, at(pos, 1, 0));
                assertCell(helper, level, at(pos, 0, 0), 2, 1, 0, 0, camera.id(), "the other screen, the card used on one");
                assertCell(helper, level, at(pos, 1, 0), 2, 1, 1, 0, camera.id(), "the screen the card was used on");
                CameraLink after = player.getMainHandItem().get(ModDataComponents.CAMERA_LINK.get());
                helper.assertTrue(linked.equals(after), "the card held " + linked + " and holds " + after + " after it set a screen");
                helper.assertTrue("message.void_reclaimer.feed_card.screen_same".equals(key(FeedCardItem.show(player.getMainHandItem(), screen(level, pos)))),
                        "used again, the card says something else");

                ItemStack empty = new ItemStack(ModItems.FEED_CARD.get());
                helper.assertTrue("message.void_reclaimer.feed_card.screen_empty".equals(key(FeedCardItem.show(empty, screen(level, pos)))),
                        "an unlinked card says something else");
                assertCell(helper, level, at(pos, 1, 0), 2, 1, 1, 0, camera.id(), "after an unlinked card was used");
            } finally {
                TestPlayers.remove(player);
                clear(level, pos, 4, 2);
            }
            helper.succeed();
        });
    }

    /**
     * A wall facing north, whose right is west (the other walls face south, right east), joins with each cell where it is, so a sign
     * slip in the plane's columns shows; screens facing opposite ways side by side in one plane never join, either placed first; and a
     * screen facing east never joins one facing north under it, though the two count the same column there.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWallFacingNorthJoinsAndOppositeScreensInOnePlaneDoNot(GameTestHelper helper) {
        // x equals z here, so a screen facing north and one facing east count their columns alike (-x and -z): only the facing check
        // keeps the two in the same column apart.
        BlockPos pos = new BlockPos(927_000, 120, 927_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos corner = pos.east(6);
            clear(level, pos, 8, 3);
            for (int r = 0; r < 2; r++) {
                for (int c = 0; c < 3; c++) {
                    place(level, corner.west(c).above(r), Direction.NORTH);
                }
            }
            for (int c = 0; c < 3; c++) {
                for (int r = 0; r < 2; r++) {
                    assertCell(helper, level, corner.west(c).above(r), 3, 2, c, r, CameraRules.NO_ID, "in a 3 x 2 wall facing north");
                }
            }
            helper.assertTrue(screen(level, corner).drawsPicture() && !screen(level, corner.west(2)).drawsPicture(),
                    "a wall facing north is drawn by its east end, its bottom-left seen from the front");

            place(level, pos.east(1), Direction.NORTH);
            place(level, pos, Direction.SOUTH);
            assertCell(helper, level, pos, 1, 1, 0, 0, CameraRules.NO_ID, "a screen facing south placed beside one facing north");
            assertCell(helper, level, pos.east(1), 1, 1, 0, 0, CameraRules.NO_ID, "a screen facing north beside one facing south placed after it");
            place(level, pos.above(2), Direction.SOUTH);
            place(level, pos.east(1).above(2), Direction.NORTH);
            assertCell(helper, level, pos.east(1).above(2), 1, 1, 0, 0, CameraRules.NO_ID, "a screen facing north placed beside one facing south");
            assertCell(helper, level, pos.above(2), 1, 1, 0, 0, CameraRules.NO_ID, "a screen facing south beside one facing north placed after it");

            BlockPos corner2 = pos.west(2).north(2);
            place(level, corner2, Direction.NORTH);
            place(level, corner2.above(), Direction.EAST);
            assertCell(helper, level, corner2.above(), 1, 1, 0, 0, CameraRules.NO_ID, "a screen facing east placed on one facing north, in one column");
            assertCell(helper, level, corner2, 1, 1, 0, 0, CameraRules.NO_ID, "a screen facing north under one facing east, in one column");
            level.setBlock(corner2, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(corner2.above(), Blocks.AIR.defaultBlockState(), 3);
            clear(level, pos, 8, 3);
            helper.succeed();
        });
    }

    /** The place of plane cell ({@code column}, {@code row}) of a wall facing south whose bottom-left screen is at {@code pos}. */
    static BlockPos at(BlockPos pos, int column, int row) {
        return pos.east(column).above(row);
    }

    /** Places a screen facing {@code facing} at {@code pos} as a player does, so it joins those beside it. */
    static VideoScreenBlockEntity place(ServerLevel level, BlockPos pos, Direction facing) {
        BlockState state = ModBlocks.VIDEO_SCREEN.get().defaultBlockState().setValue(VideoScreenBlock.FACING, facing);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, state, 3);
        state.getBlock().setPlacedBy(level, pos, state, null, new ItemStack(ModItems.VIDEO_SCREEN.get()));
        return (VideoScreenBlockEntity) level.getBlockEntity(pos);
    }

    /** Places a wall facing {@code facing}, {@code wide} by {@code high}, row by row from the bottom-left, each row left to right. */
    static void wall(ServerLevel level, BlockPos pos, int wide, int high, Direction facing) {
        for (int r = 0; r < high; r++) {
            for (int c = 0; c < wide; c++) {
                place(level, at(pos, c, r), facing);
            }
        }
    }

    static void clear(ServerLevel level, BlockPos pos, int wide, int high) {
        for (int r = 0; r < high; r++) {
            for (int c = 0; c < wide; c++) {
                level.setBlock(at(pos, c, r), Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    static VideoScreenBlockEntity screen(ServerLevel level, BlockPos pos) {
        return (VideoScreenBlockEntity) level.getBlockEntity(pos);
    }

    static void assertCell(GameTestHelper helper, ServerLevel level, BlockPos pos, int wide, int high, int column, int row, int feed, String where) {
        helper.assertTrue(level.getBlockEntity(pos) instanceof VideoScreenBlockEntity, where + ": no screen at " + pos);
        VideoScreenBlockEntity screen = screen(level, pos);
        helper.assertTrue(screen.wide() == wide && screen.high() == high && screen.column() == column && screen.row() == row && screen.feed() == feed,
                where + ": the screen at " + pos + " is column " + screen.column() + ", row " + screen.row() + " of " + screen.wide() + " by "
                        + screen.high() + ", feed " + screen.feed() + "; not column " + column + ", row " + row + " of " + wide + " by " + high + ", feed " + feed);
    }

    private static String key(net.minecraft.network.chat.Component said) {
        return said.getContents() instanceof TranslatableContents t ? t.getKey() : said.getString();
    }
}
