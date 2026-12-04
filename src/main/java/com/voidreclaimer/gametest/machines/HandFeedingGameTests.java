package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Feeding another mod's machine by hand ({@code machine/HandFeeding}): the blocks of {@code #void_reclaimer:fed_by_click} and {@code filled_by_click}. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class HandFeedingGameTests {
    private HandFeedingGameTests() {}

    /**
     * A click with an item puts the stack into a Basin. Sneaking, a bucket and the sponge stay the Basin's own: the bucket pours its
     * water in, the sponge takes it out again, and neither ends up in the Basin as an item (n1122a-drop-while-flying).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClickPutsTheHeldStackIntoABasin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, AllBlocks.BASIN.getDefaultState(), 3);
            BasinBlockEntity basin = (BasinBlockEntity) level.getBlockEntity(pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);

            player.setShiftKeyDown(true);
            click(player, level, pos, new ItemStack(Items.IRON_NUGGET, 5));
            player.setShiftKeyDown(false);
            helper.assertTrue(count(basin) == 0 && player.getMainHandItem().getCount() == 5, "a sneaking click fed the Basin " + count(basin));

            click(player, level, pos, new ItemStack(Items.IRON_NUGGET, 5));
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the hand kept " + player.getMainHandItem());
            helper.assertTrue(count(basin) == 5, "the Basin holds " + count(basin) + " items, not the 5 nuggets");

            click(player, level, pos, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(count(basin) == 5, "the bucket went in as an item: the Basin holds " + count(basin));
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the hand holds " + player.getMainHandItem() + ", not the emptied bucket");
            helper.assertTrue(water(level, pos) == 1000, "the Basin holds " + water(level, pos) + " mB of water, not the bucket's 1000");

            click(player, level, pos, new ItemStack(Items.SPONGE));
            helper.assertTrue(count(basin) == 5 && player.getMainHandItem().is(Items.SPONGE), "the sponge went into the Basin as an item");
            helper.assertTrue(water(level, pos) == 0, "the sponge left " + water(level, pos) + " mB in the Basin");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A click with an item on a Basin's filter slot sets Create's filter and the player is told (n1123c-filter-slot-hint): the real
     * click is noted before Create takes it, the next tick tells once, a click that changes nothing tells nothing, and a filter that is
     * cleared tells nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClickThatSetsAFilterIsTold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, AllBlocks.BASIN.getDefaultState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            var filter = com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(level, pos,
                    com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour.TYPE);
            helper.assertTrue(filter != null, "Create's Basin has no filter any more");
            var slot = filter.getSlotPositioning();
            if (slot instanceof com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform.Sided sided) {
                sided.fromSide(Direction.NORTH);
            }
            Vec3 at = Vec3.atLowerCornerOf(pos).add(slot.getLocalOffset(level, pos, level.getBlockState(pos)));
            ItemStack held = new ItemStack(Items.IRON_NUGGET, 5);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND, new BlockHitResult(at, Direction.NORTH, pos, false));
            helper.assertTrue(filter.getFilter(Direction.NORTH).is(Items.IRON_NUGGET) && player.getMainHandItem().getCount() == 5,
                    "a click on the Basin's filter slot at " + at + " left the filter " + filter.getFilter(Direction.NORTH) + " and the hand "
                            + player.getMainHandItem() + " (want the nugget as the filter and all 5 kept)");
            helper.assertTrue(com.voidreclaimer.machine.FilterHint.told(player), "the click that set the filter told nothing");
            helper.assertTrue(!com.voidreclaimer.machine.FilterHint.told(player), "it told twice");

            player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND, new BlockHitResult(at, Direction.NORTH, pos, false));
            helper.assertTrue(!com.voidreclaimer.machine.FilterHint.told(player), "a click that left the filter as it was told of a filter set");

            helper.assertTrue(com.voidreclaimer.machine.FilterHint.watch(player, pos, Direction.NORTH), "the Basin's filter was not watched");
            filter.setFilter(ItemStack.EMPTY);
            helper.assertTrue(!com.voidreclaimer.machine.FilterHint.told(player), "a filter that was cleared told of a filter set");
            helper.assertTrue(!com.voidreclaimer.machine.FilterHint.watch(player, pos.above(3), Direction.NORTH), "empty space was watched for a filter");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A pack's own block joins by the tag: the test pack names the Dropper, and a Dispenser beside it, in no tag, is not fed. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPackBlockInTheTagIsFedByClickToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.east(3), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.DROPPER.defaultBlockState(), 3);
            level.setBlock(pos.east(3), Blocks.DISPENSER.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);

            click(player, level, pos, new ItemStack(Items.IRON_NUGGET, 3));
            helper.assertTrue(held(level, pos) == 3 && player.getMainHandItem().isEmpty(), "the Dropper holds " + held(level, pos) + " of the 3 nuggets");
            click(player, level, pos.east(3), new ItemStack(Items.IRON_NUGGET, 3));
            helper.assertTrue(held(level, pos.east(3)) == 0, "a Dispenser, in no tag, was fed " + held(level, pos.east(3)));
            // A block's own list (ModTags.keptInHandAt): the test pack's kept_in_hand/minecraft/dropper names the stick.
            click(player, level, pos, new ItemStack(Items.STICK, 2));
            helper.assertTrue(held(level, pos) == 3 && player.getMainHandItem().getCount() == 2, "a stick, in the Dropper's own kept-in-hand tag, was fed: the Dropper holds "
                    + held(level, pos) + " (want 3)");
            player.closeContainer();
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A right-click with an item puts it on a Create belt (n1123d-belt-hand-feed), a real belt made as the Mechanical Belt item makes
     * one: the whole stack is on the belt and the hand is empty. The belt's own clicks stay: a dye and a shaft are never put on it
     * as items, and a sneaking click puts nothing on it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClickPutsTheHeldStackOnABelt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(687_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (int x = 0; x <= 3; x++) {
                level.setBlock(pos.east(x), Blocks.AIR.defaultBlockState(), 3);
            }
            var shaft = AllBlocks.SHAFT.getDefaultState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Z);
            level.setBlock(pos, shaft, 3);
            level.setBlock(pos.east(3), shaft, 3);
            com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem.createBelts(level, pos, pos.east(3));
            BlockPos middle = pos.east(1);
            helper.assertTrue(level.getBlockEntity(middle) instanceof com.simibubi.create.content.kinetics.belt.BeltBlockEntity, "no belt was made: " + level.getBlockState(middle));
            // A belt learns its length and its first block on its own first tick: until then it carries nothing and takes nothing.
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 1.5, pos.getY() + 1, pos.getZ() + 0.5);

                player.setShiftKeyDown(true);
                clickTop(player, level, middle, new ItemStack(Items.IRON_NUGGET, 5));
                player.setShiftKeyDown(false);
                helper.assertTrue(onBelt(level, middle).isEmpty() && player.getMainHandItem().getCount() == 5, "a sneaking click put " + onBelt(level, middle) + " on the belt");

                clickTop(player, level, middle, new ItemStack(Items.IRON_NUGGET, 5));
                helper.assertTrue(player.getMainHandItem().isEmpty(), "a click with 5 nuggets on the belt left the hand holding " + player.getMainHandItem());
                // The belt takes what it is given into its row on its own next tick.
                helper.runAfterDelay(4, () -> {
                    helper.assertTrue(onBelt(level, middle).equals(java.util.List.of("5 iron_nugget")),
                            "a click with 5 nuggets on the belt: the belt carries " + onBelt(level, middle) + " (want 5 iron_nugget)");
                    // A belt gives its handler to every face: a click on its underside feeds it too.
                    click(player, level, pos.east(2), Direction.DOWN, new ItemStack(Items.GOLD_NUGGET, 3));
                    helper.assertTrue(player.getMainHandItem().isEmpty(), "a click with 3 gold nuggets on the belt's underside left the hand holding " + player.getMainHandItem());
                    clickTop(player, level, pos.east(2), new ItemStack(Items.RED_DYE, 2));
                    clickTop(player, level, pos.east(2), new ItemStack(AllBlocks.SHAFT.asStack().getItem(), 2));
                    helper.runAfterDelay(4, () -> {
                        helper.assertTrue(onBelt(level, middle).equals(java.util.List.of("3 gold_nugget", "5 iron_nugget")),
                                "after a click on the underside, a dye and a shaft the belt carries " + onBelt(level, middle) + " (want 3 gold_nugget and 5 iron_nugget)");
                        for (int x = 0; x <= 3; x++) {
                            level.setBlock(pos.east(x), Blocks.AIR.defaultBlockState(), 3);
                        }
                        for (var dropped : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(6))) {
                            dropped.discard();
                        }
                        TestPlayers.remove(player);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A flying body's sneaking click sets a block against a belt (replay 2026-11-26, n1126d-sneak-place-on-belt): in flight Shift is
     * the down thruster and the sneak flag is never set, so the hand-feeding click laid the whole stack on the belt. With thrust down
     * held a block in hand is set on the belt's top and the belt carries nothing; an item that is no block is still laid on it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFlyingBodyHoldingThrustDownSetsABlockAgainstABelt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(687_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (int x = 0; x <= 3; x++) {
                level.setBlock(pos.east(x), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.east(x).above(), Blocks.AIR.defaultBlockState(), 3);
            }
            var shaft = AllBlocks.SHAFT.getDefaultState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Z);
            level.setBlock(pos, shaft, 3);
            level.setBlock(pos.east(3), shaft, 3);
            com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem.createBelts(level, pos, pos.east(3));
            BlockPos middle = pos.east(1);
            helper.runAfterDelay(5, () -> {
                // Off to the side, so the body is not in the way of the block it sets.
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 1.5, pos.getY() + 1, pos.getZ() + 3.5);
                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.of(false, false, false, false, false, true));
                helper.assertTrue(level.getBlockEntity(middle) instanceof com.simibubi.create.content.kinetics.belt.BeltBlockEntity, "no belt was made: " + level.getBlockState(middle));
                clickTop(player, level, middle, new ItemStack(Items.STONE, 2));
                boolean set = level.getBlockState(middle.above()).is(Blocks.STONE);
                int left = player.getMainHandItem().getCount();
                // A Create cogwheel too (replay finding 77, which was Create's own rule: no small cog beside a large one of its axis).
                clickTop(player, level, pos.east(3), new ItemStack(AllBlocks.COGWHEEL.asItem(), 2));
                boolean cogSet = AllBlocks.COGWHEEL.has(level.getBlockState(pos.east(3).above()));
                int cogsLeft = player.getMainHandItem().getCount();
                clickTop(player, level, pos.east(2), new ItemStack(Items.IRON_NUGGET, 5));
                boolean nuggetsGone = player.getMainHandItem().isEmpty();
                // And against the belt's side, as a line's drive cog is set in play: the body on that side of the belt.
                BlockPos beside = middle.north();
                level.setBlock(beside, Blocks.AIR.defaultBlockState(), 3);
                player.setPos(pos.getX() + 1.5, pos.getY() + 1, pos.getZ() - 2.5);
                click(player, level, middle, Direction.NORTH, new ItemStack(AllBlocks.COGWHEEL.asItem(), 2));
                String besideState = level.getBlockState(beside).toString();
                boolean sideCogSet = AllBlocks.COGWHEEL.has(level.getBlockState(beside));
                int sideCogsLeft = player.getMainHandItem().getCount();
                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                helper.runAfterDelay(4, () -> {
                    java.util.List<String> carried = onBelt(level, middle);
                    for (int x = 0; x <= 3; x++) {
                        level.setBlock(pos.east(x).above(), Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos.east(x), Blocks.AIR.defaultBlockState(), 3);
                    }
                    level.setBlock(beside, Blocks.AIR.defaultBlockState(), 3);
                    for (var dropped : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(6))) {
                        dropped.discard();
                    }
                    TestPlayers.remove(player);
                    helper.assertTrue(set && left == 1, "thrust down held, a click with 2 stone on a belt's top: stone set " + set + ", " + left + " left in the hand (want set, 1 left)");
                    helper.assertTrue(cogSet && cogsLeft == 1, "thrust down held, a click with 2 cogwheels on a belt's top: cogwheel set " + cogSet + ", " + cogsLeft + " left in the hand (want set, 1 left)");
                    helper.assertTrue(nuggetsGone && carried.equals(java.util.List.of("5 iron_nugget")),
                            "thrust down held, a click with 5 nuggets: the belt carries " + carried + " (want 5 iron_nugget and no stone)");
                    helper.assertTrue(sideCogSet && sideCogsLeft == 1,
                            "thrust down held, a click with 2 cogwheels on a belt's north face: beside it stands " + besideState + ", " + sideCogsLeft
                                    + " left in the hand (want a cogwheel set, 1 left)");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A flying body's sneaking click sets a Create funnel on a chest as a sneaking player's does: in its putting-in mode (replay
     * finding 80, 2026-11-27). Create gives a funnel that mode only when its player sneaks, and a flying body never has the sneak
     * flag (Shift is thrust down): the funnel at a belt's end stood in its taking-out mode and the chest behind it caught nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFlyingBodyHoldingThrustDownSetsAFunnelThatPutsIn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(687_900, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
            level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() - 2.5, pos.getY() + 1, pos.getZ() - 2.5);
            player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.of(false, false, false, false, false, true));
            click(player, level, pos, Direction.WEST, new ItemStack(AllBlocks.ANDESITE_FUNNEL.asItem(), 2));
            var funnel = level.getBlockState(pos.west());
            int left = player.getMainHandItem().getCount();
            boolean sneakFlagLeft = player.isShiftKeyDown();
            player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
            level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.assertTrue(AllBlocks.ANDESITE_FUNNEL.has(funnel) && left == 1, "thrust down held, a click with 2 funnels on a chest's west face: " + funnel + ", " + left + " left in the hand (want a funnel set, 1 left)");
            helper.assertTrue(!funnel.getValue(com.simibubi.create.content.logistics.funnel.FunnelBlock.EXTRACTING) && funnel.getValue(com.simibubi.create.content.logistics.funnel.FunnelBlock.FACING) == Direction.WEST,
                    "thrust down held, a funnel set on a chest's west face: " + funnel + " (want facing west and putting in, extracting=false, as a sneaking player's)");
            helper.assertTrue(!sneakFlagLeft, "the sneak flag stayed set on the player after the click");
            helper.succeed();
        });
    }

    /** Everything the belt through {@code pos} carries, as "count item". */
    private static java.util.List<String> onBelt(ServerLevel level, BlockPos pos) {
        var belt = ((com.simibubi.create.content.kinetics.belt.BeltBlockEntity) level.getBlockEntity(pos)).getControllerBE();
        return belt.getInventory().getTransportedItems().stream()
                .map(carried -> carried.stack.getCount() + " " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(carried.stack.getItem()).getPath())
                .sorted().toList();
    }

    private static InteractionResult clickTop(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
        return click(player, level, pos, Direction.UP, stack);
    }

    private static InteractionResult click(ServerPlayer player, ServerLevel level, BlockPos pos, Direction face, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(face.getStepX() * 0.4, face.getStepY() * 0.4, face.getStepZ() * 0.4), face, pos, false);
        return player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
    }

    /**
     * A bucket pours into a Spout and an empty one fills from it, from below too; a second bucket the tank has no room for stays
     * full and wets nothing beside the Spout (n1122b-spout-bucket).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBucketFillsASpoutByHand(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, AllBlocks.SPOUT.getDefaultState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);

            click(player, level, pos, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(water(level, pos) == 1000, "the Spout holds " + water(level, pos) + " mB, not the bucket's 1000");
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the hand holds " + player.getMainHandItem() + ", not the emptied bucket");

            // The click has to end at the Spout: a click passed on makes the client use the bucket next, which empties it into the world.
            InteractionResult second = click(player, level, pos, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "a bucket the full Spout had no room for was emptied");
            helper.assertTrue(second == InteractionResult.FAIL, "a bucket the full Spout had no room for was passed on (" + second + "), to be emptied beside it");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            BlockHitResult below = new BlockHitResult(Vec3.atCenterOf(pos).add(0, -0.5, 0), Direction.DOWN, pos, false);
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, below);
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET) && water(level, pos) == 0,
                    "an empty bucket from below left " + water(level, pos) + " mB and holds " + player.getMainHandItem());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A bucket that does not fit a part-full Spout says why on the action bar, with the amounts, and so does one of another fluid and
     * an empty one with less than a bucket to take (n1123l-bucket-no-room). A click that moves fluid, and an empty bucket on an empty
     * Spout, say nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBucketThatDoesNotFitSaysWhy(GameTestHelper helper) {
        BlockPos pos = new BlockPos(688_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, AllBlocks.SPOUT.getDefaultState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            java.util.List<net.minecraft.network.protocol.Packet<?>> said = TestPlayers.recordPackets(player,
                    net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);

            click(player, level, pos, new ItemStack(Items.BUCKET));
            helper.assertTrue(said.isEmpty(), "an empty bucket on an empty Spout said " + lines(said));

            var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
            tank.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 140),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            click(player, level, pos, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET) && water(level, pos) == 140, "a bucket was poured onto 140 mB");
            helper.assertTrue(lines(said).equals("[message.void_reclaimer.pour.no_room 140 1,000]"), "a bucket with no room said " + lines(said));

            said.clear();
            click(player, level, pos, new ItemStack(Items.LAVA_BUCKET));
            helper.assertTrue(lines(said).equals("[message.void_reclaimer.pour.other_fluid Water]"), "a bucket of another fluid said " + lines(said));

            said.clear();
            click(player, level, pos, new ItemStack(Items.BUCKET));
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET) && water(level, pos) == 140, "an empty bucket took part of a bucket");
            helper.assertTrue(lines(said).equals("[message.void_reclaimer.pour.too_little 140 1,000]"), "an empty bucket on 140 mB said " + lines(said));

            said.clear();
            tank.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 860),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            click(player, level, pos, new ItemStack(Items.BUCKET));
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET) && said.isEmpty(), "a bucket that filled said " + lines(said));
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** The action bar lines in {@code packets}, each as its lang key and its arguments. */
    private static String lines(java.util.List<net.minecraft.network.protocol.Packet<?>> packets) {
        return packets.stream().map(packet -> {
            net.minecraft.network.protocol.game.ClientboundSystemChatPacket line = (net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet;
            if (!line.overlay()) {
                return "(in chat) " + line.content().getString();
            }
            net.minecraft.network.chat.Component text = line.content();
            if (!(text.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words)) {
                return text.getString();
            }
            return words.getKey() + java.util.Arrays.stream(words.getArgs())
                    .map(arg -> " " + (arg instanceof net.minecraft.network.chat.Component part ? part.getString() : arg)).collect(java.util.stream.Collectors.joining());
        }).toList().toString();
    }

    /**
     * A bucket pours into a Fluid Tank and an empty one fills from it, through the upper block of a tank two high as well: Create
     * itself takes a bucket there from a creative player only (n1123k-tank-bucket).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBucketFillsAFluidTankByHand(GameTestHelper helper) {
        BlockPos pos = new BlockPos(687_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, AllBlocks.FLUID_TANK.getDefaultState(), 3);
            level.setBlock(pos.above(), AllBlocks.FLUID_TANK.getDefaultState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
            // The two blocks join into one tank a few ticks after they are placed.
            helper.runAfterDelay(10, () -> {
                InteractionResult first = click(player, level, pos, Direction.NORTH, new ItemStack(Items.WATER_BUCKET));
                helper.assertTrue(water(level, pos) == 1000, "the tank holds " + water(level, pos) + " mB, not the bucket's 1000");
                helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the hand holds " + player.getMainHandItem() + ", not the emptied bucket");
                helper.assertTrue(first.consumesAction(), "the click was passed on (" + first + "), to be emptied beside the tank");

                click(player, level, pos.above(), Direction.NORTH, new ItemStack(Items.WATER_BUCKET));
                helper.assertTrue(water(level, pos) == 2000, "a bucket on the upper block left " + water(level, pos) + " mB in the tank, not 2000");

                click(player, level, pos.above(), Direction.NORTH, new ItemStack(Items.BUCKET));
                helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET) && water(level, pos) == 1000,
                        "an empty bucket left " + water(level, pos) + " mB and holds " + player.getMainHandItem());
                TestPlayers.remove(player);
                level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** A pack's own block joins by the tag: the test pack names the Electrolyzer, whose water tank a bucket then fills. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPackBlockInTheTagIsFilledByClickToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, com.voidreclaimer.registry.ModBlocks.ELECTROLYZER.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            click(player, level, pos, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(water(level, pos) == 1000 && player.getMainHandItem().is(Items.BUCKET),
                    "the Electrolyzer holds " + water(level, pos) + " mB and the hand " + player.getMainHandItem());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static int count(BasinBlockEntity basin) {
        int count = 0;
        for (int slot = 0; slot < basin.getInputInventory().getSlots(); slot++) {
            count += basin.getInputInventory().getStackInSlot(slot).getCount();
        }
        return count;
    }

    private static int held(ServerLevel level, BlockPos pos) {
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        int count = 0;
        for (int slot = 0; items != null && slot < items.getSlots(); slot++) {
            count += items.getStackInSlot(slot).getCount();
        }
        return count;
    }

    private static int water(ServerLevel level, BlockPos pos) {
        IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        int amount = 0;
        for (int tank = 0; fluids != null && tank < fluids.getTanks(); tank++) {
            if (fluids.getFluidInTank(tank).is(Fluids.WATER)) {
                amount += fluids.getFluidInTank(tank).getAmount();
            }
        }
        return amount;
    }

    /** A click on the block's north face with {@code stack} in the main hand, through the server's own path for a player's click. */
    static InteractionResult click(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, -0.5), Direction.NORTH, pos, false);
        return player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
    }
}
