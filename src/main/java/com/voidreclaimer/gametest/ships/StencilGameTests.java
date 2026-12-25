package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.MarkRing;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingBlock;
import com.voidreclaimer.hull.PlateFamily;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.Reshape;
import com.voidreclaimer.hull.NextMarking;
import com.voidreclaimer.hull.Lying;
import net.minecraft.gametest.framework.GameTestAssertException;
import javax.annotation.Nullable;
import com.voidreclaimer.hull.StenciledPlateBlock;
import com.voidreclaimer.hull.StenciledPlateBlockEntity;
import com.voidreclaimer.network.MarkingPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Stencil (the owner's answer n1225d-marks-how, "Both."): what a click paints into a hull plate's side, what wipes it, and what a painted plate keeps through everything. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StencilGameTests {
    private StencilGameTests() {}

    /**
     * A click with what is in the main hand on the middle of {@code face} of the block at {@code on}, first as an item that goes before blocks does. The
     * Stencil paints what its outline shows, and nothing where that shows none.
     */
    private static void click(ServerPlayer player, BlockPos on, Direction face) {
        if (!player.getMainHandItem().is(ModItems.STENCIL.get())) {
            press(player, on, face);
            return;
        }
        NextMarking shown = NextMarking.of(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on), face, on, false));
        StenciledPlateBlockEntity.Side was = painting(player.serverLevel(), on, face);
        press(player, on, face);
        StenciledPlateBlockEntity.Side is = painting(player.serverLevel(), on, face);
        boolean painted = is != null && !is.equals(was);
        if (painted != (shown != null) || painted && !(shown.marking().equals(is.paint().marking()) && shown.color() == is.paint().color() && shown.ring().equals(is.paint().ring())
                && Lying.of(shown.state()).equals(is.lies()) && shown.pos().equals(on.relative(face)))) {
            throw new GameTestAssertException("the outline shows " + shown + " and the click paints " + is + " over " + was);
        }
    }

    @Nullable
    private static StenciledPlateBlockEntity.Side painting(ServerLevel level, BlockPos pos, Direction face) {
        return level.getBlockEntity(pos) instanceof StenciledPlateBlockEntity plate ? plate.on(face) : null;
    }

    private static void press(ServerPlayer player, BlockPos on, Direction face) {
        Vec3 at = Vec3.atCenterOf(on).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5));
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at, face, on, false));
    }

    private static void sneakClick(ServerPlayer player, BlockPos on, Direction face) {
        player.setShiftKeyDown(true);
        click(player, on, face);
        player.setShiftKeyDown(false);
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    /** Holds the Stencil, {@code name} picked on the wheel. */
    private static void pick(ServerPlayer player, String name) {
        hold(player, new ItemStack(ModItems.STENCIL.get()));
        MarkingPayload.take(player, new MarkingPayload(com.voidreclaimer.VoidReclaimer.id(name)));
    }

    private static StenciledPlateBlockEntity.Side on(GameTestHelper helper, ServerLevel level, BlockPos pos, Direction face) {
        helper.assertTrue(level.getBlockEntity(pos) instanceof StenciledPlateBlockEntity plate && plate.on(face) != null, "nothing painted on the " + face + " side at " + pos + ": " + level.getBlockState(pos));
        return ((StenciledPlateBlockEntity) level.getBlockEntity(pos)).on(face);
    }

    private static BlockState plate(String grade) {
        return ModBlocks.HULL.get(grade).block().get().defaultBlockState();
    }

    /**
     * A plate takes a marking on each of its six sides for nothing; one dye colours one, another marking goes over it in the colour it had, a wrench turns
     * it, plain or sneaking, and a sneaking click wipes the side alone. With the last one wiped it is the plain plate again, worn as it was. Nothing but a
     * whole hull plate is painted, nor cut by a carver once it is.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aStencilPaintsEverySideAndWipesItClean(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_887_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            BlockState plain = plate("hull_plating").setValue(BlockWearStage.STAGE, BlockWearStage.WORN);
            try {
                level.setBlock(pos, plain, 3);
                for (Direction face : Direction.values()) {
                    pick(player, "a");
                    click(player, pos, face);
                    helper.assertTrue(player.getMainHandItem().is(ModItems.STENCIL.get()) && player.getMainHandItem().getCount() == 1 && level.isEmptyBlock(pos.relative(face)), "painting took something, or put something down");
                    var side = on(helper, level, pos, face);
                    helper.assertTrue(side.paint().marking().equals(Marking.BUILT_IN.get("a")) && side.paint().color() == DyeColor.WHITE && side.lies().facing() == face
                            && (face.getAxis().isVertical() || side.lies().side(0) == Direction.UP), "on the " + face + " side: " + side);
                    hold(player, new ItemStack(Items.RED_DYE, 5));
                    click(player, pos, face);
                    click(player, pos, face);
                    helper.assertTrue(on(helper, level, pos, face).paint().color() == DyeColor.RED && player.getMainHandItem().getCount() == 4, "two clicks of red dye: " + on(helper, level, pos, face) + ", " + player.getMainHandItem());
                    pick(player, "arrow");
                    click(player, pos, face);
                    side = on(helper, level, pos, face);
                    helper.assertTrue(side.paint().marking().equals(Marking.BUILT_IN.get("arrow")) && side.paint().color() == DyeColor.RED, "painted over: " + side);
                    for (int turn = 1; turn < 3; turn++) {
                        hold(player, AllItems.WRENCH.asStack());
                        if (turn == 1) {
                            click(player, pos, face);
                        } else {
                            sneakClick(player, pos, face);
                        }
                        helper.assertTrue(on(helper, level, pos, face).lies().side(0) == side.lies().side(turn) && player.getInventory().countItem(plain.getBlock().asItem()) == 0,
                                "wrench " + turn + " turned " + side + " to " + on(helper, level, pos, face));
                    }
                }
                BlockState painted = level.getBlockState(pos);
                helper.assertTrue(painted.getBlock() instanceof StenciledPlateBlock block && block.plate() == plain.getBlock() && painted.getValue(BlockWearStage.STAGE) == BlockWearStage.WORN,
                        "six painted sides made " + plain + " into " + painted);
                pick(player, "caution");
                click(player, pos, Direction.UP);
                hold(player, new ItemStack(Items.BLUE_DYE, 5));
                click(player, pos, Direction.UP);
                helper.assertTrue(player.getMainHandItem().getCount() == 5, "a warning sign took a dye");
                hold(player, new ItemStack(ModItems.PLATE_CARVER.get()));
                click(player, pos, Direction.UP);
                helper.assertTrue(level.getBlockState(pos) == painted, "the Plate Carver cut a painted plate: " + level.getBlockState(pos));

                BlockState reshaped = Reshape.as(painted, PlateFamily.of(painted), PlateShape.SLOPE, Direction.UP, Direction.NORTH, new Vec3(0.5, 1, 0.5));
                helper.assertTrue(reshaped.is(ModBlocks.HULL.get("hull_plating").shaped().get()) && reshaped.getValue(BlockWearStage.STAGE) == BlockWearStage.WORN, "cut to a slope it is " + reshaped);

                pick(player, "line");
                for (Direction face : Direction.values()) {
                    on(helper, level, pos, face);
                    sneakClick(player, pos, face);
                    boolean last = face == Direction.values()[5];
                    helper.assertTrue(last ? level.getBlockState(pos) == plain && level.getBlockEntity(pos) == null
                            : level.getBlockEntity(pos) instanceof StenciledPlateBlockEntity left && left.on(face) == null && left.sides().size() == 5 - face.ordinal(), "wiped the " + face + " side: " + level.getBlockState(pos));
                }
                sneakClick(player, pos, Direction.UP);
                helper.assertTrue(level.getBlockState(pos) == plain, "wiping a plain plate made it " + level.getBlockState(pos));
                for (Block other : new Block[] {Blocks.STONE, ModBlocks.HULL.get("hull_plating").slab().get(), ModBlocks.HULL.get("hull_plating").shaped().get(), ModBlocks.CARVED_BLOCK.get()}) {
                    level.setBlock(pos, other.defaultBlockState(), 3);
                    BlockState before = level.getBlockState(pos);
                    click(player, pos, Direction.UP);
                    helper.assertTrue(level.getBlockState(pos) == before && level.isEmptyBlock(pos.above()), "the Stencil changed " + before + " to " + level.getBlockState(pos));
                }
            } finally {
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /** For every grade and paint a painted plate is its plate in all but its look: how hard it is, its sound, its light, its tags (and so its weight), its name in hand and what it drops. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPaintedPlateIsItsPlateInAllElse(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_888_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            helper.assertTrue(!ModBlocks.HULL.isEmpty(), "no hull plates");
            try {
                for (ModBlocks.HullSet set : ModBlocks.HULL.values()) {
                    for (int stage : new int[] {0, BlockWearStage.WORN}) {
                        BlockState plain = set.block().get().defaultBlockState().setValue(BlockWearStage.STAGE, stage);
                        level.setBlock(pos, plain, 3);
                        helper.assertTrue(StenciledPlateBlock.paint(level, pos, Direction.UP, Marking.BUILT_IN.get("7"), Direction.NORTH), set.grade().name() + " was not painted");
                        BlockState painted = level.getBlockState(pos);
                        String what = set.grade().name() + ", stage " + stage + ": " + painted;
                        helper.assertTrue(painted.is(set.stenciled().get()) && set.stenciled().get().plain(painted) == plain, what);
                        helper.assertTrue(painted.getDestroySpeed(level, pos) == plain.getDestroySpeed(level, pos) && painted.getBlock().getExplosionResistance() == plain.getBlock().getExplosionResistance()
                                && painted.getSoundType() == plain.getSoundType() && painted.getLightEmission(level, pos) == plain.getLightEmission(level, pos)
                                && painted.requiresCorrectToolForDrops() == plain.requiresCorrectToolForDrops() && painted.getMapColor(level, pos) == plain.getMapColor(level, pos)
                                && painted.getPistonPushReaction() == plain.getPistonPushReaction() && painted.canOcclude() == plain.canOcclude(), what + " is not as strong, loud or bright as its plate");
                        var tags = painted.getTags().map(TagKey::location).collect(Collectors.toSet());
                        var wanted = plain.getTags().map(TagKey::location).collect(Collectors.toSet());
                        // The three it has more: put back by a repair, it has its markings again, and a click near a ghost, or the Waker, goes by it as by the plate.
                        helper.assertTrue(com.voidreclaimer.nanite.GhostPrint.clickPrints(level, pos, plain, null) && com.voidreclaimer.nanite.GhostPrint.clickPrints(level, pos, painted, null),
                                what + ": a click near a ghost does not print on it");
                        helper.assertTrue(tags.remove(com.voidreclaimer.registry.ModTags.GHOST_KEEPS_DATA.location()) && tags.remove(ModBlocks.PRINTED_NEAR_GHOSTS.location())
                                && tags.remove(ModBlocks.USED_WITH_ITEMS_ONLY.location()) && tags.equals(wanted), what + " has the tags " + tags + ", its plate " + wanted);
                        helper.assertTrue(painted.getBlock().asItem() == plain.getBlock().asItem(), what + " is the item " + painted.getBlock().asItem());
                        if (stage == 0) {
                            var drops = Block.getDrops(painted, level, pos, level.getBlockEntity(pos), player, new ItemStack(Items.DIAMOND_PICKAXE));
                            helper.assertTrue(drops.size() == 1 && ItemStack.matches(drops.get(0), new ItemStack(plain.getBlock())), what + " drops " + drops);
                        }
                    }
                }
            } finally {
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /**
     * Landing circles painted in a square are one, dyed by one dye; a corner between two lines turns to meet them. What is
     * saved comes back, the name of a marking not known too.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void paintedCirclesJoinAndLinesMeet(GameTestHelper helper) {
        BlockPos middle = new BlockPos(1_890_000, 80, 0);
        TestAreas.inLoadedArea(helper, middle, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.getX() + 0.5, middle.getY() + 2.5, middle.getZ() + 0.5);
            try {
                clear(level, middle);
                BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1)).forEach(pos -> level.setBlock(pos, plate("dark_hull_plating"), 3));
                pick(player, "landing_circle");
                for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))) {
                    click(player, pos.immutable(), Direction.UP);
                }
                assertCircle(helper, level, middle, Direction.UP, 3);
                hold(player, new ItemStack(Items.LIME_DYE, 5));
                click(player, middle, Direction.UP);
                helper.assertTrue(player.getMainHandItem().getCount() == 4, "nine parts took " + (5 - player.getMainHandItem().getCount()) + " dyes");
                BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))
                        .forEach(pos -> helper.assertTrue(on(helper, level, pos, Direction.UP).paint().color() == DyeColor.LIME, "one part is not dyed, at " + pos));
                hold(player, AllItems.WRENCH.asStack());
                var before = on(helper, level, middle, Direction.UP);
                click(player, middle, Direction.UP);
                helper.assertTrue(on(helper, level, middle, Direction.UP).equals(before), "a wrench turned one part of a circle alone");
                BlockPos side = middle.offset(1, 0, 0);
                pick(player, "landing_circle");
                sneakClick(player, side, Direction.UP);
                helper.assertTrue(on(helper, level, middle, Direction.UP).paint().ring().wide() == 3, "the rest of a circle changed as one part went");
                click(player, side, Direction.UP);
                assertCircle(helper, level, middle, Direction.UP, 3);

                StenciledPlateBlockEntity part = (StenciledPlateBlockEntity) level.getBlockEntity(side);
                helper.assertTrue(StenciledPlateBlock.paint(level, side, Direction.EAST, Marking.BUILT_IN.get("k"), Direction.WEST), "a second side was not painted");
                CompoundTag saved = part.saveWithFullMetadata(level.registryAccess());
                helper.assertTrue(BlockEntity.loadStatic(side, part.getBlockState(), saved, level.registryAccess()) instanceof StenciledPlateBlockEntity back && back.sides().equals(part.sides()) && back.sides().size() == 2,
                        "saved as " + saved);
                CompoundTag printed = new CompoundTag();
                part.writeSafe(printed, level.registryAccess());
                StenciledPlateBlockEntity print = new StenciledPlateBlockEntity(side, part.getBlockState());
                print.loadWithComponents(printed, level.registryAccess());
                helper.assertTrue(print.sides().equals(part.sides()), "a schematic keeps " + printed);
                CompoundTag letter = saved.getList("sides", Tag.TAG_COMPOUND).getCompound(1);
                letter.putString("marking", "from_a_later_version");
                helper.assertTrue(BlockEntity.loadStatic(side, part.getBlockState(), saved, level.registryAccess()) instanceof StenciledPlateBlockEntity later
                        && later.saveWithFullMetadata(level.registryAccess()).getList("sides", Tag.TAG_COMPOUND).getCompound(1).equals(letter), "a marking of a later version is lost");

                BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1)).forEach(pos -> level.setBlock(pos, plate("pale_hull_plating"), 3));
                player.setYRot(Direction.WEST.toYRot());
                pick(player, "line");
                click(player, middle.west(), Direction.UP);
                player.setYRot(Direction.NORTH.toYRot());
                click(player, middle.north(), Direction.UP);
                pick(player, "line_corner");
                click(player, middle, Direction.UP);
                int arms = Marking.BUILT_IN.get("line_corner").arms(on(helper, level, middle, Direction.UP).lies().turn(), false);
                helper.assertTrue(arms == (Marking.NORTH | Marking.WEST), "the corner between a line to the west and one to the north runs out by " + arms);
            } finally {
                clear(level, middle);
            }
            helper.succeed();
        });
    }

    /**
     * Whichever way a contraption stops, turned, tipped over or mirrored, every painted side is where the turn takes it and lies there as it did; so does a
     * Marking's sheet. A plate already turned takes new paint where it is aimed at.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBearingTurnsWhatIsPainted(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_891_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos bearing = pos.below();
            for (Direction.Axis about : Direction.Axis.values()) {
                for (int way = 0; way < 6; way++) {
                    Rotation turn = Rotation.values()[1 + way % 3];
                    Mirror mirror = way < 3 ? Mirror.NONE : Mirror.LEFT_RIGHT;
                    String what = "mirrored " + mirror + ", turned " + turn + " about " + about;
                    level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(bearing, AllBlocks.MECHANICAL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
                    // Turned by a print before it was painted, so what is kept on the plate is not what the world shows.
                    level.setBlock(pos, ModBlocks.HULL.get("hull_plating").stenciled().get().defaultBlockState().rotate(Rotation.CLOCKWISE_90).mirror(Mirror.FRONT_BACK), 3);
                    Map<Direction, StenciledPlateBlockEntity.Side> was = new EnumMap<>(Direction.class);
                    for (Direction face : Direction.values()) {
                        StenciledPlateBlock.paint(level, pos, face, Marking.BUILT_IN.get(String.valueOf((char) ('a' + face.ordinal()))), face.ordinal() % 2 == 0 ? Direction.NORTH : Direction.EAST);
                        was.put(face, on(helper, level, pos, face));
                        helper.assertTrue(!was.get(face).lies().flipped() && was.get(face).lies().facing() == face && was.get(face).lies().side(0) == (face == Direction.UP ? Direction.EAST : face == Direction.DOWN ? Direction.SOUTH : Direction.UP),
                                what + ": painted on a turned plate it lies as " + was.get(face));
                    }
                    BearingContraption contraption = new BearingContraption(false, Direction.UP);
                    try {
                        helper.assertTrue(contraption.assemble(level, bearing), "the bearing took nothing up");
                    } catch (AssemblyException e) {
                        helper.fail("the bearing could not take it up: " + e.getMessage());
                    }
                    contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
                    contraption.getStorage().initialize();
                    StructureTransform transform = new StructureTransform(contraption.anchor, about, turn, mirror);
                    contraption.addBlocksToWorld(level, transform);
                    was.forEach((face, side) -> {
                        var now = on(helper, level, pos, moved(transform, face));
                        helper.assertTrue(now.paint().equals(side.paint()) && now.lies().side(0) == moved(transform, side.lies().side(0)) && now.lies().right() == moved(transform, side.lies().right()),
                                what + ": the " + face + " side " + side + " went to " + now);
                    });
                    BlockState sheet = ModBlocks.MARKING.get().defaultBlockState().setValue(MarkingBlock.FACING, Direction.EAST).setValue(MarkingBlock.TURN, 1);
                    BlockState laid = transform.apply(sheet);
                    helper.assertTrue(laid.getValue(MarkingBlock.FACING) == moved(transform, Direction.EAST) && MarkingBlock.side(laid, 0) == moved(transform, MarkingBlock.side(sheet, 0))
                            && MarkingBlock.right(laid) == moved(transform, MarkingBlock.right(sheet)), what + ": a sheet " + sheet + " lies as " + laid);
                }
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    private static Direction moved(StructureTransform transform, Direction way) {
        Vec3 to = transform.applyWithoutOffsetUncentered(Vec3.atLowerCornerOf(way.getNormal()));
        return Direction.getNearest(to.x, to.y, to.z);
    }

    private static void clear(ServerLevel level, BlockPos middle) {
        BlockPos.betweenClosed(middle.offset(-2, 0, -2), middle.offset(2, 2, 2)).forEach(pos -> level.removeBlock(pos, false));
    }

    /** Fails unless the {@code facing} sides round {@code middle}'s are one circle {@code wide} across, each where it says its part of it is. */
    static void assertCircle(GameTestHelper helper, ServerLevel level, BlockPos middle, Direction facing, int wide) {
        var centre = on(helper, level, middle, facing);
        MarkRing own = centre.paint().ring();
        for (int down = 0; down < wide; down++) {
            for (int across = 0; across < wide; across++) {
                var part = on(helper, level, middle.relative(centre.lies().right(), across - own.across()).relative(centre.lies().side(2), down - own.down()), facing);
                helper.assertTrue(part.lies().equals(centre.lies()) && part.paint().marking().equals(Marking.BUILT_IN.get("landing_circle")) && part.paint().ring().equals(new MarkRing(wide, across, down)),
                        "at " + across + ", " + down + " of the circle is " + part);
            }
        }
    }
}
