package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** {@code /vrclient camera}'s lines (n1213a-idea-debug-camera). */
class CameraProbeTest {
    @Test
    void aCameraPulledInByAShipsBlockSaysWhichAndWhere() {
        List<String> lines = CameraProbe.lines(true, 4f, 12f, 1.5f, 3.25, "Base Vessel",
                new CameraProbe.Pull("void_reclaimer:light_alloy_plating", new BlockPos(1, 2, 3), 3.25, "Base Station"));
        assertEquals("Camera wanted 18.00 blocks back (at the Helm of Base Vessel, by its size, the body's own 4.00, orbit zoom 1.50), stands "
                + "3.25 from the eyes", lines.get(0));
        assertEquals("Pulled in to 3.25 by void_reclaimer:light_alloy_plating at 1 2 3, on the ship Base Station", lines.get(1));
        assertEquals("The rays pass through Base Vessel and every ship joined to it", lines.get(2));
    }

    @Test
    void aWorldBlockIsNamedSoAndNothingWithinTheDistanceIsNoPull() {
        assertEquals("Pulled in to 2.00 by minecraft:stone at 0 0 0, a world block", CameraProbe.lines(true, 4f, 4f, 1f, 2.0, null,
                new CameraProbe.Pull("minecraft:stone", BlockPos.ZERO, 2.0, null)).get(1));
        List<String> clear = CameraProbe.lines(true, 4f, 4f, 1f, 4.0, null, new CameraProbe.Pull("minecraft:stone", BlockPos.ZERO, 4.0, null));
        assertTrue(clear.get(1).startsWith("Not pulled in"), "a block at the wanted distance does not pull in: " + clear);
        assertEquals(2, clear.size(), "away from a Helm there is no pass-through line: " + clear);
        assertTrue(CameraProbe.lines(true, 4f, 4f, 1f, 4.0, null, null).get(1).startsWith("Not pulled in"));
    }

    @Test
    void firstPersonAndNoFrameYetSaySo() {
        assertTrue(CameraProbe.lines(false, 4f, 4f, 1f, 0, null, null).get(0).startsWith("First person"));
        assertTrue(CameraProbe.lines(true, Float.NaN, Float.NaN, 1f, 0, null, null).get(0).startsWith("No third-person frame"));
    }
}
