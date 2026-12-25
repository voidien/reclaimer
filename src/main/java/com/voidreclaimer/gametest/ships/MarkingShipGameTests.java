package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingBlock;
import com.voidreclaimer.hull.MarkingBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Markings aboard a station: they come along with their look, and turn with it. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class MarkingShipGameTests {
    private MarkingShipGameTests() {}

    /** A landing circle on a wall aboard a station set down a quarter turn on is still one circle, in its colour, on the wall it was on. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLandingCircleTurnsWithItsVessel(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_635_000, 200, 0);
        String name = "Marking " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var server = level.getServer();
            var result = StationRigs.anchorStation(server, level, anchor, name, StationRigs.DECK, (space, deck) -> {
                for (int i = 0; i < 4; i++) {
                    BlockPos wall = deck.above(1 + i / 2).east(i % 2);
                    space.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
                    space.setBlock(wall.south(), ModBlocks.MARKING.get().defaultBlockState().setValue(MarkingBlock.FACING, Direction.SOUTH).setValue(MarkingBlock.TURN, 2), 3);
                    if (space.getBlockEntity(wall.south()) instanceof MarkingBlockEntity marking) {
                        marking.show(Marking.BUILT_IN.get("landing_circle"));
                        marking.dye(DyeColor.ORANGE);
                    }
                }
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            helper.runAfterDelay(5, () -> {
                var aboard = StationRigs.anchorOf(level, name);
                var ship = com.voidreclaimer.ship.Ships.shipAt(level, aboard.getBlockPos());
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of((dev.ryanhcode.sable.sublevel.ServerSubLevel) ship)
                        .teleport(new Vector3d(ship.logicalPose().position()), new Quaterniond().rotateY(Math.PI / 2));
                helper.runAfterDelay(5, () -> {
                    BlockPos plot = aboard.getBlockPos().south(2).above();
                    boolean there = level.getBlockState(plot).is(ModBlocks.MARKING.get());
                    BlockPos spot = BlockPos.containing(ship.logicalPose().transformPosition(Vec3.atCenterOf(plot)));
                    var down = there ? StationAssembly.disassemble(aboard) : null;
                    if (down != StationAssembly.Result.DISASSEMBLED) {
                        StationRigs.remove(server, level, anchor, name);
                    }
                    helper.assertTrue(there, "no marking aboard at " + plot);
                    helper.assertTrue(down == StationAssembly.Result.DISASSEMBLED, "setting down said " + down);
                    helper.runAfterDelay(5, () -> {
                        try {
                            MarkingGameTests.assertCircle(helper, level, spot, 2);
                            var state = level.getBlockState(spot);
                            helper.assertTrue(state.getValue(MarkingBlock.FACING) == Direction.EAST && MarkingBlock.side(state, 0) == Direction.UP
                                    && level.getBlockState(spot.west()).is(Blocks.STONE), "a quarter turn on it is " + state);
                            helper.assertTrue(level.getBlockEntity(spot) instanceof MarkingBlockEntity marking && marking.color() == DyeColor.ORANGE, "it lost its colour");
                        } finally {
                            AeronauticsGameTests.clearArea(server, level, anchor);
                        }
                        helper.succeed();
                    });
                });
            });
        });
    }
}
