package com.voidreclaimer.gametest.ships;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.AirlockRoom;
import com.voidreclaimer.hull.Dome;
import com.voidreclaimer.hull.DomeBlock;
import com.voidreclaimer.hull.DomeBlockEntity;
import com.voidreclaimer.hull.DomeBuilderItem;
import com.voidreclaimer.hull.DomePiece;
import com.voidreclaimer.hull.DomeShape;
import com.voidreclaimer.hull.GlassTint;
import com.voidreclaimer.hull.PlateFamily;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.Reshape;
import com.voidreclaimer.hull.ShapedBlock;
import com.voidreclaimer.hull.ShapedWindowBlock;
import com.voidreclaimer.network.DomeWidthPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.stream.StreamSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Windows (windows-domes, 2026-12-25): their tint, the rooms they close, and the domes of the Dome Builder. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class WindowGameTests {
    private static InteractionResult click(ServerPlayer player, BlockPos pos, Direction face) {
        return player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(
                Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState with) {
        BlockPos.betweenClosed(from, to).forEach(pos -> level.setBlock(pos, with, Block.UPDATE_ALL));
    }

    private static void clear(ServerLevel level, BlockPos pos, int reach) {
        BlockPos.betweenClosed(pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach)).forEach(each -> level.removeBlock(each, false));
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    /** Any window takes a dye's colour for one dye, keeps it in another shape, and drops the clear one it was made of. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDyeTintsAWindowWhichKeepsItInAnotherShape(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_873_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            try {
                for (Block window : List.of(ModBlocks.VIEWPORT.get(), ModBlocks.VIEWPORT_SHAPED.get(), ModBlocks.VIEWPORT_PANE.get())) {
                    level.setBlock(pos, window.defaultBlockState(), Block.UPDATE_ALL);
                    helper.assertTrue(level.getBlockState(pos).getValue(GlassTint.TINT) == GlassTint.CLEAR, window + " is not clear at first");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE, 3));
                    helper.assertTrue(click(player, pos, Direction.NORTH).consumesAction() && level.getBlockState(pos).getValue(GlassTint.TINT) == GlassTint.RED
                            && count(player, Items.RED_DYE) == 2, "a red dye made it " + level.getBlockState(pos) + " and left " + count(player, Items.RED_DYE));
                    click(player, pos, Direction.NORTH);
                    helper.assertTrue(count(player, Items.RED_DYE) == 2, "the colour it has took a dye again");
                    List<ItemStack> drops = Block.getDrops(level.getBlockState(pos), level, pos, null);
                    helper.assertTrue(drops.size() == 1 && drops.get(0).getCount() == 1, window + " dyed drops " + drops);
                }
                level.setBlock(pos, ModBlocks.VIEWPORT.get().defaultBlockState().setValue(GlassTint.TINT, GlassTint.LIME), Block.UPDATE_ALL);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.VIEWPORT.get()));
                BlockHitResult aim = new BlockHitResult(Vec3.atCenterOf(pos).relative(Direction.NORTH, 0.5), Direction.NORTH, pos, false);
                for (PlateShape shape : PlateShape.GLAZED) {
                    helper.assertTrue(Reshape.at(player, aim, shape), "a Viewport would not go as " + shape);
                    BlockState now = level.getBlockState(pos);
                    helper.assertTrue(now.is(ModBlocks.VIEWPORT_SHAPED.get()) && now.getValue(ShapedWindowBlock.SHAPE) == shape && now.getValue(GlassTint.TINT) == GlassTint.LIME,
                            "as " + shape + " it is " + now);
                }
                helper.assertTrue(PlateFamily.VIEWPORT.shapes().containsAll(PlateShape.GLAZED), "the wheel has not every shape for glass");
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /** A room is closed by a wide window, by a canopy of slopes and by a dome, and open once one block of any is gone. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void windowsCanopiesAndDomesCloseARoom(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_894_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockState plate = ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.STANDARD.name()).block().get().defaultBlockState();
            BlockState glass = ModBlocks.VIEWPORT.get().defaultBlockState();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 12.5, pos.getZ() + 0.5);
            try {
                clear(level, pos, 7);
                // A room 5 x 3 x 3 with a whole wall of glass.
                fill(level, pos.offset(-3, -2, -2), pos.offset(3, 2, 2), plate);
                fill(level, pos.offset(-2, -1, -1), pos.offset(2, 1, 1), Blocks.AIR.defaultBlockState());
                fill(level, pos.offset(-2, -1, -2), pos.offset(2, 1, -2), glass);
                closes(helper, level, pos, pos.offset(1, 0, -2), "a wide window");
                fill(level, pos.offset(-2, -1, -2), pos.offset(2, 1, -2), ModBlocks.VIEWPORT_PANE.get().defaultBlockState());
                for (BlockPos each : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, -2))) {
                    level.setBlock(each, Block.updateFromNeighbourShapes(level.getBlockState(each), level, each), Block.UPDATE_ALL);
                }
                closes(helper, level, pos, pos.offset(1, 0, -2), "a wide window of panes");

                // A canopy: a slope either side, over a room one high and five long, closed at its ends.
                clear(level, pos, 7);
                fill(level, pos.offset(-3, -1, -2), pos.offset(3, -1, 1), plate);
                BlockState slope = ModBlocks.VIEWPORT_SHAPED.get().defaultBlockState().setValue(ShapedWindowBlock.SHAPE, PlateShape.SLOPE);
                fill(level, pos.offset(-3, 0, -1), pos.offset(3, 0, -1), slope.setValue(ShapedBlock.FACING, Direction.NORTH));
                fill(level, pos.offset(-3, 0, 1), pos.offset(3, 0, 1), slope.setValue(ShapedBlock.FACING, Direction.SOUTH));
                fill(level, pos.offset(-3, 1, 0), pos.offset(3, 1, 0), glass);
                level.setBlock(pos.offset(-3, 0, 0), glass, Block.UPDATE_ALL);
                level.setBlock(pos.offset(3, 0, 0), glass, Block.UPDATE_ALL);
                closes(helper, level, pos, pos.offset(1, 0, 1), "a canopy");

                // A dome on a deck.
                for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
                    clear(level, pos, 9);
                    fill(level, pos.offset(-8, -1, -8), pos.offset(8, -1, 8), plate);
                    dome(helper, player, pos.below(), Direction.UP, width);
                    closes(helper, level, pos, pos.above(width / 2), "a dome " + width + " wide");
                }
            } finally {
                TestPlayers.remove(player);
                clear(level, pos, 9);
            }
            helper.succeed();
        });
    }

    private static void closes(GameTestHelper helper, ServerLevel level, BlockPos inside, BlockPos one, String what) {
        helper.assertTrue(AirlockRoom.around(level, inside).closed(), what + " leaves the room open");
        BlockState was = level.getBlockState(one);
        helper.assertTrue(!was.isAir(), what + " has nothing at " + one);
        level.removeBlock(one, false);
        helper.assertTrue(!AirlockRoom.around(level, inside).closed(), what + " with a block out still closes the room");
    }

    /** Puts a dome up with a few Viewports more than it takes, which it must leave, and then takes those away. */
    private static void dome(GameTestHelper helper, ServerPlayer player, BlockPos on, Direction face, int width) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DOME_BUILDER.get()));
        DomeWidthPayload.take(player, new DomeWidthPayload(width));
        int need = DomeShape.of(width).glass();
        int spare = 20;
        give(player, need + spare);
        click(player, on, face);
        helper.assertTrue(count(player, ModItems.VIEWPORT.get()) == spare, "a dome " + width + " wide of " + need + " Viewports left " + count(player, ModItems.VIEWPORT.get()) + " of " + (need + spare));
        player.getInventory().clearOrCountMatchingItems(stack -> stack.is(ModItems.VIEWPORT.get()), -1, player.inventoryMenu.getCraftSlots());
    }

    private static void give(ServerPlayer player, int glass) {
        for (int left = glass; left > 0; left -= 64) {
            player.getInventory().add(new ItemStack(ModItems.VIEWPORT.get(), Math.min(64, left)));
        }
    }

    private static List<BlockPos> glassRound(ServerLevel level, BlockPos pos, int reach) {
        return StreamSupport.stream(BlockPos.betweenClosed(pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach)).spliterator(), false)
                .filter(each -> level.getBlockState(each).is(ModBlocks.DOME_GLASS.get())).map(BlockPos::immutable).toList();
    }

    /** A dome stands whole for just its glass, on any side of a block, or not at all and for nothing; a hole in one is filled for what is missing. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDomeGoesUpWholeOrNotAtAll(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_896_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 12.5, pos.getZ() + 0.5);
            Item glass = ModItems.VIEWPORT.get();
            int need = DomeShape.of(5).glass();
            int blocks = DomeShape.of(5).cells().size();
            try {
                for (Direction face : Direction.values()) {
                    clear(level, pos, 5);
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    dome(helper, player, pos, face, 5);
                    List<BlockPos> stands = glassRound(level, pos, 5);
                    helper.assertTrue(stands.size() == blocks && level.getBlockState(pos).is(Blocks.STONE), "on the " + face + " side stand " + stands.size() + " of " + blocks);
                    for (BlockPos each : stands) {
                        DomePiece piece = DomeBlock.at(level, each);
                        helper.assertTrue(piece != null && piece.width() == 5 && piece.up() == face && piece.origin(each).equals(pos.relative(face)), "on the " + face + " side " + each + " is " + piece);
                        VoxelShape stops = level.getBlockState(each).getCollisionShape(level, each);
                        helper.assertTrue(!stops.isEmpty() && !Shapes.joinIsNotEmpty(stops, level.getBlockState(each).getCollisionShape(level, BlockPos.ZERO), BooleanOp.ONLY_FIRST),
                                each + " stops a body where it stops no ship: " + stops);
                    }
                    helper.assertTrue(stands.stream().anyMatch(each -> Shapes.joinIsNotEmpty(level.getBlockState(each).getCollisionShape(level, BlockPos.ZERO),
                            level.getBlockState(each).getCollisionShape(level, each), BooleanOp.ONLY_FIRST)), "a body comes no closer than a ship");
                    int back = stands.stream().flatMap(each -> Block.getDrops(level.getBlockState(each), level, each, level.getBlockEntity(each)).stream()).mapToInt(ItemStack::getCount).sum();
                    helper.assertTrue(back == need, "a dome of " + need + " Viewports gives back " + back);
                }
                // Mended: one Viewport out, one back in, and nothing for a whole one.
                List<BlockPos> dear = glassRound(level, pos, 5).stream().filter(each -> DomeBlock.at(level, each).cell().glass() == 1).toList();
                BlockPos hole = dear.get(7);
                DomePiece was = DomeBlock.at(level, hole);
                List<ItemStack> drops = Block.getDrops(level.getBlockState(hole), level, hole, level.getBlockEntity(hole));
                helper.assertTrue(drops.size() == 1 && drops.get(0).is(glass) && drops.get(0).getCount() == 1, "one drops " + drops);
                level.removeBlock(hole, false);
                helper.assertTrue(glassRound(level, pos, 5).size() == blocks - 1, "one gone took others with it");
                give(player, 3);
                BlockPos beside = dear.get(0);
                click(player, beside, Direction.UP);
                click(player, beside, Direction.UP);
                helper.assertTrue(was.equals(DomeBlock.at(level, hole)) && count(player, glass) == 2, "mended it has " + DomeBlock.at(level, hole) + ", not " + was + ", and left " + count(player, glass));

                // One dye for all of it, kept by a saved and loaded block, and by one put in later.
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CYAN_DYE, 2));
                click(player, beside, Direction.UP);
                helper.assertTrue(count(player, Items.CYAN_DYE) == 1 && glassRound(level, pos, 5).stream().allMatch(each -> tint(level, each) == GlassTint.CYAN), "a dye did not tint it all");
                level.removeBlock(hole, false);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DOME_BUILDER.get()));
                click(player, beside, Direction.UP);
                helper.assertTrue(tint(level, hole) == GlassTint.CYAN, "the block put in is " + tint(level, hole));
                level.removeBlock(hole, false);
                click(player, pos, DomeBlock.at(level, beside).up());
                helper.assertTrue(tint(level, hole) == GlassTint.CYAN, "put in by a click on the floor it is " + tint(level, hole));
                DomeBlockEntity read = new DomeBlockEntity(hole, level.getBlockState(hole));
                read.loadWithComponents(level.getBlockEntity(hole).saveWithoutMetadata(level.registryAccess()), level.registryAccess());
                helper.assertTrue(was.equals(read.standing()) && read.tint() == GlassTint.CYAN, "read again it is " + read.standing() + ", " + read.tint());

                // Another block in one of its places: the other holes are filled round it, and with none it is what is in the way.
                BlockPos other = dear.get(3);
                level.setBlock(hole, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                level.removeBlock(other, false);
                give(player, 2);
                int had = count(player, glass);
                click(player, beside, Direction.UP);
                click(player, beside, Direction.UP);
                helper.assertTrue(DomeBlock.at(level, other) != null && level.getBlockState(hole).is(Blocks.STONE) && count(player, glass) == had - 1,
                        "round a stone it mended " + level.getBlockState(other) + ", the stone is " + level.getBlockState(hole) + ", and " + (had - count(player, glass)) + " Viewports went");

                // One short, something in the way, and a mod that says no: nothing goes up and nothing is paid.
                clear(level, pos, 5);
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DOME_BUILDER.get()));
                give(player, need - 1);
                click(player, pos, Direction.UP);
                helper.assertTrue(glassRound(level, pos, 5).isEmpty() && count(player, glass) == need - 1, "one Viewport short it still built");
                give(player, 1);
                BlockPos way = pos.above().offset(DomeShape.of(5).cells().keySet().iterator().next());
                level.setBlock(way, Blocks.TORCH.defaultBlockState(), Block.UPDATE_CLIENTS);
                click(player, pos, Direction.UP);
                helper.assertTrue(glassRound(level, pos, 5).isEmpty() && count(player, glass) == need && level.getBlockState(way).is(Blocks.TORCH), "with a torch in the way it still built");
                level.removeBlock(way, false);
                TestEventListeners.REFUSED_PLACES.add(way);
                try {
                    click(player, pos, Direction.UP);
                } finally {
                    TestEventListeners.REFUSED_PLACES.remove(way);
                }
                helper.assertTrue(glassRound(level, pos, 5).isEmpty() && count(player, glass) == need, "refused, it left " + glassRound(level, pos, 5).size() + " blocks and " + count(player, glass) + " Viewports");
                // Somebody in the glass: the click is refused, and what is drawn before it says so too.
                Dome over = Dome.at(level, new BlockHitResult(Vec3.atCenterOf(pos).relative(Direction.UP, 0.5), Direction.UP, pos, false), 5);
                helper.assertTrue(DomeBuilderItem.refusal(player, over) == null, "with nothing against it: " + DomeBuilderItem.refusal(player, over));
                Vec3 stood = player.position();
                player.setPos(Vec3.atBottomCenterOf(way));
                helper.assertTrue(DomeBuilderItem.refusal(player, over) != null, "with the player in the glass nothing is said against it");
                click(player, pos, Direction.UP);
                helper.assertTrue(glassRound(level, pos, 5).isEmpty() && count(player, glass) == need, "it built through the player");
                player.setPos(stood);
                click(player, pos, Direction.UP);
                helper.assertTrue(glassRound(level, pos, 5).size() == blocks && count(player, glass) == 0, "with nothing against it, it did not build");
            } finally {
                TestPlayers.remove(player);
                clear(level, pos, 5);
            }
            helper.succeed();
        });
    }

    private static GlassTint tint(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof DomeBlockEntity dome ? dome.tint() : null;
    }

    /** A dome turned or tipped over, block by block as Create does it, is a whole dome still: each block is the one that belongs where it now stands. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDomeTurnedOverIsStillWhole(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_898_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            try {
                for (Direction.Axis about : Direction.Axis.values()) {
                    for (int way = 0; way < 4; way++) {
                        Rotation turn = way % 2 == 0 ? Rotation.CLOCKWISE_90 : Rotation.CLOCKWISE_180;
                        Mirror mirror = way < 2 ? Mirror.NONE : Mirror.LEFT_RIGHT;
                        StructureTransform transform = new StructureTransform(BlockPos.ZERO, about, turn, mirror);
                        for (Direction up : new Direction[] {Direction.UP, Direction.EAST}) {
                            // Every other pass a dome that was turned before, so its state holds a turn already.
                            Direction faced = way == 1 || way == 3 ? Direction.EAST : Direction.NORTH;
                            for (net.minecraft.core.Vec3i cell : DomeShape.of(3).cells().keySet()) {
                                DomePiece piece = new DomePiece(3, Direction.UP, cell);
                                if (up == Direction.EAST) {
                                    piece = new DomePiece(3, up, new BlockPos(cell.getY(), -cell.getX(), cell.getZ()));
                                }
                                BlockState state = ModBlocks.DOME_GLASS.get().defaultBlockState().setValue(DomeBlock.FACING, faced);
                                level.setBlock(pos, transform.apply(state), Block.UPDATE_ALL);
                                var data = new net.minecraft.nbt.CompoundTag();
                                data.put("dome", DomePiece.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, piece).getOrThrow());
                                DomeBlockEntity dome = (DomeBlockEntity) level.getBlockEntity(pos);
                                dome.loadWithComponents(data, level.registryAccess());
                                dome.transform(dome, transform);
                                DomePiece stood = piece.turned(faced);
                                Vec3 upNow = transform.applyWithoutOffsetUncentered(Vec3.atLowerCornerOf(stood.up().getNormal()));
                                Vec3 at = transform.applyWithoutOffsetUncentered(Vec3.atLowerCornerOf(stood.at()));
                                DomePiece now = DomeBlock.at(level, pos);
                                helper.assertTrue(now != null && now.width() == 3 && Vec3.atLowerCornerOf(now.at()).distanceTo(at) < 1e-6 && Vec3.atLowerCornerOf(now.up().getNormal()).distanceTo(upNow) < 1e-6,
                                        piece + " mirrored " + mirror + " and turned " + turn + " about " + about + " is " + now + ", not at " + at + " and up " + upNow);
                            }
                        }
                    }
                }
            } finally {
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /** Create's preview of a schematic, turned before and then mirrored: every block of the dome is drawn where the mirrored dome has it, as it is printed. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMirroredPlanShowsADomeAsItIsPrinted(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_898_000, 120, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var cut = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
            for (Direction faced : new Direction[] {Direction.NORTH, Direction.EAST}) {
                for (net.minecraft.core.Vec3i cell : DomeShape.of(3).cells().keySet()) {
                    DomePiece piece = new DomePiece(3, Direction.UP, cell);
                    level.setBlock(pos, ModBlocks.DOME_GLASS.get().defaultBlockState().setValue(DomeBlock.FACING, faced), Block.UPDATE_ALL);
                    var data = new net.minecraft.nbt.CompoundTag();
                    data.put("dome", DomePiece.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, piece).getOrThrow());
                    level.getBlockEntity(pos).loadWithComponents(data, level.registryAccess());
                    cut.fillFromWorld(level, pos, new net.minecraft.core.Vec3i(1, 1, 1), false, net.minecraft.world.level.block.Blocks.AIR);
                    level.removeBlock(pos, false);
                    for (Mirror mirror : new Mirror[] {Mirror.LEFT_RIGHT, Mirror.FRONT_BACK}) {
                        // As SchematicHandler makes its two mirrored previews: a level of its own, then every block entity told of the mirroring.
                        var plan = new net.createmod.catnip.levelWrappers.SchematicLevel(pos, level);
                        var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setMirror(mirror);
                        cut.placeInWorld(plan, pos, pos, settings, plan.getRandom(), Block.UPDATE_CLIENTS);
                        StructureTransform transform = new StructureTransform(settings.getRotationPivot(), Direction.Axis.Y, Rotation.NONE, mirror);
                        plan.getBlockEntities().forEach(transform::apply);
                        Vec3 at = transform.applyWithoutOffsetUncentered(Vec3.atLowerCornerOf(piece.turned(faced).at()));
                        DomePiece shown = ((DomeBlockEntity) plan.getBlockEntity(pos)).standing();
                        helper.assertTrue(shown != null && Vec3.atLowerCornerOf(shown.at()).distanceTo(at) < 1e-6,
                                piece + " facing " + faced + " and mirrored " + mirror + " is drawn as " + shown + ", not at " + at);
                    }
                }
            }
            helper.succeed();
        });
    }
}
