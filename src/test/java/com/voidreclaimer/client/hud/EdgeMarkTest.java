package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class EdgeMarkTest {
    private record Wreck(String name, Vec3 at, int colour) {}

    private static final Vec3 EYES = new Vec3(100, 64, 100);

    private static List<EdgeMark> marks(List<Wreck> wrecks, int labelled) {
        return EdgeMark.nearestFirst(wrecks, EYES, labelled, Wreck::at, Wreck::colour,
                (wreck, distance) -> Component.literal(wreck.name() + " " + distance), text -> text.getString().length());
    }

    @Test
    void theNearestComeFirst() {
        List<EdgeMark> marks = marks(List.of(new Wreck("far", EYES.add(300, 0, 0), 1), new Wreck("near", EYES.add(0, 0, -20), 2),
                new Wreck("mid", EYES.add(0, 90, 0), 3)), 8);
        assertEquals(List.of(2, 3, 1), marks.stream().map(EdgeMark::colour).toList(), "near, mid, far, each in its own colour");
        assertEquals(EYES.add(0, 0, -20), marks.get(0).at());
    }

    @Test
    void onlyTheNearestFewAreLabelledWithHowFarOffTheyAre() {
        List<EdgeMark> marks = marks(List.of(new Wreck("a", EYES.add(10.4, 0, 0), 0), new Wreck("b", EYES.add(0, 0, 20.6), 0),
                new Wreck("c", EYES.add(0, 30, 0), 0)), 2);
        assertEquals("a 10", marks.get(0).label().getString(), "rounded to whole blocks");
        assertEquals("b 21", marks.get(1).label().getString());
        assertNull(marks.get(2).label(), "past the nearest two");
        assertEquals(4, marks.get(0).labelWidth(), "measured once, with the font");
        assertEquals(0, marks.get(2).labelWidth());
    }

    @Test
    void noMarksNoneShown() {
        assertEquals(List.of(), marks(List.of(), 4));
    }
}
