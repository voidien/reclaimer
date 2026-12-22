package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.junit.jupiter.api.Test;

class StationMathTest {
    private static Quaterniond yaw(double degrees) {
        return new Quaterniond().rotateY(Math.toRadians(degrees));
    }

    @Test
    void aShareOfAPerkScalesWhatItAddsNotTheWhole() {
        assertEquals(1.125, StationMath.scaled(1.5, 0.25), 1e-12, "a quarter of a 1.5 times range");
        assertEquals(1.5, StationMath.scaled(2.0, 0.5), 1e-12, "half of a doubled charge");
        assertEquals(2.0, StationMath.scaled(2.0, 1.0), 1e-12, "all of it");
        assertEquals(1.0, StationMath.scaled(2.0, 0.0), 1e-12, "none of it is no bonus");
        assertEquals(2.0, StationMath.scaled(2.0, 7.0), 1e-12, "a share past all is all");
        assertEquals(1.0, StationMath.scaled(2.0, Double.NaN), 1e-12, "not a number is none");
    }

    @Test
    void theNearestQuarterTurnIsFound() {
        assertEquals(0, StationMath.quarterTurns(new Quaterniond()));
        assertEquals(1, StationMath.quarterTurns(yaw(90)));
        assertEquals(2, StationMath.quarterTurns(yaw(180)));
        assertEquals(3, StationMath.quarterTurns(yaw(270)));
        assertEquals(3, StationMath.quarterTurns(yaw(-90)));
        assertEquals(1, StationMath.quarterTurns(yaw(80)), "80 degrees rounds to one turn");
        assertEquals(0, StationMath.quarterTurns(yaw(-40)), "-40 degrees rounds to none");
    }

    @Test
    void rotateYAgreesWithVanillasYRot() {
        // Vec3.yRot(quarter turns * 90 degrees) is what Sable's assembly transform applies.
        BlockPos offset = new BlockPos(3, 1, 7);
        for (int turns = 0; turns < 4; turns++) {
            Vec3 expected = new Vec3(3, 1, 7).yRot((float) (turns * Math.PI / 2));
            BlockPos got = StationMath.rotateY(offset, turns);
            assertEquals(Math.round(expected.x), got.getX(), "x after " + turns + " turns");
            assertEquals(Math.round(expected.z), got.getZ(), "z after " + turns + " turns");
            assertEquals(1, got.getY());
        }
    }

    /** A body in the middle of a block, or beside its wall, is still there once the hull is laid a quarter turn round. */
    @Test
    void aPointTurnsWithTheBlocksRoundIt() {
        BlockPos block = new BlockPos(3, 1, -2);
        for (int turns = -1; turns <= 4; turns++) {
            Vec3 middle = StationMath.rotatePoint(Vec3.atCenterOf(block), turns);
            assertEquals(0.0, middle.distanceTo(Vec3.atCenterOf(StationMath.rotateY(block, turns))), 1e-9, "the middle after " + turns + " turns: " + middle);
            Vec3 wall = StationMath.rotatePoint(Vec3.atCenterOf(block).add(0.4, 0.3, 0.0), turns);
            Vec3 side = Vec3.atLowerCornerOf(StationMath.rotateY(new BlockPos(1, 0, 0), turns)).scale(0.4).add(0, 0.3, 0);
            assertEquals(0.0, wall.subtract(middle).distanceTo(side), 1e-9, "beside the wall after " + turns + " turns: " + wall);
        }
    }

    @Test
    void aLeaningShipIsNotLevel() {
        assertTrue(StationMath.isLevel(new Quaterniond(), 10));
        assertTrue(StationMath.isLevel(yaw(135), 10), "yaw is not a lean");
        assertTrue(StationMath.isLevel(new Quaterniond().rotateX(Math.toRadians(8)), 10));
        assertFalse(StationMath.isLevel(new Quaterniond().rotateX(Math.toRadians(12)), 10));
        assertFalse(StationMath.isLevel(new Quaterniond().rotateZ(Math.toRadians(45)), 10));
    }

    @Test
    void theBlockRotationIsSablesFourMinusOrdinal() {
        assertEquals(Rotation.NONE, StationMath.blockRotation(0));
        assertEquals(Rotation.COUNTERCLOCKWISE_90, StationMath.blockRotation(1));
        assertEquals(Rotation.CLOCKWISE_180, StationMath.blockRotation(2));
        assertEquals(Rotation.CLOCKWISE_90, StationMath.blockRotation(3));
    }

    @Test
    void theYawResidualIsTheDistanceToTheNearestQuarterTurn() {
        assertEquals(0, StationMath.yawResidualDegrees(new Quaterniond()), 1e-6);
        assertEquals(5, StationMath.yawResidualDegrees(yaw(85)), 1e-6);
        assertEquals(3, StationMath.yawResidualDegrees(yaw(-3)), 1e-6);
        assertEquals(44, StationMath.yawResidualDegrees(yaw(44)), 1e-6);
        assertEquals(10, StationMath.yawResidualDegrees(yaw(190)), 1e-6);
    }

    @Test
    void aFractionalReplicatorSpeedIsSpreadOverTicks() {
        assertEquals(java.util.List.of(1, 2, 1, 2), java.util.stream.LongStream.range(0, 4).mapToObj(t -> StationMath.stepsAt(1.5, t)).toList());
        long start = 123_456_789L;
        int total = 0;
        for (long t = start; t < start + 1000; t++) {
            total += StationMath.stepsAt(1.5, t);
        }
        assertEquals(1500, total, "1.5 a tick over a thousand ticks, late in a long world too");
        assertEquals(2, StationMath.stepsAt(2.0, 77), "a whole speed is that many steps every tick");
        assertEquals(1, StationMath.stepsAt(1.0, 5));
        assertEquals(1, StationMath.stepsAt(0.25, 9), "never slower than no bonus");
        assertEquals(1, StationMath.stepsAt(Double.NaN, 9));
    }

    @Test
    void theTiltIsHowFarUpLeansFromStraightUp() {
        assertEquals(0.0, StationMath.tiltDegrees(new Quaterniond()), 1e-9, "upright");
        assertEquals(0.0, StationMath.tiltDegrees(yaw(73.0)), 1e-9, "a turn about the vertical is no tilt");
        assertEquals(14.0, StationMath.tiltDegrees(new Quaterniond().rotateX(Math.toRadians(14.0))), 1e-9, "pitched 14 degrees");
        assertEquals(30.0, StationMath.tiltDegrees(new Quaterniond().rotateZ(Math.toRadians(-30.0))), 1e-9, "rolled 30 degrees the other way");
        assertEquals(180.0, StationMath.tiltDegrees(new Quaterniond().rotateX(Math.PI)), 1e-9, "upside down");
        Quaterniond justLevel = new Quaterniond().rotateX(Math.toRadians(9.9));
        assertTrue(StationMath.isLevel(justLevel, StationMath.LEVEL_TOLERANCE_DEGREES) && StationMath.tiltDegrees(justLevel) < 10.0,
                "the tilt agrees with the level check");
    }

    @Test
    void theDistanceToBlocksCountsTheirFarFaces() {
        // Blocks 0 to 2 on each axis fill 0..3.
        assertEquals(0.0, StationMath.distanceToBlocks(1.5, 1.5, 1.5, 0, 0, 0, 2, 2, 2), 1e-9, "inside");
        assertEquals(0.0, StationMath.distanceToBlocks(3.0, 1.0, 1.0, 0, 0, 0, 2, 2, 2), 1e-9, "on the far face");
        assertEquals(2.0, StationMath.distanceToBlocks(5.0, 1.0, 1.0, 0, 0, 0, 2, 2, 2), 1e-9, "past the far face");
        assertEquals(1.5, StationMath.distanceToBlocks(1.0, -1.5, 1.0, 0, 0, 0, 2, 2, 2), 1e-9, "below the near face");
        assertEquals(5.0, StationMath.distanceToBlocks(6.0, 7.0, 1.0, 0, 0, 0, 2, 2, 2), 1e-9, "off a corner: 3 and 4 make 5");
    }

    @Test
    void theNearestPointOfBlocksIsOnTheirSurface() {
        assertEquals(new org.joml.Vector3d(1.5, 1.5, 1.5), StationMath.nearestInBlocks(1.5, 1.5, 1.5, 0, 0, 0, 2, 2, 2), "inside, the point itself");
        assertEquals(new org.joml.Vector3d(3.0, 1.0, 1.0), StationMath.nearestInBlocks(5.0, 1.0, 1.0, 0, 0, 0, 2, 2, 2), "past the far face, on it");
        assertEquals(new org.joml.Vector3d(3.0, 3.0, 1.0), StationMath.nearestInBlocks(6.0, 7.0, 1.0, 0, 0, 0, 2, 2, 2), "off a corner, the corner's edge");
        assertEquals(new org.joml.Vector3d(0.0, 2.0, 0.0), StationMath.nearestInBlocks(-4.0, 2.0, -9.0, 0, 0, 0, 2, 2, 2), "below the near faces, on them");
    }
}
