package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllItems;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.hull.MarkingGroup;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.MarkRing;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingBlock;
import com.voidreclaimer.hull.MarkingBlockEntity;
import com.voidreclaimer.hull.MarkingItem;
import com.voidreclaimer.hull.NextMarking;
import com.voidreclaimer.network.MarkingPayload;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Markings (the owner's answers n1225d-marks): what a click paints where, what a dye, a wrench and another marking do to it, and what is kept. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MarkingGameTests {
    private MarkingGameTests() {}

    /** A click with what is in the main hand on the middle of {@code face} of the block at {@code on}: with a Marking it paints what its outline shows, and nothing where that shows none. */
    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos on, Direction face) {
        Vec3 at = Vec3.atCenterOf(on).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5));
        ServerLevel level = player.serverLevel();
        BlockHitResult hit = new BlockHitResult(at, face, on, false);
        boolean paints = player.getMainHandItem().getItem() instanceof MarkingItem;
        NextMarking shown = NextMarking.of(player, InteractionHand.MAIN_HAND, hit);
        boolean done = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit).consumesAction();
        helper.assertTrue(paints ? done == (shown != null) : shown == null, "the outline shows " + shown + " and the click " + (done ? "paints" : "does nothing"));
        if (shown != null) {
            MarkingBlockEntity put = at(helper, level, shown.pos());
            NextMarking is = new NextMarking(shown.pos(), put.getBlockState(), put.marking(), put.color(), put.ring());
            helper.assertTrue(is.equals(shown), "the outline shows " + shown + " and the click paints " + is);
        }
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    /** Holds markings, {@code name} picked on the wheel. */
    private static void pick(ServerPlayer player, String name, int count) {
        hold(player, new ItemStack(ModBlocks.MARKING.get(), count));
        MarkingPayload.take(player, new MarkingPayload(net.minecraft.resources.ResourceLocation.parse(name.indexOf(':') < 0 ? "void_reclaimer:" + name : name)));
    }

    private static MarkingBlockEntity at(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        helper.assertTrue(level.getBlockEntity(pos) instanceof MarkingBlockEntity, "no marking at " + pos + ": " + level.getBlockState(pos));
        return (MarkingBlockEntity) level.getBlockEntity(pos);
    }

    /**
     * On each side of a block one marking goes on for one item, as the one picked, in the way of nothing; one dye colours it, another marking paints
     * over it for nothing in the colour it had, a wrench turns it and a sneaking one gives it back. It stays when its block goes, and goes on no
     * side that is not flat.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMarkingGoesOnEverySideAndComesBack(GameTestHelper helper) {
        BlockPos hull = new BlockPos(1_627_000, 80, 0);
        TestAreas.inLoadedArea(helper, hull, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, hull.getX() + 0.5, hull.getY() + 0.5, hull.getZ() - 2.5);
            Block marking = ModBlocks.MARKING.get();
            try {
                for (Direction face : Direction.values()) {
                    BlockPos pos = hull.relative(face);
                    level.setBlock(hull, Blocks.STONE.defaultBlockState(), 3);
                    level.removeBlock(pos, false);
                    pick(player, "a", 5);
                    click(helper, player, hull, face);
                    MarkingBlockEntity there = at(helper, level, pos);
                    BlockState put = level.getBlockState(pos);
                    helper.assertTrue(put.getValue(MarkingBlock.FACING) == face && there.marking().equals(Marking.BUILT_IN.get("a")) && there.color() == DyeColor.WHITE
                            && player.getMainHandItem().getCount() == 4, "on the " + face + " side: " + put + ", " + there.savedName() + ", " + player.getMainHandItem());
                    helper.assertTrue(face.getAxis().isVertical() || MarkingBlock.side(put, 0) == Direction.UP, "a letter on the " + face + " side has its top " + MarkingBlock.side(put, 0));
                    helper.assertTrue(put.getCollisionShape(level, pos).isEmpty(), "a marking is in the way");
                    hold(player, new ItemStack(Items.RED_DYE, 5));
                    click(helper, player, pos, face);
                    click(helper, player, pos, face);
                    helper.assertTrue(there.color() == DyeColor.RED && player.getMainHandItem().getCount() == 4, "two clicks of red dye: " + there.color() + ", " + player.getMainHandItem());
                    pick(player, "caution", 4);
                    click(helper, player, pos, face);
                    helper.assertTrue(there.marking().equals(Marking.BUILT_IN.get("caution")) && player.getMainHandItem().getCount() == 4 && level.isEmptyBlock(pos.relative(face)),
                            "painted over: " + there.savedName() + ", " + player.getMainHandItem());
                    hold(player, new ItemStack(Items.BLUE_DYE, 5));
                    click(helper, player, pos, face);
                    helper.assertTrue(player.getMainHandItem().getCount() == 5, "a warning sign took a dye");
                    hold(player, AllItems.WRENCH.asStack());
                    BlockState before = level.getBlockState(pos);
                    click(helper, player, pos, face);
                    helper.assertTrue(MarkingBlock.side(level.getBlockState(pos), 0) == MarkingBlock.side(before, 1), "a wrench turned " + before + " to " + level.getBlockState(pos));
                    BlockState turned = level.getBlockState(pos);
                    pick(player, "caution", 4);
                    click(helper, player, pos, face);
                    helper.assertTrue(level.getBlockState(pos) == turned && player.getMainHandItem().getCount() == 4 && level.isEmptyBlock(pos.relative(face)),
                            "a click with the marking it shows turned " + turned + " to " + level.getBlockState(pos));
                    player.getInventory().clearContent();
                    hold(player, AllItems.WRENCH.asStack());
                    level.removeBlock(hull, false);
                    helper.assertTrue(level.getBlockState(pos).is(marking), "it fell off as its block went");
                    player.setShiftKeyDown(true);
                    click(helper, player, pos, face);
                    player.setShiftKeyDown(false);
                    helper.assertTrue(level.isEmptyBlock(pos) && player.getInventory().countItem(marking.asItem()) == 1, "a sneaking wrench left " + level.getBlockState(pos));
                }
                level.setBlock(hull, Blocks.OAK_FENCE.defaultBlockState(), 3);
                pick(player, "line", 1);
                click(helper, player, hull, Direction.UP);
                helper.assertTrue(level.isEmptyBlock(hull.above()) && player.getMainHandItem().getCount() == 1, "it went on a fence");
                player.getInventory().clearContent();
                MarkingPayload.take(player, new MarkingPayload(com.voidreclaimer.VoidReclaimer.id("no_such_marking")));
                var drops = Block.getDrops(marking.defaultBlockState(), level, hull, null);
                helper.assertTrue(drops.size() == 1 && drops.get(0).is(marking.asItem()) && drops.get(0).getCount() == 1, "it drops " + drops);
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
     * Nine landing circles laid on a floor are one, dyed by one dye; one taken off and put back is part of it again. A corner beside two lines turns
     * to meet them. A mirror turns a circle's parts round to match, and what is saved comes back, the name of a marking not known too.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void landingCirclesJoinAndLinesMeet(GameTestHelper helper) {
        BlockPos middle = new BlockPos(1_634_000, 80, 0);
        TestAreas.inLoadedArea(helper, middle, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.getX() + 0.5, middle.getY() + 2.5, middle.getZ() + 0.5);
            try {
                clear(level, middle);
                BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1)).forEach(pos -> level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3));
                pick(player, "landing_circle", 10);
                for (BlockPos on : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))) {
                    click(helper, player, on.immutable(), Direction.UP);
                }
                assertCircle(helper, level, middle.above(), 3);
                hold(player, new ItemStack(Items.LIME_DYE, 5));
                click(helper, player, middle.above(), Direction.UP);
                helper.assertTrue(player.getMainHandItem().getCount() == 4, "nine parts took " + (5 - player.getMainHandItem().getCount()) + " dyes");
                BlockPos.betweenClosed(middle.offset(-1, 1, -1), middle.offset(1, 1, 1))
                        .forEach(pos -> helper.assertTrue(at(helper, level, pos).color() == DyeColor.LIME, "one part is not dyed, at " + pos));
                BlockPos side = middle.offset(1, 1, 0);
                level.removeBlock(side, false);
                helper.assertTrue(at(helper, level, middle.above()).ring().wide() == 3, "the rest of a circle changed as one part went");
                pick(player, "landing_circle", 1);
                click(helper, player, side.below(), Direction.UP);
                assertCircle(helper, level, middle.above(), 3);

                BlockState state = level.getBlockState(middle.above());
                for (Mirror mirror : new Mirror[] {Mirror.LEFT_RIGHT, Mirror.FRONT_BACK}) {
                    BlockState mirrored = state.mirror(mirror);
                    helper.assertTrue(MarkingBlock.right(mirrored) == mirror.mirror(MarkingBlock.right(state)) && MarkingBlock.side(mirrored, 2) == mirror.mirror(MarkingBlock.side(state, 2)),
                            "mirrored " + mirror + ": " + state + " to " + mirrored);
                }
                for (Direction face : Direction.values()) {
                    BlockState on = state.setValue(MarkingBlock.FACING, face);
                    BlockState turned = on.rotate(Rotation.CLOCKWISE_90);
                    helper.assertTrue(turned.getValue(MarkingBlock.FACING) == Rotation.CLOCKWISE_90.rotate(face) && MarkingBlock.side(turned, 0) == Rotation.CLOCKWISE_90.rotate(MarkingBlock.side(on, 0))
                            && MarkingBlock.right(turned) == Rotation.CLOCKWISE_90.rotate(MarkingBlock.right(on)), "turned with a ship: " + on + " to " + turned);
                }

                MarkingBlockEntity part = at(helper, level, side);
                CompoundTag saved = part.saveWithFullMetadata(level.registryAccess());
                helper.assertTrue(BlockEntity.loadStatic(side, part.getBlockState(), saved, level.registryAccess()) instanceof MarkingBlockEntity back && back.ring().equals(part.ring())
                        && back.marking().equals(part.marking()) && back.color() == part.color(), "saved as " + saved);
                saved.putString("marking", "from_a_later_version");
                helper.assertTrue(BlockEntity.loadStatic(side, part.getBlockState(), saved, level.registryAccess()) instanceof MarkingBlockEntity later
                        && later.saveWithFullMetadata(level.registryAccess()).getString("marking").equals("from_a_later_version"), "a marking of a later version is lost");

                BlockPos.betweenClosed(middle.offset(-1, 1, -1), middle.offset(1, 1, 1)).forEach(pos -> level.removeBlock(pos, false));
                player.setYRot(Direction.WEST.toYRot());
                pick(player, "line", 3);
                click(helper, player, middle.west(), Direction.UP);
                player.setYRot(Direction.NORTH.toYRot());
                click(helper, player, middle.north(), Direction.UP);
                pick(player, "line_corner", 1);
                click(helper, player, middle, Direction.UP);
                BlockState corner = level.getBlockState(middle.above());
                int arms = Marking.BUILT_IN.get("line_corner").arms(corner.getValue(MarkingBlock.TURN), false);
                helper.assertTrue(arms == (Marking.NORTH | Marking.WEST), "the corner between a line to the west and one to the north runs out by " + arms);
            } finally {
                clear(level, middle);
            }
            helper.succeed();
        });
    }

    /**
     * A datapack's marking (the test pack's {@code pack_line}) is on the wheel's list, goes on by a click in its own colour, joins our lines and is saved by
     * its whole id; one whose pack has gone keeps that id.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDatapacksMarkingGoesOnAndOneThatIsGoneIsKept(GameTestHelper helper) {
        BlockPos middle = new BlockPos(1_732_000, 80, 0);
        TestAreas.inLoadedArea(helper, middle, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.getX() + 0.5, middle.getY() + 2.5, middle.getZ() + 0.5);
            try {
                String id = "void_reclaimer_test:pack_line";
                List<String> lines = Marking.in(level.registryAccess(), MarkingGroup.LINES).stream().map(Marking::name).toList();
                helper.assertTrue(lines.size() == 10 && lines.getFirst().equals("line") && lines.getLast().equals(id), "the wheel's lines are " + lines);
                helper.assertTrue(Marking.names(level.registryAccess()).containsAll(Marking.BUILT_IN.keySet()), "ours are not all there: " + Marking.names(level.registryAccess()));

                level.setBlockAndUpdate(middle, Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(middle.east(), Blocks.STONE.defaultBlockState());
                player.setYRot(Direction.EAST.toYRot());
                pick(player, id, 1);
                click(helper, player, middle, Direction.UP);
                MarkingBlockEntity put = at(helper, level, middle.above());
                helper.assertTrue(put.savedName().equals(id) && put.color() == DyeColor.LIME && put.marking().title().getString().equals("Pack Line"),
                        "put down as " + put.savedName() + ", " + put.color() + ", " + put.marking().title().getString());

                CompoundTag saved = put.saveWithFullMetadata(level.registryAccess());
                helper.assertTrue(saved.getString("marking").equals(id) && BlockEntity.loadStatic(put.getBlockPos(), put.getBlockState(), saved, level.registryAccess())
                        instanceof MarkingBlockEntity back && back.marking().equals(put.marking()) && back.color() == DyeColor.LIME, "saved as " + saved);
                saved.putString("marking", "gone_pack:star");
                saved.putInt("ring_wide", 5);
                saved.putInt("ring_across", 3);
                saved.putInt("ring_down", 1);
                helper.assertTrue(BlockEntity.loadStatic(put.getBlockPos(), put.getBlockState(), saved, level.registryAccess()) instanceof MarkingBlockEntity gone
                        && gone.marking().equals(Marking.plainLine(level.registryAccess()))
                        && gone.ring().equals(MarkRing.ALONE) && gone.saveWithFullMetadata(level.registryAccess()).equals(saved), "a gone pack's marking, or its place in a circle, is lost");

                // Looking north, a line of ours still turns to go on from the pack's, being of its family.
                player.setYRot(Direction.NORTH.toYRot());
                pick(player, "line", 1);
                click(helper, player, middle.east(), Direction.UP);
                BlockState ours = level.getBlockState(middle.east().above());
                int arms = Marking.LINE.arms(ours.getValue(MarkingBlock.TURN), false);
                helper.assertTrue(arms == (Marking.EAST | Marking.WEST), "beside the pack's line ours runs out by " + arms);
            } finally {
                clear(level, middle);
            }
            helper.succeed();
        });
    }

    private static void clear(ServerLevel level, BlockPos middle) {
        BlockPos.betweenClosed(middle.offset(-2, 0, -2), middle.offset(2, 2, 2)).forEach(pos -> level.removeBlock(pos, false));
    }

    /** Fails unless the markings round {@code middle} are one circle {@code wide} across, each where its state says its part of it is. */
    static void assertCircle(GameTestHelper helper, ServerLevel level, BlockPos middle, int wide) {
        MarkingBlockEntity centre = at(helper, level, middle);
        BlockState state = centre.getBlockState();
        MarkRing own = centre.ring();
        for (int down = 0; down < wide; down++) {
            for (int across = 0; across < wide; across++) {
                BlockPos pos = middle.relative(MarkingBlock.right(state), across - own.across()).relative(MarkingBlock.side(state, 2), down - own.down());
                MarkingBlockEntity part = at(helper, level, pos);
                helper.assertTrue(part.getBlockState() == state && part.marking().equals(Marking.BUILT_IN.get("landing_circle")) && part.ring().equals(new MarkRing(wide, across, down)),
                        "at " + across + ", " + down + " of the circle is " + part.savedName() + " " + part.ring() + ", " + part.getBlockState());
            }
        }
    }
}
