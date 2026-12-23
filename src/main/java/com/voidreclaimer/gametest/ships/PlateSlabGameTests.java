package com.voidreclaimer.gametest.ships;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.PlateFamily;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.PlateShapeChoice;
import com.voidreclaimer.hull.Reshape;
import com.voidreclaimer.hull.ShapedBlock;
import com.voidreclaimer.hull.ShapedPlateBlock;
import com.voidreclaimer.network.PlateShapePayload;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Crafted slabs on the shape wheel (the owner's answers of 2026-12-23): half a plate each, so a plate cut into one leaves a second over. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class PlateSlabGameTests {
    private static BlockHitResult top(BlockPos on) {
        return new BlockHitResult(new Vec3(on.getX() + 0.5, on.getY() + 1.0, on.getZ() + 0.5), Direction.UP, on, false);
    }

    private static void clickTop(ServerLevel level, ServerPlayer player, BlockPos on) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, top(on));
    }

    private static void ask(ServerPlayer player, PlateShape shape, BlockPos at) {
        PlateShapePayload.take(player, new PlateShapePayload(Optional.ofNullable(shape), Optional.of(top(at))));
    }

    private static int has(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    /** What the stacks are worth, in halves of a plate. */
    private static int halves(ModBlocks.HullSet set, List<ItemStack> stacks) {
        int halves = 0;
        for (ItemStack stack : stacks) {
            halves += stack.is(set.slab().get().asItem()) ? stack.getCount() : stack.is(set.block().get().asItem()) || stack.is(set.stairs().get().asItem()) ? 2 * stack.getCount() : 0;
        }
        return halves;
    }

    /**
     * A plate placed as a slab, in every grade and paint, is the crafted slab, and the other half comes back as a second; one of the last plate too. In
     * creative mode nothing comes back.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPlatePlacedAsASlabGivesTheOtherHalfBack(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_570_000, 80, 0);
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
            BlockPos at = floor.above();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            try {
                PlateShapeChoice.set(player, PlateShape.SLAB);
                for (ModBlocks.HullSet set : ModBlocks.HULL.values()) {
                    Item plate = set.block().get().asItem();
                    Item slab = set.slab().get().asItem();
                    for (int count : new int[] {5, 1}) {
                        level.removeBlock(at, false);
                        hold(player, new ItemStack(plate, count));
                        clickTop(level, player, floor);
                        helper.assertTrue(level.getBlockState(at).equals(set.slab().get().defaultBlockState()), set.grade().name() + " as a slab went in as " + level.getBlockState(at));
                        helper.assertTrue(has(player, plate) == count - 1 && has(player, slab) == 1,
                                "a slab from " + count + " plates left " + has(player, plate) + " plates and " + has(player, slab) + " slabs");
                    }
                }
                ModBlocks.HullSet set = ModBlocks.HULL.get(HullGrade.STANDARD.name());
                // The second slab goes in as slabs do, for one slab, and gives none back.
                hold(player, new ItemStack(set.slab().get(), 3));
                level.setBlock(at, set.slab().get().defaultBlockState(), 3);
                clickTop(level, player, at);
                helper.assertTrue(level.getBlockState(at).getValue(SlabBlock.TYPE) == SlabType.DOUBLE && has(player, set.slab().get().asItem()) == 2,
                        "a slab put on a slab: " + level.getBlockState(at) + ", " + has(player, set.slab().get().asItem()) + " slabs left");

                level.removeBlock(at, false);
                player.setGameMode(GameType.CREATIVE);
                hold(player, new ItemStack(set.block().get(), 5));
                clickTop(level, player, floor);
                helper.assertTrue(level.getBlockState(at).is(set.slab().get()) && has(player, set.block().get().asItem()) == 5 && has(player, set.slab().get().asItem()) == 0,
                        "in creative mode: " + level.getBlockState(at) + ", " + has(player, set.block().get().asItem()) + " plates, " + has(player, set.slab().get().asItem()) + " slabs");
            } finally {
                PlateShapeChoice.set(player, null);
                TestPlayers.remove(player);
            }
            level.removeBlock(at, false);
            level.removeBlock(floor, false);
            helper.succeed();
        });
    }

    /** A place that a claim refuses gives the plate back and no slab, then or at the next slab put there; with no room the slab drops at the player. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRefusedSlabGivesNothingAndAFullPackDropsIt(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_803_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
            BlockPos at = floor.above();
            level.removeBlock(at, false);
            ModBlocks.HullSet set = ModBlocks.HULL.get(HullGrade.STANDARD.name());
            Item plate = set.block().get().asItem();
            Item slab = set.slab().get().asItem();
            AABB near = new AABB(at).inflate(8);
            level.getEntitiesOfClass(ItemEntity.class, near).forEach(ItemEntity::discard);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            try {
                PlateShapeChoice.set(player, PlateShape.SLAB);
                TestEventListeners.REFUSED_PLACES.add(at);
                hold(player, new ItemStack(plate, 5));
                clickTop(level, player, floor);
                helper.assertTrue(level.getBlockState(at).isAir() && has(player, plate) == 5 && has(player, slab) == 0,
                        "a refused slab: " + level.getBlockState(at) + ", " + has(player, plate) + " plates, " + has(player, slab) + " slabs");
                TestEventListeners.REFUSED_PLACES.remove(at);
                // A full stack: one given into the stack in hand would be lost as the game counts that down.
                hold(player, new ItemStack(slab, 64));
                clickTop(level, player, floor);
                helper.assertTrue(level.getBlockState(at).is(set.slab().get()) && has(player, slab) == 63, "a slab placed after a refused one left " + has(player, slab) + " slabs of 64");

                for (boolean placed : new boolean[] {true, false}) {
                    level.setBlock(at, placed ? Blocks.AIR.defaultBlockState() : set.block().get().defaultBlockState(), 3);
                    for (int i = 0; i < player.getInventory().items.size(); i++) {
                        player.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
                    }
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE, 64));
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(plate, 5));
                    if (placed) {
                        clickTop(level, player, floor);
                    } else {
                        ask(player, PlateShape.SLAB, at);
                    }
                    List<ItemEntity> out = level.getEntitiesOfClass(ItemEntity.class, near);
                    helper.assertTrue(level.getBlockState(at).is(set.slab().get()) && out.size() == 1 && out.get(0).getItem().is(slab) && out.get(0).getItem().getCount() == 1,
                            (placed ? "placed" : "reshaped") + " with a full pack: " + level.getBlockState(at) + ", dropped " + out.stream().map(ItemEntity::getItem).toList());
                    out.forEach(ItemEntity::discard);
                }
            } finally {
                TestEventListeners.REFUSED_PLACES.remove(at);
                PlateShapeChoice.set(player, null);
                TestPlayers.remove(player);
            }
            level.removeBlock(at, false);
            level.removeBlock(floor, false);
            helper.succeed();
        });
    }

    /** A listener that places another block from within the slab's own place event, as Create's Wand of Symmetry does, does not lose the player the second slab. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMirroredPlaceInBetweenKeepsTheSecondSlab(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_817_000, 80, 0);
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
            BlockPos at = floor.above();
            level.removeBlock(at, false);
            ModBlocks.HullSet set = ModBlocks.HULL.get(HullGrade.STANDARD.name());
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            int[] mirrored = {0};
            Consumer<BlockEvent.EntityPlaceEvent> wand = event -> {
                if (event.getEntity() == player && event.getPos().equals(at)) {
                    mirrored[0]++;
                    NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(BlockSnapshot.create(level.dimension(), level, at.east()), Blocks.AIR.defaultBlockState(), player));
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.EntityPlaceEvent.class, wand);
            try {
                PlateShapeChoice.set(player, PlateShape.SLAB);
                hold(player, new ItemStack(set.block().get(), 5));
                clickTop(level, player, floor);
                helper.assertTrue(mirrored[0] == 1 && level.getBlockState(at).is(set.slab().get()), mirrored[0] + " mirrored places, and there stands " + level.getBlockState(at));
                helper.assertTrue(has(player, set.block().get().asItem()) == 4 && has(player, set.slab().get().asItem()) == 1,
                        "with a mirrored block placed in between: " + has(player, set.block().get().asItem()) + " plates, " + has(player, set.slab().get().asItem()) + " slabs");
            } finally {
                NeoForge.EVENT_BUS.unregister(wand);
                PlateShapeChoice.set(player, null);
                TestPlayers.remove(player);
            }
            level.removeBlock(at, false);
            level.removeBlock(floor, false);
            helper.succeed();
        });
    }

    /** A Create Deployer places under its owner's id: with the slab picked it sets a whole plate and is left no slab; another shape it sets as picked. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDeployerSetsAWholePlateForASlab(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_818_000, 80, 0);
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
            BlockPos at = floor.above();
            ModBlocks.HullSet set = ModBlocks.HULL.get(HullGrade.STANDARD.name());
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            FakePlayer deployer = FakePlayerFactory.get(level, new GameProfile(owner.getUUID(), "vr_slab_deployer"));
            deployer.setPos(owner.position());
            try {
                for (PlateShape shape : List.of(PlateShape.SLAB, PlateShape.SLOPE)) {
                    level.removeBlock(at, false);
                    PlateShapeChoice.set(owner, shape);
                    hold(deployer, new ItemStack(set.block().get(), 5));
                    clickTop(level, deployer, floor);
                    helper.assertTrue(level.getBlockState(at).is(shape == PlateShape.SLAB ? set.block().get() : set.shaped().get()), "a Deployer with a " + shape + " picked set " + level.getBlockState(at));
                    helper.assertTrue(has(deployer, set.block().get().asItem()) == 4 && has(deployer, set.slab().get().asItem()) == 0,
                            "a Deployer has " + has(deployer, set.block().get().asItem()) + " plates and " + has(deployer, set.slab().get().asItem()) + " slabs");
                }
            } finally {
                deployer.getInventory().clearContent();
                PlateShapeChoice.set(owner, null);
                TestPlayers.remove(owner);
            }
            level.removeBlock(at, false);
            level.removeBlock(floor, false);
            helper.succeed();
        });
    }

    /**
     * From everything a plate can be to every shape, at every stage of wear: what breaks out of the block and what the player holds are together worth the same
     * after as before, in halves of a plate, and the block is as worn as it was. A crafted slab stays one, and a plate that would break into scraps is not
     * cut in two. In creative mode the player's things do not change.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void reshapingNeitherMakesNorLosesHalfAPlate(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_804_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            int cut = 0;
            int turned = 0;
            try {
                for (HullGrade grade : List.of(HullGrade.ARMORED, HullGrade.HAZARD)) {
                    ModBlocks.HullSet set = ModBlocks.HULL.get(grade.name());
                    PlateFamily family = PlateFamily.of(set);
                    BlockState slab = set.slab().get().defaultBlockState();
                    List<BlockState> from = new ArrayList<>(List.of(set.block().get().defaultBlockState(), set.stairs().get().defaultBlockState(), slab,
                            slab.setValue(SlabBlock.TYPE, SlabType.TOP), slab.setValue(SlabBlock.TYPE, SlabType.DOUBLE)));
                    // The slab among these is a shaped plate saved as one before the wheel made crafted slabs: a whole plate.
                    PlateShape.CUT.forEach(shape -> from.add(set.shaped().get().defaultBlockState().setValue(ShapedPlateBlock.SHAPE, shape)));
                    List<PlateShape> to = new ArrayList<>(family.shapes());
                    to.add(null);
                    for (GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE}) {
                        player.setGameMode(mode);
                        for (BlockState kind : from) {
                            for (PlateShape shape : to) {
                                for (int stage = BlockWearStage.WHOLE; stage <= BlockWearStage.FAILING; stage++) {
                                    BlockState before = kind.setValue(BlockWearStage.STAGE, stage);
                                    level.setBlock(at, before, 3);
                                    hold(player, new ItemStack(set.block().get(), 5));
                                    ask(player, shape, at);
                                    BlockState after = level.getBlockState(at);
                                    String what = mode + ": " + before + " asked to be " + shape + " is " + after;
                                    int gained = halves(set, player.getInventory().items) - 10;
                                    helper.assertTrue(BlockWearStage.of(after) == stage && family.equals(PlateFamily.of(after)), what);
                                    int lost = worth(set, level, player, at, before) - worth(set, level, player, at, after);
                                    helper.assertTrue(gained == (mode == GameType.CREATIVE ? 0 : lost), what + ": the block lost " + lost + " halves, the player gained " + gained);
                                    boolean single = kind.is(slab.getBlock()) && kind.getValue(SlabBlock.TYPE) != SlabType.DOUBLE;
                                    helper.assertTrue(!single || after.is(slab.getBlock()) && after.getValue(SlabBlock.TYPE) != SlabType.DOUBLE, "half a plate became more: " + what);
                                    boolean splits = Reshape.splits(before, family, shape);
                                    helper.assertTrue(!splits || (stage <= BlockWearStage.WORN) == (lost == 1), "cut in two at wear " + stage + ": " + what);
                                    boolean refused = Reshape.refusal(before, family, shape) != null;
                                    helper.assertTrue(!refused || after.equals(before), "refused and changed: " + what);
                                    helper.assertTrue(refused || shape == null || shape == family.shapeOf(after), "not refused and not that shape: " + what);
                                    cut += lost;
                                    turned += single && shape == PlateShape.SLAB && !after.equals(before) ? 1 : 0;
                                }
                            }
                        }
                    }
                }
            } finally {
                TestPlayers.remove(player);
            }
            helper.assertTrue(cut > 0 && turned > 0, cut + " plates were cut in two and " + turned + " slabs turned");
            level.removeBlock(at, false);
            helper.succeed();
        });
    }

    /** What the block is worth in halves of a plate: what it drops while it drops itself; past that, when it drops scraps, what it was made of. */
    private static int worth(ModBlocks.HullSet set, ServerLevel level, ServerPlayer player, BlockPos at, BlockState state) {
        if (BlockWearStage.of(state) <= BlockWearStage.WORN) {
            return halves(set, Block.getDrops(state, level, at, null, player, new ItemStack(Items.NETHERITE_PICKAXE)));
        }
        return state.is(set.slab().get()) && state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE ? 1 : 2;
    }

    /** A placed slab turns between floor and ceiling and keeps its water; a slab of a wired plate is a shape as before, for one plate. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPlacedSlabTurnsAndAWiredOneIsStillAShape(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_805_000, 80, 0);
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
            BlockPos at = floor.above();
            ModBlocks.HullSet set = ModBlocks.HULL.get(HullGrade.STANDARD.name());
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            try {
                hold(player, new ItemStack(set.block().get(), 5));
                BlockState wet = set.slab().get().defaultBlockState().setValue(SlabBlock.WATERLOGGED, true);
                level.setBlock(at, wet, 3);
                ask(player, PlateShape.SLAB, at);
                helper.assertTrue(level.getBlockState(at).equals(wet.setValue(SlabBlock.TYPE, SlabType.TOP)), "a slab asked to be a slab: " + level.getBlockState(at));
                ask(player, PlateShape.SLAB, at);
                helper.assertTrue(level.getBlockState(at).equals(wet), "and again: " + level.getBlockState(at));

                level.removeBlock(at, false);
                PlateShapeChoice.set(player, PlateShape.SLAB);
                Item wired = ModBlocks.WIRED_HULL_PLATE.get().asItem();
                hold(player, new ItemStack(wired, 5));
                clickTop(level, player, floor);
                BlockState placed = level.getBlockState(at);
                helper.assertTrue(placed.is(ModBlocks.WIRED_HULL_PLATE_SHAPED.get()) && ShapedBlock.shape(placed) == PlateShape.SLAB && has(player, wired) == 4
                        && player.getInventory().items.stream().filter(stack -> !stack.isEmpty()).count() == 1, "a wired slab: " + placed + ", " + has(player, wired) + " wired plates left");
            } finally {
                PlateShapeChoice.set(player, null);
                TestPlayers.remove(player);
            }
            level.removeBlock(at, false);
            level.removeBlock(floor, false);
            helper.succeed();
        });
    }
}
