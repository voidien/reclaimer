package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.FlightPhysics;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.OrbitPlot;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The Orbital Computer's circle round a big rock is one a flying body can fly (orbit-body-felt-pull): a rock reaches a flying body only
 * as the weight its thrusters cancel, the field's pull times {@code hoverWeightFactor} ({@code ThrusterFlight.weight}), so the reading
 * takes that share, from the one rock the flight's raised top speed reads too ({@link Handling#felt}, orbit-one-felt). Flown through the real {@link FlightPhysics#step} as {@code ThrusterFlight} flies it there (dampener off, no
 * thrust), a body started at the shown circle speed stays on its circle for a whole lap.
 */
class ClientOrbitFeltTest {
    private static final double WEIGHT_FACTOR = 0.12;
    private static final double TPS = FlightStats.TICKS_PER_SECOND;

    @Test
    void aBodyStartedAtTheShownCircleSpeedFliesTheCircle() {
        double strength = 0.2;
        double fieldPerTick = strength * GravityField.NORMAL;
        OrbitPlot.Rock rock = new OrbitPlot.Rock(Vec3.ZERO, fieldPerTick * TPS * TPS, 30, 200);
        for (double r : new double[] {40, 80, 120}) {
            Vec3 at = new Vec3(r, 0, 0);
            double shown = OrbitPlot.readout(Handling.felt(rock, WEIGHT_FACTOR), at, new Vec3(0, 0, 1), Double.POSITIVE_INFINITY).circleSpeed();
            double feltPerTick = fieldPerTick * WEIGHT_FACTOR;
            assertEquals(Math.sqrt(feltPerTick * r) * TPS, shown, 0.01 * shown, "the circle speed shown " + r + " blocks out");
            Vec3 pos = at;
            Vec3 v = new Vec3(0, 0, shown / TPS);
            FlightStats drone = new FlightStats(1.0, 0.015, 0.015, 10.0 / TPS);
            double minR = r;
            double maxR = r;
            double angle = 0.0;
            double last = 0.0;
            for (int tick = 0; tick < 20 * 60 * 5 && angle < 2 * Math.PI; tick++) {
                v = FlightPhysics.step(v, Vec3.ZERO, true, false, drone, FlightPhysics.CloudDrag.NONE, feltPerTick, pos.normalize().scale(-1.0),
                        Vec3.ZERO, 0.0, Vec3.ZERO, 0.0, 0.0);
                pos = pos.add(v);
                minR = Math.min(minR, pos.length());
                maxR = Math.max(maxR, pos.length());
                double a = Math.atan2(pos.z, pos.x);
                double step = a - last;
                angle += step < -Math.PI ? step + 2 * Math.PI : step;
                last = a;
            }
            assertTrue(angle >= 2 * Math.PI, "a whole lap " + r + " blocks out");
            assertTrue(minR > 0.95 * r && maxR < 1.05 * r, "the lap " + r + " blocks out stays within 5%: " + minR + " to " + maxR);
        }
        assertNull(Handling.felt(null, WEIGHT_FACTOR));
    }

    /**
     * The circle the computer shows is the one the raised top speed is sized by: read from the same felt rock, a body at a share of 1 of
     * that circle's speed tops out at the shown circle speed, wherever that is faster than its own top.
     */
    @Test
    void theShownCircleIsTheOneTheRaisedTopIsSizedBy() {
        OrbitPlot.Rock rock = Handling.felt(new OrbitPlot.Rock(Vec3.ZERO, 0.2 * GravityField.NORMAL * TPS * TPS, 60, 300), WEIGHT_FACTOR);
        double own = 10.0 / TPS;
        for (double r : new double[] {165, 247, 297}) {
            Vec3 at = new Vec3(0, r, 0);
            double shown = OrbitPlot.readout(rock, at, Vec3.ZERO, Double.POSITIVE_INFINITY).circleSpeed();
            double top = FlightPhysics.rockTop(own, rock.acceleration() / (TPS * TPS), at.distanceTo(rock.centre()), 1.0) * TPS;
            assertTrue(shown > 10.0, "the circle " + r + " blocks out is faster than a Drone's own top: " + shown);
            assertEquals(shown, top, 1.0E-9 * shown, "the raised top " + r + " blocks out is the circle shown");
        }
    }
}
