package com.voidreclaimer.shipcam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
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

    private static final double FLAT = Math.sin(Math.toRadians(66.5));

    /** The look along vanilla's yaw and pitch. */
    private static Vec3 view(float yaw, float pitch) {
        return Vec3.directionFromRotation(pitch, yaw);
    }

    /** Vanilla's top of the view along {@code yaw} and {@code pitch}. */
    private static Vec3 top(float yaw, float pitch) {
        return Vec3.directionFromRotation(pitch - 90, yaw);
    }

    private static ScreenPlane.Hanging byLook(Vec3 view, Direction up, Vec3 top) {
        return ScreenPlane.hanging(ScreenPlane.outByLook(view, up, FLAT), view, up, top);
    }

    @Test
    void anUprightViewerPlacesByPitchAsBefore() {
        // Facing north (yaw 180): steeply down a floor screen topped north, steeply up a ceiling one topped south, else a wall facing back.
        assertEquals(new ScreenPlane.Hanging(AttachFace.FLOOR, Direction.NORTH), byLook(view(180, 80), Direction.UP, top(180, 80)));
        assertEquals(new ScreenPlane.Hanging(AttachFace.CEILING, Direction.SOUTH), byLook(view(180, -80), Direction.UP, top(180, -80)));
        assertEquals(new ScreenPlane.Hanging(AttachFace.WALL, Direction.SOUTH), byLook(view(180, 60), Direction.UP, top(180, 60)));
        assertEquals(new ScreenPlane.Hanging(AttachFace.WALL, Direction.SOUTH), byLook(view(180, -60), Direction.UP, top(180, -60)));
    }

    @Test
    void lookingStraightDownTheTopOfTheViewSaysWhichEdgeIsUp() {
        // Facing east (yaw -90), straight down: the look has no way across the floor, so the top of the view (east) is the up edge.
        assertEquals(new ScreenPlane.Hanging(AttachFace.FLOOR, Direction.EAST), byLook(view(-90, 90), Direction.UP, top(-90, 90)));
        assertEquals(new ScreenPlane.Hanging(AttachFace.CEILING, Direction.WEST), byLook(view(-90, -90), Direction.UP, top(-90, -90)));
    }

    @Test
    void aViewerStandingOnAWallLaysItsFloorScreenOnThatWall() {
        // Up east (mag boots on a wall that faces east): looking west, at its feet, the screen lies on its floor, that wall.
        Vec3 feet = new Vec3(-0.95, 0, -0.31);
        assertEquals(new ScreenPlane.Hanging(AttachFace.WALL, Direction.EAST), byLook(feet, Direction.EAST, new Vec3(0, 0, -1)));
        // Looking level along the frame's up, the screen stands on the frame's ceiling, its up edge toward the viewer's head (east).
        assertEquals(new ScreenPlane.Hanging(AttachFace.CEILING, Direction.EAST), byLook(new Vec3(0, 1, 0), Direction.EAST, new Vec3(1, 0, 0)));
        // And level along the frame's down, on its floor, topped east the same way.
        assertEquals(new ScreenPlane.Hanging(AttachFace.FLOOR, Direction.EAST), byLook(new Vec3(0, -1, 0), Direction.EAST, new Vec3(1, 0, 0)));
    }

    @Test
    void aViewerStandingOnACeilingLaysItsFloorScreenThere() {
        // Up down (on a ceiling), looking at its feet ahead to the north: the frame's ceiling, its far edge (north) up.
        Vec3 feet = new Vec3(0, 0.95, -0.31);
        assertEquals(new ScreenPlane.Hanging(AttachFace.CEILING, Direction.NORTH), byLook(feet, Direction.DOWN, new Vec3(0, -0.31, -0.95)));
        // Looking at its own ceiling (the frame's floor) ahead to the north: the near edge (south) up, the top of a view looking up.
        Vec3 overhead = new Vec3(0, -0.95, -0.31);
        assertEquals(new ScreenPlane.Hanging(AttachFace.FLOOR, Direction.SOUTH), byLook(overhead, Direction.DOWN, new Vec3(0, -0.31, 0.95)));
    }

    @Test
    void aClickedFaceKeepsItsWallAndTakesItsUpEdgeFromTheLook() {
        // Sneaking: the clicked face is the way out. A side is a wall facing out of it; a top, looking level south, a floor topped south.
        assertEquals(new ScreenPlane.Hanging(AttachFace.WALL, Direction.EAST), ScreenPlane.hanging(Direction.EAST, view(0, 30), Direction.UP, top(0, 30)));
        assertEquals(new ScreenPlane.Hanging(AttachFace.FLOOR, Direction.SOUTH), ScreenPlane.hanging(Direction.UP, view(0, 0), Direction.UP, top(0, 0)));
        assertEquals(new ScreenPlane.Hanging(AttachFace.CEILING, Direction.NORTH), ScreenPlane.hanging(Direction.DOWN, view(0, 80), Direction.UP, top(0, 80)));
    }
}
