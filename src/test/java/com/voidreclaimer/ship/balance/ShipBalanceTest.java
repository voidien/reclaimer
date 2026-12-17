package com.voidreclaimer.ship.balance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The balance view's pure maths ({@link ShipBalance}): how far a push line passes from the centre of mass, and when that is off centre. */
class ShipBalanceTest {
    private static final double EPS = 1.0e-9;
    private static final UUID SHIP = new UUID(3L, 4L);

    @Test
    void aLineThroughTheCentreMissesNothing() {
        Vec3 centre = new Vec3(10.5, 64.5, -3.5);
        // Pushing straight at the centre, away from it, and along a slant through it: from any point on the line, either way.
        assertEquals(0.0, ShipBalance.miss(centre, new Vec3(10.5, 60.5, -3.5), new Vec3(0, 1, 0)), EPS);
        assertEquals(0.0, ShipBalance.miss(centre, new Vec3(10.5, 60.5, -3.5), new Vec3(0, -1, 0)), EPS);
        assertEquals(0.0, ShipBalance.miss(centre, centre.add(3, 4, 0), new Vec3(-3, -4, 0)), EPS);
        assertEquals(0.0, ShipBalance.miss(centre, centre, new Vec3(0, 0, 2)), EPS, "a thruster at the centre itself");
    }

    @Test
    void aLineBesideTheCentreMissesByItsArm() {
        Vec3 centre = Vec3.ZERO;
        // A thruster 3 blocks out along x, pushing along z: the arm is 3, wherever along z it sits and whatever length the way has.
        assertEquals(3.0, ShipBalance.miss(centre, new Vec3(3, 0, 0), new Vec3(0, 0, 1)), EPS);
        assertEquals(3.0, ShipBalance.miss(centre, new Vec3(3, 0, -40), new Vec3(0, 0, -5)), EPS);
        // Off two ways at once: 3 along x and 4 along y, pushing along z, is 5 off.
        assertEquals(5.0, ShipBalance.miss(centre, new Vec3(3, 4, 7), new Vec3(0, 0, 1)), EPS);
        // A slant line: through (1, 0, 0) along (1, 1, 0) passes the origin at a distance of 1 / sqrt(2).
        assertEquals(Math.sqrt(0.5), ShipBalance.miss(centre, new Vec3(1, 0, 0), new Vec3(1, 1, 0)), EPS);
    }

    @Test
    void aLineParallelToOneThroughTheCentreMissesByTheOffset() {
        Vec3 centre = new Vec3(0.5, 0.5, 0.5);
        Vec3 way = new Vec3(0, 0, 1);
        // Through the centre, then moved sideways by d: the miss is d, however far the thruster sits along the way.
        for (double d : new double[] {0.1, 0.5, 2.25, 17.0}) {
            for (double along : new double[] {-30.0, 0.0, 12.5}) {
                assertEquals(d, ShipBalance.miss(centre, centre.add(d, 0, along), way), EPS, "offset " + d + " at " + along);
                assertEquals(d, ShipBalance.miss(centre, centre.add(0, -d, along), way), EPS, "offset " + d + " below, at " + along);
            }
        }
    }

    @Test
    void offCentreIsAMissOfMoreThanHalfABlock() {
        assertFalse(ShipBalance.offCentre(0.0));
        assertFalse(ShipBalance.offCentre(0.4999));
        assertFalse(ShipBalance.offCentre(ShipBalance.OFF_CENTRE), "exactly half a block is still through the centre");
        assertTrue(ShipBalance.offCentre(Math.nextUp(ShipBalance.OFF_CENTRE)));
        assertTrue(ShipBalance.offCentre(0.51));
        assertTrue(ShipBalance.offCentre(3.0));
    }

    @Test
    void aBalanceSetsEachThrustersLineAgainstTheCentre() {
        // The centre half a block off the middle of block 0,0,0 along x: thrusters on the block's middle line pushing along z miss by 0.5.
        Vec3 centre = new Vec3(1.0, 0.5, 0.5);
        ShipBalance balance = ShipBalance.of(SHIP, 900.0, centre, new Vec3(100, 64, 100), List.of(
                ShipBalance.Read.ofBlock(new BlockPos(0, 0, 4), new Vec3(0, 0, -1), 0.0, 10.0),
                ShipBalance.Read.ofBlock(new BlockPos(1, 0, 9), new Vec3(0, 0, 3), 5.0, 10.0),
                ShipBalance.Read.ofBlock(new BlockPos(3, 0, 0), new Vec3(0, 0, 1), 2.0, 4.0),
                ShipBalance.Read.ofBlock(new BlockPos(5, 5, 5), Vec3.ZERO, 1.0, 1.0)));
        assertEquals(3, balance.thrusters().size(), "a thruster with no way to push has no line and is left out");
        ShipBalance.Thruster edge = balance.thrusters().get(0);
        assertEquals(0.5, edge.miss(), EPS);
        assertFalse(edge.offCentre(), "a line half a block off is not off centre");
        assertEquals(new Vec3(0, 0, -1), edge.push());
        assertEquals(0.5, balance.thrusters().get(1).miss(), EPS);
        assertEquals(new Vec3(0, 0, 1), balance.thrusters().get(1).push(), "the way is kept as a unit vector");
        assertEquals(5.0, balance.thrusters().get(1).force());
        assertEquals(10.0, balance.thrusters().get(1).maxForce());
        ShipBalance.Thruster far = balance.thrusters().get(2);
        assertEquals(2.5, far.miss(), EPS);
        assertTrue(far.offCentre());
        assertTrue(balance.anyOffCentre());
        assertEquals(900.0, balance.mass());
        assertEquals(centre, balance.centreLocal());
        assertFalse(ShipBalance.of(SHIP, 900.0, centre, centre, List.of(ShipBalance.Read.ofBlock(BlockPos.ZERO, new Vec3(0, 0, 1), 0, 0))).anyOffCentre());
    }

    @Test
    void aMultiblockPushesFromItsCubesMiddleNotItsCornerBlock() {
        // A 3-cube with its controller at 0,0,0 and the centre of mass in the cube's middle, pushing along z: through the centre.
        Vec3 centre = new Vec3(1.5, 1.5, 1.5);
        ShipBalance cube = ShipBalance.of(SHIP, 50.0, centre, centre, List.of(new ShipBalance.Read(BlockPos.ZERO, centre, new Vec3(0, 0, 1), 0.0, 0.0)));
        assertEquals(0.0, cube.thrusters().get(0).miss(), EPS);
        assertFalse(cube.anyOffCentre(), "a centred cube reads off centre");
        assertEquals(centre, cube.thrusters().get(0).at());
        assertEquals(BlockPos.ZERO, cube.thrusters().get(0).pos());
        // From its corner block's middle it would have missed by sqrt(2): what the line must not be measured from.
        assertEquals(Math.sqrt(2.0), ShipBalance.miss(centre, Vec3.atCenterOf(BlockPos.ZERO), new Vec3(0, 0, 1)), EPS);
        assertEquals(new Vec3(4.5, 0.5, 9.5), ShipBalance.Read.ofBlock(new BlockPos(4, 0, 9), new Vec3(1, 0, 0), 0, 0).at(), "a single block pushes from its middle");
    }

    @Test
    void twoOffCentreThrustersBalancedAboutTheCentreMakeACentredCombinedLine() {
        Vec3 centre = new Vec3(0.5, 0.5, 0.5);
        // Two pushing +z, 3 blocks either side of the centre along x, alike: each misses on its own, together they pass through it.
        ShipBalance pair = ShipBalance.of(SHIP, 10.0, centre, centre, List.of(
                ShipBalance.Read.ofBlock(new BlockPos(3, 0, 0), new Vec3(0, 0, 1), 0.0, 8.0),
                ShipBalance.Read.ofBlock(new BlockPos(-3, 0, 0), new Vec3(0, 0, 1), 0.0, 8.0),
                // One pushing up, 2 blocks out along x: its way's combined line is its own, off centre.
                ShipBalance.Read.ofBlock(new BlockPos(2, 0, 0), new Vec3(0, 1, 0), 0.0, 5.0)));
        assertTrue(pair.thrusters().get(0).offCentre() && pair.thrusters().get(1).offCentre(), "each alone is off centre");
        List<ShipBalance.Combined> combined = pair.combined();
        assertEquals(2, combined.size(), "one line for each way pushed");
        ShipBalance.Combined up = combined.get(0);
        ShipBalance.Combined south = combined.get(1);
        assertEquals(net.minecraft.core.Direction.UP, up.way());
        assertEquals(2.0, up.miss(), EPS);
        assertTrue(up.offCentre());
        assertEquals(net.minecraft.core.Direction.SOUTH, south.way());
        assertEquals(0.0, south.miss(), EPS, "a balanced pair's combined line misses the centre");
        assertFalse(south.offCentre());
        assertEquals(16.0, south.maxForce(), EPS);
        // Weighed by full force: the stronger one pulls the line toward it, 8 against 24 puts it 1.5 blocks its way.
        ShipBalance uneven = ShipBalance.of(SHIP, 10.0, centre, centre, List.of(
                ShipBalance.Read.ofBlock(new BlockPos(3, 0, 0), new Vec3(0, 0, 1), 0.0, 24.0),
                ShipBalance.Read.ofBlock(new BlockPos(-3, 0, 0), new Vec3(0, 0, 1), 0.0, 8.0)));
        assertEquals(1.5, uneven.combined().get(0).miss(), EPS);
        assertTrue(uneven.combined().get(0).offCentre());
        // None learned: alike, so through the middle.
        ShipBalance unknown = ShipBalance.of(SHIP, 10.0, centre, centre, List.of(
                ShipBalance.Read.ofBlock(new BlockPos(3, 0, 0), new Vec3(0, 0, 1), 0.0, 0.0),
                ShipBalance.Read.ofBlock(new BlockPos(-3, 0, 0), new Vec3(0, 0, 1), 0.0, 0.0)));
        assertEquals(0.0, unknown.combined().get(0).miss(), EPS);
    }
}
