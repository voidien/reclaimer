package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.AirlockCycle;
import com.voidreclaimer.hull.AirlockPanelBlockEntity;
import com.voidreclaimer.hull.AirlockRoom;
import com.voidreclaimer.hull.FacePieceBlock;
import com.voidreclaimer.hull.HullDoors;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.HullHatchBlock;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.registry.ModBlocks;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Airlock Panel: only one door of its room stands open, whoever opens them. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class AirlockGameTests {
    /** Ticks in which any cycle is over: the doors' slowest slide shut, the pause, and a look or two. */
    private static final int CYCLE = 60;

    private record Do(int after, Runnable what) {}

    private static void run(GameTestHelper helper, Iterator<Do> steps) {
        if (steps.hasNext()) {
            Do step = steps.next();
            helper.runAfterDelay(step.after(), () -> {
                step.what().run();
                run(helper, steps);
            });
        } else {
            helper.succeed();
        }
    }

    private static String key(Component message) {
        return message != null && message.getContents() instanceof TranslatableContents text ? text.getKey().substring("message.void_reclaimer.airlock_panel.".length()) : "none";
    }

    /**
     * A press opens the door by the panel, a second shuts it and opens the other, and never do both stand open. A hand that opens the shut one
     * gets it, after the open one is shut. Redstone at a door holds it: the other can't be opened. A hole in the wall, or one door alone, is no
     * airlock.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void onlyOneDoorOfAnAirlockStandsOpen(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_799_000, 80, 0);
        AtomicInteger both = new AtomicInteger();
        java.util.concurrent.atomic.AtomicBoolean built = new java.util.concurrent.atomic.AtomicBoolean();
        // Set up before anything waits: it adds an entry for every tick of the test, which from inside a waiting callback breaks the server's own walk of them.
        helper.onEachTick(() -> {
            if (built.get()) {
                ServerLevel level = TestPlayers.deepSpace(helper);
                both.addAndGet(HullDoors.isOpen(level, floor.west()) && HullDoors.isOpen(level, floor.east(3)) ? 1 : 0);
            }
        });
        TestAreas.inEntityTickingArea(helper, floor.east(), 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, floor.getX() + 1.5, floor.getY() + 0.2, floor.getZ() + 0.5);
            BlockPos at = AirlockRooms.build(level, floor);
            BlockPos west = floor.west();
            BlockPos east = floor.east(3);
            AirlockPanelBlockEntity panel = (AirlockPanelBlockEntity) level.getBlockEntity(at);
            built.set(true);
            Runnable press = () -> level.getBlockState(at).useWithoutItem(level, player, new BlockHitResult(at.getCenter(), Direction.SOUTH, at, false));
            java.util.function.BiConsumer<String, List<Object>> now = (when, want) -> {
                List<Object> is = List.of(HullDoors.isOpen(level, west), HullDoors.isOpen(level, east), panel.look());
                helper.assertTrue(is.equals(want), when + ", west open, east open and the lamp are " + is + ", not " + want);
            };
            run(helper, List.of(
                    new Do(5, () -> {
                        helper.assertTrue(panel.ways() == 2, "the panel finds " + panel.ways() + " doors");
                        now.accept("built", List.of(false, false, AirlockCycle.Look.READY));
                        press.run();
                    }),
                    new Do(CYCLE, () -> {
                        now.accept("after a press", List.of(true, false, AirlockCycle.Look.READY));
                        press.run();
                    }),
                    new Do(10, () -> now.accept("in the pause", List.of(false, false, AirlockCycle.Look.CYCLING))),
                    new Do(CYCLE, () -> {
                        now.accept("after a second press", List.of(false, true, AirlockCycle.Look.READY));
                        helper.assertTrue(both.get() == 0, "both doors stood open for " + both.get() + " ticks of two presses");
                        HullDoors.setOpen(level, west, true);
                    }),
                    new Do(6, () -> now.accept("a hand on the other door", List.of(false, false, AirlockCycle.Look.CYCLING))),
                    new Do(CYCLE, () -> {
                        now.accept("after a hand on the other door", List.of(true, false, AirlockCycle.Look.READY));
                        helper.assertTrue(both.get() <= AirlockPanelBlockEntity.EVERY, "both doors stood open for " + both.get() + " ticks after a hand");
                        level.setBlock(west.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                        helper.assertTrue(key(panel.press()).equals("held"), "a press while redstone holds a door says " + key(panel.press()));
                        HullDoors.setOpen(level, east, true);
                    }),
                    new Do(6, () -> {
                        now.accept("held by redstone", List.of(true, false, AirlockCycle.Look.HELD));
                        level.removeBlock(west.west(), false);
                    }),
                    new Do(6, () -> {
                        now.accept("let go", List.of(false, false, AirlockCycle.Look.READY));
                        level.removeBlock(floor.offset(1, 2, 0), false);
                        helper.assertTrue(key(panel.press()).equals("not_closed"), "with a hole in the roof a press says " + key(panel.press()));
                    }),
                    new Do(6, () -> {
                        now.accept("with a hole in the roof", List.of(false, false, AirlockCycle.Look.OFF));
                        level.setBlock(floor.offset(1, 2, 0), ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState(), 3);
                        level.setBlock(east, ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState(), 3);
                        level.setBlock(east.above(), ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState(), 3);
                        helper.assertTrue(key(panel.press()).equals("few_doors"), "with one door a press says " + key(panel.press()));
                        TestPlayers.remove(player);
                        AirlockRooms.clear(level, floor);
                    })).iterator());
        });
    }

    /**
     * The panel notices by itself what changes round it: a third door, then a hole. A door shut by a hand while redstone powers it can't be
     * opened, and a press or a script is told so. A cycle cut off by a restart goes on after it.
     */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void thePanelKeepsUpWithItsRoom(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_799_800, 80, 0);
        TestAreas.inEntityTickingArea(helper, floor.east(), 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos at = AirlockRooms.build(level, floor);
            BlockPos west = floor.west();
            BlockPos east = floor.east(3);
            BlockPos roof = floor.offset(1, 2, 0);
            BlockState plate = ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState();
            java.util.function.Supplier<AirlockPanelBlockEntity> panel = () -> (AirlockPanelBlockEntity) level.getBlockEntity(at);
            int look = 2 * AirlockPanelBlockEntity.SEARCH_EVERY;
            run(helper, List.of(
                    new Do(5, () -> {
                        helper.assertTrue(panel.get().next(), "a first cycle is refused");
                        // As a restart does: the block entity is saved in the middle of the cycle and another is made of it.
                        helper.runAfterDelay(4, () -> {
                            helper.assertTrue(panel.get().look() == AirlockCycle.Look.CYCLING, "saved while it is " + panel.get().look());
                            net.minecraft.nbt.CompoundTag saved = panel.get().saveWithFullMetadata(level.registryAccess());
                            level.removeBlockEntity(at);
                            level.setBlockEntity(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(at, level.getBlockState(at), saved, level.registryAccess()));
                        });
                    }),
                    new Do(CYCLE + 10, () -> {
                        helper.assertTrue(HullDoors.isOpen(level, west), "a cycle cut off by a restart did not go on");
                        level.setBlock(roof, ModBlocks.HULL_HATCH.get().defaultBlockState().setValue(HullHatchBlock.SIDE, Direction.DOWN), 3);
                    }),
                    new Do(look, () -> {
                        helper.assertTrue(panel.get().look() == AirlockCycle.Look.READY, "with a third door the lamp is " + panel.get().look());
                        HullDoors.setOpen(level, roof, true);
                    }),
                    new Do(CYCLE, () -> {
                        helper.assertTrue(HullDoors.isOpen(level, roof) && !HullDoors.isOpen(level, west), "the panel didn't notice a third door: it and the west one stand open");
                        level.setBlock(roof, plate, 3);
                        level.setBlock(west.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    }),
                    new Do(6, () -> {
                        BlockState door = level.getBlockState(west);
                        level.setBlock(west, door.setValue(net.minecraft.world.level.block.DoorBlock.OPEN, false), 2 | 16);
                        level.setBlock(west.above(), level.getBlockState(west.above()).setValue(net.minecraft.world.level.block.DoorBlock.OPEN, false), 2 | 16);
                        helper.assertTrue(HullDoors.isPowered(level, west) && !HullDoors.isOpen(level, west), "the west door is not held shut");
                    }),
                    new Do(6, () -> {
                        helper.assertTrue(!panel.get().open(0), "a script is told a door held shut opens");
                        helper.assertTrue(panel.get().open(1), "the other door is refused");
                    }),
                    new Do(CYCLE, () -> {
                        helper.assertTrue(HullDoors.isOpen(level, east), "the other door did not open");
                        helper.assertTrue(key(panel.get().press()).equals("held"), "a press with the other door held shut says nothing");
                        level.removeBlock(west.west(), false);
                        level.removeBlock(roof, false);
                    }),
                    new Do(look, () -> {
                        helper.assertTrue(panel.get().look() == AirlockCycle.Look.OFF, "with a hole in the roof nobody pressed, the lamp is " + panel.get().look());
                        AirlockRooms.clear(level, floor);
                    })).iterator());
        });
    }

    /** A signal that comes on at the panel is one press, however long it stays. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void redstoneAtThePanelIsOnePress(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_799_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, floor.east(), 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos at = AirlockRooms.build(level, floor);
            BlockPos west = floor.west();
            BlockPos east = floor.east(3);
            // In the roof over the panel, still a wall.
            level.setBlock(at.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            run(helper, List.of(
                    new Do(2 * CYCLE, () -> {
                        helper.assertTrue(HullDoors.isOpen(level, west) && !HullDoors.isOpen(level, east), "one signal opened west " + HullDoors.isOpen(level, west) + ", east " + HullDoors.isOpen(level, east));
                        level.setBlock(at.above(), ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState(), 3);
                    }),
                    new Do(CYCLE, () -> {
                        helper.assertTrue(HullDoors.isOpen(level, west), "a signal that goes off moved the doors");
                        AirlockRooms.clear(level, floor);
                    })).iterator());
        });
    }

    /**
     * The room is what a body could move through: past things on its walls and a slab on its floor, as far as walls, a pane among them. Two
     * leaves of a double door, and two Sliding Hatch doors that meet, are one door each; a hatch in the roof is a third.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anAirlocksRoomIsFoundRoundWhatStandsInIt(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_799_400, 80, 0);
        TestAreas.inLoadedArea(helper, floor.east(), 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 4, 2, 2);
            for (int z = 0; z < 2; z++) {
                AirlockRooms.door(level, floor.offset(-1, 0, z));
                for (int y = 0; y < 2; y++) {
                    level.setBlock(floor.offset(4, y, z), ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(SlidingHatchBlock.AXIS, Direction.Axis.X)
                            .setValue(SlidingHatchBlock.SLIDE, z == 0 ? Direction.NORTH : Direction.SOUTH), 3);
                }
                level.setBlock(floor.offset(1, 0, z), ModBlocks.DECK_GRATING_SLAB.get().defaultBlockState(), 3);
            }
            level.setBlock(floor.offset(2, 0, 0), ModBlocks.CABLE_TRAY.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.SOUTH), 3);
            level.setBlock(floor.offset(2, 1, -1), Blocks.GLASS_PANE.defaultBlockState(), 3);
            for (Direction side : List.of(Direction.EAST, Direction.WEST)) {
                BlockPos pane = floor.offset(2, 1, -1);
                level.setBlock(pane, level.getBlockState(pane).setValue(side == Direction.EAST ? net.minecraft.world.level.block.CrossCollisionBlock.EAST : net.minecraft.world.level.block.CrossCollisionBlock.WEST, true), 2 | 16);
            }
            BlockPos panel = floor.above();
            level.setBlock(panel, ModBlocks.AIRLOCK_PANEL.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.SOUTH), 3);
            AirlockRoom.Found found = AirlockRoom.around(level, panel);
            helper.assertTrue(found.isAirlock() && found.ways().stream().map(List::size).toList().equals(List.of(2, 2)), "the room is " + found);
            helper.assertTrue(AirlockRoom.around(level, panel, 16).closed() && !AirlockRoom.around(level, panel, 15).closed(), "a room of 16 blocks is not closed within 16, or is within 15");
            helper.assertTrue(level.getBlockState(found.ways().get(0).get(0)).is(ModBlocks.PRESSURE_DOOR.get()), "the door nearest the panel is not the first: " + found);
            level.setBlock(floor.offset(2, 2, 1), ModBlocks.HULL_HATCH.get().defaultBlockState().setValue(HullHatchBlock.SIDE, Direction.DOWN), 3);
            helper.assertTrue(AirlockRoom.around(level, panel).ways().size() == 3, "with a hatch in the roof the room is " + AirlockRoom.around(level, panel));
            level.setBlock(floor.offset(3, 0, 2), ModBlocks.DECK_GRATING_SLAB.get().defaultBlockState(), 3);
            helper.assertTrue(!AirlockRoom.around(level, panel).closed(), "half a wall closes the room");
            AirlockRooms.clear(level, floor);
            // A passage one block wide: the only way to the hatch in its roof is the block whose far wall a radiator lines.
            AirlockRooms.shell(level, floor, 3, 1, 1);
            level.setBlock(floor.west(), ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(SlidingHatchBlock.AXIS, Direction.Axis.X), 3);
            level.setBlock(floor.offset(2, 1, 0), ModBlocks.HULL_HATCH.get().defaultBlockState().setValue(HullHatchBlock.SIDE, Direction.DOWN), 3);
            level.setBlock(floor.offset(2, 0, 0), ModBlocks.RADIATOR_PANEL.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.WEST), 3);
            level.setBlock(floor, ModBlocks.AIRLOCK_PANEL.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.SOUTH), 3);
            helper.assertTrue(level.getBlockState(floor.offset(2, 0, 0)).is(ModBlocks.RADIATOR_PANEL.get()), "the radiator does not stand");
            helper.assertTrue(AirlockRoom.around(level, floor).isAirlock(), "past a radiator on the end wall the room is " + AirlockRoom.around(level, floor));
            AirlockRooms.clear(level, floor);
            helper.succeed();
        });
    }

    /** A Blast Door is a Sliding Hatch of its own kind: beside one it stays its own door, and shut it is ten sixteenths thick. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBlastDoorJoinsOnlyItsKind(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_799_600, 80, 0);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (int x = 0; x < 4; x++) {
                BlockState kind = (x < 2 ? ModBlocks.BLAST_DOOR : ModBlocks.SLIDING_HATCH).get().defaultBlockState();
                level.setBlock(at.east(x), kind.setValue(SlidingHatchBlock.AXIS, Direction.Axis.Z).setValue(SlidingHatchBlock.SLIDE, Direction.EAST), 3);
            }
            var shape = level.getBlockState(at).getCollisionShape(level, at).bounds();
            helper.assertTrue(shape.getZsize() == 10 / 16.0 && shape.getXsize() == 1, "a shut Blast Door is " + shape);
            HullDoors.setOpen(level, at, true);
            List<Boolean> open = java.util.stream.IntStream.range(0, 4).mapToObj(x -> HullDoors.isOpen(level, at.east(x))).toList();
            helper.assertTrue(open.equals(List.of(true, true, false, false)) && level.getBlockState(at).getCollisionShape(level, at).isEmpty(), "opened, the row is " + open);
            for (int x = 0; x < 4; x++) {
                level.removeBlock(at.east(x), false);
            }
            helper.succeed();
        });
    }
}
