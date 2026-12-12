package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.GravimeterPayload;
import com.voidreclaimer.space.OrbitPlot;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * A ridden vessel's orbit is read from where this game sees the vessel now, not where the server last judged it (orbit-ship): the
 * sent hole or rock stays, the middle is the vessel's this tick and the velocity its move since the tick before, so the dotted path
 * starts at the vessel and the readout is its own. With no copy of the vessel, the sent orbit stands.
 */
class ClientOrbitVesselTest {
    private static final OrbitPlot.Hole HOLE = new OrbitPlot.Hole(new Vec3(100, 0, 0), 10_000, 20, 400);

    @Test
    void thePathStartsAtTheVesselAsSeenNowNotWhereTheServerLastJudgedIt() {
        // The server judged it a second ago at 160 b out; the vessel has since moved 30 b round.
        GravimeterPayload.Vessel sent = new GravimeterPayload.Vessel(HOLE, new Vec3(160, 0, 0), new Vec3(0, 0, 10));
        Vec3 then = new Vec3(158, 0, 29.5);
        Vec3 now = new Vec3(157.9, 0, 30);
        ClientOrbit.Reading reading = ClientOrbit.ofVessel(ClientOrbit.moving(sent, now, then));
        assertEquals(now, reading.at(), "read where the vessel is now");
        Vec3 velocity = now.subtract(then).scale(20);
        assertTrue(reading.velocity().distanceTo(velocity) < 1e-9, "its velocity is its move this tick in blocks a second: " + reading.velocity());
        assertSame(HOLE, reading.hole(), "the hole is the server's");
        List<Vec3> path = reading.path(128).points();
        assertTrue(path.get(0).distanceTo(now) < 1e-6, "the path starts at the vessel: " + path.get(0));
        assertEquals(OrbitPlot.readout(HOLE, now, velocity, Double.POSITIVE_INFINITY), reading.readout(), "the readout is of its motion now");
    }

    @Test
    void withNoCopyOfTheVesselTheSentOrbitStands() {
        GravimeterPayload.Vessel sent = new GravimeterPayload.Vessel(HOLE, new Vec3(160, 0, 0), new Vec3(0, 0, 10));
        assertSame(sent, ClientOrbit.moving(sent, null, null));
    }

    @Test
    void aMiddleThatDidNotMoveThisTickKeepsTheSentVelocityAndARockStaysARock() {
        OrbitPlot.Rock rock = new OrbitPlot.Rock(new Vec3(100, 0, 0), 0.5, 20, 60);
        GravimeterPayload.Vessel sent = new GravimeterPayload.Vessel(rock, new Vec3(140, 0, 0), new Vec3(0, 0, 4));
        Vec3 now = new Vec3(139, 0, 4);
        GravimeterPayload.Vessel moved = ClientOrbit.moving(sent, now, now);
        assertEquals(now, moved.at());
        assertEquals(sent.velocity(), moved.velocity(), "a pose that did not move (just loaded, poses late) does not read as a stop");
        assertSame(rock, moved.rock());
        assertEquals(null, moved.hole());
    }
}
