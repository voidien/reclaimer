package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.voidreclaimer.hull.BellSquares.Cell;
import com.voidreclaimer.hull.BellSquares.Place;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

/** Engine Bells side by side are cut into squares, and a bell stays one bell however it is turned. */
class BellSquaresTest {
    private static Set<Cell> square(int across, int up, int size) {
        Set<Cell> out = new HashSet<>();
        for (int a = 0; a < size; a++) {
            for (int u = 0; u < size; u++) {
                out.add(new Cell(across + a, up + u));
            }
        }
        return out;
    }

    /** A full square of any size up to six is one bell. */
    @Test
    void aFullSquareIsOneBell() {
        for (int size = 1; size <= BellSquares.MOST; size++) {
            Map<Cell, Place> places = BellSquares.of(square(-3, 7, size));
            for (int a = 0; a < size; a++) {
                for (int u = 0; u < size; u++) {
                    assertEquals(new Place(size, a, u), places.get(new Cell(-3 + a, 7 + u)), "size " + size);
                }
            }
        }
    }

    /** One short of a square of three: a bell of two and five of one. */
    @Test
    void anUnfinishedSquareShowsSmallerBells() {
        Set<Cell> cells = square(0, 0, 3);
        cells.remove(new Cell(2, 2));
        Map<Cell, Place> places = BellSquares.of(cells);
        assertEquals(new Place(2, 0, 0), places.get(new Cell(0, 0)));
        assertEquals(new Place(2, 1, 1), places.get(new Cell(1, 1)));
        assertEquals(4, places.values().stream().filter(place -> place.size() == 1).count());
        assertEquals(8, places.size());
    }

    /** Seven a side is more than one bell can be: one of six and a rim of single ones. */
    @Test
    void noBellIsBiggerThanSix() {
        Map<Cell, Place> places = BellSquares.of(square(0, 0, 7));
        assertEquals(36, places.values().stream().filter(place -> place.size() == 6).count());
        assertEquals(13, places.values().stream().filter(place -> place.size() == 1).count());
    }

    /** Whatever the patch, every block is in exactly one whole square. */
    @Test
    void everyBlockIsInOneWholeSquare() {
        Random random = new Random(12);
        for (int round = 0; round < 200; round++) {
            Set<Cell> cells = new HashSet<>();
            for (int i = 0; i < 40; i++) {
                cells.add(new Cell(random.nextInt(8), random.nextInt(8)));
            }
            Map<Cell, Place> places = BellSquares.of(cells);
            assertEquals(cells, places.keySet());
            places.forEach((cell, place) -> {
                Cell corner = new Cell(cell.across() - place.across(), cell.up() - place.up());
                for (Cell other : square(corner.across(), corner.up(), place.size())) {
                    assertEquals(new Place(place.size(), other.across() - corner.across(), other.up() - corner.up()), places.get(other));
                }
            });
        }
    }

    /** Turned or mirrored whole, as a vessel or a print is, each block's place is the one it would be given where it lands. */
    @Test
    void aTurnedBellIsStillOneBell() {
        for (Direction.Axis axis : Direction.Axis.values()) {
            for (Rotation rotation : Rotation.values()) {
                check(axis, rotation::rotate);
            }
            for (Mirror mirror : Mirror.values()) {
                check(axis, mirror::mirror);
            }
        }
        assertNotEquals(new Place(3, 0, 0), BellSquares.turned(new Place(3, 0, 0), Direction.Axis.Z, Rotation.CLOCKWISE_180::rotate));
    }

    private static void check(Direction.Axis axis, UnaryOperator<Direction> turn) {
        Direction.Axis to = turn.apply(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE)).getAxis();
        Direction across = turn.apply(BellSquares.across(axis)), up = turn.apply(BellSquares.up(axis));
        Map<Cell, Place> before = BellSquares.of(square(0, 0, 3));
        Set<Cell> landed = new HashSet<>();
        before.keySet().forEach(cell -> landed.add(land(cell, across, up, to)));
        Map<Cell, Place> after = BellSquares.of(landed);
        before.forEach((cell, place) -> assertEquals(after.get(land(cell, across, up, to)), BellSquares.turned(place, axis, turn), axis + " to " + across + ", " + up));
    }

    private static Cell land(Cell cell, Direction across, Direction up, Direction.Axis to) {
        int x = cell.across() * across.getStepX() + cell.up() * up.getStepX();
        int y = cell.across() * across.getStepY() + cell.up() * up.getStepY();
        int z = cell.across() * across.getStepZ() + cell.up() * up.getStepZ();
        Direction a = BellSquares.across(to), u = BellSquares.up(to);
        return new Cell(x * a.getStepX() + y * a.getStepY() + z * a.getStepZ(), x * u.getStepX() + y * u.getStepY() + z * u.getStepZ());
    }
}
