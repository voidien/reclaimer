package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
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
import org.joml.Quaterniond;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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

    /**
     * A 3 x 2 floor and a 3 x 2 ceiling, both with their up edge east, placed screen by screen, are one screen each with every cell where it
     * is: a floor counts its columns south (its right seen from above), a ceiling north (seen from below), and both count rows east, so a
     * mirror or a row slip shows. The floor's picture box covers it, and a floor screen taken as a piston takes it, whose only neighbour
     * lies along the up edge, still leaves the rest cut a moment later. A player looking steeply down places a floor screen with its up
     * edge the way they look; steeply up, a ceiling one with its up edge toward them; else a wall one facing them.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFloorAndACeilingJoinWithEachCellWhereItIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(927_000, 120, 200);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos ceiling = pos.above(3).south(2);
            BlockPos pair = pos.above(6);
            clearCube(level, pos, 8);
            for (int r = 0; r < 2; r++) {
                for (int c = 0; c < 3; c++) {
                    place(level, pos.south(c).east(r), AttachFace.FLOOR, Direction.EAST);
                    place(level, ceiling.north(c).east(r), AttachFace.CEILING, Direction.EAST);
                }
            }
            for (int r = 0; r < 2; r++) {
                for (int c = 0; c < 3; c++) {
                    assertCell(helper, level, pos.south(c).east(r), 3, 2, c, r, CameraRules.NO_ID, "in a 3 x 2 floor, its up edge east");
                    assertCell(helper, level, ceiling.north(c).east(r), 3, 2, c, r, CameraRules.NO_ID, "in a 3 x 2 ceiling, its up edge east");
                }
            }
            helper.assertTrue(screen(level, pos).drawsPicture() && screen(level, ceiling).drawsPicture(),
                    "the floor is drawn from its north-west screen, the ceiling from its south-west one");
            AABB box = screen(level, pos.south(2).east(1)).pictureBox();
            AABB want = new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 2, pos.getY() + 1, pos.getZ() + 3);
            helper.assertTrue(box.equals(want), "the floor's picture box is " + box + ", not " + want);

            place(level, pair, AttachFace.FLOOR, Direction.EAST);
            place(level, pair.east(), AttachFace.FLOOR, Direction.EAST);
            assertCell(helper, level, pair, 1, 2, 0, 0, CameraRules.NO_ID, "a floor screen with another east of it, its up edge east");
            level.setBlock(pair.east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_MOVE_BY_PISTON);

            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 9, pos.getZ() + 0.5);
            try {
                player.setYRot(0);
                BlockState looking = placed(player, 80, pos.above(8));
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.FLOOR && looking.getValue(VideoScreenBlock.FACING) == Direction.SOUTH,
                        "looking south and down, the screen is " + looking + ", not a floor one with its up edge south");
                looking = placed(player, -80, pos.above(8));
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.CEILING && looking.getValue(VideoScreenBlock.FACING) == Direction.NORTH,
                        "looking south and up, the screen is " + looking + ", not a ceiling one with its up edge north");
                looking = placed(player, 30, pos.above(8));
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.WALL && looking.getValue(VideoScreenBlock.FACING) == Direction.NORTH,
                        "looking south and a little down, the screen is " + looking + ", not a wall one facing north");
                player.setShiftKeyDown(true);
                looking = placed(player, 0, pos.above(8), Direction.UP);
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.FLOOR && looking.getValue(VideoScreenBlock.FACING) == Direction.SOUTH,
                        "sneaking, looking level south at a block's top, the screen is " + looking + ", not a floor one with its up edge south");
                looking = placed(player, 80, pos.above(8), Direction.DOWN);
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.CEILING && looking.getValue(VideoScreenBlock.FACING) == Direction.NORTH,
                        "sneaking, looking south and down at a block's underside, the screen is " + looking + ", not a ceiling one with its up edge north");
                looking = placed(player, 80, pos.above(8), Direction.EAST);
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.WALL && looking.getValue(VideoScreenBlock.FACING) == Direction.EAST,
                        "sneaking, looking south and down at a block's east side, the screen is " + looking + ", not a wall one facing east");
                // Held by the world's blocks, the screen lies by the player's own frame (n1217h-idea-screen-own-frame).
                player.setShiftKeyDown(false);
                Holds.holdInWorld(player, Direction.EAST, 0.08, HoldRule.axis(Direction.EAST));
                player.setYRot(90);
                looking = placed(player, 53, pos.above(8));
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.FLOOR && looking.getValue(VideoScreenBlock.FACING) == Direction.EAST,
                        "standing on a wall, up east, looking west and down across the world's floor, the screen is " + looking
                                + ", not a floor one with its up edge toward the player's head, east");
                Holds.release(player);
                Holds.holdInWorld(player, Direction.DOWN, 0.08, HoldRule.axis(Direction.DOWN));
                looking = placed(player, -80, pos.above(8));
                // A held player's view comes from its hold's look, not the yaw set here: its far edge is the way it really looks.
                Vec3 view = player.getViewVector(1.0f);
                Direction ahead = Direction.getNearest(view.x, 0, view.z);
                helper.assertTrue(view.y > 0.9, "standing on a ceiling, the player looks at its feet, up in the world, not along " + view);
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.CEILING && looking.getValue(VideoScreenBlock.FACING) == ahead,
                        "standing on a ceiling, looking " + ahead + " at the floor under its feet, the screen is " + looking
                                + ", not a ceiling one with its far edge, " + ahead + ", up");
            } finally {
                Holds.release(player);
                TestPlayers.remove(player);
            }
            helper.runAfterDelay(5, () -> {
                assertCell(helper, level, pair, 1, 1, 0, 0, CameraRules.NO_ID, "a moment after the floor screen east of it was taken");
                clearCube(level, pos, 8);
                helper.succeed();
            });
        });
    }

    /**
     * A floor screen beside a wall screen in one block row never joins it, nor a ceiling screen beside a wall one, all facing north. At
     * these spots the plane's numbers of the two match (a wall's row is its height, 1,900, and a floor's or ceiling's is its distance
     * north, z = -1,900; a floor's column, x, matches a wall's, -x, only at x = 1 beside x = 0), so only the check on where a screen
     * hangs keeps each pair apart.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFloorOrCeilingScreenBesideAWallScreenDoesNotJoin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1_900, -1_900);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clearCube(level, pos, 7);
            place(level, pos.west(), AttachFace.WALL, Direction.NORTH);
            place(level, pos, AttachFace.FLOOR, Direction.NORTH);
            assertCell(helper, level, pos, 1, 1, 0, 0, CameraRules.NO_ID, "a floor screen placed beside a wall screen in its row");
            assertCell(helper, level, pos.west(), 1, 1, 0, 0, CameraRules.NO_ID, "a wall screen beside a floor screen placed after it");
            BlockPos ceiling = pos.east(4);
            place(level, ceiling.west(), AttachFace.WALL, Direction.NORTH);
            place(level, ceiling, AttachFace.CEILING, Direction.NORTH);
            assertCell(helper, level, ceiling, 1, 1, 0, 0, CameraRules.NO_ID, "a ceiling screen placed beside a wall screen in its row");
            assertCell(helper, level, ceiling.west(), 1, 1, 0, 0, CameraRules.NO_ID, "a wall screen beside a ceiling screen placed after it");
            clearCube(level, pos, 7);
            helper.succeed();
        });
    }

    /**
     * Two floor screens side by side, one with its up edge north and one east, never join. Near x = 0, z = 0 the two count the same
     * cells (north's column x and row -z; east's column z and row x), so only the facing check keeps them apart.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void twoFloorScreensFacingDifferentWaysDoNotJoin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1_900, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clearCube(level, pos, 4);
            place(level, pos.north(), AttachFace.FLOOR, Direction.NORTH);
            place(level, pos, AttachFace.FLOOR, Direction.EAST);
            assertCell(helper, level, pos, 1, 1, 0, 0, CameraRules.NO_ID, "a floor screen, up edge east, placed beside one with its up edge north");
            assertCell(helper, level, pos.north(), 1, 1, 0, 0, CameraRules.NO_ID, "a floor screen, up edge north, beside one with its up edge east");
            clearCube(level, pos, 4);
            helper.succeed();
        });
    }

    /**
     * On a deck turned a quarter about east-west (its up toward the world's north), a player north of it looking level south looks
     * straight down at it and gets a floor screen; looking straight down in the world they look along the deck and get a wall screen: the
     * floor, wall or ceiling is chosen in the ship's frame, as the up edge is, not by the world's pitch (the review of
     * cam-screen-six-faces).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aScreenOnATurnedDeckIsPlacedByTheLookInTheShipsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(929_500, 150, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond().rotateX(Math.toRadians(-90)), (level, top) -> {});
            Vec3 up = deck.ship().logicalPose().transformNormal(new Vec3(0, 1, 0));
            helper.assertTrue(up.z < -0.99, "the turned deck's up is " + up + ", not the world's north");
            BlockPos against = BlockPos.containing(deck.top()).below();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 3.5);
            try {
                player.setYRot(0);
                BlockState looking = placed(player, 0, against);
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.FLOOR,
                        "looking level south (view " + player.getViewVector(1.0f) + ") at a deck whose up is north, the screen is " + looking + ", not a floor one");
                looking = placed(player, 89, against);
                helper.assertTrue(looking.getValue(VideoScreenBlock.FACE) == AttachFace.WALL,
                        "looking straight down in the world, along a deck whose up is north, the screen is " + looking + ", not a wall one");
            } finally {
                TestPlayers.remove(player);
                HeldDecks.removeShipsNear(space, pos, 16);
            }
            helper.succeed();
        });
    }

    /** The state a Video Screen placed by {@code player}, looking {@code pitch} degrees down, against the top of {@code against} takes. */
    private static BlockState placed(ServerPlayer player, float pitch, BlockPos against) {
        return placed(player, pitch, against, Direction.UP);
    }

    /** The state a Video Screen placed by {@code player}, looking {@code pitch} degrees down, against {@code side} of {@code against} takes. */
    private static BlockState placed(ServerPlayer player, float pitch, BlockPos against, Direction side) {
        player.setXRot(pitch);
        ItemStack stack = new ItemStack(ModItems.VIDEO_SCREEN.get());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(against).relative(side, 0.5), side, against, false);
        return ModBlocks.VIDEO_SCREEN.get().getStateForPlacement(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit));
    }

    /** Clears every block within {@code reach} of {@code pos}, each way. */
    static void clearCube(ServerLevel level, BlockPos pos, int reach) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    /** The place of plane cell ({@code column}, {@code row}) of a wall facing south whose bottom-left screen is at {@code pos}. */
    /** The real computer of {@link #aRealComputerDrawsOnTheJoinedScreenAboveItOverItsPicture}. */
    private static final int REAL_SCREEN_SCENE = 1_296_001;

    /**
     * A real computer under the right-hand screen of a joined screen two wide (cam-screen-display): {@code display.list()} names it
     * {@code "top"}, its handle is a public 2D display of the whole joined screen, 64 by 32 pixels; a layer made without
     * {@code public = true} is {@code private}; a public one in shares takes a text and a gauge; a camera {@code feed}, a kind it lacks and
     * a frame it lacks are {@code unsupported}; a batch with one bad object puts nothing. The scene is kept by the bottom-left screen, which
     * draws the picture, and rides its update tag, never its save. Joining another screen lets it go; so does the computer going.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "cc_real_screen")
    public static void aRealComputerDrawsOnTheJoinedScreenAboveItOverItsPicture(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_296_000, 80, 0);
        BlockPos left = at.above().west(), right = at.above(), third = at.above().east();
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, left, 3, 1);
            place(level, left, Direction.SOUTH);
            place(level, right, Direction.SOUTH);
            assertCell(helper, level, right, 2, 1, 1, 0, CameraRules.NO_ID, "the right screen of two");
            com.voidreclaimer.shipcam.ScreenJoin.setFeed(screen(level, right), 41);
            dan200.computercraft.api.filesystem.WritableMount folder;
            try {
                dan200.computercraft.api.filesystem.WritableMount own = dan200.computercraft.api.ComputerCraftAPI.createSaveDirMount(
                        level.getServer(), "computer/" + REAL_SCREEN_SCENE, 1_000_000L);
                com.voidreclaimer.gametest.cc.CCRealComputerGameTests.forgetWhole(own, "drawn.txt");
                folder = com.voidreclaimer.gametest.cc.CCRealComputerGameTests.startComputerWith(helper, level, at, REAL_SCREEN_SCENE,
                        com.voidreclaimer.gametest.cc.CCRealComputerGameTests.WRITE_WHOLE + """
                        local said = {}
                        local function note(...)
                          local got = table.pack(...)
                          local out = {}
                          for i = 1, got.n do out[i] = tostring(got[i]) end
                          said[#said + 1] = table.concat(out, " ")
                        end
                        note(table.concat(display.list(), ","))
                        local screen = display.get("top")
                        note(screen.getType())
                        local caps = screen.getCapabilities()
                        note(caps.dimensions, table.concat(caps.kinds, ","), table.concat(caps.frames, ","), table.concat(caps.units, ","), caps.public)
                        local size = screen.getSize()
                        note(size.width, size.height, size.wide, size.high)
                        note(screen.setLayer("hidden", {}))
                        note(screen.setLayer("ui", { public = true, units = "0..1" }))
                        note(screen.put("ui", "title", { kind = "text", text = "DOCK 3", x = 0.05, y = 0.1, colour = "lime" }))
                        note(screen.put("ui", "fuel", { kind = "gauge", x = 0.05, y = 0.6, w = 0.9, value = 0.5, label = "Fuel" }))
                        note(screen.put("ui", "cam", { kind = "feed", camera = 41 }))
                        note(screen.put("ui", "ring", { kind = "circle" }))
                        note(screen.setLayer("ui", { frame = "world" }))
                        note(screen.setLayer("ui", { units = "cells" }))
                        note(screen.putAll("ui", { box = { kind = "rect", w = 0.5, h = 0.5, fill = false }, zz = { kind = "rect", w = -1 } }))
                        note(screen.setLayer("ui", { public = false }))
                        note(peripheral.wrap("top").getFeed())
                        writeWhole("drawn.txt", table.concat(said, "\\n"))
                        """);
            } catch (java.io.IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            dan200.computercraft.api.filesystem.WritableMount written = folder;
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        com.voidreclaimer.gametest.cc.CCRealComputerGameTests.pace();
                        try {
                            helper.assertTrue(written.exists("drawn.txt"), "the program has not drawn yet");
                        } catch (java.io.IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                        }
                    })
                    .thenExecute(() -> {
                        String said;
                        try {
                            said = com.voidreclaimer.gametest.cc.CCRealComputerGameTests.read(written, "drawn.txt").strip();
                        } catch (java.io.IOException e) {
                            helper.fail("reading the computer's folder: " + e);
                            return;
                        }
                        helper.assertTrue(said.equals(String.join("\n", "top", "void_reclaimer:video_screen",
                                        "2 text,rect,line,gauge screen pixels,0..1 true", "64 32 2 1", "false private", "true", "true", "true",
                                        "false unsupported", "false unsupported", "false unsupported", "false unsupported", "false bad_object zz",
                                        "false private", "41")),
                                "the program's calls said:\n" + said);
                        VideoScreenBlockEntity origin = screen(level, left);
                        var layers = origin.scene().layers().get(REAL_SCREEN_SCENE);
                        helper.assertTrue(layers != null && layers.keySet().equals(java.util.Set.of("ui")),
                                "the bottom-left screen keeps only the public layer: " + origin.scene().layers());
                        helper.assertTrue(java.util.List.copyOf(layers.get("ui").objects().keySet()).equals(java.util.List.of("title", "fuel")),
                                "the public layer holds " + layers.get("ui").objects().keySet());
                        helper.assertTrue(layers.get("ui").options().share(), "the layer is not in shares");
                        helper.assertTrue(screen(level, right).scene().isEmpty(), "the screen beside the computer kept a scene of its own");
                        byte[] sent = origin.getUpdateTag(level.registryAccess()).getByteArray("scene");
                        helper.assertTrue(com.voidreclaimer.shipcam.ScreenScene.decode(sent).equals(origin.scene().layers()),
                                "the update tag carries another scene: " + com.voidreclaimer.shipcam.ScreenScene.decode(sent));
                        helper.assertTrue(!origin.saveWithoutMetadata(level.registryAccess()).contains("scene"), "the scene was saved");
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(screen(level, left).scene().isEmpty(), "the scene outlived its computer"))
                    .thenExecute(() -> {
                        // A scene a joined screen keeps goes when it joins another screen: its size and bottom-left screen change.
                        VideoScreenBlockEntity origin = screen(level, left);
                        origin.editScene(scene -> scene.setLayer(5, 0, "kept", com.voidreclaimer.shipcam.ScreenObjects.options(null).value(),
                                new com.voidreclaimer.shipcam.ScreenScene.Limits(4, 4)));
                        helper.assertTrue(!origin.scene().isEmpty(), "the scene took no layer");
                        place(level, third, Direction.SOUTH);
                        assertCell(helper, level, left, 3, 1, 0, 0, 41, "the left screen of three");
                        helper.assertTrue(screen(level, left).scene().isEmpty(), "the scene outlived its joined screen's join: "
                                + screen(level, left).scene().layers());
                        clear(level, left, 3, 1);
                    })
                    .thenSucceed();
        });
    }

    static BlockPos at(BlockPos pos, int column, int row) {
        return pos.east(column).above(row);
    }

    /** Places a screen facing {@code facing} at {@code pos} as a player does, so it joins those beside it. */
    static VideoScreenBlockEntity place(ServerLevel level, BlockPos pos, Direction facing) {
        return place(level, pos, AttachFace.WALL, facing);
    }

    /** Places a screen hanging on {@code face}, its {@code facing} as {@link VideoScreenBlock#FACING} says, as a player does. */
    static VideoScreenBlockEntity place(ServerLevel level, BlockPos pos, AttachFace face, Direction facing) {
        BlockState state = ModBlocks.VIDEO_SCREEN.get().defaultBlockState().setValue(VideoScreenBlock.FACING, facing).setValue(VideoScreenBlock.FACE, face);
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
