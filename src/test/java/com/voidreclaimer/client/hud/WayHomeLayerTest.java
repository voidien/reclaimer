package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.earth.PortalLinks;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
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

    @Test
    void theGateIsMarkedWithItsDistanceUntilTheBodyArrives() {
        Vec3 gate = new Vec3(100, 0, 0);
        List<MarkSource.Mark> marks = WayHomeLayer.marksOf(Optional.of(gate), Vec3.ZERO, text -> 9);
        assertEquals(1, marks.size());
        assertEquals(gate, marks.get(0).at());
        assertEquals(MarkerShape.GATE, marks.get(0).shape());
        assertEquals(WayHomeLayer.COLOR, marks.get(0).colour());
        assertEquals("hud.void_reclaimer.way_home", ((TranslatableContents) marks.get(0).label().getContents()).getKey());
        assertEquals(9, marks.get(0).labelWidth());
        assertTrue(WayHomeLayer.marksOf(Optional.of(new Vec3(WayHomeLayer.ARRIVED, 0, 0)), Vec3.ZERO, text -> 9).isEmpty(), "at the gate, no mark");
        assertTrue(WayHomeLayer.marksOf(Optional.empty(), Vec3.ZERO, text -> 9).isEmpty(), "no gate, no mark");
    }
}
