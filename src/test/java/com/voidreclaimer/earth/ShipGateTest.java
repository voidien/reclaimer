package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ShipGateTest {
    private static final double EPS = 1e-6;
    /** A hull 7 blocks along X, 2 up, 3 along Z, in plot coordinates. */
    private static final BoundingBox3i HULL = new BoundingBox3i(0, 0, 0, 6, 1, 2);

    private static Pose3d pose(Quaterniond orientation) {
        return new Pose3d(new Vector3d(), orientation, new Vector3d(), new Vector3d(1, 1, 1));
    }

    @Test
    void theTurnBetweenPortalsBringsAShipOutTheFarGatesWay() {
        assertEquals(0, ShipGate.turnsBetween(Direction.SOUTH, Direction.SOUTH));
        assertEquals(1, ShipGate.turnsBetween(Direction.SOUTH, Direction.EAST));
        assertEquals(3, ShipGate.turnsBetween(Direction.EAST, Direction.SOUTH), "a quarter turn back");
        assertEquals(2, ShipGate.turnsBetween(Direction.NORTH, Direction.SOUTH));
        // The turn's quaternion and the block turn agree: south turned once is east.
        Vector3d east = ShipGate.turn(1).transform(new Vector3d(0, 0, 1));
        assertEquals(1.0, east.x, EPS);
        assertEquals(0.0, east.z, EPS);
    }

    @Test
    void worldExtentsFollowThePose() {
        Vec3 straight = ShipGate.worldExtents(HULL, pose(new Quaterniond()));
        assertEquals(7, straight.x, EPS);
        assertEquals(2, straight.y, EPS);
        assertEquals(3, straight.z, EPS);
        Vec3 turned = ShipGate.worldExtents(HULL, pose(new Quaterniond().rotateY(Math.PI / 2)));
        assertEquals(3, turned.x, EPS, "a quarter turn swaps the footprint");
        assertEquals(7, turned.z, EPS);
        Vec3 leaning = ShipGate.worldExtents(HULL, pose(new Quaterniond().rotateZ(Math.PI / 4)));
        assertTrue(leaning.y > 2 && leaning.y < 7 && leaning.x < 7, "a lean trades width for height: " + leaning);
    }

    @Test
    void aShipFitsAGateWiderAndTallerThanItself() {
        assertTrue(ShipGate.fits(new Vec3(7, 2, 3), Direction.Axis.X, 12, 6));
        assertTrue(ShipGate.fits(new Vec3(12.4, 6.4, 3), Direction.Axis.X, 12, 6), "half a block of slack");
        assertFalse(ShipGate.fits(new Vec3(13, 2, 3), Direction.Axis.X, 12, 6), "too wide");
        assertFalse(ShipGate.fits(new Vec3(7, 7, 3), Direction.Axis.X, 12, 6), "too tall");
        assertFalse(ShipGate.fits(new Vec3(3, 2, 13), Direction.Axis.Z, 12, 6), "too wide across a gate along Z");
        assertTrue(ShipGate.fits(new Vec3(30, 2, 7), Direction.Axis.Z, 12, 6), "depth along the way through does not matter");
    }

    /**
     * A crew member's look across a crossing (the owner's answer n1201d-tilted-crew-look): set down by the grid-aligned hull as its spot is,
     * then turned with the hull to its exact orientation, it ends turned by the gate's turn alone, whatever the ship's tilt, roll or yaw: it
     * still looks at what it looked at aboard.
     */
    @Test
    void aCrewsLookCrossesTurnedByTheGateAlone() {
        java.util.Random random = new java.util.Random(23);
        for (int i = 0; i < 200; i++) {
            Quaterniond orientation = new Quaterniond().rotateY(random.nextDouble() * 6.3).rotateX(random.nextDouble() - 0.5).rotateZ(random.nextDouble() - 0.5);
            int gate = random.nextInt(4);
            int turns = Math.floorMod(com.voidreclaimer.station.StationMath.quarterTurns(orientation) + gate, 4);
            Quaterniond whole = ShipGate.between(new Quaterniond(), ShipGate.exact(gate, orientation, turns)).mul(ShipGate.setDown(orientation, turns));
            Vector3d look = new Vector3d(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).normalize();
            Vector3d crossed = whole.transform(new Vector3d(look));
            Vector3d gated = ShipGate.turn(gate).transform(new Vector3d(look));
            assertTrue(crossed.distance(gated) < EPS, "a look of " + look + " came out " + crossed + ", not " + gated + " (gate " + gate + ", ship " + orientation + ")");
        }
    }

    /** Set down by the grid-aligned hull, a crew member looking along the deck of a ship pitched 20° bow down looks along it level. */
    @Test
    void aLookAlongATiltedDeckIsSetDownAlongTheLevelOne() {
        Quaterniond pitched = new Quaterniond().rotateX(Math.toRadians(20));
        com.voidreclaimer.flight.FlightAttitude look = com.voidreclaimer.flight.FlightAttitude.level(0f, 20f).turnedBy(ShipGate.setDown(pitched, 0));
        assertEquals(0f, look.yaw(), 1e-3);
        assertEquals(0f, look.pitch(), 1e-3, "set down by the level hull, the look along its deck is level");
    }

    /**
     * Out of a gate facing west into one facing south (a quarter turn), a crew member looking west, the way its ship goes, comes out
     * looking south, the way the ship comes out. Its yaw used to be turned by +90° (to north, behind it): vanilla's yaw goes south to west,
     * the portal's turn south to east.
     */
    @Test
    void aCrewLookingAheadThroughASideGateStillLooksAhead() {
        Quaterniond headingWest = ShipGate.turn(ShipGate.quarterTurnsOf(Direction.WEST));
        int gate = ShipGate.turnsBetween(Direction.WEST, Direction.SOUTH);
        int turns = Math.floorMod(com.voidreclaimer.station.StationMath.quarterTurns(headingWest) + gate, 4);
        com.voidreclaimer.flight.FlightAttitude setDown = com.voidreclaimer.flight.FlightAttitude.level(90f, 0f).turnedBy(ShipGate.setDown(headingWest, turns));
        com.voidreclaimer.flight.FlightAttitude out = com.voidreclaimer.flight.FlightAttitude.level(setDown.yaw(), setDown.pitch())
                .turnedBy(ShipGate.between(new Quaterniond(), ShipGate.exact(gate, headingWest, turns)));
        assertEquals(0.0, Math.IEEEremainder(out.yaw(), 360.0), 1e-3, "it looks south: yaw " + out.yaw());
        assertEquals(0f, out.pitch(), 1e-3);
        // The ship's nose is its plot's south (its old pose turned that west); laid down turned with its blocks, then given its exact turn.
        Vector3d nose = ShipGate.exact(gate, headingWest, turns).transform(ShipGate.turn(turns).transform(new Vector3d(0, 0, 1)));
        assertEquals(1.0, nose.z, EPS, "the ship comes out heading south");
    }

    /** A hull 5 wide and 9 long lands the same whichever of its blocks is its plot's centre block, clear of the gate and centred across it. */
    @Test
    void aHullIsSetDownByItsOwnMiddleAndNotItsCentreBlock() {
        Vec3 gate = new Vec3(0.5, 65, -9.5);
        for (Direction arriving : Direction.Plane.HORIZONTAL) {
            boolean alongZ = arriving.getAxis() == Direction.Axis.Z;
            for (int centre = 0; centre <= 8; centre++) {
                int minX = alongZ ? -centre / 2 : -centre, maxX = minX + (alongZ ? 4 : 8);
                int minZ = alongZ ? -centre : -centre / 2, maxZ = minZ + (alongZ ? 8 : 4);
                net.minecraft.core.BlockPos origin = ShipGate.landing(gate, arriving, 2, minX, maxX, minZ, maxZ, -1);
                String at = arriving + ", centre block " + centre + ": " + origin;
                double middleX = origin.getX() + (minX + maxX + 1) / 2.0 - gate.x, middleZ = origin.getZ() + (minZ + maxZ + 1) / 2.0 - gate.z;
                double out = middleX * arriving.getStepX() + middleZ * arriving.getStepZ();
                // Half the pane, two free blocks and half the hull, whichever way it arrives.
                assertEquals(0.5 + 2.0 + 4.5, out, EPS, at);
                assertEquals(0.0, alongZ ? middleX : middleZ, 0.51, at);
                assertEquals(67, origin.getY(), at);
            }
        }
    }

    /** The box a hull swings into is the box round its corners, set down as its blocks are and then turned about its middle by {@link ShipGate#exact}. */
    @Test
    void theBoxAHullSwingsIntoHoldsItsTurnedCorners() {
        var blocks = new dev.ryanhcode.sable.companion.math.BoundingBox3i(100, 60, 200, 104, 62, 219);
        var random = net.minecraft.util.RandomSource.create(5);
        for (int i = 0; i < 100; i++) {
            var pose = new dev.ryanhcode.sable.companion.math.Pose3d();
            pose.position().set(3000.3, 210.7, -45.2);
            pose.rotationPoint().set(102.1, 61.4, 207.9);
            pose.orientation().set(new Quaterniond().rotateYXZ(random.nextDouble() * 7.0, random.nextDouble() - 0.5, random.nextDouble() - 0.5));
            int gate = random.nextInt(4);
            int turns = Math.floorMod(com.voidreclaimer.station.StationMath.quarterTurns(pose.orientation()) + gate, 4);
            Relaid laid = new Relaid(new net.minecraft.core.BlockPos(100, 60, 200), new net.minecraft.core.BlockPos(4, 66, -7), turns);
            Vec3 middle = laid.point(new Vec3(102.1, 61.4, 207.9));
            double[] min = {1e9, 1e9, 1e9}, max = {-1e9, -1e9, -1e9};
            for (int corner = 0; corner < 8; corner++) {
                Vec3 down = laid.point(new Vec3((corner & 1) == 0 ? 100 : 105, (corner & 2) == 0 ? 60 : 63, (corner & 4) == 0 ? 200 : 220)).subtract(middle);
                Vector3d at = ShipGate.exact(gate, pose.orientation(), turns).transform(new Vector3d(down.x, down.y, down.z)).add(middle.x, middle.y, middle.z);
                for (int axis = 0; axis < 3; axis++) {
                    min[axis] = Math.min(min[axis], at.get(axis));
                    max[axis] = Math.max(max[axis], at.get(axis));
                }
            }
            var box = ShipGate.onceTurned(blocks, pose, ShipGate.turn(gate), laid);
            String facts = "gate " + gate + ", ship " + pose.orientation() + ": " + box;
            assertEquals(0.0, new Vec3(min[0], min[1], min[2]).distanceTo(new Vec3(box.minX, box.minY, box.minZ)), 1e-6, facts);
            assertEquals(0.0, new Vec3(max[0], max[1], max[2]).distanceTo(new Vec3(box.maxX, box.maxY, box.maxZ)), 1e-6, facts);
        }
    }

    /** A beam of seven yawed 30° reaches cells to both sides of its row, each within the box it swings into, and none when it comes square. */
    @Test
    void theCellsAHullSwingsIntoAreThoseOfItsTurnedBlocks() {
        var pose = new dev.ryanhcode.sable.companion.math.Pose3d();
        pose.position().set(3000.5, 210.5, -45.5);
        pose.rotationPoint().set(100.5, 60.5, 203.5);
        Relaid laid = new Relaid(new net.minecraft.core.BlockPos(100, 60, 203), new net.minecraft.core.BlockPos(4, 66, -7), 0);
        java.util.List<net.minecraft.core.BlockPos> beam = java.util.stream.IntStream.range(0, 7).mapToObj(i -> new net.minecraft.core.BlockPos(100, 60, 200 + i)).toList();
        java.util.Set<net.minecraft.core.BlockPos> square = new java.util.HashSet<>();
        beam.forEach(block -> square.add(laid.block(block)));
        assertEquals(square, ShipGate.cellsOnceTurned(beam, pose, ShipGate.turn(0), laid));
        pose.orientation().set(new Quaterniond().rotateY(Math.toRadians(30)));
        var cells = ShipGate.cellsOnceTurned(beam, pose, ShipGate.turn(0), laid);
        // The end 3 blocks along lies 1.5 to the side and 2.6 along: the bow to the one side, the stern to the other.
        assertTrue(cells.contains(new net.minecraft.core.BlockPos(6, 66, -5)) && cells.contains(new net.minecraft.core.BlockPos(2, 66, -9)), "yawed: " + cells);
        assertTrue(!cells.contains(new net.minecraft.core.BlockPos(4, 66, -4)) && !cells.contains(new net.minecraft.core.BlockPos(4, 66, -10)), "yawed: " + cells);
        assertTrue(cells.stream().allMatch(cell -> cell.getY() == 66), "yawed: " + cells);
    }

    /** The room for one who hovers off the flank of a hull 5 wide and 11 long: where they are set down square, and, as it comes 20° askew, where they swing to with it. */
    @Test
    void whoHoversBesideAHullNeedsRoomWhereItSwingsThem() {
        var size = net.minecraft.world.entity.EntityDimensions.scalable(0.6f, 1.8f);
        var none = new net.minecraft.world.phys.AABB(4, 66, -7, 4, 66, -7);
        Relaid laid = new Relaid(new net.minecraft.core.BlockPos(100, 60, 200), new net.minecraft.core.BlockPos(4, 66, -7), 0);
        // Off the flank by 1.8, level with the bow: 4.3 beside the middle and 5 along.
        Vec3 local = new Vec3(102.5 + 4.3, 60, 205.5 + 5);
        for (double yaw : new double[] {0, 20}) {
            var pose = new dev.ryanhcode.sable.companion.math.Pose3d();
            pose.position().set(3000.3, 210.7, -45.2);
            pose.rotationPoint().set(102.5, 60, 205.5);
            pose.orientation().set(new Quaterniond().rotateY(Math.toRadians(yaw)));
            var room = ShipGate.withOne(none, size, pose.transformPosition(local), pose, ShipGate.turn(0), laid);
            // Set down square it stands at 10.8 across and 3.5 along; swung, 4.3 cos 20 + 5 sin 20 beside the middle and 5 cos 20 - 4.3 sin 20 along.
            double across = Math.max(4.3, 4.3 * Math.cos(Math.toRadians(yaw)) + 5 * Math.sin(Math.toRadians(yaw)));
            assertEquals(6.5 + across + 0.3, room.maxX, 1e-6, "yawed " + yaw + ": " + room);
            assertEquals(-1.5 + 5 + 0.3, room.maxZ, 1e-6, "yawed " + yaw + ": " + room);
            assertEquals(66 + 1.8, room.maxY, 1e-6, "yawed " + yaw + ": " + room);
        }
    }
}
