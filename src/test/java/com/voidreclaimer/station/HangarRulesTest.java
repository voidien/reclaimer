package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.station.HangarRules.Berth;
import com.voidreclaimer.station.HangarRules.Limits;
import com.voidreclaimer.station.HangarRules.Region;
import com.voidreclaimer.station.HangarRules.Status;
import com.voidreclaimer.station.HangarRules.Visitor;
import com.voidreclaimer.station.HangarRules.Way;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class HangarRulesTest {
    private static final Limits LIMITS = new Limits(4, 2, 15);

    private static Region pad(int wide, int deep, Direction facing) {
        Set<BlockPos> cells = new HashSet<>();
        for (int a = 0; a < wide; a++) {
            for (int b = 0; b < deep; b++) {
                cells.add(switch (facing.getAxis()) {
                    case Y -> new BlockPos(10 + a, 60, 20 + b);
                    case X -> new BlockPos(10, 60 + a, 20 + b);
                    case Z -> new BlockPos(10 + a, 60 + b, 20);
                });
            }
        }
        return HangarRules.region(cells.iterator().next(), facing, 16, cells::contains);
    }

    /** A ship 3 wide, 2 high and 5 long, whose plot is far off, with its middle at {@code middle}, turned {@code yaw} degrees and leaned {@code lean}. */
    private static Visitor ship(Vec3 middle, double yaw, double lean, double speed) {
        BlockPos min = new BlockPos(1000, 100, -500);
        return new Visitor(min, min.offset(2, 1, 4), middle, new Quaterniond().rotationY(Math.toRadians(yaw)).rotateX(Math.toRadians(lean)), speed);
    }

    @Test
    void aFullRectangleIsAPadFromAnyOfItsCells() {
        for (Direction facing : Direction.values()) {
            Region pad = pad(5, 3, facing);
            assertEquals(Status.EMPTY, pad.status(), "facing " + facing);
            assertEquals(15, pad.cells().size());
            assertEquals(5, pad.longSide());
            assertEquals(3, pad.shortSide());
            for (BlockPos cell : pad.cells()) {
                Region same = HangarRules.region(cell, facing, 16, pad.cells()::contains);
                assertEquals(pad.first(), same.first(), "every cell names the same first");
                assertEquals(pad.cells(), same.cells());
            }
        }
    }

    @Test
    void aGapOrACornerMoreIsNoPadAndNorIsOneTooLong() {
        Set<BlockPos> cells = new HashSet<>(pad(4, 4, Direction.UP).cells());
        BlockPos any = pad(4, 4, Direction.UP).min();
        cells.remove(any.offset(1, 0, 1));
        assertEquals(Status.UNEVEN, HangarRules.region(any, Direction.UP, 16, cells::contains).status(), "a hole");
        cells.add(any.offset(1, 0, 1));
        cells.add(any.offset(4, 0, 0));
        assertEquals(Status.UNEVEN, HangarRules.region(any, Direction.UP, 16, cells::contains).status(), "one that sticks out");
        cells.remove(any.offset(4, 0, 0));
        cells.add(any.above());
        assertEquals(Status.EMPTY, HangarRules.region(any, Direction.UP, 16, cells::contains).status(), "one on top is no part of it");
        assertEquals(Status.EMPTY, HangarRules.region(any, Direction.UP, 4, pad(4, 4, Direction.UP).cells()::contains).status());
        assertEquals(Status.OVERSIZE, HangarRules.region(any, Direction.UP, 3, pad(4, 4, Direction.UP).cells()::contains).status());
        assertEquals(Status.OVERSIZE, HangarRules.region(any, Direction.UP, 3, pad(4, 1, Direction.UP).cells()::contains).status());
    }

    @Test
    void aShipOverThePadLevelAndSlowIsDrawnIn() {
        Region pad = pad(5, 7, Direction.UP);
        // Its underside is 2 off the pad's top at 61.
        Vec3 middle = new Vec3(12.5, 64, 23.5);
        assertEquals(Status.DRAWING, HangarRules.judge(pad, ship(middle, 0, 0, 0), LIMITS).status());
        assertEquals(Status.DRAWING, HangarRules.judge(pad, ship(middle, 14, 0, 1.9), LIMITS).status());
        assertEquals(Status.TOO_FAST, HangarRules.judge(pad, ship(middle, 0, 0, 2.1), LIMITS).status());
        assertEquals(Status.ASKEW, HangarRules.judge(pad, ship(middle, 16, 0, 0), LIMITS).status());
        assertEquals(Status.ASKEW, HangarRules.judge(pad, ship(middle, 0, 16, 0), LIMITS).status());
        assertEquals(Status.ASKEW, HangarRules.judge(pad, ship(middle, 0, 180, 0), LIMITS).status(), "upside down");
        assertEquals(Status.EMPTY, HangarRules.judge(pad, ship(middle.add(0, 2.1, 0), 0, 0, 0), LIMITS).status(), "too far off to be over it");
        assertEquals(Status.DRAWING, HangarRules.judge(pad, ship(middle.add(0, 1.9, 0), 0, 0, 0), LIMITS).status());
        assertEquals(Status.EMPTY, HangarRules.judge(pad, ship(middle.add(3, 0, 0), 0, 0, 0), LIMITS).status(), "its middle is beside the pad");
        assertEquals(Status.EMPTY, HangarRules.judge(pad, ship(middle.add(0, -6, 0), 0, 0, 0), LIMITS).status(), "under the pad");
    }

    @Test
    void itsWholeFootprintMustFitAsItLies() {
        Region narrow = pad(3, 7, Direction.UP);
        Vec3 middle = new Vec3(11.5, 63, 23.5);
        assertEquals(Status.DRAWING, HangarRules.judge(narrow, ship(middle, 0, 0, 0), LIMITS).status());
        assertEquals(Status.TOO_BIG, HangarRules.judge(narrow, ship(middle, 90, 0, 0), LIMITS).status(), "5 long across 3");
        assertEquals(Status.TOO_BIG, HangarRules.judge(pad(2, 7, Direction.UP), ship(new Vec3(11, 63, 23.5), 0, 0, 0), LIMITS).status());
    }

    /** Every block of the ship lands on the pad, one block off it and none in it, whichever way the pad faces and the ship is turned. */
    @Test
    void itComesToRestWholeOnThePad() {
        for (Direction facing : Direction.values()) {
            Region pad = pad(7, 7, facing);
            Vec3 face = new Vec3((pad.min().getX() + pad.max().getX() + 1) / 2.0, (pad.min().getY() + pad.max().getY() + 1) / 2.0, (pad.min().getZ() + pad.max().getZ() + 1) / 2.0);
            for (int turns = 0; turns < 4; turns++) {
                for (int aside = -3; aside <= 3; aside++) {
                    Vec3 out = Vec3.atLowerCornerOf(facing.getNormal()).scale(5);
                    Vec3 along = facing.getAxis() == Direction.Axis.Z ? new Vec3(aside, aside, 0) : new Vec3(facing.getAxis() == Direction.Axis.X ? 0 : aside, facing.getAxis() == Direction.Axis.Y ? 0 : aside, aside);
                    Visitor ship = ship(face.add(out).add(along), turns * 90 + 6, 0, 0);
                    Berth berth = HangarRules.berth(pad, ship);
                    assertNotNull(berth);
                    assertEquals(turns, berth.turns());
                    BlockPos low = null, high = null;
                    for (BlockPos at : BlockPos.betweenClosed(ship.min(), ship.max())) {
                        BlockPos lands = StationMath.rotateY(at.subtract(berth.from()), turns).offset(berth.to());
                        assertEquals(Vec3.atCenterOf(lands), berth.rest(Vec3.atCenterOf(at)), "a point rests where its block lands");
                        low = low == null ? lands : BlockPos.min(low, lands);
                        high = high == null ? lands : BlockPos.max(high, lands);
                    }
                    for (Direction.Axis axis : Direction.Axis.values()) {
                        if (axis != facing.getAxis()) {
                            assertTrue(low.get(axis) >= pad.min().get(axis) && high.get(axis) <= pad.max().get(axis), facing + ", " + turns + " turns, " + aside + " aside: off the pad");
                        }
                    }
                    int near = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? low.get(facing.getAxis()) - pad.max().get(facing.getAxis())
                            : pad.min().get(facing.getAxis()) - high.get(facing.getAxis());
                    assertEquals(1, near, facing + ": the cell beside the pad");
                }
            }
        }
        assertNull(HangarRules.berth(pad(2, 2, Direction.UP), ship(new Vec3(11, 63, 21), 0, 0, 0)));
    }

    /** Followed step by step, a ship askew and aside turns true and lines up before it comes down, never faster than asked, and stops in its berth. */
    @Test
    void theWayInTurnsItTrueFirstAndEndsInItsBerth() {
        for (Direction facing : Direction.values()) {
            Vec3 up = Vec3.atLowerCornerOf(facing.getNormal());
            Vec3 aside = facing.getAxis() == Direction.Axis.X ? new Vec3(0, 1.2, -0.8) : facing.getAxis() == Direction.Axis.Y ? new Vec3(1.2, 0, -0.8) : new Vec3(1.2, -0.8, 0);
            Vec3 at = up.scale(0.4).add(aside);
            Quaterniond berth = new Quaterniond().rotationY(Math.PI / 2);
            Quaterniond lies = new Quaterniond(berth).rotateY(Math.toRadians(-12)).rotateX(Math.toRadians(9));
            boolean lined = false;
            int ticks = 0;
            Way way;
            do {
                way = HangarRules.way(at.scale(-1), lies, berth, facing, 9, lined, 1.5);
                assertTrue(way.linear().length() <= 1.5 + 1e-9 && way.angular().length() <= HangarRules.TURN_RATE + 1e-9, "faster than asked");
                double angle = HangarRules.turn(lies, berth).length();
                if (!way.linedUp()) {
                    assertTrue(way.linear().dot(up) >= -1e-9, "it comes down before it is lined up");
                    assertTrue(at.dot(up) >= 0.39, "it sank");
                } else if (!lined) {
                    assertTrue(at.subtract(up.scale(at.dot(up))).length() <= HangarRules.LINED_UP && angle <= HangarRules.LINED_UP_ANGLE);
                }
                lined = way.linedUp();
                at = at.add(way.linear().scale(0.05));
                Vector3d turn = new Vector3d(way.angular().x, way.angular().y, way.angular().z).mul(0.05);
                double by = turn.length();
                if (by > 0) {
                    turn.normalize();
                    lies.premul(new Quaterniond().rotationAxis(by, turn.x, turn.y, turn.z));
                }
                ticks++;
            } while (!way.arrived() && ticks < 400);
            assertTrue(way.arrived(), facing + ": not in its berth after " + ticks + " ticks, " + at + " off");
            assertTrue(at.length() < HangarRules.ARRIVED && HangarRules.turn(lies, berth).length() < HangarRules.ARRIVED_ANGLE);
        }
    }

    /** One that turns level lifts off the pad first, or its low end would strike it; one that lies true comes straight down. */
    @Test
    void itLiftsOffToTurnAndNotOtherwise() {
        Quaterniond leaned = new Quaterniond().rotationX(Math.toRadians(10));
        Way askew = HangarRules.way(new Vec3(0, -0.2, 0), leaned, new Quaterniond(), Direction.UP, 9, false, 1.5);
        assertTrue(askew.linear().y > 0 && !askew.linedUp(), "it is to go " + askew.linear());
        Way level = HangarRules.way(new Vec3(0, -0.2, 0), new Quaterniond(), new Quaterniond(), Direction.UP, 9, false, 1.5);
        assertTrue(level.linear().y < 0 && level.linedUp() && !level.arrived());
        assertFalse(HangarRules.way(new Vec3(0, -0.05, 0), leaned, new Quaterniond(), Direction.UP, 9, true, 1.5).arrived(), "there, but not true");
        assertTrue(HangarRules.way(new Vec3(0, -0.05, 0), new Quaterniond(), new Quaterniond(), Direction.UP, 9, false, 1.5).arrived());
        // The long way round is never taken, and a quaternion's two signs are one turn.
        Vector3d turn = HangarRules.turn(new Quaterniond(0, 0, 0, -1), new Quaterniond().rotationY(0.2));
        assertEquals(0.2, turn.y, 1e-9);
    }
}
