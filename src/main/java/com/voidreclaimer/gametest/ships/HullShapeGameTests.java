package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.NextPlaced;
import com.voidreclaimer.hull.PlateFamily;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.PlateShapeChoice;
import com.voidreclaimer.hull.PlateTurn;
import com.voidreclaimer.hull.ShapedBlock;
import com.voidreclaimer.hull.ShapedPlateBlock;
import com.voidreclaimer.hull.ShipLightBlock;
import com.voidreclaimer.hull.ShipLightBlockEntity;
import com.voidreclaimer.hull.WiredPlateBlock;
import com.voidreclaimer.hull.WiredPlateBlockEntity;
import com.voidreclaimer.network.PlateShapePayload;
import com.voidreclaimer.registry.ModBlocks;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** One plate, any shape (the owner's answers of 2026-12-22): what a shaped hull plate costs, gives back, weighs and how it turns. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class HullShapeGameTests {
    /** A plain plate, and the hull's working blocks that come in shapes. */
    private static List<PlateFamily> families() {
        return List.of(PlateFamily.of(ModBlocks.HULL.get(HullGrade.STANDARD.name())), PlateFamily.WIRED_PLATE, PlateFamily.LAMP, PlateFamily.VIEWPORT,
                PlateFamily.of(ModBlocks.COVER_FRAMES.get("cover_frame")));
    }

    /** What {@code client/render/PlateShapeGhost} outlines for the plate in {@code player}'s hand, aimed at the top of the block at {@code on}. */
    private static BlockState outlined(ServerPlayer player, BlockPos on, @javax.annotation.Nullable PlateShape picked) {
        PlateFamily family = com.voidreclaimer.hull.PlateItem.held(player).family();
        return family.placed(new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(),
                new BlockHitResult(new Vec3(on.getX() + 0.5, on.getY() + 1.0, on.getZ() + 0.5), Direction.UP, on, false)), family.next(picked));
    }

    /** A player's click with the stack in hand on the top of the block at {@code on}, as the game takes it. */
    private static void clickTop(ServerLevel level, ServerPlayer player, BlockPos on) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(on.getX() + 0.5, on.getY() + 1.0, on.getZ() + 0.5), Direction.UP, on, false));
    }

    /**
     * With no shape picked a plate goes in whole; with one picked it goes in as that shape, for one plate, in every grade and paint; a
     * picked shape broken, whole or worn, gives back the one plate. What the outline asks for beforehand is what goes in. The player who leaves comes back with whole blocks.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void onePlateGoesInAsTheShapePickedAndComesBack(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_750_000, 80, 0);
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            BlockPos at = floor.above();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            try {
                for (ModBlocks.HullSet set : ModBlocks.HULL.values()) {
                    level.removeBlock(at, false);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(set.block().get(), 40));
                    PlateShapeChoice.set(player, null);
                    BlockState shown = outlined(player, floor, null);
                    clickTop(level, player, floor);
                    helper.assertTrue(level.getBlockState(at).equals(shown), set.grade().name() + " whole is outlined as " + shown + " and went in as " + level.getBlockState(at));
                    helper.assertTrue(level.getBlockState(at).is(set.block().get()) && player.getMainHandItem().getCount() == 39,
                            set.grade().name() + " with no shape picked: " + level.getBlockState(at) + ", " + player.getMainHandItem());
                    for (PlateShape shape : PlateShape.CUT) {
                        if (shape == PlateShape.SLAB) {
                            continue; // Half a plate: PlateSlabGameTests.
                        }
                        level.removeBlock(at, false);
                        PlateShapeChoice.set(player, shape);
                        int before = player.getMainHandItem().getCount();
                        BlockState shownCut = outlined(player, floor, shape);
                        clickTop(level, player, floor);
                        BlockState placed = level.getBlockState(at);
                        helper.assertTrue(placed.equals(shownCut), "a " + shape + " is outlined as " + shownCut + " and went in as " + placed);
                        helper.assertTrue(placed.is(set.shaped().get()) && placed.getValue(ShapedPlateBlock.SHAPE) == shape,
                                set.grade().name() + " as a " + shape + " went in as " + placed);
                        helper.assertTrue(player.getMainHandItem().getCount() == before - 1, "a " + shape + " cost " + (before - player.getMainHandItem().getCount()) + " plates");
                        for (int stage = 0; stage < 2; stage++) {
                            List<ItemStack> drops = Block.getDrops(placed.setValue(BlockWearStage.STAGE, stage), level, at, null, player, new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE));
                            helper.assertTrue(drops.size() == 1 && drops.get(0).is(set.block().get().asItem()) && drops.get(0).getCount() == 1,
                                    "a " + shape + " of " + set.grade().name() + " at wear " + stage + " drops " + drops);
                        }
                        helper.assertTrue(set.shaped().get().asItem() == set.block().get().asItem(), "a shaped plate's item is " + set.shaped().get().asItem());
                    }
                }
                PlateShapeChoice.set(player, PlateShape.SLOPE);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(player));
                helper.assertTrue(PlateShapeChoice.of(player) == null, "a player who left still has a shape picked: " + PlateShapeChoice.of(player));
            } finally {
                PlateShapeChoice.set(player, null);
                TestPlayers.remove(player);
            }
            level.removeBlock(at, false);
            level.removeBlock(floor, false);
            helper.succeed();
        });
    }

    /**
     * What the outline shows for a part in hand is what a click sets down, whichever way the player looks: hatches, doors, clamps, cameras,
     * housings and thrusters, each its own way of choosing a side. In the player's own place, where a click does nothing, there is none.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPartGoesInAsItsOutlineShowed(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_750_000, 80, 64);
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            BlockPos at = floor.above();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            java.util.Set<BlockState> ways = new java.util.HashSet<>();
            try {
                List<Block> parts = List.of(ModBlocks.HULL_HATCH.get(), ModBlocks.SLIDING_HATCH.get(), ModBlocks.IRIS_HATCH.get(), ModBlocks.HULL_DOOR.get(),
                        ModBlocks.DOCKING_CLAMP.get(), ModBlocks.HULL_CAMERA.get(), ModBlocks.ENGINE_HOUSING.get(), ModBlocks.VIEWPORT_PANE.get(),
                        ModBlocks.HULL_FRAME.get(), ModBlocks.CHEMICAL_THRUSTER.get(), ModBlocks.RCS_THRUSTER.get());
                float[][] looks = {{0f, 60f}, {90f, 10f}, {-150f, -40f}};
                for (Block part : parts) {
                    for (float[] look : looks) {
                        player.setYRot(look[0]);
                        player.setYHeadRot(look[0]);
                        player.setXRot(look[1]);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(part, 4));
                        NextPlaced shown = shown(player, floor);
                        clickTop(level, player, floor);
                        BlockState placed = level.getBlockState(at);
                        String how = part + " looking " + look[0] + ", " + look[1];
                        level.removeBlock(at.above(), false);
                        level.removeBlock(at, false);
                        helper.assertTrue(NextPlaced.shows(new ItemStack(part)), how + " shows no outline");
                        helper.assertTrue(shown != null && shown.pos().equals(at) && shown.state().equals(placed), how + " is outlined as " + shown + " and went in as " + placed);
                        ways.add(placed);
                    }
                }
                helper.assertTrue(ways.size() > parts.size() + 2, "the looks turned no part: " + ways);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.DOCKING_CLAMP.get()));
                player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                NextPlaced inside = shown(player, floor);
                clickTop(level, player, floor);
                helper.assertTrue(inside == null && level.getBlockState(at).isAir(), "in the player's own place: outlined " + inside + ", placed " + level.getBlockState(at));
                helper.assertTrue(!NextPlaced.shows(new ItemStack(net.minecraft.world.item.Items.STONE)) && !NextPlaced.shows(ItemStack.EMPTY), "a stone or an empty hand is outlined");
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(at.above(), false);
                level.removeBlock(at, false);
                level.removeBlock(floor, false);
            }
            helper.succeed();
        });
    }

    /** What the outline shows for the part in {@code player}'s hand, aimed at the top of the block at {@code on}. */
    @javax.annotation.Nullable
    private static NextPlaced shown(ServerPlayer player, BlockPos on) {
        return NextPlaced.of(new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(),
                new BlockHitResult(new Vec3(on.getX() + 0.5, on.getY() + 1.0, on.getZ() + 0.5), Direction.UP, on, false)));
    }

    /** Every shape weighs its share of a plate and is as hard as a whole one, in every grade and on a Cover Frame: a slope half, a round pillar near all of it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void everyShapeWeighsWhatIsLeftAndBreaksAsItsPlate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_751_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (HullGrade grade : HullGrade.ALL) {
                ModBlocks.HullSet set = ModBlocks.HULL.get(grade.name());
                level.setBlock(pos, set.block().get().defaultBlockState(), 3);
                double mass = PhysicsBlockPropertyHelper.getMass(level, pos, level.getBlockState(pos));
                float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
                float blast = set.block().get().getExplosionResistance();
                helper.assertTrue(mass > 0, grade.name() + " weighs nothing");
                for (PlateShape shape : PlateShape.CUT) {
                    level.setBlock(pos, set.shaped().get().defaultBlockState().setValue(ShapedPlateBlock.SHAPE, shape), 3);
                    BlockState state = level.getBlockState(pos);
                    double shaped = PhysicsBlockPropertyHelper.getMass(level, pos, state);
                    helper.assertTrue(Math.abs(shaped - mass * filled(shape)) < 0.01 * mass, "a " + shape + " of " + grade.name() + " weighs " + shaped + ", its plate " + mass);
                    helper.assertTrue(state.getDestroySpeed(level, pos) == hardness && set.shaped().get().getExplosionResistance() == blast,
                            "a " + shape + " of " + grade.name() + " is not as strong as its plate");
                }
                for (var joined : net.minecraft.world.level.block.StairBlock.SHAPE.getPossibleValues()) {
                    BlockState stairs = set.stairs().get().defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.SHAPE, joined);
                    double[] room = {0};
                    stairs.getShape(level, pos).forAllBoxes((x0, y0, z0, x1, y1, z1) -> room[0] += (x1 - x0) * (y1 - y0) * (z1 - z0));
                    double weighs = PhysicsBlockPropertyHelper.getMass(level, pos, stairs);
                    helper.assertTrue(Math.abs(weighs - mass * room[0]) < 0.001 && room[0] < 1, joined + " stairs of " + grade.name() + " weigh " + weighs + ", their plate " + mass);
                }
            }
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** How much of its block a shape fills, by counting points inside it. */
    private static double filled(PlateShape shape) {
        int in = 0;
        int cells = 96;
        for (int i = 0; i < cells * cells * cells; i++) {
            // Off the middle of their cells by a third and a sixth, so that no point lies on a slope.
            in += shape.solid(net.minecraft.core.Direction.SOUTH, net.minecraft.world.level.block.state.properties.Half.BOTTOM, (i % cells + 0.5) / cells,
                    (i / cells % cells + 0.5 - 1 / 3.0) / cells, (i / cells / cells + 0.5 + 1 / 6.0) / cells) ? 1 : 0;
        }
        return (double) in / (cells * cells * cells);
    }

    /** A Cover Frame's shapes weigh their share of the frame, and a Carved Block an eighth of a Hull Plate for each half cube of it that has a piece. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCutFrameAndACarvedBlockWeighWhatIsLeft(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, new BlockPos(1_751_300, 80, 0), 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos pos = new BlockPos(1_751_300, 80, 0);
            ModBlocks.COVER_FRAMES.values().forEach(set -> {
                double whole = PhysicsBlockPropertyHelper.getMass(level, pos, set.block().get().defaultBlockState());
                double slope = PhysicsBlockPropertyHelper.getMass(level, pos, set.shaped().get().defaultBlockState().setValue(ShapedPlateBlock.SHAPE, PlateShape.SLOPE));
                helper.assertTrue(whole > 0 && Math.abs(slope - whole / 2) < 1e-3, "a slope of " + set.grade().name() + "'s frame weighs " + slope + " of " + whole);
            });
            double plate = PhysicsBlockPropertyHelper.getMass(level, pos, ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState());
            BlockState carved = ModBlocks.CARVED_BLOCK.get().defaultBlockState();
            for (int halves : new int[] {255, 0b1111, 0b10000001, 0b100}) {
                double weighs = PhysicsBlockPropertyHelper.getMass(level, pos, carved.setValue(com.voidreclaimer.hull.CarvedBlock.HALVES, halves));
                helper.assertTrue(Math.abs(weighs - plate * Integer.bitCount(halves) / 8) < 1e-3, Integer.bitCount(halves) + " half cubes weigh " + weighs + ", a plate " + plate);
            }
            helper.succeed();
        });
    }

    /** The boxes of a shape turned (or mirrored) as a structure turns: each box's corners taken round the block's middle. */
    private static VoxelShape moved(VoxelShape shape, java.util.function.UnaryOperator<Vec3> move) {
        VoxelShape out = Shapes.empty();
        for (net.minecraft.world.phys.AABB box : shape.toAabbs()) {
            Vec3 a = move.apply(new Vec3(box.minX - 0.5, box.minY, box.minZ - 0.5));
            Vec3 b = move.apply(new Vec3(box.maxX - 0.5, box.maxY, box.maxZ - 0.5));
            out = Shapes.or(out, Shapes.create(new net.minecraft.world.phys.AABB(a, b).move(0.5, 0, 0.5)));
        }
        return out;
    }

    /** A blueprint, a bearing or a station that turns or mirrors a shaped plate turns the solid part with it: no shape ends up another way round. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aShapedPlateTurnsAndMirrorsWithItsShip(GameTestHelper helper) {
        for (PlateFamily family : families()) {
            for (PlateShape shape : family.shapes()) {
                if (shape == PlateShape.STAIRS) {
                    continue; // a stairs block, which the game turns
                }
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    for (Half half : Half.values()) {
                        BlockState state = ShapedBlock.lay(family.shaped().get().defaultBlockState(), shape, new PlateTurn(facing, half));
                        VoxelShape boxes = shape.boxes(facing, half);
                        check(helper, state, "a quarter turn", state.rotate(Rotation.CLOCKWISE_90), moved(boxes, at -> new Vec3(-at.z, at.y, at.x)));
                        check(helper, state, "a half turn", state.rotate(Rotation.CLOCKWISE_180), moved(boxes, at -> new Vec3(-at.x, at.y, -at.z)));
                        // LEFT_RIGHT swaps north and south, FRONT_BACK east and west.
                        check(helper, state, "mirrored left to right", state.mirror(Mirror.LEFT_RIGHT), moved(boxes, at -> new Vec3(at.x, at.y, -at.z)));
                        check(helper, state, "mirrored front to back", state.mirror(Mirror.FRONT_BACK), moved(boxes, at -> new Vec3(-at.x, at.y, at.z)));
                    }
                }
            }
        }
        helper.succeed();
    }

    private static void check(GameTestHelper helper, BlockState from, String how, BlockState to, VoxelShape wanted) {
        VoxelShape got = ShapedBlock.boxes(to);
        helper.assertTrue(!Shapes.joinIsNotEmpty(got, wanted, net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME), from + " " + how + " became " + to);
    }

    /**
     * A canopy of long slopes turns a corner in glass (more-shapes): where the corner meets a straight slope no pane is drawn between them, on both
     * sides and in both halves, and each comes back from a save as it was. A lamp has no such corner: its shape says so.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCanopyOfLongSlopesTurnsItsCorner(GameTestHelper helper) {
        PlateFamily window = PlateFamily.VIEWPORT;
        for (Half half : Half.values()) {
            for (PlateShape[] pair : new PlateShape[][] {{PlateShape.LOW_CORNER, PlateShape.LOW_SLOPE}, {PlateShape.HIGH_CORNER, PlateShape.HIGH_SLOPE}}) {
                BlockState corner = ShapedBlock.lay(window.shaped().get().defaultBlockState(), pair[0], new PlateTurn(Direction.SOUTH, half));
                BlockState south = ShapedBlock.lay(window.shaped().get().defaultBlockState(), pair[1], new PlateTurn(Direction.SOUTH, half));
                BlockState east = ShapedBlock.lay(window.shaped().get().defaultBlockState(), pair[1], new PlateTurn(Direction.EAST, half));
                helper.assertTrue(corner.skipRendering(south, Direction.EAST) && south.skipRendering(corner, Direction.WEST), corner + " and " + south + " to its east show a pane between them");
                helper.assertTrue(corner.skipRendering(east, Direction.SOUTH) && east.skipRendering(corner, Direction.NORTH), corner + " and " + east + " to its south show a pane between them");
                helper.assertTrue(!south.skipRendering(east, Direction.EAST), "a slope's end beside one that climbs another way is hidden");
                BlockState back = net.minecraft.nbt.NbtUtils.readBlockState(helper.getLevel().holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                        net.minecraft.nbt.NbtUtils.writeBlockState(corner));
                helper.assertTrue(back == corner, corner + " came back from a save as " + back);
            }
        }
        helper.assertTrue(PlateFamily.LAMP.next(PlateShape.LOW_CORNER) == null && window.next(PlateShape.LOW_CORNER) == PlateShape.LOW_CORNER, "a lamp's shapes and a window's are the same");
        helper.succeed();
    }

    private static void ask(ServerPlayer player, PlateShape shape, BlockPos at) {
        PlateShapePayload.take(player, new PlateShapePayload(Optional.ofNullable(shape),
                Optional.of(new BlockHitResult(new Vec3(at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5), Direction.UP, at, false))));
    }

    /**
     * The wheel gives a placed plate another shape for nothing, its wear kept: the shape it has already turns it, and the whole block is a shape
     * too. The server refuses a plate out of reach, a hand without a plate, a player who may not build, a block that is no plate, and a shape
     * that would close on a body.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theWheelReshapesAPlacedPlateForNothing(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_752_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ModBlocks.HullSet set = ModBlocks.HULL.get(HullGrade.ARMORED.name());
            BlockState worn = set.block().get().defaultBlockState().setValue(BlockWearStage.STAGE, 1);
            BlockPos far = at.offset(9, 0, 0);
            BlockPos slab = at.above(2);
            level.setBlock(at, worn, 3);
            level.setBlock(far, worn, 3);
            level.setBlock(slab, set.slab().get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            try {
                // Any plate in hand will do: the placed one keeps its own grade.
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get(), 5));
                ask(player, PlateShape.SLOPE, at);
                BlockState slope = level.getBlockState(at);
                helper.assertTrue(slope.is(set.shaped().get()) && slope.getValue(ShapedPlateBlock.SHAPE) == PlateShape.SLOPE && slope.getValue(BlockWearStage.STAGE) == 1,
                        "a worn armored plate asked to be a slope is " + slope);
                ask(player, PlateShape.SLOPE, at);
                helper.assertTrue(level.getBlockState(at).equals(ShapedBlock.turned(slope)), "the shape it has should turn it: " + level.getBlockState(at));
                ask(player, PlateShape.LOW_SLOPE, at);
                BlockState low = level.getBlockState(at);
                helper.assertTrue(low.getValue(ShapedPlateBlock.SHAPE) == PlateShape.LOW_SLOPE && low.getValue(ShapedPlateBlock.FACING) == ShapedBlock.turned(slope).getValue(ShapedPlateBlock.FACING),
                        "a low slope from a slope should lie the same way: " + low);
                ask(player, null, at);
                helper.assertTrue(level.getBlockState(at).equals(worn), "asked to be whole again it is " + level.getBlockState(at));
                helper.assertTrue(player.getMainHandItem().getCount() == 5, "reshaping took or gave plates: " + player.getMainHandItem());

                ask(player, PlateShape.SLOPE, far);
                helper.assertTrue(level.getBlockState(far).equals(worn), "a plate out of reach was reshaped: " + level.getBlockState(far));
                BlockState slabState = level.getBlockState(slab);
                ask(player, PlateShape.SLOPE, slab);
                helper.assertTrue(level.getBlockState(slab).equals(slabState), "a slab, half a plate, was reshaped: " + level.getBlockState(slab));
                player.getAbilities().mayBuild = false;
                ask(player, PlateShape.SLOPE, at);
                helper.assertTrue(level.getBlockState(at).equals(worn), "a player who may not build reshaped a plate: " + level.getBlockState(at));
                player.getAbilities().mayBuild = true;
                ItemStack plates = player.getMainHandItem();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                ask(player, PlateShape.SLOPE, at);
                helper.assertTrue(level.getBlockState(at).equals(worn), "a hand with no plate reshaped one: " + level.getBlockState(at));
                player.setItemInHand(InteractionHand.MAIN_HAND, plates);

                // A panel on the far side leaves room for the body, which the whole block would close on.
                BlockState panel = set.shaped().get().defaultBlockState().setValue(ShapedPlateBlock.SHAPE, PlateShape.PANEL).setValue(ShapedPlateBlock.FACING, Direction.SOUTH);
                level.setBlock(at, panel, 3);
                player.moveTo(at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.2, 0f, 0f);
                ask(player, null, at);
                helper.assertTrue(level.getBlockState(at).equals(panel), "a plate closed on a body: " + level.getBlockState(at));

                PlateShapePayload.take(player, new PlateShapePayload(Optional.of(PlateShape.FIN), Optional.empty()));
                helper.assertTrue(PlateShapeChoice.of(player) == PlateShape.FIN && level.getBlockState(at).equals(panel), "picking a shape for the next plates: "
                        + PlateShapeChoice.of(player) + ", the plate aimed at " + level.getBlockState(at));
            } finally {
                PlateShapeChoice.set(player, null);
                TestPlayers.remove(player);
            }
            level.removeBlock(at, false);
            level.removeBlock(far, false);
            level.removeBlock(slab, false);
            helper.succeed();
        });
    }

    /**
     * A wired plate, a lamp and a window go in as the shape picked if they come in it, else whole; each weighs its share of its whole block, and breaks
     * and drops as it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLampOrWindowTakesTheShapesItHas(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_753_000, 80, 0);
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            BlockPos at = floor.above();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            try {
                for (PlateFamily family : families()) {
                    Block whole = family.block().get();
                    level.setBlock(at, whole.defaultBlockState(), 3);
                    double mass = PhysicsBlockPropertyHelper.getMass(level, at, level.getBlockState(at));
                    float hardness = level.getBlockState(at).getDestroySpeed(level, at);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(whole, 40));
                    for (PlateShape shape : PlateShape.CUT) {
                        if (family.half(shape)) {
                            continue; // The crafted slab, half a plate: PlateSlabGameTests.
                        }
                        level.removeBlock(at, false);
                        PlateShapeChoice.set(player, shape);
                        int before = player.getMainHandItem().getCount();
                        clickTop(level, player, floor);
                        BlockState placed = level.getBlockState(at);
                        helper.assertTrue(family.shapes().contains(shape) ? placed.is(family.shaped().get()) && ShapedBlock.shape(placed) == shape : placed.is(whole),
                                whole + " with a " + shape + " picked went in as " + placed);
                        helper.assertTrue(player.getMainHandItem().getCount() == before - 1, "a " + shape + " cost " + (before - player.getMainHandItem().getCount()));
                        double weighs = PhysicsBlockPropertyHelper.getMass(level, at, placed);
                        double share = family.shapes().contains(shape) ? filled(shape) : 1;
                        helper.assertTrue(Math.abs(weighs - mass * share) < 0.01 * mass && placed.getDestroySpeed(level, at) == hardness, placed + " weighs " + weighs + " and is as hard as "
                                + placed.getDestroySpeed(level, at) + ", whole " + mass + " and " + hardness);
                        List<ItemStack> drops = Block.getDrops(placed, level, at, level.getBlockEntity(at), player, new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE));
                        helper.assertTrue(drops.size() == 1 && drops.get(0).is(whole.asItem()) && drops.get(0).getCount() == 1, placed + " drops " + drops);
                        if (family.shapes().contains(shape)) {
                            ItemStack held = player.getMainHandItem();
                            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.simibubi.create.AllItems.WRENCH.get()));
                            clickTop(level, player, at);
                            helper.assertTrue(level.getBlockState(at).equals(ShapedBlock.turned(placed)), "a wrench on " + placed + " made " + level.getBlockState(at));
                            player.setItemInHand(InteractionHand.MAIN_HAND, held);
                        }
                    }
                }
            } finally {
                PlateShapeChoice.set(player, null);
                TestPlayers.remove(player);
            }
            level.removeBlock(at, false);
            level.removeBlock(floor, false);
            helper.succeed();
        });
    }

    /**
     * The wheel gives a placed wired plate or lamp another shape and leaves what it holds in it: its power, its water, its dye and its light. Power runs
     * on through a shaped wired plate to a shaped lamp. A shape a lamp does not come in changes nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aReshapedWireAndLampKeepTheirPower(GameTestHelper helper) {
        BlockPos wire = new BlockPos(1_754_000, 80, 0);
        BlockPos lamp = wire.east();
        TestAreas.inEntityTickingArea(helper, wire, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(wire, ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState().setValue(WiredPlateBlock.WATERLOGGED, true), 3);
            level.setBlock(lamp, ModBlocks.HULL_LAMP.get().defaultBlockState().setValue(ShipLightBlock.COLOR, net.minecraft.world.item.DyeColor.RED), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, wire.getX() + 0.5, wire.getY() + 0.5, wire.getZ() - 2.5);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.HULL_LAMP.get()));
            var energy = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, wire, Direction.WEST);
            int put = energy.receiveEnergy(Integer.MAX_VALUE, false);
            helper.assertTrue(put > 0, "the wired plate took no power");
            for (PlateShape shape : new PlateShape[] {PlateShape.SLOPE, PlateShape.POST, null, PlateShape.CORNER}) {
                ask(player, shape, wire);
                BlockState now = level.getBlockState(wire);
                helper.assertTrue(ShapedBlock.shape(now) == shape && now.getValue(WiredPlateBlock.WATERLOGGED), "the wired plate asked to be a " + shape + " is " + now);
                int holds = level.getBlockEntity(wire) instanceof WiredPlateBlockEntity plate ? plate.storedEnergy() : -1;
                helper.assertTrue(holds == put, "a wired plate with " + put + " FE made a " + shape + " holds " + holds);
            }
            ask(player, PlateShape.PANEL, lamp);
            helper.assertTrue(level.getBlockState(lamp).is(ModBlocks.HULL_LAMP.get()), "a lamp comes in no panel, it is " + level.getBlockState(lamp));
            ask(player, PlateShape.SLOPE, lamp);
            helper.assertTrue(level.getBlockState(lamp).is(ModBlocks.HULL_LAMP_SHAPED.get()) && level.getBlockState(lamp).getValue(ShipLightBlock.COLOR) == net.minecraft.world.item.DyeColor.RED,
                    "a red lamp asked to be a slope is " + level.getBlockState(lamp));
            int[] lit = {0};
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.getBlockEntity(lamp) instanceof ShipLightBlockEntity light && light.isLit()
                    && level.getBlockState(lamp).getValue(ShipLightBlock.LIT) && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, lamp) == 15,
                    "the sloped lamp beside the shaped wired plate is dark: " + level.getBlockState(lamp))).thenExecute(() -> {
                        lit[0] = ((ShipLightBlockEntity) level.getBlockEntity(lamp)).storedEnergy();
                        ask(player, null, lamp);
                        BlockState back = level.getBlockState(lamp);
                        int holds = ((ShipLightBlockEntity) level.getBlockEntity(lamp)).storedEnergy();
                        TestPlayers.remove(player);
                        helper.assertTrue(back.is(ModBlocks.HULL_LAMP.get()) && back.getValue(ShipLightBlock.LIT) && back.getValue(ShipLightBlock.COLOR) == net.minecraft.world.item.DyeColor.RED
                                && holds == lit[0] && holds > 0, "a lit red lamp with " + lit[0] + " FE made whole again is " + back + " with " + holds);
                        level.removeBlock(wire, false);
                        level.removeBlock(lamp, false);
                    }).thenSucceed();
        });
    }

    /**
     * Stairs on the wheel (the owner's answer n1222k-stairs-slabs) are the plate's own stairs block, joined to the stairs beside it, for one plate; it
     * breaks into one stairs item. The wheel turns a placed plate into the same stairs, turns them, and makes them a slope or a plate again, wear
     * kept, nothing taken or given. What has no stairs goes in whole and stays as it is.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void stairsFromTheWheelAreThePlatesOwnStairs(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_800_000, 80, 0);
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            BlockPos at = floor.above();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            try {
                PlateShapeChoice.set(player, PlateShape.STAIRS);
                for (ModBlocks.HullSet set : ModBlocks.HULL.values()) {
                    String name = set.grade().name();
                    level.removeBlock(at, false);
                    level.setBlock(at.south(), set.stairs().get().defaultBlockState().setValue(ShapedBlock.FACING, Direction.EAST), 3);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(set.block().get(), 5));
                    clickTop(level, player, floor);
                    BlockState placed = level.getBlockState(at);
                    helper.assertTrue(placed.is(set.stairs().get()) && player.getMainHandItem().getCount() == 4, name + " as stairs: " + placed + ", left " + player.getMainHandItem());
                    helper.assertTrue(placed.getValue(net.minecraft.world.level.block.StairBlock.SHAPE) != net.minecraft.world.level.block.state.properties.StairsShape.STRAIGHT,
                            "stairs beside stairs that run across them did not join: " + placed);
                    dropsOne(helper, level, player, at, set.stairs().get());

                    BlockState worn = set.block().get().defaultBlockState().setValue(BlockWearStage.STAGE, 1);
                    level.setBlock(at, worn, 3);
                    ask(player, PlateShape.STAIRS, at);
                    BlockState reshaped = level.getBlockState(at);
                    helper.assertTrue(reshaped.equals(placed.setValue(BlockWearStage.STAGE, 1)), "a worn plate made stairs is " + reshaped + ", a placed one " + placed);
                    ask(player, PlateShape.STAIRS, at);
                    helper.assertTrue(level.getBlockState(at).is(set.stairs().get()) && level.getBlockState(at).getValue(ShapedBlock.FACING) == Direction.WEST,
                            "stairs asked to be stairs should turn from south to west: " + level.getBlockState(at));
                    ask(player, PlateShape.SLOPE, at);
                    BlockState slope = level.getBlockState(at);
                    helper.assertTrue(ShapedBlock.shape(slope) == PlateShape.SLOPE && slope.getValue(ShapedBlock.FACING) == Direction.WEST && slope.getValue(BlockWearStage.STAGE) == 1,
                            "worn stairs facing west made a slope are " + slope);
                    ask(player, PlateShape.STAIRS, at);
                    ask(player, null, at);
                    helper.assertTrue(level.getBlockState(at).equals(worn), "stairs made whole again are " + level.getBlockState(at));
                    dropsOne(helper, level, player, at, set.block().get());
                    helper.assertTrue(player.getMainHandItem().getCount() == 4, "reshaping took or gave plates: " + player.getMainHandItem());
                }
                level.removeBlock(at.south(), false);
                for (PlateFamily family : families()) {
                    if (family.stairs() != null) {
                        continue;
                    }
                    Block whole = family.block().get();
                    level.removeBlock(at, false);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(whole, 5));
                    clickTop(level, player, floor);
                    helper.assertTrue(level.getBlockState(at).is(whole), whole + " with stairs picked went in as " + level.getBlockState(at));
                    ask(player, PlateShape.STAIRS, at);
                    helper.assertTrue(level.getBlockState(at).is(whole), whole + " asked to be stairs is " + level.getBlockState(at));
                }
            } finally {
                PlateShapeChoice.set(player, null);
                TestPlayers.remove(player);
            }
            level.removeBlock(at, false);
            level.removeBlock(at.south(), false);
            level.removeBlock(floor, false);
            helper.succeed();
        });
    }

    private static void dropsOne(GameTestHelper helper, ServerLevel level, ServerPlayer player, BlockPos at, Block wanted) {
        BlockState state = level.getBlockState(at);
        List<ItemStack> drops = Block.getDrops(state, level, at, null, player, new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE));
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(wanted.asItem()) && drops.get(0).getCount() == 1, state + " drops " + drops + ", not one " + wanted);
    }

    /**
     * A plate goes in against a block whose own click only prints its readout, no sneak needed, from either hand (build-against-readouts); with both hands
     * empty the click is still the readout's, and a hatch still opens at a click, plate in hand or not.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPlateGoesInAgainstABlockThatOnlyReadsOut(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_750_000, 80, 128);
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos at = floor.above();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            Block plate = ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get();
            try {
                List<Block> readers = List.of(ModBlocks.WIRED_HULL_PLATE.get(), ModBlocks.HULL_BATTERY.get(), ModBlocks.HULL_LAMP.get(), ModBlocks.SOLAR_PANEL.get(), ModBlocks.SWARM_DISH.get(),
                        ModBlocks.RELAY.get(), ModBlocks.CHARGING_PAD.get(), ModBlocks.GREENHOUSE.get(), ModBlocks.VIDEO_SCREEN.get(), ModBlocks.HULL_CAMERA.get(),
                        ModBlocks.MAG_CLAMP.get(), ModBlocks.BLUEPRINT_PRINTER.get());
                for (Block reader : readers) {
                    level.setBlock(floor, reader.defaultBlockState(), 3);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(plate, 2));
                    clickTop(level, player, floor);
                    helper.assertTrue(level.getBlockState(at).is(plate) && player.getMainHandItem().getCount() == 1, "a plate clicked on " + reader + " left " + level.getBlockState(at));
                    level.removeBlock(at, false);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(plate));
                    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
                    var offHand = level.getBlockState(floor).useWithoutItem(level, player, hit);
                    helper.assertTrue(!offHand.consumesAction(), "an empty main hand on " + reader + " kept the off hand's plate from it: " + offHand);
                    player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    var empty = level.getBlockState(floor).useWithoutItem(level, player, hit);
                    helper.assertTrue(empty.consumesAction() && level.getBlockState(at).isAir(), "empty hands no longer read " + reader + ": " + empty);
                    level.removeBlock(floor, false);
                }
                level.setBlock(floor, ModBlocks.HULL_HATCH.get().defaultBlockState(), 3);
                BlockState shut = level.getBlockState(floor);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(plate));
                clickTop(level, player, floor);
                helper.assertTrue(!level.getBlockState(floor).equals(shut) && player.getMainHandItem().getCount() == 1, "a plate clicked on a hatch no longer works the hatch: " + level.getBlockState(floor));
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(at, false);
                level.removeBlock(floor, false);
            }
            helper.succeed();
        });
    }
}
