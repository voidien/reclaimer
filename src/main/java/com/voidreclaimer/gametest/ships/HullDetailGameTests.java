package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.ColumnPieceBlock;
import com.voidreclaimer.hull.EngineHousingBlock;
import com.voidreclaimer.hull.FacePieceBlock;
import com.voidreclaimer.hull.FloorPieceBlock;
import com.voidreclaimer.hull.HousingShape;
import com.voidreclaimer.hull.HullPipeBlock;
import com.voidreclaimer.hull.LightPower;
import com.voidreclaimer.hull.LightStripBlock;
import com.voidreclaimer.hull.NavLightBlock;
import com.voidreclaimer.hull.OnFace;
import com.voidreclaimer.hull.PortholeBlock;
import com.voidreclaimer.hull.BridgeConsoleBlock;
import com.voidreclaimer.hull.BunkBlock;
import com.voidreclaimer.hull.ShipLightBlock;
import com.voidreclaimer.hull.ShipLightBlockEntity;
import com.voidreclaimer.hull.TrimBlock;
import com.voidreclaimer.hull.TrimLine;
import com.voidreclaimer.hull.Turns;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The blocks that only make a hull look better (the owner's answer n1222b-q-details): what a click puts where, what it costs and what comes back. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class HullDetailGameTests {
    /** A click with what is in hand on the {@code face} of the block at {@code on}, at {@code x} and {@code z} of the face as if it were a floor. */
    private static BlockHitResult hit(BlockPos on, Direction face, double x, double z) {
        return new BlockHitResult(Vec3.atLowerCornerOf(on.relative(face)).add(OnFace.turned(face, new Vec3(x, 0, z))), face, on, false);
    }

    private static void click(ServerPlayer player, BlockPos on, Direction face, double x, double z) {
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit(on, face, x, z));
    }

    private static int held(ServerPlayer player, Block block) {
        return player.getInventory().countItem(block.asItem());
    }

    /**
     * On each face of a block, a click by an edge puts a strip along it and a click nearer the middle one across, for one strip each, several on
     * one face. The same place again puts and takes nothing, and a strip is no face for another. What was put is what a break, a print and a
     * wrench deal in: a wrench takes the one it points at and the last with the block.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aStripGoesWhereTheClickPointsAndComesBack(GameTestHelper helper) {
        BlockPos hull = new BlockPos(1_781_000, 80, 0);
        TestAreas.inLoadedArea(helper, hull, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, hull.getX() + 0.5, hull.getY() + 0.5, hull.getZ() - 2.5);
            try {
                Block brass = ModBlocks.BRASS_TRIM_STRIP.get();
                level.setBlock(hull, Blocks.STONE.defaultBlockState(), 3);
                for (Direction face : Direction.values()) {
                    BlockPos at = hull.relative(face);
                    level.removeBlock(at, false);
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(brass, 10));
                    click(player, hull, face, 0.5, 0.1);
                    BlockState one = level.getBlockState(at);
                    helper.assertTrue(one.is(brass) && one.getValue(TrimBlock.FACING) == face && one.getValue(TrimLine.NORTH.property()) && TrimBlock.lines(one) == 1,
                            "a click by an edge of the " + face + " face put " + one);
                    click(player, hull, face, 0.5, 0.12);
                    helper.assertTrue(level.getBlockState(at) == one && held(player, brass) == 9, "the same strip again: " + level.getBlockState(at) + ", " + held(player, brass) + " left");
                    helper.assertTrue(!one.canBeReplaced(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(), hit(hull, face, 0.5, 0.12)))
                            && one.canBeReplaced(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(), hit(hull, face, 0.9, 0.5))),
                            "strips take a strip that is there, or not one that isn't: " + one);
                    click(player, hull, face, 0.9, 0.5);
                    click(player, hull, face, 0.3, 0.45);
                    BlockState three = level.getBlockState(at);
                    helper.assertTrue(three.getValue(TrimLine.EAST.property()) && three.getValue(TrimLine.ACROSS.property()) && TrimBlock.lines(three) == 3
                            && held(player, brass) == 7, "three strips on the " + face + " face: " + three + ", " + held(player, brass) + " left");
                    // On the strip itself: the edge strip is there, and one on top of it would hang in space.
                    useOn(player, at, face, 0.5, 0.05);
                    helper.assertTrue(level.getBlockState(at) == three && level.isEmptyBlock(at.relative(face)) && held(player, brass) == 7, "a strip went on a strip: "
                            + level.getBlockState(at.relative(face)));
                    helper.assertTrue(three.getCollisionShape(level, at).isEmpty() && three.blocksMotion(), "a strip is in the way, or water washes it off");
                    List<ItemStack> drops = Block.getDrops(three, level, at, null);
                    helper.assertTrue(drops.size() == 1 && drops.get(0).is(brass.asItem()) && drops.get(0).getCount() == 3, "three strips drop " + drops);
                    var needs = ItemRequirement.of(three, null).getRequiredItems();
                    helper.assertTrue(needs.size() == 1 && needs.get(0).stack.is(brass.asItem()) && needs.get(0).stack.getCount() == 3, "a print of three strips asks for something else");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.COPPER_TRIM_STRIP.get(), 5));
                    click(player, hull, face, 0.5, 0.9);
                    helper.assertTrue(level.getBlockState(at) == three && player.getMainHandItem().getCount() == 5, "copper went among brass: " + level.getBlockState(at));
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                    useOn(player, at, face, 0.5, 0.9);
                    helper.assertTrue(level.getBlockState(at) == three && held(player, brass) == 0, "a wrench where no strip is took one");
                    useOn(player, at, face, 0.95, 0.5);
                    BlockState two = level.getBlockState(at);
                    helper.assertTrue(two.is(brass) && !two.getValue(TrimLine.EAST.property()) && TrimBlock.lines(two) == 2 && held(player, brass) == 1,
                            "a wrench on the east strip: " + two + ", " + held(player, brass) + " back");
                    useOn(player, at, face, 0.5, 0.05);
                    useOn(player, at, face, 0.3, 0.5);
                    helper.assertTrue(level.isEmptyBlock(at) && held(player, brass) == 3, "the last strips: " + level.getBlockState(at) + ", " + held(player, brass) + " back");
                }
            } finally {
                for (Direction face : Direction.values()) {
                    level.removeBlock(hull.relative(face), false);
                }
                level.removeBlock(hull, false);
            }
            helper.succeed();
        });
    }

    /**
     * Housings put round a thruster by clicking its sides, and then theirs, take its front and make one ring, eight-sided, for one each. One that
     * loses what it touched is cut again; a wrench turns it; and turned with a ship each keeps the shape it had.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void housingsMakeARingRoundAThruster(GameTestHelper helper) {
        BlockPos middle = new BlockPos(1_783_000, 80, 0);
        TestAreas.inLoadedArea(helper, middle, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() - 3.5);
            Block housing = ModBlocks.ENGINE_HOUSING.get();
            try {
                for (Direction front : Direction.values()) {
                    clear(level, middle);
                    level.setBlock(middle, ModBlocks.ION_THRUSTER.get().defaultBlockState().setValue(EngineHousingBlock.FACING, front), 3);
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(housing, 9));
                    for (int i = 0; i < 4; i++) {
                        Direction side = OnFace.world(front, HousingShape.SIDES.get(i));
                        click(player, middle, side, 0.5, 0.5);
                        click(player, middle.relative(side), OnFace.world(front, HousingShape.SIDES.get((i + 1) % 4)), 0.5, 0.5);
                    }
                    helper.assertTrue(held(player, housing) == 1, "a ring of eight cost " + (9 - held(player, housing)));
                    for (int i = 0; i < 4; i++) {
                        Direction side = OnFace.world(front, HousingShape.SIDES.get(i));
                        Direction next = OnFace.world(front, HousingShape.SIDES.get((i + 1) % 4));
                        BlockState beside = level.getBlockState(middle.relative(side));
                        BlockState corner = level.getBlockState(middle.relative(side).relative(next));
                        helper.assertTrue(beside.is(housing) && beside.getValue(EngineHousingBlock.FACING) == front && HousingShape.outline(EngineHousingBlock.sides(beside)).size() == 4
                                && corner.is(housing) && corner.getValue(EngineHousingBlock.FACING) == front && HousingShape.outline(EngineHousingBlock.sides(corner)).size() == 3,
                                "round a thruster facing " + front + ": " + beside + " and " + corner);
                        // The corner is cut on its outside: its middle is solid nearer the thruster only.
                        Vec3 out = Vec3.atLowerCornerOf(side.getNormal()).add(Vec3.atLowerCornerOf(next.getNormal())).scale(0.2);
                        var shape = corner.getShape(level, middle.relative(side).relative(next));
                        helper.assertTrue(inside(shape, new Vec3(0.5, 0.5, 0.5).subtract(out)) && !inside(shape, new Vec3(0.5, 0.5, 0.5).add(out)), "the corner toward " + side + " and " + next
                                + " is cut on the wrong side");
                    }
                    Direction side = OnFace.world(front, Direction.NORTH);
                    BlockPos end = middle.relative(side).relative(OnFace.world(front, Direction.EAST));
                    level.setBlock(end.relative(side), Blocks.STONE.defaultBlockState(), 3);
                    helper.assertTrue(HousingShape.outline(EngineHousingBlock.sides(level.getBlockState(end))).size() == 4, "a housing with a block against it stays cut away from it");
                    level.setBlock(end.relative(side), Blocks.AIR.defaultBlockState(), 3);
                    helper.assertTrue(HousingShape.outline(EngineHousingBlock.sides(level.getBlockState(end))).size() == 3, "a housing with nothing against it is not cut");
                    player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                    BlockState before = level.getBlockState(end);
                    click(player, end, side, 0.5, 0.5);
                    BlockState turned = level.getBlockState(end);
                    helper.assertTrue(turned.is(housing) && turned.getValue(EngineHousingBlock.FACING).getAxis() != front.getAxis() && before != turned, "a wrench made of it " + turned);
                }
            } finally {
                clear(level, middle);
            }
            for (BlockState state : housing.getStateDefinition().getPossibleStates()) {
                for (Rotation turn : Rotation.values()) {
                    helper.assertTrue(!Shapes.joinIsNotEmpty(Turns.turn(state.getShape(level, middle), turn), state.rotate(turn).getShape(level, middle), BooleanOp.NOT_SAME),
                            state + " turned " + turn + " is " + state.rotate(turn));
                }
                helper.assertTrue(state.mirror(Mirror.LEFT_RIGHT).mirror(Mirror.LEFT_RIGHT) == state && state.mirror(Mirror.LEFT_RIGHT).mirror(Mirror.FRONT_BACK) == state.rotate(Rotation.CLOCKWISE_180),
                        state + " mirrored is " + state.mirror(Mirror.LEFT_RIGHT));
            }
            helper.succeed();
        });
    }

    /**
     * Pipe laid piece by piece on a deck is one run: the first holds to the deck, each next one joins the open end beside it and nothing else, and
     * a run laid past another stays its own. Put on a pipe's side it branches there. A wrench on an arm shuts it on both pieces and opens it again,
     * and a piece broken leaves its neighbour's arm open. Turned with a ship, a pipe's arms are where its metal is.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void pipesJoinAsTheyAreLaid(GameTestHelper helper) {
        BlockPos middle = new BlockPos(1_784_000, 80, 0);
        TestAreas.inLoadedArea(helper, middle, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.getX() + 0.5, middle.getY() + 2.5, middle.getZ() - 3.5);
            Block pipe = ModBlocks.HULL_PIPE.get();
            try {
                clear(level, middle);
                BlockPos.betweenClosed(middle.offset(-2, -1, -2), middle.offset(2, -1, 2)).forEach(at -> level.setBlock(at, Blocks.STONE.defaultBlockState(), 3));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(pipe, 20));
                // Along the deck to the east, round a corner to the south.
                BlockPos[] run = {middle.west(), middle, middle.east(), middle.east().south()};
                for (BlockPos at : run) {
                    click(player, at.below(), Direction.UP, 0.5, 0.5);
                }
                arms(helper, level, run[0], "the first piece", Direction.DOWN, Direction.EAST);
                arms(helper, level, run[1], "the second", Direction.WEST, Direction.EAST);
                arms(helper, level, run[2], "the bend", Direction.WEST, Direction.SOUTH);
                arms(helper, level, run[3], "the end", Direction.NORTH);
                // Beside the middle of the run and off its open end: a run of its own.
                click(player, middle.north().below(), Direction.UP, 0.5, 0.5);
                arms(helper, level, middle.north(), "a piece beside the run", Direction.DOWN);
                arms(helper, level, middle, "the run beside it", Direction.WEST, Direction.EAST);
                level.removeBlock(middle.north(), false);
                // On the pipe itself: a branch upward.
                click(player, middle, Direction.UP, 0.5, 0.5);
                arms(helper, level, middle.above(), "the branch", Direction.DOWN);
                arms(helper, level, middle, "the run under the branch", Direction.WEST, Direction.EAST, Direction.UP);
                helper.assertTrue(player.getMainHandItem().getCount() == 14, "six pieces cost " + (20 - player.getMainHandItem().getCount()));
                player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                Vec3 east = Vec3.atLowerCornerOf(middle).add(0.9, 11 / 16.0, 0.5);
                for (boolean open : new boolean[] {false, true}) {
                    player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(east, Direction.UP, middle, false));
                    helper.assertTrue(level.getBlockState(middle).getValue(HullPipeBlock.arm(Direction.EAST)) == open
                            && level.getBlockState(middle.east()).getValue(HullPipeBlock.arm(Direction.WEST)) == open && level.getBlockState(middle).getValue(HullPipeBlock.arm(Direction.UP)),
                            "a wrench on the east arm, to be " + (open ? "open" : "shut") + ": " + level.getBlockState(middle) + ", " + level.getBlockState(middle.east()));
                }
                level.removeBlock(middle.above(), false);
                arms(helper, level, middle, "the run once the branch is gone", Direction.WEST, Direction.EAST, Direction.UP);
                // The two others: a grille lies on the face it is put on, a vent looks at who puts it down.
                for (Direction face : Direction.values()) {
                    clear(level, middle);
                    level.setBlock(middle, Blocks.STONE.defaultBlockState(), 3);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.HULL_GRILLE.get()));
                    click(player, middle, face, 0.5, 0.5);
                    BlockState grille = level.getBlockState(middle.relative(face));
                    var box = grille.getShape(level, middle).bounds();
                    helper.assertTrue(grille.is(ModBlocks.HULL_GRILLE.get()) && box.getCenter().subtract(0.5, 0.5, 0.5).dot(Vec3.atLowerCornerOf(face.getNormal())) < -0.4,
                            "a grille on the " + face + " face is " + grille + ", " + box);
                }
                clear(level, middle);
                level.setBlock(middle, Blocks.STONE.defaultBlockState(), 3);
                player.setYRot(0);
                player.setXRot(0);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.HULL_VENT.get()));
                click(player, middle, Direction.UP, 0.5, 0.5);
                helper.assertTrue(level.getBlockState(middle.above()).getOptionalValue(EngineHousingBlock.FACING).orElse(null) == Direction.NORTH, "looking south, a vent went in as "
                        + level.getBlockState(middle.above()));
            } finally {
                clear(level, middle);
            }
            for (BlockState state : pipe.getStateDefinition().getPossibleStates()) {
                for (Rotation turn : Rotation.values()) {
                    helper.assertTrue(!Shapes.joinIsNotEmpty(Turns.turn(state.getShape(level, middle), turn), state.rotate(turn).getShape(level, middle), BooleanOp.NOT_SAME),
                            state + " turned " + turn + " is " + state.rotate(turn));
                }
                helper.assertTrue(state.mirror(Mirror.LEFT_RIGHT).mirror(Mirror.FRONT_BACK) == state.rotate(Rotation.CLOCKWISE_180), state + " mirrored is " + state.mirror(Mirror.LEFT_RIGHT));
            }
            helper.succeed();
        });
    }

    /**
     * On each face of a deck a click near an edge puts a railing along it that a body bumps into, a block high, and one nearer the middle adds one
     * across; a wrench takes the one it points at, and what is there is what it drops. Nothing goes on a railing's own side.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void railingsStandWhereTheClickPointsAndStopABody(GameTestHelper helper) {
        BlockPos deck = new BlockPos(1_785_000, 80, 0);
        TestAreas.inLoadedArea(helper, deck, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, deck.getX() + 0.5, deck.getY() + 0.5, deck.getZ() - 2.5);
            Block railing = ModBlocks.DECK_RAILING.get();
            try {
                level.setBlock(deck, Blocks.STONE.defaultBlockState(), 3);
                for (Direction face : Direction.values()) {
                    BlockPos at = deck.relative(face);
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(railing, 5));
                    click(player, deck, face, 0.5, 0.1);
                    BlockState one = level.getBlockState(at);
                    helper.assertTrue(one.is(railing) && one.getValue(TrimBlock.FACING) == face && one.getValue(TrimLine.NORTH.property()) && TrimBlock.lines(one) == 1,
                            "a click by an edge of the " + face + " face put " + one);
                    var box = one.getCollisionShape(level, at).bounds();
                    var want = OnFace.turned(face, new net.minecraft.world.phys.AABB(0, 0, 0, 1, 1, 2 / 16.0));
                    helper.assertTrue(box.getCenter().distanceTo(want.getCenter()) < 1.0E-6 && Math.abs(box.getSize() - want.getSize()) < 1.0E-6,
                            "a railing on the " + face + " face stops a body at " + box + ", not " + want);
                    // On the railing's own inner side: nothing, and nothing beside it.
                    useOn(player, at, OnFace.world(face, Direction.SOUTH), 0.5, 0.5);
                    helper.assertTrue(level.getBlockState(at) == one && level.isEmptyBlock(at.relative(OnFace.world(face, Direction.SOUTH))) && held(player, railing) == 4,
                            "a railing went on a railing");
                    click(player, deck, face, 0.3, 0.45);
                    BlockState two = level.getBlockState(at);
                    helper.assertTrue(two.getValue(TrimLine.ACROSS.property()) && TrimBlock.lines(two) == 2 && held(player, railing) == 3, "one more across: " + two);
                    List<ItemStack> drops = Block.getDrops(two, level, at, null);
                    helper.assertTrue(drops.size() == 1 && drops.get(0).is(railing.asItem()) && drops.get(0).getCount() == 2, "two railings drop " + drops);
                    player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                    useOn(player, at, face, 0.5, 0.1);
                    BlockState left = level.getBlockState(at);
                    helper.assertTrue(left.is(railing) && left.getValue(TrimLine.ACROSS.property()) && TrimBlock.lines(left) == 1, "a wrench on the edge's railing left " + left);
                    level.removeBlock(at, false);
                }
            } finally {
                clear(level, deck);
            }
            helper.succeed();
        });
    }

    /**
     * Rungs lie on the face they are put on, up a wall and, on a floor or a ceiling, away from the player; a wrench turns them a quarter there
     * and back, and turned with a ship they run the way their metal goes. They stop nobody.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void rungsRunUpTheFaceTheyAreOn(GameTestHelper helper) {
        BlockPos hull = new BlockPos(1_786_000, 80, 0);
        Block rungs = ModBlocks.HULL_RUNGS.get();
        TestAreas.inLoadedArea(helper, hull, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, hull.getX() + 0.5, hull.getY() + 0.5, hull.getZ() - 2.5);
            try {
                level.setBlock(hull, Blocks.STONE.defaultBlockState(), 3);
                for (Direction face : Direction.values()) {
                    for (float yaw : new float[] {0, 90}) {
                        BlockPos at = hull.relative(face);
                        player.setYRot(yaw);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(rungs));
                        click(player, hull, face, 0.5, 0.5);
                        BlockState state = level.getBlockState(at);
                        Direction.Axis want = face.getAxis().isHorizontal() ? Direction.Axis.Y : yaw == 0 ? Direction.Axis.Z : Direction.Axis.X;
                        helper.assertTrue(state.is(rungs) && state.getValue(FacePieceBlock.FACING) == face && FacePieceBlock.runs(state) == want
                                && state.getCollisionShape(level, at).isEmpty(), "rungs on the " + face + " face, the player looking to " + yaw + ", are " + state);
                        player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                        useOn(player, at, face, 0.5, 0.5);
                        BlockState turned = level.getBlockState(at);
                        helper.assertTrue(turned.is(rungs) && turned.getValue(FacePieceBlock.FACING) == face && FacePieceBlock.runs(turned) != want, "a wrench made of them " + turned);
                        level.removeBlock(at, false);
                    }
                }
            } finally {
                clear(level, hull);
            }
            turnsWithAShip(helper, level, hull, rungs);
            for (BlockState state : rungs.getStateDefinition().getPossibleStates()) {
                Direction.Axis runs = FacePieceBlock.runs(state);
                Direction.Axis quarter = runs == Direction.Axis.Y ? runs : runs == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
                helper.assertTrue(FacePieceBlock.runs(state.rotate(Rotation.CLOCKWISE_90)) == quarter && FacePieceBlock.runs(state.rotate(Rotation.CLOCKWISE_180)) == runs,
                        state + " a quarter round is " + state.rotate(Rotation.CLOCKWISE_90));
            }
            helper.succeed();
        });
    }

    /** A Cargo Crate stops a body as a whole block does, and holds as much as a chest, from any side. */
    @GameTest(template = "empty")
    public static void aCargoCrateIsAWholeBlockThatHoldsAsMuchAsAChest(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, ModBlocks.CARGO_CRATE.get());
        BlockState crate = helper.getBlockState(at);
        BlockPos there = helper.absolutePos(at);
        helper.assertTrue(net.minecraft.world.level.block.Block.isShapeFullBlock(crate.getCollisionShape(helper.getLevel(), there)), "a crate's box is " + crate.getCollisionShape(helper.getLevel(), there));
        for (Direction side : Direction.values()) {
            var items = helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, there, side);
            helper.assertTrue(items != null && items.getSlots() == 27, "from " + side + " a crate has " + (items == null ? "no" : items.getSlots()) + " slots");
        }
        helper.succeed();
    }

    /** The flat pieces go on any face, a wrench turns them, and all but a grab rail, a latch and a net stop a body. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fittingsGoOnAnyFace(GameTestHelper helper) {
        BlockPos hull = new BlockPos(1_786_200, 80, 0);
        TestAreas.inLoadedArea(helper, hull, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, hull.getX() + 0.5, hull.getY() + 0.5, hull.getZ() - 2.5);
            var passes = java.util.Set.of(ModBlocks.GRAB_RAIL.get(), ModBlocks.CONTAINER_LATCH.get(), ModBlocks.CARGO_NET.get());
            for (Block piece : java.util.List.of(ModBlocks.GRAB_RAIL.get(), ModBlocks.CABLE_TRAY.get(), ModBlocks.ANTENNA_DISH.get(), ModBlocks.CONTAINER_LATCH.get(), ModBlocks.CARGO_NET.get(),
                    ModBlocks.TOOL_RACK.get(), ModBlocks.PARTS_SHELF.get(), ModBlocks.CABLE_REEL.get(), ModBlocks.MEDICINE_CABINET.get())) {
                try {
                    level.setBlock(hull, Blocks.STONE.defaultBlockState(), 3);
                    player.setYRot(0);
                    for (Direction face : Direction.values()) {
                        BlockPos at = hull.relative(face);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(piece));
                        click(player, hull, face, 0.5, 0.5);
                        BlockState state = level.getBlockState(at);
                        Direction.Axis want = face.getAxis().isHorizontal() ? Direction.Axis.Y : Direction.Axis.Z;
                        helper.assertTrue(state.is(piece) && state.getValue(FacePieceBlock.FACING) == face && FacePieceBlock.runs(state) == want, piece + " on the " + face + " face is " + state);
                        helper.assertTrue(state.getCollisionShape(level, at).isEmpty() == passes.contains(piece), piece + " stops a body: " + state.getCollisionShape(level, at));
                        player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                        useOn(player, at, face, 0.5, 0.5);
                        BlockState turned = level.getBlockState(at);
                        helper.assertTrue(turned.is(piece) && turned.getValue(FacePieceBlock.FACING) == face && FacePieceBlock.runs(turned) != want, "a wrench made of it " + turned);
                        level.removeBlock(at, false);
                    }
                } finally {
                    clear(level, hull);
                }
                turnsWithAShip(helper, level, hull, piece);
            }
            helper.succeed();
        });
    }

    /** A wrench turns a piece that opens or answers a click, and does not open or press it; what a locker holds stays in it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWrenchTurnsAPieceThatAnswersAClick(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_786_300, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
            try {
                for (Block piece : List.of(ModBlocks.CREW_LOCKER.get(), ModBlocks.MEDICINE_CABINET.get(), ModBlocks.PARTS_SHELF.get(), ModBlocks.GALLEY_COUNTER.get(), ModBlocks.AIRLOCK_PANEL.get(), ModBlocks.ALARM_PANEL.get())) {
                    BlockState before = piece.defaultBlockState();
                    level.setBlock(at, before, 3);
                    if (level.getBlockEntity(at) instanceof net.minecraft.world.Container store) {
                        store.setItem(0, new ItemStack(net.minecraft.world.item.Items.APPLE, 3));
                    }
                    useOn(player, at, Direction.UP, 0.5, 0.5);
                    BlockState after = level.getBlockState(at);
                    helper.assertTrue(after.is(piece) && after != before, "a wrench made " + after + " of " + before);
                    helper.assertTrue(player.containerMenu == player.inventoryMenu, "a wrench opened " + piece);
                    helper.assertTrue(!(level.getBlockEntity(at) instanceof net.minecraft.world.Container store) || store.getItem(0).getCount() == 3, "a turned " + piece + " lost what it held");
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            } finally {
                TestPlayers.remove(player);
                clear(level, at);
            }
            helper.succeed();
        });
    }

    /** No block of ours that Create's wrench turns takes the wrench's click for its own: it would open or read out, and the wrench would never be asked. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyBlockAWrenchTurnsLetsTheWrenchThrough(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_786_400, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
            List<String> kept = new java.util.ArrayList<>();
            int asked = 0;
            try {
                for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
                    var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
                    if (!(block instanceof com.simibubi.create.content.equipment.wrench.IWrenchable) || !id.getNamespace().equals(com.voidreclaimer.VoidReclaimer.MOD_ID)) {
                        continue;
                    }
                    level.setBlock(at, block.defaultBlockState(), 2 | 16);
                    // A new one each time: a shelf takes it.
                    ItemStack wrench = AllItems.WRENCH.asStack();
                    player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
                    BlockState state = level.getBlockState(at);
                    // As the game asks: the item's click first, then the block's own if that one leaves it to the block.
                    if (state.useItemOn(wrench, level, player, InteractionHand.MAIN_HAND, hit) == net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                            && state.useWithoutItem(level, player, hit).consumesAction()) {
                        kept.add(id.getPath());
                    }
                    player.closeContainer();
                    asked++;
                }
            } finally {
                TestPlayers.remove(player);
                clear(level, at);
            }
            helper.assertTrue(kept.isEmpty(), "a wrench does not turn " + kept);
            helper.assertTrue(asked > 50, "only " + asked + " blocks asked");
            helper.succeed();
        });
    }

    /**
     * On Earth a Mech that walks counts as on a ladder in Hull Rungs up a wall and in a Grab Rail on one; on its thrusters it does
     * not, nor does any body in deep space, and neither do rungs turned a quarter or a rail on a floor.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyWithWeightClimbsRungsAndARail(GameTestHelper helper) {
        ServerPlayer walker = TestPlayers.survivalOnRuinedEarth(helper, 1_786_500.5, 300, 0.5);
        ServerPlayer floater = TestPlayers.survivalInDeepSpace(helper, 1_786_500.5, 80, 0.5);
        try {
            for (ServerPlayer player : List.of(walker, floater)) {
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH));
            }
            BlockState rungs = ModBlocks.HULL_RUNGS.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.WEST);
            BlockState rail = ModBlocks.GRAB_RAIL.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.WEST);
            helper.assertTrue(climbs(walker, rungs) && climbs(walker, rail) && climbs(walker, rail.setValue(FacePieceBlock.ACROSS, true)),
                    "a Mech that walks on Earth is on no ladder in rungs or a rail on a wall");
            helper.assertFalse(climbs(walker, rungs.setValue(FacePieceBlock.ACROSS, true)) || climbs(walker, rungs.setValue(FacePieceBlock.FACING, Direction.UP))
                    || climbs(walker, rail.setValue(FacePieceBlock.FACING, Direction.UP)), "rungs turned a quarter, or a piece on a floor, are climbed");
            helper.assertFalse(climbs(floater, rungs) || climbs(floater, rail), "a body in zero-G is on a ladder");
            walker.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE.withEngaged(true));
            helper.assertFalse(climbs(walker, rungs) || climbs(walker, rail), "a Mech on its thrusters is held back by rungs or a rail");
        } finally {
            TestPlayers.remove(walker);
            TestPlayers.remove(floater);
        }
        helper.succeed();
    }

    /** On a ship lying on its side on Earth, its deck is a wall: rungs on it that run up now are climbed, those beside them turned a quarter are not. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void rungsOnATippedShipClimbTheWorldsWay(GameTestHelper helper) {
        ServerPlayer walker = TestPlayers.survivalOnRuinedEarth(helper, 1_786_700.5, 250, 0.5);
        com.voidreclaimer.body.Bodies.store(walker, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH));
        ServerLevel earth = walker.serverLevel();
        BlockPos pos = new BlockPos(1_786_700, 240, 0);
        TestAreas.inEntityTickingArea(helper, earth, pos, 2, () -> {
            BlockState rungs = ModBlocks.HULL_RUNGS.get().defaultBlockState();
            var deck = com.voidreclaimer.gametest.HeldDecks.build(earth, pos, 1, new org.joml.Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {
                level.setBlock(top, rungs, 3);
                level.setBlock(top.east(), rungs.setValue(FacePieceBlock.ACROSS, true), 3);
            });
            BlockPos on = BlockPos.containing(deck.local(0.0, 0.5, 0.0));
            BlockState up = earth.getBlockState(on);
            BlockState across = earth.getBlockState(on.east());
            boolean climbed = up.isLadder(earth, on, walker);
            boolean acrossClimbed = across.isLadder(earth, on.east(), walker);
            deck.remove(earth);
            TestPlayers.remove(walker);
            helper.assertTrue(up.is(rungs.getBlock()) && across.is(rungs.getBlock()), "the ship has no rungs where the test looks: " + up + ", " + across);
            helper.assertTrue(climbed && !acrossClimbed, "on a tipped ship, rungs up the wall are climbed: " + climbed + ", those across it: " + acrossClimbed);
            helper.succeed();
        });
    }

    private static boolean climbs(ServerPlayer player, BlockState piece) {
        return piece.isLadder(player.level(), player.blockPosition(), player);
    }

    /**
     * A mast, a leg and a dock strut grow away from the face they are put on, piece on piece, and only the last one is the end; one broken makes the one before
     * it the end again. Turned with a ship, their metal goes along.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aColumnGrowsAndItsLastPieceIsTheEnd(GameTestHelper helper) {
        BlockPos hull = new BlockPos(1_787_000, 80, 0);
        TestAreas.inLoadedArea(helper, hull, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, hull.getX() + 0.5, hull.getY() + 0.5, hull.getZ() - 3.5);
            try {
                for (Block column : List.of(ModBlocks.ANTENNA_MAST.get(), ModBlocks.LANDING_LEG.get(), ModBlocks.DOCK_STRUT.get())) {
                    for (Direction face : Direction.values()) {
                        clear(level, hull);
                        level.setBlock(hull, Blocks.STONE.defaultBlockState(), 3);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(column, 2));
                        BlockPos first = hull.relative(face);
                        click(player, hull, face, 0.5, 0.5);
                        BlockState alone = level.getBlockState(first);
                        helper.assertTrue(alone.is(column) && alone.getValue(ColumnPieceBlock.FACING) == face && alone.getValue(ColumnPieceBlock.END), "one on the " + face + " face is " + alone);
                        click(player, first, face, 0.5, 0.5);
                        BlockState last = level.getBlockState(first.relative(face));
                        helper.assertTrue(!level.getBlockState(first).getValue(ColumnPieceBlock.END) && last.is(column) && last.getValue(ColumnPieceBlock.FACING) == face
                                && last.getValue(ColumnPieceBlock.END), "two on the " + face + " face are " + level.getBlockState(first) + " and " + last);
                        level.setBlock(first.relative(face), Blocks.AIR.defaultBlockState(), 3);
                        helper.assertTrue(level.getBlockState(first).getValue(ColumnPieceBlock.END), "with the last one gone the first is no end");
                    }
                    turnsWithAShip(helper, level, hull, column);
                }
            } finally {
                clear(level, hull);
            }
            helper.succeed();
        });
    }

    /** A porthole goes in the way the player looks, ahead, down or up, and light goes through it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPortholeLooksWhereThePlayerDoes(GameTestHelper helper) {
        BlockPos hull = new BlockPos(1_788_000, 80, 0);
        TestAreas.inLoadedArea(helper, hull, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, hull.getX() + 0.5, hull.getY() + 0.5, hull.getZ() - 2.5);
            try {
                for (float[] look : new float[][] {{0, 0, 2}, {90, 0, 0}, {180, 10, 2}, {0, 80, 1}, {90, -80, 1}}) {
                    level.setBlock(hull, Blocks.STONE.defaultBlockState(), 3);
                    player.setYRot(look[0]);
                    player.setYHeadRot(look[0]); // a player looks by the head, which a real one turns with the body each tick
                    player.setXRot(look[1]);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.PORTHOLE.get()));
                    click(player, hull, Direction.UP, 0.5, 0.5);
                    BlockState window = level.getBlockState(hull.above());
                    helper.assertTrue(window.is(ModBlocks.PORTHOLE.get()) && window.getValue(PortholeBlock.AXIS).ordinal() == (int) look[2],
                            "looking to " + look[0] + ", " + look[1] + " a porthole went in as " + window);
                    helper.assertTrue(window.getLightBlock(level, hull.above()) == 0 && !window.canOcclude(), "a porthole keeps light out");
                    level.removeBlock(hull.above(), false);
                }
            } finally {
                clear(level, hull);
            }
            helper.succeed();
        });
    }

    /** A console's keys are toward whoever sets it down, with its screen on the far side; turned with a ship, its metal goes along. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aConsoleFacesWhoSetItDown(GameTestHelper helper) {
        BlockPos deck = new BlockPos(1_789_000, 80, 0);
        TestAreas.inLoadedArea(helper, deck, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, deck.getX() + 0.5, deck.getY() + 0.5, deck.getZ() - 2.5);
            Block console = ModBlocks.BRIDGE_CONSOLE.get();
            try {
                level.setBlock(deck, Blocks.STONE.defaultBlockState(), 3);
                for (Direction look : Direction.Plane.HORIZONTAL) {
                    player.setYRot(look.toYRot());
                    player.setXRot(20);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(console));
                    click(player, deck, Direction.UP, 0.5, 0.5);
                    BlockState state = level.getBlockState(deck.above());
                    Vec3 screen = new Vec3(0.5, 0.95, 0.5).add(Vec3.atLowerCornerOf(look.getNormal()).scale(0.4));
                    Vec3 keys = new Vec3(0.5, 0.95, 0.5).subtract(Vec3.atLowerCornerOf(look.getNormal()).scale(0.4));
                    var shape = state.getShape(level, deck.above());
                    helper.assertTrue(state.is(console) && state.getValue(BridgeConsoleBlock.FACING) == look.getOpposite() && inside(shape, screen) && !inside(shape, keys),
                            "looking " + look + " a console went in as " + state);
                    level.removeBlock(deck.above(), false);
                }
                turnsWithAShip(helper, level, deck, console);
            } finally {
                clear(level, deck);
            }
            helper.succeed();
        });
    }

    /** A locker and a counter stand with their front to whoever sets them down and their metal toward the back, and turn with a ship. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aRoomsPieceFacesWhoSetItDown(GameTestHelper helper) {
        BlockPos deck = new BlockPos(1_789_200, 80, 0);
        TestAreas.inLoadedArea(helper, deck, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, deck.getX() + 0.5, deck.getY() + 0.5, deck.getZ() - 2.5);
            try {
                level.setBlock(deck, Blocks.STONE.defaultBlockState(), 3);
                for (Block piece : List.of(ModBlocks.CREW_LOCKER.get(), ModBlocks.GALLEY_COUNTER.get())) {
                    for (Direction look : Direction.Plane.HORIZONTAL) {
                        BlockState state = setDown(player, deck, look, piece);
                        Vec3 ahead = Vec3.atLowerCornerOf(look.getNormal());
                        var shape = state.getCollisionShape(level, deck.above());
                        helper.assertTrue(state.is(piece) && state.getValue(FloorPieceBlock.FACING) == look.getOpposite() && inside(shape, new Vec3(0.5, 0.5, 0.5).add(ahead.scale(0.45)))
                                && !inside(shape, new Vec3(0.5, 0.5, 0.5).subtract(ahead.scale(0.47))), "looking " + look + " " + piece + " went in as " + state);
                        level.removeBlock(deck.above(), false);
                    }
                    turnsWithAShip(helper, level, deck, piece);
                }
            } finally {
                clear(level, deck);
            }
            helper.succeed();
        });
    }

    /**
     * Bunks set down from left to right are a head, a foot, a head and a foot, whichever way the player looks. With the first one gone the rest move up
     * by a half, and one that faces another way is nobody's foot.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void bunksPairIntoBeds(GameTestHelper helper) {
        BlockPos deck = new BlockPos(1_789_400, 80, 0);
        TestAreas.inLoadedArea(helper, deck, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, deck.getX() + 0.5, deck.getY() + 0.5, deck.getZ() - 2.5);
            Block bunk = ModBlocks.BUNK.get();
            try {
                for (Direction look : Direction.Plane.HORIZONTAL) {
                    Direction right = look.getClockWise();
                    BlockPos first = deck.relative(right, -1);
                    for (int i = -1; i < 4; i++) {
                        level.setBlock(first.relative(right, i), Blocks.STONE.defaultBlockState(), 3);
                    }
                    for (int i = 0; i < 4; i++) {
                        setDown(player, first.relative(right, i), look, bunk);
                    }
                    helper.assertTrue(heads(level, first.above(), right, 4).equals("HfHf"), "looking " + look + " four bunks are " + heads(level, first.above(), right, 4));
                    // Left of the row, so the pillow's side of each of the two is the other one.
                    BlockPos other = first.relative(right, -1);
                    setDown(player, other, look.getOpposite(), bunk);
                    helper.assertTrue(heads(level, other.above(), right, 5).equals("HHfHf"), "one the other way round makes a foot: " + heads(level, other.above(), right, 5));
                    level.setBlock(first.above(), Blocks.AIR.defaultBlockState(), 3);
                    helper.assertTrue(heads(level, first.above(), right, 4).equals("-HfH"), "with the first gone they are " + heads(level, first.above(), right, 4));
                    clear(level, deck);
                }
                turnsWithAShip(helper, level, deck, bunk);
                BlockState left = bunk.defaultBlockState().setValue(BunkBlock.HEAD, true);
                BlockState foot = left.setValue(BunkBlock.HEAD, false);
                helper.assertTrue(!left.mirror(Mirror.LEFT_RIGHT).getValue(BunkBlock.HEAD) && foot.mirror(Mirror.LEFT_RIGHT).getValue(BunkBlock.HEAD), "a mirrored bed has its pillow in the middle");
            } finally {
                clear(level, deck);
            }
            helper.succeed();
        });
    }

    /** Which of the {@code count} bunks from {@code first} on have a pillow: H a head, f a foot, - no bunk. */
    private static String heads(ServerLevel level, BlockPos first, Direction on, int count) {
        StringBuilder row = new StringBuilder();
        for (int i = 0; i < count; i++) {
            BlockState state = level.getBlockState(first.relative(on, i));
            row.append(!state.is(ModBlocks.BUNK.get()) ? '-' : state.getValue(BunkBlock.HEAD) ? 'H' : 'f');
        }
        return row.toString();
    }

    /** What {@code piece} is once {@code player}, looking {@code look}, has set it down on {@code deck}. */
    private static BlockState setDown(ServerPlayer player, BlockPos deck, Direction look, Block piece) {
        player.setYRot(look.toYRot());
        player.setXRot(20);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(piece));
        click(player, deck, Direction.UP, 0.5, 0.5);
        return player.serverLevel().getBlockState(deck.above());
    }

    /** A Nav Light goes on the face clicked, shines on Forge Energy, and a wrench makes it flash: lit still, but lighting nothing round it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aNavLightFlashesForAWrench(GameTestHelper helper) {
        BlockPos hull = new BlockPos(1_790_000, 80, 0);
        TestAreas.inLoadedArea(helper, hull, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, hull.getX() + 0.5, hull.getY() + 0.5, hull.getZ() - 2.5);
            level.setBlock(hull, Blocks.STONE.defaultBlockState(), 3);
            for (Direction face : Direction.values()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.NAV_LIGHT.get()));
                click(player, hull, face, 0.5, 0.5);
                BlockState state = level.getBlockState(hull.relative(face));
                helper.assertTrue(state.is(ModBlocks.NAV_LIGHT.get()) && state.getValue(LightStripBlock.FACING) == face && !state.getValue(ShipLightBlock.LIT)
                        && !state.getValue(NavLightBlock.FLASHING), "on the " + face + " face it went in as " + state);
                if (level.getBlockEntity(hull.relative(face)) instanceof ShipLightBlockEntity light) {
                    light.energy().receiveEnergy(200, false);
                }
            }
            turnsWithAShip(helper, level, hull, ModBlocks.NAV_LIGHT.get());
            helper.runAfterDelay(LightPower.STEP + 1, () -> {
                BlockPos at = hull.north();
                BlockState steady = level.getBlockState(at);
                helper.assertTrue(steady.getValue(ShipLightBlock.LIT) && steady.getLightEmission(level, at) == NavLightBlock.LIGHT, "with power it is " + steady);
                player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                useOn(player, at, Direction.NORTH, 0.5, 0.5);
                BlockState flashing = level.getBlockState(at);
                helper.assertTrue(flashing == steady.setValue(NavLightBlock.FLASHING, true) && flashing.getLightEmission(level, at) == 0, "after a wrench it is " + flashing);
                useOn(player, at, Direction.NORTH, 0.5, 0.5);
                helper.assertTrue(level.getBlockState(at) == steady, "after a second wrench it is " + level.getBlockState(at));
                clear(level, hull);
                helper.succeed();
            });
        });
    }

    /** That every state of {@code block}, turned or mirrored as a ship is, has its metal where the turn puts it. */
    private static void turnsWithAShip(GameTestHelper helper, ServerLevel level, BlockPos at, Block block) {
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            for (Rotation turn : Rotation.values()) {
                helper.assertTrue(!Shapes.joinIsNotEmpty(Turns.turn(state.getShape(level, at), turn), state.rotate(turn).getShape(level, at), BooleanOp.NOT_SAME),
                        state + " turned " + turn + " is " + state.rotate(turn));
            }
            helper.assertTrue(state.mirror(Mirror.LEFT_RIGHT).mirror(Mirror.FRONT_BACK) == state.rotate(Rotation.CLOCKWISE_180), state + " mirrored is " + state.mirror(Mirror.LEFT_RIGHT));
        }
    }

    /** That the pipe at {@code at} has just these arms. */
    private static void arms(GameTestHelper helper, ServerLevel level, BlockPos at, String what, Direction... arms) {
        BlockState state = level.getBlockState(at);
        int want = java.util.Arrays.stream(arms).mapToInt(side -> 1 << side.ordinal()).sum();
        helper.assertTrue(state.is(ModBlocks.HULL_PIPE.get()) && HullPipeBlock.arms(state) == want, what + " is " + state);
    }

    private static boolean inside(net.minecraft.world.phys.shapes.VoxelShape shape, Vec3 at) {
        return shape.toAabbs().stream().anyMatch(box -> box.contains(at));
    }

    private static void clear(ServerLevel level, BlockPos middle) {
        BlockPos.betweenClosed(middle.offset(-2, -2, -2), middle.offset(2, 2, 2)).forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16));
    }

    /** What is in hand used on the strips at {@code at} themselves. */
    private static void useOn(ServerPlayer player, BlockPos at, Direction face, double x, double z) {
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atLowerCornerOf(at).add(OnFace.turned(face, new Vec3(x, 1 / 16.0, z))), face, at, false));
    }
}
