package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.space.OrbitPlot;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Orbital Computer's burn mark ({@link OrbitBurnLayer}): which way it points and what its label says. */
public class OrbitBurnLayerTest {
    @Test
    void theMarkPointsAlongTheChangeAndNotAtAllOnACircle() {
        Vec3 way = OrbitBurnLayer.way(new OrbitPlot.Burn(0, -3, new Vec3(0, 0, -3), 2));
        assertEquals(-1.0, way.z, 1e-9);
        assertEquals(1.0, way.length(), 1e-9);
        assertNull(OrbitBurnLayer.way(new OrbitPlot.Burn(0.04, 0, new Vec3(0.04, 0, 0), 0.1)), "a circle already: no mark");
    }

    @Test
    void theLabelGivesTheSpeedToAddAndTheBurnsSecondsRoundedUp() {
        TranslatableContents timed = (TranslatableContents) OrbitBurnLayer.label(new OrbitPlot.Burn(2, 0, new Vec3(2.1, 0, 0), 2.2), true).getContents();
        assertEquals("hud.void_reclaimer.orbit_burn.time", timed.getKey());
        assertEquals("2.1", timed.getArgs()[0]);
        assertEquals(3L, timed.getArgs()[1]);
        TranslatableContents untimed = (TranslatableContents) OrbitBurnLayer.label(new OrbitPlot.Burn(2, 0, new Vec3(2, 0, 0),
                Double.POSITIVE_INFINITY), true).getContents();
        assertEquals("hud.void_reclaimer.orbit_burn", untimed.getKey());
        TranslatableContents ship = (TranslatableContents) OrbitBurnLayer.label(new OrbitPlot.Burn(2, 0, new Vec3(2.1, 0, 0), 2.2), false).getContents();
        assertEquals("hud.void_reclaimer.orbit_burn", ship.getKey(), "a ship's mark gives no time: its thrust is not modelled");
    }
}
