package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.launch.LaunchComplex;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.launch.LaunchPad;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The launch complex: a Launch Controller facing south with a ring of Scaffold around a 15 x 15 pad. Each test has its
 * controller at chunk-local x 8 so the whole pad lies in one force-loaded chunk.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LaunchComplexGameTests {
    private LaunchComplexGameTests() {}

    private static final int Y = 80;
    private static final Direction FACING = Direction.SOUTH;
    /** Create's own tick eats a tick or two around a speed change. */
    private static final int SLACK = 4;

    /** Create's periodic check resets the speed of a source-less block about every 60 ticks, which costs a tick each time. */
    private static int slack(int ticks) {
        return SLACK + ticks / 30;
    }

    private interface Test {
        void run(ServerLevel level, BlockPos pos);
    }

    private static void inArea(GameTestHelper helper, int x, Test test) {
        BlockPos pos = new BlockPos(x, Y, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, pos);
            test.run(level, pos);
        });
    }

    /** Empties the pad's footprint and the layer above it (the world persists between runs). */
    private static void clear(ServerLevel level, BlockPos pos) {
        for (int across = -LaunchPad.HALF; across <= LaunchPad.HALF; across++) {
            for (int forward = 0; forward < LaunchPad.SIZE; forward++) {
                BlockPos cell = LaunchPad.cell(pos, FACING, across, forward);
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(cell.above(), Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    private static LaunchControllerBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, FACING), 3);
        return (LaunchControllerBlockEntity) level.getBlockEntity(pos);
    }

    private static void ring(ServerLevel level, BlockPos pos, Block block) {
        for (BlockPos cell : LaunchPad.ring(pos, FACING)) {
            level.setBlock(cell, block.defaultBlockState(), 3);
        }
    }

    private static int padBlocks(ServerLevel level, BlockPos pos) {
        int count = 0;
        for (BlockPos cell : LaunchPad.interior(pos, FACING)) {
            if (level.getBlockState(cell).is(ModBlocks.LAUNCH_PAD.get())) {
                count++;
            }
        }
        return count;
    }

    /** A controller with a complete Scaffold ring, assembled. */
    private static LaunchControllerBlockEntity build(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        LaunchControllerBlockEntity controller = place(level, pos);
        ring(level, pos, ModBlocks.SCAFFOLD.get());
        LaunchComplex.Result result = LaunchComplex.assemble(controller);
        helper.assertTrue(result == LaunchComplex.Result.ASSEMBLED, "assembly: " + result);
        controller.tick();
        return controller;
    }

    private static void spin(LaunchControllerBlockEntity controller, float rpm, int ticks) {
        for (int i = 0; i < ticks; i++) {
            controller.setSpeed(rpm);
            controller.tick();
        }
    }

    private static IItemHandler items(ServerLevel level, BlockPos pos) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
    }

    private static void resetDyson(ServerLevel level) {
        Dyson.set(level.getServer(), DysonSphereData.createDefault());
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompleteRingAssemblesAndFillsThePad(GameTestHelper helper) {
        inArea(helper, 89_000, (level, pos) -> {
            LaunchControllerBlockEntity controller = place(level, pos);
            ring(level, pos, ModBlocks.PORTAL_FRAME.get());
            helper.assertTrue(LaunchComplex.assemble(controller) == LaunchComplex.Result.ASSEMBLED, "a Portal Frame ring did not assemble");
            helper.assertTrue(controller.assembled(), "controller not marked assembled");
            helper.assertTrue(padBlocks(level, pos) == (LaunchPad.SIZE - 2) * (LaunchPad.SIZE - 2), "pad blocks: " + padBlocks(level, pos));
            helper.assertTrue(level.getBlockState(LaunchPad.centre(pos, FACING)).isSolid(), "the pad is not solid");
            helper.assertTrue(LaunchComplex.assemble(controller) == LaunchComplex.Result.ALREADY_ASSEMBLED, "assembled twice");

            helper.assertTrue(LaunchComplex.disassemble(controller) == LaunchComplex.Result.DISASSEMBLED, "did not set down");
            helper.assertTrue(!controller.assembled() && padBlocks(level, pos) == 0, "pad blocks left: " + padBlocks(level, pos));
            helper.assertTrue(LaunchComplex.disassemble(controller) == LaunchComplex.Result.NOT_ASSEMBLED, "set down twice");
            helper.succeed();
        });
    }

    /**
     * Which aims make a Shift press in flight the sneak and not thrust down ({@code client/input/ShiftThrust}): an empty hand at a block a sneaking
     * click is for, and the Plate Carver at any block. A block in hand, or an empty hand at a plain hull, still flies down.
     */
    @GameTest(template = "empty")
    public static void anEmptyHandAtAStationAnchorSneaksAndDoesNotDive(GameTestHelper helper) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var anchor = ModBlocks.STATION_ANCHOR.get().defaultBlockState();
        var hull = ModBlocks.HULL_PLATING.get().defaultBlockState();
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
        helper.assertTrue(com.voidreclaimer.flight.FlightSneakUse.sneakClicks(player, anchor), "an empty hand at a Station Anchor flies down");
        helper.assertTrue(!com.voidreclaimer.flight.FlightSneakUse.sneakClicks(player, hull), "an empty hand at a hull plate does not fly down");
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModBlocks.HULL_PLATING.get()));
        helper.assertTrue(!com.voidreclaimer.flight.FlightSneakUse.sneakClicks(player, anchor), "a plate in hand at a Station Anchor does not fly down");
        player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.PLATE_CARVER.get()));
        helper.assertTrue(com.voidreclaimer.flight.FlightSneakUse.sneakClicks(player, hull), "a Plate Carver at a hull plate flies down");
        helper.succeed();
    }

    /**
     * A flying body cannot sneak (Shift is its down thruster and the client clears the sneak), so the Launch Controller's empty-hand
     * sneaking use never reached it (replay finding 68; the owner's answer of 2026-11-26, n1126b-sneak-use-in-flight). With the thrust-down
     * key held and an empty hand, a use on a block in {@code #void_reclaimer:sneak_use} is its sneaking use: the pad assembles, and the
     * same use again sets it down. With no key held nothing happens, and a block in hand is still set against it, not used on it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFlyingBodyHoldingThrustDownSneakUsesTheController(GameTestHelper helper) {
        inArea(helper, 89_516, (level, pos) -> {
            LaunchControllerBlockEntity controller = place(level, pos);
            ring(level, pos, ModBlocks.SCAFFOLD.get());
            helper.assertTrue(level.getBlockState(pos).is(ModBlocks.SNEAK_USE), "the Launch Controller is not in #void_reclaimer:sneak_use");
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5);
            var top = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
            var down = com.voidreclaimer.flight.FlightInput.of(false, false, false, false, false, true);
            try {
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                player.gameMode.useItemOn(player, level, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, top);
                helper.assertTrue(!controller.assembled(), "with no key held an empty-hand use assembled the pad");

                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, down);
                player.gameMode.useItemOn(player, level, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, top);
                helper.assertTrue(controller.assembled(), "thrust down held, the empty-hand use did not assemble the pad");
                helper.assertTrue(!player.isShiftKeyDown(), "the sneak was left set after the use");

                net.minecraft.world.item.ItemStack stone = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 2);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stone);
                // Against the face away from the pad: the player stands over the controller's top.
                BlockPos behind = pos.relative(FACING.getOpposite());
                level.setBlock(behind, Blocks.AIR.defaultBlockState(), 3);
                var back = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos).relative(FACING.getOpposite(), 0.5),
                        FACING.getOpposite(), pos, false);
                player.gameMode.useItemOn(player, level, stone, net.minecraft.world.InteractionHand.MAIN_HAND, back);
                helper.assertTrue(controller.assembled(), "a block in hand set the pad down");
                helper.assertTrue(level.getBlockState(behind).is(Blocks.STONE), "a block in hand was not set against the controller: " + level.getBlockState(behind));
                level.setBlock(behind, Blocks.AIR.defaultBlockState(), 3);

                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                player.gameMode.useItemOn(player, level, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, top);
                helper.assertTrue(!controller.assembled(), "thrust down held, a second empty-hand use did not set the pad down");
            } finally {
                player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                level.setBlock(pos.relative(FACING.getOpposite()), Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * Row n1126b-controller-faces-pad (replay finding 67): a controller set into a line of ring blocks by a player looking along the line
     * turns across it, to the side the player looks toward more, and until it is assembled its goggle lines name the side its pad is on.
     * With no ring beside it, it faces the way the player looks, as before.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aControllerSetIntoARingLineFacesItsPad(GameTestHelper helper) {
        inArea(helper, 89_548, (level, pos) -> {
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() - 2.5, pos.getY(), pos.getZ() + 0.5);
            try {
                level.setBlock(pos.west(), ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);
                level.setBlock(pos.east(), ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);
                // Looking east along the line, and a little north (yaw -90 is east, 180 is north).
                player.setYRot(-100f);
                player.setYHeadRot(-100f);
                player.setXRot(0f);
                var face = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos.west()).add(0.5, 0, 0), Direction.EAST, pos.west(), false);
                net.minecraft.world.item.ItemStack item = new net.minecraft.world.item.ItemStack(ModBlocks.LAUNCH_CONTROLLER.get(), 2);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item);
                player.gameMode.useItemOn(player, level, item, net.minecraft.world.InteractionHand.MAIN_HAND, face);
                helper.assertTrue(level.getBlockEntity(pos) instanceof LaunchControllerBlockEntity, "the controller was not set: " + level.getBlockState(pos));
                LaunchControllerBlockEntity controller = (LaunchControllerBlockEntity) level.getBlockEntity(pos);
                helper.assertTrue(controller.facing() == Direction.NORTH, "set into an east-west ring line looking east and a little north, it faces " + controller.facing());
                java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
                controller.addMachineLines(lines);
                helper.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                        && words.getKey().equals("goggles.void_reclaimer.launch.pad.north")), "no goggle line names the pad's side: " + lines);

                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                player.gameMode.useItemOn(player, level, item, net.minecraft.world.InteractionHand.MAIN_HAND, face);
                controller = (LaunchControllerBlockEntity) level.getBlockEntity(pos);
                helper.assertTrue(controller != null && controller.facing() == Direction.EAST, "with one ring block beside it, it should face the look, east: "
                        + (controller == null ? "not set" : controller.facing()));
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A payload clicked on a Launch Pad block loads the controller (n1123c-pad-click-loads): the stack leaves the hand and is in the
     * controller. A sneaking click and another item are left alone.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPayloadClickedOnThePadLoadsTheController(GameTestHelper helper) {
        inArea(helper, 89_452, (level, pos) -> {
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            BlockPos far = LaunchPad.cell(pos, FACING, -4, 9);
            var player = TestPlayers.survivalInDeepSpace(helper, far.getX() + 0.5, far.getY() + 1, far.getZ() + 0.5);
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(far).add(0, 0.5, 0), Direction.UP, far, false);
            ItemStack payloads = new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get(), 3);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, payloads);
            player.setShiftKeyDown(true);
            player.gameMode.useItemOn(player, level, payloads, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            player.setShiftKeyDown(false);
            helper.assertTrue(controller.firstPayloadSlot() < 0 && player.getMainHandItem().getCount() == 3, "a sneaking click loaded the controller");
            player.gameMode.useItemOn(player, level, payloads, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(player.getMainHandItem().isEmpty() && controller.inventory().getStackInSlot(0).getCount() == 3,
                    "a payload clicked on the pad at " + far + ": the hand holds " + player.getMainHandItem() + ", the controller "
                            + controller.inventory().getStackInSlot(0) + " (want 3 payloads in the controller)");
            ItemStack sticks = new ItemStack(Items.STICK, 2);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sticks);
            player.gameMode.useItemOn(player, level, sticks, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(player.getMainHandItem().getCount() == 2, "sticks clicked on the pad left the hand");
            TestPlayers.remove(player);
            controller.clearContent();
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    /**
     * The pad's edge passes payloads to the controller (n1123d-controller-belt-input): a ring block and a Launch Pad block of an
     * assembled complex give the controller's own handler, which takes a payload and refuses a stick; set down, the ring gives
     * none, and a frame block that is on no pad never did; a frame block a pack adds to the tag passes payloads too (the test pack's
     * Chiseled Tuff). A real Hopper on a ring block then moves its payload into the controller.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theRingPassesPayloadsToTheController(GameTestHelper helper) {
        inArea(helper, 89_484, (level, pos) -> {
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            BlockPos ringCell = LaunchPad.cell(pos, FACING, LaunchPad.HALF, 6);
            BlockPos padCell = LaunchPad.cell(pos, FACING, 2, 3);
            BlockPos loose = pos.above(3);
            level.setBlock(loose, ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);
            IItemHandler ring = items(level, ringCell);
            helper.assertTrue(ring != null && items(level, padCell) != null, "a ring block gives " + ring + " and a pad block " + items(level, padCell));
            helper.assertTrue(items(level, loose) == null, "a Scaffold block on no pad gives an item handler");
            helper.assertTrue(ring.insertItem(0, new ItemStack(Items.STICK), false).getCount() == 1, "the ring took a stick");
            helper.assertTrue(ring.insertItem(0, new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get()), false).isEmpty()
                    && controller.inventory().getStackInSlot(0).getCount() == 1, "a payload put into the ring is not in the controller: "
                    + controller.inventory().getStackInSlot(0));
            helper.assertTrue(ring.extractItem(0, 1, false).isEmpty(), "the ring gave a payload back");
            // A pack's frame block passes payloads as ours do: the test pack adds Chiseled Tuff to #void_reclaimer:launch_frame.
            BlockPos packCell = LaunchPad.cell(pos, FACING, -LaunchPad.HALF, 4);
            level.setBlock(packCell, Blocks.CHISELED_TUFF.defaultBlockState(), 3);
            helper.assertTrue(items(level, packCell) != null, "a ring block from a pack's #void_reclaimer:launch_frame gives no item handler");
            level.setBlock(packCell, ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);

            level.setBlock(ringCell.above(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(ringCell.above(), Blocks.HOPPER.defaultBlockState(), 3);
            ((net.minecraft.world.level.block.entity.HopperBlockEntity) level.getBlockEntity(ringCell.above()))
                    .setItem(0, new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get()));
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(controller.inventory().getStackInSlot(0).getCount() == 2,
                        "a Hopper on a ring block left the controller with " + controller.inventory().getStackInSlot(0) + " (want 2 payloads)");
                level.setBlock(ringCell.above(), Blocks.AIR.defaultBlockState(), 3);
                controller.clearContent();
                LaunchComplex.disassemble(controller);
                helper.assertTrue(items(level, ringCell) == null, "a ring block of a complex that was set down still gives an item handler");
                level.setBlock(loose, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGapOrAnObstacleRefusesAssembly(GameTestHelper helper) {
        inArea(helper, 89_032, (level, pos) -> {
            LaunchControllerBlockEntity controller = place(level, pos);
            ring(level, pos, ModBlocks.SCAFFOLD.get());
            BlockPos corner = LaunchPad.cell(pos, FACING, LaunchPad.HALF, LaunchPad.SIZE - 1);
            level.setBlock(corner, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(LaunchComplex.assemble(controller) == LaunchComplex.Result.RING_INCOMPLETE, "assembled with a gap");
            level.setBlock(corner, Blocks.DIRT.defaultBlockState(), 3);
            helper.assertTrue(LaunchComplex.assemble(controller) == LaunchComplex.Result.RING_INCOMPLETE, "dirt counted as frame");
            level.setBlock(corner, ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);

            BlockPos inside = LaunchPad.cell(pos, FACING, 2, 5);
            level.setBlock(inside, Blocks.STONE.defaultBlockState(), 3);
            helper.assertTrue(LaunchComplex.assemble(controller) == LaunchComplex.Result.BLOCKED, "assembled over a stone");
            helper.assertTrue(padBlocks(level, pos) == 0 && !controller.assembled(), "a refused assembly left pad blocks");
            level.setBlock(inside, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(LaunchComplex.assemble(controller) == LaunchComplex.Result.ASSEMBLED, "did not assemble once clear");
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenRingSetsThePadDownAndAMissingPadBlockGrowsBack(GameTestHelper helper) {
        inArea(helper, 89_064, (level, pos) -> {
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            BlockPos hole = LaunchPad.cell(pos, FACING, -3, 7);
            level.setBlock(hole, Blocks.AIR.defaultBlockState(), 3);
            spin(controller, 0, 25);
            helper.assertTrue(level.getBlockState(hole).is(ModBlocks.LAUNCH_PAD.get()), "the pad did not grow back");

            level.setBlock(LaunchPad.cell(pos, FACING, 0, LaunchPad.SIZE - 1), Blocks.AIR.defaultBlockState(), 3);
            spin(controller, 0, 25);
            helper.assertTrue(!controller.assembled(), "still assembled with a broken ring");
            helper.assertTrue(padBlocks(level, pos) == 0, "pad blocks left after the ring broke: " + padBlocks(level, pos));
            helper.succeed();
        });
    }

    private static java.util.List<net.minecraft.network.chat.contents.TranslatableContents> told(java.util.List<net.minecraft.network.protocol.Packet<?>> said,
                                                                                                   boolean overlay) {
        java.util.List<net.minecraft.network.chat.contents.TranslatableContents> lines = new java.util.ArrayList<>();
        for (net.minecraft.network.protocol.Packet<?> packet : said) {
            if (packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket line && line.overlay() == overlay
                    && line.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words) {
                lines.add(words);
            }
        }
        return lines;
    }

    /**
     * Row n1126g-pad-down-says-nothing (replay finding 76): a pad that sets itself down over a broken ring tells whoever is near, in the
     * chat, where its controller is and which cell is missing, and nobody farther off; and a sneak-use on a ring with a few blocks gone
     * names how many and the one nearest the player, where a ring barely begun still gets the shape.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPadThatSetsItselfDownSaysSoAndTheUseNamesTheMissingCell(GameTestHelper helper) {
        inArea(helper, 89_580, (level, pos) -> {
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            net.minecraft.server.level.ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5);
            net.minecraft.server.level.ServerPlayer far = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.5 + LaunchComplex.TELL_RANGE + 2, pos.getZ() + 0.5);
            var nearSaid = TestPlayers.recordPackets(near, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            var farSaid = TestPlayers.recordPackets(far, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            BlockPos farCorner = LaunchPad.cell(pos, FACING, LaunchPad.HALF, LaunchPad.SIZE - 1);
            BlockPos beside = LaunchPad.cell(pos, FACING, 1, 0);
            try {
                spin(controller, 0, 25);
                helper.assertTrue(told(nearSaid, false).isEmpty(), "a whole pad said " + nearSaid);

                level.setBlock(farCorner, Blocks.AIR.defaultBlockState(), 3);
                spin(controller, 0, 25);
                helper.assertTrue(!controller.assembled(), "still assembled with a broken ring");
                var lines = told(nearSaid, false);
                helper.assertTrue(lines.size() == 1 && lines.get(0).getKey().equals("message.void_reclaimer.launch.set_itself_down")
                        && java.util.Arrays.equals(lines.get(0).getArgs(), new Object[] {pos.getX(), pos.getY(), pos.getZ(),
                                farCorner.getX(), farCorner.getY(), farCorner.getZ()}),
                        "the player beside a pad that set itself down was told " + nearSaid);
                helper.assertTrue(told(farSaid, false).isEmpty() && told(farSaid, true).isEmpty(), "a player out of hearing was told " + farSaid);
                spin(controller, 0, 45);
                helper.assertTrue(told(nearSaid, false).size() == 1, "a pad already down said it again: " + nearSaid);

                nearSaid.clear();
                LaunchComplex.toggle(controller, near);
                lines = told(nearSaid, true);
                helper.assertTrue(lines.size() == 1 && lines.get(0).getKey().equals("message.void_reclaimer.launch.ring_missing_one")
                        && java.util.Arrays.equals(lines.get(0).getArgs(), new Object[] {farCorner.getX(), farCorner.getY(), farCorner.getZ()}),
                        "one block gone, the use said " + nearSaid);

                level.setBlock(beside, Blocks.AIR.defaultBlockState(), 3);
                nearSaid.clear();
                LaunchComplex.toggle(controller, near);
                lines = told(nearSaid, true);
                helper.assertTrue(lines.size() == 1 && lines.get(0).getKey().equals("message.void_reclaimer.launch.ring_missing")
                        && java.util.Arrays.equals(lines.get(0).getArgs(), new Object[] {2, beside.getX(), beside.getY(), beside.getZ()}),
                        "two blocks gone, the nearer beside the player, the use said " + nearSaid);
                helper.assertTrue(!controller.assembled(), "assembled with two blocks gone");

                java.util.List<BlockPos> ring = LaunchPad.ring(pos, FACING);
                for (int i = 0; i < ring.size() / 2 + 1; i++) {
                    level.setBlock(ring.get(i), Blocks.AIR.defaultBlockState(), 3);
                }
                nearSaid.clear();
                LaunchComplex.toggle(controller, near);
                lines = told(nearSaid, true);
                helper.assertTrue(lines.size() == 1 && lines.get(0).getKey().equals("message.void_reclaimer.launch.ring_incomplete"),
                        "most of the ring gone, the use said " + nearSaid);

                ring(level, pos, ModBlocks.SCAFFOLD.get());
                nearSaid.clear();
                LaunchComplex.toggle(controller, near);
                lines = told(nearSaid, true);
                helper.assertTrue(controller.assembled() && lines.size() == 1 && lines.get(0).getKey().equals("message.void_reclaimer.launch.assembled"),
                        "the ring whole again, the use said " + nearSaid);
                LaunchComplex.disassemble(controller);
            } finally {
                TestPlayers.remove(near);
                TestPlayers.remove(far);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void breakingTheControllerSetsThePadDown(GameTestHelper helper) {
        // Looks for the dropped payload items: the chunk must tick entities first.
        BlockPos at = new BlockPos(89_096, Y, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, at);
            BlockPos pos = at;
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            controller.inventory().setStackInSlot(0, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 3));
            level.destroyBlock(pos, true);
            helper.assertTrue(padBlocks(level, pos) == 0, "pad blocks left after the controller broke: " + padBlocks(level, pos));
            helper.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(2),
                    item -> item.getItem().is(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get())).isEmpty(), "the payloads were not dropped");
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(2)).forEach(net.minecraft.world.entity.Entity::discard);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theComplexLaunchesPayloadsIntoTheDysonSphere(GameTestHelper helper) {
        inArea(helper, 89_128, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            IItemHandler items = items(level, pos);
            helper.assertTrue(items != null, "no item handler on the controller");
            helper.assertTrue(items.insertItem(0, new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get(), 2), false).isEmpty(), "satellites refused");
            helper.assertTrue(items.insertItem(1, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 1), false).isEmpty(), "truss refused");

            int slow = Config.MASS_DRIVER_SLOW_TICKS.get();
            spin(controller, Config.MASS_DRIVER_MIN_RPM.get(), slow - 5);
            helper.assertTrue(DysonSphereData.of(level.getServer()).satellites() == 0, "launched before the wind-up ended");
            spin(controller, Config.MASS_DRIVER_MIN_RPM.get(), 5 + slack(slow));
            DysonSphereData data = DysonSphereData.of(level.getServer());
            helper.assertTrue(data.satellites() == 1 && data.trusses() == 0, "first launch: " + data);
            spin(controller, Config.MASS_DRIVER_MIN_RPM.get(), slow + slack(slow));
            data = DysonSphereData.of(level.getServer());
            helper.assertTrue(data.satellites() == 2, "second launch: " + data);
            spin(controller, Config.MASS_DRIVER_MIN_RPM.get(), slow + slack(slow));
            data = DysonSphereData.of(level.getServer());
            helper.assertTrue(data.satellites() == 2 && data.trusses() == 1, "truss launch: " + data);
            helper.assertTrue(controller.launches() == 3, "launch count " + controller.launches());
            resetDyson(level);
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fasterRotationLaunchesFasterAndSlowRotationNever(GameTestHelper helper) {
        inArea(helper, 89_160, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            items(level, pos).insertItem(0, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 4), false);

            spin(controller, Config.MASS_DRIVER_MIN_RPM.get() - 1, 800);
            helper.assertTrue(DysonSphereData.of(level.getServer()).trusses() == 0, "launched below the minimum speed");

            int fast = Config.MASS_DRIVER_FAST_TICKS.get();
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), fast + SLACK);
            helper.assertTrue(DysonSphereData.of(level.getServer()).trusses() == 1, "fastest speed should launch every " + fast + " ticks");
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), 2 * (fast + SLACK));
            helper.assertTrue(DysonSphereData.of(level.getServer()).trusses() == 3, "two more launches expected, have " + DysonSphereData.of(level.getServer()).trusses());
            resetDyson(level);
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUnassembledOrSwitchedOffComplexDoesNothing(GameTestHelper helper) {
        inArea(helper, 89_192, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = place(level, pos);
            ring(level, pos, ModBlocks.SCAFFOLD.get());
            items(level, pos).insertItem(0, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 1), false);
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), 300);
            helper.assertTrue(DysonSphereData.of(level.getServer()).trusses() == 0, "fired before assembly");

            helper.assertTrue(LaunchComplex.assemble(controller) == LaunchComplex.Result.ASSEMBLED, "did not assemble");
            var toggle = Config.TOGGLES.get("massDriver");
            try {
                toggle.set(false);
                spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), 300);
                helper.assertTrue(DysonSphereData.of(level.getServer()).trusses() == 0, "fired while switched off");
            } finally {
                toggle.set(true);
            }
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), Config.MASS_DRIVER_FAST_TICKS.get() + SLACK);
            helper.assertTrue(DysonSphereData.of(level.getServer()).trusses() == 1, "did not fire once assembled and switched on");
            resetDyson(level);
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theControllerTakesOnlyPayloadsAndGivesNothingBack(GameTestHelper helper) {
        inArea(helper, 89_224, (level, pos) -> {
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            IItemHandler items = items(level, pos);
            helper.assertTrue(!items.insertItem(0, new ItemStack(Items.DIRT), false).isEmpty(), "dirt accepted");
            helper.assertTrue(items.insertItem(0, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 16), false).isEmpty(), "16 trusses refused");
            helper.assertTrue(items.insertItem(0, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 1), false).getCount() == 1, "a 17th truss fitted the slot");
            helper.assertTrue(items.extractItem(0, 1, false).isEmpty(), "automation extracted a payload");
            helper.assertTrue(controller.inventory().getStackInSlot(0).getCount() == 16, "payloads lost");
            controller.inventory().setStackInSlot(0, ItemStack.EMPTY);
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void launchEventCanChangeTheCounts(GameTestHelper helper) {
        inArea(helper, TestEventListeners.FIVE_TRUSS_DRIVER_X, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            items(level, pos).insertItem(0, new ItemStack(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get(), 1), false);
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), Config.MASS_DRIVER_FAST_TICKS.get() + SLACK);
            DysonSphereData data = DysonSphereData.of(level.getServer());
            helper.assertTrue(data.satellites() == 0 && data.trusses() == 5, "listener should turn the satellite into 5 trusses: " + data);
            resetDyson(level);
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    /**
     * CC events, PR 3: a computer listening to a Launch Controller gets vr_launch when its mass driver fires, with the payload and
     * what it counted for. Here with the controller's rig; the other CC event tests are in {@link CCPeripheralGameTests}.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aListeningComputerHearsALaunch(GameTestHelper helper) {
        inArea(helper, 89_420, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            CCPeripheralGameTests.Lookup lookup = CCPeripheralGameTests.Lookup.whole(level, pos);
            var beside = new CCPeripheralGameTests.TestComputer("bottom");
            var silent = new CCPeripheralGameTests.TestComputer("right");
            try {
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "listen")[0]) && Boolean.FALSE.equals(lookup.call(beside, "listen")[0]), "listen() answered wrongly");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            items(level, pos).insertItem(0, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 1), false);
            helper.assertTrue(beside.events.isEmpty(), "an event came before the launch: " + CCPeripheralGameTests.describe(beside));
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), Config.MASS_DRIVER_FAST_TICKS.get() + SLACK);
            helper.assertTrue(beside.events.size() == 1 && silent.events.isEmpty(), "the computers got " + CCPeripheralGameTests.describe(beside) + CCPeripheralGameTests.describe(silent));
            Object[] launch = beside.events.get(0);
            helper.assertTrue(launch.length == 5 && com.voidreclaimer.compat.cc.CCEventBridge.LAUNCH.equals(launch[0]) && "vr_launch".equals(launch[0]) && "bottom".equals(launch[1])
                    && launch[2] instanceof java.util.Map<?, ?> payload && "void_reclaimer:dyson_shell_truss_module".equals(payload.get("name"))
                    && Long.valueOf(0).equals(launch[3]) && Long.valueOf(1).equals(launch[4]), "the event reads " + CCPeripheralGameTests.describe(beside));
            try {
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "stopListening")[0]), "stopListening() did not answer true");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            resetDyson(level);
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    /**
     * A launch a listener cancels still uses its payload and is still a launch, and a computer listening to the controller is told of
     * it as counting for nothing: one vr_launch with the payload, 0 satellites and 0 trusses (CC events, PR 3).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void cancelledLaunchStillUsesThePayload(GameTestHelper helper) {
        inArea(helper, TestEventListeners.CANCELLED_DRIVER_X, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            var beside = new CCPeripheralGameTests.TestComputer("bottom");
            try {
                helper.assertTrue(Boolean.TRUE.equals(CCPeripheralGameTests.Lookup.whole(level, pos).call(beside, "listen")[0]), "listen() answered wrongly");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            items(level, pos).insertItem(0, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 1), false);
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), Config.MASS_DRIVER_FAST_TICKS.get() + SLACK);
            helper.assertTrue(DysonSphereData.of(level.getServer()).trusses() == 0, "a cancelled launch still counted");
            helper.assertTrue(controller.inventory().getStackInSlot(0).isEmpty(), "payload kept");
            helper.assertTrue(controller.launches() == 1, "a cancelled launch is still a launch: " + controller.launches());
            com.voidreclaimer.compat.cc.ListeningComputers.stop(level, pos, beside);
            Object[] launch = beside.events.size() == 1 ? beside.events.get(0) : null;
            helper.assertTrue(launch != null && launch.length == 5 && "vr_launch".equals(launch[0]) && "bottom".equals(launch[1])
                    && launch[2] instanceof java.util.Map<?, ?> payload && "void_reclaimer:dyson_shell_truss_module".equals(payload.get("name"))
                    && Long.valueOf(0).equals(launch[3]) && Long.valueOf(0).equals(launch[4]),
                    "a cancelled launch is told once, counting for nothing: " + CCPeripheralGameTests.describe(beside));
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    /** The renderer poses the model from the synced wind-up and launch time. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLaunchIsSyncedForTheRenderer(GameTestHelper helper) {
        inArea(helper, 89_352, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            helper.assertTrue(controller.lastLaunch() < 0, "a new controller remembers a launch");
            items(level, pos).insertItem(0, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 1), false);
            int fast = Config.MASS_DRIVER_FAST_TICKS.get();
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), fast / 2);
            net.minecraft.nbt.CompoundTag packet = controller.getUpdateTag(level.registryAccess());
            helper.assertTrue(packet.getFloat("progress") > 0.2f && packet.getFloat("progress") < 0.8f, "the client packet lacks the wind-up: " + packet);
            helper.assertTrue(!packet.contains("inventory"), "the client packet carries the inventory");
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), fast / 2 + SLACK);
            helper.assertTrue(controller.lastLaunch() == level.getGameTime(), "launch time " + controller.lastLaunch() + " vs " + level.getGameTime());
            helper.assertTrue(controller.getUpdateTag(level.registryAccess()).getLong("lastLaunch") == level.getGameTime(), "the client packet lacks the launch time");
            resetDyson(level);
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    /** What a client of this controller knows after its next update, read the way a client reads it (onDataPacket). */
    private static LaunchControllerBlockEntity clientCopy(ServerLevel level, BlockPos pos, LaunchControllerBlockEntity controller) {
        LaunchControllerBlockEntity client = new LaunchControllerBlockEntity(pos, level.getBlockState(pos));
        client.onDataPacket(null, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(controller), level.registryAccess());
        return client;
    }

    /** The launch rumble's state (launch-rumble): a client hears whether the pad winds up, and the wind-up and the last launch with it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClientIsToldWhetherThePadWindsUp(GameTestHelper helper) {
        inArea(helper, 88_900, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            float fastRpm = Config.MASS_DRIVER_FAST_RPM.get();
            spin(controller, fastRpm, SLACK);
            helper.assertTrue(!controller.winding() && !clientCopy(level, pos, controller).winding(), "an empty complex winds up");

            items(level, pos).insertItem(0, new ItemStack(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get(), 2), false);
            spin(controller, fastRpm, SLACK);
            helper.assertTrue(controller.winding(), "a loaded complex spun fast should wind up");
            LaunchControllerBlockEntity client = clientCopy(level, pos, controller);
            helper.assertTrue(client.winding(), "a client is not told the pad winds up");
            helper.assertTrue(client.progress() > 0f && client.progress() == controller.progress(),
                    "a client hears the wind-up " + client.progress() + ", the server has " + controller.progress());

            spin(controller, 0f, SLACK);
            helper.assertTrue(!controller.winding(), "a stopped shaft should stop the wind-up");
            helper.assertTrue(!clientCopy(level, pos, controller).winding(), "a client is not told the wind-up stopped");

            spin(controller, fastRpm, SLACK);
            helper.assertTrue(controller.winding(), "a shaft started again should wind up again");
            LaunchComplex.disassemble(controller);
            spin(controller, fastRpm, SLACK);
            helper.assertTrue(!controller.winding(), "a complex set down still winds up");
            resetDyson(level);
            helper.succeed();
        });
    }

    /**
     * The ring carries a launch's rumble too (rumble-ring, row n1209d-rumble-contact, "The ring too"): every frame block of an assembled
     * complex's ring, a pad block and the controller lead the client's rumble to the controller; a frame block off the pad leads nowhere,
     * and once the complex is set down neither does its ring or its controller.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theRingCarriesTheLaunchRumble(GameTestHelper helper) {
        inArea(helper, 89_800, (level, pos) -> {
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            java.util.List<BlockPos> ring = LaunchPad.ring(pos, FACING);
            for (BlockPos cell : ring) {
                helper.assertTrue(LaunchComplex.rumbleController(level, cell, level.getBlockState(cell)) == controller,
                        "the ring's " + level.getBlockState(cell) + " at " + cell + " carries no rumble");
            }
            helper.assertTrue(LaunchComplex.rumbleController(level, pos, level.getBlockState(pos)) == controller, "the controller carries no rumble");
            BlockPos pad = LaunchPad.interior(pos, FACING).stream().filter(cell -> level.getBlockState(cell).is(ModBlocks.LAUNCH_PAD.get())).findFirst().orElse(null);
            helper.assertTrue(pad != null && LaunchComplex.rumbleController(level, pad, level.getBlockState(pad)) == controller, "a pad block carries no rumble");
            BlockPos off = ring.get(0).above();
            level.setBlock(off, ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);
            helper.assertTrue(LaunchComplex.rumbleController(level, off, level.getBlockState(off)) == null, "a frame block off the pad carries the rumble");
            level.setBlock(off, Blocks.AIR.defaultBlockState(), 3);
            LaunchComplex.disassemble(controller);
            helper.assertTrue(LaunchComplex.rumbleController(level, ring.get(0), level.getBlockState(ring.get(0))) == null,
                    "a set-down complex's ring carries the rumble");
            helper.assertTrue(LaunchComplex.rumbleController(level, pos, level.getBlockState(pos)) == null, "a set-down controller carries the rumble");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void payloadTagsDecideWhatLaunches(GameTestHelper helper) {
        // The GameTest datapack adds an amethyst shard to #void_reclaimer:dyson/satellite_payloads: no code names it.
        inArea(helper, 89_320, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            helper.assertTrue(items(level, pos).insertItem(0, new ItemStack(Items.AMETHYST_SHARD, 1), false).isEmpty(), "tagged item refused");
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), Config.MASS_DRIVER_FAST_TICKS.get() + SLACK);
            helper.assertTrue(DysonSphereData.of(level.getServer()).satellites() == 1, "tagged item did not count as a satellite");
            resetDyson(level);
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }

    /** A Ruined Earth spot for a relay's Catcher: the relay notes only where it is, so nothing has to stand there. */
    private static final net.minecraft.core.GlobalPos EARTH_CATCHER = net.minecraft.core.GlobalPos.of(com.voidreclaimer.earth.RuinedEarth.DIMENSION, new BlockPos(89_708, 70, 0));

    /** A Cargo Railgun and a Railgun Catcher behind the controller, away from its pad, in deep space, and a relay that noted both through its own use. */
    private static ItemStack relayNotingBoth(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        BlockPos gun = pos.north(3);
        BlockPos catcher = pos.north(3).above(2);
        level.setBlock(gun, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
        level.setBlock(catcher, ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
        ItemStack relay = new ItemStack(com.voidreclaimer.registry.ModItems.CARGO_RELAY.get());
        var said = com.voidreclaimer.railgun.CargoRelayItem.note(level, relay, level.getBlockEntity(gun));
        helper.assertTrue(said.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents told && told.getKey().endsWith(".railgun"),
                "the railgun's note said " + said);
        said = com.voidreclaimer.railgun.CargoRelayItem.note(level, relay, level.getBlockEntity(catcher));
        helper.assertTrue(said.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents told && told.getKey().endsWith(".one_world"),
                "a Catcher in the railgun's own world said " + said);
        level.setBlock(gun, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(catcher, Blocks.AIR.defaultBlockState(), 3);
        return relay;
    }

    /** A relay with no link, or with its two ends in one world, is no payload: it stays in the hand, and the pad refuses it too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCargoRelayLaunchesOnlyWithARailgunAndACatcherInTwoWorlds(GameTestHelper helper) {
        inArea(helper, 89_644, (level, pos) -> {
            build(helper, level, pos);
            IItemHandler items = items(level, pos);
            ItemStack unlinked = new ItemStack(com.voidreclaimer.registry.ModItems.CARGO_RELAY.get());
            helper.assertTrue(items.insertItem(0, unlinked, false).getCount() == 1, "a relay with no link was taken");
            ItemStack oneWorld = relayNotingBoth(helper, level, pos);
            helper.assertTrue(items.insertItem(0, oneWorld, false).getCount() == 1, "a relay whose two ends are in one world was taken");
            helper.assertFalse(LaunchComplex.isPayload(oneWorld), "the pad would take a relay of one world");
            ItemStack twoWorlds = oneWorld.copy();
            twoWorlds.set(com.voidreclaimer.registry.ModDataComponents.CARGO_RELAY_LINK.get(),
                    twoWorlds.get(com.voidreclaimer.registry.ModDataComponents.CARGO_RELAY_LINK.get()).withCatcher(EARTH_CATCHER));
            helper.assertTrue(items.insertItem(0, twoWorlds, false).isEmpty(), "a relay linking two worlds was refused");
            LaunchComplex.disassemble((LaunchControllerBlockEntity) level.getBlockEntity(pos));
            helper.succeed();
        });
    }

    /** A Cargo Relay goes into orbit as a row of its own: the swarm's count, launches and tier stay as they were (n1207b-relay-swarm). */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLaunchedCargoRelayIsListedAndLeavesTheSwarmAlone(GameTestHelper helper) {
        inArea(helper, 89_676, (level, pos) -> {
            resetDyson(level);
            LaunchControllerBlockEntity controller = build(helper, level, pos);
            ItemStack relay = relayNotingBoth(helper, level, pos);
            var link = relay.get(com.voidreclaimer.registry.ModDataComponents.CARGO_RELAY_LINK.get()).withCatcher(EARTH_CATCHER);
            relay.set(com.voidreclaimer.registry.ModDataComponents.CARGO_RELAY_LINK.get(), link);
            var server = level.getServer();
            var before = com.voidreclaimer.railgun.CargoRelays.of(server).stream().filter(row -> row.links(link.railgun().orElseThrow(), EARTH_CATCHER)).toList();
            before.forEach(row -> com.voidreclaimer.railgun.CargoRelays.forget(server, row.id()));
            helper.assertTrue(items(level, pos).insertItem(0, relay, false).isEmpty(), "the linked relay was refused");
            long launchedAt = level.getGameTime();
            spin(controller, Config.MASS_DRIVER_FAST_RPM.get(), Config.MASS_DRIVER_FAST_TICKS.get() + SLACK);
            helper.assertTrue(controller.launches() == 1 && controller.firstPayloadSlot() < 0, "the relay did not launch: " + controller.launches() + " launches");
            var rows = com.voidreclaimer.railgun.CargoRelays.of(server).stream().filter(row -> row.links(link.railgun().orElseThrow(), EARTH_CATCHER)).toList();
            helper.assertTrue(rows.size() == 1, "the relay's rows: " + rows);
            var row = rows.get(0);
            helper.assertTrue(row.launchedAt() >= launchedAt && row.launchedAt() <= level.getGameTime(), "launched at " + row.launchedAt() + ", the test began at " + launchedAt);
            helper.assertTrue(row.lifeLeft() == com.voidreclaimer.railgun.CargoRelay.lifeAtLaunch(Config.RAILGUN_RELAY_LIFE_TICKS.get()), "life left " + row.lifeLeft());
            DysonSphereData data = DysonSphereData.of(server);
            helper.assertTrue(data.satellites() == 0 && data.trusses() == 0 && data.launched() == 0 && data.tier() == 0, "the swarm counted the relay: " + data);
            com.voidreclaimer.railgun.CargoRelays.forget(server, row.id());
            resetDyson(level);
            LaunchComplex.disassemble(controller);
            helper.succeed();
        });
    }
}
