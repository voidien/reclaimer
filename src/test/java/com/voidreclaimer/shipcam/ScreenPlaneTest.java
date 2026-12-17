package com.voidreclaimer.shipcam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.junit.jupiter.api.Test;

/** The plane a Video Screen's picture lies in ({@link ScreenPlane}): walls as before, floors seen from above, ceilings from below. */
class ScreenPlaneTest {
    private static final Direction[] AROUND = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    @Test
    void aWallCountsColumnsToTheViewersRightAndRowsUp() {
        assertEquals(Direction.EAST, ScreenPlane.right(AttachFace.WALL, Direction.SOUTH), "a wall facing south, seen from the south");
        assertEquals(Direction.WEST, ScreenPlane.right(AttachFace.WALL, Direction.NORTH));
        assertEquals(Direction.SOUTH, ScreenPlane.right(AttachFace.WALL, Direction.WEST));
        assertEquals(Direction.NORTH, ScreenPlane.right(AttachFace.WALL, Direction.EAST));
        for (Direction facing : AROUND) {
            assertEquals(Direction.UP, ScreenPlane.up(AttachFace.WALL, facing));
            assertEquals(facing, ScreenPlane.out(AttachFace.WALL, facing));
            assertEquals(7, ScreenPlane.row(AttachFace.WALL, facing, 100, 7, -40), "a wall's row is its height");
        }
        assertEquals(-3, ScreenPlane.column(AttachFace.WALL, Direction.NORTH, 3, 0, 9), "facing north, columns count west");
        assertEquals(3, ScreenPlane.column(AttachFace.WALL, Direction.SOUTH, 3, 0, 9), "facing south, columns count east");
    }

    @Test
    void aFloorSeenFromAboveHasItsUpEdgeAlongFacingAndItsRightClockwise() {
        // Standing on the floor, looking north at a map on a table: its top is north, its right east.
        assertEquals(Direction.EAST, ScreenPlane.right(AttachFace.FLOOR, Direction.NORTH));
        assertEquals(Direction.SOUTH, ScreenPlane.right(AttachFace.FLOOR, Direction.EAST));
        assertEquals(Direction.WEST, ScreenPlane.right(AttachFace.FLOOR, Direction.SOUTH));
        assertEquals(Direction.NORTH, ScreenPlane.right(AttachFace.FLOOR, Direction.WEST));
        for (Direction facing : AROUND) {
            assertEquals(facing, ScreenPlane.up(AttachFace.FLOOR, facing));
            assertEquals(Direction.UP, ScreenPlane.out(AttachFace.FLOOR, facing));
        }
        // The block (5, 64, -2): facing north, column = x, row = -z; facing east, column = z, row = x.
        assertEquals(5, ScreenPlane.column(AttachFace.FLOOR, Direction.NORTH, 5, 64, -2));
        assertEquals(2, ScreenPlane.row(AttachFace.FLOOR, Direction.NORTH, 5, 64, -2));
        assertEquals(-2, ScreenPlane.column(AttachFace.FLOOR, Direction.EAST, 5, 64, -2));
        assertEquals(5, ScreenPlane.row(AttachFace.FLOOR, Direction.EAST, 5, 64, -2));
        assertEquals(-5, ScreenPlane.column(AttachFace.FLOOR, Direction.SOUTH, 5, 64, -2));
        assertEquals(-2, ScreenPlane.row(AttachFace.FLOOR, Direction.SOUTH, 5, 64, -2));
        assertEquals(2, ScreenPlane.column(AttachFace.FLOOR, Direction.WEST, 5, 64, -2));
        assertEquals(-5, ScreenPlane.row(AttachFace.FLOOR, Direction.WEST, 5, 64, -2));
    }

    @Test
    void aCeilingSeenFromBelowIsAFloorMirroredAcrossItsUpEdge() {
        for (Direction facing : AROUND) {
            assertEquals(ScreenPlane.right(AttachFace.FLOOR, facing).getOpposite(), ScreenPlane.right(AttachFace.CEILING, facing),
                    "facing " + facing + ": a ceiling's right is a floor's left");
            assertEquals(facing, ScreenPlane.up(AttachFace.CEILING, facing));
            assertEquals(Direction.DOWN, ScreenPlane.out(AttachFace.CEILING, facing));
            assertEquals(-ScreenPlane.column(AttachFace.FLOOR, facing, 5, 64, -2), ScreenPlane.column(AttachFace.CEILING, facing, 5, 64, -2));
            assertEquals(ScreenPlane.row(AttachFace.FLOOR, facing, 5, 64, -2), ScreenPlane.row(AttachFace.CEILING, facing, 5, 64, -2));
        }
        // Looking up from below with north at the top of the view, east is to the left.
        assertEquals(Direction.WEST, ScreenPlane.right(AttachFace.CEILING, Direction.NORTH));
    }

    @Test
    void everyFrameTurnsWithoutAMirror() {
        // right x up = out, so the renderer's frame is a turn, never a mirror that would draw the picture back to front.
        for (AttachFace face : AttachFace.values()) {
            for (Direction facing : AROUND) {
                Direction r = ScreenPlane.right(face, facing), u = ScreenPlane.up(face, facing), o = ScreenPlane.out(face, facing);
                int x = r.getStepY() * u.getStepZ() - r.getStepZ() * u.getStepY();
                int y = r.getStepZ() * u.getStepX() - r.getStepX() * u.getStepZ();
                int z = r.getStepX() * u.getStepY() - r.getStepY() * u.getStepX();
                assertEquals(o, Direction.fromDelta(x, y, z), face + " facing " + facing);
            }
        }
    }

    @Test
    void aFloorAndACeilingHungTheSameWayStayApart() {
        // Their rows count the same way, so only the face keeps them from joining.
        assertEquals(ScreenPlane.up(AttachFace.FLOOR, Direction.NORTH), ScreenPlane.up(AttachFace.CEILING, Direction.NORTH));
        assertFalse(ScreenPlane.samePicture(AttachFace.FLOOR, Direction.NORTH, AttachFace.CEILING, Direction.NORTH));
    }

    @Test
    void twoWallsOnTheSameFaceButFacingApartStayApart() {
        // Their rows both count up, so only the facing keeps them from joining.
        assertEquals(ScreenPlane.up(AttachFace.WALL, Direction.NORTH), ScreenPlane.up(AttachFace.WALL, Direction.SOUTH));
        assertFalse(ScreenPlane.samePicture(AttachFace.WALL, Direction.NORTH, AttachFace.WALL, Direction.SOUTH));
    }

    @Test
    void onlyAScreenHungExactlyTheSameWayShowsTheSamePicture() {
        for (AttachFace face : AttachFace.values()) {
            for (Direction facing : AROUND) {
                for (AttachFace otherFace : AttachFace.values()) {
                    for (Direction otherFacing : AROUND) {
                        boolean same = face == otherFace && facing == otherFacing;
                        assertEquals(same, ScreenPlane.samePicture(face, facing, otherFace, otherFacing),
                                face + " " + facing + " against " + otherFace + " " + otherFacing);
                    }
                }
            }
        }
        assertTrue(ScreenPlane.samePicture(AttachFace.CEILING, Direction.WEST, AttachFace.CEILING, Direction.WEST));
    }
}
