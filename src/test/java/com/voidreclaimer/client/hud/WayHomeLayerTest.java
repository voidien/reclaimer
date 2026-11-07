package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.earth.PortalLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WayHomeLayerTest {
    @Test
    void noGateNoMarker() {
        assertTrue(WayHomeLayer.gateMiddle(PortalLinks.NONE).isEmpty());
    }

    @Test
    void theMarkerPointsAtTheMiddleOfTheOpening() {
        PortalLinks links = PortalLinks.NONE.withGate(new PortalLinks.Gate(new BlockPos(10, 70, -4), 12, 6));
        Vec3 middle = WayHomeLayer.gateMiddle(links).orElseThrow();
        Vec3 bottom = links.gate().get().rect().centerBottom();
        assertEquals(bottom.x, middle.x, 1e-9);
        assertEquals(bottom.z, middle.z, 1e-9);
        assertEquals(bottom.y + 3, middle.y, 1e-9, "half the opening's height above its floor");
    }
}
