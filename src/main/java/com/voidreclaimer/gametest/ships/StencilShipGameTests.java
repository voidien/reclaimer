package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.StenciledPlateBlock;
import com.voidreclaimer.hull.StenciledPlateBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Hull plates with painted sides aboard a station: they come along with their paint, weigh what they did, and turn with it. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class StencilShipGameTests {
    private StencilShipGameTests() {}

    /**
     * A landing circle painted on a wall aboard a station set down a quarter turn on is still one circle, in its colour, on the side that wall now shows, and
     * a letter painted on the floor aboard it lies turned as the floor does. Painting it changed the vessel's weight by nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPaintedHullTurnsWithItsVessel(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_893_000, 200, 0);
        String name = "Stencil " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var server = level.getServer();
            var result = StationRigs.anchorStation(server, level, anchor, name, StationRigs.DECK, (space, deck) -> {
                for (int i = 0; i < 4; i++) {
                    BlockPos wall = deck.above(1 + i / 2).east(i % 2);
                    space.setBlock(wall, ModBlocks.HULL.get("dark_hull_plating").block().get().defaultBlockState(), 3);
                    StenciledPlateBlock.paint(space, wall, Direction.SOUTH, Marking.LANDING_CIRCLE, Direction.NORTH);
                }
                if (space.getBlockEntity(deck.above()) instanceof StenciledPlateBlockEntity plate) {
                    plate.dye(Direction.SOUTH, DyeColor.ORANGE);
                }
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            helper.runAfterDelay(5, () -> {
                var aboard = StationRigs.anchorOf(level, name);
                var ship = com.voidreclaimer.ship.Ships.shipAt(level, aboard.getBlockPos());
                BlockPos wall = aboard.getBlockPos().south().above();
                double before = ((dev.ryanhcode.sable.sublevel.ServerSubLevel) ship).getMassTracker().getMass();
                BlockPos plain = wall.above(2);
                level.setBlock(plain, ModBlocks.HULL.get("hull_plating").block().get().defaultBlockState(), 3);
                double withPlain = ((dev.ryanhcode.sable.sublevel.ServerSubLevel) ship).getMassTracker().getMass();
                boolean painted = StenciledPlateBlock.paint(level, plain, Direction.UP, Marking.of("f"), Direction.NORTH);
                double withPainted = ((dev.ryanhcode.sable.sublevel.ServerSubLevel) ship).getMassTracker().getMass();
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of((dev.ryanhcode.sable.sublevel.ServerSubLevel) ship)
                        .teleport(new Vector3d(ship.logicalPose().position()), new Quaterniond().rotateY(Math.PI / 2));
                helper.runAfterDelay(5, () -> {
                    boolean there = level.getBlockEntity(wall) instanceof StenciledPlateBlockEntity;
                    BlockPos spot = BlockPos.containing(ship.logicalPose().transformPosition(Vec3.atCenterOf(wall)));
                    var down = there ? StationAssembly.disassemble(aboard) : null;
                    if (down != StationAssembly.Result.DISASSEMBLED) {
                        StationRigs.remove(server, level, anchor, name);
                    }
                    helper.assertTrue(there, "no painted plate aboard at " + wall);
                    helper.assertTrue(painted && withPlain > before && Math.abs(withPainted - withPlain) < 1e-6, "the vessel weighs " + before + ", with one more plate " + withPlain + ", with that painted " + withPainted);
                    helper.assertTrue(down == StationAssembly.Result.DISASSEMBLED, "setting down said " + down);
                    helper.runAfterDelay(5, () -> {
                        try {
                            StencilGameTests.assertCircle(helper, level, spot, Direction.EAST, 2);
                            helper.assertTrue(level.getBlockEntity(spot) instanceof StenciledPlateBlockEntity plate && plate.on(Direction.EAST).paint().color() == DyeColor.ORANGE
                                    && plate.on(Direction.EAST).lies().side(0) == Direction.UP && plate.sides().size() == 1, "a quarter turn on it is " + level.getBlockState(spot));
                            helper.assertTrue(level.getBlockEntity(spot.above(2)) instanceof StenciledPlateBlockEntity floor && floor.on(Direction.UP).paint().marking() == Marking.of("f")
                                    && floor.on(Direction.UP).lies().side(0) == Direction.WEST, "the letter facing north on the floor lies as " + level.getBlockState(spot.above(2)));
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
