package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.link.WreckFinder;
import java.util.List;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Wreck Finder's marks on the marker base (docs/design/ui.md, "Marker layers"): kinds, colours and labels, as before the move. */
class WreckFinderLayerTest {
    private static List<MarkSource.Mark> marks(List<WreckFinder.Mark> found) {
        return WreckFinderLayer.marksOf(found, Vec3.ZERO, text -> 10);
    }

    private static String key(MarkSource.Mark mark) {
        return ((TranslatableContents) mark.label().getContents()).getKey();
    }

    @Test
    void eachKindHasItsColourAndLabel() {
        List<MarkSource.Mark> marks = marks(List.of(new WreckFinder.Mark(new Vec3(30, 0, 0), false, false),
                new WreckFinder.Mark(new Vec3(10, 0, 0), true, false), new WreckFinder.Mark(new Vec3(20, 0, 0), false, true)));
        assertEquals(WreckFinderLayer.WRECK, marks.get(0).colour(), "the nearest, a wreck");
        assertEquals("hud.void_reclaimer.wreck_finder.wreck", key(marks.get(0)));
        assertEquals(WreckFinderLayer.HOME, marks.get(1).colour(), "the home body");
        assertEquals("hud.void_reclaimer.wreck_finder.home", key(marks.get(1)));
        assertEquals(WreckFinderLayer.SHELL, marks.get(2).colour(), "a shell");
        assertEquals("hud.void_reclaimer.wreck_finder.shell", key(marks.get(2)));
        for (MarkSource.Mark mark : marks) {
            assertEquals(MarkerShape.WRECK, mark.shape());
            assertEquals(false, mark.outlined());
        }
    }

    @Test
    void onlyTheNearestFourAreLabelled() {
        List<WreckFinder.Mark> found = new java.util.ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            found.add(new WreckFinder.Mark(new Vec3(i * 10, 0, 0), true, false));
        }
        List<MarkSource.Mark> marks = marks(found);
        assertEquals(6, marks.size());
        for (int i = 0; i < 4; i++) {
            assertEquals(10, marks.get(i).labelWidth(), "mark " + i + " is labelled");
        }
        assertNull(marks.get(4).label(), "the fifth is past the labelled few");
        assertNull(marks.get(5).label());
    }
}
