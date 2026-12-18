package com.voidreclaimer.gametest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * {@link Wedges}' cells: which cells a shape of a given angle fills, and that the shapes {@code BoxedReliefGameTests} now lays with it are
 * the ones its own loops laid before, cell for cell (the loops are copied here as they were).
 */
class WedgesTest {
    /** The rock cells of a box, by the loops' old rule: rock where {@code air} says no. */
    private static List<BlockPos> byHand(BlockPos from, BlockPos to, Predicate<BlockPos> air) {
        List<BlockPos> cells = new ArrayList<>();
        for (BlockPos cell : BlockPos.betweenClosed(from, to)) {
            if (!air.test(cell)) {
                cells.add(cell.immutable());
            }
        }
        return cells;
    }

    /** aMechLetGoInASlantedShaftIsFreedAtEveryOffset: a shaft of radius 0.9 at 45 degrees through each of the 64 feet. */
    @Test
    void theSlantedShaftIsTheOneTheLoopCutAtEveryOffset() {
        BlockPos pos = new BlockPos(269_100, 80, 0);
        Vec3 up = new Vec3(1.0, 1.0, 0.0).normalize();
        Wedges.Shape rock = Wedges.rock(pos.offset(-4, -3, -3), pos.offset(10, 6, 3));
        for (int i = 0; i < 8; i++) {
            for (int j = 0; j < 8; j++) {
                Vec3 feet = new Vec3(pos.getX() + i / 8.0, pos.getY() + j / 8.0, pos.getZ() + 0.5);
                List<BlockPos> before = byHand(pos.offset(-4, -3, -3), pos.offset(10, 6, 3), p -> {
                    Vec3 centre = Vec3.atCenterOf(p).subtract(feet);
                    double along = centre.dot(up);
                    return along >= -1.0 && centre.subtract(up.scale(along)).length() <= 0.9;
                });
                assertEquals(before, rock.less(Wedges.shaft(feet, 45, 0.9, -1.0, Wedges.OPEN)).solidCells(),
                        "the shaft at feet +" + i / 8.0 + " +" + j / 8.0);
            }
        }
    }

    /** aColossusWhoseArmsAreInTheRockIsSetClearByTheWideLook's shaft three blocks square, open the rock's whole height. */
    @Test
    void theStraightShaftIsTheOneTheLoopCut() {
        BlockPos pos = new BlockPos(269_100, 160, 3_000);
        List<BlockPos> before = byHand(pos.offset(-7, -12, -7), pos.offset(7, 4, 7),
                p -> Math.abs(p.getX() - pos.getX()) <= 1 && Math.abs(p.getZ() - pos.getZ()) <= 1);
        assertEquals(before, Wedges.rock(pos.offset(-7, -12, -7), pos.offset(7, 4, 7))
                .less(Wedges.slot(Vec3.atCenterOf(pos), 0, 1, 1, -Wedges.OPEN, Wedges.OPEN)).solidCells());
    }

    /** aPocketWhoseWayOutIsAHullIsNotWhereReliefPutsABody's pocket: a column of three cells a block east, from the feet up. */
    @Test
    void thePocketIsTheOneTheLoopCut() {
        BlockPos pos = new BlockPos(269_100, 120, 6_000);
        List<BlockPos> before = byHand(pos.offset(-3, -3, -3), pos.offset(1, 5, 3),
                p -> p.getX() == pos.getX() + 1 && p.getZ() == pos.getZ() && p.getY() >= pos.getY() && p.getY() <= pos.getY() + 2);
        assertEquals(before, Wedges.rock(pos.offset(-3, -3, -3), pos.offset(1, 5, 3))
                .less(Wedges.slot(Vec3.atCenterOf(pos.east()), 0, 0, 0, 0, 2)).solidCells());
    }

    /** How many cells of each column x (from {@code x0}) are rock, in a box one cell deep from y 0 up. */
    private static List<Integer> heights(Wedges.Shape shape, int x0, int x1) {
        List<Integer> heights = new ArrayList<>();
        for (int x = x0; x <= x1; x++) {
            int height = 0;
            for (int y = shape.from().getY(); y <= shape.to().getY(); y++) {
                height += shape.solid(new BlockPos(x, y, 0)) ? 1 : 0;
            }
            heights.add(height);
        }
        return heights;
    }

    @Test
    void aRampOf45DegreesIsAStaircaseOneCellAStep() {
        // Its foot a quarter under the floor's bottom, so no cell's middle lies on the slope (a tie the sines would split).
        Wedges.Shape ramp = Wedges.rock(new BlockPos(0, 0, 0), new BlockPos(5, 7, 0)).within(Wedges.ramp(new Vec3(0, -0.25, 0), 45));
        assertEquals(List.of(0, 1, 2, 3, 4, 5), heights(ramp, 0, 5));
    }

    @Test
    void aRampOf30DegreesRisesByItsTangent() {
        // A cell is under the ramp when its middle is: y + 0.5 <= (x + 0.5) tan 30.
        Wedges.Shape ramp = Wedges.rock(new BlockPos(0, 0, 0), new BlockPos(5, 7, 0)).within(Wedges.ramp(Vec3.ZERO, 30));
        assertEquals(List.of(0, 1, 1, 2, 3, 3), heights(ramp, 0, 5));
    }

    @Test
    void aGrooveOf45DegreesRisesBothWaysFromItsLine() {
        Wedges.Shape groove = Wedges.rock(new BlockPos(-3, 0, 0), new BlockPos(2, 7, 0)).within(Wedges.groove(new Vec3(0, -0.25, 0), 45));
        // Its line at x 0, a quarter under the floor: the cells either side of it hold none, and each step out one more.
        assertEquals(List.of(2, 1, 0, 0, 1, 2), heights(groove, -3, 2));
    }

    @Test
    void aSlotLaidAlongEastFillsOnlyItsRow() {
        BlockPos from = new BlockPos(-2, -2, -2);
        BlockPos to = new BlockPos(5, 2, 2);
        Wedges.Shape slot = Wedges.rock(from, to).within(Wedges.slot(Vec3.atCenterOf(BlockPos.ZERO), 90, 0.4, 0.4, 0, 3));
        assertEquals(List.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0), new BlockPos(2, 0, 0), new BlockPos(3, 0, 0)), slot.solidCells());
    }

    @Test
    void aShaftTurned45DegreesClimbsOneCellEastForEachUp() {
        Wedges.Shape shaft = Wedges.rock(new BlockPos(-3, -3, -1), new BlockPos(6, 6, 1)).within(Wedges.shaft(Vec3.atCenterOf(BlockPos.ZERO), 45, 0.2, 0, 4));
        assertEquals(List.of(new BlockPos(0, 0, 0), new BlockPos(1, 1, 0), new BlockPos(2, 2, 0)), shaft.solidCells());
    }

    @Test
    void aCellOutsideTheBoxIsNeverRock() {
        Wedges.Shape rock = Wedges.rock(new BlockPos(0, 0, 0), new BlockPos(1, 1, 1));
        assertEquals(8, rock.solidCells().size());
        assertEquals(false, rock.solid(new BlockPos(2, 0, 0)));
        assertEquals(true, rock.solid(new BlockPos(1, 1, 1)));
    }
}
