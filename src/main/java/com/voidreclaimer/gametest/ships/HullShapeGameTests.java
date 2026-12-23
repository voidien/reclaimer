package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.PlateShapeChoice;
import com.voidreclaimer.hull.ShapedPlateBlock;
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
    /** A player's click with the stack in hand on the top of the block at {@code on}, as the game takes it. */
    private static void clickTop(ServerLevel level, ServerPlayer player, BlockPos on) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(on.getX() + 0.5, on.getY() + 1.0, on.getZ() + 0.5), Direction.UP, on, false));
    }

    /**
     * With no shape picked a plate goes in whole; with one picked it goes in as that shape, for one plate, in every grade and paint; a
     * picked shape broken, whole or worn, gives back the one plate. The player who leaves comes back with whole blocks.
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
                    clickTop(level, player, floor);
                    helper.assertTrue(level.getBlockState(at).is(set.block().get()) && player.getMainHandItem().getCount() == 39,
                            set.grade().name() + " with no shape picked: " + level.getBlockState(at) + ", " + player.getMainHandItem());
                    for (PlateShape shape : PlateShape.values()) {
                        level.removeBlock(at, false);
                        PlateShapeChoice.set(player, shape);
                        int before = player.getMainHandItem().getCount();
                        clickTop(level, player, floor);
                        BlockState placed = level.getBlockState(at);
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

    /** Every shape weighs a whole plate and is as hard as one, in every grade: the grade decides weight and strength, not the cut. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void everyShapeWeighsAndBreaksAsItsPlate(GameTestHelper helper) {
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
                for (PlateShape shape : PlateShape.values()) {
                    level.setBlock(pos, set.shaped().get().defaultBlockState().setValue(ShapedPlateBlock.SHAPE, shape), 3);
                    BlockState state = level.getBlockState(pos);
                    double shaped = PhysicsBlockPropertyHelper.getMass(level, pos, state);
                    helper.assertTrue(Math.abs(shaped - mass) < 1e-6, "a " + shape + " of " + grade.name() + " weighs " + shaped + ", its plate " + mass);
                    helper.assertTrue(state.getDestroySpeed(level, pos) == hardness && set.shaped().get().getExplosionResistance() == blast,
                            "a " + shape + " of " + grade.name() + " is not as strong as its plate");
                }
            }
            level.removeBlock(pos, false);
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
        BlockState plate = ModBlocks.HULL.get(HullGrade.STANDARD.name()).shaped().get().defaultBlockState();
        for (PlateShape shape : PlateShape.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (Half half : Half.values()) {
                    BlockState state = plate.setValue(ShapedPlateBlock.SHAPE, shape).setValue(ShapedPlateBlock.FACING, facing).setValue(ShapedPlateBlock.HALF, half);
                    VoxelShape boxes = shape.boxes(facing, half);
                    check(helper, state, "a quarter turn", state.rotate(Rotation.CLOCKWISE_90), moved(boxes, at -> new Vec3(-at.z, at.y, at.x)));
                    check(helper, state, "a half turn", state.rotate(Rotation.CLOCKWISE_180), moved(boxes, at -> new Vec3(-at.x, at.y, -at.z)));
                    // LEFT_RIGHT swaps north and south, FRONT_BACK east and west.
                    check(helper, state, "mirrored left to right", state.mirror(Mirror.LEFT_RIGHT), moved(boxes, at -> new Vec3(at.x, at.y, -at.z)));
                    check(helper, state, "mirrored front to back", state.mirror(Mirror.FRONT_BACK), moved(boxes, at -> new Vec3(-at.x, at.y, at.z)));
                }
            }
        }
        helper.succeed();
    }

    private static void check(GameTestHelper helper, BlockState from, String how, BlockState to, VoxelShape wanted) {
        VoxelShape got = to.getValue(ShapedPlateBlock.SHAPE).boxes(to.getValue(ShapedPlateBlock.FACING), to.getValue(ShapedPlateBlock.HALF));
        helper.assertTrue(!Shapes.joinIsNotEmpty(got, wanted, net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME), from + " " + how + " became " + to);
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
                helper.assertTrue(level.getBlockState(at).equals(ShapedPlateBlock.turned(slope)), "the shape it has should turn it: " + level.getBlockState(at));
                ask(player, PlateShape.LOW_SLOPE, at);
                BlockState low = level.getBlockState(at);
                helper.assertTrue(low.getValue(ShapedPlateBlock.SHAPE) == PlateShape.LOW_SLOPE && low.getValue(ShapedPlateBlock.FACING) == ShapedPlateBlock.turned(slope).getValue(ShapedPlateBlock.FACING),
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
}
