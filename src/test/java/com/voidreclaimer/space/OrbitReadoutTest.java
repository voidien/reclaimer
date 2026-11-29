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
    /** A medium black hole's numbers: an edge of 24 blocks, its inner band to 2 r, a pull a starter Drone just escapes at 3 r, reaching 20 r. */
    private static final double EDGE = 24.0;
    private static final double INNER = 2 * EDGE;
    private static final double GM = 12.0 * (3 * EDGE) * (3 * EDGE);
    private static final double REACH = 20 * EDGE;
    private static final Vec3 CENTRE = new Vec3(1000, 100, -2000);

    private static OrbitMath.Elements at(double distance, double speed) {
        return OrbitMath.elements(GM, CENTRE, CENTRE.add(distance, 0, 0), new Vec3(0, 0, speed));
    }

    @Test
    void aCircleFiveRadiiOutComesRoundInAboutHalfAMinuteNeverNearTheInnerBand() {
        double distance = 5 * EDGE;
        OrbitReadout readout = of(VesselStanding.Standing.ORBIT, at(distance, Math.sqrt(GM / distance)));
        assertEquals(VesselStanding.Standing.ORBIT, readout.standing());
        assertEquals(5.0, readout.depth(), 1e-9);
        assertEquals(5.0, readout.periapsis(), 1e-6, "the closest pass of a circle is where it is");
        assertEquals(5.0, readout.apoapsis(), 1e-6, "and so is the farthest");
        assertEquals(2 * Math.PI * distance / Math.sqrt(GM / distance), readout.lap(), 1e-6, "a lap is the circle's length over its speed");
        assertEquals(33.1, readout.lap(), 0.1, "about the 33 s the plan names for a medium one's 120 b orbit");
        assertEquals(2.0, readout.innerBand(), 1e-9);
        assertEquals(20.0, readout.reach(), 1e-9);
        assertTrue(readout.bound());
        assertFalse(readout.dips());
        assertFalse(readout.leavesReach());
    }

    @Test
    void anEllipseStartedAtItsClosestPassGoesOutToItsFarthest() {
        // From 2.5 r out to 5 r, as the ellipse bench flew 30 b out to 60 round its test black hole.
        double closest = 2.5 * EDGE;
        double axis = (2.5 + 5.0) / 2 * EDGE;
        OrbitReadout readout = of(VesselStanding.Standing.ORBIT, at(closest, Math.sqrt(GM * (2 / closest - 1 / axis))));
        assertEquals(2.5, readout.depth(), 1e-9);
        assertEquals(2.5, readout.periapsis(), 1e-6);
        assertEquals(5.0, readout.apoapsis(), 1e-6, "its farthest pass is not where it is now");
        assertEquals(2 * Math.PI * Math.sqrt(axis * axis * axis / GM), readout.lap(), 1e-6, "Kepler's third law");
        assertTrue(readout.bound() && !readout.dips() && !readout.leavesReach());
    }

    @Test
    void anEllipseWhoseClosestPassIsInsideTheInnerBandDips() {
        // Slower than a circle's speed at 5 r: it falls in to a closest pass under 2 r.
        double distance = 5 * EDGE;
        OrbitReadout readout = of(VesselStanding.Standing.NONE, at(distance, 0.4 * Math.sqrt(GM / distance)));
        assertTrue(readout.bound());
        assertEquals(5.0, readout.apoapsis(), 1e-6, "it starts at its farthest");
        assertTrue(readout.periapsis() < 2.0, "its closest pass is inside the inner band: " + readout.periapsis());
        assertTrue(readout.dips());
    }

    @Test
    void boundButGoingPastTheReachItLeavesThePullForGood() {
        // 10 r out at 1.35 times a circle's speed: bound by vis-viva, its farthest pass about 103 r, but the pull stops at 20 r.
        double distance = 10 * EDGE;
        OrbitReadout readout = of(VesselStanding.Standing.NONE, at(distance, 1.35 * Math.sqrt(GM / distance)));
        assertTrue(readout.bound());
        assertTrue(readout.apoapsis() > readout.reach(), "its farthest pass is past the reach: " + readout.apoapsis());
        assertTrue(readout.leavesReach(), "so it never comes round again");
    }

    @Test
    void fasterThanEscapeItNeverComesBackSoItHasNoFarthestPassNorLap() {
        double distance = 5 * EDGE;
        OrbitReadout readout = of(VesselStanding.Standing.NONE, at(distance, 1.5 * Math.sqrt(2 * GM / distance)));
        assertFalse(readout.bound());
        assertEquals(Double.POSITIVE_INFINITY, readout.apoapsis());
        assertEquals(Double.POSITIVE_INFINITY, readout.lap());
        assertEquals(5.0, readout.periapsis(), 1e-6, "going straight out sideways, its closest pass is now");
        assertTrue(readout.leavesReach());
    }

    @Test
    void theHelmsReadoutCarriesItToThePilotAndCarriesNoneWhenThereIsNone() {
        double distance = 5 * EDGE;
        OrbitReadout sent = of(VesselStanding.Standing.ORBIT, at(distance, Math.sqrt(GM / distance)));
        OrbitReadout got = roundTrip(readout(sent)).orbit();
        assertEquals(sent.standing(), got.standing());
        assertEquals(sent.depth(), got.depth(), 1e-4);
        assertEquals(sent.periapsis(), got.periapsis(), 1e-4);
        assertEquals(sent.apoapsis(), got.apoapsis(), 1e-4);
        assertEquals(sent.lap(), got.lap(), 1e-4);
        assertEquals(sent.innerBand(), got.innerBand(), 1e-6);
        assertEquals(sent.reach(), got.reach(), 1e-6);
        assertTrue(got.bound());
        OrbitReadout away = roundTrip(readout(of(VesselStanding.Standing.NONE, at(distance, 1.5 * Math.sqrt(2 * GM / distance))))).orbit();
        assertEquals(Double.POSITIVE_INFINITY, away.apoapsis(), "infinity survives the wire");
        assertFalse(away.bound(), "and so does not bound");
        OrbitReadout held = roundTrip(readout(of(VesselStanding.Standing.HELD, at(8 * EDGE, 0.0)))).orbit();
        assertEquals(VesselStanding.Standing.HELD, held.standing(), "the last standing reads back as itself");
        assertEquals(8.0, held.apoapsis(), 1e-4, "held at rest, it would fall straight in from where it is");
        assertNull(roundTrip(readout(null)).orbit(), "beyond every pull it carries none");
        HelmBlockEntity.Readout parked = roundTrip(readout(sent));
        assertTrue(parked.parked() && "Matched".equals(parked.matched()), "what comes before it on the wire still reads right");
    }

    private static OrbitReadout of(VesselStanding.Standing standing, OrbitMath.Elements orbit) {
        return OrbitReadout.of(standing, EDGE, INNER, REACH, orbit);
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
