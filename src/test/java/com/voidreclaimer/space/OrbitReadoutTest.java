package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.ship.Attitude;
import com.voidreclaimer.ship.HelmBlockEntity;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a seated pilot is told of their vessel's orbit round a black hole (bh5-orbit-readout-sync), and that it survives the wire. */
class OrbitReadoutTest {
    /** A medium black hole's numbers: an edge of 24 blocks, its inner band to 2 r, and a pull a starter Drone just escapes at 3 r. */
    private static final double EDGE = 24.0;
    private static final double INNER = 2 * EDGE;
    private static final double GM = 12.0 * (3 * EDGE) * (3 * EDGE);
    private static final Vec3 CENTRE = new Vec3(1000, 100, -2000);

    private static OrbitMath.Elements at(double distance, double speed) {
        return OrbitMath.elements(GM, CENTRE, CENTRE.add(distance, 0, 0), new Vec3(0, 0, speed));
    }

    @Test
    void aCircleFiveRadiiOutComesRoundInAboutHalfAMinuteNeverNearTheInnerBand() {
        double distance = 5 * EDGE;
        OrbitReadout readout = OrbitReadout.of(VesselStanding.Standing.ORBIT, EDGE, INNER, at(distance, Math.sqrt(GM / distance)));
        assertEquals(VesselStanding.Standing.ORBIT, readout.standing());
        assertEquals(5.0, readout.periapsis(), 1e-6, "the closest pass of a circle is where it is");
        assertEquals(5.0, readout.apoapsis(), 1e-6, "and so is the farthest");
        assertEquals(2 * Math.PI * distance / Math.sqrt(GM / distance), readout.lap(), 1e-6, "a lap is the circle's length over its speed");
        assertEquals(33.1, readout.lap(), 0.1, "about the 33 s the plan names for a medium one's 120 b orbit");
        assertEquals(2.0, readout.innerBand(), 1e-9);
        assertTrue(readout.bound());
        assertFalse(readout.dips());
    }

    @Test
    void anEllipseWhoseClosestPassIsInsideTheInnerBandDips() {
        // Slower than a circle's speed at 5 r: it falls in to a closest pass under 2 r.
        double distance = 5 * EDGE;
        OrbitReadout readout = OrbitReadout.of(VesselStanding.Standing.NONE, EDGE, INNER, at(distance, 0.4 * Math.sqrt(GM / distance)));
        assertTrue(readout.bound());
        assertEquals(5.0, readout.apoapsis(), 1e-6, "it starts at its farthest");
        assertTrue(readout.periapsis() < 2.0, "its closest pass is inside the inner band: " + readout.periapsis());
        assertTrue(readout.dips());
    }

    @Test
    void fasterThanEscapeItNeverComesBackSoItHasNoFarthestPassNorLap() {
        double distance = 5 * EDGE;
        OrbitReadout readout = OrbitReadout.of(VesselStanding.Standing.NONE, EDGE, INNER, at(distance, 1.5 * Math.sqrt(2 * GM / distance)));
        assertFalse(readout.bound());
        assertEquals(Double.POSITIVE_INFINITY, readout.apoapsis());
        assertEquals(Double.POSITIVE_INFINITY, readout.lap());
        assertEquals(5.0, readout.periapsis(), 1e-6, "going straight out sideways, its closest pass is now");
    }

    @Test
    void anUnreadOrbitTellsOnlyTheStanding() {
        OrbitReadout readout = OrbitReadout.of(VesselStanding.Standing.HELD, EDGE, INNER, null);
        assertEquals(VesselStanding.Standing.HELD, readout.standing());
        assertTrue(Double.isNaN(readout.periapsis()) && Double.isNaN(readout.apoapsis()) && Double.isNaN(readout.lap()));
        assertEquals(2.0, readout.innerBand(), 1e-9);
        assertFalse(readout.dips(), "an unread orbit is not said to dip");
    }

    @Test
    void theHelmsReadoutCarriesItToThePilotAndCarriesNoneWhenThereIsNone() {
        double distance = 5 * EDGE;
        OrbitReadout sent = OrbitReadout.of(VesselStanding.Standing.ORBIT, EDGE, INNER, at(distance, Math.sqrt(GM / distance)));
        OrbitReadout got = roundTrip(readout(sent)).orbit();
        assertEquals(sent.standing(), got.standing());
        assertEquals(sent.periapsis(), got.periapsis(), 1e-4);
        assertEquals(sent.apoapsis(), got.apoapsis(), 1e-4);
        assertEquals(sent.lap(), got.lap(), 1e-4);
        assertEquals(sent.innerBand(), got.innerBand(), 1e-6);
        assertEquals(sent.bound(), got.bound());
        OrbitReadout away = roundTrip(readout(OrbitReadout.of(VesselStanding.Standing.NONE, EDGE, INNER,
                at(distance, 1.5 * Math.sqrt(2 * GM / distance))))).orbit();
        assertEquals(Double.POSITIVE_INFINITY, away.apoapsis(), "infinity survives the wire");
        OrbitReadout unread = roundTrip(readout(OrbitReadout.of(VesselStanding.Standing.HELD, EDGE, INNER, null))).orbit();
        assertTrue(Double.isNaN(unread.periapsis()), "so does an unread orbit");
        assertNull(roundTrip(readout(null)).orbit(), "beyond every pull it carries none");
        HelmBlockEntity.Readout parked = roundTrip(readout(sent));
        assertTrue(parked.parked() && "Matched".equals(parked.matched()), "what comes before it on the wire still reads right");
    }

    private static HelmBlockEntity.Readout readout(OrbitReadout orbit) {
        return new HelmBlockEntity.Readout(true, 1, new double[6], new double[6], 0, 0, 0, 0, new double[3], new double[3], Attitude.LEVEL, "Deck",
                false, "", null, 0.0, 0.0, 0.0, 0.0, "Matched", true, orbit);
    }

    private static HelmBlockEntity.Readout roundTrip(HelmBlockEntity.Readout readout) {
        ByteBuf buf = Unpooled.buffer();
        HelmBlockEntity.Readout.STREAM_CODEC.encode(buf, readout);
        HelmBlockEntity.Readout read = HelmBlockEntity.Readout.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "the readout read back every byte it wrote");
        return read;
    }
}
