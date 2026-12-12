package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.FlightPhysics;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.OrbitPlot;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The Orbital Computer's circle round a big rock is one a flying body can fly (orbit-body-felt-pull): a rock reaches a flying body only
 * as the weight its thrusters cancel, the field's pull times {@code hoverWeightFactor} ({@code ThrusterFlight.weight}), so the reading
 * takes that share. Flown through the real {@link FlightPhysics#step} as {@code ThrusterFlight} flies it there (dampener off, no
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
            double shown = OrbitPlot.readout(ClientOrbit.felt(rock, WEIGHT_FACTOR), at, new Vec3(0, 0, 1), Double.POSITIVE_INFINITY).circleSpeed();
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
        assertNull(ClientOrbit.felt(null, WEIGHT_FACTOR));
    }
}
