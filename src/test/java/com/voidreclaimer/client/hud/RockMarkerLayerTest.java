package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The debris rocks' marks on the marker base (docs/design/ui.md, "Marker layers"): each an outlined blob with no label, as before the move. */
class RockMarkerLayerTest {
    @Test
    void eachRockIsAnOutlinedBlobWithNoLabel() {
        List<MarkSource.Mark> marks = RockMarkerLayer.marksOf(List.of(new Vec3(40, 0, 0), new Vec3(5, 2, 1)));
        assertEquals(List.of(new Vec3(40, 0, 0), new Vec3(5, 2, 1)), marks.stream().map(MarkSource.Mark::at).toList(), "every rock, in order");
        for (MarkSource.Mark mark : marks) {
            assertEquals(MarkerShape.ROCK, mark.shape());
            assertEquals(RockMarkerLayer.COLOR, mark.colour());
            assertTrue(mark.outlined(), "a rock's mark reads against the rock");
            assertEquals(MarkerShape.OUTLINE, mark.outline());
            assertNull(mark.label(), "a rock carries no label");
            assertEquals(0, mark.labelWidth());
        }
    }

    @Test
    void aMarkMadeWithoutAnOutlineHasNone() {
        assertFalse(new MarkSource.Mark(Vec3.ZERO, MarkerShape.STATION, 0xFF00FFFF, null, 0).outlined());
    }

    @Test
    void noRocksNoMarks() {
        assertEquals(List.of(), RockMarkerLayer.marksOf(List.of()));
    }
}
