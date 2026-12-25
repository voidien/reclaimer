package com.voidreclaimer.gametest.ships;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.FloatingClutterBlock;
import com.voidreclaimer.hull.PlantTrayBlock;
import com.voidreclaimer.hull.PosterBlock;
import com.voidreclaimer.hull.SuitRackBlock;
import com.voidreclaimer.hull.TableBlock;
import com.voidreclaimer.hull.TableBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.shipcam.CameraRules;
import com.voidreclaimer.shipcam.ScreenJoin;
import com.voidreclaimer.shipcam.VideoScreenBlock;
import com.voidreclaimer.shipcam.VideoScreenBlockEntity;
import com.voidreclaimer.shipcam.WallPicture;
import com.voidreclaimer.shipcam.WallScreenBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The pieces that make a cabin lived in: what a hand does with each, and what comes back. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class LivedInGameTests {
    /** A click with {@code stack} in hand on the middle of the {@code face} of the block at {@code at}. */
    private static void use(ServerPlayer player, BlockPos at, Direction face, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 where = Vec3.atCenterOf(at).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.45));
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(where, face, at, false));
    }

    private static void clear(ServerLevel level, BlockPos middle) {
        BlockPos.betweenClosed(middle.offset(-2, -2, -2), middle.offset(2, 2, 2)).forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16));
        level.getEntitiesOfClass(ItemEntity.class, new AABB(middle).inflate(4)).forEach(ItemEntity::discard);
    }

    private static int lying(ServerLevel level, BlockPos near, net.minecraft.world.item.Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(4)).stream().filter(drop -> drop.getItem().is(item)).mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    /** One of what is in hand goes on the table's top, for the hand that laid it and the save; the next is refused, an empty hand takes it back, and a broken table drops it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTableHoldsOneItemAndGivesItBack(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_636_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, at);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            level.setBlock(at, ModBlocks.TABLE.get().defaultBlockState(), 3);
            TableBlockEntity table = (TableBlockEntity) level.getBlockEntity(at);
            player.setYRot(90);
            use(player, at, Direction.NORTH, new ItemStack(Items.EMERALD, 3));
            helper.assertTrue(table.item().isEmpty(), "an item used on the table's side went on it");
            use(player, at, Direction.UP, new ItemStack(Items.EMERALD, 3));
            helper.assertTrue(table.item().is(Items.EMERALD) && table.item().getCount() == 1 && player.getMainHandItem().getCount() == 2,
                    "of 3 emeralds the table has " + table.item() + " and the hand " + player.getMainHandItem());
            helper.assertTrue(table.turn() == 2, "laid down by someone who looks west it lies turned " + table.turn() + " eighths");
            use(player, at, Direction.UP, new ItemStack(Items.STONE, 2));
            helper.assertTrue(table.item().is(Items.EMERALD) && player.getMainHandItem().getCount() == 2 && level.getBlockState(at.above()).isAir(), "a full table took a stone, or it went on top");

            TableBlockEntity again = new TableBlockEntity(at, level.getBlockState(at));
            again.loadCustomOnly(table.saveCustomOnly(level.registryAccess()), level.registryAccess());
            helper.assertTrue(again.item().is(Items.EMERALD) && again.turn() == 2, "saved and loaded, the table has " + again.item() + " turned " + again.turn());

            player.getInventory().clearContent();
            use(player, at, Direction.UP, ItemStack.EMPTY);
            helper.assertTrue(table.item().isEmpty() && player.getInventory().countItem(Items.EMERALD) == 1, "an empty hand left " + table.item() + " and has " + player.getInventory().countItem(Items.EMERALD));
            use(player, at, Direction.UP, new ItemStack(Items.EMERALD));
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the last emerald is on the table and in the hand");
            level.destroyBlock(at, true);
            helper.runAfterDelay(2, () -> {
                int emeralds = lying(level, at, Items.EMERALD), tables = lying(level, at, ModBlocks.TABLE.get().asItem());
                clear(level, at);
                helper.assertTrue(emeralds == 1 && tables == 1, "a broken table dropped " + emeralds + " emeralds and " + tables + " tables");
                helper.succeed();
            });
        });
    }

    /** Three tables in a row stand on the four legs at its ends, come apart when the middle one goes, and turn with a ship. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tablesSideBySideAreOneLongOne(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_636_100, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 1.5);
            try {
                clear(level, at);
                for (int x = -1; x <= 1; x++) {
                    level.setBlock(at.offset(x, -1, 0), Blocks.STONE.defaultBlockState(), 3);
                    use(player, at.offset(x, -1, 0), Direction.UP, new ItemStack(ModBlocks.TABLE.get()));
                }
                helper.assertTrue(legs(level, at.west()) == 2 && legs(level, at) == 0 && legs(level, at.east()) == 2,
                        "three in a row have " + legs(level, at.west()) + ", " + legs(level, at) + " and " + legs(level, at.east()) + " legs");
                level.removeBlock(at, false);
                helper.assertTrue(legs(level, at.west()) == 4 && legs(level, at.east()) == 4, "with the middle one gone " + legs(level, at.west()) + " and " + legs(level, at.east()));
                for (BlockState state : ModBlocks.TABLE.get().getStateDefinition().getPossibleStates()) {
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        boolean joined = state.getValue(TableBlock.JOINS.get(side));
                        helper.assertTrue(state.rotate(Rotation.CLOCKWISE_90).getValue(TableBlock.JOINS.get(side.getClockWise())) == joined, state + " turned loses its " + side);
                        helper.assertTrue(state.mirror(Mirror.LEFT_RIGHT).getValue(TableBlock.JOINS.get(Mirror.LEFT_RIGHT.mirror(side))) == joined, state + " mirrored loses its " + side);
                    }
                }
            } finally {
                clear(level, at);
            }
            helper.succeed();
        });
    }

    private static int legs(ServerLevel level, BlockPos table) {
        BlockState state = level.getBlockState(table);
        return (int) Direction.Plane.HORIZONTAL.stream().filter(side -> TableBlock.leg(state, side)).count();
    }

    /** Whatever is in hand, a stool is sat on and stays a stool: a dye makes one of Create's own seats of another colour. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aStoolIsSatOnWithAnythingInHand(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_637_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, at);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 1.5);
            Block stool = ModBlocks.STOOL.get();
            try {
                level.setBlock(at, stool.defaultBlockState(), 3);
                for (ItemStack held : new ItemStack[] {ItemStack.EMPTY, new ItemStack(Items.RED_DYE), new ItemStack(Items.STONE)}) {
                    use(player, at, Direction.UP, held);
                    helper.assertTrue(player.isPassenger() && SeatBlock.isSeatOccupied(level, at) && level.getBlockState(at).is(stool), "with " + held + " in hand: seated " + player.isPassenger() + " on " + level.getBlockState(at));
                    player.stopRiding();
                    level.getEntitiesOfClass(com.simibubi.create.content.contraptions.actors.seat.SeatEntity.class, new AABB(at)).forEach(net.minecraft.world.entity.Entity::discard);
                }
            } finally {
                clear(level, at);
            }
            helper.succeed();
        });
    }

    private static WallScreenBlockEntity screen(ServerLevel level, BlockPos at) {
        if (!level.getBlockState(at).is(ModBlocks.WALL_SCREEN.get())) {
            BlockState state = ModBlocks.WALL_SCREEN.get().defaultBlockState().setValue(VideoScreenBlock.FACING, Direction.SOUTH).setValue(VideoScreenBlock.FACE, AttachFace.WALL);
            level.setBlock(at, state, 3);
            state.getBlock().setPlacedBy(level, at, state, null, ItemStack.EMPTY);
        }
        return (WallScreenBlockEntity) level.getBlockEntity(at);
    }

    /**
     * Two Wall Screens are one: an empty hand turns both to the next picture, a third joins in on it, and a save keeps it, also one this
     * version does not know. A camera's feed comes before the picture, and sneaking an empty hand turns it off. A Video Screen never joins.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWallScreenTurnsThroughItsPicturesAsOne(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_638_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 2.5);
            clear(level, at);
            try {
                WallScreenBlockEntity one = screen(level, at), two = screen(level, at.east());
                helper.assertTrue(one.wide() == 2 && one.picture() == WallPicture.ORBITS, "two new screens are " + one.wide() + " wide and show " + one.picture());
                use(player, at, Direction.SOUTH, ItemStack.EMPTY);
                helper.assertTrue(one.picture() == WallPicture.WAVES && two.picture() == WallPicture.WAVES, "turned once they show " + one.picture() + " and " + two.picture());
                WallScreenBlockEntity three = screen(level, at.west());
                helper.assertTrue(three.wide() == 3 && three.picture() == WallPicture.WAVES && one.picture() == WallPicture.WAVES, "a third beside them shows " + three.picture() + ", " + three.wide() + " wide");

                var tag = two.saveCustomOnly(level.registryAccess());
                WallScreenBlockEntity again = new WallScreenBlockEntity(at, level.getBlockState(at));
                again.loadCustomOnly(tag, level.registryAccess());
                helper.assertTrue(again.picture() == WallPicture.WAVES, "saved and loaded it shows " + again.picture());
                tag.putString("screen_picture", "of_a_later_version");
                again.loadCustomOnly(tag, level.registryAccess());
                helper.assertTrue(again.picture() == WallPicture.OFF && again.saveCustomOnly(level.registryAccess()).getString("screen_picture").equals("of_a_later_version"), "an unknown picture is not kept as saved");

                ScreenJoin.setFeed(one, 77);
                use(player, at, Direction.SOUTH, ItemStack.EMPTY);
                helper.assertTrue(one.feed() == 77 && one.picture() == WallPicture.WAVES, "with a camera on, a click left feed " + one.feed() + " and " + one.picture());
                player.setShiftKeyDown(true);
                use(player, at, Direction.SOUTH, ItemStack.EMPTY);
                player.setShiftKeyDown(false);
                helper.assertTrue(one.feed() == CameraRules.NO_ID && two.feed() == CameraRules.NO_ID && one.picture() == WallPicture.WAVES, "sneaking left feed " + one.feed() + " and " + one.picture());

                // Three wide and two high is one picture: one of the six draws it, and a press on any of them changes it for all.
                WallScreenBlockEntity[] six = {one, two, three, screen(level, at.west().below()), screen(level, at.below()), screen(level, at.east().below())};
                use(player, at.below(), Direction.SOUTH, ItemStack.EMPTY);
                for (WallScreenBlockEntity each : six) {
                    helper.assertTrue(each.wide() == 3 && each.high() == 2 && each.picture() == WallPicture.STARS, "of six, one is " + each.wide() + " by " + each.high() + " and shows " + each.picture());
                }
                helper.assertTrue(java.util.Arrays.stream(six).filter(VideoScreenBlockEntity::drawsPicture).count() == 1, "the six draw more or less than one picture");

                BlockState plain = ModBlocks.VIDEO_SCREEN.get().defaultBlockState().setValue(VideoScreenBlock.FACING, Direction.SOUTH).setValue(VideoScreenBlock.FACE, AttachFace.WALL);
                level.setBlock(at.above(), plain, 3);
                plain.getBlock().setPlacedBy(level, at.above(), plain, null, ItemStack.EMPTY);
                helper.assertTrue(one.high() == 2 && ((VideoScreenBlockEntity) level.getBlockEntity(at.above())).wide() == 1, "a Video Screen joined a Wall Screen");
            } finally {
                clear(level, at);
            }
            helper.succeed();
        });
    }

    /** An empty hand makes it the next thing, a full one does what it holds; nothing bumps into it, and it comes back as one item whatever it is. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void clutterIsTurnedThroughByAnEmptyHandAndBumpsNobody(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_639_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, at);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 1.5);
            level.setBlock(at, ModBlocks.FLOATING_CLUTTER.get().defaultBlockState(), 3);
            var met = java.util.EnumSet.noneOf(FloatingClutterBlock.Look.class);
            for (int i = 0; i < FloatingClutterBlock.Look.values().length; i++) {
                met.add(level.getBlockState(at).getValue(FloatingClutterBlock.LOOK));
                use(player, at, Direction.NORTH, ItemStack.EMPTY);
            }
            helper.assertTrue(met.size() == FloatingClutterBlock.Look.values().length && level.getBlockState(at).getValue(FloatingClutterBlock.LOOK) == FloatingClutterBlock.Look.MUG,
                    "an empty hand met " + met + " and came round to " + level.getBlockState(at));
            use(player, at, Direction.NORTH, new ItemStack(Items.STONE));
            helper.assertTrue(level.getBlockState(at).getValue(FloatingClutterBlock.LOOK) == FloatingClutterBlock.Look.MUG && level.getBlockState(at.north()).is(Blocks.STONE), "a stone in hand changed the clutter, or did not go down beside it");
            helper.assertTrue(level.getBlockState(at).getCollisionShape(level, at).isEmpty(), "the clutter can be bumped into");
            helper.assertTrue(level.getBlockState(at).getShape(level, at).min(Direction.Axis.Y) > 0, "in zero-G a hand finds it on the floor of its block");
            level.destroyBlock(at, true);
            helper.runAfterDelay(2, () -> {
                int clutter = lying(level, at, ModBlocks.FLOATING_CLUTTER.get().asItem());
                clear(level, at);
                helper.assertTrue(clutter == 1, "broken it dropped " + clutter);
                helper.succeed();
            });
        });
    }

    private static void assertRacks(GameTestHelper helper, ServerLevel level, BlockPos at, int expected, String how) {
        int racks = lying(level, at, ModBlocks.SUIT_RACK.get().asItem());
        helper.assertTrue(level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir() && racks == expected,
                how + " left " + level.getBlockState(at) + " under " + level.getBlockState(at.above()) + " and " + racks + " racks");
        clear(level, at);
    }

    /**
     * The two halves of a Suit Rack are one: it needs room for both, breaks whole by either for one item, for none in creative, and Create's
     * wrench turns and takes both. The Plant Tray beside it changes for an empty hand and keeps the way it faces.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSuitRackIsOnePieceAndAPlantTrayIsReplanted(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_869_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, at);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 1.5);
            Block rack = ModBlocks.SUIT_RACK.get();
            BlockPos floor = at.below(), top = at.above();
            try {
                level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(top, Blocks.STONE.defaultBlockState(), 3);
                use(player, floor, Direction.UP, new ItemStack(rack));
                helper.assertTrue(level.getBlockState(at).isAir(), "a rack went under a ceiling one block up");
                for (BlockPos half : new BlockPos[] {at, top}) {
                    stand(level, player, floor, at);
                    level.destroyBlock(half, true, player);
                    assertRacks(helper, level, at, 1, "broken by " + (half == at ? "the lower half" : "the upper half"));
                    stand(level, player, floor, at);
                    player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.gameMode.destroyBlock(half);
                    player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    assertRacks(helper, level, at, 0, "broken in creative by " + (half == at ? "the lower half" : "the upper half"));
                }
                stand(level, player, floor, at);
                Direction was = level.getBlockState(at).getValue(SuitRackBlock.FACING);
                ItemStack wrench = new ItemStack(com.simibubi.create.AllItems.WRENCH.get());
                use(player, top, Direction.UP, wrench);
                helper.assertTrue(level.getBlockState(top).is(rack) && level.getBlockState(top).getValue(SuitRackBlock.FACING) != was
                        && level.getBlockState(at).getValue(SuitRackBlock.FACING) == level.getBlockState(top).getValue(SuitRackBlock.FACING), "a wrench on the upper half left " + level.getBlockState(at) + " under " + level.getBlockState(top));
                player.getInventory().clearContent();
                player.setShiftKeyDown(true);
                use(player, top, Direction.UP, wrench);
                player.setShiftKeyDown(false);
                helper.assertTrue(level.getBlockState(at).isAir() && level.getBlockState(top).isAir() && player.getInventory().countItem(rack.asItem()) == 1,
                        "a sneaking wrench on the upper half left " + level.getBlockState(at) + " and gave " + player.getInventory().countItem(rack.asItem()));

                clear(level, at);
                BlockState tray = ModBlocks.PLANT_TRAY.get().defaultBlockState().setValue(PlantTrayBlock.FACING, Direction.EAST);
                level.setBlock(at, tray, 3);
                use(player, at, Direction.NORTH, ItemStack.EMPTY);
                helper.assertTrue(level.getBlockState(at) == tray.setValue(PlantTrayBlock.PLANTS, PlantTrayBlock.Plants.TOMATOES), "replanted it is " + level.getBlockState(at));
            } finally {
                clear(level, at);
            }
            helper.succeed();
        });
    }

    private static void stand(ServerLevel level, ServerPlayer player, BlockPos floor, BlockPos at) {
        clear(level, at);
        level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        use(player, floor, Direction.UP, new ItemStack(ModBlocks.SUIT_RACK.get()));
        level.setBlock(floor, Blocks.AIR.defaultBlockState(), 3);
        if (!level.getBlockState(at).is(ModBlocks.SUIT_RACK.get()) || !level.getBlockState(at.above()).is(ModBlocks.SUIT_RACK.get())) {
            throw new net.minecraft.gametest.framework.GameTestAssertException("a rack set down is " + level.getBlockState(at) + " under " + level.getBlockState(at.above()));
        }
    }

    /** A Poster goes on whichever face is clicked, thin and out of the way; an empty hand and a wrench change its picture and nothing else. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPosterGoesOnEveryFaceAndChangesItsPicture(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_870_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, at);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 1.5);
            try {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
                for (Direction face : Direction.values()) {
                    BlockPos on = at.relative(face);
                    use(player, at, face, new ItemStack(ModBlocks.POSTER.get()));
                    BlockState hung = level.getBlockState(on);
                    helper.assertTrue(hung.is(ModBlocks.POSTER.get()) && com.voidreclaimer.shipcam.ScreenPlane.out(hung.getValue(PosterBlock.FACE), hung.getValue(PosterBlock.FACING)) == face, "on the " + face + " side: " + hung);
                    AABB sheet = hung.getShape(level, on).bounds();
                    double off = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? sheet.min(face.getAxis()) : 1 - sheet.max(face.getAxis());
                    helper.assertTrue(off == 0 && sheet.max(face.getAxis()) - sheet.min(face.getAxis()) < 0.05, "on the " + face + " side it is " + sheet);
                    helper.assertTrue(hung.getCollisionShape(level, on).isEmpty(), "a poster can be bumped into");
                    use(player, on, face, ItemStack.EMPTY);
                    helper.assertTrue(level.getBlockState(on) == hung.cycle(PosterBlock.PICTURE), "an empty hand made " + level.getBlockState(on) + " of " + hung);
                    use(player, on, face, new ItemStack(com.simibubi.create.AllItems.WRENCH.get()));
                    helper.assertTrue(level.getBlockState(on) == hung.cycle(PosterBlock.PICTURE).cycle(PosterBlock.PICTURE), "a wrench made " + level.getBlockState(on) + " of " + hung);
                }
            } finally {
                clear(level, at);
            }
            helper.succeed();
        });
    }
}
