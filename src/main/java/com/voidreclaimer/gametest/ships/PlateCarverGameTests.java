package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.CarveBrush;
import com.voidreclaimer.hull.CarvePattern;
import com.voidreclaimer.hull.CarvePatterns;
import com.voidreclaimer.hull.CarvedBlock;
import com.voidreclaimer.hull.CarvedBlockEntity;
import com.voidreclaimer.hull.CarverPieces;
import com.voidreclaimer.hull.Carving;
import com.voidreclaimer.hull.PlateCarverItem;
import com.voidreclaimer.network.CarveBrushPayload;
import com.voidreclaimer.network.CarvePatternPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Plate Carver (the owner's answers of 2026-12-22: 128 flat pieces, several blocks in one, cut pieces come back). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class PlateCarverGameTests {
    private static final ResourceLocation STONE = ResourceLocation.withDefaultNamespace("stone");

    private static ItemStack carver(CarveBrush brush) {
        ItemStack carver = new ItemStack(ModItems.PLATE_CARVER.get());
        carver.set(ModDataComponents.CARVE_BRUSH.get(), brush);
        return carver;
    }

    /** A click with the main hand on the side {@code face} of the block, in the middle of the piece nearest its corner to the north, the foot and the west. */
    private static InteractionResult click(ServerPlayer player, BlockPos pos, Direction face, boolean sneaking) {
        Vec3 at = new Vec3(0.1, 0.1, 0.1).add(Vec3.atLowerCornerOf(face.getNormal()).scale(face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 0.9 : 0.1));
        return click(player, new BlockHitResult(at.add(pos.getX(), pos.getY(), pos.getZ()), face, pos, false), sneaking);
    }

    private static InteractionResult click(ServerPlayer player, BlockHitResult hit, boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        try {
            return player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        } finally {
            player.setShiftKeyDown(false);
        }
    }

    private static Carving at(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CarvedBlockEntity carved ? carved.carving() : null;
    }

    private static List<ItemEntity> dropped(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6));
    }

    /**
     * A layer cut from a side is an eighth off that side, whichever way it looks, and its pieces are in the carver; clicked back in, the block
     * is the plain one it was. Eight layers are the block, in the inventory.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCutGivesItsPiecesAndAFillPutsThemBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_773_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            try {
                dropped(level, pos).forEach(Entity::discard);
                player.setItemInHand(InteractionHand.MAIN_HAND, carver(CarveBrush.LAYER));
                BlockState log = Blocks.OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X);
                for (BlockState block : new BlockState[] {Blocks.STONE.defaultBlockState(), log}) {
                    ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block.getBlock());
                    for (Direction face : Direction.values()) {
                        level.setBlock(pos, block, 3);
                        helper.assertTrue(click(player, pos, face, false).consumesAction(), "a click on the " + face + " side of " + block + " cut nothing");
                        Carving carving = at(level, pos);
                        helper.assertTrue(carving != null && carving.count() == 112 && PlateCarverItem.pieces(player.getMainHandItem()).of(id) == 16,
                                "cut on the " + face + " side it is " + carving + " and the carver holds " + PlateCarverItem.pieces(player.getMainHandItem()));
                        AABB left = level.getBlockState(pos).getShape(level, pos).bounds();
                        AABB want = new AABB(0, 0, 0, 1, 1, 1).contract(face.getStepX() / 8.0, face.getStepY() / 8.0, face.getStepZ() / 8.0);
                        helper.assertTrue(left.equals(want), "cut on the " + face + " side its outline is " + left);
                        // The face that is there now is an eighth further in.
                        Vec3 in = Vec3.atLowerCornerOf(face.getNormal()).scale(-0.125);
                        Vec3 on = new Vec3(0.1, 0.1, 0.1).add(Vec3.atLowerCornerOf(face.getNormal()).scale(face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 0.9 : 0.1));
                        BlockHitResult inner = new BlockHitResult(on.add(in).add(pos.getX(), pos.getY(), pos.getZ()), face, pos, false);
                        // A log goes back in as it lies only when the click lays it so; the stone always does.
                        InteractionResult back = click(player, inner, true);
                        helper.assertTrue(back.consumesAction() && PlateCarverItem.pieces(player.getMainHandItem()).pieces().isEmpty(), "filled on the " + face + " side: " + back + ", the carver holds "
                                + PlateCarverItem.pieces(player.getMainHandItem()));
                        boolean alike = block != log || face.getAxis() == Direction.Axis.X;
                        helper.assertTrue(alike ? level.getBlockState(pos) == block : at(level, pos).count() == Carving.PIECES && at(level, pos).materials().size() == 2,
                                "filled again on the " + face + " side it is " + level.getBlockState(pos));
                    }
                }
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                for (int i = 0; i < 8; i++) {
                    BlockHitResult hit = new BlockHitResult(new Vec3(pos.getX() + 0.1, pos.getY() + 0.1, pos.getZ() + i / 8.0), Direction.NORTH, pos, false);
                    helper.assertTrue(player.getInventory().countItem(Items.STONE) == 0 && click(player, hit, false).consumesAction(), "layer " + i + " would not go, or a block came early");
                }
                helper.assertTrue(level.getBlockState(pos).isAir() && player.getInventory().countItem(Items.STONE) == 1 && PlateCarverItem.pieces(player.getMainHandItem()).pieces().isEmpty(),
                        "all cut away it left " + level.getBlockState(pos) + " and " + player.getInventory().countItem(Items.STONE) + " stone, with " + PlateCarverItem.pieces(player.getMainHandItem()) + " in the carver");
                helper.assertTrue(dropped(level, pos).isEmpty(), "on the ground lies " + dropped(level, pos));
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /** How many pieces of each block there are, in the world round {@code pos}, in the carver and in the inventory, a block counting 128. */
    private static Map<String, Integer> all(ServerLevel level, ServerPlayer player, BlockPos pos) {
        Map<String, Integer> all = new TreeMap<>();
        for (BlockPos each : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3))) {
            Carving carving = at(level, each);
            if (carving != null) {
                carving.counts().forEach((material, count) -> all.merge(material.id().toString(), count, Integer::sum));
            } else if (!level.getBlockState(each).isAir()) {
                all.merge(BuiltInRegistries.BLOCK.getKey(level.getBlockState(each).getBlock()).toString(), Carving.PIECES, Integer::sum);
            }
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.getItem() instanceof BlockItem block) {
                all.merge(BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString(), Carving.PIECES * stack.getCount(), Integer::sum);
            }
            PlateCarverItem.pieces(stack).pieces().forEach((block, count) -> all.merge(block.toString(), count, Integer::sum));
        }
        return all;
    }

    /** A thousand clicks at random on a few blocks, cutting and filling with every brush: after each there are as many pieces of every block as before. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void noClickLosesOrMakesAPiece(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_774_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 4.5);
            try {
                dropped(level, pos).forEach(Entity::discard);
                BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)).forEach(each -> level.removeBlock(each, false));
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(pos.east(), Blocks.GLASS.defaultBlockState(), 3);
                level.setBlock(pos.above(), ModBlocks.HULL.get("hull_plating").block().get().defaultBlockState(), 3);
                ItemStack[] beside = {ItemStack.EMPTY, new ItemStack(Items.OAK_LOG, 3), new ItemStack(Items.STONE, 2), new ItemStack(Items.GLOWSTONE, 2)};
                player.setItemInHand(InteractionHand.MAIN_HAND, carver(CarveBrush.PIECE));
                for (ItemStack stack : beside) {
                    player.getInventory().add(stack.copy());
                }
                Map<String, Integer> before = all(level, player, pos);
                RandomSource random = RandomSource.create(20261222);
                int cuts = 0;
                int fills = 0;
                for (int i = 0; i < 1000; i++) {
                    // Look from somewhere round them at one of them, and click what that look finds.
                    BlockPos target = random.nextInt(3) == 0 ? pos : random.nextBoolean() ? pos.east() : pos.above();
                    Vec3 from = Vec3.atCenterOf(pos).add(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(2.6));
                    Vec3 to = Vec3.atLowerCornerOf(target).add(random.nextDouble(), random.nextDouble(), random.nextDouble());
                    BlockHitResult hit = level.getBlockState(target).getShape(level, target).clip(from, to.add(to.subtract(from).scale(0.5)), target);
                    if (hit == null) {
                        continue;
                    }
                    player.getMainHandItem().set(ModDataComponents.CARVE_BRUSH.get(), CarveBrush.values()[random.nextInt(CarveBrush.values().length)]);
                    // Now and then another block goes from the inventory to the other hand.
                    if (random.nextInt(6) == 0) {
                        int slot = 1 + random.nextInt(8);
                        ItemStack held = player.getOffhandItem();
                        player.setItemInHand(InteractionHand.OFF_HAND, player.getInventory().getItem(slot));
                        player.getInventory().setItem(slot, held);
                    }
                    boolean fill = random.nextBoolean();
                    if (click(player, hit, fill).consumesAction()) {
                        cuts += fill ? 0 : 1;
                        fills += fill ? 1 : 0;
                    }
                    Map<String, Integer> now = all(level, player, pos);
                    helper.assertTrue(now.equals(before), "click " + i + (fill ? " (fill) at " : " (cut) at ") + hit.getBlockPos() + " " + hit.getDirection() + ": there were " + before + ", there are " + now);
                }
                helper.assertTrue(cuts > 60 && fills > 40, "only " + cuts + " cuts and " + fills + " fills did anything");
                helper.assertTrue(dropped(level, pos).isEmpty(), "on the ground lies " + dropped(level, pos));
            } finally {
                TestPlayers.remove(player);
                BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)).forEach(each -> level.removeBlock(each, false));
            }
            helper.succeed();
        });
    }

    /** What it leaves alone: machines, blocks that are not whole, worn ones, rock for a drill, ores, and any at all for one who may not build or an addon refuses. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCarverCutsOnlyWhatItMay(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_775_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, carver(CarveBrush.HALF));
                BlockState plate = ModBlocks.HULL.get("hull_plating").block().get().defaultBlockState();
                for (BlockState refused : new BlockState[] {Blocks.FURNACE.defaultBlockState(), Blocks.CRAFTING_TABLE.defaultBlockState(), Blocks.STONE_SLAB.defaultBlockState(), Blocks.STONE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE),
                        plate.setValue(BlockWearStage.STAGE, 1), ModBlocks.DENSE_CORE.get().defaultBlockState(), Blocks.IRON_ORE.defaultBlockState(), Blocks.OBSIDIAN.defaultBlockState(),
                        Blocks.BEDROCK.defaultBlockState(), ModBlocks.COVER_FRAMES.get("cover_frame").block().get().defaultBlockState(),
                        ModBlocks.ENGINE_ASSEMBLY.get().defaultBlockState(), ModBlocks.RELIC_CARGO_RACK.get().defaultBlockState()}) {
                    level.setBlock(pos, refused, 3);
                    click(player, pos, Direction.NORTH, false);
                    helper.assertTrue(level.getBlockState(pos) == refused && PlateCarverItem.pieces(player.getMainHandItem()) == CarverPieces.NONE, refused + " was cut to " + level.getBlockState(pos));
                    player.closeContainer();
                }
                // A machine still opens at a click.
                level.setBlock(pos, Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
                click(player, pos, Direction.NORTH, false);
                helper.assertTrue(!(player.containerMenu instanceof InventoryMenu), "a crafting table did not open with the carver in hand");
                player.closeContainer();

                // Nobody cuts what they may not build on.
                level.setBlock(pos, plate, 3);
                player.setGameMode(GameType.ADVENTURE);
                click(player, pos, Direction.NORTH, false);
                player.setGameMode(GameType.SURVIVAL);
                boolean adventure = level.getBlockState(pos) == plate;
                double wide = level.getWorldBorder().getSize();
                level.getWorldBorder().setSize(1_000);
                click(player, pos, Direction.NORTH, false);
                level.getWorldBorder().setSize(wide);
                helper.assertTrue(adventure && level.getBlockState(pos) == plate && PlateCarverItem.pieces(player.getMainHandItem()) == CarverPieces.NONE,
                        "in adventure mode, or past the world's border, the plate was cut to " + level.getBlockState(pos));
                player.addTag(TestEventListeners.REFUSE_CARVE);
                click(player, pos, Direction.NORTH, false);
                helper.assertTrue(level.getBlockState(pos) == plate && PlateCarverItem.pieces(player.getMainHandItem()) == CarverPieces.NONE, "an addon refused it and it is " + level.getBlockState(pos));
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.GLASS));
                click(player, pos, Direction.NORTH, true);
                helper.assertTrue(level.getBlockState(pos.north()).isAir() && player.getOffhandItem().getCount() == 1, "an addon refused a fill and there is " + level.getBlockState(pos.north()));
                player.removeTag(TestEventListeners.REFUSE_CARVE);

                // An addon that breaks the block without refusing the cut: no piece of it comes back, nor goes into the carver.
                player.addTag(TestEventListeners.BREAK_CARVE);
                click(player, pos, Direction.NORTH, false);
                boolean plain = level.getBlockState(pos).isAir() && PlateCarverItem.pieces(player.getMainHandItem()) == CarverPieces.NONE;
                player.removeTag(TestEventListeners.BREAK_CARVE);
                level.setBlock(pos, plate, 3);
                click(player, pos, Direction.NORTH, false);
                CarverPieces had = PlateCarverItem.pieces(player.getMainHandItem());
                player.addTag(TestEventListeners.BREAK_CARVE);
                click(player, pos, Direction.SOUTH, false);
                player.removeTag(TestEventListeners.BREAK_CARVE);
                helper.assertTrue(plain && had != CarverPieces.NONE && level.getBlockState(pos).isAir() && PlateCarverItem.pieces(player.getMainHandItem()).equals(had),
                        "an addon broke the block as it was cut, and there is " + level.getBlockState(pos) + " and the carver holds " + PlateCarverItem.pieces(player.getMainHandItem()));
                // The same as it is filled: a half of it clicked back in, against the face the cut left.
                level.setBlock(pos, plate, 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, carver(CarveBrush.LAYER));
                click(player, pos, Direction.NORTH, false);
                had = PlateCarverItem.pieces(player.getMainHandItem());
                player.addTag(TestEventListeners.BREAK_CARVE);
                click(player, new BlockHitResult(new Vec3(pos.getX() + 0.1, pos.getY() + 0.1, pos.getZ() + 0.125), Direction.NORTH, pos, false), true);
                player.removeTag(TestEventListeners.BREAK_CARVE);
                helper.assertTrue(had.of(BuiltInRegistries.BLOCK.getKey(plate.getBlock())) == 16 && level.getBlockState(pos).isAir() && PlateCarverItem.pieces(player.getMainHandItem()).equals(had),
                        "an addon broke the block as it was filled, and there is " + level.getBlockState(pos) + " and the carver holds " + PlateCarverItem.pieces(player.getMainHandItem()));

                // Leaves as they stand in a wood, under water: their pieces are of plain, dry ones, and whole again they are no spring.
                BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState();
                level.setBlock(pos, leaves.setValue(BlockStateProperties.WATERLOGGED, true).setValue(BlockStateProperties.DISTANCE, 3), 2);
                click(player, pos, Direction.NORTH, false);
                BlockState piece = at(level, pos) == null ? null : at(level, pos).materials().get(0).state();
                helper.assertTrue(piece == leaves.setValue(BlockStateProperties.PERSISTENT, true), "leaves were cut into pieces of " + piece);
                player.setItemInHand(InteractionHand.MAIN_HAND, carver(CarveBrush.HALF));
                level.setBlock(pos, plate, 3);

                // Deep snow is not built over, one layer is.
                level.setBlock(pos.north(), Blocks.SNOW.defaultBlockState().setValue(BlockStateProperties.LAYERS, 5), 3);
                click(player, pos, Direction.NORTH, true);
                helper.assertTrue(level.getBlockState(pos.north()).is(Blocks.SNOW) && player.getOffhandItem().getCount() == 1, "five layers of snow became " + level.getBlockState(pos.north()));
                level.removeBlock(pos.north(), false);

                // With a plate in the main hand the click is the plate's, and so is the wheel.
                ItemStack carver = player.getMainHandItem();
                helper.assertTrue(PlateCarverItem.held(player) == carver, "the carver in the main hand is not the one held");
                ItemStack glassBlock = player.getOffhandItem();
                player.setItemInHand(InteractionHand.OFF_HAND, carver);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.HULL.get("hull_plating").block().get()));
                boolean plates = PlateCarverItem.held(player).isEmpty();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                helper.assertTrue(plates && PlateCarverItem.held(player) == carver, "in the other hand the carver is held beside a plate, or not beside an empty hand");
                player.setItemInHand(InteractionHand.MAIN_HAND, carver);
                player.setItemInHand(InteractionHand.OFF_HAND, glassBlock);

                player.getAbilities().mayBuild = false;
                click(player, pos, Direction.NORTH, false);
                click(player, pos, Direction.NORTH, true);
                player.getAbilities().mayBuild = true;
                helper.assertTrue(level.getBlockState(pos) == plate && level.getBlockState(pos.north()).isAir(), "one who may not build made it " + level.getBlockState(pos));

                // Something alive where the pieces would go; then it is gone.
                Entity pig = EntityType.PIG.create(level);
                pig.moveTo(pos.getX() + 0.2, pos.getY(), pos.getZ() - 0.4);
                pig.setNoGravity(true);
                level.addFreshEntity(pig);
                click(player, pos, Direction.NORTH, true);
                helper.assertTrue(level.getBlockState(pos.north()).isAir() && player.getOffhandItem().getCount() == 1, "a pig was built in");
                pig.discard();
                click(player, pos, Direction.NORTH, true);
                Carving glass = at(level, pos.north());
                helper.assertTrue(glass != null && glass.count() == 16 && glass.materials().get(0).state().is(Blocks.GLASS) && player.getOffhandItem().isEmpty()
                        && PlateCarverItem.pieces(player.getMainHandItem()).of(ResourceLocation.withDefaultNamespace("glass")) == 112, "with the pig gone there is " + glass
                        + " and the carver holds " + PlateCarverItem.pieces(player.getMainHandItem()));
                // Against the south side of its place, which is the plate's north side.
                helper.assertTrue(level.getBlockState(pos.north()).getShape(level, pos.north()).bounds().equals(new AABB(0, 0, 0.5, 0.5, 0.5, 1)),
                        "the glass stands at " + level.getBlockState(pos.north()).getShape(level, pos.north()).bounds());
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
                level.removeBlock(pos.north(), false);
            }
            helper.succeed();
        });
    }

    /** A named block is not taken apart for its pieces, a short carver fills nothing, a gone mod's pieces stay, and with nothing said the block used last is the one. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFillIsPaidForInFull(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_776_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            try {
                ResourceLocation gone = ResourceLocation.parse("gone_mod:marble");
                level.removeBlock(pos.north(), false);
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                ItemStack carver = carver(CarveBrush.HALF);
                carver.set(ModDataComponents.CARVER_PIECES.get(), new CarverPieces(Map.of(STONE, 15, gone, 300), Optional.of(STONE)));
                player.setItemInHand(InteractionHand.MAIN_HAND, carver);
                ItemStack named = new ItemStack(Items.STONE);
                named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Rosetta"));
                player.getInventory().setItem(5, named);
                click(player, pos, Direction.NORTH, true);
                helper.assertTrue(level.getBlockState(pos.north()).isAir() && PlateCarverItem.pieces(carver).of(STONE) == 15 && player.getInventory().getItem(5).getCount() == 1,
                        "fifteen pieces filled sixteen: " + level.getBlockState(pos.north()));
                player.getInventory().setItem(7, new ItemStack(Items.STONE, 3));
                click(player, pos, Direction.NORTH, true);
                helper.assertTrue(at(level, pos.north()) != null && at(level, pos.north()).count() == 16 && PlateCarverItem.pieces(carver).of(STONE) == 15 + 128 - 16 && player.getInventory().getItem(7).getCount() == 2,
                        "a block taken apart left " + PlateCarverItem.pieces(carver) + " and " + player.getInventory().getItem(7));
                // What it has it uses before the next block.
                click(player, pos.above(0), Direction.UP, true);
                helper.assertTrue(PlateCarverItem.pieces(carver).of(STONE) == 111 && player.getInventory().getItem(7).getCount() == 2, "the next left " + PlateCarverItem.pieces(carver));
                helper.assertTrue(PlateCarverItem.pieces(carver).of(gone) == 300, "the gone mod's pieces are " + PlateCarverItem.pieces(carver).of(gone));

                // A flying body sinks with the key that sneaks: the same fill. And its brush is set from the wheel.
                CarveBrushPayload.take(player, new CarveBrushPayload(CarveBrush.PIECE));
                player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(false, false, false, false, false, true));
                helper.assertTrue(click(player, pos, Direction.WEST, false).consumesAction() && at(level, pos.west()) != null && at(level, pos.west()).count() == 1, "thrust down held, it made " + level.getBlockState(pos.west()));
                // Shift pressed over the block is the sneak alone, by the carver's place in the tag: the same fill, and no push.
                helper.assertTrue(carver.is(com.voidreclaimer.registry.ModTags.SNEAK_USE_ITEMS), "the Plate Carver is not in the item tag #void_reclaimer:sneak_use");
                player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE.withSneakOnly());
                level.removeBlock(pos.west(), false);
                helper.assertTrue(click(player, pos, Direction.WEST, false).consumesAction() && at(level, pos.west()) != null && at(level, pos.west()).count() == 1, "the sneak alone held, it made " + level.getBlockState(pos.west()));
                player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);

                // In creative it costs nothing and gives nothing.
                player.setGameMode(GameType.CREATIVE);
                CarverPieces had = PlateCarverItem.pieces(player.getMainHandItem());
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.GLASS));
                helper.assertTrue(click(player, pos, Direction.EAST, true).consumesAction() && at(level, pos.east()) != null, "a creative player filled nothing");
                helper.assertTrue(click(player, pos, Direction.DOWN, false).consumesAction() && at(level, pos).count() == 127, "a creative player cut nothing");
                helper.assertTrue(PlateCarverItem.pieces(player.getMainHandItem()).equals(had) && player.getOffhandItem().getCount() == 1, "in creative the carver went from " + had + " to " + PlateCarverItem.pieces(player.getMainHandItem()));
            } finally {
                TestPlayers.remove(player);
                for (Direction side : Direction.values()) {
                    level.removeBlock(pos.relative(side), false);
                }
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /** The pattern of the stamp's tests: a layer of glowstone at the foot, a half cube of a log lying east and west in the north west, thin up and down. */
    private static Carving pattern() {
        Carving grid = Carving.empty(Direction.Axis.Y);
        BlockState log = Blocks.OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X);
        return grid.with(piece -> grid.place(piece, Direction.Axis.Y) == 0, Blocks.GLOWSTONE.defaultBlockState())
                .with(piece -> grid.place(piece, Direction.Axis.Y) >= 4 && grid.place(piece, Direction.Axis.X) < 2 && grid.place(piece, Direction.Axis.Z) < 2, log);
    }

    private static final ResourceLocation LOG = ResourceLocation.withDefaultNamespace("oak_log");
    private static final ResourceLocation GLOWSTONE = ResourceLocation.withDefaultNamespace("glowstone");

    /**
     * A copied block, stamped by a player who looks another way than when they copied it, stands to them as it did then; its pieces are paid, one
     * short and nothing goes in. Cut with the same stamp a plain block keeps just those places, and the rest comes back.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCopiedBlockIsStampedAsItWasSeen(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_779_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3.5, pos.getZ() + 0.5);
            BlockPos to = pos.above(3).east(3);
            try {
                level.setBlock(pos, com.voidreclaimer.hull.CarvedBlock.of(ModBlocks.CARVED_BLOCK.get().defaultBlockState(), pattern()), 3);
                ((CarvedBlockEntity) level.getBlockEntity(pos)).carve(pattern());
                level.setBlock(to, Blocks.STONE.defaultBlockState(), 3);
                ItemStack carver = carver(CarveBrush.STAMP);
                player.setItemInHand(InteractionHand.MAIN_HAND, carver);
                click(player, to, Direction.UP, true);
                click(player, to, Direction.UP, false);
                helper.assertTrue(level.getBlockState(to.above()).isAir() && level.getBlockState(to).is(Blocks.STONE), "with nothing copied it stamped");

                player.setYRot(180);
                CarveBrushPayload.take(player, new CarveBrushPayload(CarveBrush.COPY));
                helper.assertTrue(!click(player, to, Direction.UP, false).consumesAction() && PlateCarverItem.brush(carver) == CarveBrush.COPY, "it copied a plain block");
                helper.assertTrue(click(player, pos, Direction.UP, false).consumesAction() && PlateCarverItem.brush(carver) == CarveBrush.STAMP && pattern().equals(at(level, pos)),
                        "copying it left the carver set to " + PlateCarverItem.brush(carver) + " and the block " + at(level, pos));

                carver.set(ModDataComponents.CARVER_PIECES.get(), new CarverPieces(Map.of(GLOWSTONE, 20, LOG, 15), Optional.empty()));
                click(player, to, Direction.UP, true);
                helper.assertTrue(level.getBlockState(to.above()).isAir() && PlateCarverItem.pieces(carver).of(GLOWSTONE) == 20, "one log piece short it left " + PlateCarverItem.pieces(carver));

                player.getInventory().setItem(5, new ItemStack(Items.OAK_LOG, 9));
                carver.set(ModDataComponents.CARVER_PIECES.get(), new CarverPieces(Map.of(GLOWSTONE, 64, LOG, 15), Optional.empty()));
                for (Direction look : Direction.Plane.HORIZONTAL) {
                    player.setYRot(look.toYRot());
                    helper.assertTrue(click(player, to, Direction.UP, true).consumesAction(), "looking " + look + " it stamped nothing");
                    Carving now = at(level, to.above());
                    BlockState stands = level.getBlockState(to.above());
                    helper.assertTrue(pattern().equals(now) && stands.getValue(com.voidreclaimer.hull.CarvedBlock.FACING) == look, "looking " + look + " it is " + stands + " of " + now);
                    level.removeBlock(to.above(), false);
                }
                helper.assertTrue(PlateCarverItem.pieces(carver).of(GLOWSTONE) == 0 && PlateCarverItem.pieces(carver).of(LOG) == 15 + 128 - 64 && player.getInventory().getItem(5).getCount() == 8,
                        "four stamps left " + PlateCarverItem.pieces(carver) + " and " + player.getInventory().getItem(5));

                player.setYRot(Direction.EAST.toYRot());
                helper.assertTrue(click(player, to, Direction.UP, false).consumesAction(), "it cut nothing");
                Carving cut = at(level, to);
                helper.assertTrue(cut != null && cut.count() == 32 && cut.materials().size() == 1 && !net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(cut.shape(), pattern().shape(), net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME)
                        && level.getBlockState(to).getValue(com.voidreclaimer.hull.CarvedBlock.FACING) == Direction.EAST && PlateCarverItem.pieces(carver).of(STONE) == 96,
                        "stone cut to it is " + level.getBlockState(to) + " of " + cut + ", and the carver holds " + PlateCarverItem.pieces(carver));

                // What was copied of a mod that is gone can't be built again.
                var saved = (net.minecraft.nbt.CompoundTag) CarvePattern.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, PlateCarverItem.patterns(carver).now()).getOrThrow();
                saved.getCompound("carving").getList("materials", 10).getCompound(0).putString("Name", "gone_mod:marble");
                CarvePattern gone = CarvePattern.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow();
                PlateCarverItem.remember(carver, new CarvePatterns(List.of(gone), 0));
                ResourceLocation marble = ResourceLocation.fromNamespaceAndPath("gone_mod", "marble");
                CarverPieces enough = new CarverPieces(Map.of(marble, 128, GLOWSTONE, 128, LOG, 128), Optional.empty());
                carver.set(ModDataComponents.CARVER_PIECES.get(), enough);
                click(player, to, Direction.NORTH, true);
                helper.assertTrue(level.getBlockState(to.north()).isAir() && PlateCarverItem.pieces(carver).equals(enough),
                        "a gone mod's block was built: " + level.getBlockState(to.north()) + ", and the carver holds " + PlateCarverItem.pieces(carver));
            } finally {
                TestPlayers.remove(player);
                for (BlockPos each : new BlockPos[] {pos, to, to.above(), to.north()}) {
                    level.removeBlock(each, false);
                }
            }
            helper.succeed();
        });
    }

    /** A block of glowstone with only its lowest {@code layers} eighths there. */
    private static Carving layers(int layers) {
        Carving grid = Carving.empty(Direction.Axis.Y);
        return grid.with(piece -> grid.place(piece, Direction.Axis.Y) < layers, Blocks.GLOWSTONE.defaultBlockState());
    }

    /**
     * Copied one after another, three blocks are all kept, and the one picked on the wheel is what a stamp builds; one that is forgotten is gone.
     * A message for a pattern that is not there, or of a player with no carver in hand, does nothing. No piece is lost or made by any of it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCarverStampsThePatternPicked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_566_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3.5, pos.getZ() + 0.5);
            BlockPos to = pos.above(2);
            try {
                BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)).forEach(each -> level.removeBlock(each, false));
                dropped(level, pos).forEach(Entity::discard);
                level.setBlock(to, Blocks.STONE.defaultBlockState(), 3);
                ItemStack carver = carver(CarveBrush.COPY);
                player.setItemInHand(InteractionHand.MAIN_HAND, carver);
                player.getInventory().setItem(5, new ItemStack(Items.GLOWSTONE, 4));
                for (int i = 1; i <= 3; i++) {
                    BlockPos at = pos.east(i - 2);
                    level.setBlock(at, CarvedBlock.of(ModBlocks.CARVED_BLOCK.get().defaultBlockState(), layers(i)), 3);
                    ((CarvedBlockEntity) level.getBlockEntity(at)).carve(layers(i));
                }
                Map<String, Integer> before = all(level, player, pos);
                for (int i = 1; i <= 3; i++) {
                    CarveBrushPayload.take(player, new CarveBrushPayload(CarveBrush.COPY));
                    click(player, pos.east(i - 2), Direction.UP, false);
                    CarvePatterns has = PlateCarverItem.patterns(carver);
                    helper.assertTrue(has.size() == i && has.now().carving().equals(layers(i)), "copy " + i + " left " + has);
                }
                CarveBrushPayload.take(player, new CarveBrushPayload(CarveBrush.PIECE));
                for (int wrong : new int[] {-1, 3, Integer.MAX_VALUE}) {
                    for (boolean forget : new boolean[] {false, true}) {
                        CarvePatternPayload.take(player, new CarvePatternPayload(wrong, 3, forget));
                    }
                }
                CarvePatternPayload.take(player, new CarvePatternPayload(0, 4, true));
                helper.assertTrue(PlateCarverItem.patterns(carver).size() == 3 && PlateCarverItem.patterns(carver).picked() == 2 && PlateCarverItem.brush(carver) == CarveBrush.PIECE,
                        "messages for patterns it has not left " + PlateCarverItem.patterns(carver) + ", set to " + PlateCarverItem.brush(carver));

                for (int i : new int[] {1, 3, 2}) {
                    CarvePatternPayload.take(player, new CarvePatternPayload(i - 1, 3, false));
                    helper.assertTrue(PlateCarverItem.brush(carver) == CarveBrush.STAMP && click(player, to, Direction.UP, true).consumesAction() && layers(i).equals(at(level, to.above())),
                            "with pattern " + i + " picked it built " + at(level, to.above()));
                    helper.assertTrue(all(level, player, pos).equals(before), "stamping pattern " + i + " there were " + before + ", there are " + all(level, player, pos));
                    CarveBrushPayload.take(player, new CarveBrushPayload(CarveBrush.HALF));
                    for (int cut = 0; cut < 9 && !level.getBlockState(to.above()).isAir(); cut++) {
                        BlockPos up = to.above();
                        Vec3 on = Vec3.atLowerCornerOf(up).add(cut % 2 * 0.5 + 0.25, i / 8.0, cut / 2 % 2 * 0.5 + 0.25);
                        click(player, new BlockHitResult(on, Direction.UP, up, false), false);
                    }
                    helper.assertTrue(level.getBlockState(to.above()).isAir() && all(level, player, pos).equals(before), "cut away again it is " + at(level, to.above()) + " and there are " + all(level, player, pos));
                }

                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                CarvePatternPayload.take(player, new CarvePatternPayload(0, 3, true));
                helper.assertTrue(PlateCarverItem.patterns(player.getMainHandItem()).size() == 0 && !player.getMainHandItem().has(ModDataComponents.CARVE_BRUSH.get()), "a stick remembers patterns");
                player.setItemInHand(InteractionHand.MAIN_HAND, carver);
                CarvePatternPayload.take(player, new CarvePatternPayload(0, 3, true));
                helper.assertTrue(PlateCarverItem.patterns(carver).patterns().stream().map(CarvePattern::carving).toList().equals(List.of(layers(2), layers(3)))
                        && PlateCarverItem.patterns(carver).now().carving().equals(layers(2)), "the first forgotten, it has " + PlateCarverItem.patterns(carver));
                CarvePatternPayload.take(player, new CarvePatternPayload(1, 2, true));
                CarvePatternPayload.take(player, new CarvePatternPayload(0, 1, true));
                CarveBrushPayload.take(player, new CarveBrushPayload(CarveBrush.STAMP));
                helper.assertTrue(!carver.has(ModDataComponents.CARVE_PATTERN.get()) && !click(player, to, Direction.UP, true).consumesAction() && level.getBlockState(to.above()).isAir(),
                        "all forgotten, it has " + PlateCarverItem.patterns(carver) + " and built " + level.getBlockState(to.above()));
                helper.assertTrue(all(level, player, pos).equals(before) && dropped(level, pos).isEmpty(), "at the end there are " + all(level, player, pos) + ", before " + before);
            } finally {
                TestPlayers.remove(player);
                BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)).forEach(each -> level.removeBlock(each, false));
            }
            helper.succeed();
        });
    }

    /** A carver saved when it remembered one block has that one, also when the block's mod is gone; saved again it is the same. */
    @GameTest(template = "empty")
    public static void aCarverSavedWithOnePatternKeepsIt(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        CarvePattern one = new CarvePattern(pattern(), Direction.EAST, Direction.SOUTH);
        for (String block : new String[] {"minecraft:glowstone", "gone_mod:marble"}) {
            var saved = (net.minecraft.nbt.CompoundTag) CarvePattern.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, one).getOrThrow();
            saved.getCompound("carving").getList("materials", 10).getCompound(0).putString("Name", block);
            var item = (net.minecraft.nbt.CompoundTag) carver(CarveBrush.STAMP).save(registries);
            item.getCompound("components").put("void_reclaimer:carve_pattern", saved.copy());
            ItemStack read = ItemStack.parse(registries, item).orElse(ItemStack.EMPTY);
            CarvePatterns has = PlateCarverItem.patterns(read);
            helper.assertTrue(has.size() == 1 && saved.equals(CarvePattern.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, has.now()).getOrThrow()) && PlateCarverItem.brush(read) == CarveBrush.STAMP,
                    "saved with one of " + block + " it was read as " + read + " with " + has);
            helper.assertTrue(ItemStack.matches(read, ItemStack.parse(registries, read.save(registries)).orElse(ItemStack.EMPTY)), "saved again it is another");
        }
        helper.succeed();
    }

    /** Eight patterns, every piece a block of its own, are sent whole and in a few thousand bytes: the whole item goes to the client at each click. */
    @GameTest(template = "empty")
    public static void aFullCarverIsSmallToSend(GameTestHelper helper) {
        List<BlockState> many = BuiltInRegistries.BLOCK.stream().filter(block -> !(block instanceof CarvedBlock) && !(block instanceof com.voidreclaimer.hull.CoverFrame)
                && block.getStateDefinition().getProperties().size() >= 5).flatMap(block -> block.getStateDefinition().getPossibleStates().stream()).limit(CarvePatterns.MOST * Carving.PIECES).toList();
        CarvePatterns full = CarvePatterns.NONE;
        for (int i = 0; i < CarvePatterns.MOST; i++) {
            Carving carving = Carving.empty(i % 2 == 0 ? Direction.Axis.Y : Direction.Axis.Z);
            for (int piece = 0; piece < Carving.PIECES; piece++) {
                int now = piece;
                carving = carving.with(each -> each == now, many.get(i * Carving.PIECES + piece));
            }
            full = full.with(new CarvePattern(carving, Direction.EAST, Direction.WEST));
        }
        var saved = (net.minecraft.nbt.CompoundTag) CarvePattern.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, full.now()).getOrThrow();
        saved.getCompound("carving").getList("materials", 10).getCompound(3).putString("Name", "gone_mod:marble");
        for (CarvePatterns each : List.of(full, full.without(2).with(CarvePattern.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow()).pick(4))) {
            io.netty.buffer.ByteBuf wire = io.netty.buffer.Unpooled.buffer();
            CarvePatterns.STREAM_CODEC.encode(wire, each);
            int size = wire.readableBytes();
            helper.assertTrue(each.size() == CarvePatterns.MOST && size < 6000, each.size() + " patterns are " + size + " bytes");
            CarvePatterns came = CarvePatterns.STREAM_CODEC.decode(wire);
            helper.assertTrue(each.equals(came) && !wire.isReadable(), "sent, they are others");
        }
        helper.succeed();
    }
}
