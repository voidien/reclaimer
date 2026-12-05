package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The marker layers' base (docs/design/ui.md, "Marker layers"): which marks get labels, and in what order. */
class MarkLayerTest {
    private static final Vec3 EYES = new Vec3(0, 0, 0);

    private static List<MarkSource.Mark> marks(List<Vec3> things, int labelled) {
        return MarkLayer.nearestFirst(things, EYES, labelled, at -> at, MarkerShape.STATION, at -> 0xFF00FF00 + (int) at.x,
                (at, distance) -> Component.literal(distance + " b"), text -> text.getString().length());
    }

    @Test
    void theNearestComeFirst() {
        List<MarkSource.Mark> marks = marks(List.of(new Vec3(300, 0, 0), new Vec3(10, 0, 0), new Vec3(0, 80, 0)), 3);
        assertEquals(List.of(new Vec3(10, 0, 0), new Vec3(0, 80, 0), new Vec3(300, 0, 0)), marks.stream().map(MarkSource.Mark::at).toList());
    }

    @Test
    void onlyTheNearestFewAreLabelledWithTheirDistance() {
        List<MarkSource.Mark> marks = marks(List.of(new Vec3(300, 0, 0), new Vec3(10.4, 0, 0), new Vec3(0, 80, 0)), 2);
        assertEquals("10 b", marks.get(0).label().getString(), "the distance is in whole blocks");
        assertEquals(4, marks.get(0).labelWidth(), "the label is measured");
        assertEquals("80 b", marks.get(1).label().getString());
        assertNull(marks.get(2).label(), "the farthest is past the labelled few");
        assertEquals(0, marks.get(2).labelWidth(), "a mark with no label takes no room");
    }

    @Test
    void eachMarkKeepsItsShapeAndColour() {
        List<MarkSource.Mark> marks = marks(List.of(new Vec3(30, 0, 0), new Vec3(10, 0, 0)), 1);
        assertEquals(MarkerShape.STATION, marks.get(0).shape());
        assertEquals(0xFF00FF00 + 10, marks.get(0).colour(), "the nearest's own colour");
        assertEquals(0xFF00FF00 + 30, marks.get(1).colour());
    }

    @Test
    void nothingToMarkIsNoMarks() {
        assertEquals(List.of(), marks(List.of(), 3));
    }
}
