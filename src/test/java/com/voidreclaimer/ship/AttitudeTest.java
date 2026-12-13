package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.station.DockingClampBlockEntity;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class AttitudeTest {
    private static final double EPS = 1e-6;
    private static final Vector3d[] NORTH = HelmBlockEntity.axes(Direction.NORTH);

    private static Attitude of(Quaterniond orientation, Vector3d[] axes) {
        return Attitude.of(orientation, axes[0], axes[1], axes[2]);
    }

    @Test
    void anUnturnedShipFacingNorthIsLevelAndHeadsNorth() {
        Attitude a = of(new Quaterniond(), NORTH);
        assertEquals(0, a.pitch(), EPS);
        assertEquals(0, a.roll(), EPS);
        assertEquals(0, a.heading(), EPS);
    }

    @Test
    void theHeadingIsACompassBearingOfTheNose() {
        assertEquals(90, of(new Quaterniond(), HelmBlockEntity.axes(Direction.EAST)).heading(), EPS, "a chair facing east");
        assertEquals(180, of(new Quaterniond(), HelmBlockEntity.axes(Direction.SOUTH)).heading(), EPS);
        assertEquals(270, of(new Quaterniond(), HelmBlockEntity.axes(Direction.WEST)).heading(), EPS);
        // A north-facing ship yawed right a quarter turn (clockwise seen from above, a negative turn about +Y) heads east.
        assertEquals(90, of(new Quaterniond().rotateY(Math.toRadians(-90)), NORTH).heading(), EPS);
    }

    @Test
    void noseUpIsPositivePitch() {
        // Nose up for a north-facing ship is a positive turn about its right axis, east (+X).
        Quaterniond noseUp = new Quaterniond().rotateAxis(Math.toRadians(20), 1, 0, 0);
        Attitude a = of(noseUp, NORTH);
        assertEquals(20, a.pitch(), EPS);
        assertEquals(0, a.roll(), EPS);
        assertEquals(0, a.heading(), EPS);
    }

    @Test
    void rollingRightIsPositiveRoll() {
        // Roll right tips the ship's up toward its right: a positive turn about its forward axis, north (-Z).
        Quaterniond rollRight = new Quaterniond().rotateAxis(Math.toRadians(30), 0, 0, -1);
        Attitude a = of(rollRight, NORTH);
        assertEquals(30, a.roll(), EPS);
        assertEquals(0, a.pitch(), EPS);
        Quaterniond rollLeft = new Quaterniond().rotateAxis(Math.toRadians(-30), 0, 0, -1);
        assertEquals(-30, of(rollLeft, NORTH).roll(), EPS);
    }

    @Test
    void theReadoutRoundTripsThroughItsCodec() {
        HelmBlockEntity.Readout readout = new HelmBlockEntity.Readout(true, 7, new double[] {1, 0, 0.5, 0.5, 0, 0},
                new double[] {0, 0, 0, 0, 1, 1}, 1200, 4000, 8000, 16000, new double[] {3, -0.5, 0.25}, new double[] {0, 10, -45},
                new Attitude(12.5, -30, 270), "Kestrel", true, "Test Station", null, 100.0, 4.25, 3.75, 5.0);
        ByteBuf buf = Unpooled.buffer();
        HelmBlockEntity.Readout.STREAM_CODEC.encode(buf, readout);
        HelmBlockEntity.Readout back = HelmBlockEntity.Readout.STREAM_CODEC.decode(buf);
        assertEquals(readout.onShip(), back.onShip());
        assertEquals(readout.thrusters(), back.thrusters());
        org.junit.jupiter.api.Assertions.assertArrayEquals(readout.move(), back.move(), EPS);
        org.junit.jupiter.api.Assertions.assertArrayEquals(readout.turn(), back.turn(), EPS);
        assertEquals(readout.fuel(), back.fuel(), EPS);
        assertEquals(readout.fuelCapacity(), back.fuelCapacity(), EPS);
        assertEquals(readout.energy(), back.energy());
        assertEquals(readout.energyCapacity(), back.energyCapacity());
        org.junit.jupiter.api.Assertions.assertArrayEquals(readout.velocity(), back.velocity(), EPS);
        org.junit.jupiter.api.Assertions.assertArrayEquals(readout.spin(), back.spin(), EPS);
        assertEquals(readout.attitude(), back.attitude());
        assertEquals("Kestrel", back.vessel());
        assertEquals(true, back.docked());
        assertEquals("Test Station", back.dockedTo());
        assertEquals(null, back.approach(), "no clamp near stays none");
        assertEquals(100.0, back.speedCap(), EPS);
        assertEquals(4.25, back.acceleration(), EPS);
        assertEquals(3.75, back.hullLoad(), EPS);
        assertEquals(5.0, back.hullLimit(), EPS);
        assertEquals(0, buf.readableBytes(), "the codec left bytes unread");
        assertEquals(Math.sqrt(9 + 0.25 + 0.0625), back.speed(), EPS);
    }

    /** L88: the matched vessel's name (or none, or one with no name) and the parking hold ride along with the readout. */
    @Test
    void theMatchAndTheParkingHoldRoundTripWithTheReadout() {
        for (String matched : new String[] {"Freighter", "", null}) {
            for (boolean parked : new boolean[] {true, false}) {
                HelmBlockEntity.Readout readout = new HelmBlockEntity.Readout(true, 2, new double[6], new double[6], 0, 0, 0, 0, new double[3],
                        new double[3], Attitude.LEVEL, "Kestrel", false, "", null, 100.0, 0.0, 0.0, 0.0, matched, parked);
                ByteBuf buf = Unpooled.buffer();
                HelmBlockEntity.Readout.STREAM_CODEC.encode(buf, readout);
                HelmBlockEntity.Readout back = HelmBlockEntity.Readout.STREAM_CODEC.decode(buf);
                assertEquals(matched, back.matched(), "matched " + matched);
                assertEquals(parked, back.parked(), "parked " + parked);
                assertEquals(0, buf.readableBytes(), "the codec left bytes unread");
            }
        }
        assertEquals(null, HelmBlockEntity.Readout.EMPTY.matched());
        assertEquals(false, HelmBlockEntity.Readout.EMPTY.parked());
    }

    /** The way in to a clamp rides along with the readout, the marker's place in doubles so it holds far from the origin. */
    @Test
    void theApproachRoundTripsWithTheReadout() {
        DockingApproach approach = new DockingApproach("Haven", 3.5, -1.25, new double[] {0.5, -0.25, 2}, 4, 12.5, 10, true, false,
                DockingClampBlockEntity.Status.MISALIGNED, new Vec3(29_999_000.5, -40.5, -1_234_567.5));
        HelmBlockEntity.Readout readout = new HelmBlockEntity.Readout(true, 2, new double[6], new double[6], 0, 0, 0, 0, new double[3],
                new double[3], Attitude.LEVEL, "Kestrel", false, "", approach, 100.0, 0.0, 0.0, 0.0);
        ByteBuf buf = Unpooled.buffer();
        HelmBlockEntity.Readout.STREAM_CODEC.encode(buf, readout);
        DockingApproach back = HelmBlockEntity.Readout.STREAM_CODEC.decode(buf).approach();
        assertEquals(0, buf.readableBytes(), "the codec left bytes unread");
        assertEquals("Haven", back.station());
        assertEquals(3.5, back.distance(), EPS);
        assertEquals(-1.25, back.closing(), EPS);
        org.junit.jupiter.api.Assertions.assertArrayEquals(approach.drift(), back.drift(), EPS);
        assertEquals(4, back.yaw(), EPS);
        assertEquals(12.5, back.level(), EPS);
        assertEquals(10, back.tolerance(), EPS);
        assertEquals(true, back.powered());
        assertEquals(false, back.faceClear());
        assertEquals(DockingClampBlockEntity.Status.MISALIGNED, back.refused());
        assertEquals(approach.point(), back.point(), "the marker's place");
        assertEquals(false, back.ready(), "a blocked face and a 12.5 degree lean aren't ready");
    }

    /** Ready means the clamp would take the ship on touching: powered, its face clear, and yaw and lean both within tolerance. */
    @Test
    void anApproachIsReadyOnlyWhenTheClampWouldTakeTheShip() {
        assertEquals(true, approach(true, true, 10, 10).ready(), "on the tolerance counts");
        assertEquals(false, approach(false, true, 0, 0).ready(), "unpowered");
        assertEquals(false, approach(true, false, 0, 0).ready(), "face taken");
        assertEquals(false, approach(true, true, 10.5, 0).ready(), "turned too far");
        assertEquals(false, approach(true, true, 0, 10.5).ready(), "leaning too far");
        assertEquals(false, new DockingApproach("", 0, 0, new double[3], 0, 0, 10, true, true, true, DockingClampBlockEntity.Status.IDLE,
                Vec3.ZERO).ready(), "held off by a release by hand");
    }

    private static DockingApproach approach(boolean powered, boolean faceClear, double yaw, double level) {
        return new DockingApproach("", 0, 0, new double[3], yaw, level, 10, powered, faceClear, DockingClampBlockEntity.Status.IDLE, Vec3.ZERO);
    }
}
