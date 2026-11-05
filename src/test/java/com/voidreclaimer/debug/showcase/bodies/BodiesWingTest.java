package com.voidreclaimer.debug.showcase.bodies;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloText;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The bodies wing's labels fit a Holo Projector, and the parts locker's chests never touch. */
class BodiesWingTest {
    @Test
    void everyLabelFitsAProjector() {
        List<String> long_ = new ArrayList<>();
        for (Exhibit exhibit : BodiesWing.exhibits()) {
            int lines = 0;
            for (String line : exhibit.label()) {
                List<String> wrapped = HoloText.wrap(line);
                lines += wrapped.size();
                if (wrapped.size() > 1) {
                    long_.add(exhibit.id() + ": " + line.length() + " characters in '" + line + "'");
                }
            }
            if (lines > HoloDisplay.MAX_LINES) {
                long_.add(exhibit.id() + ": " + lines + " lines");
            }
        }
        assertEquals(List.of(), long_);
    }

    @Test
    void lockerChestsStandApartInRows() {
        int count = 13;
        Set<BlockPos> places = new HashSet<>();
        for (int i = 0; i < count; i++) {
            places.add(PartsLockerExhibit.chestAt(i, count, 0));
        }
        assertEquals(count, places.size());
        for (BlockPos a : places) {
            for (BlockPos b : places) {
                if (!a.equals(b)) {
                    assertEquals(true, a.distManhattan(b) >= PartsLockerExhibit.CHEST_GAP, a + " touches " + b);
                }
            }
        }
        // A full row is centred: its ends are as far from the middle either way.
        assertEquals(-PartsLockerExhibit.chestAt(PartsLockerExhibit.PER_ROW - 1, count, 0).getX(), PartsLockerExhibit.chestAt(0, count, 0).getX());
        // The other four go on a row behind, centred too.
        assertEquals(new BlockPos(-3, 0, PartsLockerExhibit.CHEST_GAP), PartsLockerExhibit.chestAt(PartsLockerExhibit.PER_ROW, count, 0));
        assertEquals(1, PartsLockerExhibit.chests(27));
        assertEquals(2, PartsLockerExhibit.chests(28));
        assertEquals(0, PartsLockerExhibit.chests(0));
    }
}
